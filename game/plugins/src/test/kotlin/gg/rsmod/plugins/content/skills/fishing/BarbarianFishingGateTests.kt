package gg.rsmod.plugins.content.skills.fishing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * HERC-BARBARIAN-OTTO-1812: the leaping-fish spot used to let everyone fish (inverted check without return). Donor Void-634
 * content/quest/miniquest/barbarian_training/BarbarianFishing.kt: Otto's rod lesson first, then Fishing 48, Strength 15, Agility 15.
 */
class BarbarianFishingGateTests {
    @Test
    fun `leaping fish need 48 fishing 15 strength 15 agility`() {
        assertEquals("Fishing" to 48, Fishing.barbarianLevelMissing(47, 99, 99))
        assertEquals("Strength" to 15, Fishing.barbarianLevelMissing(48, 14, 99))
        assertEquals("Agility" to 15, Fishing.barbarianLevelMissing(48, 15, 14))
        assertNull(Fishing.barbarianLevelMissing(48, 15, 15))
    }

    @Test
    fun `not started message is the donor text`() {
        assertEquals("You must begin the relevant section of Otto Godblessed's barbarian training.", Fishing.BARBARIAN_NOT_STARTED)
    }

    @Test
    fun `leaping fish levels match the donor table`() {
        assertEquals(48, Fish.LEAPING_TROUT.level)
        assertEquals(15, Fish.LEAPING_TROUT.strengthLevel)
        assertEquals(58, Fish.LEAPING_SALMON.level)
        assertEquals(30, Fish.LEAPING_SALMON.strengthLevel)
        assertEquals(70, Fish.LEAPING_STURGEON.level)
        assertEquals(45, Fish.LEAPING_STURGEON.strengthLevel)
    }
}
