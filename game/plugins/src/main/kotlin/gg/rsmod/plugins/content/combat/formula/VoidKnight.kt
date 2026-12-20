package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped

/**
 * Void Knight set detection shared by the three combat formulas (OSRS Wiki "Void Knight equipment"):
 * one style helmet plus top, robe and gloves. Elite bonuses (ranged damage 12.5 %, magic damage +5 %)
 * need the elite top and elite robe. Elite pieces also count for the normal set effect. A Trouver-locked "(l)" piece counts as
 * the piece itself (K01 2026-10-25).
 */
object VoidKnight {
    val MELEE_HELMS = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_MELEE_HELM, Items.VOID_MELEE_HELM_11676, Items.VOID_MELEE_HELM_L)
    val RANGER_HELMS = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_RANGER_HELM, Items.VOID_RANGER_HELM_11675, Items.VOID_RANGER_HELM_L)
    val MAGE_HELMS = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_MAGE_HELM, Items.VOID_MAGE_HELM_11674, Items.VOID_MAGE_HELM_L)

    private val ELITE_TOPS =
        gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_KNIGHT_TOP_19787, Items.ELITE_VOID_KNIGHT_TOP_19789, Items.ELITE_VOID_KNIGHT_TORSO, Items.ELITE_VOID_TOP_L)
    private val ELITE_ROBES =
        gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.ELITE_VOID_KNIGHT_ROBE, Items.ELITE_VOID_KNIGHT_ROBE_19788, Items.ELITE_VOID_KNIGHT_ROBE_19790, Items.ELITE_VOID_KNIGHT_LEGS, Items.ELITE_VOID_ROBE_L)
    private val TOPS = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_KNIGHT_TOP, Items.VOID_KNIGHT_TOP_10611, Items.VOID_KNIGHT_TOP_L) + ELITE_TOPS
    // OSRS-ONTBREKEND-2012/11: the void (or) pieces count as the piece itself (OSRS Wiki: purely cosmetic).
    private val GLOVES = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_KNIGHT_GLOVES, Items.VOID_KNIGHT_GLOVES_L)
    private val ROBES = gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(Items.VOID_KNIGHT_ROBE, Items.VOID_KNIGHT_ROBE_L) + ELITE_ROBES

    fun wearing(
        player: Player,
        helms: IntArray,
    ): Boolean =
        player.hasEquipped(EquipmentType.HEAD, *helms) &&
            player.hasEquipped(EquipmentType.CHEST, *TOPS) &&
            player.hasEquipped(EquipmentType.LEGS, *ROBES) &&
            player.hasEquipped(EquipmentType.GLOVES, *GLOVES)

    fun wearingElite(
        player: Player,
        helms: IntArray,
    ): Boolean =
        wearing(player, helms) &&
            player.hasEquipped(EquipmentType.CHEST, *ELITE_TOPS) &&
            player.hasEquipped(EquipmentType.LEGS, *ELITE_ROBES)
}
