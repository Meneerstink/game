package gg.rsmod.plugins.content.objs.prayeraltar

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.areas.wilderness.DemonicRuins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** OSRS Wiki "Prayer", "Edgeville Monastery", "Altar of nature" and "Demonic Ruins" (31-12-2026). */
class PrayerPlacesWikiTests {
    @Test
    fun `the monastery and the nature altar give two points above the maximum, other altars none`() {
        assertEquals(2, PrayerAltars.bonus(2640, Tile(3051, 3498, 1)))
        assertEquals(2, PrayerAltars.bonus(PrayerAltars.ALTAR_OF_NATURE, Tile(3441, 9740, 1)))
        assertEquals(0, PrayerAltars.bonus(2640, Tile(3254, 3486, 0)))
    }

    @Test
    fun `the demonic ruins restore every fifth tick inside the area of the wiki`() {
        assertEquals(DemonicRuins.REGION, Tile(3289, 3885, 0).regionId)
        assertTrue(DemonicRuins.contains(Tile(3272, 3872, 0)) && DemonicRuins.contains(Tile(3303, 3895, 0)))
        assertFalse(DemonicRuins.contains(Tile(3304, 3895, 0)) || DemonicRuins.contains(Tile(3289, 3885, 1)))
        var inside = 0
        repeat(10) { inside = DemonicRuins.next(Tile(3289, 3885, 0), inside) }
        assertEquals(10, inside)
        assertEquals(0, DemonicRuins.next(Tile(3264, 3885, 0), inside))
    }
}
