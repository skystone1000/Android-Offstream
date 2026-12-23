package com.skystone1000.offstream

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.settings.SettingsRepository
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.ConfirmDialog
import com.skystone1000.offstream.ui.components.Missing
import com.skystone1000.offstream.ui.pip.LocalPipHost
import com.skystone1000.offstream.userdata.Backup
import com.skystone1000.offstream.userdata.BackupResult
import com.skystone1000.offstream.userdata.PhoneFiles
import com.skystone1000.offstream.userdata.RestoreSummary
import com.skystone1000.offstream.userdata.UserDataRepository
import com.skystone1000.offstream.userdata.forPhone
import com.skystone1000.offstream.userdata.readBackup
import com.skystone1000.offstream.userdata.summary
import com.skystone1000.offstream.userdata.writeBackup
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "Backups"

/** Saves and restores what the user did and chose, in files that they pick. It goes on when the app's screen is closed. */
class Backups(
    private val resolver: ContentResolver, private val user: UserDataRepository, private val settings: SettingsRepository,
    private val phone: StateFlow<PhoneFiles?>, private val scope: CoroutineScope,
) {
    class Question(val backup: Backup, val summary: RestoreSummary)

    private val texts = Channel<String>(Channel.UNLIMITED)
    val messages: Flow<String> = texts.receiveAsFlow()

    private val asked = MutableStateFlow<Question?>(null)

    /** A backup that was opened and waits for the user's yes. */
    val question: StateFlow<Question?> = asked.asStateFlow()

    fun save(file: Uri) {
        scope.launch {
            val isSaved = withContext(Dispatchers.IO) {
                val (user, settings) = user.current() to settings.current()
                resolver.write(file, if (user == null || settings == null) null else writeBackup(user, settings, System.currentTimeMillis()))
            }
            texts.send(if (isSaved) "Backup saved" else COULD_NOT_SAVE)
        }
    }

    fun open(file: Uri) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { resolver.read(file) { readBackup(it) } }
            when (result) {
                null -> texts.send(CANNOT_OPEN)
                BackupResult.NotABackup -> texts.send("This isn’t an Offstream backup")
                BackupResult.TooNew -> texts.send("This backup is from a newer version of Offstream")
                is BackupResult.Ok -> asked.value = withContext(Dispatchers.Default) {
                    phone.value.let { Question(result.backup, result.backup.user.forPhone(it).summary(it)) }
                }
            }
        }
    }

    fun restore(backup: Backup) {
        asked.value = null
        scope.launch {
            val isRestored = user.restore(backup.user) && settings.update { backup.settings }
            texts.send(if (isRestored) "Restored" else COULD_NOT_SAVE)
        }
    }

    fun notNow() { asked.value = null }
}

internal const val CANNOT_OPEN = "This file can’t be opened"

/** What [use] makes of the file, or null when it can't be read. The app behind the file may be another one, and throw anything. */
internal fun <T : Any> ContentResolver.read(file: Uri, use: (InputStream) -> T): T? = try {
    openInputStream(file)?.use(use)
} catch (e: IOException) {
    Log.w(TAG, "Couldn't read $file", e)
    null
} catch (e: RuntimeException) {
    Log.w(TAG, "Couldn't read $file", e)
    null
}

/**
 * False when it couldn't be written, or when there is nothing to write ([bytes] is null). Then what is left is deleted: the half that was written, or the
 * empty file that Android's picker made. A file that has something in it and wasn't touched stays, for example an older backup.
 */
internal fun ContentResolver.write(file: Uri, bytes: ByteArray?, delete: (Uri) -> Unit = { DocumentsContract.deleteDocument(this, it) }): Boolean {
    var isTouched = false
    if (bytes != null) try {
        (openOutputStream(file, "wt") ?: throw FileNotFoundException("$file")).use { isTouched = true; it.write(bytes) }
        return true
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't write $file", e)
    } catch (e: RuntimeException) {
        Log.w(TAG, "Couldn't write $file", e)
    }
    try {
        if (isTouched || openInputStream(file)?.use { it.read() < 0 } == true) delete(file)
    } catch (e: IOException) {
        Log.d(TAG, "Couldn't delete $file", e)
    } catch (e: RuntimeException) {
        Log.d(TAG, "Couldn't delete $file", e)
    }
    return false
}

class BackupActions(val save: () -> Unit, val restore: () -> Unit)

/**
 * Opens Android's file picker to save or restore a backup. It belongs above the pages: Android may end the activity
 * behind its picker, and hands over the file when this is there again.
 */
@Composable
fun rememberBackupActions(backups: Backups, onMessage: (String) -> Unit): BackupActions {
    val launch = rememberPickerLaunch(onMessage)
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { if (it != null) backups.save(it) }
    // Not only JSON: a file that came by mail or chat may have lost its type.
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) backups.open(it) }
    return BackupActions(save = { launch { saver.launch("Offstream backup ${LocalDate.now()}.json") } }, restore = { launch { opener.launch(arrayOf("*/*")) } })
}

/** Runs what opens Android's file picker, and says so when the phone has none. */
@Composable
internal fun rememberPickerLaunch(onMessage: (String) -> Unit): (open: () -> Unit) -> Unit {
    val pip = LocalPipHost.current
    val message by rememberUpdatedState(onMessage)
    return { open ->
        pip?.beforeOwnScreen()
        try {
            open()
        } catch (_: ActivityNotFoundException) {
            message("This phone has no app to choose files with")
        }
    }
}

/** Asks before a backup is added. */
@Composable
fun RestoreQuestion(backups: Backups) {
    val question = backups.question.collectAsStateWithLifecycle().value ?: return
    val date = DateFormat.getDateInstance(DateFormat.LONG).format(Date(question.backup.createdAtMs))
    ConfirmDialog(
        "Restore this backup?", restoreText(date, question.summary), "Restore", onConfirm = { backups.restore(question.backup) }, onDismiss = backups::notNow, variant = ButtonVariant.Primary,
    )
}

internal fun restoreText(date: String, summary: RestoreSummary): String {
    val what = listOfNotNull(summary.playlists.counted("playlist").takeIf { summary.playlists > 0 }, "%,d liked".format(summary.liked).takeIf { summary.liked > 0 })
    val missing = Missing(summary.missing, summary.missingVideos)
    return listOfNotNull(
        if (what.isEmpty()) "From $date, without playlists or likes." else "From $date: ${what.joinToString(" and ")}.",
        "${missing.line} yet. ${if (missing.count == 1) "It shows up once you copy it." else "They show up once you copy them."}".takeIf { missing.count > 0 },
        "What you have now stays. Only your settings are replaced.",
    ).joinToString("\n\n")
}
