package com.example.musify.media

import androidx.compose.runtime.Immutable

/** A lyrics or subtitle file, as MediaStore lists it. */
data class SidecarRow(val uri: String, val displayName: String, val folder: String)

/** Subtitles in a file of their own. [language] is the tag in the file's name ("es"), if it has one. */
@Immutable
data class SubtitleFile(val uri: String, val mimeType: String, val language: String?, val label: String)

/** Finds the lyrics and subtitle files that belong to a song or a video: same folder, same name, any letter case. */
class Sidecars(rows: List<SidecarRow>) {
    private val lyrics = HashMap<String, String>()
    private val subtitles = HashMap<String, MutableList<SubtitleFile>>()

    init {
        for (row in rows) {
            val name = row.displayName.substringBeforeLast('.')
            val extension = row.displayName.substringAfterLast('.', "").lowercase()
            if (extension == "lrc") {
                lyrics.putIfAbsent(key(row.folder, name), row.uri)
                continue
            }
            val mimeType = SUBTITLE_TYPES[extension] ?: continue
            fun add(videoName: String, language: String?) {
                subtitles.getOrPut(key(row.folder, videoName)) { mutableListOf() } += SubtitleFile(row.uri, mimeType, language, row.displayName)
            }
            add(name, null)
            // "Film.es" belongs to "Film.es.mp4", but also to "Film.mp4", in Spanish.
            val tag = name.substringAfterLast('.', "")
            if (tag.matches(LANGUAGE)) add(name.substringBeforeLast('.'), tag)
        }
    }

    /** The `.lrc` file of the song called [displayName] in [folder]. */
    fun lyricsUri(folder: String, displayName: String): String? = lyrics[key(folder, displayName.substringBeforeLast('.'))]

    /** The subtitle files of the video called [displayName] in [folder]: the one with exactly its name first. */
    fun subtitles(folder: String, displayName: String): List<SubtitleFile> =
        subtitles[key(folder, displayName.substringBeforeLast('.'))].orEmpty()
            .sortedWith(compareBy<SubtitleFile> { it.language != null }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })

    private fun key(folder: String, name: String) = "$folder$name".lowercase()

    companion object {
        /** The file types to look for, lyrics included. */
        val EXTENSIONS get() = SUBTITLE_TYPES.keys + "lrc"

        private val SUBTITLE_TYPES = mapOf(
            "srt" to "application/x-subrip", "vtt" to "text/vtt", "ass" to "text/x-ssa", "ssa" to "text/x-ssa",
        )
        private val LANGUAGE = Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})?")
    }
}
