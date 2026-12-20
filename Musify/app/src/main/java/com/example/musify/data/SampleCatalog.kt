package com.example.musify.data

import com.example.musify.data.model.Artist
import com.example.musify.data.model.Category
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.LibraryItem
import com.example.musify.data.model.LyricLine
import com.example.musify.data.model.MediaCollection
import com.example.musify.data.model.Track
import com.example.musify.data.model.Video
import com.example.musify.ui.theme.MusifyColors as C

/**
 * The sample catalog shown until a real catalog is wired in. Every artist, title and lyric is invented for
 * Musify, and every track plays the bundled demo audio (res/raw/audio.mp3).
 */
object SampleCatalog {

    val artists = listOf(
        Artist("halcyon-drive", "Halcyon Drive", C.Cobalt, 1_284_330),
        Artist("marigold-static", "Marigold Static", C.Mustard, 864_102),
        Artist("low-orbit-club", "Low Orbit Club", C.Blush, 512_877),
        Artist("velvet-arcade", "Velvet Arcade", C.Orchid, 402_516),
        Artist("juniper-ash", "Juniper & Ash", C.Teal, 298_004),
        Artist("sundial-kids", "Sundial Kids", C.Fern, 187_655),
    )

    private fun artistName(id: String) = artists.first { it.id == id }.name

    private fun t(
        id: String, title: String, album: String, color: androidx.compose.ui.graphics.Color, seconds: Int,
        plays: Long, vararg artistIds: String, explicit: Boolean = false,
    ) = Track(
        id = id, title = title, artistIds = artistIds.toList(), artistNames = artistIds.joinToString(", ") { artistName(it) },
        collectionId = album, color = color, durationMs = seconds * 1000L, plays = plays, explicit = explicit,
    )

    val tracks = listOf(
        t("neon-tides", "Neon Tides", "album-neon-tides", C.Ember, 227, 48_201_577, "halcyon-drive"),
        t("glass-highway", "Glass Highway", "album-neon-tides", C.Ember, 204, 31_009_412, "halcyon-drive", explicit = true),
        t("afterglow-avenue", "Afterglow Avenue", "album-neon-tides", C.Ember, 251, 22_874_105, "halcyon-drive", "juniper-ash"),
        t("signal-fires", "Signal Fires", "album-neon-tides", C.Ember, 189, 9_563_880, "halcyon-drive", explicit = true),
        t("night-bus-home", "Night Bus Home", "album-neon-tides", C.Ember, 238, 6_120_448, "halcyon-drive"),
        t("paper-satellites", "Paper Satellites", "album-paper-satellites", C.Blush, 212, 18_552_030, "low-orbit-club"),
        t("low-orbit", "Low Orbit", "album-paper-satellites", C.Blush, 196, 7_002_311, "low-orbit-club"),
        t("moonlit-relay", "Moonlit Relay", "album-paper-satellites", C.Blush, 243, 3_114_980, "low-orbit-club"),
        t("golden-hour-static", "Golden Hour Static", "album-golden-hour", C.Mustard, 221, 27_450_009, "marigold-static"),
        t("sunflower-radio", "Sunflower Radio", "album-golden-hour", C.Mustard, 184, 12_090_877, "marigold-static"),
        t("dust-and-daylight", "Dust & Daylight", "album-golden-hour", C.Mustard, 263, 4_870_512, "marigold-static"),
        t("tail-lights", "Tail Lights", "album-tail-lights", C.Orchid, 228, 15_334_090, "velvet-arcade", explicit = true),
        t("halcyon-days", "Halcyon Days", "album-tail-lights", C.Orchid, 199, 8_901_446, "velvet-arcade"),
        t("arcade-hearts", "Arcade Hearts", "album-tail-lights", C.Orchid, 215, 5_660_213, "velvet-arcade"),
        t("mercury-rain", "Mercury Rain", "album-mercury-rain", C.Teal, 247, 9_870_331, "juniper-ash"),
        t("birds-at-dawn", "Birds at Dawn", "album-mercury-rain", C.Teal, 208, 6_455_092, "juniper-ash"),
        t("fern-light", "Fern Light", "album-mercury-rain", C.Teal, 232, 2_118_764, "juniper-ash"),
        t("three-am-overpass", "3 AM Overpass", "album-overpass", C.Fern, 201, 4_402_119, "sundial-kids"),
        t("bike-bells", "Bike Bells", "album-overpass", C.Fern, 177, 1_980_503, "sundial-kids"),
        t("summer-static", "Summer Static", "album-overpass", C.Fern, 219, 1_204_877, "sundial-kids"),
    )

    private fun album(id: String, title: String, artistId: String, color: androidx.compose.ui.graphics.Color, year: Int) =
        MediaCollection(
            id = id, type = CollectionType.Album, title = title, description = "", owner = artistName(artistId),
            ownerIsMusify = false, color = color, trackIds = tracks.filter { it.collectionId == id }.map { it.id },
            year = year, artistId = artistId,
        )

    private fun playlist(id: String, title: String, description: String, color: androidx.compose.ui.graphics.Color, saves: Long, vararg ids: String, byYou: Boolean = false) =
        MediaCollection(
            id = id, type = CollectionType.Playlist, title = title, description = description,
            owner = if (byYou) "You" else "Musify", ownerIsMusify = !byYou, color = color, trackIds = ids.toList(), saves = saves,
        )

