package com.skystone1000.offstream.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.skystone1000.offstream.AppContainer
import com.skystone1000.offstream.MainActivity
import com.skystone1000.offstream.R
import com.skystone1000.offstream.appContainer
import com.skystone1000.offstream.data.model.paletteColor
import com.skystone1000.offstream.playback.PlayButtonReceiver
import com.skystone1000.offstream.ui.components.ArtworkSize
import com.skystone1000.offstream.ui.theme.readableBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A widget's pictures have a size limit. */
private const val COVER_PX = 256
private const val COVER_RADIUS_DP = 12f
private const val WIDE_COVER_DP = 60f
private const val TALL_COVER_DP = 80f

/** Three 48 dp buttons with 28 dp between them, and the space around them. */
private const val TALL_WIDTH_DP = 232f

/** 20 Home-screen widget: what is playing, or the last queue, with its buttons. [AppContainer] keeps it up to date. */
class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        val button = WidgetButton.entries.find { it.name == intent.action } ?: return super.onReceive(context, intent)
        // If the player is gone, the app has just been started for this, and draws the widget without these buttons.
        context.appContainer?.widgetButtons?.tryEmit(button)
    }

    private fun refresh(context: Context) {
        val container = context.appContainer ?: return
        val pending = goAsync()
        container.scope.launch {
            try {
                update(context.applicationContext, container)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** One at a time, and each looks up the state itself, so the last one always draws the newest. */
        private val drawing = Mutex()

        /** Draws every widget again. Does nothing when there is none on the home screen. */
        suspend fun update(context: Context, container: AppContainer) = drawing.withLock {
            val manager = AppWidgetManager.getInstance(context) ?: return@withLock
            val ids = manager.getAppWidgetIds(ComponentName(context, PlayerWidget::class.java))
            if (ids.isEmpty()) return@withLock
            val playing = container.nowPlaying.value
            val state = widgetState(playing?.item, playing?.isPlaying == true, if (playing == null) container.lastSession() else null) { container.library.index.value?.track(it) }
            if (state == null) {
                manager.updateAppWidget(ids, emptyViews(context))
                return@withLock
            }
            val (wide, tall) = playerViews(context, container, state)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val bySize = mapOf(SizeF(220f, 60f) to wide, SizeF(TALL_WIDTH_DP, TALL_FROM_DP.toFloat()) to tall)
                manager.updateAppWidget(ids, RemoteViews(bySize))
                return@withLock
            }
            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                fun fitting(heightKey: String) = if (isTall(options.getInt(heightKey))) tall else wide
                // The smaller height is the one with the phone held sideways.
                val views = RemoteViews(
                    fitting(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), fitting(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
                )
                manager.updateAppWidget(id, views)
            }
        }
    }
}

private fun emptyViews(context: Context) = RemoteViews(context.packageName, R.layout.widget_empty).apply {
    setOnClickPendingIntent(android.R.id.background, openApp(context))
}

/** The wide and the tall layout. */
private suspend fun playerViews(context: Context, container: AppContainer, state: WidgetState): Pair<RemoteViews, RemoteViews> {
    val artwork = container.artwork.load(state.artworkUri, ArtworkSize.ROW)?.asAndroidBitmap()
    val color = container.artwork.color(state.artworkUri) ?: paletteColor(state.id)
    val background = readableBackdrop(color).toArgb()
    val (wideCover, tallCover) = withContext(Dispatchers.Default) {
        val square = squareCover(artwork, paletteColor(state.id).toArgb())
        square.rounded(COVER_RADIUS_DP / WIDE_COVER_DP) to square.rounded(COVER_RADIUS_DP / TALL_COVER_DP)
    }
    // Without media access there is nothing to play until the app has asked for it.
    val play = when {
        state.isPlaying -> press(context, WidgetButton.Pause)
        container.canReadMedia() -> playFromAnywhere(context)
        else -> openApp(context)
    }

    fun views(@LayoutRes layout: Int, cover: Bitmap) = RemoteViews(context.packageName, layout).apply {
        setInt(R.id.widget_background, "setColorFilter", background)
        setImageViewBitmap(R.id.widget_cover, cover)
        setTextViewText(R.id.widget_title, state.title)
        setTextViewText(R.id.widget_artist, state.artist)
        setViewVisibility(R.id.widget_artist, if (state.artist.isEmpty()) View.GONE else View.VISIBLE)
        setImageViewResource(R.id.widget_play, if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
        setContentDescription(R.id.widget_play, context.getString(if (state.isPlaying) R.string.widget_pause else R.string.widget_play))
        setOnClickPendingIntent(R.id.widget_play, play)
        setOnClickPendingIntent(R.id.widget_next, press(context, WidgetButton.Next))
        setViewVisibility(R.id.widget_next, if (state.canSkip) View.VISIBLE else View.GONE)
        if (layout == R.layout.widget_tall) {
            setOnClickPendingIntent(R.id.widget_previous, press(context, WidgetButton.Previous))
            setViewVisibility(R.id.widget_previous, if (state.canSkip) View.VISIBLE else View.GONE)
        }
        setOnClickPendingIntent(android.R.id.background, openApp(context))
    }
    return views(R.layout.widget_wide, wideCover) to views(R.layout.widget_tall, tallCover)
}

/** The cover cut to a square, or the generated one that [com.skystone1000.offstream.ui.components.CoverArt] draws. */
private fun squareCover(artwork: Bitmap?, color: Int): Bitmap {
    val square = createBitmap(COVER_PX, COVER_PX)
    val canvas = Canvas(square)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (artwork != null) {
        // A canvas in ordinary memory can't draw a bitmap that is in the graphics card's.
        val source = if (artwork.config == Bitmap.Config.HARDWARE) artwork.copy(Bitmap.Config.ARGB_8888, false) else artwork
        val side = minOf(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        canvas.drawBitmap(source, Rect(left, top, left + side, top + side), Rect(0, 0, COVER_PX, COVER_PX), paint)
        return square
    }
    val size = COVER_PX.toFloat()
    canvas.drawColor(color)
    paint.color = 0x33FFFFFF
    canvas.drawCircle(size * 0.82f, size * 0.82f, size * 0.32f, paint)
    paint.color = 0x59FFFFFF
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = size * 2 / WIDE_COVER_DP
    canvas.drawCircle(size * 0.29f, size * 0.29f, size * 0.15f - paint.strokeWidth / 2, paint)
    return square
}

/** [radius] is a part of the width. */
private fun Bitmap.rounded(radius: Float): Bitmap {
    val rounded = createBitmap(width, height)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(this@rounded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
    Canvas(rounded).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius * width, radius * width, paint)
    return rounded
}

private fun openApp(context: Context): PendingIntent =
    PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

/** Starts the service when it isn't running, which then brings back the last queue. */
private fun playFromAnywhere(context: Context): PendingIntent {
    val intent = Intent(Intent.ACTION_MEDIA_BUTTON).setClass(context, PlayButtonReceiver::class.java)
        .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
    return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}

private fun press(context: Context, button: WidgetButton): PendingIntent = PendingIntent.getBroadcast(
    context, 0, Intent(context, PlayerWidget::class.java).setAction(button.name).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE,
)
