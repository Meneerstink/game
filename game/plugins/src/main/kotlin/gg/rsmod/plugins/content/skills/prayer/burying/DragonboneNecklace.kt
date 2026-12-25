package gg.rsmod.plugins.content.skills.prayer.burying

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment

/**
 * DONOR-2312-BAZEN-KLEIN: Vorkath's dragonbone necklace. OSRS Wiki: "When worn, it will restore Prayer points as bones are buried";
 * the points per bone are the Wiki's list. Bones the list does not name (ancient bones, long/curved bone) restore nothing.
 */
object DragonboneNecklace {
    private val POINTS: Map<BoneData, Int> =
        mapOf(
            1 to
                listOf(
                    BoneData.BONES, BoneData.BONES_2530, BoneData.BONES_3187, BoneData.BONES_14693, BoneData.WOLF_BONES, BoneData.BURNT_BONES,
                    BoneData.MONKEY_BONES_2, BoneData.MONKEY_BONES_3, BoneData.MONKEY_BONES_4, BoneData.MONKEY_BONES_5,
                    BoneData.MONKEY_BONES_6, BoneData.MONKEY_BONES_7, BoneData.BAT_BONES,
                ),
            // MONKEY_BONES (3179) are the small ninja monkey's.
            2 to listOf(BoneData.BIG_BONES, BoneData.JOGRE_BONES, BoneData.ZOGRE_BONES, BoneData.SHAIKAHAN_BONES, BoneData.MONKEY_BONES),
            3 to listOf(BoneData.BABY_DRAGON_BONES),
            4 to
                listOf(
                    BoneData.DRAGON_BONES, BoneData.FROST_DRAGON_BONES, BoneData.WYVERN_BONES, BoneData.DAGANNOTH, BoneData.FAYRG,
                    BoneData.RAURG_BONES, BoneData.LAVA_DRAGON_BONES,
                ),
            5 to listOf(BoneData.SUPERIOR_DRAGON_BONES, BoneData.OURG_BONES, BoneData.OURG_BONES_14793),
        ).flatMap { (points, bones) -> bones.map { it to points } }.toMap()

    fun points(bone: Int): Int = BoneData.boneDefinitions[bone]?.let(POINTS::get) ?: 0

    fun onBury(
        player: Player,
        bone: Int,
    ) {
        val worn = player.getEquipment(EquipmentType.AMULET)?.id
        if (worn != Items.DRAGONBONE_NECKLACE && worn != Bonecrusher.NECKLACE) return
        val points = points(bone)
        if (points > 0) player.skills.alterCurrentLevel(Skills.PRAYER, points)
    }
}
