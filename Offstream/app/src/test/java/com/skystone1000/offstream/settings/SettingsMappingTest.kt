package com.skystone1000.offstream.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsMappingTest {
    private fun roundTrip(s: Settings) = mutablePreferencesOf().also { it.write(s) }.toSettings()

    @Test fun emptyPreferences_giveDefaults() = assertEquals(Settings(), emptyPreferences().toSettings())

    @Test fun unknownBackgroundMode_fallsBackToPictureInPicture() = assertEquals(
        BackgroundVideoMode.PictureInPicture,
        mutablePreferencesOf(stringPreferencesKey("background_video") to "Hologram").toSettings().backgroundVideo,
    )

    @Test fun excludedFolders_roundTrip() {
        val s = Settings(excludedFolders = setOf("Demo/", "Music/Rock/"))
        assertEquals(s, roundTrip(s))
    }

    @Test fun minDuration_roundTrip() = assertEquals(0, roundTrip(Settings(minTrackDurationSec = 0)).minTrackDurationSec)

    @Test fun unknownCrossfade_isOff() = assertEquals(0, mutablePreferencesOf(intPreferencesKey("crossfade_sec") to 7).toSettings().crossfadeSec)

    @Test fun everythingElse_roundTrip() {
        val s = Settings(BackgroundVideoMode.Pause, resumeVideos = false, levelVolume = true, crossfadeSec = 6)
        assertEquals(s, roundTrip(s))
    }

    /** Settings are moved to a new phone, where nobody has turned the media permission down yet. Older versions kept that with them. */
    @Test fun turnedDownPermission_isNotASetting() {
        assertEquals(Settings(), mutablePreferencesOf(booleanPreferencesKey("asked_for_media") to true).toSettings())
        assertFalse(Settings::class.java.declaredFields.any { it.name == "askedForMedia" })
    }
}
