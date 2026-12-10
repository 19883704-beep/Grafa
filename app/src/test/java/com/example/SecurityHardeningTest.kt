package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.MediaCategory
import com.example.core.model.VideoMetadataDraft
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.ApiKeyCipher
import com.example.core.util.UriSecurityValidator
import com.example.data.local.PreferencesDataStore
import com.example.data.local.VideoEntryEntity
import com.example.sandbox.metadata.GeminiRestClient
import com.example.sandbox.storage.NfoMetadataCodec
import com.example.sandbox.storage.SafFileManagerSandbox
import com.example.sandbox.subtitles.SubtitleSandbox
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `incoming intent validator blocks private app files, internal content authorities, and untrusted schemes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val privateSecretFile = File(context.filesDir, "datastore/grafeno_settings.preferences_pb")
        val privateCacheFile = File(context.cacheDir, "thumb.jpg")

        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.fromFile(privateSecretFile)))
        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.fromFile(privateCacheFile)))
        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("http://127.0.0.1:8080/video.mp4")))
        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("https://evil.example/video.mp4")))
        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("javascript:alert(1)")))
        assertFalse(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("content://${context.packageName}/files/secret")))

        assertTrue(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("content://media/external/video/media/42")))
        assertTrue(UriSecurityValidator.isSafeIncomingVideoUri(context, Uri.parse("file:///storage/emulated/0/Movies/film.mkv")))
    }

    @Test
    fun `remote poster sanitizer and nfo parser reject local files, cleartext http, and private ip ssrf urls`() {
        val blockedUrls = listOf(
            "file:///data/user/0/com.example/files/secret.jpg",
            "content://media/external/images/1",
            "http://example.com/poster.jpg",
            "https://127.0.0.1/poster.jpg",
            "https://169.254.169.254/latest/meta-data/",
            "https://192.168.1.10/cover.jpg",
            "https://10.0.0.5/cover.jpg",
            "https://localhost/cover.jpg",
            "https://[::1]/cover.jpg",
            "https://user:pass@example.com/cover.jpg",
            "javascript:alert(1)",
        )
        blockedUrls.forEach { bad ->
            assertNull("Expected blocked URL: $bad", UriSecurityValidator.sanitizeRemotePosterUrl(bad))
        }

        assertEquals(
            "https://img.anilist.co/frieren.jpg",
            UriSecurityValidator.sanitizeRemotePosterUrl("https://img.anilist.co/frieren.jpg"),
        )

        val maliciousNfo = """
            <movie>
              <title>Test Movie</title>
              <thumb>file:///data/data/com.example/files/datastore/grafeno_settings.preferences_pb</thumb>
            </movie>
        """.trimIndent()
        val parsed = NfoMetadataCodec.parse(maliciousNfo)
        assertNotNull(parsed)
        assertEquals("Test Movie", parsed?.title)
        assertNull(parsed?.posterRemoteUrl)
    }

    @Test
    fun `saf filename sanitization and directory confinement prevent path traversal`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saf = SafFileManagerSandbox(context, SandboxSupervisor())

        val traversed = saf.sanitizeFileName("../../etc/passwd\u0000", "movie.mkv")
        assertFalse(traversed.contains(".."))
        assertFalse(traversed.contains("/"))
        assertFalse(traversed.contains("\\"))
        assertFalse(traversed.startsWith("."))
        assertTrue(traversed.endsWith(".mkv"))

        val dotOnly = saf.sanitizeFileName("..", "clip.mp4")
        assertEquals("clip.mp4", dotOnly)

        val parentDir = tempFolder.newFolder("media")
        assertNull(UriSecurityValidator.resolveConfinedFile(parentDir, "../escape.nfo"))
        assertNull(UriSecurityValidator.resolveConfinedFile(parentDir, "sub/nested.nfo"))
        assertNull(UriSecurityValidator.resolveConfinedFile(parentDir, ".."))
        val valid = UriSecurityValidator.resolveConfinedFile(parentDir, "movie.nfo")
        assertNotNull(valid)
        assertEquals(parentDir.canonicalFile, valid?.parentFile)
    }

    @Test
    fun `api key cipher encrypts at rest and preferences datastore roundtrips safely`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawSecret = "AIzaSyExampleKeyForSecurityAudit123"
        val encrypted = ApiKeyCipher.encrypt(rawSecret)
        assertTrue(ApiKeyCipher.isEncryptedFormat(encrypted))
        assertFalse(encrypted.contains(rawSecret))
        assertEquals(rawSecret, ApiKeyCipher.decrypt(encrypted))

        val prefs = PreferencesDataStore(context)
        prefs.updateGeminiApiKey(rawSecret)
        val loaded = prefs.settings.first()
        assertEquals(rawSecret, loaded.geminiApiKey)

        val dsFile = File(context.filesDir, "datastore/grafeno_settings.preferences_pb")
        if (dsFile.exists()) {
            val rawText = dsFile.readBytes().toString(Charsets.UTF_8)
            assertFalse("Plaintext API key must not appear on disk", rawText.contains(rawSecret))
            assertTrue("Encrypted prefix must be stored on disk", rawText.contains("enc:v1:"))
        }
        prefs.updateGeminiApiKey("")
    }

    @Test
    fun `gemini client rejects header control injection and invalid model ids`() = runTest {
        val client = GeminiRestClient(SandboxSupervisor())
        val res = client.testConnection(
            apiKey = "AIzaSyValidLengthKey12345\r\nX-Evil: 1",
            modelId = "gemini-2.5-flash",
        )
        assertTrue(res is SandboxResult.IsolatedFailure)

        assertFalse(UriSecurityValidator.isValidGeminiModelId("../../v1/other"))
        assertFalse(UriSecurityValidator.isValidGeminiModelId("gemini-2.5-flash?alt=sse"))
        assertFalse(UriSecurityValidator.isValidGeminiModelId("gemini-2.5-flash#frag"))
        assertTrue(UriSecurityValidator.isValidGeminiModelId("gemini-2.5-flash-lite"))
    }

    @Test
    fun `bounded stream reader rejects oversized nfo and truncates subtitle sample safely`() {
        val oversized = ByteArray(1024) { 'A'.code.toByte() }
        assertNull(UriSecurityValidator.readTextBounded(ByteArrayInputStream(oversized), maxBytes = 256, truncateOnLimit = false))

        val truncated = UriSecurityValidator.readTextBounded(ByteArrayInputStream(oversized), maxBytes = 256, truncateOnLimit = true)
        assertNotNull(truncated)
        assertEquals(256, truncated?.length)
        assertNotEquals(1024, truncated?.length)
    }

    @Test
    fun `nfo codec rejects xxe doctype, billion laughs, deep nesting, and oversized payloads`() {
        val xxePayload = """
            <?xml version="1.0"?>
            <!DOCTYPE movie [
              <!ENTITY lol "lol">
              <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
            ]>
            <movie><title>&lol2;</title></movie>
        """.trimIndent()
        assertNull(NfoMetadataCodec.parse(xxePayload))

        val stylesheetPayload = """
            <?xml version="1.0"?>
            <?xml-stylesheet type="text/xsl" href="https://evil.example/a.xsl"?>
            <movie><title>Styled</title></movie>
        """.trimIndent()
        assertNull(NfoMetadataCodec.parse(stylesheetPayload))

        val deepOpen = (1..15).joinToString("") { "<n$it>" }
        val deepClose = (15 downTo 1).joinToString("") { "</n$it>" }
        assertNull(NfoMetadataCodec.parse("<movie>$deepOpen<title>Deep</title>$deepClose</movie>"))

        val oversizedNfo = "<movie><title>" + "X".repeat(NfoMetadataCodec.MAX_NFO_BYTES + 100) + "</title></movie>"
        assertNull(NfoMetadataCodec.parse(oversizedNfo))
    }

    @Test
    fun `unicode bidi override spoofing is stripped from filenames and subfolder segments`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saf = SafFileManagerSandbox(context, SandboxSupervisor())

        val spoofed = "Pelicula\u202Egpj.mkv"
        assertTrue(UriSecurityValidator.containsBidiOverride(spoofed))
        assertFalse(UriSecurityValidator.containsBidiOverride(saf.sanitizeFileName(spoofed, "video.mkv")))

        val segments = saf.resolveSubfolderSegments(
            title = "Mi\u2066Pelicula\u202E Secreta\u200F",
            category = MediaCategory.MOVIES,
            releaseYear = 2024,
            seasonNumber = null,
        )
        assertEquals(1, segments.size)
        assertFalse(UriSecurityValidator.containsBidiOverride(segments.first()))
        assertTrue(segments.first().contains("(2024)"))
    }

    @Test
    fun `repeated and concurrent metadata edits migrate movie to subfolder with single movie nfo and purge xml duplicates`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saf = SafFileManagerSandbox(context, SandboxSupervisor())

        val rootDir = tempFolder.newFolder("MoviesRoot")
        val videoFile = File(rootDir, "blade_runner_2049.mkv").apply { writeText("video-bytes") }
        val subFile = File(rootDir, "blade_runner_2049.srt").apply { writeText("1\n00:00:01,000 --> 00:00:02,000\nHola") }
        // Seed legacy / duplicate XML clutter left by previous buggy saves
        File(rootDir, "blade_runner_2049.nfo.xml").writeText("<movie><title>Old1</title></movie>")
        File(rootDir, "blade_runner_2049 (1).xml").writeText("<movie><title>Old2</title></movie>")
        File(rootDir, "movie (1).nfo").writeText("<movie><title>Old3</title></movie>")

        var currentEntry = VideoEntryEntity(
            uri = Uri.fromFile(videoFile).toString(),
            folderUri = Uri.fromFile(rootDir).toString(),
            folderName = rootDir.name,
            title = "Blade Runner 2049",
            fileName = videoFile.name,
            containerFormat = "mkv",
            durationMs = 9_800_000L,
            sizeBytes = 1024L,
            width = 3840,
            height = 2160,
            thumbnailPath = null,
            accentColorArgb = 0xFF00E5FF,
            sidecarSubtitleUri = Uri.fromFile(subFile).toString(),
            sidecarSubtitleMime = "application/x-subrip",
            dateAddedMs = 1L,
            isPinnedDirectPick = false,
            releaseYear = 2017,
        )

        // Execute 5 sequential edits changing synopsis/title details
        for (iteration in 1..5) {
            val draft = VideoMetadataDraft(
                videoUri = currentEntry.uri,
                title = "Blade Runner 2049",
                category = MediaCategory.MOVIES,
                synopsis = "Edición $iteration sin duplicados XML",
                releaseYear = 2017,
                genres = "Ciencia ficción",
            )
            val result = saf.persistNfoAndOptionalRename(currentEntry, draft, writeNfo = true)
            assertTrue("Edit $iteration failed", result is SandboxResult.Success)
            val op = (result as SandboxResult.Success).data
            assertTrue(op.nfoWritten)
            currentEntry = currentEntry.copy(
                uri = op.updatedUri,
                fileName = op.updatedFileName,
                folderName = op.updatedFolderName,
                sidecarSubtitleUri = op.updatedSidecarSubtitleUri,
            )
        }

        // Video must live inside its dedicated subfolder "Blade Runner 2049 (2017)"
        val expectedSubfolder = File(rootDir, "Blade Runner 2049 (2017)")
        assertTrue(expectedSubfolder.exists() && expectedSubfolder.isDirectory)
        assertTrue(File(expectedSubfolder, "blade_runner_2049.mkv").exists())
        assertTrue(File(expectedSubfolder, "blade_runner_2049.srt").exists())

        // Also seed a duplicate inside the subfolder and verify concurrent Mutex writes clean it and keep 1 NFO
        File(expectedSubfolder, "movie (2).nfo.xml").writeText("<movie><title>Dup</title></movie>")
        val concurrentResults = (1..4).map { idx ->
            async {
                saf.persistNfoAndOptionalRename(
                    currentEntry,
                    VideoMetadataDraft(
                        videoUri = currentEntry.uri,
                        title = "Blade Runner 2049",
                        category = MediaCategory.MOVIES,
                        synopsis = "Concurrent save $idx",
                        releaseYear = 2017,
                    ),
                    writeNfo = true,
                )
            }
        }.awaitAll()
        assertTrue(concurrentResults.all { it is SandboxResult.Success })

        val nfoOrXmlInSubfolder = expectedSubfolder.listFiles().orEmpty()
            .filter { it.extension.equals("nfo", true) || it.extension.equals("xml", true) }
        assertEquals(listOf("movie.nfo"), nfoOrXmlInSubfolder.map { it.name })

        val parsedFinal = NfoMetadataCodec.parse(nfoOrXmlInSubfolder.first().readText())
        assertNotNull(parsedFinal)
        assertEquals("Blade Runner 2049", parsedFinal?.title)
        assertTrue(parsedFinal?.synopsis?.startsWith("Concurrent save") == true)
    }

    @Test
    fun `subtitle sandbox rejects oversized 5mb bomb payload`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sandbox = SubtitleSandbox(context, SandboxSupervisor())
        val dir = tempFolder.newFolder("subs")
        val bombSub = File(dir, "giant_bomb.srt")
        bombSub.outputStream().use { out ->
            val chunk = ByteArray(64 * 1024) { 'B'.code.toByte() }
            repeat(85) { out.write(chunk) } // ~5.44 MB > 5 MB limit
        }

        val res = sandbox.validateAndBuildExternalSubtitle(Uri.fromFile(bombSub))
        assertTrue("Expected oversized subtitle to be isolated & rejected", res is SandboxResult.IsolatedFailure)
    }
}
