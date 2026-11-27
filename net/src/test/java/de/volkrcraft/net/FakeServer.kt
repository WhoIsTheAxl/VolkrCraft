package de.volkrcraft.net

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Minimal Minecraft-protocol server used by the tests.
 *
 * It speaks only what the client needs for a status ping or an offline login,
 * which is the point: if the client cannot talk to this, it cannot talk to a
 * real server either.
 */
class FakeServer(private val script: (Conn) -> Unit) : Closeable {
    private val socket = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
    val port: Int get() = socket.localPort

    private val worker = thread(isDaemon = true, name = "fake-minecraft-server") {
        try {
            socket.accept().use { client ->
                val conn = Conn(client.getInputStream().buffered(), client.getOutputStream().buffered())
                script(conn)
                conn.flush()
                // Give the client a moment to consume what was written before the socket closes.
                Thread.sleep(400)
            }
        } catch (ignored: Throwable) {
            // Test failures surface through the client assertions.
        }
    }

    override fun close() {
        socket.close()
        worker.join(1000)
    }
}

class Conn(input: InputStream, private val rawOutput: OutputStream) {
    val input = DataInputStream(BufferedInputStream(input))
    private val output = DataOutputStream(BufferedOutputStream(rawOutput))

    fun flush() = output.flush()

    fun readFrame(): ByteArray {
        val length = readVarInt()
        val payload = ByteArray(length)
        input.readFully(payload)
        return payload
    }

    fun writeFrame(payload: ByteArray) {
        output.write(Wire.varInt(payload.size))
        output.write(payload)
        output.flush()
    }

    private fun readVarInt(): Int {
        var value = 0
        var position = 0
        while (true) {
            val byte = input.readUnsignedByte()
            value = value or ((byte and 0x7F) shl position)
            if (byte and 0x80 == 0) return value
            position += 7
            require(position < 35) { "varint too long" }
        }
    }

    /** Wraps a payload the way a server does after Set Compression. */
    fun writeCompressedFrame(payload: ByteArray, threshold: Int) {
        val body = if (payload.size >= threshold) Zlib.deflate(payload) else payload
        val dataLength = if (payload.size >= threshold) payload.size else 0

        val inner = ByteArrayOutputStream()
        inner.write(Wire.varInt(dataLength))
        if (dataLength == 0) inner.write(payload) else inner.write(body)

        writeFrame(inner.toByteArray())
    }
}

object Wire {
    fun varInt(value: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var v = value
        while (v and 0x7F.inv() != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v)
        return out.toByteArray()
    }

    fun string(value: String): ByteArray {
        val bytes = value.toByteArray(Charsets.UTF_8)
        return varInt(bytes.size) + bytes
    }

    fun packet(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (part in parts) out.write(part)
        return out.toByteArray()
    }
}

class PacketReader(val data: ByteArray) {
    private var index = 0

    fun varInt(): Int {
        var value = 0
        var position = 0
        while (true) {
            val byte = data[index++].toInt() and 0xFF
            value = value or ((byte and 0x7F) shl position)
            if (byte and 0x80 == 0) return value
            position += 7
            require(position < 35) { "varint too long" }
        }
    }

    fun string(): String {
        val length = varInt()
        val bytes = data.copyOfRange(index, index + length)
        index += length
        return String(bytes, Charsets.UTF_8)
    }

    fun unsignedShort(): Int {
        val value = ((data[index].toInt() and 0xFF) shl 8) or (data[index + 1].toInt() and 0xFF)
        index += 2
        return value
    }
}
