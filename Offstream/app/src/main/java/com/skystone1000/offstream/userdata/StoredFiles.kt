package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.data.LIKED_ID
import java.text.Normalizer
import kotlin.math.abs
import kotlinx.serialization.Serializable

/**
 * Which file an id stands for. MediaStore's ids only mean something on this phone, and only until it starts over,
 * so everything the user did is stored with this next to the id. [folder] is relative to the storage, with a slash at its end.
 */
@Serializable
data class StoredFile(val folder: String, val name: String, val title: String, val artist: String, val durationMs: Long)

/** An album, or an artist with an empty [title]. */
@Serializable
data class StoredGroup(val title: String, val artist: String)

private const val WAITING_AUDIO = "xt:"
private const val WAITING_VIDEO = "xv:"
private const val WAITING_ALBUM = "xal:"
private const val WAITING_ARTIST = "xar:"

/** How much two phones may disagree about the length of the same file. */
private const val SAME_LENGTH_MS = 1_000L

/** Stands for a file that isn't on the phone. It gets a real id once it is. */
fun waitingId(isVideo: Boolean, file: StoredFile): String = (if (isVideo) WAITING_VIDEO else WAITING_AUDIO) + file.folder + file.name

private enum class IdKind(val prefix: String, val waiting: String) {
    Album("al", WAITING_ALBUM), Artist("ar", WAITING_ARTIST), Audio("t", WAITING_AUDIO), Video("v", WAITING_VIDEO);

    val isGroup get() = this == Album || this == Artist
}

/** Whether the id is of a video, on the phone or not. */
fun isVideoId(id: String): Boolean = kindOf(id) == IdKind.Video

internal fun isWaiting(id: String) = id.startsWith("x")

/** Null for ids that mean the same on every phone: folders, genres, the user's playlists, Liked, and the demo media with its negative ids. */
private fun kindOf(id: String): IdKind? = IdKind.entries.firstOrNull { kind ->
    id.startsWith(kind.waiting) || (id.startsWith(kind.prefix) && id.length > kind.prefix.length && (kind.prefix.length until id.length).all { id[it] in '0'..'9' })
}

