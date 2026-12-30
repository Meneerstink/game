package gg.rsmod.plugins.content.items.osrs

import kotlin.test.Test
import kotlin.test.assertEquals

class SunlightSpearTests {
    @Test
    fun `Sol Slam adds 3 percent per prayer bonus in whole numbers`() {
        assertEquals(107, SunlightSpear.maxHit(50, 38))
        assertEquals(123, SunlightSpear.maxHit(60, 35))
        assertEquals(50, SunlightSpear.maxHit(50, 0))
        assertEquals(50, SunlightSpear.maxHit(50, -4))
    }
}
