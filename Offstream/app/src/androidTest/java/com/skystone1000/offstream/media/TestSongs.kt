package com.skystone1000.offstream.media

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore.Audio.Media
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Songs in the phone's library that belong to the test, so Android asks nothing when they are changed. They are deleted at the end. */
class TestSongs : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resolver = instrumentation.targetContext.contentResolver
    private val songs = ArrayList<Uri>()

    fun asset(name: String): ByteArray = instrumentation.context.assets.open(name).use { it.readBytes() }

    fun add(asset: String, type: String, bytes: ByteArray = asset(asset)): Uri {
        val values = ContentValues().apply {
            put(Media.DISPLAY_NAME, "offstream-test-${System.nanoTime()}.${asset.substringAfterLast('.')}")
            put(Media.MIME_TYPE, type)
            put(Media.RELATIVE_PATH, "Music/OffstreamTest")
            put(Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(Media.EXTERNAL_CONTENT_URI, values)).also(songs::add)
        resolver.openOutputStream(uri)!!.use { it.write(bytes) }
        resolver.update(uri, ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    override fun after() = songs.forEach { resolver.delete(it, null, null) }
}
