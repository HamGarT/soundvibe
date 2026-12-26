package com.hamgar.soundvibe.feature.friends

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtworkTintTest {
    @Test
    fun colorfulCoverAreaWinsOverBlackAndSmallAccent() {
        val pixels = IntArray(100) { 0xFF080808.toInt() }
        for (index in 0 until 35) pixels[index] = 0xFF305FCC.toInt()
        for (index in 35 until 40) pixels[index] = 0xFFCC3030.toInt()

        val tint = assertNotNull(selectArtworkTint(pixels, 10, 10))
        val red = (tint ushr 16) and 0xFF
        val blue = tint and 0xFF
        assertTrue(blue > red)
    }

    @Test
    fun grayscaleCoverUsesFallback() {
        val pixels = IntArray(16) { if (it % 2 == 0) 0xFF080808.toInt() else 0xFFEEEEEE.toInt() }
        assertNull(selectArtworkTint(pixels, 4, 4))
    }
}
