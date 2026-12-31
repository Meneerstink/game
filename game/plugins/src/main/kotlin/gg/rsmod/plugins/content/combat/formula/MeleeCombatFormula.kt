@file:Suppress("UNUSED_PARAMETER")

package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import kotlin.math.floor

/**
 * @author Tom <rspsmods@gmail.com>
 */
object MeleeCombatFormula : CombatFormula {
    /**
     * OSRS Wiki "Berserker necklace": +20 % damage only with obsidian weapons; the wiki DPS calculator's
     * `isWearingTzhaarWeapon` lists Tzhaar-ket-em, Tzhaar-ket-om (+ (t), absent here), Toktz-xil-ak, Toktz-xil-ek and
     * Toktz-mej-tal.
     */
    private val OBSIDIAN_MELEE_WEAPONS = intArrayOf(Items.TOKTZXILAK, Items.TZHAARKETOM, Items.TZHAARKETEM, Items.TOKTZXILEK, Items.TOKTZMEJTAL, Items.TZHAAR_KET_OM_T)

    override fun getAccuracy(
        pawn: Pawn,
        target: Pawn,
        specialAttackMultiplier: Double,
    ): Double = accuracy(pawn, target, specialAttackMultiplier, defenceStyle = null)

    /**
     * Accuracy against a forced defence style. The wiki DPS calculator (weirdgloop/osrs-dps-calc `PlayerVsNPCCalc.ts`)
     * sets `defenceStyle = 'slash'` for the special attacks of the Dragon claws/dagger/halberd/longsword/scimitar, Crystal
     * halberd, Abyssal dagger, Saradomin sword, Arkan blade and every godsword.
     */
    fun getAccuracyAgainst(
        pawn: Pawn,
        target: Pawn,
        specialAttackMultiplier: Double,
        defenceStyle: StyleType,
    ): Double = accuracy(pawn, target, specialAttackMultiplier, defenceStyle)

    /**
     * Accuracy rolled against a fraction of the target's normal defence roll. Vesta's longsword's
     * "Feint" (OSRS Wiki, fetched 2026-09-16): "rolled against 25% of the opponent's defence, using
     * the attack bonus of the player's currently selected combat style against the target's stab
     * defence" - i.e. the normal attack roll, but the target's defence roll is reduced to 25% before
     * the standard hit-chance formula, not a multiplier on the attacker's own roll.
     */
    fun getAccuracyAgainstReducedDefence(
        pawn: Pawn,
        target: Pawn,
        defenceMultiplier: Double,
        // Feint rolls against the target's stab defence whatever style the attacker uses (was: the attacker's style).
        defenceStyle: StyleType? = null,
    ): Double = accuracy(pawn, target, specialAttackMultiplier = 1.0, defenceStyle = defenceStyle, defenceMultiplier = defenceMultiplier)

    /**
     * Accuracy roll without the protection-prayer short circuit, for npcs whose melee is only partially blocked by Protect from
     * Melee (C4 Nex: Darkan Nex.getMeleePrayerMultiplier = 0.6). Every other npc keeps the 100% block of [getAccuracy].
     */
    fun getUnprotectedAccuracy(
        pawn: Pawn,
        target: Pawn,
    ): Double = accuracy(pawn, target, specialAttackMultiplier = 1.0, defenceStyle = null, ignoreProtection = true)

