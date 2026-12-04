package gg.rsmod.plugins.content.mechanics.equipment

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.playSound

/**
 * Equip sound per item, the Void donor's same-era rule (`Equipping.playEquipSound` + `equipment.sounds.toml`): the
 * sound follows the slot, the weapon kind (from the name) and the item's material. Materials are Void's `material`
 * item property (metal / leather / wood), generated from its `*.items.toml` on 2026-09-22; untagged items are cloth.
 * Before this every equip played the cloth sound (2238).
 */
object EquipSounds {
    private val METAL =
        intArrayOf(
            74, 75, 667, 686, 773, 774, 775, 776, 777, 778, 1009, 1067, 1069, 1071, 1073, 1075,
            1077, 1079, 1081, 1083, 1085, 1087, 1089, 1091, 1093, 1101, 1103, 1105, 1107, 1109, 1111, 1113,
            1115, 1117, 1119, 1121, 1123, 1125, 1127, 1137, 1139, 1141, 1143, 1145, 1147, 1149, 1151, 1153,
            1155, 1157, 1159, 1161, 1163, 1165, 1173, 1175, 1177, 1179, 1181, 1183, 1185, 1187, 1189, 1191,
            1193, 1195, 1197, 1199, 1201, 1540, 2402, 2405, 2583, 2585, 2587, 2589, 2591, 2593, 2595, 2597,
            2599, 2601, 2603, 2605, 2607, 2609, 2611, 2613, 2615, 2617, 2619, 2621, 2623, 2625, 2627, 2629,
            2653, 2655, 2657, 2659, 2661, 2663, 2665, 2667, 2669, 2671, 2673, 2675, 2952, 3140, 3472, 3473,
            3474, 3475, 3476, 3477, 3478, 3479, 3480, 3481, 3483, 3485, 3486, 3488, 3748, 3749, 3751, 3753,
            3755, 3757, 4068, 4069, 4070, 4071, 4072, 4087, 4119, 4121, 4123, 4125, 4127, 4129, 4131, 4156,
            4224, 4225, 4503, 4504, 4505, 4506, 4507, 4508, 4509, 4510, 4511, 4512, 4551, 4567, 4585, 4587,
            4716, 4720, 4722, 4724, 4728, 4730, 4740, 4745, 4749, 4751, 4753, 4757, 4759, 4880, 4884, 4892,
            4896, 4898, 4902, 4904, 4908, 4916, 4920, 4922, 4926, 4952, 4956, 4964, 4968, 4970, 4974, 4976,
            4980, 4988, 4992, 4994, 4998, 5574, 5575, 5576, 6128, 6129, 6130, 6145, 6151, 6523, 6524, 6525,
            6746, 6897, 7332, 7334, 7336, 7338, 7340, 7342, 7344, 7346, 7348, 7350, 7352, 7354, 7356, 7358,
            7360, 7453, 7454, 7455, 7456, 7457, 7458, 7459, 7460, 7461, 7462, 7758, 8464, 8466, 8468, 8470,
            8472, 8474, 8476, 8478, 8480, 8482, 8484, 8486, 8488, 8490, 8492, 8494, 8682, 8684, 8686, 8688,
            8690, 8692, 8694, 8696, 8698, 8700, 8702, 8704, 8706, 8708, 8710, 8712, 8714, 8716, 8718, 8720,
            8722, 8724, 8726, 8728, 8730, 8732, 8734, 8736, 8738, 8740, 8742, 8744, 8746, 8748, 8750, 8752,
            8754, 8756, 8758, 8760, 8762, 8764, 8766, 8768, 8770, 8772, 8774, 8776, 8844, 8845, 8846, 8847,
            8848, 8849, 8850, 8856, 8901, 8921, 9006, 9629, 9672, 9674, 9676, 9678, 10286, 10288, 10290, 10292,
            10294, 10296, 10298, 10300, 10302, 10304, 10306, 10308, 10310, 10312, 10314, 10346, 10348, 10350, 10352, 10776,
            10778, 10780, 10782, 10828, 11037, 11200, 11283, 11284, 11335, 11694, 11696, 11698, 11700, 11718, 11720, 11722,
            11724, 11726, 11728, 11730, 11732, 11757, 11758, 12658, 12659, 12664, 12665, 12666, 12667, 12670, 12671, 12672,
            12673, 12674, 12675, 12676, 12677, 12678, 12679, 12680, 12681, 12908, 12913, 12915, 12920, 12922, 12927, 12929,
            12934, 12985, 12986, 12988, 12989, 12991, 12992, 12994, 12995, 12997, 12998, 13000, 13001, 13003, 13004, 13006,
            13007, 13105, 13263, 13280, 13290, 13734, 13736, 13738, 13740, 13742, 13744, 14094, 14095, 14096, 14287, 14289,
            14291, 14293, 14295, 14297, 14299, 14301, 14303, 14305, 14347, 14349, 14351, 14353, 14355, 14357, 14359, 14361,
            14363, 14365, 14367, 14369, 14371, 14373, 14375, 14479, 14490, 14492, 14494, 14577, 14578, 14579, 14636, 14637,
            15492, 15496, 15497, 15590, 15596, 15599, 18705, 18706, 18707, 18708, 18709, 18786, 19167, 19169, 19171, 19173,
            19175, 19177, 19179, 19182, 19185, 19188, 19190, 19192, 19194, 19196, 19198, 19200, 19203, 19206, 19209, 19211,
            19213, 19215, 19217, 19219, 19221, 19224, 19227, 19230, 19232, 19234, 19236, 19238, 19240, 19242, 19245, 19248,
            19251, 19253, 19255, 19257, 19259, 19261, 19263, 19266, 19269, 19336, 19337, 19338, 19339, 19340, 19341, 19342,
            19343, 19344, 19345, 19398, 19401, 19404, 19407, 19410, 19413, 19416, 19419, 19422, 19425, 19428, 19431, 19434,
            19437, 19440, 19749, 19780, 19781, 19782, 19783, 19784, 20072, 20135, 20137, 20138, 20139, 20141, 20142, 20143,
            20145, 20146,
        ).toHashSet()
    private val LEATHER =
        intArrayOf(
            1059, 1061, 1063, 1065, 1095, 1097, 1099, 1129, 1131, 1133, 1135, 1167, 1169, 2487, 2489, 2491,
            2493, 2495, 2497, 2499, 2501, 2503, 4732, 4736, 4738, 4928, 4932, 4940, 4944, 4946, 4950, 6131,
            6133, 6135, 6137, 6139, 6141, 6143, 6147, 6149, 6153, 6322, 6324, 6326, 6328, 6330, 7362, 7364,
            7366, 7368, 7370, 7372, 7374, 7376, 7378, 7380, 7382, 7384, 10077, 10079, 10081, 10083, 10085, 10330,
            10332, 10334, 10336, 10368, 10370, 10372, 10374, 10376, 10378, 10380, 10382, 10384, 10386, 10388, 10390, 10790,
            10792, 10794, 10822, 10824, 12660, 12661, 12936, 12941, 12943, 12948, 12950, 12955, 12957, 12962, 14118, 14119,
            14120, 14391, 14393, 14395, 14397, 14399, 14401, 14403, 14405, 14407, 14409, 14411, 14413, 14415, 14417, 14419,
            19443, 19445, 19447, 19449, 19451, 19453, 19455, 19457, 19459, 19461, 19463, 19465, 19757, 20147, 20149, 20150,
            20151, 20153, 20154, 20155, 20157, 20158,
        ).toHashSet()
    private val WOOD =
        intArrayOf(
            1171, 3385, 3387, 3389, 3391, 3393, 7433, 7675, 12662, 12663,
        ).toHashSet()

