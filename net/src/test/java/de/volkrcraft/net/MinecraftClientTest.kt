package de.volkrcraft.net

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MinecraftClientTest {
    private val statusJson =
        """{"version":{"name":"1.18.2","protocol":758},"players":{"max":20,"online":0},"description":{"text":"fake"}}"""

    @Test
    fun `status ping reads the server json`() {
        var handshakeProtocol = -1
        var handshakeNextState = -1

        FakeServer { conn ->
            val handshake = PacketReader(conn.readFrame())
            assertEquals(0x00, handshake.varInt())
            handshakeProtocol = handshake.varInt()
            assertEquals("127.0.0.1", handshake.string())
            handshake.unsignedShort()
            handshakeNextState = handshake.varInt()

            val request = PacketReader(conn.readFrame())
            assertEquals(0x00, request.varInt())

            conn.writeFrame(Wire.packet(Wire.varInt(0x00), Wire.string(statusJson)))
        }.use { server ->
            val received = receive(server.port) { client -> client.ping() }

            assertEquals(MinecraftClient.PROTOCOL_1_18_2, handshakeProtocol)
            assertEquals(1, handshakeNextState, "status handshake must ask for state 1")
            assertEquals(statusJson, received.status, "client should surface the json as sent")
        }
    }

    @Test
    fun `offline login succeeds when the server sends an uncompressed frame`() {
        var requestedName = ""

        FakeServer { conn ->
            val handshake = PacketReader(conn.readFrame())
            assertEquals(0x00, handshake.varInt())
            handshake.varInt()
            handshake.string()
            handshake.unsignedShort()
            assertEquals(2, handshake.varInt(), "login handshake must ask for state 2")

            val start = PacketReader(conn.readFrame())
            assertEquals(0x00, start.varInt())
            requestedName = start.string()

            conn.writeFrame(Wire.packet(Wire.varInt(0x03), Wire.varInt(128)))
            val success = Wire.packet(
                Wire.varInt(0x02),
                Wire.string("00000000-0000-0000-0000-000000000001"),
                Wire.string("Tester"),
            )
            conn.writeCompressedFrame(success, 128)
        }.use { server ->
            val received = receive(server.port) { client -> client.login("Tester") }

            assertEquals("Tester", requestedName)
            assertEquals("Tester", received.name)
            assertEquals("00000000-0000-0000-0000-000000000001", received.uuid)
            assertTrue(received.compressionSeen, "set compression should have been handled")
        }
    }

    @Test
    fun `offline login succeeds when the frame is actually compressed`() {
        FakeServer { conn ->
            PacketReader(conn.readFrame())
            PacketReader(conn.readFrame())

            // Threshold 0 forces every following packet through the zlib path.
            conn.writeFrame(Wire.packet(Wire.varInt(0x03), Wire.varInt(0)))
            val success = Wire.packet(
                Wire.varInt(0x02),
                Wire.string("00000000-0000-0000-0000-000000000002"),
                Wire.string("Compressed"),
            )
            conn.writeCompressedFrame(success, 0)
        }.use { server ->
            val received = receive(server.port) { client -> client.login("Compressed") }

            assertEquals("Compressed", received.name)
            assertTrue(received.compressionSeen)
        }
    }

    private class Result {
        var status: String? = null
        var uuid: String? = null
        var name: String? = null
        var rejection: String? = null
        var compressionSeen = false
        var error: Throwable? = null
    }

    private fun receive(port: Int, action: (MinecraftClient) -> Unit): Result {
        val result = Result()
        val latch = CountDownLatch(1)

        val listener = object : ConnectionListener {
            override fun onLog(message: String) {
                println("[client] $message")
                if (message.startsWith("compression enabled")) result.compressionSeen = true
            }

            override fun onStatus(json: String) {
                result.status = json
                latch.countDown()
            }

            override fun onLoginSuccess(uuid: String, name: String) {
                result.uuid = uuid
                result.name = name
                latch.countDown()
            }

            override fun onRejected(reason: String) {
                result.rejection = reason
                latch.countDown()
            }

            override fun onEncryptionRequired() {
                result.rejection = "encryption required"
                latch.countDown()
            }

            override fun onError(error: Throwable) {
                error.printStackTrace()
                result.error = error
                latch.countDown()
            }
        }

        val client = MinecraftClient("127.0.0.1", port, listener)
        try {
            action(client)
            assertTrue(latch.await(15, TimeUnit.SECONDS), "client never completed the exchange")
        } finally {
            client.close()
        }

        result.error?.let { throw AssertionError("client reported an error", it) }
        result.rejection?.let { throw AssertionError("server rejected the client: $it") }
        return result
    }
}
