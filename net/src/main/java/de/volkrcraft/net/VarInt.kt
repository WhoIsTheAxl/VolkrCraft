/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * Minecraft wire primitives: varints, length-prefixed strings and zlib frames.
 * Adapted from the framing rules Minosoft implements, so both stacks agree on
 * the wire format.
 */

package de.volkrcraft.net

import io.netty.buffer.ByteBuf
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

object VarInt {
    const val MAX_BYTES = 5

    fun size(value: Int): Int {
        var v = value
        var count = 1
        while (v and 0x7F.inv() != 0) {
            count++
            v = v ushr 7
        }
        return count
    }

    fun write(buf: ByteBuf, value: Int) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            buf.writeByte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        buf.writeByte(v)
    }

    /** Reads a varint, consuming bytes. Throws if the stream is malformed. */
    fun read(buf: ByteBuf): Int {
        var value = 0
        var position = 0
        while (true) {
            val b = buf.readByte().toInt()
            value = value or ((b and 0x7F) shl position)
            if (b and 0x80 == 0) return value
            position += 7
            require(position < 35) { "VarInt is too long" }
        }
    }

    /**
     * Reads a varint only if it is fully available, otherwise rewinds and returns null.
     * A decoder cannot assume a whole varint has arrived.
     */
    fun readOrNull(buf: ByteBuf): Int? {
        var value = 0
        var position = 0
        val start = buf.readerIndex()
        while (true) {
            if (!buf.isReadable) {
                buf.readerIndex(start)
                return null
            }
            val b = buf.readByte().toInt()
            value = value or ((b and 0x7F) shl position)
            if (b and 0x80 == 0) return value
            position += 7
            if (position >= 35) {
                buf.readerIndex(start)
                throw IllegalStateException("VarInt is too long")
            }
        }
    }
}

const val MAX_STRING_LENGTH = 32767

fun ByteBuf.readMcString(): String {
    val length = VarInt.read(this)
    require(length in 0..MAX_STRING_LENGTH * 4) { "String length $length out of range" }
    val bytes = ByteArray(length)
    readBytes(bytes)
    return String(bytes, Charsets.UTF_8)
}

fun ByteBuf.writeMcString(value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    VarInt.write(this, bytes.size)
    writeBytes(bytes)
}

/** zlib helpers. Kotlin/JVM and Android both provide these through java.util.zip. */
object Zlib {
    fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater()
        try {
            deflater.setInput(data)
            deflater.finish()
            val out = ByteArrayOutputStream(data.size / 2 + 16)
            val buffer = ByteArray(8192)
            while (!deflater.finished()) {
                val written = deflater.deflate(buffer)
                out.write(buffer, 0, written)
            }
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    fun inflate(data: ByteArray, expectedSize: Int): ByteArray {
        require(expectedSize >= 0) { "expected size must not be negative" }
        if (expectedSize == 0) return ByteArray(0)
        val inflater = Inflater()
        try {
            inflater.setInput(data)
            val out = ByteArray(expectedSize)
            var offset = 0
            while (offset < expectedSize && !inflater.finished()) {
                val written = inflater.inflate(out, offset, expectedSize - offset)
                if (written == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                offset += written
            }
            require(offset == expectedSize) { "inflated $offset of $expectedSize bytes" }
            return out
        } finally {
            inflater.end()
        }
    }
}
