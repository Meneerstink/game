package gg.rsmod.plugins.content.daily

import gg.rsmod.plugins.content.areas.wilderness.WildernessHotspot
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyObjectiveHotspotTests {
    @Test
    fun `the hotspot objective names the hotspot of this moment and not the one of the boot`() {
        val before = WildernessHotspot.current
        try {
            for (name in listOf("first", "second")) {
                WildernessHotspot.current = WildernessHotspot.Zone(1, 10, name)
                assertTrue(DailyObjectives.OBJECTIVES.single { it.id == 2 }.label.endsWith("($name)"))
            }
        } finally {
            WildernessHotspot.current = before
        }
    }
}
