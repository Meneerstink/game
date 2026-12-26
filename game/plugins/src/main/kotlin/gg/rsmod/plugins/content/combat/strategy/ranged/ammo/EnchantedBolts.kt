package gg.rsmod.plugins.content.combat.strategy.ranged.ammo

import gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach
import gg.rsmod.game.model.attr.DRAGONFIRE_IMMUNITY_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.SUPER_ANTIFIRE_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.freeze
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.restorePrayer
import gg.rsmod.plugins.content.combat.DEFAULT_MIN_HIT
import gg.rsmod.plugins.content.combat.formula.Draconic
import gg.rsmod.plugins.content.mechanics.poison.Poison
import kotlin.math.floor

/**
 * Enchanted dragon bolt and gem bolt (e) special effects (audit I-02), one shared model for the whole roster (OSRS Wiki item pages of the ten
 * "<gem> dragon bolts (e)", fetched 2026-09-13; see `C:\RSPS\OSRS_IMPORT_MASTER.yml`). Gfx 749-758 are the 667 cache ids (Void
 * donor `bolts.gfx.toml`). Sounds 2911-2920 are the OSRS Wiki sound files of each "<gem> bolts (e)" page (N466, 2026-10-30):
 * Diamond is 2913 `crossbow_diamond` - Void's 2910 was wrong, the other nine match. All ten exist in the 667 cache. The Kandarin hard
 * diary (DIARIES-OSRS, claimed hard tier) adds 10% of the base, additive with the Armadyl crossbow special that doubles it; the Zaryte
 * crossbow special guarantees the effect on a successful hit and raises the ruby, diamond, onyx and dragonstone values.
 *
 * SOURCE_GAP, deliberately not implemented: Earth's Fury against players (the Agility resistance roll is only given as
 * "-16 % at level 1, 110 % at level 99" without saying which way it applies) - jade bolts do nothing against players.
 */
object EnchantedBolts {
    enum class Effect(
        val gfx: Int,
        val sound: Int,
    ) {
        LUCKY_LIGHTNING(749, 2918),
        SEA_CURSE(750, 2920),
        CLEAR_MIND(751, 2912),
        MAGICAL_POISON(752, 2919),
        LIFE_LEECH(753, 2917),
        BLOOD_FORFEIT(754, 2911),
        EARTHS_FURY(755, 2916),
        DRAGONS_BREATH(756, 2915),
        DOWN_TO_EARTH(757, 2914),
        ARMOUR_PIERCING(758, 2913),
    }

    /**
     * @param needsSuccessfulHit true when the item page says the effect only activates on a successful hit; false when
     * it "rolls its chance of activation regardless of whether or not it passes an accuracy roll".
     */
    data class Bolt(
        val itemId: Int,
        val effect: Effect,
        val monsterChance: Double,
        val playerChance: Double,
        val needsSuccessfulHit: Boolean,
    )

    private val DRAGON_ROSTER: List<Bolt> =
        listOf(
            Bolt(Items.OPAL_DRAGON_BOLTS_E, Effect.LUCKY_LIGHTNING, 0.05, 0.05, needsSuccessfulHit = false),
            Bolt(Items.JADE_DRAGON_BOLTS_E, Effect.EARTHS_FURY, 0.06, 0.06, needsSuccessfulHit = false),
            Bolt(Items.PEARL_DRAGON_BOLTS_E, Effect.SEA_CURSE, 0.06, 0.06, needsSuccessfulHit = false),
            Bolt(Items.TOPAZ_DRAGON_BOLTS_E, Effect.DOWN_TO_EARTH, 0.0, 0.04, needsSuccessfulHit = false),
            Bolt(Items.SAPPHIRE_DRAGON_BOLTS_E, Effect.CLEAR_MIND, 0.25, 0.05, needsSuccessfulHit = true),
            Bolt(Items.EMERALD_DRAGON_BOLTS_E, Effect.MAGICAL_POISON, 0.55, 0.54, needsSuccessfulHit = true),
            Bolt(Items.RUBY_DRAGON_BOLTS_E, Effect.BLOOD_FORFEIT, 0.06, 0.11, needsSuccessfulHit = false),
            Bolt(Items.DIAMOND_DRAGON_BOLTS_E, Effect.ARMOUR_PIERCING, 0.10, 0.05, needsSuccessfulHit = false),
            Bolt(Items.DRAGONSTONE_DRAGON_BOLTS_E, Effect.DRAGONS_BREATH, 0.06, 0.06, needsSuccessfulHit = true),
            Bolt(Items.ONYX_DRAGON_BOLTS_E, Effect.LIFE_LEECH, 0.11, 0.10, needsSuccessfulHit = true),
        )

