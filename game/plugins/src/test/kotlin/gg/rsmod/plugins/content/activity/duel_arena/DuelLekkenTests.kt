package gg.rsmod.plugins.content.activity.duel_arena

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.attr.DISRUPTION_SHIELD_ATTR
import gg.rsmod.game.model.attr.VENGEANCE_ACTIVE_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.SUPER_ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.model.timer.VENGEANCE_COOLDOWN
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.poh.PohKitchen
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.potion.BrewPotions
import gg.rsmod.plugins.content.items.potion.DivinePotions
import gg.rsmod.plugins.content.items.potion.Potion
import gg.rsmod.plugins.content.items.potion.PotionType
import gg.rsmod.plugins.content.items.potion.StaminaPotions
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.mechanics.aid.AcceptAid
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.skills.hunter.HunterRelease
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DUELARENA-CONTROLE/03 (nachtrun 20-12): routes that skipped the duel rules. POH tea/beer did not ask DRINK, and a special
 * bar switched on before 'No Special Attacks' applied still fired in the duel.
 */
class DuelLekkenTests {
    private val refused = mutableSetOf<Player>()
    private val asked = mutableListOf<RestrictedAction>()

    init {
        ActivityRestrictions.register { p, action ->
            if (p in refused) {
                asked += action
                "refused $action"
            } else {
                null
            }
        }
    }