    val collections = listOf(
        album("album-neon-tides", "Neon Tides", "halcyon-drive", C.Ember, 2026),
        album("album-paper-satellites", "Paper Satellites", "low-orbit-club", C.Blush, 2025),
        album("album-golden-hour", "Golden Hour Static", "marigold-static", C.Mustard, 2026),
        album("album-tail-lights", "Tail Lights", "velvet-arcade", C.Orchid, 2024),
        album("album-mercury-rain", "Mercury Rain", "juniper-ash", C.Teal, 2025),
        album("album-overpass", "3 AM Overpass", "sundial-kids", C.Fern, 2026),
        playlist(
            "liked", "Liked Songs", "Songs you like, all in one place.", C.Cobalt, 0,
            "neon-tides", "golden-hour-static", "paper-satellites", "mercury-rain", "tail-lights", "bike-bells", byYou = true,
        ),
        playlist(
            "late-night-drive", "Late Night Drive", "Synth-lit roads and slow-burning city pop for the hours after midnight.", C.Indigo, 12_408,
            "neon-tides", "paper-satellites", "tail-lights", "mercury-rain", "three-am-overpass", "night-bus-home", "low-orbit", "glass-highway",
        ),
        playlist(
            "daily-mix-1", "Daily Mix 1", "Halcyon Drive, Velvet Arcade, Low Orbit Club and more.", C.Ember, 0,
            "glass-highway", "halcyon-days", "moonlit-relay", "signal-fires", "arcade-hearts",
        ),
        playlist(
            "focus-flow", "Focus Flow", "Steady, wordless-feeling tracks to keep you in the zone.", C.Teal, 88_120,
            "fern-light", "birds-at-dawn", "dust-and-daylight", "moonlit-relay", "summer-static",
        ),
        playlist(
            "sunday-slow", "Sunday Slow", "Coffee, plants, nowhere to be.", C.Orchid, 4_310,
            "sunflower-radio", "birds-at-dawn", "halcyon-days", "bike-bells", byYou = true,
        ),
        playlist(
            "fresh-finds", "Fresh Finds", "New music from artists on the rise.", C.Fern, 51_902,
            "summer-static", "bike-bells", "low-orbit", "afterglow-avenue",
        ),
        playlist(
            "rainy-day-jazz", "Rainy Day Jazz", "Soft keys and brushed drums for grey afternoons.", C.Cobalt, 230_004,
            "mercury-rain", "fern-light", "dust-and-daylight",
        ),
    )

    val quickPickIds = listOf(
        "liked", "late-night-drive", "daily-mix-1", "focus-flow",
        "album-paper-satellites", "sunday-slow", "fresh-finds", "album-golden-hour",
    )
    val jumpBackInIds = listOf("album-neon-tides", "rainy-day-jazz", "album-tail-lights", "album-mercury-rain")
    val madeForYouIds = listOf("daily-mix-1", "fresh-finds", "focus-flow", "late-night-drive")

    val startBrowsing = listOf(
        Category("Music", androidx.compose.ui.graphics.Color(0xFFC2410C), C.Cobalt),
        Category("Podcasts", androidx.compose.ui.graphics.Color(0xFF1F6F62), C.Mustard),
    )

    val categories = listOf(
        Category("Made for you", C.Cobalt, C.Ember),
        Category("New releases", androidx.compose.ui.graphics.Color(0xFF9C3BB0), C.Fern),
        Category("Indie", androidx.compose.ui.graphics.Color(0xFF1F7A6B), C.Blush),
        Category("Hip-hop", androidx.compose.ui.graphics.Color(0xFFB8401F), C.Indigo),
        Category("Chill", C.Indigo, C.Teal),
        Category("Workout", C.Mustard, C.Orchid, darkText = true),
        Category("Focus", androidx.compose.ui.graphics.Color(0xFF4E7A2E), C.Cobalt),
        Category("Jazz", androidx.compose.ui.graphics.Color(0xFFB23A64), C.Mustard),
    )

    fun library(repo: MusicRepository): List<LibraryItem> = listOfNotNull(
        repo.collection("liked")?.let { LibraryItem.OfCollection(it, pinned = true, downloaded = true) },
        repo.collection("late-night-drive")?.let { LibraryItem.OfCollection(it, pinned = true) },
        repo.artist("halcyon-drive")?.let { LibraryItem.OfArtist(it) },
        repo.collection("album-neon-tides")?.let { LibraryItem.OfCollection(it, downloaded = true) },
        repo.collection("focus-flow")?.let { LibraryItem.OfCollection(it) },
        repo.artist("marigold-static")?.let { LibraryItem.OfArtist(it) },
        repo.collection("sunday-slow")?.let { LibraryItem.OfCollection(it) },
        repo.collection("album-paper-satellites")?.let { LibraryItem.OfCollection(it) },
        repo.artist("velvet-arcade")?.let { LibraryItem.OfArtist(it) },
        repo.collection("album-mercury-rain")?.let { LibraryItem.OfCollection(it, downloaded = true) },
    )

    val videos = listOf(
        Video("v-neon-live", "Neon Tides (Live at the Pier)", "Halcyon Drive", "4:12", C.Ember),
        Video("v-paper", "Paper Satellites — Official Video", "Low Orbit Club", "3:31", C.Blush),
        Video("v-golden", "Golden Hour Static (Studio Session)", "Marigold Static", "5:02", C.Mustard),
        Video("v-tail", "Tail Lights (Lyric Video)", "Velvet Arcade", "3:48", C.Orchid),
    )

    /** Written for Musify; timed to the demo audio. */
    val lyrics = listOf(
        "Dashboard glow and the radio low,",
        "we drive where the late trains go",
        "The city hums in neon blue,",
        "and every light leads back to you",
        "Tides come in on the overpass",
        "silver waves in the rear-view glass",
        "Hold the wheel, hold the night,",
        "hold on till the morning light",
        "Neon tides, neon tides",
        "carry me home on the neon tides",
    ).mapIndexed { i, line -> LyricLine(timeMs = 4_000L + i * 7_000L, text = line) }
}
