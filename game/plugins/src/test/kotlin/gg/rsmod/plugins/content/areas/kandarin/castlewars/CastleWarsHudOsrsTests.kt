package gg.rsmod.plugins.content.areas.kandarin.castlewars

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * INTERFACES-OSRS-GROOTTE/12-13: the texts of the ported OSRS Castle Wars overlays 58/59 are the ones
 * [clientscript,castlewars_overlay_saradomin] 887 / _zamorak 888 write, on the components those scripts get.
 */
class CastleWarsHudOsrsTests {
    @Test fun `saradomin overlay texts on the 887 components`() {
        val t = CastleWarsHudOsrs.texts(CastleWarsTeam.SARADOMIN, 100, 3, FlagStatus.SAFE, FlagStatus.TAKEN, 2, 1, 17)
        assertEquals(
            mapOf(
                5 to "Health 100%", 7 to "Locked", 9 to "Collapsed", 11 to "Collapsed", 13 to "Operational", 15 to "3/10 Barricades",
                23 to "Safe", 25 to "<col=ff0000>Taken</col>", 28 to "2 = Saradomin", 27 to "Zamorak = 1", 18 to "17 Min",
            ),
            t,
        )
    }

    @Test fun `zamorak overlay uses the 888 components`() {
        val t = CastleWarsHudOsrs.texts(CastleWarsTeam.ZAMORAK, 0, 0, FlagStatus.DROPPED, FlagStatus.SAFE, 0, 4, 1)
        assertEquals("<col=ff0000>Health 0%</col>", t[5])
        assertEquals("<col=ffff00>Dropped</col>", t[22])
        assertEquals("Safe", t[24])
        assertEquals("0 = Saradomin", t[27])
        assertEquals("Zamorak = 4", t[26])
        assertEquals("1 Min", t[28])
        assertEquals("0/10 Barricades", t[15])
        assertEquals(11, t.size)
    }

    @Test fun `overlay groups per team`() {
        assertEquals(58, CastleWarsHudOsrs.osrsGroup(CastleWarsTeam.SARADOMIN))
        assertEquals(59, CastleWarsHudOsrs.osrsGroup(CastleWarsTeam.ZAMORAK))
    }
}
