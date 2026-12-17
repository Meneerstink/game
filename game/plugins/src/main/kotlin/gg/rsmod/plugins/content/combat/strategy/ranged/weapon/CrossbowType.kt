package gg.rsmod.plugins.content.combat.strategy.ranged.weapon

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.ADAMANT_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.BLURITE_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.BOLT_RACKS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.BONE_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.BROAD_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.BRONZE_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.DRAGON_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.OSRS_DRAGON_BOLT_FAMILY
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.ADAMANT_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.JADE_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.MITHRIL_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.OPAL_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.PEARL_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.TOPAZ_GEM_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.IRON_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.KEBBIT_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.MITHRIL_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.RUNITE_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Bolts.STEEL_BOLTS
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Javelins

/**
 * @author Tom <rspsmods@gmail.com>
 */
enum class CrossbowType(
    val item: Int,
    val ammo: Array<Int>,
) {
    PHOENIX_CROSSBOW(item = Items.PHOENIX_CROSSBOW, ammo = BRONZE_BOLTS),
    CROSSBOW(item = Items.CROSSBOW, ammo = BRONZE_BOLTS),

    // Audit I-02: each metal crossbow also fires the gem-tipped bolts (plain and (e)) of its own tier and below (OSRS).
    BRONZE_CROSSBOW(item = Items.BRONZE_CROSSBOW, ammo = BRONZE_BOLTS + OPAL_GEM_BOLTS),
    IRON_CROSSBOW(item = Items.IRON_CROSSBOW, ammo = BRONZE_BOLTS + IRON_BOLTS + OPAL_GEM_BOLTS + PEARL_GEM_BOLTS),
    STEEL_CROSSBOW(
        item = Items.STEEL_CROSSBOW,
        ammo = BRONZE_BOLTS + IRON_BOLTS + STEEL_BOLTS + OPAL_GEM_BOLTS + PEARL_GEM_BOLTS + TOPAZ_GEM_BOLTS,
    ),
    MITH_CROSSBOW(
        item = Items.MITH_CROSSBOW,
        ammo = BRONZE_BOLTS + IRON_BOLTS + STEEL_BOLTS + MITHRIL_BOLTS + OPAL_GEM_BOLTS + PEARL_GEM_BOLTS + TOPAZ_GEM_BOLTS + MITHRIL_GEM_BOLTS,
    ),
    ADAMANT_CROSSBOW(
        item = Items.ADAMANT_CROSSBOW,
        ammo =
            BRONZE_BOLTS + IRON_BOLTS + STEEL_BOLTS + MITHRIL_BOLTS + ADAMANT_BOLTS +
                OPAL_GEM_BOLTS + PEARL_GEM_BOLTS + TOPAZ_GEM_BOLTS + MITHRIL_GEM_BOLTS + ADAMANT_GEM_BOLTS,
    ),
    RUNE_CROSSBOW(
        item = Items.RUNE_CROSSBOW,
        ammo =
            BRONZE_BOLTS + IRON_BOLTS + STEEL_BOLTS + MITHRIL_BOLTS + ADAMANT_BOLTS + RUNITE_BOLTS + BROAD_BOLTS + GEM_BOLTS,
    ),

    // OSRS-IMPORT: Armadyl, Zaryte and Dragon crossbow fire every bolt up to dragon bolts (OSRS Wiki item pages),
    // including the 667 dragonstone "Dragon bolts" and the OSRS dragon-metal bolt family.
    ARMADYL_CROSSBOW(item = Items.ARMADYL_CROSSBOW, ammo = UP_TO_DRAGON_BOLTS),
    ZARYTE_CROSSBOW(item = Items.ZARYTE_CROSSBOW, ammo = UP_TO_DRAGON_BOLTS),
    DRAGON_CROSSBOW(item = Items.DRAGON_CROSSBOW, ammo = UP_TO_DRAGON_BOLTS),
    // OSRS Wiki "Dragon hunter crossbow": "can fire up to and including dragon bolts".
    DRAGON_HUNTER_CROSSBOW(item = Items.DRAGON_HUNTER_CROSSBOW, ammo = UP_TO_DRAGON_BOLTS),
    // OSRS Wiki "Hunters' sunlight crossbow": "uses sunlight or moonlight antler bolts"; it "cannot be used to fire kebbit
    // or long kebbit bolts".
    HUNTERS_SUNLIGHT_CROSSBOW(item = Items.HUNTERS_SUNLIGHT_CROSSBOW, ammo = arrayOf(Items.SUNLIGHT_ANTLER_BOLTS, Items.MOONLIGHT_ANTLER_BOLTS)),

    // OSRS-IMPORT: the Heavy ballista fires only the OSRS javelins (ammo slot), never the 667 thrown javelins.
    HEAVY_BALLISTA(item = Items.HEAVY_BALLISTA, ammo = Javelins.BALLISTA_JAVELINS),
    // OSRS Wiki "Heavy ballista (or)": "a cosmetic variant of the heavy ballista".
    HEAVY_BALLISTA_OR(item = Items.HEAVY_BALLISTA_OR, ammo = Javelins.BALLISTA_JAVELINS),
    // HERC-LIGHT-BALLISTA: OSRS Wiki "Light ballista": "Ammo: All Javelins" (Kronos skill guide), same javelins as the heavy one.
    LIGHT_BALLISTA(item = Items.LIGHT_BALLISTA, ammo = Javelins.BALLISTA_JAVELINS),

    BLURITE_CROSSBOW(item = Items.BLURITE_CROSSBOW, ammo = BRONZE_BOLTS + BLURITE_BOLTS + OPAL_GEM_BOLTS + JADE_GEM_BOLTS),
    DORGESHUUN_CROSSBOW(item = Items.DORGESHUUN_CBOW, ammo = BONE_BOLTS),
    HUNTER_CROSSBOW(item = Items.HUNTERS_CROSSBOW, ammo = KEBBIT_BOLTS),

    KARIL_CROSSBOW(item = Items.KARILS_CROSSBOW, ammo = BOLT_RACKS),
    KARIL_CROSSBOW_0(item = Items.KARILS_CROSSBOW_0, ammo = BOLT_RACKS),
    KARIL_CROSSBOW_25(item = Items.KARILS_CROSSBOW_25, ammo = BOLT_RACKS),
    KARIL_CROSSBOW_50(item = Items.KARILS_CROSSBOW_50, ammo = BOLT_RACKS),
    KARIL_CROSSBOW_75(item = Items.KARILS_CROSSBOW_75, ammo = BOLT_RACKS),
    KARIL_CROSSBOW_100(item = Items.KARILS_CROSSBOW_100, ammo = BOLT_RACKS),

    // P8, 2026-09-02: Hand cannon uses "Bolts" ranged attack style per the RS3 wiki (its
    // ammo is "hand cannon shot", but the style classification is the same family this enum
    // already covers, so it's added here rather than a new weapon-type table).
    HAND_CANNON(item = Items.HAND_CANNON, ammo = arrayOf(Items.HAND_CANNON_SHOT)),
    ;

    companion object {
        val values = enumValues<CrossbowType>()
    }
}

/** Computed (not stored) so the enum entries above can use it regardless of top-level initialisation order. */
private val UP_TO_DRAGON_BOLTS: Array<Int>
    get() =
        BRONZE_BOLTS + IRON_BOLTS + STEEL_BOLTS + MITHRIL_BOLTS + ADAMANT_BOLTS + RUNITE_BOLTS + BROAD_BOLTS +
            DRAGON_BOLTS + OSRS_DRAGON_BOLT_FAMILY + GEM_BOLTS
