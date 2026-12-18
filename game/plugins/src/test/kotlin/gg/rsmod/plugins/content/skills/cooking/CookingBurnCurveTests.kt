package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.plugins.api.cfg.Objs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONORS-HERCONTROLE-ALLES-1712 (systeemkaart SKILLS): burn curves (low/high out of 256) = friendscape or-cache Cooking.kt
 * (OSRS Wiki burn charts). We had the range curve for fires too on cod/monkfish/shark/turtle/manta, no gauntlets of cooking
 * curve, bread at 11/492 and no lava eel.
 */
class CookingBurnCurveTests {
    private val otherRange = Objs.RANGE

    @Test
    fun `fire uses the base curve and a range its own curve`() {
        assertEquals(83 to 422, CookingAction.burnCurve(CookingData.COD, true, 0, false))
        assertEquals(88 to 432, CookingAction.burnCurve(CookingData.COD, false, otherRange, false))
        assertEquals(1 to 202, CookingAction.burnCurve(CookingData.SHARK, true, 0, false))
        assertEquals(1 to 232, CookingAction.burnCurve(CookingData.SHARK, false, otherRange, false))
        assertEquals(1 to 222, CookingAction.burnCurve(CookingData.MANTA_RAY, false, otherRange, false))
        assertEquals(1 to 222, CookingAction.burnCurve(CookingData.SEA_TURTLE, false, otherRange, false))
        assertEquals(11 to 275, CookingAction.burnCurve(CookingData.MONKFISH, true, 0, false))
        assertEquals(30 to 310, CookingAction.burnCurve(CookingData.SWORDFISH, false, otherRange, false))
    }

    @Test
    fun `gauntlets of cooking use the OSRS gauntlet curve`() {
        assertEquals(55 to 368, CookingAction.burnCurve(CookingData.LOBSTER, true, 0, true))
        assertEquals(30 to 310, CookingAction.burnCurve(CookingData.SWORDFISH, true, 0, true))
        assertEquals(24 to 290, CookingAction.burnCurve(CookingData.MONKFISH, false, otherRange, true))
        assertEquals(15 to 270, CookingAction.burnCurve(CookingData.SHARK, false, otherRange, true))
        // No gauntlet curve: the normal one.
        assertEquals(68 to 392, CookingAction.burnCurve(CookingData.SALMON, true, 0, true))
    }

    @Test
    fun `Lumbridge range helps only foods below level 30`() {
        assertEquals(128 + 10 to 512 + 10, CookingAction.burnCurve(CookingData.SHRIMPS, false, Objs.COOKING_RANGE, false))
        assertEquals(38 to 332, CookingAction.burnCurve(CookingData.LOBSTER, false, Objs.COOKING_RANGE, false))
    }

    @Test
    fun `bread and lava eel match OSRS`() {
        assertEquals(118 to 492, CookingData.BREAD.lowChance to CookingData.BREAD.highChance)
        val eel = CookingData.cookingDefinitions.getValue(CookingData.LAVA_EEL.raw)
        assertEquals(53, eel.levelRequirement)
        assertEquals(30.0, eel.experience)
        // Never burns: the roll is out of 256.
        assertEquals(true, gg.rsmod.plugins.api.ext.interpolate(eel.lowChance, eel.highChance, 53) >= 256)
    }
}
