package de.volkrcraft.net

import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.handler.codec.ByteToMessageDecoder
import io.netty.handler.codec.MessageToByteEncoder

/**
 * Splits the stream into packets.
 *
 * A frame is `varint length` followed by that many bytes. Once the server sends
 * Set Compression, each frame starts with a `varint dataLength`: zero means the
 * payload is uncompressed, anything else is the inflated size of a zlib body.
 */
class MinecraftFrameDecoder : ByteToMessageDecoder() {
    @Volatile
    var compressionThreshold: Int = -1

    override fun decode(ctx: ChannelHandlerContext, input: ByteBuf, out: MutableList<Any>) {
        val start = input.readerIndex()
        val length = VarInt.readOrNull(input)
        if (length == null) {
            input.readerIndex(start)
            return
        }
        if (length < 0 || length > MAX_PACKET_SIZE) {
            throw IllegalStateException("Bad frame length $length")
        }
        if (input.readableBytes() < length) {
            input.readerIndex(start)
            return
        }

        val frame = input.readSlice(length)
        if (compressionThreshold < 0) {
            out.add(frame.readRetainedSlice(frame.readableBytes()))
            return
        }

        val dataLength = VarInt.read(frame)
        if (dataLength == 0) {
            out.add(frame.readRetainedSlice(frame.readableBytes()))
            return
        }
        require(dataLength <= MAX_PACKET_SIZE) { "Bad uncompressed length $dataLength" }
        val compressed = ByteArray(frame.readableBytes())
        frame.readBytes(compressed)
        out.add(Unpooled.wrappedBuffer(Zlib.inflate(compressed, dataLength)))
    }

    companion object {
        const val MAX_PACKET_SIZE = 2 * 1024 * 1024
    }
}

/** Length-prefixes outgoing payloads, compressing once the threshold is active. */
class MinecraftFrameEncoder : MessageToByteEncoder<ByteBuf>() {
    @Volatile
    var compressionThreshold: Int = -1

    override fun encode(ctx: ChannelHandlerContext, msg: ByteBuf, out: ByteBuf) {
        val length = msg.readableBytes()
        if (compressionThreshold >= 0) {
            if (length >= compressionThreshold) {
                val body = ByteArray(length)
                msg.readBytes(body)
                val compressed = Zlib.deflate(body)
                VarInt.write(out, VarInt.size(length) + compressed.size)
                VarInt.write(out, length)
                out.writeBytes(compressed)
            } else {
                VarInt.write(out, VarInt.size(0) + length)
                VarInt.write(out, 0)
                out.writeBytes(msg)
            }
        } else {
            VarInt.write(out, length)
            out.writeBytes(msg)
        }
    }
}
