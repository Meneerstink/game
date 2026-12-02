package gg.rsmod.plugins.content.areas.godwars

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * BOSSES-BARROWS-GWD 15 (nachtrun 02-12). OSRS Wiki God Wars Dungeon / Protective items: a follower of a god doesn't attack a player who
 * wears an item of that god (books, symbols, godswords, the god's weapons); potions named after a god (Saradomin brew, Zamorak brew) and
 * the Armadyl pendant are not protective items; the Ancient mace is a Bandos item, not a Zarosian one.
 */
class GodWarsProtectionTests {
    private fun gods(name: String): Set<GodWars.God> = GodWars.God.values().filter { it.protects(name.lowercase()) }.toSet()

    @Test fun `each god's own items protect from its followers`() {
        assertEquals(setOf(GodWars.God.BANDOS), gods("Bandos godsword"))
        assertEquals(setOf(GodWars.God.BANDOS), gods("Bandos chestplate"))
        assertEquals(setOf(GodWars.God.BANDOS), gods("Book of war"))
        assertEquals(setOf(GodWars.God.ARMADYL), gods("Armadyl crossbow"))
        assertEquals(setOf(GodWars.God.ARMADYL), gods("Book of law"))
        assertEquals(setOf(GodWars.God.SARADOMIN), gods("Saradomin sword"))
        assertEquals(setOf(GodWars.God.SARADOMIN), gods("Holy book"))
        assertEquals(setOf(GodWars.God.SARADOMIN), gods("Holy symbol"))
        assertEquals(setOf(GodWars.God.ZAMORAK), gods("Zamorakian spear"))
        assertEquals(setOf(GodWars.God.ZAMORAK), gods("Unholy book"))
        assertEquals(setOf(GodWars.God.ZAMORAK), gods("Unholy symbol"))
    }

    @Test fun `god-named potions, the armadyl pendant and ordinary items protect from nobody`() {
        assertEquals(emptySet(), gods("Saradomin brew(4)"))
        assertEquals(emptySet(), gods("Zamorak brew(3)"))
        assertEquals(emptySet(), gods("Armadyl pendant"))
        assertEquals(emptySet(), gods("Abyssal whip"))
        assertEquals(emptySet(), gods("Dragon boots"))
    }

    @Test fun `the ancient mace is bandos, not zaros`() {
        assertEquals(setOf(GodWars.God.BANDOS), gods("Ancient mace"))
    }
}
