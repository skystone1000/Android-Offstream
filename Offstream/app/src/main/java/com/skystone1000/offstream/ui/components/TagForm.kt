package com.skystone1000.offstream.ui.components

import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.media.UNKNOWN_ALBUM
import com.skystone1000.offstream.media.UNKNOWN_ARTIST
import com.skystone1000.offstream.media.tags.TagEdit

enum class TagField(val label: String, val isNumber: Boolean = false) {
    Title("Title"), Artist("Artist"), Album("Album"), TrackNumber("Track number", isNumber = true), Year("Year", isNumber = true), Genre("Genre")
}

/** What stands in the fields of the edit form. Null for a field that the form doesn't have. */
data class TagForm(val title: String?, val artist: String?, val album: String?, val trackNumber: String?, val year: String?, val genre: String?) {
    operator fun get(field: TagField): String? = when (field) {
        TagField.Title -> title
        TagField.Artist -> artist
        TagField.Album -> album
        TagField.TrackNumber -> trackNumber
        TagField.Year -> year
        TagField.Genre -> genre
    }

    /** What [field] says now, or null when that is the same as in [old]. */
    private fun changed(field: TagField, old: TagForm): String? = this[field]?.trim()?.takeIf { it != old[field]?.trim() }

    /** Only what differs from [old]. */
    fun changes(old: TagForm) = TagEdit(
        title = changed(TagField.Title, old),
        artist = changed(TagField.Artist, old),
        album = changed(TagField.Album, old),
        trackNumber = changed(TagField.TrackNumber, old)?.trimStart('0'),
        year = changed(TagField.Year, old),
        genre = changed(TagField.Genre, old),
    )

    /** What is wrong with the fields that differ from [old]. What a file said before is never an error. */
    fun errors(old: TagForm): Map<TagField, String> = buildMap {
        fun check(field: TagField, message: String, isGood: (String) -> Boolean) {
            if (changed(field, old)?.let(isGood) == false) put(field, message)
        }
        check(TagField.Title, "A song needs a title") { it.isNotEmpty() }
        if (title == null) check(TagField.Album, "An album needs a name") { it.isNotEmpty() }
        check(TagField.TrackNumber, "Use 1 to 999") { it.isEmpty() || it.numberIn(1..999) }
        check(TagField.Year, "Use 1000 to 2999") { it.isEmpty() || (it.length == 4 && it.numberIn(1000..2999)) }
    }
}

private fun String.numberIn(range: IntRange) = all { it in '0'..'9' } && (toIntOrNull() ?: -1) in range

fun songForm(track: Track) = TagForm(
    title = track.title,
    artist = track.artistNames.takeUnless { it == UNKNOWN_ARTIST }.orEmpty(),
    album = track.albumTitle.takeUnless { it == UNKNOWN_ALBUM }.orEmpty(),
    trackNumber = track.trackNumber?.toString().orEmpty(),
    year = track.year?.toString().orEmpty(),
    genre = track.genre.orEmpty(),
)

/** The year and genre are those that most of the [songs] have. */
fun albumForm(title: String, songs: List<Track>): TagForm {
    fun mostCommon(value: (Track) -> String?) = songs.mapNotNull(value).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orEmpty()
    return TagForm(null, null, title.takeUnless { it == UNKNOWN_ALBUM }.orEmpty(), null, mostCommon { it.year?.toString() }, mostCommon { it.genre })
}
