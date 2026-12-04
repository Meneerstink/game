package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.combat.XpMode
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.ext.CombatStyle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * HERCONTROLE-COX/11: Dinh's bulwark had the 667 hammer tab (Pound / Pummel / Block). OSRS Wiki Weapons/Categories "Bulwark": two
 * options, Pummel (Crush, Accurate, Attack, +3 Attack) and Block (no attack; Dinh's_bulwark: "players lose the ability to attack").
 * Category 29 = the clientscript 1142 case written by BulwarkStyleSetTool.
 */
class BulwarkStyleTests {
    private fun style(s: CombatStyle) = WeaponCombatData.getAttackStyleType(WeaponType.BULWARK, s)

    @Test
    fun `bulwark has exactly pummel and block`() {
        assertEquals(listOf(WeaponStyle.ACCURATE, StyleType.CRUSH, XpMode.ATTACK_XP),
            style(CombatStyle.FIRST)!!.let { listOf(it.weaponStyle, it.styleType, it.xpMode) })
        // Block = the defensive box: DinhsBulwark.blocking() reads WeaponStyle.DEFENSIVE.
        assertEquals(WeaponStyle.DEFENSIVE, style(CombatStyle.SECOND)!!.weaponStyle)
        assertNull(style(CombatStyle.THIRD))
        assertNull(style(CombatStyle.FOURTH))
        assertEquals(29, WeaponType.BULWARK.id)
    }

    @Test
    fun `dinhs bulwark item uses the bulwark category`() {
        val lines = File("../../data/cfg/items.yml").readLines()
        val at = lines.indexOf("- id: 24938")
        check(at >= 0 && lines[at + 1].contains("Dinh's bulwark")) { "item 24938 is not Dinh's bulwark" }
        val type = lines.drop(at + 1).takeWhile { !it.startsWith("- id:") }.first { it.trim().startsWith("weapon_type:") }
        assertEquals("weapon_type: 29", type.trim())
    }
}
