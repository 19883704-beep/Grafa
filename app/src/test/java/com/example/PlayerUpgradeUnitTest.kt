package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.core.model.EpisodeCarouselState
import com.example.core.model.OfflineSubtitleLanguage
import com.example.core.model.VideoItem
import com.example.sandbox.player.LiveAudioTapProcessor
import com.example.sandbox.player.GrafenoChannelMixAudioProcessor
import com.example.sandbox.player.PcmAudioRingBuffer
import com.example.sandbox.subtitles.OfflineLiveSubtitleSandbox
import com.example.sandbox.subtitles.OfflineSubtitleState
import com.google.mlkit.nl.translate.TranslateLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class PlayerUpgradeUnitTest {

    @Test
    fun `channel mixer downmixes 5_1 and 7_1 without clipping and folds to mono cleanly`() {
        // 5.1 peak: FL, FR, FC, LFE, BL, BR all near max short
        val surround51 = shortArrayOf(30_000, 10_000, 28_000, 20_000, 24_000, 12_000)
        val (l51, r51) = GrafenoChannelMixAudioProcessor.downmixToStereoSample(surround51, 6)
        assertTrue("Expected left channel > right channel from FL+BL weighting", l51 > r51)
        assertTrue("Expected non-clipping valid short", l51 <= Short.MAX_VALUE && r51 <= Short.MAX_VALUE)

        // 7.1 peak: max positive across all 8 channels must remain clamped inside 16-bit range
        val max71 = ShortArray(8) { Short.MAX_VALUE }
        val (l71, r71) = GrafenoChannelMixAudioProcessor.downmixToStereoSample(max71, 8)
        assertTrue(l71 > 0 && l71 <= Short.MAX_VALUE)
        assertTrue(r71 > 0 && r71 <= Short.MAX_VALUE)

        // Stereo -> Mono equal fold-down
        val monoFromStereo = GrafenoChannelMixAudioProcessor.foldToMonoSample(shortArrayOf(12_000, -4_000), 2)
        assertEquals(4_000.toShort(), monoFromStereo)

        // Mono from asymmetric 5.1 produces balanced non-zero average
        val monoFrom51 = GrafenoChannelMixAudioProcessor.foldToMonoSample(surround51, 6)
        assertTrue(monoFrom51 > 0)
    }

    @Test
    fun `pcm ring buffer preserves FIFO order and overwrites oldest bytes on overflow`() {
        val ring = PcmAudioRingBuffer(capacityBytes = 32_000)
        val firstChunk = ByteArray(20_000) { (it % 127).toByte() }
        val secondChunk = ByteArray(20_000) { ((it + 50) % 127).toByte() }

        ring.write(firstChunk, 0, firstChunk.size)
        assertEquals(20_000, ring.availableBytes())

        // Overflow 32_000 capacity by 8_000 bytes: oldest 8_000 of firstChunk dropped
        ring.write(secondChunk, 0, secondChunk.size)
        assertEquals(32_000, ring.availableBytes())

        val out = ByteArray(32_000)
        val read = ring.read(out, 0, out.size)
        assertEquals(32_000, read)
        assertEquals(0, ring.availableBytes())

        // First byte read should equal firstChunk[8_000]
        assertEquals(firstChunk[8_000], out[0])
        // Last byte read should equal secondChunk[19_999]
        assertEquals(secondChunk[19_999], out[31_999])
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `live audio tap resamples 48khz stereo to 16khz mono and preserves passthrough`() {
        val ring = PcmAudioRingBuffer(capacityBytes = 64_000)
        val tap = LiveAudioTapProcessor(ring)

        val configured = tap.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        assertEquals(48_000, configured.sampleRate)
        assertEquals(2, configured.channelCount)
        @Suppress("DEPRECATION")
        tap.flush()

        val frames = 4_800 // 100ms at 48kHz
        val input = ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            input.putShort(6_000)
            input.putShort(2_000)
        }
        input.flip()

        // When tap is disabled, output passes through and ring buffer stays empty
        tap.tapEnabled = false
        tap.queueInput(input)
        val disabledOut = tap.output
        assertEquals(frames * 4, disabledOut.remaining())
        assertEquals(0, ring.availableBytes())

        // Rewind and enable tap
        input.rewind()
        tap.tapEnabled = true
        tap.queueInput(input)
        val enabledOut = tap.output
        assertEquals(frames * 4, enabledOut.remaining())

        // Expect ~1600 samples = 3200 bytes for 100ms at 16kHz 16-bit mono
        val tappedBytes = ring.availableBytes()
        assertTrue("Expected ~3200 bytes tapped, got $tappedBytes", abs(tappedBytes - 3_200) <= 4)

        val tapped = ByteArray(tappedBytes)
        ring.read(tapped, 0, tapped.size)
        val firstSample = ByteBuffer.wrap(tapped, 0, 2).order(ByteOrder.LITTLE_ENDIAN).getShort()
        assertEquals(4_000.toShort(), firstSample)
    }

    @Test
    fun `offline subtitle language resolution and display line priority cover es en ja ko`() {
        assertEquals(
            OfflineSubtitleLanguage.JAPANESE,
            OfflineLiveSubtitleSandbox.resolveEffectiveSourceLanguage(OfflineSubtitleLanguage.AUTO, "Japonés (jpn)"),
        )
        assertEquals(
            OfflineSubtitleLanguage.KOREAN,
            OfflineLiveSubtitleSandbox.resolveEffectiveSourceLanguage(OfflineSubtitleLanguage.AUTO, "ko"),
        )
        assertEquals(
            OfflineSubtitleLanguage.SPANISH,
            OfflineLiveSubtitleSandbox.resolveEffectiveSourceLanguage(OfflineSubtitleLanguage.AUTO, "Español Latino"),
        )
        assertEquals(
            OfflineSubtitleLanguage.ENGLISH,
            OfflineLiveSubtitleSandbox.resolveEffectiveSourceLanguage(OfflineSubtitleLanguage.AUTO, "eng"),
        )
        assertEquals(
            OfflineSubtitleLanguage.JAPANESE,
            OfflineLiveSubtitleSandbox.resolveEffectiveSourceLanguage(OfflineSubtitleLanguage.JAPANESE, "Español"),
        )

        assertEquals(TranslateLanguage.SPANISH, OfflineLiveSubtitleSandbox.toMlKitLang(OfflineSubtitleLanguage.SPANISH))
        assertEquals(TranslateLanguage.ENGLISH, OfflineLiveSubtitleSandbox.toMlKitLang(OfflineSubtitleLanguage.ENGLISH))
        assertEquals(TranslateLanguage.JAPANESE, OfflineLiveSubtitleSandbox.toMlKitLang(OfflineSubtitleLanguage.JAPANESE))
        assertEquals(TranslateLanguage.KOREAN, OfflineLiveSubtitleSandbox.toMlKitLang(OfflineSubtitleLanguage.KOREAN))

        assertEquals("ja-JP", OfflineLiveSubtitleSandbox.speechLocaleFor(OfflineSubtitleLanguage.JAPANESE))
        assertEquals("ko-KR", OfflineLiveSubtitleSandbox.speechLocaleFor(OfflineSubtitleLanguage.KOREAN))

        assertTrue(
            OfflineLiveSubtitleSandbox.buildDisplayLines(
                OfflineSubtitleState(isEnabled = false, liveText = "Hola"),
            ).isEmpty(),
        )
        assertEquals(
            listOf("Texto traducido"),
            OfflineLiveSubtitleSandbox.buildDisplayLines(
                OfflineSubtitleState(
                    isEnabled = true,
                    translatedTrackText = "Texto traducido",
                    partialText = "Parcial",
                    liveText = "Final",
                ),
            ),
        )
        assertEquals(
            listOf("Parcial"),
            OfflineLiveSubtitleSandbox.buildDisplayLines(
                OfflineSubtitleState(
                    isEnabled = true,
                    partialText = "Parcial",
                    liveText = "Final",
                ),
            ),
        )
    }

    @Test
    fun `episode carousel filters visible episodes accurately by selected season`() {
        val ep1 = sampleEpisode("S01E01", season = 1, episode = 1)
        val ep2 = sampleEpisode("S01E02", season = 1, episode = 2)
        val ep3 = sampleEpisode("S02E01", season = 2, episode = 1)

        val allSeasons = EpisodeCarouselState(
            seriesTitle = "Anime Test",
            episodes = listOf(ep1, ep2, ep3),
            seasons = listOf(1, 2),
            selectedSeason = null,
            currentVideoUri = ep2.uri,
        )
        assertEquals(3, allSeasons.visibleEpisodes.size)

        val seasonTwoOnly = allSeasons.copy(selectedSeason = 2)
        assertEquals(listOf(ep3), seasonTwoOnly.visibleEpisodes)
    }

    @Test
    fun `buildEpisodeCarouselState shows all 1 to 5 episodes even when only ep1 has seasonNumber`() {
        val ep1 = sampleEpisode("S01E01", season = 1, episode = 1).copy(
            folderName = "The Saint's Magic Power is Omnipotent",
            title = "The Saint's Magic Power is Omnipotent",
            fileName = "The Saint's Magic Power is Omnipotent - 01.mkv",
        )
        val ep2 = ep1.copy(
            uri = "content://media/video/02",
            title = "The Saint's Magic Power is Omnipotent - 02",
            fileName = "The Saint's Magic Power is Omnipotent - 02.mkv",
            seasonNumber = null,
            episodeNumber = null,
        )
        val ep3 = ep1.copy(
            uri = "content://media/video/03",
            title = "03",
            fileName = "03.mkv",
            seasonNumber = null,
            episodeNumber = null,
        )
        val ep4 = ep1.copy(
            uri = "content://media/video/04",
            title = "Capítulo 4",
            fileName = "Capítulo 4.mkv",
            seasonNumber = null,
            episodeNumber = null,
        )
        val ep5 = ep1.copy(
            uri = "content://media/video/05",
            title = "E5",
            fileName = "E5.mkv",
            seasonNumber = null,
            episodeNumber = null,
        )

        val state = com.example.data.repository.MediaLibraryRepository.buildEpisodeCarouselState(
            allItems = listOf(ep4, ep2, ep5, ep1, ep3),
            videoUri = ep1.uri,
        )
        assertEquals(null, state.selectedSeason)
        assertEquals(5, state.visibleEpisodes.size)
        assertEquals(listOf(1, 2, 3, 4, 5), state.visibleEpisodes.map { it.episodeNumber })
    }

    @Test
    fun `subtitle presets and dual line display output work correctly`() {
        val selectable = com.example.core.model.SubtitleStylePreset.selectablePresets
        assertEquals(8, selectable.size)
        assertTrue(com.example.core.model.SubtitleStylePreset.CUSTOM !in selectable)
        assertTrue(com.example.core.model.SubtitleStylePreset.ANIME_DUAL.dualLineRecommended)

        val sameTextDual = OfflineLiveSubtitleSandbox.buildDualDisplay(
            state = OfflineSubtitleState(
                isEnabled = true,
                liveText = "Hola mundo",
                sourceLiveText = "Hola mundo",
            ),
            dualLineEnabled = true,
        )
        assertEquals(listOf("Hola mundo"), sameTextDual.primaryLines)
        assertTrue("Identical source and target text must not duplicate second line", sameTextDual.secondaryOriginLines.isEmpty())

        val animeDual = OfflineLiveSubtitleSandbox.buildDualDisplay(
            state = OfflineSubtitleState(
                isEnabled = true,
                translatedTrackText = "¿Te encuentras bien ahora?",
                sourceTrackText = "今は大丈夫ですか？",
            ),
            dualLineEnabled = true,
        )
        assertEquals(listOf("¿Te encuentras bien ahora?"), animeDual.primaryLines)
        assertEquals(listOf("今は大丈夫ですか？"), animeDual.secondaryOriginLines)

        val singleLineMode = OfflineLiveSubtitleSandbox.buildDualDisplay(
            state = OfflineSubtitleState(
                isEnabled = true,
                translatedTrackText = "¿Te encuentras bien ahora?",
                sourceTrackText = "今は大丈夫ですか？",
            ),
            dualLineEnabled = false,
        )
        assertEquals(listOf("¿Te encuentras bien ahora?"), singleLineMode.primaryLines)
        assertTrue(singleLineMode.secondaryOriginLines.isEmpty())
    }

    private fun sampleEpisode(id: String, season: Int, episode: Int): VideoItem = VideoItem(
        uri = "content://media/video/$id",
        folderUri = "content://folder/1",
        folderName = "Anime Test",
        title = "Anime Test $id",
        fileName = "Anime_Test_$id.mkv",
        containerFormat = "mkv",
        durationMs = 1_440_000L,
        sizeBytes = 400_000_000L,
        width = 1920,
        height = 1080,
        thumbnailPath = null,
        accentColorArgb = 0xFF35C5F4L,
        sidecarSubtitleUri = null,
        sidecarSubtitleMime = null,
        lastPositionMs = 0L,
        lastPlayedAt = 0L,
        dateAddedMs = 1_000L,
        isPinnedDirectPick = false,
        seasonNumber = season,
        episodeNumber = episode,
    )
}
