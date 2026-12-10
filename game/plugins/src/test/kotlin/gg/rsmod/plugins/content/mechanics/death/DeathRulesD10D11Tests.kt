package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp
import gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill
import gg.rsmod.plugins.api.ext.refreshBonuses
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOOD-TESTGATEN 04 + 05 (death audit D10 + D11, owner 2026-11-01).
 * D10: a kill by your own alt (same machine / same address) hands the killer nothing - death.plugin.kts then treats it as a monster
 * death (items to the victim's own gravestone); the decision is ValidPkKill.abuseKill.
 * D11: a death in a Practice PvP match, or while still holding its free preset, is a safe death (PracticePvp.safeDeath, registered
 * with SafeDeath in practicepvp.plugin.kts) - nothing lost, no loot, no gravestone.
 */
class DeathRulesD10D11Tests {
    private fun client(name: String, uuid: String, ip: String): Client {
        val client = mockk<Client>(relaxed = true)
        val channel = mockk<io.netty.channel.Channel>(relaxed = true)
        every { channel.remoteAddress() } returns java.net.InetSocketAddress(java.net.InetAddress.getByName(ip), 43594)
        every { client.channel } returns channel
        every { client.uuid } returns uuid
        every { client.username } returns name
        every { client.attr } returns AttributeMap()
        return client
    }

    @Test
    fun `D10 - a kill by your own alt on the same machine or address is an abuse kill, a stranger's kill is not`() {
        val main = client("main", "PC-1", "10.0.0.1")
        val altSameMachine = client("alt", "PC-1", "10.0.0.2")
        val altSameIp = client("alt2", "", "10.0.0.1")
        val stranger = client("stranger", "PC-2", "10.0.0.3")
        assertTrue(ValidPkKill.abuseKill(altSameMachine, main), "same machine id, other IP")
        assertTrue(ValidPkKill.abuseKill(altSameIp, main), "same remote IP")
        assertFalse(ValidPkKill.abuseKill(stranger, main), "another machine and IP: a real kill")
        assertFalse(ValidPkKill.abuseKill(main, main), "never your own kill")
    }

    @Test
    fun `D10 owner exception 10-12 - the owner killing his own alt on the same address is a normal kill, other alts stay abuse`() {
        val anudd = client("anudd", "PC-9", "10.0.0.9")
        val anudd2 = client("Anudd2", "PC-9", "10.0.0.9")
        val otherAlt = client("someone", "PC-9", "10.0.0.9")
        assertFalse(ValidPkKill.abuseKill(anudd2, anudd), "owner account kills owner account: loot to the killer")
        assertTrue(ValidPkKill.abuseKill(otherAlt, anudd), "a non-owner account on the same machine stays an abuse kill")
        assertTrue(ValidPkKill.ownerPair("anudd22", "ANUDD"))
        assertFalse(ValidPkKill.ownerPair("anudd", "anudd3"))
    }

    @Suppress("UNCHECKED_CAST")
    private fun key(name: String): AttributeKey<Any> =
        PracticePvp::class.java.getDeclaredField(name).let { it.isAccessible = true; it.get(PracticePvp) as AttributeKey<Any> }

    @Test
    fun `D11 - in a Practice PvP match or holding its preset the death is safe, otherwise not, and cleanup ends it`() {
        val inMatch = client("a", "PC-A", "10.0.0.11")
        val queued = client("b", "PC-B", "10.0.0.12")
        val normal = client("c", "PC-C", "10.0.0.13")
        inMatch.attr[key("IN_MATCH_ATTR")] = true
        queued.attr[key("GRANTED_SLOTS_ATTR")] = mutableListOf<Int>()
        assertTrue(PracticePvp.safeDeath(inMatch), "a match death is safe")
        assertTrue(PracticePvp.safeDeath(queued), "still holding the free preset (queued) is safe")
        assertFalse(PracticePvp.safeDeath(normal), "an ordinary death is not")
        // refreshBonuses writes interface varcs a mocked player does not have.
        mockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        try {
            every { queued.refreshBonuses() } just Runs
            every { inMatch.refreshBonuses() } just Runs
            PracticePvp.cleanup(inMatch)
            PracticePvp.cleanup(queued)
        } finally {
            unmockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        }
        assertFalse(PracticePvp.safeDeath(inMatch), "after leaving the match the next death counts again")
        assertFalse(PracticePvp.safeDeath(queued), "the preset is gone, the next death counts again")
    }

    @Test
    fun `D11 - a Practice PvP match hit neither skulls nor marks a PvP aggressor (bot run 07-12)`() {
        val a = client("pa", "PC-PA", "10.0.0.21")
        val b = client("pb", "PC-PB", "10.0.0.22")
        a.attr[key("IN_MATCH_ATTR")] = true
        b.attr[key("IN_MATCH_ATTR")] = true
        a.attr[key("PARTNER_ATTR")] = java.lang.ref.WeakReference<Player>(b)
        b.attr[key("PARTNER_ATTR")] = java.lang.ref.WeakReference<Player>(a)
        assertTrue(PracticePvp.inMatch(a) && PracticePvp.areMatched(a, b), "the two are matched")
        gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.onHitRegistered(a, b, retaliationAtAttack = false)
        assertTrue(b.attr[gg.rsmod.game.model.attr.PVP_AGGRESSOR_ATTR] == null, "no PvP aggressor left behind by a practice hit")
        io.mockk.verify(exactly = 0) { a.timers }
    }
}
