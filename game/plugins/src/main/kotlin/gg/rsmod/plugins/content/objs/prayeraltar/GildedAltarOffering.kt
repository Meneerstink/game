package gg.rsmod.plugins.content.objs.prayeraltar

import gg.rsmod.plugins.content.skills.prayer.burying.BoneData

/**
 * Gilded altar (POH) bone offering. Sourced from Novite's rev-667
 * `player/actions/prayer/AltarAction.java`: `bone.getExperience() * 3` - three times the same
 * bone's normal bury XP (see [BoneData], already used by this project's bone-burying feature).
 * Object id 13199 is cross-verified: Novite hardcodes it and this target's own generated
 * `Objs.ALTAR_13199` resolves to the same numeric id, a same-revision match rather than a guess.
 */
object GildedAltarOffering {
    /**
     * GILDED-ALTAR-XP (nachtrun 27-11): 13199 is the gilded altar's "both incense burners lit" loc (PohFurnitureUse: three locs per
     * altar - none, one, both lit), so OSRS Wiki "Chapel": gilded 250% + 2 x 50% = 350% (Novite's x3 was the 2006 value).
     */
    const val XP_MULTIPLIER = 3.5

    /** Prayer XP granted for offering [bone], or null if [bone] is not a bone this altar accepts. */
    fun xpFor(bone: Int): Double? = BoneData.boneDefinitions[bone]?.let { it.experience * XP_MULTIPLIER }
}

/**
 * CHAOS-ALTAR-BONES (census 28-11: bones on the Chaos Temple altar 411 at 2947,3820 in the level-38 Wilderness answered 'Nothing
 * interesting happens'). OSRS Wiki "Chaos Temple (Wilderness)": offering bones gives 350% of the bury experience, like a gilded altar
 * with both burners lit, and each offering has a 50% chance not to use the bone ("The Dark Lord spares your sacrifice but still
 * rewards you for your efforts.").
 */
object ChaosAltarOffering {
    const val XP_MULTIPLIER = 3.5
    const val SAVE_CHANCE = 0.5

    fun xpFor(bone: Int): Double? = BoneData.boneDefinitions[bone]?.let { it.experience * XP_MULTIPLIER }
}
