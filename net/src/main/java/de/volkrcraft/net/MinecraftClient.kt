/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * A deliberately small client: connect, handshake, status ping or login.
 *
 * It exists to answer one question before the rest of the plan is trusted: does
 * a Netty channel with Minecraft framing run on Android at all? It stops at login
 * success. Play state, keepalive and encryption are out of scope on purpose.
 */

package de.volkrcraft.net

import io.netty.bootstrap.Bootstrap
import io.netty.buffer.ByteBuf
import io.netty.channel.Channel
import io.netty.channel.ChannelFutureListener
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInitializer
import io.netty.channel.ChannelOption
import io.netty.channel.SimpleChannelInboundHandler
import io.netty.channel.nio.NioEventLoopGroup
import io.netty.channel.socket.SocketChannel
import io.netty.channel.socket.nio.NioSocketChannel
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Callbacks arrive on the Netty thread; UI code must marshal them itself. */
interface ConnectionListener {
    fun onLog(message: String) = Unit

    /** Raw status JSON, exactly as the server sent it. */
    fun onStatus(json: String) = Unit

    fun onLoginSuccess(uuid: String, name: String) = Unit

    /** The server refused us and said why. */
    fun onRejected(reason: String) = Unit

    /** Online-mode server: it wants an encrypted session, which needs Microsoft auth. */
    fun onEncryptionRequired() = Unit

    fun onError(error: Throwable) = Unit

    fun onClosed() = Unit
}

class MinecraftClient(
    private val host: String,
    private val port: Int,
    private val listener: ConnectionListener,
    private val protocolVersion: Int = PROTOCOL_1_18_2,
) : AutoCloseable {
    private enum class Mode { STATUS, LOGIN }

    private val decoder = MinecraftFrameDecoder()
    private val encoder = MinecraftFrameEncoder()

    private var mode: Mode = Mode.STATUS
    private var username: String = ""
    private var group: NioEventLoopGroup? = null
    private var channel: Channel? = null

    fun ping() {
        mode = Mode.STATUS
        connect()
    }

    fun login(name: String) {
        mode = Mode.LOGIN
        username = name
        connect()
    }

    private fun connect() {
        val group = NioEventLoopGroup(1)
        this.group = group
        listener.onLog("connecting to $host:$port — protocol $protocolVersion, ${mode.name.lowercase(Locale.ROOT)}")

        val bootstrap = Bootstrap()
            .group(group)
            .channel(NioSocketChannel::class.java)
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
            .option(ChannelOption.TCP_NODELAY, true)
            .handler(object : ChannelInitializer<SocketChannel>() {
                override fun initChannel(ch: SocketChannel) {
                    ch.pipeline()
                        .addLast("decoder", decoder)
                        .addLast("encoder", encoder)
                        .addLast("handler", ClientHandler())
                }
            })

        bootstrap.connect(host, port).addListener(ChannelFutureListener { future ->
            if (future.isSuccess) {
                channel = future.channel()
            } else {
                listener.onLog("connect failed")
                listener.onError(future.cause() ?: IllegalStateException("connect failed"))
                close()
            }
        })
    }

    private fun handlePacket(ctx: ChannelHandlerContext, msg: ByteBuf) {
        val id = VarInt.readOrNull(msg) ?: throw IllegalStateException("empty packet")
        when (mode) {
            Mode.STATUS -> when (id) {
                0x00 -> {
                    val json = msg.readMcString()
                    listener.onStatus(json)
                    close()
                }

                else -> listener.onLog("unexpected status packet 0x%02x".format(Locale.ROOT, id))
            }

            Mode.LOGIN -> when (id) {
                0x00 -> listener.onRejected(msg.readMcString())
                0x01 -> {
                    listener.onEncryptionRequired()
                    close()
                }

                0x02 -> {
                    val uuid = msg.readMcString()
                    val name = msg.readMcString()
                    listener.onLoginSuccess(uuid, name)
                }

                0x03 -> {
                    val threshold = VarInt.read(msg)
                    decoder.compressionThreshold = threshold
                    encoder.compressionThreshold = threshold
                    listener.onLog("compression enabled (threshold $threshold)")
                }

                else -> listener.onLog("unexpected login packet 0x%02x".format(Locale.ROOT, id))
            }
        }
    }

    override fun close() {
        channel?.close()
        stopEventLoop()
    }

    private fun stopEventLoop() {
        val group = this.group ?: return
        this.group = null
        group.shutdownGracefully(0, 250, TimeUnit.MILLISECONDS)
    }

    private inner class ClientHandler : SimpleChannelInboundHandler<ByteBuf>() {
        override fun channelActive(ctx: ChannelHandlerContext) {
            listener.onLog("connected; sending handshake")

            val handshake = ctx.alloc().buffer()
            VarInt.write(handshake, 0x00)
            VarInt.write(handshake, protocolVersion)
            handshake.writeMcString(host)
            handshake.writeShort(port)
            VarInt.write(handshake, if (mode == Mode.STATUS) 1 else 2)
            ctx.writeAndFlush(handshake)

            val request = ctx.alloc().buffer()
            VarInt.write(request, 0x00)
            if (mode == Mode.LOGIN) request.writeMcString(username)
            ctx.writeAndFlush(request)
        }

        override fun channelRead0(ctx: ChannelHandlerContext, msg: ByteBuf) {
            try {
                handlePacket(ctx, msg)
            } catch (error: Throwable) {
                listener.onError(error)
                close()
            }
        }

        override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
            listener.onError(cause)
            close()
        }

        override fun channelInactive(ctx: ChannelHandlerContext) {
            listener.onClosed()
            stopEventLoop()
        }
    }

    companion object {
        const val PROTOCOL_1_18_2 = 758
        private const val CONNECT_TIMEOUT_MS = 8000
    }
}
