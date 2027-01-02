package gg.rsmod.plugins.content.mechanics.statdrain

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.World
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test

/** Akrisae's set "Doom" worn by a player (owner 2027-01-02): a third of the damage off the other player's prayer, a fifth to the wearer. */
class AkrisaeDoomTests {
    private val full =
        mapOf(
            EquipmentType.HEAD to Items.AKRISAES_HOOD,
            EquipmentType.WEAPON to Items.AKRISAES_WAR_MACE_50,
            EquipmentType.CHEST to Items.AKRISAES_ROBE_TOP_100,
            EquipmentType.LEGS to Items.AKRISAES_ROBE_SKIRT_25,
        )

    private fun attacker(worn: Map<EquipmentType, Int>, procs: Boolean = true): Player {
        val world = mockk<World>(relaxed = true)
        every { world.chance(25, 100) } returns procs
        val equipment = ItemContainer(DefinitionSet(), EQUIPMENT_KEY)
        worn.forEach { (slot, item) -> equipment[slot.id] = Item(item) }
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.equipment } returns equipment
        return player
    }

    @Test
    fun `a third of the damage leaves the target's prayer and a fifth comes to the wearer`() {
        val attacker = attacker(full)
        val target = mockk<Player>(relaxed = true)
        AkrisaeDoom.onDamageDealt(attacker, target, 30)
        verify { target.decreasePrayerPoints(10) }
        verify { attacker.alterPrayerPoints(6) }
    }

    @Test
    fun `against a monster only the wearer's prayer is restored`() {
        val attacker = attacker(full)
        AkrisaeDoom.onDamageDealt(attacker, mockk<Npc>(relaxed = true), 30)
        verify { attacker.alterPrayerPoints(6) }
    }

    @Test
    fun `nothing with a broken piece, a piece missing, no damage or a failed roll`() {
        val target = mockk<Player>(relaxed = true)
        listOf(
            attacker(full + (EquipmentType.HEAD to Items.AKRISAES_HOOD_0)) to 30,
            attacker(full - EquipmentType.LEGS) to 30,
            attacker(full) to 0,
            attacker(full, procs = false) to 30,
        ).forEach { (attacker, damage) ->
            AkrisaeDoom.onDamageDealt(attacker, target, damage)
            verify(exactly = 0) { attacker.alterPrayerPoints(any()) }
        }
        verify(exactly = 0) { target.decreasePrayerPoints(any()) }
    }
}
