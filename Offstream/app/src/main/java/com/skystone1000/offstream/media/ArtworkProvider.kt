package com.skystone1000.offstream.media

import android.content.ContentProvider
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.compose.ui.graphics.asAndroidBitmap
import com.skystone1000.offstream.appContainer
import com.skystone1000.offstream.data.DemoMedia
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.runBlocking

private val MEDIA_URI = Regex("content://media/external/(audio|video)/media/(\\d+)(?:#(\\d+))?")
private val MEDIA_PATH = Regex("(audio|video)/(\\d+)(?:-(\\d+))?")
private const val DEMO_SONG_PATH = "demo/song"
private const val DEMO_VIDEO_PATH = "demo/video"

/** The place of a cover in [ArtworkProvider], from the uri of the file it's in. Null for files of other apps. */
fun artworkPath(artworkUri: String, packageName: String): String? = MEDIA_URI.matchEntire(artworkUri)?.destructured?.let { (kind, id, changed) -> "$kind/$id" + if (changed.isEmpty()) "" else "-$changed" }
    ?: when (artworkUri) {
        DemoMedia.audio(packageName).uri -> DEMO_SONG_PATH
        DemoMedia.video(packageName).uri -> DEMO_VIDEO_PATH
        else -> null
    }

/** The way back from [artworkPath]. Null for a path that isn't one of its own. */
fun mediaUriOf(path: String, packageName: String): String? = when (path) {
    DEMO_SONG_PATH -> DemoMedia.audio(packageName).uri
    DEMO_VIDEO_PATH -> DemoMedia.video(packageName).uri
    else -> MEDIA_PATH.matchEntire(path)?.destructured?.let { (kind, id, changed) -> "content://media/external/$kind/media/$id" + if (changed.isEmpty()) "" else "#$changed" }
}

/** Covers tell what music someone has, so only Offstream, Android itself and Android Auto get them. */
fun mayReadArtwork(callingPackage: String?, uid: Int, ownUid: Int): Boolean =
    uid == ownUid || uid == Process.SYSTEM_UID || callingPackage == "com.android.systemui" || callingPackage == "com.google.android.projection.gearhead"

/** Gives a car the covers of the songs in its lists. Read-only. */
class ArtworkProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        // Android has checked that callingPackage is who is calling.
        if (!mayReadArtwork(callingPackage, Binder.getCallingUid(), Process.myUid())) throw SecurityException("Offstream's covers are private")
        if (mode != "r") throw SecurityException("Covers can't be changed")
        val context = context ?: throw FileNotFoundException()
        val mediaUri = mediaUriOf(uri.path.orEmpty().removePrefix("/"), context.packageName) ?: throw FileNotFoundException()
        // Callers wait here on a thread of their own, never on the main one.
        val cover = runBlocking { context.appContainer?.artwork?.load(mediaUri, SIZE_PX) } ?: throw FileNotFoundException()
        return openPipeHelper(uri, "image/jpeg", null, cover.asAndroidBitmap()) { output, _, _, _, bitmap ->
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(output).use { bitmap?.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            } catch (_: IOException) {
                // The reader left early.
            }
        }
    }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sortOrder: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0

    companion object {
        private const val SIZE_PX = 320
        fun authority(packageName: String) = "$packageName.artwork"
    }
}
