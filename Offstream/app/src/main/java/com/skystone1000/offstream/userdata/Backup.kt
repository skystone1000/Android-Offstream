package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.settings.Settings
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.PushbackInputStream
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val APP = "offstream"

/** What the app was called when it made its first backups. They can be restored for good. */
private const val OLD_APP = "musify"
private const val FORMAT = 1

/** Far more than 100,000 played songs take, and little enough for a phone to hold. */
private const val MAX_BYTES = 32 shl 20

/** Reads files of later versions too, as long as [Backup.format] is the same: what this version doesn't know is left out. */
@OptIn(ExperimentalSerializationApi::class)
private val format = Json { ignoreUnknownKeys = true; coerceInputValues = true }

/** What a backup file holds. The songs themselves aren't in it, but which ones they are ([UserData.files]). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Backup(
    @EncodeDefault val app: String = APP,
    /** Goes up when an older version couldn't make sense of the file any more. */
    @EncodeDefault val format: Int = FORMAT,
    val createdAtMs: Long, val user: UserData, val settings: Settings,
)

/** The part that is the same in every format. */
@Serializable
private data class BackupHeader(val app: String = "", val format: Int = 0)

sealed interface BackupResult {
    data class Ok(val backup: Backup) : BackupResult
    data object NotABackup : BackupResult

    /** From a later version of Offstream. */
    data object TooNew : BackupResult
}

/** Without the subtitle files the user picked: the permission to read them can't be moved. */
fun writeBackup(user: UserData, settings: Settings, nowMs: Long): ByteArray =
    format.encodeToString(Backup.serializer(), Backup(createdAtMs = nowMs, user = user.keepSubtitles { false }, settings = settings)).encodeToByteArray()

/** Throws an IOException when the file can't be read. */
fun readBackup(input: InputStream): BackupResult {
    val json = input.fromTheBrace() ?: return BackupResult.NotABackup
    val text = json.readAtMost(MAX_BYTES)?.decodeToString() ?: return BackupResult.NotABackup
    return try {
        val header = format.decodeFromString(BackupHeader.serializer(), text)
        when {
            header.app !in setOf(APP, OLD_APP) || header.format < 1 -> BackupResult.NotABackup
            header.format > FORMAT -> BackupResult.TooNew
            else -> BackupResult.Ok(format.decodeFromString(Backup.serializer(), text))
        }
    } catch (_: IllegalArgumentException) { // Not JSON, or not all of it.
        BackupResult.NotABackup
    }
}

/** Without what an editor may have put in front. Null when no JSON object begins here, as in a song or a picture: those can be large, and needn't be read. */
private fun InputStream.fromTheBrace(): InputStream? {
    val input = PushbackInputStream(buffered(64 * 1024))
    repeat(1_000) {
        when (val byte = input.read()) {
            '{'.code -> return input.apply { unread(byte) }
            ' '.code, '\t'.code, '\r'.code, '\n'.code, 0xEF, 0xBB, 0xBF -> Unit
            else -> return null
        }
    }
    return null
}

/** Null when there is more. */
internal fun InputStream.readAtMost(maxBytes: Int): ByteArray? {
    val read = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) return read.toByteArray()
        read.write(buffer, 0, n)
        if (read.size() > maxBytes) return null
    }
}

/** The question before a backup is added: what is in it. */
data class RestoreSummary(val playlists: Int, val liked: Int, val missing: Int, val missingVideos: Int = 0)

/** Of data that is [forPhone]. Without access to the phone's media, nothing counts as missing. */
fun UserData.summary(phone: PhoneFiles?): RestoreSummary {
    val missing = (likedTrackIds + playlists.flatMap { it.trackIds }).distinct().filter { phone?.isMissing(it) == true }
    return RestoreSummary(playlists.size, likedTrackIds.size, missing.size, missing.count(::isVideoId))
}

/**
 * The data of a backup with the ids of this phone. Its own ids only count if it was made here. While Offstream may not read
 * the phone's media ([phone] is null), everything waits.
 */
fun UserData.forPhone(phone: PhoneFiles?): UserData =
    matched(phone ?: PhoneFiles("", emptyMap(), emptyMap()), trustIds = mediaVersion.isNotEmpty() && mediaVersion == phone?.version).keepSubtitles { false }

/** Adds a [backup] that is [forPhone]. Nothing of ours goes away, and the second time it changes nothing. */
fun UserData.plus(backup: UserData): UserData {
    val theirs = backup.withoutClashes(files)
    fun List<String>.and(more: List<String>) = (this + more).distinct()
    val merged = copy(
        likedTrackIds = likedTrackIds.and(theirs.likedTrackIds),
        playlists = playlists.map { mine -> theirs.playlists.firstOrNull { it.id == mine.id }?.let { mine.copy(trackIds = mine.trackIds.and(it.trackIds)) } ?: mine } +
            theirs.playlists.filter { their -> playlists.none { it.id == their.id } }.distinctBy { it.id }.map { it.copy(trackIds = it.trackIds.distinct()) },
        playCounts = theirs.playCounts + playCounts.mapValues { (id, count) -> maxOf(count, theirs.playCounts[id] ?: 0) },
        recentCollectionIds = recentCollectionIds.and(theirs.recentCollectionIds).take(maxOf(MAX_RECENTS, recentCollectionIds.size)),
        savedIds = savedIds.and(theirs.savedIds),
        videoPositions = theirs.videoPositions + videoPositions,
        files = theirs.files + files, groups = theirs.groups + groups,
    )
    return if (merged == this) this else merged
}

/** The same waiting id can stand for two files, if one of them was on a memory card. */
private fun UserData.withoutClashes(other: Map<String, StoredFile>): UserData {
    val new = files.mapValues { (id, file) ->
        var free = id
        if (isWaiting(id)) while (other[free].let { it != null && it != file }) free += "'"
        free
    }
    if (new.all { (old, free) -> old == free }) return this
    return withIds { new[it] ?: it }.copy(files = files.mapKeys { new.getValue(it.key) })
}