    private fun accuracy(
        pawn: Pawn,
        target: Pawn,
        specialAttackMultiplier: Double,
        defenceStyle: StyleType?,
        defenceMultiplier: Double = 1.0,
        ignoreProtection: Boolean = false,
    ): Double {
        // Check if the target has the prayer protection and the attacker is not a player. Level-
        // 1337 city guards (Deadman PvP guards plan, 2026-09-16) are exempt: their damage ignores
        // protection prayers entirely, per gg.rsmod.plugins.content.mechanics.pvp.CityGuards.
        if (!ignoreProtection && (target.isProtectedFrom(CombatClass.MELEE) &&
                !gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.deflects(target, CombatClass.MELEE)) &&
            pawn !is Player &&
            !gg.rsmod.plugins.content.mechanics.pvp.CityGuards.bypassesProtectionPrayer(pawn)) {
            return 0.0 // Hits will never land
        }
        // Soulflame horn, Entice: the next melee attack within 10 ticks is always a successful hit; against a player it is a 50 %
        // accuracy increase instead (SoulflameHorn, wiki change 22 July 2026).
        val enticed = pawn is Player && gg.rsmod.plugins.content.items.osrs.SoulflameHorn.consume(pawn)
        if (enticed && target !is Player) return 1.0
        val attack =
            (getAttackRoll(pawn, target, specialAttackMultiplier) *
                (if (enticed) gg.rsmod.plugins.content.items.osrs.SoulflameHorn.PVP_ACCURACY else 1.0)).toInt()
        val defence =
            (when {
                // A MAGIC_MELEE attack is rolled against the target's MAGIC defence, whoever the
                // target is. The npc-versus-npc case (a bloodveld, icefiend or pyrefiend retaliating
                // against a summoned familiar) used to fall through to the melee defence bonus,
                // whose `when` has no MAGIC_MELEE branch and threw IllegalStateException out of the
                // combat cycle - unlike the attack bonus, which maps MAGIC_MELEE to stab.
                pawn is Npc && pawn.combatDef.attackStyleType == StyleType.MAGIC_MELEE && target is Player ->
                    MagicCombatFormula.getDefenceRoll(target)
                pawn is Npc && pawn.combatDef.attackStyleType == StyleType.MAGIC_MELEE && target is Npc ->
                    MagicCombatFormula.getDefenceRoll(pawn, target)
                else -> getDefenceRoll(pawn, target, defenceStyle)
            } * defenceMultiplier).toInt()

        val accuracy: Double =
            if (pawn is Player && gg.rsmod.plugins.content.items.osrs.OsmumtensFang.usesFangAccuracy(pawn)) {
                // Osmumten's fang, stab styles: its own hit chance formula (OsmumtensFang).
                gg.rsmod.plugins.content.items.osrs.OsmumtensFang.hitChance(attack.toDouble(), defence.toDouble())
            } else if (attack > defence) {
                1.0 - (defence + 2.0) / (2.0 * (attack + 1.0))
            } else {
                attack / (2.0 * (defence + 1))
            }
        // PROJECT48: the attuned sigils of a player (Deft Strikes, Precision, Meticulousness, Barrows, Adroit, Rampage, Finality,
        // Binding) scale the hit chance HERE, so every attack that asks this formula gets them - the strategies and the special
        // attacks roll with getAccuracy themselves and never went through the old wrapper in PawnExt.dealHit.
        return gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.accuracy(pawn, target, accuracy, MeleeCombatFormula)
    }

    override fun getMaxHit(
        pawn: Pawn,
        target: Pawn,
        specialAttackMultiplier: Double,
        specialPassiveMultiplier: Double,
    ): Double = maxHit(pawn, target, specialPassiveMultiplier) { floor(it * specialAttackMultiplier) }

    /** All godsword specials gain 10% first. The Armadyl, Bandos and Dogsword bonus uses that rounded result. */
    fun getGodswordSpecialMaxHit(
        player: Player,
        target: Pawn,
        bonusNumerator: Int = 1,
        bonusDenominator: Int = 1,
    ): Double = maxHit(player, target, 1.0) { hit ->
        floor(floor(hit * 11 / 10) * bonusNumerator / bonusDenominator)
    }

    private inline fun maxHit(
        pawn: Pawn,
        target: Pawn,
        specialPassiveMultiplier: Double,
        applySpecial: (Double) -> Double,
    ): Double {
        // Deadman PvP guards plan (2026-09-16): a level-1337 city guard's max hit is the
        // consecutive-hit damage ramp, not the normal weapon-stat formula below.
        if (pawn is Npc && target is Player && gg.rsmod.plugins.content.mechanics.pvp.CityGuards.isGuard(pawn)) {
            return gg.rsmod.plugins.content.mechanics.pvp.CityGuards.rampedMaxHit(pawn, target).toDouble()
        }
        val a =
            if (pawn is Player) {
                getEffectiveStrengthLevel(pawn, target)
            } else if (pawn is Npc) {
                getEffectiveStrengthLevel(pawn, target)
            } else {
                0.0
            }
        val b = getEquipmentStrengthBonus(pawn)

        // OSRS Wiki "Maximum melee hit": Max hit = ⌊0.5 + Effective Strength × (Strength bonus + 64) / 640⌋.
        var base = floor(0.5 + a * (b + 64.0) / 640.0)
        // OSRS Wiki "Colossal blade": "MaxHit + [2 × min(MonsterSize,5)]" (a player is size 1).
        if (pawn is Player && pawn.getEquipment(EquipmentType.WEAPON)?.id == gg.rsmod.plugins.api.cfg.Items.COLOSSAL_BLADE) base += 2 * minOf(target.getSize(), 5)
        if (pawn is Player) {
            base = applyStrengthSpecials(pawn, target, base, specialPassiveMultiplier, meleeProtection, applySpecial)
        }
        return base
    }

