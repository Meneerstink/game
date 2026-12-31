package gg.rsmod.plugins.content.skills.prayer.burying

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.api.ext.message

enum class BoneData(
    val bone: Int,
    val experience: Double,
    /** Base Prayer level needed to use the bone (OSRS: only superior dragon bones, 70, no boosts). */
    val level: Int = 1,
) {
    BONES(bone = Items.BONES, experience = 4.5),
    BONES_2530(bone = Items.BONES_2530, experience = 4.5),
    BONES_3187(bone = Items.BONES_3187, experience = 4.5),
    BONES_14693(bone = Items.BONES_14693, experience = 4.5),
    WOLF_BONES(bone = Items.WOLF_BONES, experience = 4.5),
    BURNT_BONES(bone = Items.BURNT_BONES, experience = 4.5),
    // OSRS Wiki Monkey bones / friendscape PrayerTable.kt: 3179 small ninja 16, 3180 medium ninja 18, 3181 gorilla 18,
    // 3182 bearded gorilla 20, 3183/3185/3186 monkey and zombie monkeys 5.
    MONKEY_BONES(bone = Items.MONKEY_BONES, experience = 16.0),
    MONKEY_BONES_2(bone = Items.MONKEY_BONES_3180, experience = 18.0),
    MONKEY_BONES_3(bone = Items.MONKEY_BONES_3181, experience = 18.0),
    MONKEY_BONES_4(bone = Items.MONKEY_BONES_3182, experience = 20.0),
    MONKEY_BONES_5(bone = Items.MONKEY_BONES_3183, experience = 5.0),
    MONKEY_BONES_6(bone = Items.MONKEY_BONES_3185, experience = 5.0),
    MONKEY_BONES_7(bone = Items.MONKEY_BONES_3186, experience = 5.0),
    BAT_BONES(bone = Items.BAT_BONES, experience = 5.3),
    BIG_BONES(bone = Items.BIG_BONES, experience = 15.0),
    // OSRS Wiki Long bone / Curved bone: burying only; Barlak's Construction trade is separate.
    LONG_BONE(bone = Items.LONG_BONE, experience = 15.1),
    CURVED_BONE(bone = Items.CURVED_BONE, experience = 15.1),
    JOGRE_BONES(bone = Items.JOGRE_BONES, experience = 15.0),
    // RuneScape Wiki 2011 Burnt jogre bones: "Burying burnt jogre bones gives 16xp in Prayer".
    BURNT_JOGRE_BONES(bone = Items.BURNT_JOGRE_BONES, experience = 16.0),
    ZOGRE_BONES(bone = Items.ZOGRE_BONES, experience = 22.5),
    SHAIKAHAN_BONES(bone = Items.SHAIKAHAN_BONES, experience = 25.0),
    BABY_DRAGON_BONES(bone = Items.BABYDRAGON_BONES, experience = 30.0),
    WYVERN_BONES(bone = Items.WYVERN_BONES, experience = 72.0),
    DRAGON_BONES(bone = Items.DRAGON_BONES, experience = 72.0),
    // LAVA-DRAAK-DROPS 24-11: OSRS Wiki Lava dragon bones - 85 Prayer XP when buried.
    LAVA_DRAGON_BONES(bone = Items.LAVA_DRAGON_BONES_OSRS_11943, experience = 85.0),
    // OSRS Wiki: Prayer XP when buried 50 / 80 / 110.
    WYRM_BONES(bone = KourendItems.WYRM_BONES, experience = 50.0),
    DRAKE_BONES(bone = KourendItems.DRAKE_BONES, experience = 80.0),
    HYDRA_BONES(bone = KourendItems.HYDRA_BONES, experience = 110.0),
    FAYRG(bone = Items.FAYRG_BONES, experience = 84.0),
    RAURG_BONES(bone = Items.RAURG_BONES, experience = 96.0),
    DAGANNOTH(bone = Items.DAGANNOTH_BONES, experience = 125.0),
    OURG_BONES(bone = Items.OURG_BONES, experience = 140.0),
    OURG_BONES_14793(bone = Items.OURG_BONES_14793, experience = 140.0),
    FROST_DRAGON_BONES(bone = Items.FROST_DRAGON_BONES, experience = 180.0),
    // OSRS Wiki Superior dragon bones (Vorkath): 150 Prayer XP, 70 Prayer to use them.
    SUPERIOR_DRAGON_BONES(bone = Items.SUPERIOR_DRAGON_BONES, experience = 150.0, level = 70),
    ANCIENT_BONES(bone = Items.ANCIENT_BONES, experience = 200.00),
    ;

    companion object {
        val values = enumValues<BoneData>()
        val boneDefinitions = values.associateBy { it.bone }

        /** False (with the message) when [player]'s base Prayer level is too low to use [bone]. */
        fun canUse(
            player: Player,
            bone: Int,
            verb: String,
        ): Boolean {
            val level = boneDefinitions[bone]?.level ?: 1
            if (player.skills.getMaxLevel(Skills.PRAYER) >= level) return true
            player.message("You need a Prayer level of $level to $verb these bones.")
            return false
        }
    }
}
