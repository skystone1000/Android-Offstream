package com.skystone1000.offstream.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAccessTest {
    @Test fun api26_requestsReadExternalOnly() = assertEquals(listOf(READ_EXTERNAL_STORAGE), requiredPermissions(26))
    @Test fun api33_requestsAudioAndVideo() = assertEquals(listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO), requiredPermissions(33))
    @Test fun api34_addsVisualUserSelected() =
        assertEquals(listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED), requiredPermissions(34))

    @Test fun api32_readExternalGranted_isFull() = assertEquals(MediaAccess.Full, mediaAccess(32, setOf(READ_EXTERNAL_STORAGE)))
    @Test fun api34_allGranted_isFull() =
        assertEquals(MediaAccess.Full, mediaAccess(34, setOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)))
    @Test fun api34_onlyUserSelected_isPartialVideo() =
        assertEquals(MediaAccess.PartialVideo, mediaAccess(34, setOf(READ_MEDIA_VISUAL_USER_SELECTED)))
    @Test fun api34_audioPlusUserSelected_isPartialVideo() =
        assertEquals(MediaAccess.PartialVideo, mediaAccess(34, setOf(READ_MEDIA_AUDIO, READ_MEDIA_VISUAL_USER_SELECTED)))
    @Test fun api33_audioOnly() = assertEquals(MediaAccess.AudioOnly, mediaAccess(33, setOf(READ_MEDIA_AUDIO)))
    @Test fun api33_videoOnly() = assertEquals(MediaAccess.VideoOnly, mediaAccess(33, setOf(READ_MEDIA_VIDEO)))
    @Test fun nothingGranted_isNone() = assertEquals(MediaAccess.None, mediaAccess(36, emptySet()))

    @Test fun canReadAudio_partialVideoWithoutAudio_isFalse() = assertFalse(canReadAudio(34, setOf(READ_MEDIA_VISUAL_USER_SELECTED)))
    @Test fun canReadAudio_partialVideoWithAudio_isTrue() =
        assertTrue(canReadAudio(34, setOf(READ_MEDIA_AUDIO, READ_MEDIA_VISUAL_USER_SELECTED)))
    @Test fun canReadAudio_oldStoragePermission_isTrue() = assertTrue(canReadAudio(29, setOf(READ_EXTERNAL_STORAGE)))
}
