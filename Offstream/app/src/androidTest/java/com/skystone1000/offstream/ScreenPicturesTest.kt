package com.skystone1000.offstream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.view.PixelCopy
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

private const val ENOUGH = 0.0001f
private const val VISIBLE = 16
private const val ATTEMPTS = 5

/**
 * Compares every page and sheet with a picture of it in `assets/screens`. After an intended change, `tools/screens.sh record`
 * makes new pictures. Only on the emulator that they were made on, because others draw text differently.
 */
class ScreenPicturesTest {
    @get:Rule val rule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val recording = InstrumentationRegistry.getArguments().getString("record") == "true"

    /** What `tools/screens.sh` fetches: new pictures, or those that differ. */
    private val results = File(context.filesDir, "screens")

    @Test fun pages_lookAsBefore() = lookAsBefore(ScreenCatalog.pages)
    @Test fun sheets_lookAsBefore() = lookAsBefore(ScreenCatalog.sheets)

    @SuppressLint("NewApi") // It asks for Android 16 in its first lines.
    private fun lookAsBefore(screens: Map<String, @Composable () -> Unit>) {
        val display = context.resources.displayMetrics
        assumeTrue("The pictures were made on the Medium Phone emulator with Android 16", Build.VERSION.SDK_INT == 36 && display.widthPixels == 1080 && display.densityDpi == 420)
        results.mkdirs()
        // Set anew for each attempt, so that everything that moves starts from the beginning.
        var shown by mutableStateOf(screens.keys.first() to 0)
        rule.mainClock.autoAdvance = false
        rule.setContent { InWindow(PHONE) { key(shown) { screens.getValue(shown.first)() } } }
        val faults = screens.keys.mapNotNull { name ->
            val file = name.replace(' ', '-') + ".png"
            val before = if (recording) null else picture(file)
            var last: Bitmap? = null
            var fault: String? = null
            // Fonts and covers arrive when they are ready, whatever the test's clock says.
            for (attempt in 1..ATTEMPTS) {
                shown = name to attempt
                rule.mainClock.advanceTimeBy(1_500)
                Thread.sleep(100L * attempt)
                rule.mainClock.advanceTimeBy(500)
                val now = settled()
                if (now == null) {
                    fault = "$name: nothing is drawn"
                    continue
                }
                val expected = if (recording) last else before
                last = now
                fault = when {
                    expected != null && difference(expected, now) <= ENOUGH -> null
                    recording -> "$name: never looks the same twice"
                    expected == null -> "$name: no picture"
                    else -> "$name: ${difference(expected, now) * 100} % is different"
                }
                if (fault == null || !recording && before == null) break
            }
            if ((fault == null) == recording) last?.let { save(it, file) }
            if (fault != null && before != null) save(before, file.replace(".png", ".before.png"))
            fault
        }
        assertTrue(faults.joinToString("\n", "\n"), faults.isEmpty())
    }

    /** The screen at half size, once it stops changing: a new window takes a moment to draw. Null if it stays empty. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun settled(): Bitmap? {
        var last: Bitmap? = null
        repeat(20) {
            val now = screen().let { it.copy(Bitmap.Config.ARGB_8888, false).scale(it.width / 2, it.height / 2) }
            if (!isBlank(now) && last != null && difference(last, now) == 0f) return now
            last = now
            Thread.sleep(50)
        }
        return last?.takeUnless(::isBlank)
    }

    /** The page, or the sheet or dialog in front of it, which has a window of its own. Compose's captureToImage would show what is behind that. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun screen(): Bitmap {
        val front = WindowInspector.getGlobalWindowViews().takeIf { it.size > 1 }?.last() ?: return rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        val copied = CompletableFuture<PixelCopy.Result>()
        PixelCopy.request(PixelCopy.Request.Builder.ofWindow(front).build(), Runnable::run, copied::complete)
        val result = copied.get(5, TimeUnit.SECONDS)
        check(result.status == PixelCopy.SUCCESS) { "Copying the window failed: ${result.status}" }
        return result.bitmap
    }

    private fun picture(file: String): Bitmap? = try {
        InstrumentationRegistry.getInstrumentation().context.assets.open("screens/$file").use(BitmapFactory::decodeStream)
    } catch (_: FileNotFoundException) {
        null
    }

    private fun save(bitmap: Bitmap, file: String) = File(results, file).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun blankPictures_areNoticed() {
        val picture = createBitmap(10, 10).apply { eraseColor(Color.WHITE) }
        assertTrue(isBlank(picture))
        picture.setPixel(3, 4, Color.BLACK)
        assertFalse(isBlank(picture))
    }

    @Test fun difference_isTheShareOfChangedPixels() {
        val black = createBitmap(10, 10).apply { eraseColor(Color.BLACK) }
        val changed = black.copy(Bitmap.Config.ARGB_8888, true).apply { setPixel(3, 4, Color.rgb(0, 0, 17)); setPixel(5, 5, Color.rgb(16, 16, 16)) }
        assertEquals(0f, difference(black, black), 0f)
        assertEquals(0.01f, difference(black, changed), 0f)
        assertEquals(1f, difference(black, createBitmap(10, 11)), 0f)
    }
}

/** The share of pixels that visibly differ, or 1 when the sizes do. */
fun difference(expected: Bitmap, actual: Bitmap): Float {
    if (expected.width != actual.width || expected.height != actual.height) return 1f
    val a = expected.pixels()
    val b = actual.pixels()
    fun differs(x: Int, y: Int) = listOf(Color.red(x) - Color.red(y), Color.green(x) - Color.green(y), Color.blue(x) - Color.blue(y)).any { abs(it) > VISIBLE }
    return a.indices.count { a[it] != b[it] && differs(a[it], b[it]) } / a.size.toFloat()
}

/** One color everywhere: then the picture was taken of the wrong thing, or too early. */
private fun isBlank(picture: Bitmap) = picture.pixels().let { all -> all.all { it == all[0] } }

private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
