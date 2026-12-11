package gg.rsmod.net.codec.login

import gg.rsmod.net.codec.StatefulFrameDecoder
import gg.rsmod.util.io.BufferUtils.readString
import gg.rsmod.util.io.Xtea
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelFutureListener
import io.netty.channel.ChannelHandlerContext
import mu.KLogging
import java.math.BigInteger

/**
 * @author Tom <rspsmods@gmail.com>
 */
class LoginDecoder(
    private val serverRevision: Int,
    private val cacheCrcs: IntArray,
    private val serverSeed: Long,
    private val rsaExponent: BigInteger?,
    private val rsaModulus: BigInteger?,
) : StatefulFrameDecoder<LoginDecoderState>(LoginDecoderState.HANDSHAKE) {
    private var payloadLength = -1

    private var reconnecting = false

    override fun decode(
        ctx: ChannelHandlerContext,
        buf: ByteBuf,
        out: MutableList<Any>,
        state: LoginDecoderState,
    ) {
        buf.markReaderIndex()
        when (state) {
            LoginDecoderState.HANDSHAKE -> decodeHandshake(ctx, buf)
            LoginDecoderState.HEADER -> decodeHeader(ctx, buf, out)
            LoginDecoderState.SERVER_SEED -> Unit
        }
    }

    private fun decodeHandshake(
        ctx: ChannelHandlerContext,
        buf: ByteBuf,
    ) {
        if (buf.isReadable) {
            val opcode = buf.readByte().toInt()
            if (opcode == LOGIN_OPCODE || opcode == RECONNECT_OPCODE) {
                reconnecting = opcode == RECONNECT_OPCODE
                setState(LoginDecoderState.HEADER)
            } else {
                ctx.writeResponse(LoginResultType.BAD_SESSION_ID)
            }
        }
    }

    private fun decodeHeader(
        ctx: ChannelHandlerContext,
        buf: ByteBuf,
        out: MutableList<Any>,
    ) {
        if (buf.readableBytes() >= 3) {
            val size = buf.readUnsignedShort()
            if (buf.readableBytes() >= size) {
                if (size < Int.SIZE_BYTES + 1) {
                    buf.skipBytes(size)
                    ctx.writeResponse(LoginResultType.BAD_SESSION_ID)
                    return
                }
                val payload = buf.readSlice(size)
                val revision = payload.readInt()
                if (revision == serverRevision) {
                    decodePayload(ctx, payload, out)
                } else {
                    ctx.writeResponse(LoginResultType.REVISION_MISMATCH)
                }
            } else {
                buf.resetReaderIndex()
            }
        }
    }

    private fun validateUsername(username: String): Boolean = isValidUsername(username)

    private fun decodePayload(
        ctx: ChannelHandlerContext,
        buf: ByteBuf,
        out: MutableList<Any>,
    ) {
        buf.markReaderIndex()

        buf.readUnsignedByte()

        val secureBuf: ByteBuf =
            if (rsaExponent != null && rsaModulus != null) {
                val secureBufLength = buf.readUnsignedShort()
                val encrypted = ByteArray(secureBufLength).also { buf.readBytes(it) }
                val rsaValue = BigInteger(encrypted).modPow(rsaExponent, rsaModulus)
                Unpooled.wrappedBuffer(rsaValue.toByteArray())
            } else {
                buf
            }

        val successfulEncryption = secureBuf.readUnsignedByte().toInt() == 10
        if (!successfulEncryption) {
            buf.resetReaderIndex()
            logger.info("Channel '{}' login request rejected.", ctx.channel())
            ctx.writeResponse(LoginResultType.BAD_SESSION_ID)
            return
        }

        val xteaKeys = IntArray(4)
        for (i in xteaKeys.indices) {
            xteaKeys[i] = secureBuf.readInt()
        }

        secureBuf.readLong()

        val password: String?
        val previousXteaKeys = IntArray(4)

        if (reconnecting) {
            for (i in previousXteaKeys.indices) {
                previousXteaKeys[i] = secureBuf.readInt()
            }
            password = null
        } else {
            password = secureBuf.readString()
        }

        val xteaBuf = buf.decipher(xteaKeys)
        val username = xteaBuf.readString().trim()

        if (!validateUsername(username)) {
            ctx.writeResponse(LoginResultType.INVALID_CREDENTIALS)
            return
        }

        // A2 round 5: the 667 client writes p1(anInt7113) [social-login id, -1 from the login screen] and THEN
        // p1(InterfaceManager.getWindowMode()) (LoginManager.doLogin). The old code took the social byte as the mode, so every
        // resizable / fullscreen login opened the FIXED gameframe 548 until WINDOW_STATUS switched to 746 (the wrong-size
        // frame at login) and read the canvas size one byte early. Donor: Novite LoginPacketsDecoder l.80-84 ("unknown"
        // byte, displayMode, screenWidth, screenHeight); Void LoginServer l.99-100. Resizable = WindowMode RESIZABLE 2 or
        // FULLSCREEN 3 (Novite InterfaceManager l.110; set_window_status_logic).
        xteaBuf.readUnsignedByte() // social-login id
        val windowMode = xteaBuf.readUnsignedByte().toInt()
        val clientResizable = windowMode == 2 || windowMode == 3
        val clientWidth = xteaBuf.readUnsignedShort()
        val clientHeight = xteaBuf.readUnsignedShort()
        val uid = readUid192(xteaBuf)
        logger.info { "User '$username' login request from ${ctx.channel()}." }

        val request =
            LoginRequest(
                channel = ctx.channel(),
                username = username,
                password = password ?: "",
                revision = serverRevision,
                xteaKeys = xteaKeys,
                resizableClient = clientResizable,
                auth = -1,
                uuid = uid?.takeUnless(Uid192::isUnknown).orEmpty(),
                clientWidth = clientWidth,
                clientHeight = clientHeight,
                reconnecting = reconnecting,
                supportsUid192 = uid != null,
            )
        out.add(request)
    }

    /** LoginManager's game-login suffix. Older layouts can still log in without a UID. */
    private fun readUid192(buf: ByteBuf): String? {
        if (!buf.isReadable(Uid192.LENGTH + 1)) return null
        return try {
            buf.skipBytes(1) // antialiasing
            val uid = ByteArray(Uid192.LENGTH).also { buf.readBytes(it) }
            if (!buf.skipClientString()) return null // settings
            buf.skipBytes(4) // affiliate id
            buf.skipBytes(buf.readUnsignedByte().toInt()) // client preferences
            if (buf.readUnsignedByte().toInt() != 5) return null // SystemInfo version
            buf.skipBytes(19)
            repeat(4) {
                if (buf.readByte().toInt() != 0 || !buf.skipClientString()) return null // pjstr2
            }
            buf.skipBytes(3) // last SystemInfo fields
            buf.skipBytes(4 + 8) // VerifyId and userFlow
            when (buf.readUnsignedByte().toInt()) {
                0 -> Unit
                1 -> if (!buf.skipClientString()) return null
                else -> return null
            }
            buf.skipBytes(3) // jagtheora, js, hc
            if (buf.readableBytes() != JS5_CHECKSUM_COUNT * Int.SIZE_BYTES) return null
            buf.skipBytes(JS5_CHECKSUM_COUNT * Int.SIZE_BYTES)
            Uid192.encode(uid)
        } catch (_: IndexOutOfBoundsException) {
            null // Incomplete or unrecognized suffix: preserve login with an unknown UID.
        }
    }

    private fun ByteBuf.skipClientString(): Boolean {
        val size = bytesBefore(0.toByte())
        if (size < 0) return false
        skipBytes(size + 1)
        return true
    }

    private fun ChannelHandlerContext.writeResponse(result: LoginResultType) {
        val buf = channel().alloc().buffer(1)
        buf.writeByte(result.id)
        writeAndFlush(buf).addListener(ChannelFutureListener.CLOSE)
    }

    private fun ByteBuf.decipher(xteaKeys: IntArray): ByteBuf {
        val data = ByteArray(readableBytes())
        readBytes(data)
        return Unpooled.wrappedBuffer(Xtea.decipher(xteaKeys, data, 0, data.size))
    }

    companion object : KLogging() {
        private const val LOGIN_OPCODE = 16
        private const val RECONNECT_OPCODE = 18
        private const val JS5_CHECKSUM_COUNT = 36 // LoginManager.pushJs5Checksums ends with VIDEOS.

        private val USERNAME = Regex("^(?=.{1,12}$)[a-zA-Z0-9]+(?: [a-zA-Z0-9]+)*$")

        /**
         * The login-name rule: 1-12 letters/digits, single spaces between words. Audit S-13: shared
         * with the save lookup (`JsonPlayerSerializer.characterExists`) so a name that could never
         * log in can never reach the file system either.
         */
        fun isValidUsername(username: String): Boolean = USERNAME.matches(username)
    }
}
