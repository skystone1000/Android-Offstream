package com.skystone1000.offstream.media

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

// Written out so the rules below are plain Kotlin and run in JVM tests on any SDK.
const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

/** What the app may read. [PartialVideo]: only the videos the user picked (Android 14+), whatever the audio state is. */
enum class MediaAccess { Full, AudioOnly, VideoOnly, PartialVideo, None }

/** The permissions to ask for on this Android version. */
fun requiredPermissions(sdkInt: Int): List<String> = when {
    sdkInt >= 34 -> listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
    sdkInt >= 33 -> listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO)
    else -> listOf(READ_EXTERNAL_STORAGE)
}

fun canReadAudio(sdkInt: Int, granted: Set<String>): Boolean =
    if (sdkInt >= 33) READ_MEDIA_AUDIO in granted else READ_EXTERNAL_STORAGE in granted

fun mediaAccess(sdkInt: Int, granted: Set<String>): MediaAccess {
    if (sdkInt < 33) return if (READ_EXTERNAL_STORAGE in granted) MediaAccess.Full else MediaAccess.None
    val audio = canReadAudio(sdkInt, granted)
    return when {
        audio && READ_MEDIA_VIDEO in granted -> MediaAccess.Full
        READ_MEDIA_VIDEO in granted -> MediaAccess.VideoOnly
        READ_MEDIA_VISUAL_USER_SELECTED in granted -> MediaAccess.PartialVideo
        audio -> MediaAccess.AudioOnly
        else -> MediaAccess.None
    }
}

enum class OnboardingAction { Request, OpenSettings }

/**
 * What the onboarding button does. After a permanent denial Android ignores requests, so only the system
 * settings can help. [askedBefore] means the user has really denied it, not just closed the dialog.
 */
fun onboardingAction(askedBefore: Boolean, shouldShowRationale: Boolean): OnboardingAction =
    if (askedBefore && !shouldShowRationale) OnboardingAction.OpenSettings else OnboardingAction.Request

/** Asking for media access, and what the button that does it should say. */
class MediaRequest(val action: OnboardingAction, val ask: () -> Unit, val openSettings: () -> Unit) {
    fun run() = if (action == OnboardingAction.Request) ask() else openSettings()
}

/**
 * Asks for the media permissions. [onDenied] is called once the user has really turned the request down, which
 * is when Android says a rationale is due or answers without showing its dialog.
 */
@Composable
fun rememberMediaRequest(askedBefore: Boolean, onDenied: () -> Unit): MediaRequest {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permissions = remember { requiredPermissions(Build.VERSION.SDK_INT) }
    fun missing() = permissions.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
    fun rationale() = activity != null && missing().any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }

    var shouldShowRationale by remember { mutableStateOf(rationale()) }
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        shouldShowRationale = rationale()
        val answeredWithoutDialog = SystemClock.elapsedRealtime() - askedAt < NO_DIALOG_MS
        if (missing().isNotEmpty() && (shouldShowRationale || answeredWithoutDialog)) onDenied()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { shouldShowRationale = rationale() }

    return MediaRequest(
        action = onboardingAction(askedBefore, shouldShowRationale),
        ask = {
            askedAt = SystemClock.elapsedRealtime()
            launcher.launch(permissions.toTypedArray())
        },
        openSettings = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        },
    )
}

/** No one answers a permission dialog this fast, so the system must have answered by itself. */
private const val NO_DIALOG_MS = 400L

/** The media permissions granted right now. */
fun Context.grantedMedia(): Set<String> = requiredPermissions(Build.VERSION.SDK_INT)
    .filter { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    .toSet()

/** The media permissions granted right now, checked again whenever the app comes back to the front. */
@Composable
fun rememberGrantedMedia(): State<Set<String>> {
    val context = LocalContext.current
    val granted = remember { mutableStateOf(context.grantedMedia()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted.value = context.grantedMedia() }
    return granted
}
