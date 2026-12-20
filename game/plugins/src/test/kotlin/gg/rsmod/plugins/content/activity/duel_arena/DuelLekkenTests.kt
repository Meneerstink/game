package gg.rsmod.plugins.content.activity.duel_arena

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.areas.poh.PohKitchen
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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
}
