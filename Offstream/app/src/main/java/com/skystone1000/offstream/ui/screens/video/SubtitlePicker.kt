package com.skystone1000.offstream.ui.screens.video

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.media.ExternalMedia
import com.skystone1000.offstream.media.SubtitleFile
import com.skystone1000.offstream.media.folderDocumentId
import com.skystone1000.offstream.media.subtitleFile
import com.skystone1000.offstream.media.withDetails
import com.skystone1000.offstream.ui.pip.LocalPipHost
import com.skystone1000.offstream.userdata.StoredSubtitle
import kotlinx.coroutines.launch

private const val PHONE_STORAGE = "com.android.externalstorage.documents"

/** The subtitle files the user added to the current video, and how to add and remove them. */
class SubtitleActions(val picked: List<SubtitleFile>, val add: () -> Unit, val remove: (uri: String) -> Unit)

/**
 * Opens Android's file picker for a subtitle file of [video], next to the video. The video waits meanwhile. Android's
 * picker can't be asked for subtitles only, because it doesn't know most of their types; the name decides.
 *
 * @param onPicked called with the video's id and a file that Offstream may read from now on, also after a restart.
 */
@OptIn(UnstableApi::class)
@Composable
fun rememberSubtitlePicker(player: Player?, onPicked: (videoId: String, StoredSubtitle) -> Unit, onMessage: (String) -> Unit): (Video) -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val pip = LocalPipHost.current
    val currentPlayer by rememberUpdatedState(player)
    val picked by rememberUpdatedState(onPicked)
    val message by rememberUpdatedState(onMessage)
    // Saved, because Android may end the activity behind its picker.
    var videoId by rememberSaveable { mutableStateOf<String?>(null) }
    var playOn by rememberSaveable { mutableStateOf(false) }

    fun finish() {
        videoId = null
        if (playOn) currentPlayer?.play()
        playOn = false
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = videoId
        val uri = result.data?.data?.takeIf { result.resultCode == Activity.RESULT_OK }
        if (id == null || uri == null) {
            finish()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val name = ExternalMedia(uri.toString(), null, null).withDetails(resolver).displayName.orEmpty()
            if (subtitleFile(uri.toString(), name, picked = true) == null) {
                message("Offstream can't read this file. Choose an .srt, .vtt, .ass or .ssa file.")
            } else {
                try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    picked(id, StoredSubtitle(uri.toString(), name))
                } catch (e: SecurityException) {
                    Log.d("SubtitlePicker", "Can't keep $uri: ${e.message}")
                    message("Offstream can't keep this file. Copy it to the phone and choose it there.")
                }
            }
            finish()
        }
    }
    return { video ->
        videoId = video.id
        playOn = !Util.shouldShowPlayButton(currentPlayer) // Not for a video that has ended.
        currentPlayer?.pause()
        pip?.beforeOwnScreen()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(PHONE_STORAGE, folderDocumentId(video.folder)))
        try {
            launcher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            message("This phone has no app to choose files with")
            finish()
        }
    }
}
