package com.example.musify.playback

/**
 * Who may read the library through the service. Android needs the service to be open to every app, so without this
 * any of them could list what music someone has. [isTrusted]: Android's own controls. [isCar]: Android Auto, which
 * any app can claim to be, so its name has to be verified.
 */
fun mayBrowse(isOwnApp: Boolean, isTrusted: Boolean, isCar: Boolean, isNameVerified: Boolean): Boolean =
    isOwnApp || isTrusted || isCar && isNameVerified

/** Page [page] of the list, for a caller that asks for [size] rows at a time. */
fun <T> List<T>.page(page: Int, size: Int): List<T> {
    val from = (page.toLong() * size).coerceIn(0, this.size.toLong())
    return subList(from.toInt(), (from + size).coerceAtMost(this.size.toLong()).toInt())
}