    /**
     * Audit I-02: the gem bolts (e) share the effect, chances and hit requirement of their dragon bolt (e) counterpart (OSRS: the
     * dragon versions are the same enchantments on a dragon-metal bolt). The 667 "Dragon bolts (e)" 9244 is the dragonstone bolt.
     */
    val GEM_BOLT_E_TO_DRAGON_BOLT_E: Map<Int, Int> =
        mapOf(
            Items.OPAL_BOLTS_E to Items.OPAL_DRAGON_BOLTS_E,
            Items.JADE_BOLTS_E to Items.JADE_DRAGON_BOLTS_E,
            Items.PEARL_BOLTS_E to Items.PEARL_DRAGON_BOLTS_E,
            Items.TOPAZ_BOLTS_E to Items.TOPAZ_DRAGON_BOLTS_E,
            Items.SAPPHIRE_BOLTS_E to Items.SAPPHIRE_DRAGON_BOLTS_E,
            Items.EMERALD_BOLTS_E to Items.EMERALD_DRAGON_BOLTS_E,
            Items.RUBY_BOLTS_E to Items.RUBY_DRAGON_BOLTS_E,
            Items.DIAMOND_BOLTS_E to Items.DIAMOND_DRAGON_BOLTS_E,
            Items.DRAGON_BOLTS_E to Items.DRAGONSTONE_DRAGON_BOLTS_E,
            Items.ONYX_BOLTS_E to Items.ONYX_DRAGON_BOLTS_E,
        )

    val ROSTER: Map<Int, Bolt> =
        DRAGON_ROSTER.associateBy { it.itemId } +
            GEM_BOLT_E_TO_DRAGON_BOLT_E.map { (gem, dragon) -> DRAGON_ROSTER.first { it.itemId == dragon }.copy(itemId = gem) }
                .associateBy { it.itemId }

    /** Crossbow special modes that change bolt effects. */
    enum class Special { NONE, ARMADYL_EYE, ZARYTE_EVOKE }

    /** The water staves that negate Sea Curse (Pearl page: "a water staff"; combination staves unsourced, not included). */
    private val WATER_STAVES = intArrayOf(Items.STAFF_OF_WATER, Items.WATER_BATTLESTAFF, Items.MYSTIC_WATER_STAFF)

    /** OSRS Wiki "Staff of fire": "When equipped, players are granted the fiery attribute" (AUDIT-2612). */
    private val FIRE_STAVES = intArrayOf(Items.STAFF_OF_FIRE, Items.FIRE_BATTLESTAFF, Items.MYSTIC_FIRE_STAFF)

    fun boltFor(ammoId: Int?): Bolt? {
        if (ammoId == null) return null
        val ids = gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids
        return when (ammoId) {
            ids.item(34696) -> Bolt(ammoId, Effect.ARMOUR_PIERCING, 0.05, 0.025, false)
            ids.item(34708) -> Bolt(ammoId, Effect.LIFE_LEECH, 0.055, 0.05, true)
            else -> ROSTER[ammoId]
        }
    }

    fun chance(
        bolt: Bolt,
        target: Pawn,
        special: Special,
        kandarinHard: Boolean = false,
    ): Double {
        val base = if (target is Player) bolt.playerChance else bolt.monsterChance
        // OSRS Wiki Kandarin Diary (hard): "10% increased chance to trigger the special effect of enchanted bolts, even in PvP
        // (stacks additively with other increases, such as that of the Armadyl crossbow's special attack)" - x1.1, with ACB x2.1.
        return base * ((if (special == Special.ARMADYL_EYE) 2.0 else 1.0) + (if (kandarinHard) 0.1 else 0.0))
    }

    /** DIARIES-OSRS D6: the Kandarin hard reward is claimed (OSRS: the benefit follows the claimed tier). */
    fun kandarinHard(player: Player): Boolean =
        gg.rsmod.plugins.content.diaries.Diaries.hasClaimed(player, gg.rsmod.plugins.content.diaries.Diaries.Diary.KANDARIN, gg.rsmod.plugins.content.diaries.Diaries.Tier.HARD)

    /** Whether the effect can apply to [target] at all (immunities and the sourced player/monster restrictions). */
    fun applicable(
        bolt: Bolt,
        attacker: Player,
        target: Pawn,
    ): Boolean =
        when (bolt.effect) {
            Effect.DOWN_TO_EARTH -> target is Player
            Effect.EARTHS_FURY -> target is Npc
            Effect.SEA_CURSE -> !(target is Player && target.hasEquipped(EquipmentType.WEAPON, *WATER_STAVES))
            Effect.LIFE_LEECH -> !gg.rsmod.plugins.content.combat.formula.TargetModifiers.isUndead(target)
            Effect.DRAGONS_BREATH -> !immuneToDragonfire(target)
            Effect.MAGICAL_POISON -> !Poison.isImmune(target)
            Effect.BLOOD_FORFEIT -> attacker.getCurrentLifepoints() - bloodForfeitCost(attacker) >= 1 && bloodForfeitCost(attacker) >= 1
            else -> true
        }

