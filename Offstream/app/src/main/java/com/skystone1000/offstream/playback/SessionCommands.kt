package com.skystone1000.offstream.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/** What the app and [PlaybackService] say to each other beyond Media3's player commands. */
object OffstreamCommands {
    /** App to service: set the sleep timer. Argument [SLEEP_MINUTES]: minutes, -1 for the end of the track, 0 for off. */
    val SLEEP = SessionCommand("offstream.SLEEP", Bundle.EMPTY)
    const val SLEEP_MINUTES = "minutes"

    /**
     * Service to app: the item called [ERROR_TITLE] couldn't be played. A command of its own, because the player's
     * error is already gone by the time a controller hears of it when the service has moved on to the next item.
     */
    val ERROR = SessionCommand("offstream.ERROR", Bundle.EMPTY)
    const val ERROR_TITLE = "title"

    /** App to service: play the queue it is bringing back in this [ORDER], the one it was shuffled in last time. */
    val SHUFFLE_ORDER = SessionCommand("offstream.SHUFFLE_ORDER", Bundle.EMPTY)
    const val ORDER = "order"

    /**
     * App to service: turn the sound off or on, by [MUTED]. The service alone sets the player's volume, because
     * leveling changes it too.
     */
    val MUTE = SessionCommand("offstream.MUTE", Bundle.EMPTY)
    const val MUTED = "muted"

    /** Only Offstream itself may send and get these. */
    val ALL = listOf(SLEEP, ERROR, SHUFFLE_ORDER, MUTE)

    // Session extras. SLEEP_MINUTES is there too, for the option that is on.
    const val SLEEP_ENDS_AT = "sleepEndsAtMs"
    const val AUDIO_SESSION_ID = "audioSessionId"
}

fun SleepOption.toMinutes(): Int = when (this) {
    is SleepOption.Minutes -> value
    SleepOption.EndOfTrack -> -1
    SleepOption.Off -> 0
}

fun sleepOption(minutes: Int): SleepOption = when {
    minutes < 0 -> SleepOption.EndOfTrack
    minutes == 0 -> SleepOption.Off
    else -> SleepOption.Minutes(minutes)
}
