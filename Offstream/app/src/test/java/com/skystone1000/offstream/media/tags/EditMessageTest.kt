package com.skystone1000.offstream.media.tags

import org.junit.Assert.assertEquals
import org.junit.Test

class EditMessageTest {
    private fun ids(n: Int) = List(n) { "$it" }

    @Test fun everythingWorked() = assertEquals("Saved", EditResult(changed = ids(12)).message())
    @Test fun oneSong_saysWhy() {
        assertEquals("This file’s tags can’t be changed safely", EditResult(refused = ids(1)).message())
        assertEquals("The song couldn’t be changed", EditResult(failed = ids(1)).message())
    }
    @Test fun someOfAnAlbum() = assertEquals("3 of 12 songs couldn’t be changed", EditResult(changed = ids(9), refused = ids(1), failed = ids(2)).message())
    @Test fun noSpace() = assertEquals("Not enough storage", EditResult(notEnoughSpace = true).message())
}
