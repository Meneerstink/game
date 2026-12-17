package gg.rsmod.plugins.content.items.combine

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.CrossbowType
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Javelins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * HERC-LIGHT-BALLISTA (17-12): OSRS Wiki "Light ballista" - 47 Fletching, 15 + 15 + 300 XP, 65 Ranged, +110 Ranged attack, 7-tick
 * attack, 9 tiles, Concentrated Shot shared with the heavy ballista, all javelins.
 */
class LightBallistaTests {
    private val plugin =
        File("src/main/kotlin/gg/rsmod/plugins/content/skills/fletching/ballista/light_ballista.plugin.kts").readText()

    @Test
    fun `assembly is three steps at 47 Fletching with the Wiki XP`() {
        assertTrue("LIGHT_LEVEL_REQUIRED = 47" in plugin)
        val s1 = "on_item_on_item(item1 = Items.BALLISTA_LIMBS, item2 = Items.LIGHT_FRAME)"
        val s2 = "on_item_on_item(item1 = Items.INCOMPLETE_LIGHT_BALLISTA, item2 = Items.BALLISTA_SPRING)"
        val s3 = "on_item_on_item(item1 = Items.UNSTRUNG_LIGHT_BALLISTA, item2 = Items.MONKEY_TAIL)"
        listOf(s1, s2, s3).forEach { assertTrue("missing $it", it in plugin) }
        assertEquals(2, Regex("addXp\\(Skills\\.FLETCHING, 15\\.0\\)").findAll(plugin).count())
        assertTrue("addXp(Skills.FLETCHING, 300.0)" in plugin)
        assertTrue("Item(Items.LIGHT_BALLISTA, 1)" in plugin)
    }

    @Test
    fun `light ballista fires javelins with the ballista hit delay and shares Concentrated Shot`() {
        assertEquals(Items.LIGHT_BALLISTA, CrossbowType.LIGHT_BALLISTA.item)
        assertTrue(Javelins.BALLISTA_JAVELINS.all { it in CrossbowType.LIGHT_BALLISTA.ammo })
        assertTrue(Items.LIGHT_BALLISTA in RangedCombatStrategy.BALLISTAS)
        val spec = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/heavy_ballista.plugin.kts").readText()
        assertTrue("SpecialAttacks.register(65, Items.HEAVY_BALLISTA, Items.HEAVY_BALLISTA_OR, Items.LIGHT_BALLISTA)" in spec)
    }

    @Test
    fun `items yml row has the OSRS stats`() {
        val yml = File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        val row = yml.substringAfter("- id: ${Items.LIGHT_BALLISTA}\n").substringBefore("\n- id:")
        assertTrue(row, "name: \"Light ballista\"" in row)
        assertTrue(row, "attack_ranged: 110" in row)
        assertTrue(row, "attack_speed: 7" in row)
        assertTrue(row, "weapon_type: 17" in row)
        assertTrue(row, "{'skill': 4, 'level': 65}" in row)
    }
}