    /**
     * N33 (C2 10-16: Colossal blade played the cloth sound): the Void material lists only know 667 ids, so an imported OSRS
     * item without a name rule fell to cloth. An item outside all three lists takes its material from the armour name
     * (the 667 piece it was cloned from carries the same word), and a weapon from its combat type - the same Void sound
     * its 667 kind gets from the name rules above.
     */
    private val METAL_NAMES =
        listOf(
            "platebody", "platelegs", "plateskirt", "chainbody", "full helm", "med helm", "sq shield", "kiteshield", "defender",
            "chestplate", "tassets", "moon helm", "faceguard", "bucket helm", "dragon boots", "gilded boots",
        )
    private val LEATHER_NAMES = listOf("d'hide", "mixed hide")

    private fun weaponTypeSound(weaponType: Int): Int? =
        when (weaponType) {
            1, 3, 14, 15, 26 -> 2247 // staff, sceptre, spear, halberd, bladed staff: Void "spear/staff/halberd"
            2, 4 -> 2232 // axe, pickaxe: Void "axe"
            5, 6, 7, 9, 22 -> 2248 // dagger, sword, 2h, claws, scythe: Void metal weapon "equip_sword"
            8, 23 -> 2246 // mace, flail
            10, 12, 29 -> 2243 // hammer, bulwark
            11 -> 2249 // whip
            16, 17, 18, 19, 24 -> 2244 // bow, crossbow, thrown, chinchompa, sling: Void "equip_range"
            else -> null
        }

