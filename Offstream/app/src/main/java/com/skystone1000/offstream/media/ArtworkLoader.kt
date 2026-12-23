package com.skystone1000.offstream.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import android.util.Size
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.skystone1000.offstream.appContainer
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.theme.ArtSwatch
import com.skystone1000.offstream.ui.theme.pickArtColor
import com.skystone1000.offstream.ui.theme.readableBackdrop
import java.io.IOException
import java.util.Collections
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

/** Covers embedded in songs and frames of videos, by the item's uri (see [artworkUriOf]), with an in-memory cache. */
@OptIn(ExperimentalCoroutinesApi::class)
class ArtworkLoader(
    private val context: Context,
    maxBytes: Int = 32 * 1024 * 1024,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4),
) {
    private val cache = object : LruCache<String, ImageBitmap>(maxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }

    private val colors = LruCache<String, Color>(500)

    /** Items without artwork, so scrolling past them doesn't open their files again. */
    private val withoutArtwork: MutableSet<String> = Collections.synchronizedSet(HashSet())

    fun cached(uri: String, sizePx: Int): ImageBitmap? = cache.get(key(uri, sizePx))

    suspend fun load(uri: String, sizePx: Int): ImageBitmap? {
        cached(uri, sizePx)?.let { return it }
        if (uri in withoutArtwork) return null
        return withContext(dispatcher) {
            cached(uri, sizePx) ?: try {
                val bitmap = read(Uri.parse(uri).buildUpon().fragment(null).build(), sizePx)?.asImageBitmap()
                if (bitmap != null) cache.put(key(uri, sizePx), bitmap) else withoutArtwork += uri
                bitmap
            } catch (e: SecurityException) {
                null // Not remembered: it works once access is granted.
            } catch (e: IOException) {
                withoutArtwork += uri
                null
            } catch (e: RuntimeException) {
                // MediaMetadataRetriever and the providers throw plain runtime exceptions for files they can't read.
                Log.d(TAG, "No artwork in $uri: ${e.message}")
                withoutArtwork += uri
                null
            }
        }
    }

    /** The color that stands for the artwork of [uri], or null when it has none. */
    suspend fun color(uri: String): Color? {
        colors.get(uri)?.let { return it }
        val artwork = load(uri, ArtworkSize.ROW) ?: return null
        val color = withContext(dispatcher) {
            val original = artwork.asAndroidBitmap()
            // Palette reads the pixels, which only a bitmap in ordinary memory allows.
            val bitmap = if (original.config == Bitmap.Config.HARDWARE) original.copy(Bitmap.Config.ARGB_8888, false) else original
            // Without its filters, because those leave nothing of a black or white cover.
            val swatches = Palette.from(bitmap).clearFilters().generate().swatches
            pickArtColor(swatches.map { ArtSwatch(Color(it.rgb), it.population, vibrant = it.hsl[1] >= 0.35f && it.hsl[2] in 0.15f..0.85f) })
        }
        return color?.also { colors.put(uri, it) }
    }

    fun cachedColor(uri: String): Color? = colors.get(uri)

    private fun read(uri: Uri, sizePx: Int): Bitmap? = when {
        uri.scheme != "content" -> frameOrCover(uri, sizePx)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.authority == MediaStore.AUTHORITY ->
            context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        uri.authority == MediaStore.AUTHORITY && "video" in uri.pathSegments -> legacyVideoThumbnail(uri)
        else -> frameOrCover(uri, sizePx)
    }

    @Suppress("DEPRECATION") // The replacement, loadThumbnail, needs Android 10.
    private fun legacyVideoThumbnail(uri: Uri): Bitmap? = MediaStore.Video.Thumbnails.getThumbnail(
        context.contentResolver, ContentUris.parseId(uri), MediaStore.Video.Thumbnails.MINI_KIND, null,
    )

    /** Reads the file itself: the bundled demo files, files from other apps, and songs before Android 10. */
    private fun frameOrCover(uri: Uri, sizePx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture?.let { return decode(it, sizePx) }
            val width = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: return null
            val height = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: return null
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return retriever.frameAtTime
            val scale = (sizePx.toFloat() / maxOf(width, height)).coerceAtMost(1f)
            return retriever.getScaledFrameAtTime(
                FRAME_TIME_US, MediaMetadataRetriever.OPTION_CLOSEST,
                (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1),
            )
        } finally {
            retriever.release()
        }
    }

    private fun MediaMetadataRetriever.number(key: Int) = extractMetadata(key)?.toIntOrNull()?.takeIf { it > 0 }

    private fun decode(bytes: ByteArray, sizePx: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= sizePx) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun key(uri: String, sizePx: Int) = "$uri@$sizePx"

    private companion object {
        const val TAG = "ArtworkLoader"
        const val FRAME_TIME_US = 1_000_000L
    }
}

/** The artwork of [uri], or null while it loads and when there is none. Starts with the small one of the lists if that is there already. */
@Composable
fun rememberArtwork(uri: String?, sizePx: Int): ImageBitmap? {
    if (uri == null) return null
    val loader = LocalContext.current.appContainer?.artwork ?: return null
    val artwork by produceState(loader.cached(uri, sizePx) ?: loader.cached(uri, ArtworkSize.ROW), uri, sizePx) { value = loader.load(uri, sizePx) }
    return artwork
}

/**
 * A background in the color of a cover, dark enough to read text on. It's made from [fallback] until the first cover
 * was read, and for items without one. When the item changes, the old color stays until the new one can fade in.
 */
@Composable
fun rememberBackdrop(artworkUri: String?, fallback: Color): Color {
    val loader = LocalContext.current.appContainer?.artwork
    val cover by produceState(artworkUri?.let { loader?.cachedColor(it) }, artworkUri, loader) {
        value = artworkUri?.let { loader?.color(it) }
    }
    val target = remember(cover, fallback) { readableBackdrop(cover ?: fallback) }
    return animateColorAsState(target, tween(300), label = "backdrop").value
}
