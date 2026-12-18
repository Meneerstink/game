package gg.rsmod.plugins.content.items.armor

import kotlin.test.Test
import kotlin.test.assertEquals

/** HERC-DRAGONSQ-XP-1812: Zenyte-NR + 2009scape-530 (= OSRS Wiki): 60 Smithing, 75 xp for joining the halves. */
class DragonSqShieldTests {
    @Test
    fun `joining the halves needs 60 smithing and gives 75 xp`() {
        assertEquals(60, DragonSqShield.SMITHING_LEVEL)
        assertEquals(75.0, DragonSqShield.SMITHING_XP)
    }
}
