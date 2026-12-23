package com.skystone1000.offstream.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmTest {
    private fun tones(rate: Int, frames: Int, vararg hz: Double) =
        FloatArray(frames) { i -> hz.sumOf { 0.4 * sin(2 * PI * it * i / rate) }.toFloat() }

    private fun PcmConverter.all(samples: FloatArray, frames: (Int) -> Int = { samples.size }): FloatArray {
        val out = ArrayList<FloatArray>()
        var at = 0
        while (at < samples.size) {
            val end = minOf(samples.size, at + frames(at))
            out += convert(samples.copyOfRange(at, end))
            at = end
        }
        out += finish()
        return FloatArray(out.sumOf { it.size }).also { all -> var n = 0; out.forEach { it.copyInto(all, n); n += it.size } }
    }

    /** How far the tones are above everything else, in dB, without the first and last 50 ms. */
    private fun purity(samples: FloatArray, rate: Int, vararg hz: Double): Double {
        val from = rate / 20
        val rest = DoubleArray(samples.size - 2 * from) { samples[from + it].toDouble() }
        val power = rest.sumOf { it * it }
        // Taking each tone out twice removes what they have of each other.
        repeat(3) {
            for (f in hz) {
                val w = 2 * PI * f / rate
                var a = 0.0; var b = 0.0; var cc = 0.0; var ss = 0.0; var cs = 0.0
                for (i in rest.indices) { val c = cos(w * i); val s = sin(w * i); a += rest[i] * c; b += rest[i] * s; cc += c * c; ss += s * s; cs += c * s }
                val det = cc * ss - cs * cs
                val x = (a * ss - b * cs) / det
                val y = (b * cc - a * cs) / det
                for (i in rest.indices) rest[i] -= x * cos(w * i) + y * sin(w * i)
            }
        }
        return 10 * log10(power / rest.sumOf { it * it })
    }

    @Test
    fun anotherRate_keepsTheTonesPure() {
        val hz = doubleArrayOf(1320.0, 9000.0)
        val at44 = PcmConverter(48_000, 1, 44_100, 1).all(tones(48_000, 48_000, *hz))
        assertTrue("48 to 44.1 kHz: ${purity(at44, 44_100, *hz)} dB", purity(at44, 44_100, *hz) >= 80)
        val at48 = PcmConverter(44_100, 1, 48_000, 1).all(tones(44_100, 44_100, *hz))
        assertTrue("44.1 to 48 kHz: ${purity(at48, 48_000, *hz)} dB", purity(at48, 48_000, *hz) >= 80)
        val level = at48.maxOf { it }
        assertEquals("as loud as before", tones(48_000, 48_000, *hz).maxOf { it }, level, 0.01f)
    }

    @Test
    fun whatTheLowerRateCantHold_isCutOff() {
        val out = PcmConverter(96_000, 1, 44_100, 1).all(tones(96_000, 96_000, 30_000.0))
        val loudest = out.copyOfRange(2_205, out.size - 2_205).maxOf { kotlin.math.abs(it) }
        assertTrue("$loudest", loudest < 0.4 / 10_000)
    }

    @Test
    fun aSecondStaysASecond_inPiecesOfAnySize() {
        val samples = tones(44_100, 44_100, 1320.0)
        val whole = PcmConverter(44_100, 1, 48_000, 1).all(samples)
        assertEquals(48_000.0, whole.size.toDouble(), 1.0)
        val random = Random(1)
        assertArrayEquals(whole, PcmConverter(44_100, 1, 48_000, 1).all(samples) { random.nextInt(1, 5_001) }, 0f)
        assertArrayEquals(whole.copyOf(500), PcmConverter(44_100, 1, 48_000, 1).all(samples.copyOf(2_000)) { 1 }.copyOf(500), 0f)
        assertEquals(44_100.0, PcmConverter(48_000, 1, 44_100, 1).all(tones(48_000, 48_000, 1320.0)).size.toDouble(), 1.0)
    }

    @Test
    fun theSameRate_changesNoSample() {
        val samples = tones(44_100, 1_000, 1320.0)
        assertArrayEquals(samples, PcmConverter(44_100, 1, 44_100, 1).all(samples), 0f)
        assertArrayEquals(samples, PcmConverter(44_100, 2, 44_100, 2).all(samples), 0f)
    }

    @Test
    fun channels() {
        assertArrayEquals(floatArrayOf(.1f, .1f, .2f, .2f), PcmConverter(44_100, 1, 44_100, 2).all(floatArrayOf(.1f, .2f)), 0f)
        assertArrayEquals(floatArrayOf(.2f, -.1f), PcmConverter(44_100, 2, 44_100, 1).all(floatArrayOf(.1f, .3f, .1f, -.3f)), 1e-6f)
        val front = PcmConverter(44_100, 6, 44_100, 2).all(floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f))
        assertEquals("surround isn't louder than it can be", 2, front.size)
        front.forEach { assertEquals(1f, it, 1e-6f) }
    }

    @Test
    fun aFasterRateAndMoreChannels_atOnce() {
        val out = PcmConverter(44_100, 1, 48_000, 2).all(tones(44_100, 44_100, 1320.0))
        assertEquals(96_000.0, out.size.toDouble(), 2.0)
        val left = FloatArray(out.size / 2) { out[2 * it] }
        assertArrayEquals(left, FloatArray(out.size / 2) { out[2 * it + 1] }, 0f)
        assertTrue(purity(left, 48_000, 1320.0) >= 80)
    }
}
