/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * Server addresses the way the Java client reads them: a hostname with no port
 * gets a `_minecraft._tcp.<host>` SRV lookup first, and only then the usual
 * 25565. Typing an explicit port skips DNS entirely.
 *
 * On Android the JVM cannot parse /etc/resolv.conf, so the resolver needs a
 * context: the app calls AndroidResolverConfigProvider.setContext() at startup.
 * Without it every lookup fails and this falls back to the plain address.
 */

package de.volkrcraft.net

import org.xbill.DNS.Lookup
import org.xbill.DNS.SRVRecord
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.time.Duration

/** A concrete endpoint to open a socket to. */
data class ServerAddress(
    val host: String,
    val port: Int,
    /** True when this address came from a SRV record rather than the user. */
    val fromSrv: Boolean = false,
)

object AddressResolver {
    const val DEFAULT_PORT = 25565

    private val IPV4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    /**
     * Everything worth trying, best first. Never empty: the last entry is always
     * the typed address, so a DNS failure degrades to plain DNS behaviour.
     */
    fun resolve(host: String, port: Int?, timeoutMs: Long = 3000): List<ServerAddress> {
        val cleaned = fixAddress(host)
        if (cleaned.isEmpty()) return listOf(ServerAddress(host, port ?: DEFAULT_PORT))

        // "example.com:25570" in one field, or the per-request port.
        val explicitPort = port ?: inlinePort(cleaned)
        val hostname = if (explicitPort != null) splitInline(cleaned).first else cleaned

        val direct = ServerAddress(hostname, explicitPort ?: DEFAULT_PORT)
        if (explicitPort != null || isLiteralAddress(hostname)) return listOf(direct)

        val srv = lookupSrv(hostname, timeoutMs)
        return if (srv.isEmpty()) listOf(direct) else srv + direct
    }

    /** Same cleanup the Java client applies to pasted addresses. */
    fun fixAddress(hostname: String): String = hostname
        .lowercase()
        .replace("""\s+|"|'|(https?://)+|/""".toRegex(), "")
        .replace(',', '.')
        .removePrefix(":")

    private fun splitInline(address: String): Pair<String, Int?> {
        val index = address.lastIndexOf(':')
        if (index <= 0) return address to null
        val port = address.substring(index + 1).toIntOrNull() ?: return address to null
        return address.substring(0, index) to port
    }

    private fun inlinePort(address: String): Int? = splitInline(address).second

    private fun isLiteralAddress(host: String): Boolean =
        host.startsWith('[') || IPV4.matches(host) || host.contains(':')

    private fun lookupSrv(host: String, timeoutMs: Long): List<ServerAddress> = try {
        val resolver = SimpleResolver().apply { setTimeout(Duration.ofMillis(timeoutMs)) }
        val lookup = Lookup("_minecraft._tcp.$host", Type.SRV).apply { setResolver(resolver) }
        lookup.run().orEmpty()
            .filterIsInstance<SRVRecord>()
            .sortedWith(compareBy({ it.priority }, { -it.weight }))
            .map { ServerAddress(it.target.toString(true), it.port, fromSrv = true) }
    } catch (ignored: Throwable) {
        emptyList()
    }
}
