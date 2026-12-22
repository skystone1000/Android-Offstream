package com.example.musify

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.musify.data.DemoMedia
import com.example.musify.data.model.Track
import com.example.musify.media.isExternalId
import com.example.musify.ui.pip.LocalPipHost

/** What can be done with a file on the phone outside the app. Each is null when it isn't possible for that item. */
class DeviceActions(val share: (Track) -> (() -> Unit)?, val delete: (Track) -> (() -> Unit)?)

/** Deleting needs Android's own confirmation, which exists from Android 11. */
private val canDelete = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

/** @param onDeleted called with the id and title once the user confirmed and the file is gone. */
@Composable
fun rememberDeviceActions(onDeleted: (id: String, title: String) -> Unit, onMessage: (String) -> Unit): DeviceActions {
    val context = LocalContext.current
    val deleted by rememberUpdatedState(onDeleted)
    val message by rememberUpdatedState(onMessage)
    val pip = LocalPipHost.current
    // The id and title. Saved, because Android may end the activity behind its dialog.
    var pending by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        pending?.takeIf { result.resultCode == Activity.RESULT_OK }?.let { (id, title) -> deleted(id, title) }
        pending = null
    }
    return remember(launcher, pip) {
        DeviceActions(
            share = { track -> { pip?.beforeOwnScreen(); context.share(track, message) }.takeIf { isOnPhone(track) } },
            delete = { track ->
                if (!canDelete || !isOnPhone(track)) null else {
                    {
                        pending = track.id to track.title
                        pip?.beforeOwnScreen()
                        val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(Uri.parse(track.uri)))
                        launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                    }
                }
            },
        )
    }
}

/** False for the demo pair, which lives inside the app, and for files that belong to another app. */
private fun isOnPhone(track: Track) = !DemoMedia.isDemo(track.id) && !isExternalId(track.id)

private fun Context.share(track: Track, onMessage: (String) -> Unit) {
    val uri = Uri.parse(track.uri)
    val send = Intent(Intent.ACTION_SEND)
        .setType(track.mimeType ?: if (track.isVideo) "video/*" else "audio/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newUri(contentResolver, track.title, uri) // Lets the share sheet show a preview.
    try {
        startActivity(Intent.createChooser(send, null))
    } catch (e: ActivityNotFoundException) {
        onMessage("No app can take this file")
    }
}
