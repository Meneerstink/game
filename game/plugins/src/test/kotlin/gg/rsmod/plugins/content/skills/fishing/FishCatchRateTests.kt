package gg.rsmod.plugins.content.skills.fishing

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONORS-HERCONTROLE-ALLES-1712 (systeemkaart SKILLS): catch chances (low/high out of 256) = OSRS Wiki "Skilling success chart"
 * and friendscape FishingTable.kt. Tuna was 4/48 (the swordfish values), karambwanji 100/256.
 */
class FishCatchRateTests {
    private fun Fish.rate(): Pair<Int, Int> {
        fun field(name: String) = Fish::class.java.getDeclaredField(name).apply { isAccessible = true }.getInt(this)
        return field("minChance") to field("maxChance")
    }

    @Test
    fun `catch chances match the OSRS success charts`() {
        val osrs =
            mapOf(
                Fish.SHRIMP to (48 to 256),
                Fish.ANCHOVIES to (24 to 128),
                Fish.SARDINE to (32 to 192),
                Fish.HERRING to (24 to 128),
                Fish.TROUT to (32 to 192),
                Fish.SALMON to (16 to 96),
                Fish.PIKE to (16 to 96),
                Fish.LOBSTER to (6 to 95),
                Fish.TUNA to (8 to 64),
                Fish.SWORDFISH to (4 to 48),
                Fish.MACKEREL to (5 to 65),
                Fish.COD to (4 to 55),
                Fish.BASS to (3 to 40),
                Fish.SHARK to (3 to 40),
                Fish.MONKFISH to (48 to 90),
                Fish.SLIMY_EEL to (10 to 80),
                Fish.CAVE_EEL to (10 to 80),
                Fish.LAVA_EEL to (16 to 96),
                Fish.KARAMBWANJI to (100 to 250),
            )
        osrs.forEach { (fish, rate) -> assertEquals(rate, fish.rate(), "${fish.name} low/high") }
    }
}
