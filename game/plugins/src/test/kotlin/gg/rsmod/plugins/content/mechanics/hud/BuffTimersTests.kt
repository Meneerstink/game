package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.STUN_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.items.potion.BrewPotions
import gg.rsmod.plugins.content.items.potion.StaminaPotions
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** RUNELITE-GELIJK-1212/13: the RuneLite Timers & Buffs boxes follow the server's own timers; one message per change, not per tick. */
class BuffTimersTests {
    private val sent = mutableListOf<String>()
    private var cycle = 100
    private val player = mockk<Player>(relaxed = true)
    private val timers = TimerMap()

    init {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.timers } returns timers
        every { player.username } returns "tester"
        ClientHud.observer = { _, payload -> sent += payload }
        BuffTimers.reset(player)
    }

    @AfterTest
    fun clear() {
        ClientHud.observer = null
    }

    /** One server cycle: the sync at its end, then every timer one lower. */
    private fun tick(vararg counting: gg.rsmod.game.model.timer.TimerKey) {
        BuffTimers.sync(player)
        cycle++
        counting.forEach { if (timers.has(it)) if (timers[it] <= 1) timers.remove(it) else timers[it] = timers[it] - 1 }
    }

    @Test
    fun `a buff is sent when it starts, refreshes and ends, never while it just counts down`() {
        repeat(3) { tick() }
        assertEquals(emptyList(), sent)
        timers[StaminaPotions.STAMINA_TIMER] = 200
        repeat(5) { tick(StaminaPotions.STAMINA_TIMER) }
        assertEquals(listOf("buf|sta:200"), sent)
        timers[ANTIFIRE_TIMER] = 600
        tick(StaminaPotions.STAMINA_TIMER, ANTIFIRE_TIMER)
        assertEquals("buf|sta:195;af:600", sent.last())
        timers[StaminaPotions.STAMINA_TIMER] = 200
        tick(StaminaPotions.STAMINA_TIMER, ANTIFIRE_TIMER)
        assertEquals("buf|sta:200;af:599", sent.last())
        timers.remove(StaminaPotions.STAMINA_TIMER)
        timers.remove(ANTIFIRE_TIMER)
        tick()
        assertEquals("buf|", sent.last())
        assertEquals(4, sent.size)
    }

    @Test
    fun `a relog sends the running buffs again`() {
        timers[StaminaPotions.STAMINA_TIMER] = 50
        tick()
        BuffTimers.reset(player)
        tick()
        assertEquals(listOf("buf|sta:50", "buf|sta:50"), sent)
    }

    @Test
    fun `a potion that works in cycles counts down its whole length in one line`() {
        BrewPotions.drinkMenaphite(player)
        BrewPotions.drinkPrayerRegeneration(player)
        // Menaphite remedy: 20 x 25 ticks = 5 minutes; prayer regeneration: 66 x 12 ticks.
        repeat(120) {
            tick()
            // The timer plugins: at zero the effect runs and the next interval starts.
            listOf(BrewPotions.MENAPHITE_TIMER to BrewPotions.MENAPHITE_INTERVAL, BrewPotions.PRAYER_REGEN_TIMER to BrewPotions.PRAYER_REGEN_INTERVAL).forEach { (key, interval) ->
                if (timers[key] > 1) {
                    timers[key] = timers[key] - 1
                } else {
                    val more = if (key === BrewPotions.MENAPHITE_TIMER) BrewPotions.menaphiteTick(player) else BrewPotions.prayerRegenerationTick(player)
                    assertTrue(more)
                    timers[key] = interval
                }
            }
        }
        assertEquals(listOf("buf|men:500;preg:792"), sent)
    }

    @Test
    fun `burn damage to come is a counter`() {
        player.attr[Burns.ACTIVE] = mutableListOf(Burns.Burn(10), Burns.Burn(7))
        tick()
        player.attr[Burns.ACTIVE]!!.first().remaining = 9
        tick()
        assertEquals(listOf("buf|burn:17", "buf|burn:16"), sent)
    }

    @Test
    fun `only a pickpocket stun shows, and the freeze spell is forgotten with the freeze`() {
        timers[STUN_TIMER] = 5
        tick()
        assertEquals(emptyList(), sent)
        player.attr[BuffTimers.PICKPOCKET_STUN] = true
        tick()
        assertEquals(listOf("buf|pick:5"), sent)
        timers.remove(STUN_TIMER)
        tick()
        assertEquals(null, player.attr[BuffTimers.PICKPOCKET_STUN])

        timers[FROZEN_TIMER] = 8
        player.attr[BuffTimers.FREEZE_SPELL] = 319
        assertEquals(319, BuffTimers.freezeSpell(player))
        timers.remove(FROZEN_TIMER)
        assertEquals(0, BuffTimers.freezeSpell(player))
        timers[FROZEN_TIMER] = 8
        assertEquals(0, BuffTimers.freezeSpell(player), "a later freeze without a spell is not the old one")
    }

    @Test
    fun `every buff running at once fits one message`() {
        // A cannon stands or is broken, never both.
        val payload = BuffTimers.payload(IntArray(BuffTimers.Buff.values().size) { if (BuffTimers.Buff.values()[it] == BuffTimers.Buff.CANNON_REPAIR) 0 else 3000 })
        assertTrue(payload.length <= 235, "${payload.length} characters")
    }

    @Test
    fun `the client draws every buff the server names`() {
        val client = File(System.getProperty("rsps.clientSrc", "C:/RSPS/2011scape-client/2011scape-client"), "runescape/src/main/java/RspsBuffTimers.java")
        if (!client.isFile) return
        val text = client.readText()
        val missing = BuffTimers.Buff.values().map { it.key }.filter { !text.contains("(\"$it\",") }
        assertTrue(missing.isEmpty(), "no infobox for $missing")
    }

    @Test
    fun `a setting saved under its old name keeps its value under RuneLite's name`() {
        val saved = AttributeMap()
        saved[AttributeKey<Any>("hud_settings")] = "timers.showAntiPoison=false;timers.showBurn=false"
        every { player.attr } returns saved
        assertEquals("false", ClientHudConfig.get(player, "timers.showAntipoison"))
        assertEquals("false", ClientHudConfig.get(player, "timers.showBurnDamageNextHit"))
        assertEquals("true", ClientHudConfig.get(player, "timers.showStamina"))
    }
}
