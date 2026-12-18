package gg.rsmod.plugins.content.skills.prayer

import gg.rsmod.plugins.content.skills.prayer.burying.BoneData
import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712 (systeemkaart SKILLS): monkey bone burying xp = friendscape PrayerTable.kt (OSRS Wiki). */
class MonkeyBonesXpTests {
    @Test
    fun `monkey bones give the OSRS xp per type`() {
        val osrs = mapOf(3179 to 16.0, 3180 to 18.0, 3181 to 18.0, 3182 to 20.0, 3183 to 5.0, 3185 to 5.0, 3186 to 5.0)
        for ((id, xp) in osrs) {
            assertEquals(xp, BoneData.values().first { it.bone == id }.experience, "bone $id")
        }
    }
}
