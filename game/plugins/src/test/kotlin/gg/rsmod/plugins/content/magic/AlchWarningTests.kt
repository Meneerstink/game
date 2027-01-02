package gg.rsmod.plugins.content.magic

import gg.rsmod.plugins.content.magic.alchemy.Alchemy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AlchWarningTests {
    /** SPELER-20270102-23: the question names what the spell pays, not only the Grand Exchange price. */
    @Test
    fun `the alch question says what it pays`() {
        assertEquals("Alch Abyssal whip for 72,000 gp? (GE price 1,500,000 gp)", Alchemy.warning("Abyssal whip", 72_000, 1_500_000))
    }

    /** SPELER-20270102-50: a teleport whose animation is silent makes the teleport sounds; the spells have their own cast sound. */
    @Test
    fun `every item teleport is heard`() {
        val throughAnimation = setOf(TeleportType.SPIRIT_TREE, TeleportType.TRINKET_SPIRIT_TREE, TeleportType.JUJU_SPIRIT, TeleportType.BROOMSTICK)
        val spells = setOf(TeleportType.ANCIENT, TeleportType.LUNAR)
        TeleportType.values().filter { it !in throughAnimation && it !in spells && it != TeleportType.LEVER }.forEach { assertNotNull(it.startSound, "$it") }
        spells.forEach { assertNull(it.startSound, "$it") }
    }
}
