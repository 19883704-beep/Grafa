package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.LibraryTab
import com.example.core.model.MediaCategory
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.ApiKeyCipher
import com.example.core.util.UriSecurityValidator
import com.example.data.local.GrafenoDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.local.VideoEntryEntity
import com.example.data.repository.MediaLibraryRepository
import com.example.sandbox.metadata.GeminiRestClient
import com.example.sandbox.metadata.MetadataAgentOrchestrator
import com.example.sandbox.metadata.OpenCatalogClient
import com.example.sandbox.player.VideoChapterExtractor
import com.example.sandbox.storage.FolderScannerSandbox
import com.example.sandbox.storage.SafFileManagerSandbox
import com.example.sandbox.subtitles.SubtitleSandbox
import com.example.sandbox.thumbnail.ThumbnailSandbox
import com.example.ui.library.LibraryViewModel
import com.example.ui.library.SettingsSubpage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class ProductionHardeningAndFeaturesTest {

    private var dbToClose: GrafenoDatabase? = null

    @After
    fun tearDown() {
        dbToClose?.close()
        dbToClose = null
    }

    @Test
    fun `room database v5 stores and toggles private vault and remote stream flags cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GrafenoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dbToClose = db
        val dao = db.grafenoDao()

        val streamEntity = VideoEntryEntity(
            uri = "https://cdn.example.org/trailer.m3u8",
            folderUri = "https://streams",
            folderName = "Enlaces HTTPS",
            title = "Trailer Oficial",
            fileName = "trailer.m3u8",
            containerFormat = "M3U8",
            durationMs = 120_000L,
            sizeBytes = 0L,
            width = 3840,
            height = 2160,
            thumbnailPath = null,
            accentColorArgb = 0xFF35C5F4L,
            sidecarSubtitleUri = null,
            sidecarSubtitleMime = null,
            dateAddedMs = 1_700_000_000_000L,
            isPinnedDirectPick = true,
            isPrivateVault = false,
            isRemoteStream = true,
        )
        dao.upsertVideos(listOf(streamEntity))

        val loadedBefore = dao.getVideoByUri(streamEntity.uri)
        assertNotNull(loadedBefore)
        assertTrue(loadedBefore!!.isRemoteStream)
        assertFalse(loadedBefore.isPrivateVault)

        dao.setVideoPrivateVault(streamEntity.uri, true)
        val rowsAfter = dao.observeAllVideosWithProgress().first()
        val updated = rowsAfter.firstOrNull { it.uri == streamEntity.uri }
        assertNotNull(updated)
        assertTrue(updated!!.isPrivateVault)
        assertTrue(updated.isRemoteStream)
    }

    @Test
    fun `migration 4 to 5 adds isPrivateVault and isRemoteStream columns preserving existing rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_entries (
                        uri TEXT NOT NULL PRIMARY KEY,
                        folderUri TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        containerFormat TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        width INTEGER NOT NULL,
                        height INTEGER NOT NULL,
                        thumbnailPath TEXT,
                        accentColorArgb INTEGER NOT NULL,
                        sidecarSubtitleUri TEXT,
                        sidecarSubtitleMime TEXT,
                        dateAddedMs INTEGER NOT NULL,
                        isPinnedDirectPick INTEGER NOT NULL,
                        detectedCategory TEXT,
                        synopsis TEXT,
                        studioOrAuthor TEXT,
                        seasonNumber INTEGER,
                        episodeNumber INTEGER,
                        releaseYear INTEGER,
                        genres TEXT,
                        posterRemoteUrl TEXT,
                        metadataSource TEXT,
                        identificationConfidence REAL NOT NULL DEFAULT 0,
                        isMetadataLocked INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO video_entries (
                        uri, folderUri, folderName, title, fileName, containerFormat,
                        durationMs, sizeBytes, width, height, accentColorArgb,
                        dateAddedMs, isPinnedDirectPick
                    ) VALUES (
                        'file:///movie.mkv', 'content://tree', 'Movies', 'Movie',
                        'movie.mkv', 'MKV', 60000, 1000, 1920, 1080, 0, 100, 0
                    )
                    """.trimIndent(),
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build(),
        )
        try {
            val db = helper.writableDatabase
            GrafenoDatabase.MIGRATION_4_5.migrate(db)
            db.query("SELECT isPrivateVault, isRemoteStream FROM video_entries WHERE uri = 'file:///movie.mkv'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(0, cursor.getInt(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `https stream validator and safe dns enforce strict anti ssrf rules`() {
        val blocked = listOf(
            "",
            "   ",
            "http://cdn.example.org/video.mp4",
            "https://localhost/stream.m3u8",
            "https://127.0.0.1/stream.mp4",
            "https://10.0.0.4/stream.mp4",
            "https://172.16.5.4/stream.mp4",
            "https://192.168.1.50/stream.mp4",
            "https://169.254.169.254/latest/meta-data",
            "https://[::1]/stream.mp4",
            "https://user:secret@cdn.example.org/stream.mp4",
            "https://cdn.example.org", // empty path and query
            "file:///storage/emulated/0/Movies/film.mkv",
        )
        blocked.forEach { url ->
            assertNull("Expected blocked stream URL: $url", UriSecurityValidator.sanitizeOptionalHttpsStreamUrl(url))
        }

        val validMp4 = "https://cdn.example.org/movies/blade_runner.mp4"
        val validHls = "https://stream.example.org/live/master.m3u8?token=abc"
        assertEquals(validMp4, UriSecurityValidator.sanitizeOptionalHttpsStreamUrl(validMp4))
        assertEquals(validHls, UriSecurityValidator.sanitizeOptionalHttpsStreamUrl(validHls))

        val blockedHosts = listOf("localhost", "127.0.0.1", "10.0.0.1", "192.168.0.1", "nas.local", "internal")
        blockedHosts.forEach { host ->
            var threw = false
            try {
                UriSecurityValidator.SafePublicNetworkDns.lookup(host)
            } catch (_: UnknownHostException) {
                threw = true
            }
            assertTrue("Expected SafePublicNetworkDns to block $host", threw)
        }
    }

    @Test
    fun `api key cipher reports legacy plaintext, valid encryption, and invalidated keystore status`() {
        val legacy = ApiKeyCipher.decryptWithStatus("AIzaLegacyPlaintextKey99")
        assertEquals("AIzaLegacyPlaintextKey99", legacy.key)
        assertTrue(legacy.isLegacyPlaintext)
        assertFalse(legacy.keystoreInvalidated)

        val encrypted = ApiKeyCipher.encrypt("AIzaFreshEncryptedKey2026")
        assertTrue(ApiKeyCipher.isEncryptedFormat(encrypted))
        val validResult = ApiKeyCipher.decryptWithStatus(encrypted)
        assertEquals("AIzaFreshEncryptedKey2026", validResult.key)
        assertFalse(validResult.isLegacyPlaintext)
        assertFalse(validResult.keystoreInvalidated)

        val corruptedCipher = "enc:v1:AAAA:BBBB"
        val invalidated = ApiKeyCipher.decryptWithStatus(corruptedCipher)
        assertEquals("", invalidated.key)
        assertTrue(invalidated.keystoreInvalidated)

        val malformedPayload = "enc:v1:only_one_part"
        val malformed = ApiKeyCipher.decryptWithStatus(malformedPayload)
        assertEquals("", malformed.key)
        assertTrue(malformed.keystoreInvalidated)
    }

    @Test
    fun `video chapter extractor parses mp4 chpl and mkv ebml embedded chapters accurately`() {
        // 1. Synthetic ISO-BMFF MP4: ftyp(8) + moov(udta(chpl))
        val chplPayload = ByteArrayOutputStream().apply {
            write(1) // version = 1
            write(byteArrayOf(0, 0, 0)) // flags
            write(byteArrayOf(0, 0, 0, 0)) // reserved (version >= 1)
            write(2) // chapter count
            val writeEntry = { ms: Long, title: String ->
                val units100Ns = ms * 10_000L
                write(ByteBuffer.allocate(8).putLong(units100Ns).array())
                val titleBytes = title.toByteArray(StandardCharsets.UTF_8)
                write(titleBytes.size)
                write(titleBytes)
            }
            writeEntry(0L, "Prólogo")
            writeEntry(95_000L, "Acto I")
        }.toByteArray()

        val chplBox = mp4Box("chpl", chplPayload)
        val udtaBox = mp4Box("udta", chplBox)
        val moovBox = mp4Box("moov", udtaBox)
        val ftypBox = mp4Box("ftyp", ByteArray(0))
        val mp4Stream = ByteArrayInputStream(ftypBox + moovBox)

        val mp4Chapters = VideoChapterExtractor.extractFromStream(mp4Stream)
        assertEquals(2, mp4Chapters.size)
        assertEquals("Prólogo", mp4Chapters[0].title)
        assertEquals(0L, mp4Chapters[0].startTimeMs)
        assertEquals(95_000L, mp4Chapters[0].endTimeMs)
        assertEquals("Acto I", mp4Chapters[1].title)
        assertEquals(95_000L, mp4Chapters[1].startTimeMs)

        // 2. Synthetic Matroska/MKV: EBML header + Segment(Chapters(EditionEntry(ChapterAtom x2)))
        val atom1 = buildEbmlChapterAtom(startMs = 0L, title = "Opening")
        val atom2 = buildEbmlChapterAtom(startMs = 120_000L, title = "Episodio 1")
        val editionEntry = ebmlElement(0x45B9L, 2, atom1 + atom2)
        val chaptersElem = ebmlElement(0x1043A770L, 4, editionEntry)
        val segmentElem = ebmlElement(0x18538067L, 4, chaptersElem)
        val ebmlHeader = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte(), 0x80.toByte())
        val mkvStream = ByteArrayInputStream(ebmlHeader + segmentElem)

        val mkvChapters = VideoChapterExtractor.extractFromStream(mkvStream)
        assertEquals(2, mkvChapters.size)
        assertEquals("Opening", mkvChapters[0].title)
        assertEquals(0L, mkvChapters[0].startTimeMs)
        assertEquals(120_000L, mkvChapters[0].endTimeMs)
        assertEquals("Episodio 1", mkvChapters[1].title)
        assertEquals(120_000L, mkvChapters[1].startTimeMs)
    }

    @Test
    fun `private vault filters items out of public catalog and auto locks on navigation away`() = runTest {
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, GrafenoDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            dbToClose = db

            val prefs = PreferencesDataStore(context)
            prefs.updateEnableDemoVideo(false)
            prefs.updateAutoScanOnLaunch(false)

            val supervisor = SandboxSupervisor()
            val repo = MediaLibraryRepository(
                dao = db.grafenoDao(),
                folderScanner = FolderScannerSandbox(context, supervisor),
                thumbnailSandbox = ThumbnailSandbox(context, supervisor),
                subtitleSandbox = SubtitleSandbox(context, supervisor),
                safFileManager = SafFileManagerSandbox(context, supervisor),
                metadataOrchestrator = MetadataAgentOrchestrator(
                    context = context,
                    openCatalog = OpenCatalogClient(),
                    geminiClient = GeminiRestClient(supervisor),
                    supervisor = supervisor,
                ),
                geminiClient = GeminiRestClient(supervisor),
                supervisor = supervisor,
            )

            val publicEntry = VideoEntryEntity(
                uri = "file:///public_movie.mkv",
                folderUri = "content://movies",
                folderName = "Movies",
                title = "Public Movie",
                fileName = "public_movie.mkv",
                containerFormat = "MKV",
                durationMs = 5_000_000L,
                sizeBytes = 1_000_000L,
                width = 3840,
                height = 2160,
                thumbnailPath = null,
                accentColorArgb = 0xFF00E5FFL,
                sidecarSubtitleUri = null,
                sidecarSubtitleMime = null,
                dateAddedMs = 200L,
                isPinnedDirectPick = true,
                isPrivateVault = false,
            )
            val secretEntry = publicEntry.copy(
                uri = "file:///secret_movie.mkv",
                title = "Secret Vault Clip",
                fileName = "secret_movie.mkv",
                isPrivateVault = true,
            )
            db.grafenoDao().upsertVideos(listOf(publicEntry, secretEntry))

            val vm = LibraryViewModel(
                repository = repo,
                preferences = prefs,
                supervisor = supervisor,
                cacheRootDir = context.cacheDir,
            )
            backgroundScope.launch(testDispatcher) { vm.uiState.collect {} }
            advanceUntilIdle()

            val loaded = vm.uiState.first { state ->
                state.allVideos.any { it.uri == publicEntry.uri }
            }
            assertFalse(loaded.allVideos.any { it.uri == secretEntry.uri })
            assertFalse(loaded.catalogTitles.any { title -> title.episodes.any { it.uri == secretEntry.uri } })
            assertTrue(loaded.privateVaultVideos.any { it.uri == secretEntry.uri })

            // Unlock inside PRIVATE_VAULT subpage and verify auto-lock on leaving
            vm.selectTab(LibraryTab.SETTINGS)
            vm.openSettingsSubpage(SettingsSubpage.PRIVATE_VAULT)
            vm.setPrivateVaultUnlocked(true)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.isPrivateVaultUnlocked)

            vm.backFromSettingsSubpage()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isPrivateVaultUnlocked)

            vm.openSettingsSubpage(SettingsSubpage.PRIVATE_VAULT)
            vm.setPrivateVaultUnlocked(true)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.isPrivateVaultUnlocked)

            vm.selectTab(LibraryTab.HOME)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isPrivateVaultUnlocked)

            // Verify optional HTTPS stream addition through repository
            val streamRes = repo.addOptionalHttpsStream(
                rawUrl = "https://cdn.example.org/stream_4k.mp4",
                customTitle = "Stream 4K",
                category = MediaCategory.MOVIES,
            )
            assertTrue(streamRes is SandboxResult.Success)
            val streamItem = (streamRes as SandboxResult.Success).data
            assertTrue(streamItem.isRemoteStream)
            assertEquals("Stream 4K", streamItem.title)
        } finally {
            runCatching {
                val prefs = PreferencesDataStore(ApplicationProvider.getApplicationContext())
                prefs.updateEnableDemoVideo(true)
                prefs.updateAutoScanOnLaunch(true)
            }
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `spanish and english localization resources and monochrome launcher icon resolve cleanly`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        val esConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("es"))
        }
        val esContext = baseContext.createConfigurationContext(esConfig)

        val enConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val enContext = baseContext.createConfigurationContext(enConfig)

        assertEquals("Grafeno", esContext.getString(R.string.app_name))
        assertEquals("Grafeno", enContext.getString(R.string.app_name))
        assertEquals("Bóveda Privada", esContext.getString(R.string.vault_title))
        assertEquals("Private Vault", enContext.getString(R.string.vault_title))
        assertEquals("Enlace HTTPS", esContext.getString(R.string.https_stream_title))
        assertEquals("HTTPS Link", enContext.getString(R.string.https_stream_title))
        assertTrue(esContext.getString(R.string.gemini_key_invalidated_warning).isNotBlank())
        assertTrue(enContext.getString(R.string.gemini_key_invalidated_warning).isNotBlank())

        val monochromeDrawable = ContextCompat.getDrawable(baseContext, R.drawable.ic_launcher_monochrome)
        assertNotNull(monochromeDrawable)
    }

    private fun mp4Box(type: String, payload: ByteArray): ByteArray {
        val totalSize = 8 + payload.size
        val out = ByteBuffer.allocate(totalSize)
        out.putInt(totalSize)
        out.put(type.toByteArray(StandardCharsets.US_ASCII))
        out.put(payload)
        return out.array()
    }

    private fun buildEbmlChapterAtom(startMs: Long, title: String): ByteArray {
        val startNsBytes = ByteBuffer.allocate(8).putLong(startMs * 1_000_000L).array()
        val timeStartElem = ebmlElement(0x91L, 1, startNsBytes)
        val chapStringElem = ebmlElement(0x85L, 1, title.toByteArray(StandardCharsets.UTF_8))
        val displayElem = ebmlElement(0x80L, 1, chapStringElem)
        return ebmlElement(0xB6L, 1, timeStartElem + displayElem)
    }

    private fun ebmlElement(id: Long, idBytes: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (shift in (idBytes - 1) downTo 0) {
            out.write(((id ushr (shift * 8)) and 0xFF).toInt())
        }
        val size = payload.size
        if (size < 127) {
            out.write(0x80 or size)
        } else {
            out.write(0x40 or ((size ushr 8) and 0x3F))
            out.write(size and 0xFF)
        }
        out.write(payload)
        return out.toByteArray()
    }
}
