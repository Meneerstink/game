package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.runClientScriptReversed
import gg.rsmod.plugins.api.ext.unlockIComponentOptionSlots

import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeSounds

const val GE_SETS_INTERFACE = 645
const val GE_SETS_SIDE_INTERFACE = 644

/** Opens the item sets screen; shared by the clerks' Sets option and their dialogue line. */
fun openGeSets(p: Player) {
    p.openInterface(GE_SETS_INTERFACE, InterfaceDestination.MAIN_SCREEN)
    p.openInterface(GE_SETS_SIDE_INTERFACE, InterfaceDestination.INVENTORY_TAB)
    p.unlockIComponentOptionSlots(GE_SETS_INTERFACE, 16, 0, GeItemSet.values().size, 0, 1)
    p.runClientScriptReversed(676)
    p.unlockIComponentOptionSlots(GE_SETS_SIDE_INTERFACE, 0, 0, 27, 0, 1)
    p.runClientScript(150, GE_SETS_SIDE_INTERFACE shl 16, 93, 4, 7, 0, -1, "Components", "Exchange")
}

/**
 * Grand Exchange item sets (pre-existing hand table, moved out of Sets.plugin.kts so it can be tested).
 * RCV-010 C3-b: GrandExchangeSetsCacheTests checks every row against the 667 cache set roster (enum 1087).
 */