    /** Set only inside [getMaxHitIgnoringMeleeProtection]: the max hit is computed without the Protect from Melee step. */
    private var meleeProtection = true

    /**
     * The player's melee max hit without the Protect from Melee step, for a special that deals its melee-based damage as another
     * style: Voidwaker Disrupt is magic damage ("guaranteed Magic damage between 50-150% of the wielder's maximum melee hit",
     * OSRS Wiki), so Protect from Magic - not Protect from Melee - reduces it (block 3 audit 2026-10-09).
     */
    fun getMaxHitIgnoringMeleeProtection(player: Player, target: Pawn): Double {
        meleeProtection = false
        try {
            return getMaxHit(player, target, 1.0, 1.0)
        } finally {
            meleeProtection = true
        }
    }

    private fun getAttackRoll(
        pawn: Pawn,
        target: Pawn,
        specialAttackMultiplier: Double,
    ): Int {
        val a =
            if (pawn is Player) {
                getEffectiveAttackLevel(pawn, target)
            } else if (pawn is Npc) {
                getEffectiveAttackLevel(pawn, target)
            } else {
                0.0
            }
        val b = getEquipmentAttackBonus(pawn)

        var maxRoll = a * (b + 64.0)
        if (pawn is Player) {
            maxRoll = applyAttackSpecials(pawn, target, maxRoll, specialAttackMultiplier)
        }
        return maxRoll.toInt()
    }

    /** The melee attack roll without any target-specific boost (the dwarf multicannon); a style without a melee bonus counts as crush. */
    internal fun untargetedAttackRoll(player: Player): Int {
        val slot =
            when (CombatConfigs.getCombatStyle(player)) {
                StyleType.STAB -> BonusSlot.ATTACK_STAB
                StyleType.SLASH -> BonusSlot.ATTACK_SLASH
                else -> BonusSlot.ATTACK_CRUSH
            }
        return floor(getEffectiveAttackLevel(player) * (player.getBonus(slot) + 64.0)).toInt()
    }

    private fun getDefenceRoll(
        pawn: Pawn,
        target: Pawn,
        defenceStyle: StyleType? = null,
    ): Int {
        val a =
            if (target is Player) {
                getEffectiveDefenceLevel(target)
            } else if (target is Npc) {
                getEffectiveDefenceLevel(target)
            } else {
                0.0
            }
        val b = getEquipmentDefenceBonus(pawn, target, defenceStyle)

        var maxRoll = a * (b + 64.0)
        maxRoll = applyDefenceSpecials(target, maxRoll)
        if (target is Player) maxRoll *= gg.rsmod.plugins.content.skills.summoning.FamiliarPerks.defenceMultiplier(target, magic = false)
        return maxRoll.toInt()
    }

    private inline fun applyStrengthSpecials(
        player: Player,
        target: Pawn,
        base: Double,
        specialPassiveMultiplier: Double,
        protectPrayer: Boolean,
        applySpecial: (Double) -> Double,
    ): Double {
        // OSRS Wiki "Maximum melee hit" step three: ⌊⌊Base⌋ × Special Bonus⌋ - every multiplier is floored before the next.
        var hit = base

        hit = floor(hit * TargetModifiers.equipmentMultiplier(player, target))
        hit = floor(hit * gg.rsmod.plugins.content.items.jewellery.SilverJewellery.damageFactor(player, target)) // Efaritay's aid
        hit = TargetModifiers.addPercent(hit, TargetModifiers.meleeDemonbanePercent(player, target))
        // Dragon hunter lance: multiplicative with the target-specific gear bonus, its own floored step.
        hit = floor(hit * TargetModifiers.meleeDragonbaneDamage(player, target))
        hit = WeaponBanes.apply(hit, WeaponBanes.damageFactor(player, target)) // Granite hammer, Leaf-bladed battleaxe, vampyrebane
        // Revenant chainmaces: "an additional 50% melee accuracy and damage boost ... when attacking any NPC in the Wilderness".
        gg.rsmod.plugins.content.items.osrs.RevenantWeapons.damageAndAccuracyFactor(player, target).let { if (it != 1.0) hit = floor(hit * it) }
        // N522: Amulet of avarice, "an additional 20% increase in accuracy and damage when fighting revenants" (OSRS Wiki).
        if (gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.avariceBoost(player, target)) hit = floor(hit * 6 / 5)
        if (gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.surgeBoost(player, target)) hit = floor(hit * 23 / 20)

        hit =
            if (specialPassiveMultiplier == 1.0) {
                applyPassiveMultiplier(player, target, hit)
            } else {
                floor(hit * specialPassiveMultiplier)
            }

        hit = applySpecial(hit)

        // "Damage per second/Melee": against a player praying Protect from Melee, multiply by 6/10.
        if (protectPrayer && (target.isProtectedFrom(CombatClass.MELEE) && !gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.deflects(target, CombatClass.MELEE))) {
            hit = floor(hit * 0.6)
        }

        hit = floor(hit * getDamageDealMultiplier(player))
        hit = floor(hit * getDamageTakeMultiplier(target))
        return hit
    }

