package com.skystone1000.offstream

import android.app.Application
import android.content.Context

class OffstreamApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** The app's [AppContainer], or null where there is no real application (Compose previews). */
val Context.appContainer: AppContainer? get() = (applicationContext as? OffstreamApplication)?.container
