package de.volkrcraft.net

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddressResolverTest {
    @Test
    fun `an explicit port skips the srv lookup`() {
        val addresses = AddressResolver.resolve("example.com", 25570)
        assertEquals(listOf(ServerAddress("example.com", 25570)), addresses)
    }

    @Test
    fun `a port typed into the address field is used`() {
        val addresses = AddressResolver.resolve("example.com:25570", null)
        assertEquals(listOf(ServerAddress("example.com", 25570)), addresses)
    }

    @Test
    fun `a literal ip is never looked up`() {
        val addresses = AddressResolver.resolve("192.0.2.10", null)
        assertEquals(listOf(ServerAddress("192.0.2.10", AddressResolver.DEFAULT_PORT)), addresses)
    }

    @Test
    fun `pasted junk is cleaned off the address`() {
        assertEquals("example.com", AddressResolver.fixAddress(" https://Example.com/ "))
        assertEquals("example.com", AddressResolver.fixAddress("\"example,com\""))
    }

    @Test
    fun `a hostname without srv falls back to the default port`() {
        // .invalid is reserved: the lookup must fail and the typed address must survive.
        val addresses = AddressResolver.resolve("no-such-server.invalid", null, timeoutMs = 1500)
        assertTrue(addresses.isNotEmpty())
        assertEquals(ServerAddress("no-such-server.invalid", AddressResolver.DEFAULT_PORT), addresses.last())
    }
}