    private fun refusedPlayer(): Player {
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.containers } returns HashMap()
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        refused += player
        return player
    }

    @Test
    fun `poh beer and tea are refused by a no-drinks rule before anything is used`() {
        listOf(PohKitchen.DRINKS.first(), PohKitchen.CUPS.first().tea).forEach { drink ->
            val player = refusedPlayer()
            asked.clear()
            PohKitchen.drink(player, drink)
            assertEquals(listOf(RestrictedAction.DRINK), asked, "drink $drink must ask the DRINK rule")
            verify(exactly = 0) { player.inventory }
        }
    }

    @Test
    fun `an armed special does not fire while the activity refuses specials`() {
        val weapon = 999_901
        var fired = false
        SpecialAttacks.register(25, weapon) { fired = true }
        val player = refusedPlayer()
        val equipment = mockk<ItemContainer>(relaxed = true)
        every { player.equipment } returns equipment
        every { equipment[EquipmentType.WEAPON.id] } returns Item(weapon)
        asked.clear()
        assertEquals(SpecialAttacks.Outcome.NOT_USED, SpecialAttacks.perform(player, null, player.world))
        assertEquals(listOf(RestrictedAction.SPECIAL_ATTACK), asked)
        assertFalse(fired, "the special must not run")
    }

    @Test
    fun `healing drinks are food too and boosts are drinks`() {
        val heal = listOf(Potion.SARADOMIN_BREW4, Potion.ZAMORAK_MIX2, Potion.values().first { it.potionType == PotionType.ARMADYL_BREW })
        heal.forEach { assertTrue(it.heals, "$it heals") }
        assertFalse(Potion.COMBAT4.heals)
        assertFalse(Potion.values().first { it.potionType == PotionType.SUPER_RESTORE && it.mixHeal == 0 }.heals)

        val player = refusedPlayer()
        asked.clear()
        DmmItems.invigorate(player, saturated = true)
        assertEquals(listOf(RestrictedAction.DRINK), asked)
        verify(exactly = 0) { player.skills }
    }

    @Test
    fun `a jarred butterfly stays in the jar while drinks are refused`() {
        val player = refusedPlayer()
        val held = Item(Items.BLACK_WARLOCK)
        val inventory = mockk<ItemContainer>(relaxed = true)
        every { player.inventory } returns inventory
        every { inventory[0] } returns held
        asked.clear()
        assertFalse(HunterRelease.release(player, 0, held, 1))
        assertEquals(listOf(RestrictedAction.DRINK), asked)
        verify(exactly = 0) { inventory[0] = any() }
    }

    @Test
    fun `a duelist takes no aid and casts nothing under no magic`() {
        val player = refusedPlayer()
        every { player.varps.getState(AcceptAid.VARP) } returns AcceptAid.ON
        assertFalse(AcceptAid.accepts(player))
        assertEquals("refused SPELL", MagicSpells.castProblem(player, 1, emptyList()))
        val free = mockk<Player>(relaxed = true)
        every { free.varps.getState(AcceptAid.VARP) } returns AcceptAid.ON
        assertTrue(AcceptAid.accepts(free))
    }

    @Test
    fun `effects from the lobby are gone when the duel starts`() {
        val player = mockk<Player>(relaxed = true)
        every { player.containers } returns HashMap()
        val timers = TimerMap()
        every { player.attr } returns AttributeMap()
        every { player.timers } returns timers
        player.attr[VENGEANCE_ACTIVE_ATTR] = true
        player.attr[DISRUPTION_SHIELD_ATTR] = true
        val running = DivinePotions.TIMERS.values + BrewPotions.PRAYER_REGEN_TIMER + SUPER_ANTIFIRE_TIMER + StaminaPotions.STAMINA_TIMER
        running.forEach { timers[it] = 100 }
        timers[VENGEANCE_COOLDOWN] = 20
        DuelRestore.clearEffects(player)
        running.forEach { assertFalse(timers.has(it)) }
        assertFalse(player.attr.has(VENGEANCE_ACTIVE_ATTR) || player.attr.has(DISRUPTION_SHIELD_ATTR))
        assertTrue(timers.has(VENGEANCE_COOLDOWN), "a cooldown is no advantage and stays")
    }

    @Test
    fun `the fight does not go on in the lobby`() {
        val player = mockk<Player>(relaxed = true)
        every { player.containers } returns HashMap()
        val timers = TimerMap()
        every { player.attr } returns AttributeMap()
        every { player.timers } returns timers
        timers[ACTIVE_COMBAT_TIMER] = 17
        player.attr[COMBAT_TARGET_FOCUS_ATTR] = WeakReference(mockk<Player>(relaxed = true))
        DuelRestore.stopFighting(player)
        assertFalse(player.attr.has(COMBAT_TARGET_FOCUS_ATTR) || timers.has(ACTIVE_COMBAT_TIMER))
        verify(exactly = 1) { player.clearHits() }
    }

    /** DUELARENA-CONTROLE/05: fired ammunition is kept off the arena floor and comes back once. */
    @Test
    fun `ammunition fired in a duel is kept for its owner instead of landing on the floor`() {
        val world = mockk<World>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.containers } returns HashMap()
        val attr = AttributeMap()
        every { player.world } returns world
        every { player.attr } returns attr
        val tile = gg.rsmod.game.model.Tile(3345, 3245)

        DuelArenaRules.dropAmmo(player, 892, 1, tile)
        verify(exactly = 1) { world.spawn(any<gg.rsmod.game.model.entity.GroundItem>()) }

        val match = mockk<DuelArenaMatch>(relaxed = true)
        every { match.stage } returns DuelStage.FIGHTING
        attr[DUEL_MATCH_ATTR] = match
        DuelArenaRules.dropAmmo(player, 892, 1, tile)
        verify(exactly = 1) { match.keepAmmo(player, 892, 1) }
        verify(exactly = 1) { world.spawn(any<gg.rsmod.game.model.entity.GroundItem>()) }
    }

    @Test
    fun `a match hands back each duelist's own ammunition exactly once`() {
        val challenger = mockk<Player>(relaxed = true)
        every { challenger.containers } returns HashMap()
        val opponent = mockk<Player>(relaxed = true)
        every { opponent.containers } returns HashMap()
        val match = DuelArenaMatch(challenger, opponent)
        repeat(3) { match.keepAmmo(challenger, 892, 1) }
        match.keepAmmo(opponent, 868, 1)
        assertEquals(listOf(892 to 3), match.takeAmmo(challenger).map { it.id to it.amount })
        assertEquals(emptyList(), match.takeAmmo(challenger).map { it.id to it.amount })
        assertEquals(listOf(868 to 1), match.takeAmmo(opponent).map { it.id to it.amount })
    }
}