    private fun applyAttackSpecials(
        player: Player,
        target: Pawn,
        base: Double,
        specialAttackMultiplier: Double,
    ): Double {
        // Attack roll × target-specific gear bonus, floored, then the special attack accuracy multiplier.
        var hit = floor(base * TargetModifiers.equipmentMultiplier(player, target))
        hit = floor(hit * gg.rsmod.plugins.content.items.jewellery.SilverJewellery.accuracyFactor(player, target)) // Efaritay's aid
        hit = TargetModifiers.addPercent(hit, TargetModifiers.meleeDemonbanePercent(player, target))
        hit = floor(hit * TargetModifiers.meleeDragonbaneAccuracy(player, target))
        hit = WeaponBanes.apply(hit, WeaponBanes.accuracyFactor(player, target))
        if (wieldsPartisan(player, BREACHING) && (isKalphite(target) || isScarab(target))) hit = floor(hit * 1.33)
        gg.rsmod.plugins.content.items.osrs.RevenantWeapons.damageAndAccuracyFactor(player, target).let { if (it != 1.0) hit = floor(hit * it) }
        // N522: Amulet of avarice, "an additional 20% increase in accuracy and damage when fighting revenants" (OSRS Wiki).
        if (gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.avariceBoost(player, target)) hit = floor(hit * 6 / 5)
        if (gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.surgeBoost(player, target)) hit = floor(hit * 23 / 20)
        hit = floor(hit * specialAttackMultiplier)
        return hit
    }

    private fun applyDefenceSpecials(
        target: Pawn,
        base: Double,
    ): Double {
        var hit = base

        // TODO: find if there's any defence specials for 667
        /**if (target is Player && isWearingTorag(target) && target.hasEquipped(EquipmentType.AMULET, Items.AMULET_OF_THE_DAMNED_FULL)) {
         val lost = (target.getMaxHp() - target.getCurrentHp()) / 100.0
         val max = target.getMaxHp() / 100.0
         hit *= (1.0 + (lost * max))
         hit = Math.floor(hit)
         }**/

        return hit
    }

    private fun getEquipmentStrengthBonus(pawn: Pawn): Double =
        when (pawn) {
            is Player -> (pawn.getStrengthBonus() + gg.rsmod.plugins.content.activity.cox.DinhsBulwark.pummelBonus(pawn)).toDouble()
            is Npc -> pawn.getStrengthBonus().toDouble()
            else -> throw IllegalArgumentException("Invalid pawn type. $pawn")
        }

    private fun getEquipmentAttackBonus(pawn: Pawn): Double {
        val bonus =
            when (val combatStyle = CombatConfigs.getCombatStyle(pawn)) {
                StyleType.STAB -> BonusSlot.ATTACK_STAB
                StyleType.SLASH -> BonusSlot.ATTACK_SLASH
                StyleType.CRUSH -> BonusSlot.ATTACK_CRUSH
                StyleType.MAGIC_MELEE -> BonusSlot.ATTACK_STAB
                else -> throw IllegalStateException("Invalid combat style. $combatStyle")
            }
        val keris = if (bonus == BonusSlot.ATTACK_STAB && pawn is Player) gg.rsmod.plugins.content.items.osrs.KerisOfAmascut.outsideToaStab(pawn) else 0
        return (pawn.getBonus(bonus) - keris + gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.attackBonus(pawn, bonus)).toDouble()
    }