/** Some systems write é as one character, others as e and an accent. */
private fun composed(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
private fun plain(text: String) = composed(text).lowercase()

/** A path as it can be compared with one of another device: "/Music/Rock/../a.MP3" is "music/a.mp3". */
internal fun plainPath(path: String): String {
    val parts = ArrayList<String>()
    for (part in plain(path).split('/')) when (part) {
        "", "." -> Unit
        ".." -> parts.removeLastOrNull()
        else -> parts += part
    }
    return parts.joinToString("/")
}

/**
 * Every song and video of one scan, also those that the settings hide, by id. [version] is MediaStore's: while it stays the same, so do the ids.
 * The last two say whether Offstream may read all files of that kind, because only then can one be missing.
 */
class PhoneFiles(
    val version: String, val files: Map<String, StoredFile>, val groups: Map<String, StoredGroup>,
    val readsAudio: Boolean = true, private val readsAllVideos: Boolean = true,
) {
    private data class Facts(val isVideo: Boolean, val name: String, val title: String, val artist: String)

    private fun facts(isVideo: Boolean, file: StoredFile) = Facts(isVideo, plain(file.name), composed(file.title), composed(file.artist))

    private val byFacts by lazy { files.keys.groupBy { facts(isVideo(it), files.getValue(it)) } }
    private val byGroup by lazy { groups.keys.groupBy { kindOf(it) to groups.getValue(it) } }

    /** The files by their folder and name, see [plainPath]. A memory card can have the same ones as the phone. */
    internal val byPath: Map<String, List<String>> by lazy { files.keys.groupBy { id -> files.getValue(id).let { plainPath(it.folder + it.name) } } }

    /** The files by every end of their path: "music/rock/a.mp3", "rock/a.mp3" and "a.mp3". */
    internal val byPathEnd: Map<String, List<String>> by lazy {
        val ends = HashMap<String, MutableList<String>>()
        for ((path, ids) in byPath) {
            generateSequence(path) { end -> end.substringAfter('/', "").ifEmpty { null } }.forEach { ends.getOrPut(it) { ArrayList(1) } += ids }
        }
        ends
    }

    /**
     * The id of [file] here: the one in the same place, or else the only one that is the same in everything but the place. In the same place it may
     * have got new tags or another length, but not both: then it is another song, for example the phone's while a memory card is out.
     */
    fun find(isVideo: Boolean, file: StoredFile): String? {
        fun hasSameLength(id: String) = abs(files.getValue(id).durationMs - file.durationMs) <= SAME_LENGTH_MS
        val wanted = facts(isVideo, file)
        val samePlace = byPath[plainPath(file.folder + file.name)].orEmpty().filter { id ->
            // Without an artist, the title is often only the file's name, and says nothing more.
            isVideo(id) == isVideo && (hasSameLength(id) || wanted.artist.isNotEmpty() && facts(isVideo, files.getValue(id)) == wanted)
        }
        // Two copies of one song in the same place are equally good.
        return samePlace.firstOrNull { hasSameLength(it) && facts(isVideo, files.getValue(it)) == wanted }
            ?: samePlace.singleOrNull()
            ?: byFacts[wanted].orEmpty().filter(::hasSameLength).singleOrNull()
    }

    internal fun findGroup(id: String, group: StoredGroup): String? = byGroup[kindOf(id) to group]?.singleOrNull()

    /** Whether a song or video isn't on the phone, as far as Offstream may know. One that the settings hide is there. */
    fun isMissing(id: String): Boolean = when (kindOf(id)) {
        IdKind.Audio -> readsAudio && id !in files
        IdKind.Video -> readsAllVideos && id !in files
        else -> false
    }

    private fun isVideo(id: String) = id.startsWith(IdKind.Video.prefix)
}

/**
 * The same data with the ids that its files have in [phone], and with the file next to every id. What isn't there
 * keeps its id while the ids are good ([trustIds]), and gets a [waitingId] once they aren't: then an old id could be another song.
 * Without anything to change, it is the same object.
 */
fun UserData.matched(phone: PhoneFiles, trustIds: Boolean = mediaVersion.isEmpty() || mediaVersion == phone.version): UserData {
    val newIds = HashMap<String, String?>() // Null: nobody knows what it was.
    val newFiles = LinkedHashMap<String, StoredFile>()
    val newGroups = LinkedHashMap<String, StoredGroup>()

    fun <T : Any> match(id: String, onPhone: Map<String, T>, known: T?, matched: MutableMap<String, T>, find: (T) -> String?, waiting: (T) -> String) {
        val same = onPhone[id].takeIf { trustIds }
        if (same != null) {
            matched[id] = same
        } else if (known == null) {
            if (!trustIds && !isWaiting(id)) newIds[id] = null
        } else {
            val found = find(known)
            var new = found ?: if (trustIds || isWaiting(id)) id else waiting(known)
            // Two files can have had the same folder and name, one of them on a memory card.
            if (found == null) while (matched[new].let { it != null && it != known }) new += "'"
            if (new != id) newIds[id] = new
            matched[new] = found?.let(onPhone::getValue) ?: known
        }
    }

    for (id in idsInUse()) {
        val kind = kindOf(id) ?: continue
        if (kind.isGroup) {
            match(id, phone.groups, groups[id], newGroups, { phone.findGroup(id, it) }, { kind.waiting + it.artist + "/" + it.title })
        } else {
            val isVideo = kind == IdKind.Video
            match(id, phone.files, files[id], newFiles, { phone.find(isVideo, it) }, { waitingId(isVideo, it) })
        }
    }
    if (newIds.isEmpty() && newFiles == files && newGroups == groups && mediaVersion == phone.version) return this
    return (if (newIds.isEmpty()) this else withIds { if (it in newIds) newIds[it] else it })
        .copy(files = newFiles, groups = newGroups, mediaVersion = phone.version)
}

private fun UserData.idsInUse(): Set<String> = buildSet {
    addAll(likedTrackIds); playlists.forEach { addAll(it.trackIds) }; addAll(playCounts.keys); addAll(videoPositions.keys); addAll(subtitles.keys)
    addAll(savedIds); addAll(recentCollectionIds)
}

/** Replaces all ids in one go: one after the other would mix up two songs that swapped theirs. */
internal fun UserData.withIds(new: (String) -> String?): UserData {
    fun List<String>.moved() = mapNotNull(new).distinct()
    fun <T> Map<String, T>.moved(merge: (T, T) -> T): Map<String, T> {
        val moved = LinkedHashMap<String, T>(size)
        forEach { (id, value) -> new(id)?.let { to -> val other = moved[to]; moved[to] = if (other == null) value else merge(other, value) } }
        return moved
    }
    return copy(
        likedTrackIds = likedTrackIds.moved(), playlists = playlists.map { it.copy(trackIds = it.trackIds.moved()) },
        playCounts = playCounts.moved(::maxOf), videoPositions = videoPositions.moved { first, _ -> first }, subtitles = subtitles.moved { a, b -> (a + b).distinct() },
        savedIds = savedIds.moved(), recentCollectionIds = recentCollectionIds.moved(),
    )
}

/** Takes what [isMissing] out of a playlist or out of Liked, for good. */
fun UserData.removeMissing(playlistId: String, isMissing: (String) -> Boolean): UserData =
    if (playlistId == LIKED_ID) copy(likedTrackIds = likedTrackIds.filterNot(isMissing))
    else copy(playlists = playlists.map { if (it.id == playlistId) it.copy(trackIds = it.trackIds.filterNot(isMissing)) else it })

/** Leaves out the subtitle files that Offstream may not read any more, as on another phone. */
fun UserData.keepSubtitles(canRead: (uri: String) -> Boolean): UserData {
    val kept = subtitles.mapValues { (_, files) -> files.filter { canRead(it.uri) } }.filterValues { it.isNotEmpty() }
    return if (kept == subtitles) this else copy(subtitles = kept)
}
