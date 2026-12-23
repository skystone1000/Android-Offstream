package com.skystone1000.offstream.playback

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.skystone1000.offstream.media.ArtworkLoader
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gives the notification and the lock screen the same covers and video frames as the app. */
@OptIn(UnstableApi::class)
class ArtworkBitmapLoader(private val artwork: ArtworkLoader, private val scope: CoroutineScope) : BitmapLoader {
    override fun supportsMimeType(mimeType: String) = Util.isBitmapFactorySupportedMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray) = future {
        withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(data, 0, data.size) }
    }

    override fun loadBitmap(uri: Uri) = future { artwork.load(uri.toString(), SIZE_PX)?.asAndroidBitmap() }

    private fun future(load: suspend () -> Bitmap?): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            val bitmap = load()
            if (bitmap != null) future.set(bitmap) else future.setException(IOException("No artwork"))
        }
        return future
    }

    private companion object {
        const val SIZE_PX = 512
    }
}