    fun soundFor(item: Int, name: String, slot: EquipmentType, weaponType: Int = -1): Int {
        val n = name.lowercase()
        val listed = item in METAL || item in LEATHER || item in WOOD
        val metal = item in METAL || (!listed && METAL_NAMES.any { n.contains(it) })
        var sound =
            when (slot) {
                EquipmentType.WEAPON ->
                    when {
                        n.contains("mystic") && n.contains("staff") -> 2230
                        n.contains("spear") || n.contains("staff") || n.contains("javelin") || n.contains("hasta") || n.contains("halberd") -> 2247
                        n.contains("hammer") || n.contains("maul") -> 2243
                        n.contains("mace") || n.contains("flail") -> 2246
                        n.contains("bow") || n.contains("knife") || n.contains("dart") || n.contains("thrownaxe") -> 2244
                        n.contains("whip") -> 2249
                        n.contains("hatchet") -> 2229
                        n.contains("axe") -> 2232
                        n.contains("salamander") -> 732
                        n.contains("banner") -> 2231
                        n.contains("blunt") -> 2233
                        n.contains("ghost buster 500") -> 3228
                        n == "sled" -> 1864
                        n == "dark bow" -> 3738
                        n == "silverlight" -> 2990
                        n == "colossal blade" -> 2233 // OSRS Wiki Colossal blade: wielding sound equip_blunt (C2 dossier)
                        else -> if (metal) 2248 else if (!listed) weaponTypeSound(weaponType) ?: CLOTHES else CLOTHES
                    }
                EquipmentType.HEAD -> if (n == "jack lantern mask") 3227 else if (metal) 2240 else CLOTHES
                EquipmentType.CHEST -> if (metal) 2239 else CLOTHES
                EquipmentType.SHIELD -> if (metal) 2245 else CLOTHES
                EquipmentType.LEGS -> if (metal) 2242 else CLOTHES
                EquipmentType.BOOTS -> if (metal) 2237 else CLOTHES
                EquipmentType.GLOVES -> if (metal) 2236 else CLOTHES
                EquipmentType.AMMO -> if (metal) 2235 else 2244
                EquipmentType.RING -> if (n == "beacon ring") 3525 else CLOTHES
                else -> CLOTHES
            }
        if (n.contains("jester")) sound = 3395
        if (item in LEATHER || (!listed && LEATHER_NAMES.any { n.contains(it) })) sound = 2241
        if (item in WOOD) sound = 2250
        return sound
    }

    private const val CLOTHES = Sfx.EQUIP_FUN

    fun play(player: Player, item: Int, slot: EquipmentType) {
        val def = player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item)
        player.playSound(soundFor(item, def.name, slot, def.weaponType))
    }
}
