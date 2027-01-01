package org.mz.mzdkplayer.ui.audioplayer.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSpectrumTest {
    private val center = AudioSpectrum.BAR_COUNT / 2

    @Test
    fun flatSpectrumHasOneCentralPeakAndMirroredQuietEdges() {
        val spectrum = AudioSpectrum()
        spectrum.submit(ByteArray(512) { 32 })
        spectrum.advance(50f)
        for (i in 0 until center) {
            assertEquals(spectrum.heightAt(i), spectrum.heightAt(2 * center - i), 0f)
            assertTrue(spectrum.heightAt(i) < spectrum.heightAt(i + 1))
        }
        assertTrue(spectrum.heightAt(0) < spectrum.heightAt(center) * 0.1f)
        assertTrue(spectrum.heightAt(center) in 0.4f..1f)
    }

    @Test
    fun bassStaysNearCenterAndHighNotesStillMoveTheSides() {
        val bass = AudioSpectrum()
        val treble = AudioSpectrum()
        val fft = ByteArray(512)
        fft[2] = -128
        bass.submit(fft)
        fft.fill(0)
        fft[511] = 127
        treble.submit(fft)
        bass.advance(40f)
        treble.advance(40f)
        assertTrue(bass.heightAt(center) > 0.5f)
        assertEquals(0f, bass.heightAt(0), 0f)
        assertEquals(0f, treble.heightAt(center), 0f)
        assertTrue(treble.heightAt(0) > 0f)
    }

    @Test
    fun dcSilenceAndIncompleteCapturesDoNotLeaveDots() {
        val spectrum = AudioSpectrum()
        spectrum.submit(byteArrayOf(42))
        spectrum.submit(ByteArray(512).apply { this[0] = -128; this[1] = 127 })
        assertFalse(spectrum.advance(16f))
        spectrum.submit(ByteArray(128) { -128 })
        assertTrue(spectrum.advance(16f))
        spectrum.submit(ByteArray(1024))
        repeat(90) { spectrum.advance(16f) }
        assertFalse(spectrum.advance(16f))
        for (i in 0 until AudioSpectrum.BAR_COUNT) assertEquals(0f, spectrum.heightAt(i), 0f)
    }

    @Test
    fun interpolationDependsOnElapsedTimeAndReleasesSlowerThanAttack() {
        val fast = AudioSpectrum()
        val slow = AudioSpectrum()
        for (spectrum in listOf(fast, slow)) spectrum.submit(ByteArray(512) { 64 })
        repeat(6) { fast.advance(16f) }
        repeat(3) { slow.advance(32f) }
        assertEquals(fast.heightAt(center), slow.heightAt(center), 0.0001f)
        val peak = fast.heightAt(center)
        fast.submit(ByteArray(512))
        fast.advance(96f)
        assertTrue(fast.heightAt(center) in peak * 0.4f..peak * 0.7f)
    }

    @Test
    fun missingUpdatesFadeToRestWithoutAnotherCapture() {
        val spectrum = AudioSpectrum()
        spectrum.submit(ByteArray(512) { 100 })
        spectrum.advance(40f)
        val first = spectrum.heightAt(center)
        spectrum.advance(16f)
        assertTrue(spectrum.heightAt(center) > first)
        repeat(100) { spectrum.advance(16f) }
        assertEquals(0f, spectrum.heightAt(center), 0f)
        assertFalse(spectrum.advance(16f))
    }
}
