package com.skystone1000.offstream.playback

/**
 * Who may read the library through the service. Android needs the service to be open to every app, so without this
 * any of them could list what music someone has. [isTrusted]: Android's own controls, and apps the user has given
 * access to notifications, such as a watch's. [isCar]: Android Auto, which any app can claim to be, so its name has
 * to be verified.
 */
fun mayBrowse(isOwnApp: Boolean, isTrusted: Boolean, isCar: Boolean, isNameVerified: Boolean): Boolean =
    isOwnApp || isTrusted || isCar && isNameVerified

/** Whether an app is who it says. [packagesOfUid]: the apps Android knows under the caller's uid, null when it doesn't say. */
fun nameBelongsTo(name: String, packagesOfUid: List<String>?): Boolean = packagesOfUid.orEmpty().contains(name)

/** What an app that connects to the service gets. [ButtonsOnly]: Media3's read-only default, without the library. */
enum class ControllerAccess { Full, ButtonsOnly, None }

/**
 * An app that may not browse is turned away, because everyone who is let in can read the queue. Except over Android's
 * [isLegacy] interface: headset buttons come that way, sometimes without a name, and Android itself guards the queue there.
 */
fun controllerAccess(mayBrowse: Boolean, isLegacy: Boolean): ControllerAccess = when {
    mayBrowse -> ControllerAccess.Full
    isLegacy -> ControllerAccess.ButtonsOnly
    else -> ControllerAccess.None
}

/** Page [page] of the list, for a caller that asks for [size] rows at a time. */
fun <T> List<T>.page(page: Int, size: Int): List<T> {
    val from = (page.toLong() * size).coerceIn(0, this.size.toLong())
    return subList(from.toInt(), (from + size).coerceAtMost(this.size.toLong()).toInt())
}
