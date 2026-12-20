package `in`.melo.playback

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap

/**
 * Googlevideo serves a track from one cache node, and that node can be unreachable from the
 * listener's network while the rest of YouTube works (20.12.2026: rr4---sn-2oh0j5-53 timed out
 * on both IPv4 and IPv6). Every resolve hands out the same node again, so the track loaded
 * forever. The address names its alternatives itself: the `mn` parameter lists the nodes that
 * hold the file, and the redirector sends a request to one that answers.
 */
internal object CdnFallback {
    private const val REDIRECTOR = "redirector.googlevideo.com"
    private val dead = ConcurrentHashMap.newKeySet<String>()

    /** True when [failure] means the host never answered (not a refusal, which has its own path). */
    fun isUnreachable(failure: Throwable?): Boolean {
        var cause = failure
        while (cause != null) {
            if (cause is ConnectException || cause is NoRouteToHostException) return true
            if (cause is SocketTimeoutException && cause.message?.contains("connect", ignoreCase = true) != false) return true
            if (cause is java.net.UnknownHostException) return false
            cause = cause.cause
        }
        return false
    }

    /** Remembers [url]'s host as unreachable, so later opens skip it without waiting again. */
    fun markDead(url: String) { hostOf(url)?.let(dead::add) }

    /** [url] itself, unless its host is known dead; then the first alternative not known dead. */
    /** Checks only (CarTestInput "deadnode"): the first open goes to this host, as if YouTube had named it. */
    @Volatile internal var testHost: String? = null

    fun preferred(url: String): String =
        testHost?.let { t -> testHost = null; withHost(url, t) }
            ?: if (hostOf(url) !in dead) url else alternatives(url).firstOrNull { hostOf(it) !in dead } ?: url

    /** The same file on the other nodes the address names, then through the redirector. */
    fun alternatives(url: String): List<String> {
        val host = hostOf(url) ?: return emptyList()
        if (!host.endsWith(".googlevideo.com") || host == REDIRECTOR) return emptyList()
        val prefix = host.substringBefore("---", "").ifEmpty { return listOf(withHost(url, REDIRECTOR)) }
        val nodes = query(url, "mn")?.replace("%2C", ",", ignoreCase = true)?.split(',')?.map { it.trim() }?.filter { it.startsWith("sn-") }.orEmpty()
        val current = host.substringAfter("---").substringBefore('.')
        return nodes.filter { it != current }.map { withHost(url, "$prefix---$it.googlevideo.com") } +
            withHost(url, REDIRECTOR)
    }

    internal fun hostOf(url: String): String? =
        url.substringAfter("://", "").substringBefore('/').substringBefore('?').substringBefore(':').ifEmpty { null }

    private fun withHost(url: String, host: String): String {
        val scheme = url.substringBefore("://")
        val rest = url.substringAfter("://")
        val pathStart = rest.indexOfFirst { it == '/' || it == '?' }.let { if (it < 0) rest.length else it }
        return "$scheme://$host${rest.substring(pathStart)}"
    }

    private fun query(url: String, name: String): String? =
        url.substringAfter('?', "").split('&').firstOrNull { it.startsWith("$name=") }?.substringAfter('=')

    /** Thrown only to tell the data source every node of the file was tried. */
    class Unreachable(message: String, cause: Throwable?) : IOException(message, cause)
}
