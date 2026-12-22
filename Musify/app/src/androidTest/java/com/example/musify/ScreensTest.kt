package com.example.musify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.example.musify.data.PreviewData
import com.example.musify.data.model.asTrack
import com.example.musify.media.OnboardingAction
import com.example.musify.navigation.Tab
import com.example.musify.player.PlayerState
import com.example.musify.settings.Settings
import com.example.musify.ui.components.ShellLayout
import com.example.musify.ui.components.ShellPage
import com.example.musify.ui.screens.collection.CollectionScreen
import com.example.musify.ui.screens.onboarding.OnboardingScreen
import com.example.musify.ui.screens.player.LyricsScreen
import com.example.musify.ui.screens.player.NowPlayingScreen
import com.example.musify.ui.screens.player.PlayerActions
import com.example.musify.ui.screens.video.VideoPlayerScreen
import com.example.musify.ui.theme.MusifyTheme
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
        show(PHONE) {
            ShellLayout(Tab.Home, {}, showBars = true) {
                ShellPage { LazyColumn { items(100) { Box(Modifier.height(60.dp)) { Text("Row $it") } } } }
            }
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(50)
        size = SIDEWAYS
        rule.onNodeWithText("Row 50").assertIsDisplayed()
        size = TABLET
        rule.onNodeWithText("Row 50").assertIsDisplayed()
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
        assertTrue(rule.onNodeWithContentDescription("Pause").assertIsDisplayed().getBoundsInRoot().bottom <= size.height)
    }

    @Test fun nowPlaying_playCanBeReached_inASplitScreen() {
        show(SPLIT) { NowPlaying() }
        rule.onNodeWithContentDescription("Pause").performScrollTo().assertIsDisplayed()
    }

    @Test fun video_isBesideItsDetails_onATablet() {
        val video = repository.videos.first()
        show(TABLET) {
            VideoPlayerScreen(
                null, PlayerState(queue = listOf(video.asTrack()), index = 0, durationMs = video.durationMs), { 0 }, video, repository.videos.drop(1), Settings(),
                PlayerActions(), {}, {}, {}, {}, {}, {}, {}, {}, {}, { _, _ -> },
            )
        }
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

    private companion object {
        val PHONE = DpSize(390.dp, 844.dp)
        val SIDEWAYS = DpSize(844.dp, 390.dp)
        val UNFOLDED = DpSize(673.dp, 841.dp)
        val TABLET = DpSize(1280.dp, 800.dp)
        val SPLIT = DpSize(411.dp, 400.dp)
    }
}
