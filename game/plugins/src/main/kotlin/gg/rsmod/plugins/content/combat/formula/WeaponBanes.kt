package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import gg.rsmod.plugins.content.items.jewellery.SilverJewellery
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import kotlin.math.floor

/**
 * AUDIT-2612: the melee weapons that are stronger against one kind of monster and did nothing extra here. Numbers: OSRS Wiki item pages
 * and the wiki DPS calculator (weirdgloop/osrs-dps-calc PlayerVsNPCCalc.ts), read 26-12-2026.
 * - Granite hammer: 30 % damage and accuracy against golems.
 * - Leaf-bladed battleaxe: 17.5 % damage against turoth and kurask.
 * - Vampyrebane: Sunspear 50 % damage and 25 % accuracy, Ivandis flail 20 %, Rod of Ivandis 10 %, silver weapons 10 % on tier 1.
 *   The tiers' immunity to every other weapon is not taken over: the quests here let any weapon hurt Ranis Drakan and the Vyrewatch.
 */
object WeaponBanes {
    /** The monsters with the wiki's 'golem' attribute that exist here. */
    private val GOLEMS =
        setOf("black golem", "dawn", "dusk", "gargoyle", "golem guard", "grey golem", "marble gargoyle", "rock golem", "runite golem", "white golem")
    private val LEAFY = setOf("turoth", "kurask", "king kurask", "spiked turoth")

    /** The vampyres of the first tier: silver weapons are stronger against them. */
    private val VAMPYRE_TIER_1 = setOf("count draynor", "dessous", "vampyre juvenile")

    private val IVANDIS_FLAILS = Items.IVANDIS_FLAIL_30..Items.IVANDIS_FLAIL_1
    private val RODS_OF_IVANDIS = Items.ROD_OF_IVANDIS_10..Items.ROD_OF_IVANDIS_1
    private val SILVER_WEAPONS =
        setOf(Items.WOLFBANE, Items.SILVER_SICKLE, Items.SILVER_SICKLE_B, Items.SILVER_SICKLE_EMERALD_B, Items.SILVERLIGHT, Items.DARKLIGHT, Items.ARCLIGHT)

    private fun name(target: Pawn): String = (target as? Npc)?.def?.name?.trim()?.lowercase().orEmpty()

    private fun weapon(player: Player): Int = player.getEquipment(EquipmentType.WEAPON)?.id ?: -1

    fun isGolem(target: Pawn): Boolean = name(target) in GOLEMS

    fun isSilver(weapon: Int): Boolean = weapon in SILVER_WEAPONS || weapon in IVANDIS_FLAILS || weapon in RODS_OF_IVANDIS

    /** The extra damage of the wielded melee weapon against [target], 1.0 for none. */
    fun damageFactor(player: Player, target: Pawn): Double {
        val weapon = weapon(player)
        return when {
            weapon == OsrsMeleeWeapons.GRANITE_HAMMER -> if (isGolem(target)) 1.30 else 1.0
            weapon == OsrsMeleeWeapons.LEAF_BLADED_BATTLEAXE -> if (name(target) in LEAFY) 1.175 else 1.0
            weapon == OsrsMeleeWeapons.SUNSPEAR -> if (SilverJewellery.isVampyre(name(target))) 1.50 else 1.0
            weapon in IVANDIS_FLAILS -> if (SilverJewellery.isVampyre(name(target))) 1.20 else 1.0
            isSilver(weapon) -> if (name(target) in VAMPYRE_TIER_1) 1.10 else 1.0
            else -> 1.0
        }
    }

    fun accuracyFactor(player: Player, target: Pawn): Double =
        when (weapon(player)) {
            OsrsMeleeWeapons.GRANITE_HAMMER -> if (isGolem(target)) 1.30 else 1.0
            OsrsMeleeWeapons.SUNSPEAR -> if (SilverJewellery.isVampyre(name(target))) 1.25 else 1.0
            else -> 1.0
        }

    /** One floored step that cannot lose a point to the binary form of 1.3 or 1.175. */
    fun apply(value: Double, factor: Double): Double = if (factor == 1.0) value else floor(value * factor + 1e-9)

    private val ZOGRES = setOf("zogre", "skogre", "slash bash")

    /**
     * OSRS Wiki "Zogre": "almost immune to normal weapons (you will hit just as often, but damage is reduced by 75%)" - brutal arrows from
     * the composite ogre bow do all of it, Crumble Undead half. Slagilith: a third without a pickaxe (Mod Ash, cited by the calculator).
     */
    fun damageTaken(attacker: Pawn, target: Npc, style: HitType, damage: Int): Int {
        if (attacker !is Player || damage <= 0) return damage
        val divisor =
            when (name(target)) {
                in ZOGRES -> zogreDivisor(attacker, style)
                "slagilith" -> if (attacker.getEquipment(EquipmentType.WEAPON)?.getName(attacker.world.definitions)?.contains("pickaxe", ignoreCase = true) == true) 1 else 3
                else -> 1
            }
        return damage / divisor
    }

    private fun zogreDivisor(player: Player, style: HitType): Int {
        if (style == HitType.RANGE) {
            val ammo = RangedAmmo.fired(player)?.item?.id ?: RangedAmmo.spentThisCycle(player) ?: -1
            return if (weapon(player) == Items.COMP_OGRE_BOW && ammo in BRUTAL_ARROWS) 1 else 4
        }
        if (style == HitType.MAGIC && (player.attr[Combat.SPELL_OF_THIS_ATTACK] ?: player.attr[Combat.CASTING_SPELL]) == CombatSpell.CRUMBLE_UNDEAD) return 2
        return 4
    }

    private val BRUTAL_ARROWS =
        setOf(Items.BRONZE_BRUTAL, Items.IRON_BRUTAL, Items.STEEL_BRUTAL, Items.BLACK_BRUTAL, Items.MITHRIL_BRUTAL, Items.ADAMANT_BRUTAL, Items.RUNE_BRUTAL)
}
