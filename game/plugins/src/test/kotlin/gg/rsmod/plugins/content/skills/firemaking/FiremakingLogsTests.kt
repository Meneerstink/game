package gg.rsmod.plugins.content.skills.firemaking

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712 (systeemkaart SKILLS): log levels/xp = friendscape or-cache Firemaking.kt (OSRS). */
class FiremakingLogsTests {
    @Test
    fun `log levels and xp match OSRS`() {
        val osrs =
            mapOf(
                Items.LOGS to (1 to 40.0),
                Items.OAK_LOGS to (15 to 60.0),
                Items.WILLOW_LOGS to (30 to 90.0),
                Items.TEAK_LOGS to (35 to 105.0),
                Items.ARCTIC_PINE_LOGS to (42 to 125.0),
                Items.MAPLE_LOGS to (45 to 135.0),
                Items.MAHOGANY_LOGS to (50 to 157.5),
                Items.YEW_LOGS to (60 to 202.5),
                Items.BLISTERWOOD_LOGS to (62 to 96.0),
                Items.MAGIC_LOGS to (75 to 303.8),
            )
        for ((log, expected) in osrs) {
            val data = FiremakingData.firemakingDefinitions.getValue(log)
            assertEquals(expected, data.levelRequired to data.experience, data.name)
        }
    }
}