    private fun getEquipmentDefenceBonus(
        pawn: Pawn,
        target: Pawn,
        defenceStyle: StyleType? = null,
    ): Double {
        val bonus =
            when (val combatStyle = defenceStyle ?: CombatConfigs.getCombatStyle(pawn)) {
                StyleType.STAB -> BonusSlot.DEFENCE_STAB
                StyleType.SLASH -> BonusSlot.DEFENCE_SLASH
                StyleType.CRUSH -> BonusSlot.DEFENCE_CRUSH
                // OSRS-ONTBREKEND-2012/01 Saradomin's blessed sword "Saradomin's Lightning" (OSRS Wiki): the melee hit is rolled
                // against the target's magic defence; only passed explicitly as a special's defenceStyle.
                StyleType.MAGIC_MELEE -> BonusSlot.DEFENCE_MAGIC
                else -> throw IllegalStateException("Invalid combat style. $combatStyle")
            }
        return (target.getBonus(bonus) + gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.defenceBonus(target, bonus)).toDouble()
    }

    private fun getEffectiveStrengthLevel(player: Player, opponent: Pawn? = null): Double {
        var effectiveLevel = levelFloor(player.skills.getCurrentLevel(Skills.STRENGTH) * getPrayerStrengthMultiplier(player, opponent) * AncientCurses.drainMultiplier(player, Skills.STRENGTH))
        effectiveLevel += gg.rsmod.plugins.content.items.osrs.SoulreaperAxe.strengthBonus(player, player.skills.getCurrentLevel(Skills.STRENGTH))

        effectiveLevel +=
            when (CombatConfigs.getAttackStyle(player)) {
                WeaponStyle.AGGRESSIVE -> 3.0
                WeaponStyle.CONTROLLED -> 1.0
                // S1, 2026-09-03: Accurate/Defensive (and any other style) give effective
                // Strength +0, not +1 - see RSPS_DECISIONS.md for the sourced fix. The
                // previous `else -> 1.0` silently over-applied a Controlled-sized bonus to
                // every non-Aggressive/Controlled style, most commonly Accurate, inflating
                // every melee max hit rolled under that style.
                else -> 0.0
            }

        effectiveLevel += 8.0

        // "Maximum melee hit": ⌊(⌊Strength × Prayer⌋ + Style + 8) × Void⌋.
        if (VoidKnight.wearing(player, VoidKnight.MELEE_HELMS)) {
            effectiveLevel = floor(effectiveLevel * 1.10)
        }

        return effectiveLevel
    }

    private fun getEffectiveAttackLevel(player: Player, opponent: Pawn? = null): Double {
        var effectiveLevel = levelFloor(player.skills.getCurrentLevel(Skills.ATTACK) * getPrayerAttackMultiplier(player, opponent) * AncientCurses.drainMultiplier(player, Skills.ATTACK))

        effectiveLevel +=
            when (CombatConfigs.getAttackStyle(player)) {
                WeaponStyle.ACCURATE -> 3.0
                WeaponStyle.CONTROLLED -> 1.0
                else -> 0.0
            }

        effectiveLevel += 8.0

        if (VoidKnight.wearing(player, VoidKnight.MELEE_HELMS)) {
            effectiveLevel = floor(effectiveLevel * 1.10)
        }

        return effectiveLevel
    }

    private fun getEffectiveDefenceLevel(player: Player, opponent: Pawn? = null): Double {
        var effectiveLevel = levelFloor(player.skills.getCurrentLevel(Skills.DEFENCE) * getPrayerDefenceMultiplier(player, opponent) * AncientCurses.drainMultiplier(player, Skills.DEFENCE) * gg.rsmod.plugins.content.items.osrs.AmuletOfTheDamned.toragDefenceMultiplier(player))

        effectiveLevel +=
            when (CombatConfigs.getAttackStyle(player)) {
                WeaponStyle.DEFENSIVE -> 3.0
                WeaponStyle.CONTROLLED -> 1.0
                WeaponStyle.LONG_RANGE -> 3.0
                else -> 0.0
            }

        effectiveLevel += 8.0

        return effectiveLevel
    }

    private fun getEffectiveStrengthLevel(npc: Npc, opponent: Pawn? = null): Double {
        var effectiveLevel = floor(npc.stats.getCurrentLevel(NpcSkills.STRENGTH) * AncientCurses.drainMultiplier(npc, Skills.STRENGTH))
        effectiveLevel += 9 // "Damage per second/Melee": the +8 constant plus "If you're calculating for: An NPC, +1"
        return effectiveLevel
    }

