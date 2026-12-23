package com.skystone1000.offstream.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class MissingLabelTest {
    @Test fun line_saysHowMany() = assertEquals(
        listOf("3 songs aren’t on this phone", "1 song isn’t on this phone", "2 videos aren’t on this phone", "3 files aren’t on this phone"),
        listOf(3 to 0, 1 to 0, 2 to 2, 3 to 1).map { (all, videos) -> Missing(all, videos).line },
    )

    @Test fun question_fitsTheNumber() = assertEquals(
        listOf("3 missing songs", "1 missing song", "2 missing videos", "3 missing files"),
        listOf(3 to 0, 1 to 0, 2 to 2, 3 to 1).map { (all, videos) -> Missing(all, videos).name },
    )
}
