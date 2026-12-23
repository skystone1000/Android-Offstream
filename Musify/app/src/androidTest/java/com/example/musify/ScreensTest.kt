package com.example.musify

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.musify.data.LocalMusicRepository
import com.example.musify.data.PreviewData
import com.example.musify.data.model.Track
import com.example.musify.data.model.asTrack
import com.example.musify.media.FolderSummary
import com.example.musify.media.MediaAccess
import com.example.musify.media.OnboardingAction
import com.example.musify.media.SubtitleFile
import com.example.musify.media.rememberArtwork
import com.example.musify.navigation.BrowseKind
import com.example.musify.navigation.Tab
import com.example.musify.playback.SleepOption
import com.example.musify.player.PlayerState
import com.example.musify.player.QueuedTrack
import com.example.musify.settings.Settings
import com.example.musify.ui.components.AddToPlaylistSheet
import com.example.musify.ui.components.ArtworkSize
import com.example.musify.ui.components.ButtonVariant
import com.example.musify.ui.components.CategoryTile
import com.example.musify.ui.components.CollectionOptionsSheet
import com.example.musify.ui.components.ConfirmDialog
import com.example.musify.ui.components.EditTagsSheet
import com.example.musify.ui.components.FormCover
import com.example.musify.ui.components.ItemActions
import com.example.musify.ui.components.LibraryRow
import com.example.musify.ui.components.LocalScreenReader
import com.example.musify.ui.components.MediaCard
import com.example.musify.ui.components.MiniPlayer
import com.example.musify.ui.components.PlayerSheet
import com.example.musify.ui.components.PlaylistNameDialog
import com.example.musify.ui.components.ShareLyricsSheet
import com.example.musify.ui.components.ShellLayout
import com.example.musify.ui.components.ShellPage
import com.example.musify.ui.components.SpeedSheet
import com.example.musify.ui.components.TagField
import com.example.musify.ui.components.TrackOptionsSheet
import com.example.musify.ui.components.TrackRow
import com.example.musify.ui.screens.artist.ArtistScreen
import com.example.musify.ui.screens.browse.BrowseScreen
import com.example.musify.ui.screens.collection.CollectionScreen
import com.example.musify.ui.screens.home.HomeScreen
import com.example.musify.ui.screens.library.LibraryScreen
import com.example.musify.ui.screens.onboarding.OnboardingScreen
import com.example.musify.ui.screens.player.LyricsScreen
import com.example.musify.ui.screens.player.NowPlayingScreen
import com.example.musify.ui.screens.player.PlayerActions
import com.example.musify.ui.screens.player.QueueScreen
import com.example.musify.ui.screens.search.SearchResultsScreen
import com.example.musify.ui.screens.search.SearchScreen
import com.example.musify.ui.screens.settings.FoldersScreen
import com.example.musify.ui.screens.settings.LibrarySummary
import com.example.musify.ui.screens.settings.SettingsScreen
import com.example.musify.ui.screens.video.SubtitleActions
import com.example.musify.ui.screens.video.TracksSheet
import com.example.musify.ui.screens.video.VideoPlayerScreen
import com.example.musify.ui.screens.videos.VideosScreen
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.userdata.StoredPlaylist
import com.example.musify.userdata.UserData
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Draws the real screens in windows of every shape, without changing the phone they run on. */
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private var size by mutableStateOf(PHONE)
    private val repository = PreviewData.repository
    private val song = repository.allTracks.first()

    /** The system bars of a phone without a notch, whatever the one it runs on has. */
    @Composable
    private fun bars(): WindowInsetsCompat {
        val px = with(LocalDensity.current) { 24.dp.roundToPx() } // The forced size changes the density.
        return WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px))
            .build()
    }

    private fun show(size: DpSize, fontScale: Float = 1f, content: @Composable () -> Unit) {
        this.size = size
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(this.size) then DeviceConfigurationOverride.FontScale(fontScale)) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(bars())) { MusifyTheme(content) }
            }
        }
    }

    // The bars

    @Test fun tabs_canAllBeReached_sideways() = tabsCanAllBeReached(1f)
    @Test fun tabs_canAllBeReached_sideways_withLargeText() = tabsCanAllBeReached(2f)

    private fun tabsCanAllBeReached(fontScale: Float) {
        show(SIDEWAYS, fontScale) { ShellLayout(Tab.Videos, {}, showBars = true) {} }
        listOf("Home", "Search", "Videos", "Your Library").forEach {
            val tab = rule.onNodeWithText(it).performScrollTo().assertIsDisplayed()
            if (it == "Videos") tab.assertIsSelected() else tab.assertIsNotSelected()
        }
    }

    @Test fun turning_keepsTheScrollPlace() {
        val many = LocalMusicRepository(PreviewData.index, UserData(playlists = (1..100L).map { StoredPlaylist("p$it", "Road $it", emptyList(), it) }))
        show(PHONE) { ShellLayout(Tab.Library, {}, showBars = true) { ShellPage { LibraryScreen(many, null, false, {}, {}, {}, {}, {}) } } }
        rule.onNode(hasScrollToNodeAction() and hasScrollToIndexAction() and hasAnyDescendant(hasText("Road 100"))).performScrollToIndex(50)
        val row = rule.onAllNodes(hasText("Road", substring = true)).onFirst().fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        size = SIDEWAYS
        rule.onNodeWithText(row).assertIsDisplayed()
        size = TABLET
        rule.onNodeWithText(row).assertIsDisplayed()
    }

    // The players

    @Composable
    private fun NowPlaying() = NowPlayingScreen(
        PlayerState(queue = listOf(song), index = 0, isPlaying = true, durationMs = 227_000, contextLabel = "Playing from album", contextTitle = "Demo album"),
        { 86_000 }, PreviewData.lyrics, PlayerActions(), {}, {}, {}, {}, {},
    )

    @Test fun nowPlaying_playIsVisible_onAPhone() = playIsVisible(PHONE)
    @Test fun nowPlaying_playIsVisible_onAPhone_withLargeText() = playIsVisible(PHONE, 2f)
    @Test fun nowPlaying_playIsVisible_sideways() = playIsVisible(SIDEWAYS)
    @Test fun nowPlaying_playIsVisible_unfolded() = playIsVisible(UNFOLDED)
    @Test fun nowPlaying_playIsVisible_onATablet() = playIsVisible(TABLET)

    private fun playIsVisible(size: DpSize, fontScale: Float = 1f) {
        show(size, fontScale) { NowPlaying() }
        assertTrue(rule.onNodeWithContentDescription("Pause").assertIsDisplayed().getBoundsInRoot().bottom <= size.height - 24.dp) // Above Android's own bar.
        buttonsAreWhole()
    }

    /** The cover beside them must leave them their room. */
    @Test fun nowPlaying_buttonsAreWhole_onASmallPhoneSideways() = buttonsAreWhole(DpSize(640.dp, 360.dp))
    @Test fun nowPlaying_buttonsAreWhole_inAFoldablesSplitScreen() = buttonsAreWhole(DpSize(673.dp, 420.dp))
    @Test fun nowPlaying_buttonsAreWhole_inATabletsSplitScreen() = buttonsAreWhole(DpSize(800.dp, 640.dp))
    @Test fun nowPlaying_buttonsAreWhole_inANarrowWindow() = buttonsAreWhole(DpSize(320.dp, 640.dp))

    private fun buttonsAreWhole(size: DpSize) {
        show(size) { NowPlaying() }
        buttonsAreWhole()
    }

    private fun buttonsAreWhole() = listOf("Shuffle", "Previous", "Pause", "Next", "Repeat").forEach {
        val bounds = rule.onNodeWithContentDescription(it).getUnclippedBoundsInRoot()
        assertTrue("$it is ${bounds.width} wide", bounds.width >= 39.5.dp) // As wide as they are drawn; they take 48 dp.
    }

    @Test fun nowPlaying_titleIsNotTheArtist() {
        show(PHONE) { NowPlaying() }
        val title = rule.onNodeWithText(song.title).getBoundsInRoot()
        val artist = rule.onNode(hasText(song.artistNames) and hasClickAction()).getBoundsInRoot()
        assertTrue("$title $artist", artist.top >= title.bottom - 12.5.dp)
    }

    @Test fun lists_endAboveTheControls_withAScreenReader() {
        val queue = repository.allTracks
        var lyrics by mutableStateOf(false)
        show(PHONE) {
            CompositionLocalProvider(LocalScreenReader provides true) {
                if (lyrics) LyricsScreen(PlayerState(queue = listOf(song), index = 0, durationMs = 227_000), { 0 }, PreviewData.lyrics, PlayerActions(), loading = false, onClose = {})
                else QueueScreen(PlayerState(queue = queue, index = 0, upNext = queue.drop(1).mapIndexed { i, t -> QueuedTrack(i + 1, t) }), PlayerActions(), {}, {}, {}, { _, _ -> }, {}, {})
            }
        }
        fun check() {
            val list = rule.onNode(hasScrollToIndexAction()).getBoundsInRoot()
            val play = rule.onNodeWithContentDescription("Play").getBoundsInRoot()
            assertTrue("$list $play", list.bottom <= play.top)
        }
        check()
        lyrics = true
        check()
    }

    @Test fun nowPlaying_playCanBeReached_inASplitScreen() {
        show(SPLIT) { NowPlaying() }
        rule.onNodeWithContentDescription("Pause").performScrollTo().assertIsDisplayed()
    }

    @Composable
    private fun Video(isPlaying: Boolean = false) {
        val video = repository.videos.first()
        VideoPlayerScreen(
            null, PlayerState(queue = listOf(video.asTrack()), index = 0, isPlaying = isPlaying, durationMs = video.durationMs), { 0 }, video, repository.videos.drop(1), Settings(),
            PlayerActions(), {}, {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> },
        )
    }

    @Test fun video_isBesideItsDetails_onATablet() {
        show(TABLET) { Video() }
        val picture = rule.onNodeWithContentDescription("Seek").getBoundsInRoot()
        val details = rule.onNodeWithText("Add to playlist").assertIsDisplayed().getBoundsInRoot()
        assertTrue("$picture $details", details.left >= picture.right)
    }

    @Test fun lyrics_haveHalfTheWindow_sideways() {
        show(SIDEWAYS) { LyricsScreen(PlayerState(queue = listOf(song), index = 0, durationMs = 227_000), { 0 }, PreviewData.lyrics, PlayerActions(), loading = false, onClose = {}) }
        val room = rule.onNodeWithContentDescription("Play").getBoundsInRoot().top - rule.onNodeWithContentDescription("Close lyrics").getBoundsInRoot().bottom
        assertTrue("$room", room >= SIDEWAYS.height / 2)
    }

    @Test fun onboarding_buttonIsVisible_sideways() {
        show(SIDEWAYS) { OnboardingScreen(OnboardingAction.Request, {}, {}) }
        val button = rule.onNodeWithText("Allow access").assertIsDisplayed().getBoundsInRoot()
        assertTrue("$button", button.bottom <= SIDEWAYS.height && button.left >= SIDEWAYS.width / 2)
    }

    /** While the mini player grows, its small cover must not turn into the generated one until the large one is read. */
    @Test fun largeCover_startsWithTheSmallOne() {
        val loader = checkNotNull(InstrumentationRegistry.getInstrumentation().targetContext.appContainer).artwork
        val uri = "android.resource://com.example.musify/${R.raw.demo_video}"
        runBlocking { assertNotNull(loader.load(uri, ArtworkSize.ROW)) }
        assertNull(loader.cached(uri, ArtworkSize.FULL))
        val shown = mutableListOf<ImageBitmap?>()
        rule.setContent { shown += rememberArtwork(uri, ArtworkSize.FULL) }
        rule.waitUntil(5_000) { loader.cached(uri, ArtworkSize.FULL) != null && shown.last() === loader.cached(uri, ArtworkSize.FULL) }
        assertNotNull(shown.first())
    }

    // Pages

    @Test fun album_showsItsFirstSong_sideways() = albumShowsItsFirstSong(SIDEWAYS)
    @Test fun album_showsItsFirstSong_onATablet() = albumShowsItsFirstSong(TABLET)

    private fun albumShowsItsFirstSong(size: DpSize) {
        val album = repository.albums.first()
        show(size) {
            ShellLayout(Tab.Library, {}, showBars = true) {
                ShellPage { CollectionScreen(album, repository, PlayerState(), {}, { _, _, _ -> }, {}, {}, {}) }
            }
        }
        val first = rule.onAllNodesWithText(repository.tracksOf(album).first().title).onFirst().assertIsDisplayed().getBoundsInRoot()
        assertTrue("$first is behind the mini player", first.bottom <= size.height - 80.dp)
    }

    // Large text, touch areas, contrast and labels

    /** Every page, in the shell when it has bars around it. */
    private val pages: Map<String, @Composable () -> Unit> = buildMap {
        val nothing = PlayerState()
        fun shell(name: String, page: @Composable () -> Unit) = put(name) {
            ShellLayout(
                Tab.Home, {}, showBars = true,
                miniPlayer = { MiniPlayer(song, true, { 0.4f }, {}, {}, it) },
            ) { ShellPage(content = page) }
        }
        shell("home") { HomeScreen(repository, emptyMap(), false, {}, {}, {}, {}, {}, {}, {}, {}, {}, hour = 20) }
        shell("search") { SearchScreen({}, {}, {}, {}) }
        shell("results") { SearchResultsScreen(repository, nothing, "demo", {}, { _, _ -> }, {}, {}, {}, {}, {}) }
        shell("videos") { VideosScreen(repository.videos, emptyMap(), MediaAccess.PartialVideo, {}, {}, {}, {}) }
        shell("library") { LibraryScreen(repository, "p1", true, {}, {}, {}, {}, {}) }
        shell("album") { CollectionScreen(repository.albums.first(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}) }
        shell("playlist") { CollectionScreen(repository.playlists.last(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}, onMoveTrack = { _, _ -> }) }
        shell("artist") { ArtistScreen(repository.artists.first(), repository, nothing, {}, { _, _, _ -> }, {}, {}, {}) }
        BrowseKind.entries.forEach { kind -> shell("browse $kind") { BrowseScreen(kind, repository, nothing, {}, { _, _ -> }, {}, {}, {}) } }
        shell("settings") { SettingsScreen(Settings(), LibrarySummary(12, 4, FOLDERS, false), "1.0", true, {}, {}, {}, {}, {}) }
        shell("folders") { FoldersScreen(Settings(), FOLDERS, {}, {}) }
        put("onboarding") { OnboardingScreen(OnboardingAction.Request, {}, {}) }
        put("now playing") { NowPlaying() }
        put("queue") {
            val queue = repository.allTracks.take(6)
            QueueScreen(
                PlayerState(queue = queue, index = 0, upNext = queue.drop(1).mapIndexed { i, t -> QueuedTrack(i + 1, t) }, contextTitle = "Demo album"),
                PlayerActions(), {}, {}, {}, { _, _ -> }, {}, {},
            )
        }
        put("lyrics") { LyricsScreen(PlayerState(queue = listOf(song), index = 0, durationMs = 227_000), { 0 }, PreviewData.lyrics, PlayerActions(), loading = false, onClose = {}) }
        put("video") { Video() }
    }

    private val sheets: Map<String, @Composable () -> Unit> = mapOf(
        "track options" to { TrackOptionsSheet(song, ALL_ACTIONS) {} },
        "collection options" to { CollectionOptionsSheet("Demo playlist", "Playlist · 3 songs", MusifyColors.Cobalt, null, ALL_ACTIONS, {}) },
        "add to playlist" to { AddToPlaylistSheet(repository.playlists, listOf("t2"), { "3 songs" }, {}, {}, {}) },
        "player options" to { PlayerSheet(song, SleepOption.Off, null, 1f, {}, {}, {}, ALL_ACTIONS, {}) },
        "speed" to { SpeedSheet(1f, {}, {}) },
        "audio and subtitles" to { TracksSheet(NO_PLAYER, TRACKS, SubtitleActions(listOf(SubtitleFile("a", MimeTypes.APPLICATION_SUBRIP, "en", "Road.en.srt", picked = true)), {}, {})) {} },
        "share lyrics" to { ShareLyricsSheet(PreviewData.lyrics, 0, {}, {}) },
        "new playlist" to { PlaylistNameDialog("New playlist", "Create", "Road", {}, {}) },
        "delete playlist" to { ConfirmDialog("Delete “Road”?", "The playlist is deleted. Its songs and videos stay on your phone.", "Delete", {}, {}) },
        "edit song" to { EditSong() },
        "edit song with errors" to { EditSong(mapOf(TagField.Title to "A song needs a title", TagField.Year to "Use 1000 to 2999")) },
        "edit album" to {
            val fields = remember { listOf(TagField.Album, TagField.Year, TagField.Genre).associateWith { TextFieldState("Demo") } }
            EditTagsSheet(12, 2, FormCover(null, MusifyColors.Ember), fields, emptyMap(), canSave = true, {}, {}, {}, {})
        },
        "restore an edit" to { ConfirmDialog("Restore “Glass Highway”?", "Editing this song was interrupted, so its file may be damaged. Musify kept a copy from before the edit.", "Restore", {}, {}, ButtonVariant.Primary, "Not now") },
    )

    @Composable
    private fun EditSong(errors: Map<TagField, String> = emptyMap(), onSave: () -> Unit = {}) {
        val fields = remember { TagField.entries.associateWith { TextFieldState(if (it.isNumber) "2021" else "Glass Highway") } }
        EditTagsSheet(null, 0, FormCover(null, MusifyColors.Ember), fields, errors, canSave = errors.isEmpty(), {}, {}, onSave, {})
    }

    /** In the lower half of a split screen, there is little room for the form. */
    @Test fun editForm_saveCanBeReached_afterTheLastField() {
        var saved = 0
        show(SPLIT, 2f) { EditSong { saved++ } }
        rule.onNodeWithContentDescription("Genre").performScrollTo().performClick()
        // The keyboard slides in and moves the button, and the test wouldn't wait for that.
        var top = -1f
        rule.waitUntil(5_000) {
            Thread.sleep(200)
            val now = rule.onNodeWithText("Save").fetchSemanticsNode().positionInRoot.y
            (now == top).also { top = now }
        }
        rule.onNodeWithText("Save").assertIsDisplayed().performClick()
        assertEquals(1, saved)
    }

    /** Android may end the app behind its own question or behind the pictures. */
    @Test fun editForm_keepsWhatWasTyped() {
        val app = ApplicationProvider.getApplicationContext<MusifyApplication>()
        val song = Track("t0", "Old", listOf("ar0"), "Artist", "al0", MusifyColors.Ember, 60_000, uri = "content://media/external/audio/media/0")
        val tester = StateRestorationTester(rule)
        tester.setContent { MusifyTheme { EditTags(listOf(song), null, 0, app.container.editing, {}, {}) } }
        rule.onNodeWithContentDescription("Title").performTextReplacement("New")
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("New").assertExists()
        rule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test fun editForm_saysWhatIsWrong() {
        show(PHONE) { EditSong(mapOf(TagField.Year to "Use 1000 to 2999")) }
        rule.onNodeWithText("Use 1000 to 2999").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Year").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Use 1000 to 2999"))
        rule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun pages_canBeUsedByAll_onAPhone() = canBeUsedByAll(pages, PHONE, 1f)
    @Test fun pages_canBeUsedByAll_onAPhone_withLargeText() = canBeUsedByAll(pages, PHONE, 2f)
    @Test fun pages_canBeUsedByAll_sideways() = canBeUsedByAll(pages, SIDEWAYS, 1f)
    @Test fun pages_canBeUsedByAll_sideways_withLargeText() = canBeUsedByAll(pages, SIDEWAYS, 2f)
    @Test fun sheets_canBeUsedByAll_onAPhone() = canBeUsedByAll(sheets, PHONE, 1f)
    @Test fun sheets_canBeUsedByAll_onAPhone_withLargeText() = canBeUsedByAll(sheets, PHONE, 2f)
    @Test fun sheets_canBeUsedByAll_sideways_withLargeText() = canBeUsedByAll(sheets, SIDEWAYS, 2f)

    /** Google's accessibility checks, and that no text is cut off, which those don't notice. Lists every fault at once. */
    private fun canBeUsedByAll(screens: Map<String, @Composable () -> Unit>, size: DpSize, fontScale: Float) {
        var name by mutableStateOf(screens.keys.first())
        show(size, fontScale) { key(name) { screens.getValue(name)() } }
        rule.enableAccessibilityChecks()
        val faults = mutableListOf<String>()
        screens.keys.forEach { next ->
            name = next
            rule.waitForIdle()
            runCatching { rule.onAllNodes(isRoot()).onFirst().tryPerformAccessibilityChecks() }.onFailure { error ->
                // They take the phone's density, not that of a wide window squeezed onto it. And what is scrolled halfway out isn't small.
                val barTop = rule.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().let { it.size.height - 24 * it.layoutInfo.density.density }
                fun isSmall(line: String) = size == PHONE && (Regex("""(\d+)]: """).find(line)?.groupValues?.get(1)?.toInt() ?: 0) <= barTop + 1
                if (error.message.orEmpty().lines().none { it.startsWith("View") }) throw error // Not a finding, the checks themselves failed.
                faults += error.message.orEmpty().lines().filter { it.startsWith("View") && ("touch target" !in it || isSmall(it)) }.map { "$next: $it" }
            }
            if (size != PHONE) rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().forEach { node ->
                val touch = node.touchBoundsInRoot
                val least = 47.5f * node.layoutInfo.density.density
                val root = node.root!!.semanticsOwner.rootSemanticsNode.size
                val whole = touch.top > 0 && touch.bottom < root.height
                if (whole && (touch.height < least || touch.width < least)) faults += "$next: ${node.config} has only ${touch.size}"
            }
            // TalkBack only says "button" or "tab" for what has a role.
            rule.onAllNodes(hasClickAction() and SemanticsMatcher.keyNotDefined(SemanticsProperties.Role) and hasSetTextAction().not()).fetchSemanticsNodes().forEach {
                val labels = it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                val isMaterials = "Drag handle" in labels || "Close sheet" in labels // They say what they do.
                if (!isMaterials && it.config.any { p -> p.key == SemanticsProperties.Text || p.key == SemanticsProperties.ContentDescription }) faults += "$next: ${it.config.getOrNull(SemanticsProperties.Text)} ${it.config.getOrNull(SemanticsProperties.ContentDescription)} has no role"
            }
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                val layout = mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.firstOrNull()
                if (layout != null && layout.size.height + 1 < layout.multiParagraph.height) faults += "$next: “${layout.layoutInput.text}” is cut off"
            }
        }
        assertTrue(faults.joinToString("\n", "\n"), faults.isEmpty())
    }

    @Test fun tabLabels_areWhole_withLargeText() {
        show(PHONE, 2f) { ShellLayout(Tab.Home, {}, showBars = true) {} }
        listOf("Home", "Search", "Videos", "Your Library").forEach { label ->
            val layout = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
            assertTrue("$label: ${layout[0].lineCount} lines, ${layout[0].size}, ${layout[0].multiParagraph.height}", layout[0].lineCount == 1 && layout[0].size.height + 1 >= layout[0].multiParagraph.height)
        }
    }

    @Test fun songRows_dontTouch_withLargeText() {
        show(PHONE, 2f) { Column { repeat(3) { TrackRow(song.copy(title = "Song $it"), {}, subtitle = "Artist $it", number = it + 1, showArt = false, onMore = {}) } } }
        repeat(2) {
            val above = rule.onNodeWithText("Artist $it", useUnmergedTree = true).getBoundsInRoot().bottom
            val below = rule.onNodeWithText("Song ${it + 1}", useUnmergedTree = true).getBoundsInRoot().top
            assertTrue("${below - above} apart", below - above >= 6.dp)
        }
    }

    /** Half of it can be behind the mini player, and TalkBack leaves out covered text. */
    @Test fun cards_areReadAsAWhole() {
        show(PHONE) { Column { MediaCard("Road", "Playlist", MusifyColors.Cobalt, {}); CategoryTile("Songs", MusifyColors.Cobalt, MusifyColors.Ember, {}) } }
        rule.onNode(hasTextExactly("Road, Playlist") and hasClickAction()).assertExists()
        rule.onNode(hasTextExactly("Songs") and hasClickAction()).assertExists()
        rule.onNodeWithContentDescription("Songs").assertDoesNotExist()
    }

    /** TalkBack takes a row behind the bars for visible, so it doesn't scroll to it. */
    @Test fun pages_endAboveTheBars_withAScreenReader() {
        show(PHONE) {
            ShellLayout(Tab.Home, {}, showBars = true, miniPlayer = { MiniPlayer(song, isPlaying = true, progress = { 0f }, onClick = {}, onTogglePlay = {}, modifier = it) }) {
                CompositionLocalProvider(LocalScreenReader provides true) { ShellPage { Text("The page", Modifier.fillMaxSize()) } }
            }
        }
        val page = rule.onNodeWithText("The page").getBoundsInRoot()
        val player = rule.onNode(hasText(song.title) and hasClickAction()).getBoundsInRoot()
        assertTrue("$page $player", page.bottom <= player.top && page.bottom > player.top - 24.dp)
    }

    @Test fun videoControls_canBeFoundAgain() {
        show(PHONE) { Video() }
        // With TalkBack on, the picture itself is what brings them back.
        rule.onNodeWithContentDescription("Video").assert(hasClickAction())
    }

    @Test fun videoControls_hide() = videoControlsAfterAWhile(screenReader = false, shown = false)
    @Test fun videoControls_stay_withAScreenReader() = videoControlsAfterAWhile(screenReader = true, shown = true)

    private fun videoControlsAfterAWhile(screenReader: Boolean, shown: Boolean) {
        rule.mainClock.autoAdvance = false
        show(PHONE) { CompositionLocalProvider(LocalScreenReader provides screenReader) { Video(isPlaying = true) } }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithContentDescription("Mute").assertExists()
        rule.mainClock.advanceTimeBy(5_000)
        if (shown) rule.onNodeWithContentDescription("Mute").assertExists() else rule.onNodeWithContentDescription("Mute").assertDoesNotExist()
    }

    @Test fun currentRow_saysWhetherItPlays() {
        show(PHONE) {
            Column {
                LibraryRow("Road", "Album", MusifyColors.Cobalt, {}, highlighted = true, isPlaying = true)
                LibraryRow("Lake", "Album", MusifyColors.Cobalt, {}, highlighted = true, isPlaying = false)
                LibraryRow("Hill", "Album", MusifyColors.Cobalt, {})
            }
        }
        rule.onNodeWithText("Road").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Now playing"))
        rule.onNodeWithText("Lake").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Paused"))
        rule.onNodeWithText("Hill").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test fun trackNumbers_areOneLine_withLargeText() {
        show(PHONE, 2f) { TrackRow(song, {}, number = 128, showArt = false) }
        val layout = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("128", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
        assertEquals(1, layout[0].lineCount)
        assertTrue("${layout[0].size} for ${layout[0].getLineLeft(0)} to ${layout[0].getLineRight(0)}", layout[0].size.width + 1 >= layout[0].getLineRight(0) - layout[0].getLineLeft(0))
    }

    @Test fun longArtistName_staysBelowTheBackButton() = longArtistName(1f)
    @Test fun longArtistName_staysBelowTheBackButton_withLargeText() = longArtistName(2f)

    private fun longArtistName(fontScale: Float) {
        val artist = repository.artists.first().copy(name = "The Demo Orchestra of Many Players and Their Very Long Name Indeed")
        show(SIDEWAYS, fontScale) { ArtistScreen(artist, repository, PlayerState(), {}, { _, _, _ -> }, {}, {}, {}) }
        val name = rule.onNodeWithText(artist.name).getUnclippedBoundsInRoot()
        val back = rule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertTrue("$name $back", name.top >= back.bottom)
    }

    @Test fun messages_leaveTheTabsFree() {
        show(DpSize(640.dp, 700.dp)) { ShellLayout(Tab.Home, {}, showBars = true, snackbar = { Text("Added", Modifier.fillMaxWidth()) }) {} }
        val message = rule.onNodeWithText("Added").getBoundsInRoot()
        val tab = rule.onNode(hasText("Your Library") and hasClickAction()).getBoundsInRoot()
        assertTrue("$message $tab", message.left >= tab.right)
    }

    @Test fun noResults_isReadAloud() {
        show(PHONE) { SearchResultsScreen(PreviewData.repository, PlayerState(), "zzz", {}, { _, _ -> }, {}, {}, {}, {}, {}) }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("No results", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("No results", substring = true).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    @Test fun nowPlaying_isReadInOrder() {
        show(PHONE) { NowPlaying() }
        rule.onNode(hasText("PLAYING FROM ALBUM") and hasText("Demo album")).assertIsDisplayed()
        rule.onNodeWithText("1:26").assertDoesNotExist() // The seek bar says it already.
    }

    @Test fun seekBar_canBeTouchedEasily() {
        show(PHONE) { NowPlaying() }
        val bar = rule.onNodeWithContentDescription("Seek").getBoundsInRoot()
        assertTrue("$bar", bar.height >= 47.9.dp)
    }

    private companion object {
        val FOLDERS = listOf(FolderSummary("Music/Road", 12, 0), FolderSummary("Movies/Family", 0, 4))
        val ALL_ACTIONS = ItemActions({}, {}, {}, {}, true, {}, {}, {}, {}, {}, {}, {}, {}, onEdit = {})
        /** The sheet only asks it something when a track is chosen. */
        val NO_PLAYER = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, _, _ -> null } as Player
        val TRACKS = Tracks(listOf("en", "es").flatMap { language ->
            listOf(MimeTypes.AUDIO_AAC, MimeTypes.APPLICATION_SUBRIP).map { type ->
                val format = Format.Builder().setSampleMimeType(type).setLanguage(language).build()
                Tracks.Group(TrackGroup(format), false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(language == "en"))
            }
        })

        /** Fits the emulator, so that a dp is as large as Google's checks think it is. */
        val PHONE = DpSize(390.dp, 840.dp)
        val SIDEWAYS = DpSize(844.dp, 390.dp)
        val UNFOLDED = DpSize(673.dp, 841.dp)
        val TABLET = DpSize(1280.dp, 800.dp)
        val SPLIT = DpSize(411.dp, 400.dp)
    }
}
