package com.skystone1000.offstream.userdata

import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.skystone1000.offstream.Backups
import com.skystone1000.offstream.RestoreQuestion
import com.skystone1000.offstream.settings.Settings
import com.skystone1000.offstream.settings.SettingsRepository
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.write
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Backups with real files and stores, but not with the app's own data. */
@RunWith(AndroidJUnit4::class)
class BackupsTest {
    @get:Rule val rule = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "backups-test-${System.nanoTime()}").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** One phone, with a song under the given id. */
    private inner class Phone(name: String, songId: String) {
        val files = MutableStateFlow<PhoneFiles?>(PhoneFiles(name, mapOf(songId to StoredFile("Music/", "a.mp3", "A", "Artist", 1_000)), emptyMap()))
        val user = UserDataRepository(DataStoreFactory.create(UserDataSerializer, scope = scope) { File(dir, "$name.json") }, scope, files, { true })
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "$name.preferences_pb") }, scope)
        val backups = Backups(context.contentResolver, user, settings, files, scope)
    }

    private fun uri(name: String) = Uri.fromFile(File(dir, name))
    private fun <T> wait(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    @After fun cleanUp() { scope.cancel(); dir.deleteRecursively() }

    @Test fun fromOnePhoneToAnother() {
        val old = Phone("old", "t1")
        wait { old.user.updateAndGet { toggleLike("t1") to 0 }; old.settings.update { it.copy(crossfadeSec = 6) } }
        old.backups.save(uri("backup.json"))
        assertEquals("Backup saved", wait { old.backups.messages.first() })

        val new = Phone("new", "t7")
        new.backups.open(uri("backup.json"))
        val question = wait { new.backups.question.filterNotNull().first() }
        assertEquals(RestoreSummary(playlists = 0, liked = 1, missing = 0), question.summary)
        assertEquals(Settings(), wait { new.settings.current() }) // Nothing before the answer.
        rule.setContent { OffstreamTheme { RestoreQuestion(new.backups) } }
        rule.onNodeWithText("Restore").performClick()
        assertEquals("Restored", wait { new.backups.messages.first() })
        assertNull(new.backups.question.value)
        assertEquals(listOf("t7"), wait { new.user.current() }?.likedTrackIds)
        assertEquals(6, wait { new.settings.current() }?.crossfadeSec)
    }

    /** Android's picker makes an empty file, or the user chose an older backup to write over. */
    @Test fun nothingToWrite_onlyRemovesAnEmptyFile() {
        val deleted = mutableListOf<Uri>()
        val (empty, older) = File(dir, "new.json") to File(dir, "older.json")
        empty.createNewFile()
        older.writeText("a good backup")
        for (file in listOf(empty, older)) assertFalse(context.contentResolver.write(Uri.fromFile(file), null) { deleted += it })
        assertEquals(listOf(Uri.fromFile(empty)), deleted)
        assertEquals("a good backup", older.readText())
        assertTrue(context.contentResolver.write(Uri.fromFile(older), byteArrayOf(1)) { deleted += it })
        assertEquals(1, deleted.size)
    }

    @Test fun otherFiles_sayWhatTheyAre() {
        val phone = Phone("phone", "t1")
        File(dir, "text.json").writeText("Dear diary")
        File(dir, "later.json").writeText("""{"app":"offstream","format":9}""")
        for ((name, message) in listOf(
            "text.json" to "This isn’t an Offstream backup", "later.json" to "This backup is from a newer version of Offstream", "gone.json" to "This file can’t be opened",
        )) {
            phone.backups.open(uri(name))
            assertEquals(message, wait { phone.backups.messages.first() })
        }
        assertNull(phone.backups.question.value)
    }

    @Test fun aBackupThatFails_saysSo() {
        val phone = Phone("phone", "t1")
        phone.backups.save(uri("no such folder/backup.json"))
        assertTrue(wait { phone.backups.messages.first() }.startsWith("Couldn’t save"))
        assertFalse(File(dir, "no such folder").exists())
    }
}