    /**
     * Rolls the effect for one shot. [landedHit] is the accuracy result; the Zaryte crossbow special guarantees the
     * effect only when the hit landed.
     */
    fun activates(
        bolt: Bolt,
        attacker: Player,
        target: Pawn,
        landedHit: Boolean,
        special: Special,
        roll: Double,
    ): Boolean {
        if (!applicable(bolt, attacker, target)) return false
        if (special == Special.ZARYTE_EVOKE) return landedHit
        if (bolt.needsSuccessfulHit && !landedHit) return false
        return roll < chance(bolt, target, special, kandarinHard(attacker))
    }

    /**
     * How an activated effect changes the shot before the damage roll. [forceHit] turns a missed roll into a real,
     * normally rolled hit (Armour Piercing "becoming a successful hit"); other effects that activate on a miss only deal
     * their own bonus or override damage.
     */
    data class ShotChange(
        val forceHit: Boolean = false,
        val maxHitPercent: Int = 100,
        val bonusDamage: Int = 0,
        val overrideDamage: Int? = null,
    )

    /** The shot as it should be dealt: [bolt] is null when no effect activated. */
    data class Resolution(
        val bolt: Bolt?,
        val landHit: Boolean,
        val minHit: Double,
        val maxHit: Double,
        val bonusDamage: Int,
        val zaryte: Boolean = false,
    )

    /**
     * Rolls and applies the enchanted-bolt effect for one shot of [ammoId]. When an effect that ignores accuracy activates
     * on a missed roll, the shot lands with 0 base damage plus the effect's bonus (Opal, Pearl) or override (Ruby), or as a
     * full normal hit for Armour Piercing. Max-hit multipliers are floored ("Maximum ranged hit": ⌊Base × Special⌋).
     */
    fun resolve(
        attacker: Player,
        target: Pawn,
        ammoId: Int?,
        landHit: Boolean,
        maxHit: Double,
        special: Special,
        roll: Double,
    ): Resolution {
        val none = Resolution(null, landHit, DEFAULT_MIN_HIT, maxHit, 0)
        if (gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isBolt(ammoId) &&
            !gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(attacker.getEquipment(EquipmentType.WEAPON)?.id)) return none
        val bolt = boltFor(ammoId) ?: return none
        if (!activates(bolt, attacker, target, landHit, special, roll)) return none
        // Snapshot the firing weapon so switching after the shot does not change the passive.
        val zaryte = attacker.hasEquipped(EquipmentType.WEAPON, Items.ZARYTE_CROSSBOW)
        val change = shotChange(bolt, attacker, target, zaryte)
        change.overrideDamage?.let { exact -> return Resolution(bolt, true, exact - 0.1, exact.toDouble(), 0, zaryte) }
        val normalHit = landHit || change.forceHit
        val base = if (normalHit) floor(maxHit * change.maxHitPercent / 100) else 0.0
        return Resolution(bolt, true, DEFAULT_MIN_HIT, base, change.bonusDamage, zaryte)
    }

    fun shotChange(
        bolt: Bolt,
        attacker: Player,
        target: Pawn,
        zaryte: Boolean,
    ): ShotChange {
        val ranged = attacker.skills.getCurrentLevel(Skills.RANGED)
        return when (bolt.effect) {
            Effect.LUCKY_LIGHTNING -> ShotChange(bonusDamage = ranged / if (zaryte) 9 else 10)
            Effect.DRAGONS_BREATH -> ShotChange(bonusDamage = ranged * (if (zaryte) 22 else 20) / 100)
            // OSRS Wiki Zaryte crossbow and DPS calculator bolts.ts: smaller divisors under the passive.
            Effect.SEA_CURSE -> {
                val divisor = if (isFiery(target)) 15 else 20
                ShotChange(bonusDamage = ranged / (if (zaryte) divisor - 2 else divisor))
            }
            // Hits regardless of accuracy with +15 % max hit (+26 % under the Zaryte crossbow).
            Effect.ARMOUR_PIERCING -> ShotChange(forceHit = true, maxHitPercent = if (zaryte) 126 else 115)
            Effect.LIFE_LEECH -> ShotChange(maxHitPercent = if (zaryte) 132 else 120)
            // Overrides bolt damage: 20 % of the target's current hitpoints, capped at 100 (22 % / 110 under Zaryte).
            Effect.BLOOD_FORFEIT -> {
                val damage = target.getCurrentLifepoints() * (if (zaryte) 22 else 20) / 100
                // OSRS Wiki "Deadman Mode" (Breaches): "Efficacy of ruby bolts (e) special attacks is limited on breach monsters,
                // having a max hit of 30."
                val cap = if (target is Npc && DeadmanBreach.isBreachNpc(target)) DeadmanBreach.RUBY_BOLT_CAP else if (zaryte) 110 else 100
                ShotChange(overrideDamage = minOf(damage, cap))
            }
            else -> ShotChange()
        }
    }

