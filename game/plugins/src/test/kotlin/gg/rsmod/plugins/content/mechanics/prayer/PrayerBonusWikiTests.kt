package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * TESTPLAN-3012, part 256 "effect": the bonus every standard stat prayer gives in the combat formulas, next to the table of the OSRS Wiki
 * page "Prayer" (31-12-2026). Percent; a stat a prayer does not name stays at 0. With no prayer on every number is 0.
 */
class PrayerBonusWikiTests {
    private class Row(val melee: Int = 0, val strength: Int = 0, val ranged: Int = 0, val rangedStrength: Int = 0, val magic: Int = 0, val magicDamage: Int = 0, val defence: Int = 0)

    private val wiki =
        mapOf(
            Prayer.THICK_SKIN to Row(defence = 5),
            Prayer.BURST_OF_STRENGTH to Row(strength = 5),
            Prayer.CLARITY_OF_THOUGHT to Row(melee = 5),
            Prayer.SHARP_EYE to Row(ranged = 5, rangedStrength = 5),
            Prayer.MYSTIC_WILL to Row(magic = 5),
            Prayer.ROCK_SKIN to Row(defence = 10),
            Prayer.SUPERHUMAN_STRENGTH to Row(strength = 10),
            Prayer.IMPROVED_REFLEXES to Row(melee = 10),
            Prayer.HAWK_EYE to Row(ranged = 10, rangedStrength = 10),
            Prayer.MYSTIC_LORE to Row(magic = 10, magicDamage = 1),
            Prayer.STEEL_SKIN to Row(defence = 15),
            Prayer.ULTIMATE_STRENGTH to Row(strength = 15),
            Prayer.INCREDIBLE_REFLEXES to Row(melee = 15),
            Prayer.EAGLE_EYE to Row(ranged = 15, rangedStrength = 15),
            Prayer.MYSTIC_MIGHT to Row(magic = 15, magicDamage = 2),
            Prayer.CHIVALRY to Row(melee = 15, strength = 18, defence = 20),
            Prayer.PIETY to Row(melee = 20, strength = 23, defence = 25),
            Prayer.RIGOUR to Row(ranged = 20, rangedStrength = 23, defence = 25),
            Prayer.AUGURY to Row(magic = 25, magicDamage = 4, defence = 25),
        )

    private fun player(on: Prayer?): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.world.definitions.get(VarbitDef::class.java, any<Int>()) } answers { VarbitDef(secondArg()).apply { varp = id } }
        every { player.varps.getBit(any(), any(), any()) } answers { if (on != null && firstArg<Int>() == on.varbit) 1 else 0 }
        return player
    }

    private fun call(
        formula: Any,
        name: String,
        player: Player,
    ): Double {
        val method = formula.javaClass.declaredMethods.first { it.name.substringBefore('$') == name && !it.name.endsWith("default") }
        method.isAccessible = true
        return (if (method.parameterCount == 2) method.invoke(formula, player, null as Pawn?) else method.invoke(formula, player)) as Double
    }

    private fun seen(player: Player): List<Int> {
        fun percent(
            formula: Any,
            name: String,
        ) = Math.round((call(formula, name, player) - 1.0) * 100).toInt()
        return listOf(
            percent(MeleeCombatFormula, "getPrayerAttackMultiplier"),
            percent(MeleeCombatFormula, "getPrayerStrengthMultiplier"),
            percent(RangedCombatFormula, "getPrayerAttackMultiplier"),
            percent(RangedCombatFormula, "getPrayerRangedMultiplier"),
            percent(MagicCombatFormula, "getPrayerAttackMultiplier"),
            Math.round(call(MagicCombatFormula, "getPrayerMagicDamage", player) * 100).toInt(),
            percent(MeleeCombatFormula, "getPrayerDefenceMultiplier"),
            percent(RangedCombatFormula, "getPrayerDefenceMultiplier"),
            percent(MagicCombatFormula, "getPrayerDefenceMultiplier"),
        )
    }

    @Test
    fun `every standard stat prayer gives the bonus of the OSRS Wiki and nothing else`() {
        assertEquals(List(9) { 0 }, seen(player(null)), "no prayer")
        for (prayer in Prayer.values) {
            val row = wiki[prayer] ?: Row()
            val want = listOf(row.melee, row.strength, row.ranged, row.rangedStrength, row.magic, row.magicDamage, row.defence, row.defence, row.defence)
            assertEquals(want, seen(player(prayer)), prayer.named)
        }
    }

    @Test
    fun `Rapid Restore doubles the restore rate of lowered stats`() {
        val rates = gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
        assertEquals(1, rates.loweredStatRate(player(null)))
        assertEquals(2, rates.loweredStatRate(player(Prayer.RAPID_RESTORE)))
        assertEquals(1, rates.loweredStatRate(player(Prayer.RAPID_HEAL)))
    }
}
