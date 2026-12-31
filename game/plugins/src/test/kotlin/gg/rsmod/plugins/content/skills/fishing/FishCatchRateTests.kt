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
                Fish.LEAPING_TROUT to (32 to 192),
                Fish.LEAPING_SALMON to (16 to 96),
                Fish.LEAPING_STURGEON to (8 to 64),
            )
        osrs.forEach { (fish, rate) -> assertEquals(rate, fish.rate(), "${fish.name} low/high") }
    }

    @Test
    fun `the roll is the OSRS chart out of 256 and the better fish is rolled first`() {
        assertEquals(49, Fish.SHRIMP.chance(1))
        assertEquals(257, Fish.SHRIMP.chance(99))
        assertEquals(41, Fish.SHARK.chance(99))
        assertEquals(listOf(Fish.HERRING, Fish.SARDINE), FishingTool.FISHING_ROD_SEA.fish)
        assertEquals(listOf(Fish.SWORDFISH, Fish.TUNA), FishingTool.HARPOON_NON_SHARK.fish)
        assertEquals(Fish.LEAPING_STURGEON, FishingTool.BARBARIAN_ROD.fish.first())
        assertEquals(gg.rsmod.plugins.api.cfg.Items.FISH_OFFCUTS, FishingTool.BARBARIAN_ROD.baitId!!.first())
    }

    /** FISHING-CONTROLE-2412: the spot wiring and catch tables of the points fixed on 24-12. */
    @Test
    fun `every special spot gives its own OSRS catch`() {
        fun toolsOf(npc: Int) = FishingSpot.values().filter { npc in it.objectIds }.flatMap { it.tools }
        val npcs = gg.rsmod.plugins.api.cfg.Npcs
        assertEquals(listOf(FishingTool.KBWANJI_NET), toolsOf(npcs.FISHING_SPOT_1174), "Holy Lake = karambwanji")
        assertEquals(listOf(Fish.KARAMBWANJI, Fish.SHRIMP), FishingTool.KBWANJI_NET.fish)
        assertEquals(20, Fishing.karambwanjiAmount(99), "Wiki: 1 + level / 5")
        assertEquals(listOf(FishingTool.DARK_CRAB_POT, FishingTool.HARPOON_NON_SHARK), toolsOf(npcs.FISHING_SPOT_3804), "Wilderness east coast = dark crab; the 667 spot also says Harpoon")
        assertEquals(85, FishingTool.DARK_CRAB_POT.level)
        assertEquals(listOf(gg.rsmod.plugins.api.cfg.Items.DARK_FISHING_BAIT), FishingTool.DARK_CRAB_POT.baitId)
        assertEquals(listOf(FishingTool.OILY_FISHING_ROD), toolsOf(npcs.FISHING_SPOT_800), "lava eel")
        assertEquals(4, Fishing.LAVA_EEL_SPOTS.size)
        assertEquals(listOf(FishingTool.SWAMP_NET, FishingTool.LUMBDSWAMP_ROD), toolsOf(npcs.FISHING_SPOT_5749), "swamp caves")
        assertEquals(listOf(Fish.FROG_SPAWN, Fish.SWAMP_WEED), FishingTool.SWAMP_NET.fish)
        assertEquals(listOf(Fish.CAVE_EEL, Fish.SLIMY_EEL), FishingTool.LUMBDSWAMP_ROD.fish)
        listOf(npcs.FISHING_SPOT_1236, npcs.FISHING_SPOT_1237, npcs.FISHING_SPOT_1238).forEach {
            assertEquals(listOf(FishingTool.MORTMYRE_ROD), toolsOf(it), "Mort Myre $it = slimy eel")
        }
        assertEquals(listOf(FishingTool.SMALL_FISHING_NET), toolsOf(npcs.FISHING_SPOT_952), "Tutorial Island = shrimps")
        assertEquals(emptyList(), toolsOf(npcs.FISHING_SPOT_2859), "Braindeath is quest fishing, not karambwan")
        assertEquals(listOf(gg.rsmod.plugins.api.cfg.Items.RAW_KARAMBWANJI), FishingTool.KARAMBWAN_VESSEL.baitId)
    }

    @Test
    fun `the big net rolls nine times and bare hands need the barbarian levels`() {
        assertEquals(
            listOf(Fish.LEATHER_BOOTS, Fish.SEAWEED, Fish.LEATHER_GLOVES, Fish.MACKEREL, Fish.MACKEREL, Fish.OYSTER, Fish.CASKET, Fish.COD, Fish.BASS),
            FishingTool.BIG_FISHING_NET.fish,
        )
        assertEquals(7, FishingTool.BIG_FISHING_NET.relevantFish(16, 99, 99).size, "below 23 no cod or bass")
        assertEquals(emptyList(), FishingTool.BAREHAND.relevantFish(54, 99, 99))
        assertEquals(emptyList(), FishingTool.BAREHAND.relevantFish(99, 34, 99))
        assertEquals(listOf(Fish.BAREHAND_TUNA), FishingTool.BAREHAND.relevantFish(55, 35, 1))
        assertEquals(listOf(Fish.BAREHAND_SWORDFISH, Fish.BAREHAND_TUNA), FishingTool.BAREHAND.relevantFish(70, 50, 1))
        assertEquals(listOf(Fish.BAREHAND_SHARK), FishingTool.BAREHAND_SHARK.relevantFish(96, 76, 1))
        assertEquals(11.0, Fish.BAREHAND_SHARK.strengthXp)
    }

    @Test
    fun `fishing spots move inside their own area and never onto another spot`() {
        val rotation = FishingSpotRotation
        assertEquals(16, rotation.AREAS.size)
        rotation.AREAS.forEach { (name, tiles) -> assertEquals(true, tiles.size >= 2, "$name has room to move") }
        val draynor = rotation.AREAS.getValue("DRAYNOR")
        assertEquals(draynor[1], rotation.next(draynor[0]) { false })
        assertEquals(null, rotation.next(draynor[0]) { true }, "the other tile is taken")
        assertEquals(null, rotation.next(gg.rsmod.game.model.Tile(3222, 3222, 0)) { false }, "a spot outside every area stays")
        repeat(200) { assertEquals(true, rotation.delay() in 250..530) }
    }
}