enum class GeItemSet(val id: Int, vararg val items: Int) {
    BRONZE_LG(11814, 1155, 1117, 1075, 1189),
    BRONZE_SK(11816, 1155, 1117, 1087, 1189),
    IRON_LG(11818, 1153, 1115, 1067, 1191),
    IRON_SK(11820, 1153, 1115, 1081, 1191),
    STEEL_LG(11822, 1157, 1119, 1069, 1193),
    STEEL_SK(11824, 1157, 1119, 1083, 1193),
    BLACK_LG(11826, 1165, 1125, 1077, 1195),
    BLACK_SK(11828, 1165, 1125, 1089, 1195),
    MITHRIL_LG(11830, 1159, 1121, 1071, 1197),
    MITHRIL_SK(11832, 1159, 1121, 1085, 1197),
    ADAMANT_LG(11834, 1161, 1123, 1073, 1199),
    ADAMANT_SK(11836, 1161, 1123, 1091, 1199),
    RUNE_LG(11838, 1163, 1127, 1079, 1201),
    RUNE_SK(11840, 1163, 1127, 1093, 1201),
    // the text of the window and RuneScape Wiki "Dragon chain/plate armour set": three pieces, no square shield (audit 30-12)
    DRAG_CHAIN_LG(11842, 1149, 2513, 4087),
    DRAG_CHAIN_SK(11844, 1149, 2513, 4585),
    DRAG_PLATE_LG(14529, 11335, 14479, 4087),
    DRAG_PLATE_SK(14531, 11335, 14479, 4585),
    BLACK_H1_LG(19520, 10306, 19167, 7332, 19169),
    BLACK_H1_SK(19530, 10306, 19167, 7332, 19171),
    BLACK_H2_LG(19522, 10308, 19188, 7338, 19190),
    BLACK_H2_SK(19532, 10308, 19188, 7338, 19192),
    BLACK_H3_LG(19524, 10310, 19209, 7344, 19211),
    BLACK_H3_SK(19534, 10310, 19209, 7344, 19213),
    BLACK_H4_LG(19526, 10312, 19230, 7350, 19232),
    BLACK_H4_SK(19536, 10312, 19230, 7350, 19234),
    BLACK_H5_LG(19528, 10314, 19251, 7356, 19253),
    BLACK_H5_SK(19538, 10314, 19251, 7356, 19255),
    BLACK_TRIM_LG(11878, 2587, 2583, 2585, 2589),
    BLACK_TRIM_SK(11880, 2587, 2583, 3472, 2589),
    BLACK_GTRIM_LG(11882, 2595, 2591, 2593, 2597),
    BLACK_GTRIM_SK(11884, 2595, 2591, 3473, 2597),
    ADAMANT_H1_LG(19540, 10296, 19173, 7334, 19175),
    ADAMANT_H1_SK(19550, 10296, 19173, 7334, 19177),
    ADAMANT_H2_LG(19542, 10298, 19194, 7340, 19196),
    ADAMANT_H2_SK(19552, 10298, 19194, 7340, 19198),
    ADAMANT_H3_LG(19544, 10300, 19215, 7346, 19217),
    ADAMANT_H3_SK(19554, 10300, 19215, 7346, 19219),
    ADAMANT_H4_LG(19546, 10302, 19236, 7352, 19238),
    ADAMANT_H4_SK(19556, 10302, 19236, 7352, 19240),
    ADAMANT_H5_LG(19548, 10304, 19257, 7358, 19259),
    ADAMANT_H5_SK(19558, 10304, 19257, 7358, 19261),
    ADAMANT_TRIM_LG(11886, 2605, 2599, 2601, 2603),
    ADAMANT_TRIM_SK(11888, 2605, 2599, 3474, 2603),
    ADAMANT_GTRIM_LG(11890, 2613, 2607, 2609, 2611),
    ADAMANT_GTRIM_SK(11892, 2613, 2607, 3475, 2611),
    RUNE_H1_LG(19560, 10286, 19179, 19182, 7336),
    RUNE_H1_SK(19570, 10286, 19179, 19185, 7336),
    RUNE_H2_LG(19562, 10288, 19200, 19203, 7342),
    RUNE_H2_SK(19572, 10288, 19200, 19206, 7342),
    RUNE_H3_LG(19564, 10290, 19221, 19224, 7348),
    RUNE_H3_SK(19574, 10290, 19221, 19227, 7348),
    RUNE_H4_LG(19566, 10292, 19242, 19245, 7354),
    RUNE_H4_SK(19576, 10292, 19242, 19248, 7354),
    RUNE_H5_LG(19568, 10294, 19263, 19266, 7360),
    RUNE_H5_SK(19578, 10294, 19263, 19269, 7360),
    RUNE_TRIM_LG(11894, 2627, 2623, 2625, 2629),
    RUNE_TRIM_SK(11896, 2627, 2623, 3477, 2629),
    RUNE_GTRIM_LG(11898, 2619, 2615, 2617, 2621),
    RUNE_GTRIM_SK(11900, 2619, 2615, 3476, 2621), // was 3676 (noted Guthix plateskirt); 3476 = Rune plateskirt (g)
    GUTHIX_LG(11926, 2673, 2669, 2671, 2675),
    GUTHIX_SK(11932, 2673, 2669, 3480, 2675),
    SARADOMIN_LG(11928, 2665, 2661, 2663, 2667),
    SARADOMIN_SK(11934, 2665, 2661, 3479, 2667),
    ZAMORAK_LG(11930, 2657, 2653, 2655, 2659),
    ZAMORAK_SK(11936, 2657, 2653, 3478, 2659),
    ROCKSHELL(11942, 6128, 6129, 6130, 6151, 6145),
    ELITEBLACK(14527, 14494, 14492, 14490),
    THIRDAGEMELEE(11858, 10350, 10348, 10352, 10346),
    THIRDAGERANGE(11860, 10334, 10330, 10332, 10336),
    THIRDAGEMAGE(11862, 10342, 10344, 10338, 10340),
    THIRDAGEDRUIDIC(19580, 19308, 19311, 19314, 19317, 19320),
    AHRIM(11846, 4708, 4712, 4714, 4710),
    DHAROK(11848, 4716, 4720, 4722, 4718),
    GUTHAN(11850, 4724, 4728, 4730, 4726),
    KARIL(11852, 4732, 4736, 4738, 4734),
    TORAG(11854, 4745, 4749, 4751, 4747),
    VERAC(11856, 4753, 4757, 4759, 4755),
    AKRISAE(21768, 21736, 21744, 21752, 21760),
    GREEN_DHIDE(11864, 1135, 1099, 1065),
    BLUE_DHIDE(11866, 2499, 2493, 2487),
    RED_DHIDE(11868, 2501, 2495, 2489),
    BLACK_DHIDE(11870, 2503, 2497, 2491),
    MYSTIC(11872, 4089, 4091, 4093, 4095, 4097),
    MYSTICD(11962, 4099, 4101, 4103, 4105, 4107),
    MYSTICL(11960, 4109, 4111, 4113, 4115, 4117),
    INFINITY(11874, 6918, 6916, 6924, 6920, 6922),
    SPLITBARK(11876, 3385, 3387, 3389, 3391, 3393),
    ENCHANTED(11902, 7400, 7399, 7398),
    BLUE_ROBE_T(11904, 7396, 7392, 7388),
    BLUE_ROBE_G(11906, 7394, 7390, 7386),
    LEATHER_T(11908, 7364, 7368),
    LEATHER_G(11910, 7362, 7366),
    GREEN_DH_T(11912, 7372, 7380),
    GREEN_DH_G(11914, 7370, 7378),
    BLUE_DH_T(11916, 7376, 7384),
    BLUE_DH_G(11918, 7374, 7382),
    GREEN_BLESS(11920, 10382, 10378, 10380, 10376),
    BLUE_BLESS(11922, 10390, 10386, 10388, 10384),
    RED_BLESS(11924, 10374, 10370, 10372, 10368),
    BROWN_DHIDE(19582, 19457, 19453, 19455, 19451),
    PURPLE_DHIDE(19584, 19449, 19445, 19447, 19443), // was 19449 twice; 19447 = Ancient chaps
    SILVER_DHIDE(19586, 19465, 19461, 19463, 19459),
    ARMA_LG(19588, 19422, 19413, 19416, 19425),
    ARMA_SK(19590, 19422, 19413, 19419, 19425),
    BAND_LG(19592, 19437, 19428, 19431, 19440),
    BAND_SK(19594, 19437, 19428, 19434, 19440),
    ANCI_LG(19596, 19407, 19398, 19401, 19410),
    ANCI_SK(19598, 19407, 19398, 19404, 19410),
    GILDED_LG(11938, 3486, 3481, 3483, 3488),
    GILDED_SK(11940, 3486, 3481, 3485, 3488),
    SPINED(11944, 6131, 6133, 6135, 6143, 6149),
    SKELETAL(11946, 6137, 6139, 6141, 6147, 6153),
    CANNON(11967, 6, 8, 10, 12),
    DAGON_HAI(14525, 14497, 14499, 14501),

