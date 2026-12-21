package com.example.musify

import android.app.Application
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.musify.media.ArtworkLoader
import com.example.musify.media.LocalMediaLibrary
import com.example.musify.media.MediaStoreScanner
import com.example.musify.settings.SettingsRepository
import com.example.musify.userdata.UserData
import com.example.musify.userdata.UserDataRepository
import com.example.musify.userdata.UserDataSerializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filterNotNull

/** The app's long-lived objects, made once per process and shared by the UI and the playback service. */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsRepository(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) { app.preferencesDataStoreFile("settings") },
        scope,
    )

    val userData = UserDataRepository(
        DataStoreFactory.create(UserDataSerializer, ReplaceFileCorruptionHandler { UserData() }) { app.dataStoreFile("userdata.json") },
        scope,
    )

    val library = LocalMediaLibrary(
        MediaStoreScanner(app.contentResolver), app.contentResolver, app.packageName, settings.settings.filterNotNull(), scope,
    )

    val artwork = ArtworkLoader(app)
}
