package gg.rsmod.plugins.content.skills.crafting.gems

import gg.rsmod.plugins.api.cfg.Items

enum class GemData(
    val uncut: Int,
    val cut: Int,
    val experience: Double,
    val levelRequirement: Int,
    val animation: Int,
    val lowChance: Int = -1,
    val highChance: Int = -1,
) {
    OPAL(
        uncut = Items.UNCUT_OPAL,
        cut = Items.OPAL,
        experience = 15.0,
        levelRequirement = 1,
        animation = 886,
        lowChance = 128,
        highChance = 250,
    ),
    JADE(
        uncut = Items.UNCUT_JADE,
        cut = Items.JADE,
        experience = 20.0,
        levelRequirement = 13,
        animation = 886,
        lowChance = 100,
        highChance = 245,
    ),
    TOPAZ(
        uncut = Items.UNCUT_RED_TOPAZ,
        cut = Items.RED_TOPAZ,
        experience = 25.0,
        levelRequirement = 16,
        animation = 887,
        lowChance = 90,
        highChance = 240,
    ),
    SAPPHIRE(
        uncut = Items.UNCUT_SAPPHIRE,
        cut = Items.SAPPHIRE,
        experience = 50.0,
        levelRequirement = 20,
        animation = 888,
    ),
    EMERALD(
        uncut = Items.UNCUT_EMERALD,
        cut = Items.EMERALD,
        experience = 67.5,
        levelRequirement = 27,
        animation = 889,
    ),
    RUBY(uncut = Items.UNCUT_RUBY, cut = Items.RUBY, experience = 85.0, levelRequirement = 34, animation = 887),
    DIAMOND(
        uncut = Items.UNCUT_DIAMOND,
        cut = Items.DIAMOND,
        experience = 107.5,
        levelRequirement = 43,
        animation = 890,
    ),
    DRAGONSTONE(
        uncut = Items.UNCUT_DRAGONSTONE,
        cut = Items.DRAGONSTONE,
        experience = 137.5,
        levelRequirement = 55,
        animation = 885,
    ),
    ONYX(uncut = Items.UNCUT_ONYX, cut = Items.ONYX, experience = 167.5, levelRequirement = 67, animation = 2717),
    // DONORS-HERCONTROLE-ALLES-1712 (crafting): uncut zenyte had no cutting route. Donor Friendscape Crafting.kt dbrow
    // crafting_cut_zenyte (level 89, xp 2000/10 = 200) + Zenyte CraftingDefinitions.GemCuttingData.ZENYTE (89, 200). OSRS seq 7185
    // (human_zenytecutting) is not in this cache: the onyx cut (2717, the same chisel motion) stands in.
    ZENYTE(uncut = Items.UNCUT_ZENYTE, cut = Items.ZENYTE, experience = 50.0, /* OSRS Wiki "Zenyte" */ levelRequirement = 89, animation = 2717),
    ;

    companion object {
        val values = enumValues<GemData>()
        val gemDefinitions = values.associateBy { it.uncut }
    }
}

/**
 * DONORS-HERCONTROLE-ALLES-1712 (crafting): a zenyte shard used on an uncut onyx (chisel in the backpack) makes an uncut zenyte,
 * 15 Crafting xp, after an "are you sure" - taken over from Zenyte UncutZenyteCreationAction (items 19529 + 6573 -> 19496; here
 * the imported OSRS ids in Items.kt). No level requirement (OSRS Wiki Zenyte shard: none; the 89 is for cutting).
 */
object ZenyteInfusion {
    const val SHARD = Items.ZENYTE_SHARD
    const val ONYX = Items.UNCUT_ONYX
    const val RESULT = Items.UNCUT_ZENYTE
    const val EXPERIENCE = 15.0
    const val NO_CHISEL = "You need a chisel to for the infusion process."
    const val QUESTION = "Are you sure you want to infuse the Onyx with the contents of the Zenyte shard to create an Uncut zenyte?"
    const val DETAIL = "This can not be reversed."
    const val DONE = "You successfully infuse the Onyx and Zenyte shard to create an Uncut zenyte."
}