    private fun getEffectiveAttackLevel(npc: Npc, opponent: Pawn? = null): Double {
        var effectiveLevel = floor(npc.stats.getCurrentLevel(NpcSkills.ATTACK) * AncientCurses.drainMultiplier(npc, Skills.ATTACK))
        effectiveLevel += 9 // "Damage per second/Melee": the +8 constant plus "If you're calculating for: An NPC, +1"
        return effectiveLevel
    }

    private fun getEffectiveDefenceLevel(npc: Npc, opponent: Pawn? = null): Double {
        // "Damage per second/Melee": NPC defence roll = (Defence level + 9) × (style defence bonus + 64).
        var effectiveLevel = floor(npc.stats.getCurrentLevel(NpcSkills.DEFENCE) * AncientCurses.drainMultiplier(npc, Skills.DEFENCE))
        effectiveLevel += 9
        return effectiveLevel
    }

    private fun getPrayerStrengthMultiplier(player: Player, opponent: Pawn? = null): Double =
        when {
            // N463 Ruinous Powers: Ancient Strength 20 %, Trinitas 15 %, Decimate 28 % (N496).
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.getBook(player) == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.RUINOUS -> gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.meleeStrength(player)
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.getBook(player) == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.ANCIENT && !gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.curseBoostMultiplier(player, Skills.STRENGTH)
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.turmoilMultiplier(player, Skills.STRENGTH, opponent)
            Prayers.isActive(player, Prayer.BURST_OF_STRENGTH) -> 1.05
            Prayers.isActive(player, Prayer.SUPERHUMAN_STRENGTH) -> 1.10
            Prayers.isActive(player, Prayer.ULTIMATE_STRENGTH) -> 1.15
            Prayers.isActive(player, Prayer.CHIVALRY) -> 1.18
            Prayers.isActive(player, Prayer.PIETY) -> 1.23
            else -> 1.0
        }

    private fun getPrayerAttackMultiplier(player: Player, opponent: Pawn? = null): Double =
        when {
            // N463 Ruinous Powers: Ancient Strength 20 %, Trinitas 15 %, Decimate 30 %, Intensify 40 % (N496).
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.getBook(player) == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.RUINOUS -> gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.meleeAttack(player)
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.getBook(player) == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.ANCIENT && !gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.curseBoostMultiplier(player, Skills.ATTACK)
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.turmoilMultiplier(player, Skills.ATTACK, opponent)
            Prayers.isActive(player, Prayer.CLARITY_OF_THOUGHT) -> 1.05
            Prayers.isActive(player, Prayer.IMPROVED_REFLEXES) -> 1.10
            Prayers.isActive(player, Prayer.INCREDIBLE_REFLEXES) -> 1.15
            Prayers.isActive(player, Prayer.CHIVALRY) -> 1.15
            Prayers.isActive(player, Prayer.PIETY) -> 1.20
            else -> 1.0
        }

    private fun getPrayerDefenceMultiplier(player: Player, opponent: Pawn? = null): Double =
        when {
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.getBook(player) == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.ANCIENT && !gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.curseBoostMultiplier(player, Skills.DEFENCE)
            gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.isTurmoilActive(player) ->
                gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.turmoilMultiplier(player, Skills.DEFENCE, opponent)
            Prayers.isActive(player, Prayer.THICK_SKIN) -> 1.05 + gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls.upgradeDefence(player)
            Prayers.isActive(player, Prayer.ROCK_SKIN) -> 1.10 + gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls.upgradeDefence(player)
            Prayers.isActive(player, Prayer.STEEL_SKIN) -> 1.15 + gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls.upgradeDefence(player)
            Prayers.isActive(player, Prayer.CHIVALRY) -> 1.20
            Prayers.isActive(player, Prayer.PIETY) -> 1.25
            Prayers.isActive(player, Prayer.RIGOUR) -> 1.25
            Prayers.isActive(player, Prayer.AUGURY) -> 1.25
            else -> 1.0 + gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls.upgradeDefence(player)
        }

