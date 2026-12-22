package com.example.musify.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import com.example.musify.appContainer
import com.example.musify.media.hasSomethingToPlay
import kotlinx.coroutines.launch

/**
 * Play buttons of headsets, the system and the widget, after the app was closed. Starts the service only when there is
 * something to play: Android ends an app that starts a service this way and then has no notification to show.
 */
@OptIn(UnstableApi::class)
class PlayButtonReceiver : MediaButtonReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val container = context.appContainer ?: return
        val pending = goAsync()
        container.scope.launch {
            try {
                if (container.hasSomethingToPlay()) handleIntentAndMaybeStartTheService(context, intent)
            } finally {
                pending.finish()
            }
        }
    }
}
