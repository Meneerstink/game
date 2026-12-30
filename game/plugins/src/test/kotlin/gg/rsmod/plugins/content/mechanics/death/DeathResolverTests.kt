package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.combat.DamageMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.attr.PVP_AGGRESSOR_ATTR
import gg.rsmod.game.model.timer.PVP_AGGRESSOR_WINDOW_TIMER
import io.mockk.every
import io.mockk.mockk
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * M1 PvP/PvM death policy: proves [DeathResolver.resolveContext] follows the
 * actual credited cause rather than the victim's Wilderness coordinates.
 *
 * `skulled` is deliberately left at its default (`victim.hasSkullIcon(SkullIcon.RED)`)
 * in every test here, which currently always evaluates to `false`: nothing in
 * this codebase yet grants [gg.rsmod.plugins.api.SkullIcon.RED] on attack.
 * `Player.skull(icon, durationCycles)` and its removal timer
 * (`SKULL_ICON_DURATION_TIMER`) already exist end-to-end, but *when* and *for
 * how long* a Wilderness attacker should skull is exactly the "detailed
 * Protect Item/skull interactions" PROJECT_PLAN.md §11/§23 lists as an open,
 * undecided product question - not something to invent here. See the
 * milestone final report for this deferral.
 */
class DeathResolverTests {
    @Test
    fun `pvp aggressor attribution is cleared by the player death lifecycle`() {
        assertTrue(PVP_AGGRESSOR_ATTR.resetOnDeath)
    }

    @Test
    fun `a player-caused death outside the wilderness resolves as PvP loot`() {
        val home = Tile(3140, 3640, 0)
        val victim = newPlayer(tile = Tile(3200, 3200), home = home)
        val killer = mockk<Player>(relaxed = true)
        // Four distinct stacks so the unskulled keep-3 cap is actually
        // exercised (protectedItemCount is capped by available stacks, not
        // just the allowance, so a single-stack fixture can't tell them apart).
        victim.inventory[0] = Item(995, 1)
        victim.inventory[1] = Item(996, 1)
        victim.inventory[2] = Item(997, 1)
        victim.inventory[3] = Item(998, 1)

        val result = DeathResolver.resolve(victim, killer, valueProvider = { _ -> 1L })

        assertEquals(DeathContext.WILDERNESS_PVP, result.context)
        assertEquals(0, result.itemRisk.protectedItemCount, "owner 2026-09-26: without Protect Item nothing is kept, skulled or not")
        assertEquals(4, result.itemRisk.lost.size, "every stack is lost")
    }

    @Test
    fun `the guardian angel adds one kept item to a PvP death only`() {
        val home = Tile(3140, 3640, 0)
        val victim = newPlayer(tile = Tile(3200, 3200), home = home)
        val killer = mockk<Player>(relaxed = true)
        victim.attr[gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.ATTUNED] = "65"
        victim.inventory[0] = Item(995, 1)
        victim.inventory[1] = Item(996, 1)
        victim.inventory[2] = Item(997, 1)
        victim.inventory[3] = Item(998, 1)
        val value = ItemRiskValueProvider { id -> if (id == 997) 500L else 1L }

        val pvp = DeathResolver.resolve(victim, killer, valueProvider = value)
        assertEquals(1, pvp.itemRisk.protectedItemCount)
        assertEquals(listOf(997), pvp.itemRisk.protected.map { it.item.id }, "the most valuable item is kept")
        val pvm = DeathResolver.resolve(victim, killer = null, valueProvider = value)
        assertEquals(DeathContext.PVM_SAFE, pvm.context)
        assertEquals(3, pvm.itemRisk.protectedItemCount, "a monster death keeps its normal 3, the sigil adds nothing there")
    }

    @Test
    fun `a monster-caused death in the wilderness resolves as PvM recovery`() {
        val home = Tile(3140, 3640, 0)
        val victim = newPlayer(tile = Tile(3040, 3528), home = home)

        val result = DeathResolver.resolve(victim, killer = null, valueProvider = { _ -> 1L })

        assertEquals(DeathContext.PVM_SAFE, result.context)
    }

    @Test
    fun `a recent player aggressor keeps an NPC last hit in PvP loot context`() {
        val home = Tile(3140, 3640, 0)
        val victim = newPlayer(tile = Tile(3040, 3528), home = home)
        val aggressor = mockk<Player>(relaxed = true)
        every { victim.timers.has(PVP_AGGRESSOR_WINDOW_TIMER) } returns true
        victim.attr[PVP_AGGRESSOR_ATTR] = WeakReference(aggressor)

        val result = DeathResolver.resolve(victim, killer = null, valueProvider = { _ -> 1L })

        assertEquals(DeathContext.WILDERNESS_PVP, result.context)
    }

    @Test
    fun `a death inside the safe home hub resolves as a PvM safe death even at wilderness coordinates`() {
        val home = Tile(3140, 3640, 0)
        val victim = newPlayer(tile = home, home = home)

        val result = DeathResolver.resolve(victim, killer = null, valueProvider = { _ -> 1L })

        assertEquals(DeathContext.PVM_SAFE, result.context)
    }

    @Test
    fun `a top damager who logged out leaves the kill to the online player with the most damage after him`() {
        val victim = newPlayer(tile = Tile(3040, 3528), home = Tile(3140, 3640, 0))
        val gone = attacker(online = false)
        val second = attacker(online = true)
        val third = attacker(online = true)
        val damage = DamageMap().apply { add(gone, 70); add(second, 20); add(third, 9); add(victim, 99) }
        every { victim.damageMap } returns damage
        victim.attr[KILLER_ATTR] = WeakReference(gone)

        assertSame(second, DeathResolver.resolveKiller(victim))
    }

    @Test
    fun `the top damager keeps the kill while he is online and an offline one alone gives it to nobody`() {
        val victim = newPlayer(tile = Tile(3040, 3528), home = Tile(3140, 3640, 0))
        val top = attacker(online = true)
        val second = attacker(online = true)
        every { victim.damageMap } returns DamageMap().apply { add(top, 70); add(second, 29) }
        victim.attr[KILLER_ATTR] = WeakReference(top)
        assertSame(top, DeathResolver.resolveKiller(victim))

        val gone = attacker(online = false)
        every { victim.damageMap } returns DamageMap().apply { add(gone, 99) }
        victim.attr[KILLER_ATTR] = WeakReference(gone)
        assertNull(DeathResolver.resolveKiller(victim))
    }

    @Test
    fun `an aggressor who is gone still leaves a PvP death, not a monster death`() {
        val victim = newPlayer(tile = Tile(3040, 3528), home = Tile(3140, 3640, 0))
        every { victim.timers.has(PVP_AGGRESSOR_WINDOW_TIMER) } returns true

        assertEquals(DeathContext.WILDERNESS_PVP, DeathResolver.resolveContext(victim, killer = null))
    }

    private fun attacker(online: Boolean): Player = mockk<Player>(relaxed = true).also { every { it.isOnline } returns online }

    private fun newPlayer(
        tile: Tile,
        home: Tile,
    ): Player {
        val gameContext = mockk<GameContext>(relaxed = true)
        every { gameContext.home } returns home

        val world = mockk<World>(relaxed = true)
        every { world.gameContext } returns gameContext

        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns tile
        every { player.attr } returns AttributeMap()
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        return player
    }

    companion object {
        private val DEFINITIONS = gg.rsmod.game.fs.DefinitionSet()
    }
}