    /** Effects applied once the hit is resolved: visuals, audio, heals, drains, poison and binds. */
    fun afterHit(
        shot: Resolution,
        attacker: Player,
        target: Pawn,
        damageDealt: Int,
    ) {
        val bolt = shot.bolt ?: return
        target.graphic(bolt.effect.gfx)
        attacker.playSound(bolt.effect.sound)
        when (bolt.effect) {
            // "heal the attacker's Hitpoints by 25% of the total damage dealt".
            Effect.LIFE_LEECH -> if (damageDealt >= 4 && !gg.rsmod.plugins.content.combat.LifeLeech.immune(target)) attacker.heal(damageDealt / 4)
            Effect.MAGICAL_POISON -> {
                val initialDamage = if (shot.zaryte) 6 else 5
                if (Poison.poison(target, initialDamage)) {
                    gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.afterPoisonInflicted(attacker, target, initialDamage * 5)
                }
            }
            Effect.EARTHS_FURY -> target.freeze(8, attacker)
            Effect.DOWN_TO_EARTH -> (target as? Player)?.skills?.decrementCurrentLevel(Skills.MAGIC, 1, capped = false)
            Effect.CLEAR_MIND ->
                if (target is Player) {
                    // Players: drain 1/20 of the attacker's Ranged level, the attacker gains half of it.
                    val drain = attacker.skills.getCurrentLevel(Skills.RANGED) / 20
                    target.decreasePrayerPoints(drain)
                    attacker.restorePrayer(drain / 2)
                } else if (target is Npc) {
                    // Monsters: 1/10 of the target's Ranged level, the attacker restores 1/8 of that.
                    val drain = target.stats.getCurrentLevel(NpcSkills.RANGED) / 10
                    attacker.restorePrayer(drain / 8)
                }
            Effect.BLOOD_FORFEIT -> attacker.hit(damage = bloodForfeitCost(attacker), type = HitType.REGULAR_HIT)
            else -> {}
        }
    }

    /** "Costs 10% of the player's current Hitpoints" (rounded down as the Void donor does). */
    fun bloodForfeitCost(attacker: Player): Int = attacker.getCurrentLifepoints() / 10

    /**
     * Audit round 2026-09-17b: OSRS Wiki "Fire cape" - "When worn, players are granted the fiery attribute and will
     * therefore receive additional damage in PvP from the special effects of Pearl bolts (e) and Pearl dragon bolts
     * (e)." The Infernal cape explicitly does NOT grant this (wiki "Infernal cape", the point of the distinction).
     * The old check only ever matched NPCs with the [NpcSpecies.FIERY] species tag, so a Fire-cape-wearing player
     * target in PvP always got the non-fiery (1/20) rate instead of the sourced fiery (1/15) one.
     */
    private fun isFiery(target: Pawn): Boolean =
        when (target) {
            is Npc -> Draconic.isFiery(target)
            is Player -> target.hasEquipped(EquipmentType.CAPE, Items.FIRE_CAPE) || target.hasEquipped(EquipmentType.WEAPON, *FIRE_STAVES)
            else -> false
        }

    /**
     * Dragonstone page: not against dragonfire-immune targets or players praying Protect from Magic.
     * Audit round 2026-09-17b: the shield roster now reuses [DragonfireFormula.ALL_ANTI_DRAGON_SHIELDS] instead of
     * its own copy, which was missing Dragonfire ward and Ancient wyvern shield - both sourced (OSRS Wiki) as
     * equivalent-tier anti-dragon protection in `DragonfireFormula`, so a player wearing either was wrongly denied
     * this bolt effect's immunity even with a regular antifire potion active.
     */
    private fun immuneToDragonfire(target: Pawn): Boolean =
        when (target) {
            is Npc -> Draconic.immuneToDragonfire(target)
            is Player ->
                target.isProtectedFrom(CombatClass.MAGIC) ||
                    target.attr[DRAGONFIRE_IMMUNITY_ATTR] == true ||
                    target.timers.has(SUPER_ANTIFIRE_TIMER) ||
                    (target.timers.has(ANTIFIRE_TIMER) && target.hasEquipped(EquipmentType.SHIELD, *gg.rsmod.plugins.content.combat.formula.DragonfireFormula.ALL_ANTI_DRAGON_SHIELDS))
            else -> false
        }
}
