package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OgreCoffinsTests {
    @Test
    fun `the loot adds up to the shares of the OSRS Wiki`() {
        assertEquals(128 - 35, OgreCoffins.BONES.sumOf { it.second })
        assertEquals(12_800 * 76 / 100, OgreCoffins.OTHER.sumOf { it.weight })
        assertEquals(1920, OgreCoffins.OTHER.first { it.item == Items.COINS_995 }.weight)
        assertEquals(125, OgreCoffins.OTHER.first { it.item == Items.GRIMY_LANTADYME }.weight)
    }

    @Test
    fun `a lockpick raises the chance from half to three quarters at level 99`() {
        assertEquals(128, (0..255).count { OgreCoffins.picks(99, lockpick = false, roll = it) }, "by hand")
        assertEquals(192, (0..255).count { OgreCoffins.picks(99, lockpick = true, roll = it) }, "with a lockpick")
        assertTrue(OgreCoffins.picks(20, lockpick = false, roll = 0))
        assertFalse(OgreCoffins.picks(20, lockpick = false, roll = 40))
    }
}
