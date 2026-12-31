package gg.rsmod.plugins.content.combat.formula

import kotlin.test.Test
import kotlin.test.assertEquals

/** OSRS Wiki "Flat armour" and the numbers of its DPS calculator (monsters.json, 31-12-2026). */
class FlatArmourTests {
    @Test
    fun `a hit loses the armour and gains a negative one, never below zero`() {
        assertEquals(6, FlatArmour.afterArmour(10, 4)) // the wiki's own example
        assertEquals(0, FlatArmour.afterArmour(1, 2))
        assertEquals(2, FlatArmour.afterArmour(0, -2)) // a landed zero still gains the negative armour
    }

    @Test
    fun `the monsters have the armour of the wiki calculator`() {
        assertEquals(-2, FlatArmour.of("Gargoyle")); assertEquals(-3, FlatArmour.of("Loar Shade")); assertEquals(-2, FlatArmour.of("Lizardman brute"))
        assertEquals(1, FlatArmour.of("Wyrm")); assertEquals(2, FlatArmour.of("Drake")); assertEquals(4, FlatArmour.of("Runite Golem")); assertEquals(7, FlatArmour.of("Elite Black Knight"))
        assertEquals(0, FlatArmour.of("Goblin")); assertEquals(0, FlatArmour.of("Marble gargoyle"))
    }
}
