package gg.rsmod.game.model.priv

import com.google.common.net.InetAddresses
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC/12 (17-12): Zenyte ipmute = MUTE at IP level; the list survives a restart, expired entries drop out. */
class SanctionsAc12Tests {
    private fun file(): File = Files.createTempDirectory("ac12").resolve("muted_ips.txt").toFile()

    @Test
    fun `ip mute persists, expires and is lifted`() {
        val f = file()
        val ip = InetAddresses.forString("192.0.2.10")
        val other = InetAddresses.forString("192.0.2.11")
        val mutes = MutedAddresses(f)
        assertNull(mutes.until(ip))
        mutes.mute(ip, Punishments.PERMANENT)
        mutes.mute(other, Punishments.epochSeconds() - 5)
        assertEquals(Punishments.PERMANENT, mutes.until(ip))
        assertNull(mutes.until(other), "an expired mute does not count")
        val reloaded = MutedAddresses(f)
        assertEquals(Punishments.PERMANENT, reloaded.until(ip))
        assertEquals(setOf(ip), reloaded.all().keys)
        assertTrue(reloaded.unmute(ip))
        assertFalse(reloaded.unmute(ip))
        assertNull(MutedAddresses(f).until(ip))
        assertNull(mutes.until(null))
    }

    @Test
    fun `minute helper keeps zero as permanent`() {
        assertEquals(Punishments.PERMANENT, Punishments.untilMinutes(0))
        assertTrue(Punishments.untilMinutes(60) > Punishments.epochSeconds())
    }
}
