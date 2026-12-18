package gg.rsmod.plugins.content.skills

import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.skills.fishing.Fish
import gg.rsmod.plugins.content.skills.fletching.stringing.BowItem
import gg.rsmod.plugins.content.skills.fletching.tippedbolts.TippedBoltData
import gg.rsmod.plugins.content.skills.fletching.whittling.WhittleItem
import gg.rsmod.plugins.content.skills.herblore.mixing.PotionData
import gg.rsmod.plugins.content.skills.prayer.burying.BoneData
import gg.rsmod.plugins.content.skills.runecrafting.CombinationRune
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * XP-BULKDATA-1812: every skill data table next to the OSRS Wiki recipe bucket
 * (reference/osrs-wiki-recipe-20261210.json via work/claude-scripts/probes/xp_diff.py --data). These are the rows that differed;
 * the rest of the 381 matched already. Bucket values per piece (bolts are listed per 10 on the Wiki).
 */
class XpWikiBulkTests {
    @Test
    fun `fletching rows match the wiki`() {
        assertEquals(4.7, TippedBoltData.SAPPHIRE.experience, "Sapphire bolts 47 per 10")
        assertEquals(6.4, WhittleItem.OGRE_ARROW_SHAFT.experience, "Ogre arrow shaft 6.4 per achey log")
        assertEquals(33.2, BowItem.WILLOW_SHORTBOW.experience, "Willow shortbow stringing")
        assertEquals(58.2, BowItem.MAPLE_LONGBOW.experience, "Maple longbow stringing")
    }

    @Test
    fun `herblore cooking fishing prayer runecraft rows match the wiki`() {
        assertEquals(8.0, PotionData.ATTACK_MIX.experience, "Attack mix (2)")
        assertEquals(280.0, CookingData.CURRY.experience, "Curry xp")
        assertEquals(60, CookingData.CURRY.levelRequirement, "Curry level")
        assertEquals(80.0, Fish.LEAPING_STURGEON.xp, "Leaping sturgeon fishing xp")
        assertEquals(22.5, BoneData.ZOGRE_BONES.experience, "Zogre bones bury")
        assertEquals(72.0, BoneData.WYVERN_BONES.experience, "Wyvern bones bury")
        assertEquals(9.3, CombinationRune.STEAM_WATER.xp, "Steam rune at the water altar")
        assertEquals(10.0, CombinationRune.STEAM_FIRE.xp, "Steam rune at the fire altar")
    }
}
