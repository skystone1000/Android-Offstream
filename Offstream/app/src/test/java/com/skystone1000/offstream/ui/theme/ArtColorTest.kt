package com.skystone1000.offstream.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtColorTest {
    @Test fun backdrop_keepsTextReadable_forEveryCover() {
        val greys = listOf(Color.White, Color.Black, Color.Gray, Color.Yellow, Color.Cyan, Color(0xFF101014))
        (OffstreamColors.Covers + greys).forEach { cover ->
            val backdrop = readableBackdrop(cover)
            assertTrue("text on $cover", contrast(OffstreamColors.Text, backdrop) >= 7f)
            assertTrue("coming lines on $cover", contrast(UpcomingLyrics.compositeOver(backdrop), backdrop) >= 3f)
        }
    }

    @Test fun darkEnoughAlready_staysAsItIs() = assertEquals(OffstreamColors.Indigo, readableBackdrop(OffstreamColors.Indigo))

    @Test fun backdrop_isNoDarkerThanItHasToBe() =
        assertTrue(contrast(OffstreamColors.Text, readableBackdrop(OffstreamColors.Mustard)) < 7.5f)

    /** The line around chips and buttons is all that shows where they are. */
    @Test fun outline_isVisible() = listOf(OffstreamColors.Background, OffstreamColors.Surface).forEach {
        assertTrue("outline on $it", contrast(OffstreamColors.Outline, it) >= 3f)
    }

    @Test fun contrast_isTheUsualRatio() {
        assertEquals(21f, contrast(Color.White, Color.Black), 0.01f)
        assertEquals(21f, contrast(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrast(Color.Red, Color.Red), 0.01f)
    }

    @Test fun pick_prefersTheLargestVibrantColor() {
        val grey = ArtSwatch(Color.Gray, 900, vibrant = false)
        val red = ArtSwatch(Color.Red, 20, vibrant = true)
        val blue = ArtSwatch(Color.Blue, 50, vibrant = true)
        assertEquals(Color.Blue, pickArtColor(listOf(red, grey, blue)))
        assertEquals(Color.Gray, pickArtColor(listOf(ArtSwatch(Color.Black, 3, false), grey)))
        assertNull(pickArtColor(emptyList()))
    }
}
