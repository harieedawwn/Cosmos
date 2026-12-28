package app.absentmotion.ui.home

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal interface HttpSource {
    val releases: String get() = ""
    val https: Boolean get() = true
    fun asset(tag: String, name: String): String = ""
    fun allows(url: URI, first: Boolean): Boolean
}

internal val GitHubReleaseAssetHosts = setOf("objects.githubusercontent.com", "release-assets.githubusercontent.com")

internal const val MAX_REDIRECTS = 5

internal fun isSha256(text: String): Boolean = text.length == 64 && text.all { it in '0'..'9' || it in 'a'..'f' }

internal fun sha256Of(file: java.io.File): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(16384)
    file.inputStream().use { input ->
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun redirectTarget(from: URI, location: String?, source: HttpSource): URI? {
    val raw = location?.trim()?.takeIf { text -> text.isNotEmpty() && text.none { it.isWhitespace() || it.code < 0x20 || it == '\\' } } ?: return null
    val next = runCatching { from.resolve(URI(raw)) }.getOrNull() ?: return null
    if (from.scheme.equals("https", ignoreCase = true) && !next.scheme.equals("https", ignoreCase = true)) return null
    return next.takeIf { source.allows(it, first = false) }
}

internal class TrustedHttp(private val source: HttpSource, private val connectMs: Int = 15_000, private val readMs: Int = 30_000, private val quiet: Boolean = false) {
    @Volatile private var current: HttpURLConnection? = null
    @Volatile private var aborted = false

    fun abort() {
        aborted = true
        current?.let { runCatching { it.disconnect() } }
    }

    fun <T> get(url: String, headers: Map<String, String> = emptyMap(), read: (HttpURLConnection) -> T): T {
        var target = runCatching { URI(url) }.getOrNull() ?: throw IOException("untrusted")
        if (!source.allows(target, first = true)) throw IOException("untrusted")
        app.absentmotion.platform.MobileData.check(quiet)
        repeat(MAX_REDIRECTS + 1) {
            if (aborted) throw IOException("aborted")
            val connection = target.toURL().openConnection() as HttpURLConnection
            if (source.https && connection !is HttpsURLConnection) throw IOException("untrusted")
            current = connection
            try {
                if (aborted) throw IOException("aborted")
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.connectTimeout = connectMs
                connection.readTimeout = readMs
                connection.setRequestProperty("User-Agent", "Cosmos")
                connection.setRequestProperty("Accept-Encoding", "identity")
                headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
                val code = connection.responseCode
                if (code in REDIRECTS) {
                    target = redirectTarget(target, connection.getHeaderField("Location"), source) ?: throw IOException("untrusted")
                } else {
                    return read(connection)
                }
            } finally {
                connection.disconnect()
                current = null
            }
        }
        throw IOException("untrusted")
    }

    fun text(url: String, maxBytes: Int, headers: Map<String, String> = emptyMap()): String? = get(url, headers) { c ->
        if (c.responseCode != 200) return@get null
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        c.inputStream.use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > maxBytes) return@get null
                out.write(buffer, 0, count)
            }
        }
        out.toString(Charsets.UTF_8.name())
    }

    companion object {
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
