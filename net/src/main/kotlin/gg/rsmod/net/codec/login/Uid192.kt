package gg.rsmod.net.codec.login

import io.netty.buffer.ByteBufUtil

/** The opaque 24-byte identifier stored by the 667 client's cache. */
object Uid192 {
    const val LENGTH = 24
    private val HEX = Regex("[0-9a-f]{48}")
    private val ZERO = "00".repeat(LENGTH)
    private val UNAVAILABLE = "ff".repeat(LENGTH)

    fun encode(bytes: ByteArray): String = ByteBufUtil.hexDump(bytes)

    fun isUnknown(value: String): Boolean =
        value.isBlank() || value == ZERO || value.equals(UNAVAILABLE, ignoreCase = true)

    fun parse(value: String): String? =
        value.lowercase().takeIf { HEX.matches(it) && !isUnknown(it) }
}
