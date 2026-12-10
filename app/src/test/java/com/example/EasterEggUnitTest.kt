package com.example

import com.example.core.model.CatalogTitle
import com.example.core.model.CinephilePassportCalculator
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.core.model.EasterEggTerminalParser
import com.example.core.model.TerminalCommandResult
import com.example.core.model.TimeOfDaySlot
import com.example.core.model.WatchStatistics
import com.example.sandbox.player.PcmSpectrumAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class EasterEggUnitTest {

    @Test
    fun `all six easter eggs expose complete documentation and unique codes`() {
        val eggs = EasterEggId.entries
        assertEquals(6, eggs.size)
        assertEquals(6, eggs.map { it.code }.distinct().size)
        eggs.forEach { egg ->
            assertTrue("Missing title for ${egg.name}", egg.title.isNotBlank())
            assertTrue("Missing activationRule for ${egg.name}", egg.activationRule.isNotBlank())
            assertTrue("Missing crypticHint for ${egg.name}", egg.crypticHint.isNotBlank())
            assertTrue("Missing summary for ${egg.name}", egg.summary.isNotBlank())
            assertTrue("Missing scopeDescription for ${egg.name}", egg.scopeDescription.isNotBlank())
        }
    }

    @Test
    fun `terminal parser handles secret double-slash commands without colliding with title searches`() {
        assertEquals(
            TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.NOIR),
            EasterEggTerminalParser.parse("  //NOIR "),
        )
        assertEquals(
            TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.MATRIX),
            EasterEggTerminalParser.parse("//matrix"),
        )
        assertEquals(
            TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.NONE),
            EasterEggTerminalParser.parse("//clear"),
        )
        assertEquals(
            TerminalCommandResult.TogglePrismOverdrive,
            EasterEggTerminalParser.parse("//prism"),
        )
        assertEquals(
            TerminalCommandResult.OpenVault,
            EasterEggTerminalParser.parse("//bóveda"),
        )
        assertEquals(
            TerminalCommandResult.OpenVault,
            EasterEggTerminalParser.parse("//vault"),
        )
        assertTrue(EasterEggTerminalParser.parse("//desconocido") is TerminalCommandResult.UnknownCommand)

        // Regular movie searches containing the same words must NEVER trigger hidden commands
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("The Matrix"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("Matrix Resurrections"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("Film Noir"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse(""))
    }

    @Test
    fun `cinephile passport calculator derives 35mm reel length speed savings and archetypes`() {
        val emptyStats = WatchStatistics(totalWatchTimeMs = 60_000L)
        val apprentice = CinephilePassportCalculator.compute(emptyStats, emptyList())
        assertEquals("Proyeccionista Aprendiz", apprentice.archetypeTitle)

        // 120 minutes watched at 1.5x speed -> 3283m of 35mm film, 60 min saved vs 1.0x
        val powerStats = WatchStatistics(
            totalWatchTimeMs = 120 * 60_000L,
            moviesWatchTimeMs = 20 * 60_000L,
            seriesWatchTimeMs = 20 * 60_000L,
            animeWatchTimeMs = 80 * 60_000L,
            weightedAverageSpeed = 1.5f,
            completedTitlesCount = 4,
            totalLibraryTitlesCount = 8,
            bestStreakDays = 7,
            currentStreakDays = 4,
            peakTimeSlot = TimeOfDaySlot.NIGHT,
        )
        val sakuga = CinephilePassportCalculator.compute(powerStats, emptyList<CatalogTitle>())
        assertEquals("Archivista Sakuga", sakuga.archetypeTitle)
        assertEquals((120 * 27.36).roundToInt(), sakuga.reelMeters35mm)
        assertEquals(60, sakuga.minutesSavedBySpeed)
        assertEquals(50, sakuga.completionRatePercent)
        assertTrue(sakuga.animeScore > sakuga.moviesScore)
        assertTrue(sakuga.consistencyScore in 0.2f..1f)

        val nightStats = powerStats.copy(peakTimeSlot = TimeOfDaySlot.LATE_NIGHT)
        val nightOwl = CinephilePassportCalculator.compute(nightStats, emptyList())
        assertEquals("Búho Nocturno 4K", nightOwl.archetypeTitle)
    }

    @Test
    fun `pcm spectrum analyzer separates low bass tone from midrange tone accurately`() {
        val analyzer = PcmSpectrumAnalyzer()
        val sampleRate = 48_000
        analyzer.configure(sampleRate)

        val frames = 1024
        val bassBuf = ByteBuffer.allocate(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 110.0 * i / sampleRate) * 24_000.0).toInt().toShort()
            bassBuf.putShort(s)
            bassBuf.putShort(s)
        }
        bassBuf.flip()
        analyzer.ingestInterleaved16BitPcm(bassBuf, frameCount = frames, channelCount = 2, sampleRate = sampleRate)

        val bassBands = FloatArray(PcmSpectrumAnalyzer.BAND_COUNT)
        analyzer.copyBands(bassBands)
        // Band 1 is 110 Hz, Band 6 is 1300 Hz
        assertTrue("Expected 110Hz band (${bassBands[1]}) >> 1300Hz band (${bassBands[6]})", bassBands[1] > bassBands[6] * 2f)
        assertTrue("Expected audible peak > 0.3", bassBands[1] > 0.3f)

        analyzer.reset()
        val highBuf = ByteBuffer.allocate(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 3_400.0 * i / sampleRate) * 24_000.0).toInt().toShort()
            highBuf.putShort(s)
            highBuf.putShort(s)
        }
        highBuf.flip()
        analyzer.ingestInterleaved16BitPcm(highBuf, frameCount = frames, channelCount = 2, sampleRate = sampleRate)

        val highBands = FloatArray(PcmSpectrumAnalyzer.BAND_COUNT)
        analyzer.copyBands(highBands)
        // Band 8 is 3400 Hz, Band 1 is 110 Hz
        assertTrue("Expected 3400Hz band (${highBands[8]}) >> 110Hz band (${highBands[1]})", highBands[8] > highBands[1] * 2f)

        analyzer.decayToSilence()
        val decayed = FloatArray(PcmSpectrumAnalyzer.BAND_COUNT)
        analyzer.copyBands(decayed)
        assertTrue(decayed[8] < highBands[8])
    }
}
