package com.example.core.util

import android.content.Context
import android.net.Uri
import android.os.Build
import okhttp3.Dns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.UnknownHostException

/**
 * Centralized validation and confinement utilities for untrusted URIs, filenames,
 * Unicode Bidi spoofing protection, DNS anti-SSRF protection, remote URLs, and bounded stream reads.
 */
object UriSecurityValidator {

    private val allowedIncomingSchemes = setOf("content", "file")
    private val safeModelIdRegex = Regex("""^[a-zA-Z0-9][a-zA-Z0-9._-]{1,63}$""")
    private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val bidiAndControlRegex = Regex("""[\u0000-\u001F\u007F\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]""")
    private val invalidFileCharsRegex = Regex("""[\\/:*?"<>|]""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val reservedNames = setOf(
        ".", "..", "con", "prn", "aux", "nul",
        "com1", "com2", "com3", "com4", "lpt1", "lpt2", "lpt3",
    )

    /**
     * OkHttp DNS resolver enforcing SSRF protection against DNS rebinding and internal IPv4/IPv6 targets.
     */
    object SafePublicNetworkDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val cleanHost = hostname.trim().lowercase().trimEnd('.')
            if (cleanHost.isBlank() || isBlockedHost(cleanHost)) {
                throw UnknownHostException("Blocked non-public host: $hostname")
            }
            val resolved = Dns.SYSTEM.lookup(hostname)
            if (resolved.isEmpty() || resolved.any { !isPublicInetAddress(it) }) {
                throw UnknownHostException("Blocked private or non-routable IP for host: $hostname")
            }
            return resolved
        }
    }

    fun isPublicInetAddress(address: InetAddress): Boolean {
        if (
            address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }
        val bytes = address.address
        return when (address) {
            is Inet4Address -> {
                if (bytes.size != 4) return false
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                !(
                    a == 0 ||
                        a == 10 ||
                        a == 127 ||
                        (a == 169 && b == 254) ||
                        (a == 172 && b in 16..31) ||
                        (a == 192 && b == 168) ||
                        (a == 100 && b in 64..127) ||
                        a >= 224
                    )
            }
            is Inet6Address -> {
                if (bytes.size != 16) return false
                val first = bytes[0].toInt() and 0xFF
                val second = bytes[1].toInt() and 0xFF
                // fc00::/7 (Unique Local Addresses) and fe80::/10 (Link-local)
                val isUla = (first and 0xFE) == 0xFC
                val isLinkLocal = first == 0xFE && (second and 0xC0) == 0x80
                val isUnspecifiedOrLoopback = bytes.all { it.toInt() == 0 } ||
                    (bytes.take(15).all { it.toInt() == 0 } && bytes[15].toInt() == 1)
                // IPv4-mapped IPv6 ::ffff:0:0/96
                val isV4Mapped = bytes.take(10).all { it.toInt() == 0 } &&
                    (bytes[10].toInt() and 0xFF) == 0xFF &&
                    (bytes[11].toInt() and 0xFF) == 0xFF
                if (isV4Mapped) {
                    val v4Bytes = byteArrayOf(bytes[12], bytes[13], bytes[14], bytes[15])
                    val mappedV4 = runCatching { InetAddress.getByAddress(v4Bytes) }.getOrNull()
                    return mappedV4 != null && isPublicInetAddress(mappedV4)
                }
                !(isUla || isLinkLocal || isUnspecifiedOrLoopback)
            }
            else -> false
        }
    }

    fun stripBidiAndControl(raw: String): String =
        bidiAndControlRegex.replace(raw, "")

    fun containsBidiOverride(raw: String): Boolean =
        raw.any {
            it in '\u202A'..'\u202E' ||
                it in '\u2066'..'\u2069' ||
                it == '\u200E' ||
                it == '\u200F' ||
                it == '\u061C' ||
                it == '\u0000'
        }

    fun sanitizeStorageNameSegment(
        raw: String,
        fallback: String = "Video",
        maxLength: Int = 120,
    ): String {
        val cleaned = stripBidiAndControl(raw)
            .replace("..", " ")
            .let { invalidFileCharsRegex.replace(it, " ") }
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
            .trim('.')
            .trim()
            .take(maxLength.coerceIn(16, 180))
            .trim()
            .trimEnd('.')
            .trim()
        if (cleaned.isBlank() || cleaned.lowercase() in reservedNames) {
            return fallback
        }
        return cleaned
    }

    fun isSafeIncomingVideoUri(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        val raw = uri.toString()
        if (raw.isBlank() || containsBidiOverride(raw) || raw.any { it == '\r' || it == '\n' }) return false

        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme !in allowedIncomingSchemes) return false

        return when (scheme) {
            "content" -> {
                val authority = uri.authority?.lowercase()?.trim().orEmpty()
                if (authority.isBlank()) return false
                val pkg = context.packageName.lowercase()
                authority != pkg && !authority.startsWith("$pkg.")
            }

            "file" -> {
                val path = uri.path ?: return false
                if (path.isBlank() || containsBidiOverride(path)) return false
                val targetCanonical = runCatching { File(path).canonicalFile }.getOrNull() ?: return false
                !isInsidePrivateAppStorage(context, targetCanonical)
            }

            else -> false
        }
    }

    fun isInsidePrivateAppStorage(context: Context, candidate: File): Boolean {
        val targetPath = runCatching { candidate.canonicalPath }.getOrNull() ?: return true
        val privateRoots = buildList {
            add(context.filesDir)
            add(context.cacheDir)
            add(context.codeCacheDir)
            add(context.noBackupFilesDir)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                add(context.dataDir)
            } else {
                context.applicationInfo?.dataDir?.let { add(File(it)) }
            }
        }
        return privateRoots.any { root ->
            val rootPath = runCatching { root.canonicalPath }.getOrNull() ?: return@any false
            targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)
        }
    }

    fun sanitizeRemotePosterUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (trimmed.length > 1024) return null
        if (containsBidiOverride(trimmed) || trimmed.any { it.isISOControl() || it.isWhitespace() }) return null

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        if (!parsed.rawUserInfo.isNullOrBlank()) return null

        val host = parsed.host?.lowercase()?.trim()?.trimEnd('.') ?: return null
        if (host.isBlank() || isBlockedHost(host)) return null

        return trimmed
    }

    /**
     * Validates optional user-entered HTTPS media stream URLs (MP4, MKV, WebM, HLS .m3u8, DASH .mpd).
     * Rejects cleartext HTTP, file/content injection, credentials in URL, and private/localhost targets.
     */
    fun sanitizeOptionalHttpsStreamUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (trimmed.length > 2048) return null
        if (containsBidiOverride(trimmed) || trimmed.any { it.isISOControl() || it.isWhitespace() }) return null

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        if (!parsed.rawUserInfo.isNullOrBlank()) return null

        val host = parsed.host?.lowercase()?.trim()?.trimEnd('.') ?: return null
        if (host.isBlank() || isBlockedHost(host)) return null
        if (parsed.port != -1 && parsed.port !in 1..65535) return null
        val path = parsed.rawPath.orEmpty()
        if (path.isBlank() && parsed.rawQuery.isNullOrBlank()) return null

        return trimmed
    }

    fun isValidGeminiModelId(modelId: String): Boolean {
        val trimmed = modelId.trim()
        return safeModelIdRegex.matches(trimmed) && !trimmed.contains("..")
    }

    fun resolveConfinedFile(parentDir: File, childName: String): File? {
        if (childName.isBlank()) return null
        if (containsBidiOverride(childName) || childName.any { it == '/' || it == '\\' || it.isISOControl() }) {
            return null
        }
        if (childName == "." || childName == ".." || childName.lowercase() in reservedNames) return null

        val parentCanon = runCatching { parentDir.canonicalFile }.getOrNull() ?: return null
        val targetCanon = runCatching { File(parentCanon, childName).canonicalFile }.getOrNull() ?: return null
        return if (targetCanon.parentFile == parentCanon) targetCanon else null
    }

    fun isStreamWithinByteLimit(
        inputStream: InputStream,
        maxBytes: Int,
    ): Boolean {
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = inputStream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes.toLong()) return false
        }
        return total > 0L
    }

    fun readTextBounded(
        inputStream: InputStream,
        maxBytes: Int = 256 * 1024,
        truncateOnLimit: Boolean = false,
    ): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val remaining = maxBytes - total
            if (remaining <= 0) {
                if (truncateOnLimit) break
                val probe = inputStream.read()
                return if (probe == -1) out.toString(Charsets.UTF_8.name()) else null
            }
            val read = inputStream.read(buf, 0, minOf(buf.size, remaining))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    internal fun isBlockedHost(host: String): Boolean {
        if (
            host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            !host.contains('.') && !host.startsWith('[')
        ) {
            return true
        }

        val cleanIpv6 = host.removePrefix("[").removeSuffix("]")
        if (cleanIpv6.contains(':')) {
            if (
                cleanIpv6 == "::1" ||
                cleanIpv6 == "::" ||
                cleanIpv6.startsWith("fe80:") ||
                cleanIpv6.startsWith("fc") ||
                cleanIpv6.startsWith("fd") ||
                cleanIpv6.startsWith("::ffff:127.") ||
                cleanIpv6.startsWith("::ffff:10.") ||
                cleanIpv6.startsWith("::ffff:192.168.") ||
                cleanIpv6.startsWith("::ffff:169.254.")
            ) {
                return true
            }
            return false
        }

        val ipMatch = ipv4Regex.matchEntire(host) ?: return false
        val octets = ipMatch.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return true
        val (a, b, _, _) = octets
        return a == 0 ||
            a == 10 ||
            a == 127 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 100 && b in 64..127)
    }
}