    // GE-SETS-3112 (owner 31-12 "Ja, allemaal"): the harnesses of 667 and the OSRS sets (Wiki "Ancestral robes set", "Justiciar armour set",
    // "Masori armour set (f)") whose pieces are in the game; GeSetsCacheTool put them in the window. No Obsidian or Inquisitor's armour here.
    INITIATE(9668, 5574, 5575, 5576),
    PROSELYTE_M(9666, 9672, 9674, 9676),
    PROSELYTE_F(9670, 9672, 9674, 9678),
    ANCESTRAL(26688, 22876, 22878, 22880),
    JUSTICIAR(26690, 26032, 26033, 26034),
    MASORI_F(24663, 22378, 22380, 22382);

    /** Existing noted sets remain redeemable through the 667 item sets window. */
    fun unpackNoted(player: Player): Boolean {
        val notedSet = noted(player, id) ?: return false
        if (!player.inventory.contains(notedSet)) return false
        val parts = items.map { noted(player, it) ?: return false }
        val needed = parts.count { !player.inventory.contains(it) } - if (player.inventory.getItemCount(notedSet) == 1) 1 else 0
        if (player.inventory.freeSlotCount < needed || parts.any { player.inventory.getItemCount(it) == Int.MAX_VALUE }) {
            player.playSound(GrandExchangeSounds.TRADE_ERROR)
            player.message("You don't have enough inventory space for the component parts.")
            return true
        }
        if (player.inventory.remove(notedSet, 1).hasFailed()) return true
        parts.forEach { player.inventory.add(it, 1) }
        player.playSound(GrandExchangeSounds.TRADE_OK)
        player.message("You successfully traded your set for its component items!")
        return true
    }

    private fun noted(player: Player, item: Int): Int? {
        val def = player.world.definitions.getNullable(ItemDef::class.java, item) ?: return null
        return def.noteLinkId.takeIf { def.noteTemplateId == 0 && it > 0 }
    }
}

fun unpackSet(player: Player, set: GeItemSet?) {
    if (set == null) {
        player.message("This isn't a set item.")
        return
    }
    if (!player.inventory.contains(set.id)) {
        return
    }
    // The set itself frees one slot.
    if (player.inventory.freeSlotCount < set.items.size - 1) {
        player.playSound(GrandExchangeSounds.TRADE_ERROR)
        player.message("You don't have enough inventory space for the component parts.")
        return
    }
    if (player.inventory.remove(set.id, 1).hasFailed()) {
        return
    }
    set.items.forEach { itemId ->
        player.inventory.add(itemId, 1)
    }
    player.playSound(GrandExchangeSounds.TRADE_OK)
    player.message("You successfully traded your set for its component items!")
}

fun packSet(player: Player, set: GeItemSet?) {
    if (set == null) {
        return
    }
    if (set.items.any { !player.inventory.contains(it) }) {
        player.playSound(GrandExchangeSounds.TRADE_ERROR)
        player.message("You don't have the parts that make up this set.")
        return
    }
    set.items.forEach { itemId ->
        player.inventory.remove(itemId, 1)
    }
    player.inventory.add(set.id, 1)
    player.playSound(GrandExchangeSounds.TRADE_OK)
    player.message("You successfully traded your item components for a set!")
}
