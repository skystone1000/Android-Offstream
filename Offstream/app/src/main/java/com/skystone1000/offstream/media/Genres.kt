package com.skystone1000.offstream.media

/**
 * The genres in one tag. Files separate them with `;` or a NUL character; a slash stays, because "R&B/Soul" is one
 * genre. Bare ID3 numbers ("(17)") that Android couldn't name are left out: they'd tell the user nothing.
 */
fun genresOf(raw: String?): List<String> = raw.orEmpty().split(';', '\u0000')
    .map { it.trim() }
    .filterNot { it.isEmpty() || it == "<unknown>" || it.matches(ID3_NUMBER) }
    .distinctBy { it.lowercase() }

private val ID3_NUMBER = Regex("\\(?\\d+\\)?")
