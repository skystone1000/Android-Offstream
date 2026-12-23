package com.skystone1000.offstream.ui.screens.video

import com.skystone1000.offstream.settings.BackgroundVideoMode.Pause
import com.skystone1000.offstream.settings.BackgroundVideoMode.PictureInPicture
import com.skystone1000.offstream.settings.BackgroundVideoMode.PlayAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundActionTest {
    @Test fun notPlaying_none() = assertEquals(BackgroundAction.None, backgroundAction(Pause, isPlaying = false, inPip = false, pipSupported = true))
    @Test fun inPip_none() = assertEquals(BackgroundAction.None, backgroundAction(PictureInPicture, true, inPip = true, pipSupported = true))
    @Test fun pauseMode_pauses() = assertEquals(BackgroundAction.Pause, backgroundAction(Pause, true, false, true))
    @Test fun audioMode_keepsSound() = assertEquals(BackgroundAction.AudioOnly, backgroundAction(PlayAudio, true, false, true))
    @Test fun pipUnsupported_keepsSound() = assertEquals(BackgroundAction.AudioOnly, backgroundAction(PictureInPicture, true, false, false))
    @Test fun pipDismissed_keepsSound() = assertEquals(BackgroundAction.AudioOnly, backgroundAction(PictureInPicture, true, false, true))

    @Test fun backButton_onlyAudioModeKeepsPlaying() {
        assertFalse(pausesOnBack(PlayAudio))
        assertTrue(pausesOnBack(Pause))
        assertTrue(pausesOnBack(PictureInPicture))
    }
}
