package gg.rsmod.plugins.content.skills.hunter

import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712: ferret catch chance = OSRS dbrow hunter_ferret (friendscape HunterTrapTables.kt:117), was our own 40/270. */
class FerretCatchRateTests {
    @Test
    fun `ferret catch chance is the OSRS dbrow 70 to 310`() {
        val ferret = HunterCreatures.ALL.single { it.name == "Ferret" }
        assertEquals(70 to 310, ferret.low to ferret.high)
    }
}