    private fun applyPassiveMultiplier(
        pawn: Pawn,
        target: Pawn,
        base: Double,
    ): Double {
        if (pawn is Player) {
            val world = pawn.world
            val multiplier =
                when {
                    pawn.hasEquipped(EquipmentType.AMULET, Items.BERSERKER_NECKLACE, Items.BERSERKER_NECKLACE_OR) &&
                        pawn.hasEquipped(EquipmentType.WEAPON, *OBSIDIAN_MELEE_WEAPONS) -> 1.2
                    isWearingDharok(pawn) -> {
                        val lost = (pawn.getMaximumLifepoints() - pawn.getCurrentLifepoints()) / 100.0
                        val max = pawn.getMaximumLifepoints() / 100.0
                        1.0 + (lost * max)
                    }
                    pawn.hasEquipped(
                        EquipmentType.WEAPON,
                        Items.GADDERHAMMER,
                    ) &&
                        isShade(target) -> if (world.chance(1, 20)) 2.0 else 1.25
                    kerisDamage(pawn) > 1.0 &&
                        // OSRS Wiki "Keris": "33% bonus damage against all kalphites and scabarites", 1/51 triple damage.
                        (isKalphite(target) || isScarab(target)) -> kerisDamage(pawn) * (if (world.chance(1, 51)) 3.0 else 1.0)
                    else -> 1.0
                }
            // Verac's "Defiler" (25 % guaranteed hit, +1 damage against monsters) is a proc on the hit roll, not a
            // max-hit bonus: it lives in MeleeCombatStrategy, never here.
            return floor(base * multiplier)
        }
        return base
    }

    private fun getDamageDealMultiplier(pawn: Pawn): Double = pawn.attr[Combat.DAMAGE_DEAL_MULTIPLIER] ?: 1.0

    private fun getDamageTakeMultiplier(pawn: Pawn): Double = pawn.attr[Combat.DAMAGE_TAKE_MULTIPLIER] ?: 1.0

    private fun isDemon(pawn: Pawn): Boolean = gg.rsmod.plugins.content.items.osrs.Demonbane.isDemon(pawn)

    private const val BREACHING = 25981
    private const val AMASCUT = 30891

    private fun wieldsPartisan(player: Player, osrs: Int): Boolean {
        val id = gg.rsmod.plugins.content.activity.toa.ToaIds.item(osrs) ?: return false
        return player.hasEquipped(EquipmentType.WEAPON, id)
    }

    /**
     * AUDIT-2612: the extra damage of the whole Keris family against kalphites and scabarites; only the plain and the (p) dagger had it.
     * OSRS Wiki DPS calculator (PlayerVsNPCCalc, isWearingKeris): 133 %, the Keris partisan of amascut 115 %; one hit in 51 does triple damage.
     * Breaching: "an additional 33% accuracy against all Kalphites and Scabarites".
     */
    private fun kerisDamage(player: Player): Double =
        when {
            player.hasEquipped(EquipmentType.WEAPON, Items.KERIS, Items.KERIS_P, Items.KERIS_P_10583, Items.KERIS_P_10584) -> 1.33
            wieldsPartisan(player, AMASCUT) -> 1.15
            intArrayOf(25979, BREACHING, 27287, 27291).any { wieldsPartisan(player, it) } -> 1.33
            else -> 1.0
        }

    private fun isShade(pawn: Pawn): Boolean {
        if (pawn.entityType.isNpc) {
            return (pawn as Npc).isSpecies(NpcSpecies.SHADE)
        }
        return false
    }

    private fun isKalphite(pawn: Pawn): Boolean {
        return pawn is Npc && (pawn.isSpecies(NpcSpecies.KALPHITE) || isKalphiteName(pawn.def.name))
    }

    /**
     * DONORS-HERCONTROLE-ALLES-1712 (18-12): the monsters with the 'kalphite' attribute in the OSRS Wiki DPS calculator data
     * (weirdgloop osrs-dps-calc cdn/json/monsters.json) whose combat definition here carries no KALPHITE/SCARAB species.
     */
    private val KALPHITE_NAMES = setOf("kalphite soldier", "locust rider", "giant scarab", "small scarab",
        // AUDIT-2612: both fighting forms of the Queen (1158, 1160) carry no tag either, so the Keris did nothing extra against her.
        "kalphite queen", "kalphite worker", "kalphite guardian", "scarab mage")

    fun isKalphiteName(name: String?): Boolean = name != null && name.trim().lowercase() in KALPHITE_NAMES

    private fun isScarab(pawn: Pawn): Boolean {
        return pawn is Npc && pawn.isSpecies(NpcSpecies.SCARAB)
    }

