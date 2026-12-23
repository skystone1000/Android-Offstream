package com.skystone1000.offstream

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.tags.CoverEdit
import com.skystone1000.offstream.media.tags.EditedSong
import com.skystone1000.offstream.media.tags.SongEditing
import com.skystone1000.offstream.media.tags.TagEdit
import com.skystone1000.offstream.ui.components.ButtonVariant
import com.skystone1000.offstream.ui.components.ConfirmDialog
import com.skystone1000.offstream.ui.components.EditTagsSheet
import com.skystone1000.offstream.ui.components.FormCover
import com.skystone1000.offstream.ui.components.TagField
import com.skystone1000.offstream.ui.components.TagForm
import com.skystone1000.offstream.ui.components.albumForm
import com.skystone1000.offstream.ui.components.songForm
import com.skystone1000.offstream.ui.pip.LocalPipHost
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Changing a song of another app needs Android's question, which exists from Android 11. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
private val hasWriteRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

/** By what Android calls the formats whose tags Offstream can write. What is really in the file only shows when it is opened. */
private val EDITABLE_TYPES = setOf("audio/mpeg", "audio/mp3", "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/flac", "audio/x-flac")

fun canEdit(track: Track) = hasWriteRequest && !track.isVideo && isOnPhone(track) && track.mimeType in EDITABLE_TYPES

/** Asks Android whether Offstream may write to songs, then calls [onAllowed]. A no needs no answer. */
@Composable
private fun rememberWriteRequest(onAllowed: () -> Unit): (uris: List<String>) -> Unit {
    val resolver = LocalContext.current.contentResolver
    val pip = LocalPipHost.current
    val allowed by rememberUpdatedState(onAllowed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { if (it.resultCode == Activity.RESULT_OK) allowed() }
    return remember(launcher, pip) {
        { uris ->
            if (hasWriteRequest) {
                pip?.beforeOwnScreen()
                launcher.launch(IntentSenderRequest.Builder(MediaStore.createWriteRequest(resolver, uris.map(Uri::parse)).intentSender).build())
            }
        }
    }
}

/**
 * The edit form for [tracks]: one song, or the songs of [album], of which the settings hide the last [hidden]. It stays open behind Android's question, so that a no loses nothing. What was
 * typed and picked is saved, because Android may end the activity behind its own screens.
 */
@Composable
fun EditTags(tracks: List<Track>, album: MediaCollection?, hidden: Int, editing: SongEditing, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pip = LocalPipHost.current
    val old = remember { if (album != null) albumForm(album.title, tracks) else songForm(tracks.single()) }
    val fields = TagField.entries.filter { old[it] != null }.associateWith { field -> key(field) { rememberTextFieldState(old[field].orEmpty()) } }
    val new = TagForm(
        fields[TagField.Title]?.text?.toString(), fields[TagField.Artist]?.text?.toString(), fields[TagField.Album]?.text?.toString(),
        fields[TagField.TrackNumber]?.text?.toString(), fields[TagField.Year]?.text?.toString(), fields[TagField.Genre]?.text?.toString(),
    )
    var isRemoved by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) } // The path of a copy.
    val pickedCover by produceState<ImageBitmap?>(null, picked) {
        value = picked?.let { path -> withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() } }
    }
    val first = album?.artworkUri ?: tracks.first().artworkUri
    val hasCover by produceState(false, tracks) { value = withContext(Dispatchers.IO) { tracks.any { context.hasOwnCover(it) } } }

    val changes = new.changes(old)
    val errors = new.errors(old)
    val ask = rememberWriteRequest {
        if (!hasWriteRequest) return@rememberWriteRequest
        val cover = when (val path = picked) {
            null -> if (isRemoved) CoverEdit.Remove else CoverEdit.Keep
            else -> try {
                CoverEdit.Replace(File(path).readBytes())
            } catch (e: IOException) {
                picked = null // Android may empty the cache at any time.
                onMessage("The cover is gone. Please pick it again.")
                return@rememberWriteRequest
            }
        }
        editing.save(tracks, changes.copy(cover = cover))
        onDismiss()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && hasWriteRequest) scope.launch {
            val copy = withContext(Dispatchers.IO) { context.coverFrom(uri) }
            if (copy == null) onMessage("This picture can’t be opened") else picked = copy
        }
    }
    EditTagsSheet(
        songs = if (album != null) tracks.size else null,
        hidden = hidden,
        cover = FormCover(first.takeUnless { isRemoved }, (album?.color ?: tracks.first().color), pickedCover),
        fields = fields,
        errors = errors,
        canSave = errors.isEmpty() && (changes != TagEdit() || picked != null || isRemoved),
        onChangeCover = {
            pip?.beforeOwnScreen()
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemoveCover = { picked = null; isRemoved = hasCover }.takeIf { picked != null || (hasCover && !isRemoved) },
        onSave = { ask(tracks.map { it.uri }) },
        onDismiss = onDismiss,
    )
}

/** Whether the file itself has a cover. Android also shows a picture that lies in the song's folder, which an edit can't remove. */
private fun Context.hasOwnCover(track: Track): Boolean {
    val reader = MediaMetadataRetriever()
    return try {
        reader.setDataSource(this, track.uri.toUri())
        reader.embeddedPicture != null
    } catch (e: RuntimeException) { // It throws all kinds of them for files that it can't read.
        false
    } finally {
        reader.release()
    }
}

private const val COVER_PX = 1_000

/** Saves a square copy of a picture, as large as a cover needs to be. Gives its path, or null when it can't be read. */
@RequiresApi(Build.VERSION_CODES.R)
private fun Context.coverFrom(picture: Uri): String? = try {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, picture)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val side = minOf(info.size.width, info.size.height)
        if (side > COVER_PX) decoder.setTargetSize(
            (info.size.width.toLong() * COVER_PX / side).toInt(), (info.size.height.toLong() * COVER_PX / side).toInt(),
        )
    }
    val side = minOf(bitmap.width, bitmap.height)
    val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
    val jpeg = ByteArrayOutputStream().also { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    val dir = File(cacheDir, "covers").apply { mkdirs() }
    dir.listFiles().orEmpty().forEach { it.delete() } // Only the last one is ever needed.
    File(dir, "${System.currentTimeMillis()}.jpg").apply { writeBytes(jpeg) }.path
} catch (e: IOException) {
    null
} catch (e: SecurityException) {
    null
}

/** After an edit that didn't get to its end: offers to put the old file back. After a no, it asks again after the next edit or at the next start. */
@Composable
fun RestoreEdits(editing: SongEditing, songs: List<EditedSong>) {
    val ask = rememberWriteRequest { if (hasWriteRequest) editing.restore() }
    if (songs.isEmpty()) return
    val one = songs.singleOrNull()
    ConfirmDialog(
        if (one != null) "Restore “${one.title}”?" else "Restore ${songs.size} songs?",
        if (one != null) "Editing this song was interrupted, so its file may be damaged. Offstream kept a copy from before the edit."
        else "Editing these songs was interrupted, so their files may be damaged. Offstream kept copies from before the edit.",
        "Restore", onConfirm = { ask(songs.map { it.uri }) }, onDismiss = editing::notNow, variant = ButtonVariant.Primary, cancelLabel = "Not now",
    )
}
