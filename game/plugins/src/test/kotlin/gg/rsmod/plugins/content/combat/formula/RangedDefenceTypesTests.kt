package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.plugins.content.combat.formula.RangedDefenceTypes.Type
import kotlin.test.Test
import kotlin.test.assertEquals

/** OSRS Wiki "Ranged" (light, standard, heavy) with the bonuses of the wiki DPS calculator (monsters.json, 31-12-2026). */
class RangedDefenceTypesTests {
    @Test
    fun `dragons are weak to crossbows, not to bows or darts`() {
        for (name in listOf("Green dragon", "Blue dragon", "Red dragon", "Black dragon")) {
            assertEquals(50, RangedDefenceTypes.bonus(name, 50, Type.LIGHT), name)
            assertEquals(50, RangedDefenceTypes.bonus(name, 50, Type.STANDARD), name)
            assertEquals(10, RangedDefenceTypes.bonus(name, 50, Type.HEAVY), name)
        }
        assertEquals(20, RangedDefenceTypes.bonus("Mithril dragon", 90, Type.HEAVY))
        assertEquals(100, RangedDefenceTypes.bonus("Corporeal Beast", 230, Type.HEAVY))
    }

    @Test
    fun `aviansies are weak to thrown weapons`() {
        assertEquals(-20, RangedDefenceTypes.bonus("Aviansie", 0, Type.LIGHT))
        assertEquals(0, RangedDefenceTypes.bonus("Aviansie", 0, Type.HEAVY))
    }

    @Test
    fun `a salamander uses the average of the three`() = assertEquals((50 + 50 + 10) / 3, RangedDefenceTypes.bonus("Blue dragon", 50, Type.MIXED))

    @Test
    fun `other monsters and monsters with their own numbers keep one bonus`() {
        for (type in Type.values()) {
            assertEquals(0, RangedDefenceTypes.bonus("Goblin", 0, type))
            assertEquals(70, RangedDefenceTypes.bonus("Tormented demon", 70, type))
        }
    }
}
