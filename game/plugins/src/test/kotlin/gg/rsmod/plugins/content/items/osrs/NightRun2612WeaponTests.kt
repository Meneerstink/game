package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.WeaponCombatData
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Night run 26-12: weapon faults found by measuring every weapon against the OSRS DPS calculator. */
class NightRun2612WeaponTests {
    @Test
    fun `Craw's and Webweaver bows never fire or count worn arrows`() {
        RevenantBows.ALL.forEach { bow ->
            val player = mockk<Player>(relaxed = true)
            val equipment = mockk<ItemContainer>(relaxed = true)
            every { equipment[EquipmentType.WEAPON.id] } returns Item(bow)
            every { equipment[EquipmentType.AMMO.id] } returns Item(Items.DRAGON_ARROW, 100)
            every { player.equipment } returns equipment
            assertNull(RangedAmmo.fired(player), "bow $bow")
        }
    }

    @Test
    fun `scythe Chop is slash and the Blue moon spear is a bladed staff`() {
        val scythe = WeaponCombatData.values().first { WeaponType.SCYTHE in it.type }.style
        assertEquals(listOf(StyleType.SLASH, StyleType.SLASH, StyleType.CRUSH, StyleType.SLASH), scythe.map { it.styleType })
        val yml = java.io.File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        val spear = yml.substringAfter("\n- id: 23137\n").substringBefore("\n- id: ")
        assertEquals(WeaponType.BLADED_STAFF.id, Regex("weapon_type: (\\d+)").find(spear)!!.groupValues[1].toInt())
        assertEquals(26, gg.rsmod.game.tools.importer.WeaponStyleParamTool.CLASSES.getValue(23137).second, "client combat tab")
    }
}