    private fun isWearingDharok(pawn: Pawn): Boolean {
        if (pawn.entityType.isPlayer) {
            val player = pawn as Player
            return player.hasEquipped(
                EquipmentType.HEAD,
                Items.DHAROKS_HELM,
                Items.DHAROKS_HELM_25,
                Items.DHAROKS_HELM_50,
                Items.DHAROKS_HELM_75,
                Items.DHAROKS_HELM_100,
            ) &&
                player.hasEquipped(
                    EquipmentType.WEAPON,
                    Items.DHAROKS_GREATAXE,
                    Items.DHAROKS_GREATAXE_25,
                    Items.DHAROKS_GREATAXE_50,
                    Items.DHAROKS_GREATAXE_75,
                    Items.DHAROKS_GREATAXE_100,
                ) &&
                player.hasEquipped(
                    EquipmentType.CHEST,
                    Items.DHAROKS_PLATEBODY,
                    Items.DHAROKS_PLATEBODY_25,
                    Items.DHAROKS_PLATEBODY_50,
                    Items.DHAROKS_PLATEBODY_75,
                    Items.DHAROKS_PLATEBODY_100,
                ) &&
                player.hasEquipped(
                    EquipmentType.LEGS,
                    Items.DHAROKS_PLATELEGS,
                    Items.DHAROKS_PLATELEGS_25,
                    Items.DHAROKS_PLATELEGS_50,
                    Items.DHAROKS_PLATELEGS_75,
                    Items.DHAROKS_PLATELEGS_100,
                )
        }
        return false
    }

    fun isWearingVerac(pawn: Pawn): Boolean {
        if (pawn.entityType.isPlayer) {
            val player = pawn as Player
            return player.hasEquipped(
                EquipmentType.HEAD,
                Items.VERACS_HELM,
                Items.VERACS_HELM_25,
                Items.VERACS_HELM_50,
                Items.VERACS_HELM_75,
                Items.VERACS_HELM_100,
            ) &&
                player.hasEquipped(
                    EquipmentType.WEAPON,
                    Items.VERACS_FLAIL,
                    Items.VERACS_FLAIL_25,
                    Items.VERACS_FLAIL_50,
                    Items.VERACS_FLAIL_75,
                    Items.VERACS_FLAIL_100,
                ) &&
                player.hasEquipped(
                    EquipmentType.CHEST,
                    Items.VERACS_BRASSARD,
                    Items.VERACS_BRASSARD_25,
                    Items.VERACS_BRASSARD_50,
                    Items.VERACS_BRASSARD_75,
                    Items.VERACS_BRASSARD_100,
                ) &&
                player.hasEquipped(
                    EquipmentType.LEGS,
                    Items.VERACS_PLATESKIRT,
                    Items.VERACS_PLATESKIRT_25,
                    Items.VERACS_PLATESKIRT_50,
                    Items.VERACS_PLATESKIRT_75,
                    Items.VERACS_PLATESKIRT_100,
                )
        }
        return false
    }

    private fun isWearingTorag(player: Player): Boolean {
        return player.hasEquipped(
            EquipmentType.HEAD,
            Items.TORAGS_HELM,
            Items.TORAGS_HELM_25,
            Items.TORAGS_HELM_50,
            Items.TORAGS_HELM_75,
            Items.TORAGS_HELM_100,
        ) &&
            player.hasEquipped(
                EquipmentType.WEAPON,
                Items.TORAGS_HAMMERS,
                Items.TORAGS_HAMMERS_25,
                Items.TORAGS_HAMMERS_50,
                Items.TORAGS_HAMMERS_75,
                Items.TORAGS_HAMMERS_100,
            ) &&
            player.hasEquipped(
                EquipmentType.CHEST,
                Items.TORAGS_PLATEBODY,
                Items.TORAGS_PLATEBODY_25,
                Items.TORAGS_PLATEBODY_50,
                Items.TORAGS_PLATEBODY_75,
                Items.TORAGS_PLATEBODY_100,
            ) &&
            player.hasEquipped(
                EquipmentType.LEGS,
                Items.TORAGS_PLATELEGS,
                Items.TORAGS_PLATELEGS_25,
                Items.TORAGS_PLATELEGS_50,
                Items.TORAGS_PLATELEGS_75,
                Items.TORAGS_PLATELEGS_100,
            )
    }
}
