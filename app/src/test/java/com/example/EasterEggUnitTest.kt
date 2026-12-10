package com.example

import com.example.core.model.CatalogTitle
import com.example.core.model.CinephilePassportCalculator
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.core.model.EasterEggTerminalParser
import com.example.core.model.MediaCategory
import com.example.core.model.TerminalCommandResult
import com.example.core.model.TimeOfDaySlot
import com.example.core.model.TimeSlotStat
import com.example.core.model.TitleWatchStat
import com.example.core.model.WatchStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class EasterEggUnitTest {

    @Test
    fun `all three easter eggs expose complete documentation without removed vault or quality jargon`() {
        val eggs = EasterEggId.entries
        assertEquals(3, eggs.size)
        assertEquals(3, eggs.map { it.code }.distinct().size)
        eggs.forEach { egg ->
            assertTrue("Missing title for ${egg.name}", egg.title.isNotBlank())
            assertTrue("Missing activationRule for ${egg.name}", egg.activationRule.isNotBlank())
            assertTrue("Missing crypticHint for ${egg.name}", egg.crypticHint.isNotBlank())
            assertTrue("Missing summary for ${egg.name}", egg.summary.isNotBlank())
            assertTrue("Missing scopeDescription for ${egg.name}", egg.scopeDescription.isNotBlank())
            val combined = "${egg.title} ${egg.activationRule} ${egg.summary}"
            assertFalse(combined.contains("Bóveda Secreta", ignoreCase = true))
            assertFalse(combined.contains("Auto IA", ignoreCase = true))
        }
    }

    @Test
    fun `terminal parser handles noir, matrix, and clear while treating removed commands as unknown`() {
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
        assertTrue(EasterEggTerminalParser.parse("//prism") is TerminalCommandResult.UnknownCommand)
        assertTrue(EasterEggTerminalParser.parse("//bóveda") is TerminalCommandResult.UnknownCommand)
        assertTrue(EasterEggTerminalParser.parse("//vault") is TerminalCommandResult.UnknownCommand)
        assertTrue(EasterEggTerminalParser.parse("//desconocido") is TerminalCommandResult.UnknownCommand)

        // Regular movie searches containing the same words must NEVER trigger hidden commands
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("The Matrix"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("Matrix Resurrections"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse("Film Noir"))
        assertEquals(TerminalCommandResult.NotACommand, EasterEggTerminalParser.parse(""))
    }

    @Test
    fun `cinephile passport calculator derives dynamic behavioral telemetry without hardware buzzwords`() {
        val emptyStats = WatchStatistics(totalWatchTimeMs = 60_000L)
        val starter = CinephilePassportCalculator.compute(emptyStats, emptyList())
        assertEquals("Inicio de Bitácora", starter.archetypeTitle)
        assertEquals("SIN ACTIVIDAD", starter.archetypeBadge)

        // 120 minutes watched at 1.5x speed -> 3283m of 35mm film, 60 min saved vs 1.0x
        val powerStats = WatchStatistics(
            totalWatchTimeMs = 120 * 60_000L,
            moviesWatchTimeMs = 20 * 60_000L,
            seriesWatchTimeMs = 20 * 60_000L,
            animeWatchTimeMs = 80 * 60_000L,
            weightedAverageSpeed = 1.5f,
            completedTitlesCount = 4,
            watchedTitlesCount = 6,
            totalLibraryTitlesCount = 8,
            bestStreakDays = 7,
            currentStreakDays = 4,
            peakTimeSlot = TimeOfDaySlot.NIGHT,
            timeOfDayBreakdown = listOf(
                TimeSlotStat(TimeOfDaySlot.NIGHT, watchedMs = 90 * 60_000L),
                TimeSlotStat(TimeOfDaySlot.AFTERNOON, watchedMs = 30 * 60_000L),
            ),
            topTitles = listOf(
                TitleWatchStat(
                    videoUri = "file:///frieren.mkv",
                    title = "Frieren",
                    category = MediaCategory.ANIME,
                    watchedMs = 70 * 60_000L,
                    progressFraction = 0.8f,
                    isCompleted = false,
                ),
            ),
        )
        val animeProfile = CinephilePassportCalculator.compute(powerStats, emptyList<CatalogTitle>())
        assertEquals("Seguidor de Anime", animeProfile.archetypeTitle)
        assertEquals((120 * 27.36).roundToInt(), animeProfile.reelMeters35mm)
        assertEquals(60, animeProfile.minutesSavedBySpeed)
        assertEquals(50, animeProfile.completionRatePercent)
        assertEquals(67, animeProfile.animeSharePercent)
        assertEquals(75, animeProfile.peakSlotSharePercent)
        assertEquals("Noche (18–00h)", animeProfile.peakSlotLabel)
        assertEquals("Frieren", animeProfile.topTitleName)
        assertEquals(70, animeProfile.topTitleMinutes)
        assertTrue(animeProfile.animeScore > animeProfile.moviesScore)
        assertTrue(animeProfile.consistencyScore in 0.2f..1f)

        val nightStats = powerStats.copy(
            peakTimeSlot = TimeOfDaySlot.LATE_NIGHT,
            timeOfDayBreakdown = listOf(
                TimeSlotStat(TimeOfDaySlot.LATE_NIGHT, watchedMs = 80 * 60_000L),
                TimeSlotStat(TimeOfDaySlot.NIGHT, watchedMs = 40 * 60_000L),
            ),
        )
        val nightOwl = CinephilePassportCalculator.compute(nightStats, emptyList())
        assertEquals("Búho Nocturno", nightOwl.archetypeTitle)
        assertFalse(nightOwl.archetypeTitle.contains("4K", ignoreCase = true))
        assertFalse(nightOwl.archetypeSubtitle.contains("OLED", ignoreCase = true))
        assertFalse(nightOwl.archetypeSubtitle.contains("4K", ignoreCase = true))
        assertFalse(nightOwl.archetypeSubtitle.contains("gama alta", ignoreCase = true))
        assertTrue(nightOwl.archetypeSubtitle.contains("67%"))
    }
}
