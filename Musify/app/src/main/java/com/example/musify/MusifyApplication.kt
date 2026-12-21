package com.example.musify

import android.app.Application
import android.content.Context

class MusifyApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** The app's [AppContainer], or null where there is no real application (Compose previews). */
val Context.appContainer: AppContainer? get() = (applicationContext as? MusifyApplication)?.container
