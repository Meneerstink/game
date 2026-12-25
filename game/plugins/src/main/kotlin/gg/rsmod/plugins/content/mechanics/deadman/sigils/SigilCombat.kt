package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.HitType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula

/**
 * PROJECT48 SIGILS - the one file the combat code calls (a single line per hook, not 65). The hooks sit in `Pawn.dealHit`
 * (content/combat/PawnExt.kt): [accuracy] and [maxHit] where the formula is rolled, [modifyDamage] on the rolled damage (the attacker's
 * damage sigils AND the target's damage-reduction sigils) and [afterHit] once the hit exists (heals, curses, recoil). Every function
 * returns its input unchanged when no sigil applies, so a player without sigils pays only the [any] check.
 * The per-sigil effects are added below, one block per sigil row (S01..S65), each commented with its wiki sentence.
 */
object SigilCombat {
    enum class Style { MELEE, RANGED, MAGIC, OTHER }

    /** Whether any sigil is attuned at all (the cheap early exit of every hook). */
    fun any(player: Player): Boolean = Sigils.attuned(player).isNotEmpty()

    fun styleOf(formula: CombatFormula): Style =
        when (formula) {
            is MeleeCombatFormula -> Style.MELEE
            is RangedCombatFormula -> Style.RANGED
            is MagicCombatFormula -> Style.MAGIC
            else -> Style.OTHER
        }

    fun styleOf(type: HitType): Style =
        when (type) {
            // The CRIT_ types are the same styles (boss scripts - ToA, the old Wilderness bosses - send them for their big hits).
            HitType.MELEE, HitType.CRIT_MELEE -> Style.MELEE
            HitType.RANGE, HitType.CRIT_RANGE -> Style.RANGED
            HitType.MAGIC, HitType.CRIT_MAGIC -> Style.MAGIC
            else -> Style.OTHER
        }

    /** Hit chance (0..1) of [attacker] against [target] after the sigils of the attacker. */
    fun accuracy(
        attacker: Pawn,
        target: Pawn,
        accuracy: Double,
        formula: CombatFormula,
    ): Double {
        val result = withSigils(attacker, target, accuracy, formula) * gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.dragonAccuracy(attacker, target)
        // Debug toolkit (owner 21-11): the hit chance of every player attack roll, so a sigil is measured by reading this line
        // instead of counting hits for minutes. Only written while the combat trace is on.
        if (attacker is Player) {
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) {
                val to = (target as? Player)?.username ?: (target as? Npc)?.let { "npc ${it.id}#${it.index}" } ?: target.toString()
                "chance ${attacker.username} -> $to style=${styleOf(formula)} " +
                    "base=${String.format(java.util.Locale.ROOT, "%.4f", accuracy)} final=${String.format(java.util.Locale.ROOT, "%.4f", result)}"
            }
        }
        return result
    }

    private fun withSigils(
        attacker: Pawn,
        target: Pawn,
        accuracy: Double,
        formula: CombatFormula,
    ): Double {
        if (attacker !is Player || !any(attacker)) return accuracy
        var factor = 1.0
        // S02 Deft Strikes (+10% vs non-player enemies), S24 Precision (+20% vs all monsters), S37 Meticulousness (+30% vs NPCs, the
        // higher-tier variant of Deft Strikes): they do not stack, the strongest one counts.
        if (target is Npc) {
            if (Sigils.effective(attacker, Sigil.DEFT_STRIKES)) factor = maxOf(factor, 1.10)
            if (Sigils.effective(attacker, Sigil.PRECISION)) factor = maxOf(factor, 1.20)
            if (Sigils.effective(attacker, Sigil.METICULOUSNESS)) factor = maxOf(factor, 1.30)
        }
        val style = styleOf(formula)
        val special = attacker.attr[gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.SPECIAL_ATTACK_IN_PROGRESS] == true
        // Owner 23-11 S56: +50% accuracy for every hit of the next special, against players and monsters.
        if (special && Sigils.windowOpen(attacker, Sigil.FINALITY)) factor *= 1.50
        // S44 Binding: +75% magic accuracy on the next binding spell inside the window.
        if (style == Style.MAGIC && Sigils.windowOpen(attacker, Sigil.BINDING) && castingBindingSpell(attacker)) {
            factor *= 1.75
            Sigils.consumeWindow(attacker, Sigil.BINDING)
        }
        // S57 Rampage: alternating combat styles build a count (max 3); each count is +3% accuracy and damage.
        factor *= 1.0 + 0.03 * rampageCount(attacker, style)
        // S20 Barrows: +40% accuracy with Barrows weaponry against players and NPCs.
        if (Sigils.effective(attacker, Sigil.BARROWS) && wieldsBarrowsWeapon(attacker)) factor *= 1.40
        // S29 Adroit: +1% accuracy for each hitpoint the player is missing (players and NPCs).
        if (Sigils.effective(attacker, Sigil.THE_ADROIT)) {
            val missing = (attacker.getMaximumLifepoints() - attacker.getCurrentLifepoints()).coerceAtLeast(0)
            factor *= 1.0 + missing / 100.0
        }
        return if (factor == 1.0) accuracy else scaleRoll(accuracy, factor)
    }

    /**
     * The hit chance after the attack roll is multiplied by [factor] (OSRS: chance = 1 - (D+2)/(2(A+1)) when A > D, else A/(2(D+1))).
     * Only the chance is known here, so the roll ratio is rebuilt from it: exact for the large rolls of real fights.
     */
    fun scaleRoll(
        chance: Double,
        factor: Double,
    ): Double {
        val p = chance.coerceIn(0.0, 1.0)
        if (p <= 0.0) return 0.0
        return if (p > 0.5) {
            1.0 - (1.0 - p) / factor
        } else if (p * factor <= 0.5) {
            p * factor
        } else {
            1.0 - 1.0 / (4.0 * p * factor)
        }.coerceIn(0.0, 1.0)
    }

    /** Extra attack-bonus points of the attuned sigils for [slot] (added where the formula reads the equipment attack bonus). */
    fun attackBonus(
        pawn: Pawn,
        slot: BonusSlot,
    ): Int {
        if (pawn !is Player || !any(pawn)) return 0
        var bonus = 0
        when (slot) {
            // S15 Meticulous Mage: magic accuracy +40.
            BonusSlot.ATTACK_MAGIC -> if (Sigils.effective(pawn, Sigil.THE_METICULOUS_MAGE)) bonus += 40
            // S17 Rigorous Ranger: ranged accuracy +20.
            BonusSlot.ATTACK_RANGED -> if (Sigils.effective(pawn, Sigil.THE_RIGOROUS_RANGER)) bonus += 20
            // S51 Formidable Fighter: melee accuracy +30 in stab, slash and crush.
            BonusSlot.ATTACK_STAB, BonusSlot.ATTACK_SLASH, BonusSlot.ATTACK_CRUSH ->
                if (Sigils.effective(pawn, Sigil.THE_FORMIDABLE_FIGHTER)) bonus += 30
            else -> {}
        }
        return bonus
    }

    /** Extra defence-bonus points of the attuned sigils for [slot]: S23 Fortification +50, S40 Rampart +100 (no stacking). */
    fun defenceBonus(
        pawn: Pawn,
        slot: BonusSlot,
    ): Int {
        if (pawn !is Player || !any(pawn)) return 0
        return when (slot) {
            BonusSlot.DEFENCE_STAB, BonusSlot.DEFENCE_SLASH, BonusSlot.DEFENCE_CRUSH, BonusSlot.DEFENCE_RANGED ->
                if (Sigils.effective(pawn, Sigil.THE_RAMPART)) 100 else if (Sigils.effective(pawn, Sigil.FORTIFICATION)) 50 else 0
            else -> 0
        }
    }

    /** Max hit of [attacker] against [target] after the sigils of the attacker. */
    fun maxHit(
        attacker: Pawn,
        target: Pawn,
        maxHit: Double,
        formula: CombatFormula,
    ): Double {
        if (attacker !is Player || !any(attacker)) return maxHit
        return maxHit
    }

    /** The rolled [damage] of a hit after the sigils of the attacker (damage dealt) and of the target (damage taken). */
    fun modifyDamage(
        attacker: Pawn,
        target: Pawn,
        damage: Double,
        type: HitType,
        landed: Boolean,
    ): Double {
        var result = damage
        if (attacker is Player && any(attacker)) result = dealt(attacker, target, result, type, landed)
        if (target is Player && any(target)) result = taken(target, attacker, result, type)
        return result
    }

    private fun dealt(
        attacker: Player,
        target: Pawn,
        damage: Double,
        type: HitType,
        landed: Boolean,
    ): Double {
        if (!landed) return damage
        var result = damage
        // S01 Consistency: every attack does +1 damage to the target.
        if (Sigils.effective(attacker, Sigil.CONSISTENCY)) result += 1.0
        // S51 Formidable Fighter: "Upon a successful hit, you have a 30% chance for your next hit to deal +10 damage" (see [formidable]).
        result += formidable(attacker, type, result)
        // S57 Rampage: +3% damage per count (Aggression was retired on 23-11).
        if (Sigils.effective(attacker, Sigil.RAMPAGE)) {
            result = Math.round(result * (1.0 + 0.03 * (attacker.attr[RAMPAGE_COUNT] ?: 0))).toDouble()
        }
        return result
    }

    private val FORMIDABLE_NEXT_HIT = gg.rsmod.game.model.attr.AttributeKey<Boolean>()
    const val FORMIDABLE_BONUS = 10.0
    private const val FORMIDABLE_CHANCE = 0.30

    /**
     * S51 Formidable Fighter (wiki): "Upon a successful hit, you have a 30% chance for your next hit to deal +10 damage. The chance to
     * deal +10 damage on your next hit does not apply to special attacks." Returns the bonus of THIS landed hit (10 when the previous
     * successful hit armed it) and rolls the chance for the next one. A successful hit = a landed hit that deals damage. The sigil is a
     * melee sigil (its other half is melee accuracy), so only melee hits arm and spend it; a special attack never rolls the chance,
     * and it leaves an armed bonus waiting for the next normal hit.
     */
    private fun formidable(
        attacker: Player,
        type: HitType,
        damage: Double,
    ): Double {
        if (styleOf(type) != Style.MELEE || !Sigils.effective(attacker, Sigil.THE_FORMIDABLE_FIGHTER)) return 0.0
        if (attacker.attr[gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.SPECIAL_ATTACK_IN_PROGRESS] == true) return 0.0
        if (damage <= 0.0) return 0.0
        val bonus = if (attacker.attr[FORMIDABLE_NEXT_HIT] == true) FORMIDABLE_BONUS else 0.0
        val armed = attacker.world.randomDouble() < FORMIDABLE_CHANCE
        attacker.attr[FORMIDABLE_NEXT_HIT] = armed
        if (armed) {
            SigilFx.proc(attacker, Sigil.THE_FORMIDABLE_FIGHTER)
            // OSRS line (DMM Armageddon video x_-SE55x4E0 18:20, SIGIL-TEKST-BRON).
            attacker.message("Your Sigil of the Formidable Fighter enhances the strength of your next melee attack.")
        }
        return bonus
    }

    /**
     * A death drops an armed Formidable bonus, with the OSRS line. Source: DMM Armageddon video x_-SE55x4E0 02:14-02:20 (run 4, 2 frames/s):
     * 'enhances the strength of your next melee attack' -> 'Oh dear, you are dead!' -> at the respawn, beside 'You have 50 minutes of PvP
     * protection left.', 'Your Sigil of the Formidable Fighter cools down, its energy dissipating.' No timer: the wiki says only "your next hit".
     */
    fun onDeath(player: Player) {
        if (player.attr[FORMIDABLE_NEXT_HIT] != true) return
        player.attr[FORMIDABLE_NEXT_HIT] = false
        player.message("Your Sigil of the Formidable Fighter cools down, its energy dissipating.")
    }

    private fun taken(
        target: Player,
        attacker: Pawn,
        damage: Double,
        type: HitType,
    ): Double {
        if (damage <= 0.0) return damage
        var result = damage
        if (attacker is Npc) result = fromMonster(target, result)
        // S38 Pious Protection: 35% less damage of a style while the matching protection prayer is on, 5% more while a protection prayer
        // of another style is on (on top of what the prayer itself does).
        if (Sigils.effective(target, Sigil.PIOUS_PROTECTION)) {
            val cls = when (styleOf(type)) {
                Style.MELEE -> gg.rsmod.game.model.combat.CombatClass.MELEE
                Style.RANGED -> gg.rsmod.game.model.combat.CombatClass.RANGED
                Style.MAGIC -> gg.rsmod.game.model.combat.CombatClass.MAGIC
                else -> null
            }
            if (cls != null) {
                val right = target.isProtectedFrom(cls)
                val wrong = !right && gg.rsmod.game.model.combat.CombatClass.values().any { it != cls && target.isProtectedFrom(it) }
                if (right) result = Math.floor(result * 0.65) else if (wrong) result = Math.floor(result * 1.05)
            }
        }
        return result
    }

    /** S39 Titanium (-25%) and S07 Resistance (-15%): "all attacks from monsters"; they do not stack (Titanium wins). */
    private fun fromMonster(
        target: Player,
        damage: Double,
    ): Double =
        when {
            Sigils.effective(target, Sigil.TITANIUM) -> Math.floor(damage * 0.75)
            Sigils.effective(target, Sigil.RESISTANCE) -> Math.floor(damage * 0.85)
            else -> damage
        }

    /** The hit types that are an attack (not poison, venom, disease, burn, reflected damage or a heal). */
    private val ATTACK_TYPES =
        setOf(HitType.REGULAR_HIT, HitType.MELEE, HitType.RANGE, HitType.MAGIC, HitType.CRIT_MELEE, HitType.CRIT_RANGE, HitType.CRIT_MAGIC)

    /**
     * The damage of a hit that does NOT come through `Pawn.dealHit`: a boss mechanic (fire rain, waves, explosions, a share of the
     * hitpoints ...) dealt with `Pawn.hit(damage, type, source = npc)`. Without this the monster sigils only worked on standard attacks.
     * Titanium / Resistance: "all attacks from monsters" ([source] is an Npc). `dealHit` uses the other `hit` overload (no source), so nothing is counted twice.
     */
    fun directHit(
        target: Pawn,
        source: Pawn?,
        damage: Int,
        type: HitType,
    ): Int {
        if (damage <= 0 || source == null || source === target || target !is Player || type !in ATTACK_TYPES || !any(target)) return damage
        if (SHARE_OF_DEALT_HIT.get()) return damage
        var result = damage.toDouble()
        if (source is Npc) result = fromMonster(target, result)
        return result.toInt()
    }

    private val SHARE_OF_DEALT_HIT: ThreadLocal<Boolean> = ThreadLocal.withInitial { false }

    /**
     * Deals a hit whose damage is a SHARE of a hit that already went through `dealHit` (Karil's second hit = half of the first, the
     * Twinflame staff's second spell = 40% of the first). The sigils are already inside that first hit, so [directHit] leaves this one
     * alone, so monster damage reduction is not applied twice.
     */
    fun <T> shareOfDealtHit(block: () -> T): T {
        val before = SHARE_OF_DEALT_HIT.get()
        SHARE_OF_DEALT_HIT.set(true)
        try {
            return block()
        } finally {
            SHARE_OF_DEALT_HIT.set(before)
        }
    }

    /** After the hit is created: heals, curses and recoil of the attacker's and the target's sigils. */
    fun afterHit(
        attacker: Pawn,
        target: Pawn,
        hit: gg.rsmod.game.model.Hit,
        type: HitType,
        landed: Boolean,
    ) {
        if (attacker is Player && any(attacker)) attackerAfterHit(attacker, target, hit, type, landed)
        if (target is Player && any(target)) targetAfterHit(target, attacker, hit, type, landed)
    }

    private fun attackerAfterHit(
        attacker: Player,
        target: Pawn,
        hit: gg.rsmod.game.model.Hit,
        type: HitType,
        landed: Boolean,
    ) {
        // S56 Finality: the window is used up by SpecialAttacks.execute once the whole special is performed (all its hits receive the accuracy bonus).
        if (!landed) return
        // S54 Ruthless Ranger / S52 Menacing Mage: damage over time.
        SigilDots.onLanded(attacker, target, type)
        // S66 Feral Fighter: 20% on melee damage - next attack (two against an npc) at 1.2 seconds.
        feralOnHit(attacker, target, hit, type)
        // S27 Restoration: on a successful hit restore 10% of the damage dealt (rounded up) to hitpoints - players and NPCs, not special
        // attacks (multi-target attacks are not told apart from single hits here: see the dossier).
        if (Sigils.effective(attacker, Sigil.RESTORATION) &&
            attacker.attr[gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.SPECIAL_ATTACK_IN_PROGRESS] != true &&
            !multiTargetAttack(attacker, target, type)
        ) {
            hit.addAction {
                val dealt = hitmarks.sumOf { it.damage }
                if (dealt > 0) attacker.heal(Math.ceil(dealt / 10.0).toInt())
            }
        }
    }

    private fun targetAfterHit(
        target: Player,
        attacker: Pawn,
        hit: gg.rsmod.game.model.Hit,
        type: HitType,
        landed: Boolean,
    ) {
        // S53 Porcupine: while the window is open every hit taken recoils 4 damage to the attacker - 2 in the 3-50 and 51-70 brackets.
        if (landed && Sigils.windowOpen(target, Sigil.THE_PORCUPINE) && attacker !== target && attacker.isAlive()) {
            attacker.hit(porcupineRecoil(target), HitType.REFLECTED, source = target)
        }
    }

    /**
     * The wiki's values "on level 3-50 / 51-70 worlds": OSRS runs one world per bracket; here the bracket is the player's own
     * ([gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of]: by combat level, never below the highest bracket he reached).
     */
    private fun bracketOf(player: Player) = gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of(player)

    /** S53 Porcupine: "recoil 4 damage ... On level 3-50 and 51-70 worlds: ... recoil 2 damage". */
    fun porcupineRecoil(player: Player): Int =
        if (bracketOf(player).ordinal < gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B71_90.ordinal) 2 else 4

    /** S52 Menacing Mage: "The curse deals 18 damage (12 damage in the level 3-50 combat bracket)". */
    fun curseDamage(player: Player): Int = if (bracketOf(player) == gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B3_50) 12 else 18

    /** S54 Ruthless Ranger: "The effect deals 15 damage (10 damage in the level 3-50 combat bracket)". */
    fun crippleDamage(player: Player): Int = if (bracketOf(player) == gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket.B3_50) 10 else 15

    private val RAMPAGE_COUNT = gg.rsmod.game.model.attr.AttributeKey<Int>()
    private val RAMPAGE_STYLE = gg.rsmod.game.model.attr.AttributeKey<Style>()
    private val RAMPAGE_CYCLE = gg.rsmod.game.model.attr.AttributeKey<Int>()
    private const val RAMPAGE_RESET_TICKS = 10

    /** Updates and returns the rampage count for an attack of [style] (S57): +1 on a changed style (max 3), reset on the same style or after 6 s idle. */
    private fun rampageCount(
        attacker: Player,
        style: Style,
    ): Int {
        if (!Sigils.effective(attacker, Sigil.RAMPAGE)) return 0
        val now = attacker.world.currentCycle
        // One attack may ask its hit chance more than once (a two-hit special, a second target of a multi-target attack): the same
        // style in the same tick is the same attack and leaves the count as it is.
        if (attacker.attr[RAMPAGE_CYCLE] == now && attacker.attr[RAMPAGE_STYLE] == style) return attacker.attr[RAMPAGE_COUNT] ?: 0
        val last = attacker.attr[RAMPAGE_STYLE]
        val idle = now - (attacker.attr[RAMPAGE_CYCLE] ?: Int.MIN_VALUE / 2) > RAMPAGE_RESET_TICKS
        val before = if (idle) 0 else attacker.attr[RAMPAGE_COUNT] ?: 0
        val changed = last != null && last != style && !idle
        val count = if (changed) minOf(RAMPAGE_MAX, before + 1) else if (last == style) 0 else before
        if (count > (attacker.attr[RAMPAGE_COUNT] ?: 0)) SigilFx.rampage(attacker, count)
        // OSRS lines (DMM video fgfVGXW2vwI 00:58-03:22, chat OCR run 4; that season's maximum was 5, ours is 3 per the wiki). The
        // green line (frame colour ~006000) is cut off in the frame ("devastating b" / "your opponents."): "blows to" is read from the wrap.
        if (changed) {
            if (count == RAMPAGE_MAX && before < RAMPAGE_MAX) {
                attacker.message("<col=006000>Your Sigil of Rampage is radiating with energy, making you deal devastating blows to your opponents.</col>")
            }
            attacker.message("Your Sigil of Rampage glows with power, making your attacks stronger. Your rampage count is: $count")
        } else if (last == style && before > 0) {
            attacker.message("Your Sigil of Rampage cools down as your attack style remains unchanged.")
        }
        attacker.attr[RAMPAGE_STYLE] = style
        attacker.attr[RAMPAGE_COUNT] = count
        attacker.attr[RAMPAGE_CYCLE] = now
        if (count > 0) coolDownWhenIdle(attacker, now)
        return count
    }

    private const val RAMPAGE_MAX = 3

    /** "Your rampage count will reset after not attacking for 6 seconds" - with the OSRS line, at the moment it happens. */
    private fun coolDownWhenIdle(
        attacker: Player,
        cycle: Int,
    ) {
        attacker.world.queue {
            wait(RAMPAGE_RESET_TICKS + 1)
            if (!attacker.isOnline || attacker.attr[RAMPAGE_CYCLE] != cycle || (attacker.attr[RAMPAGE_COUNT] ?: 0) == 0) return@queue
            attacker.attr[RAMPAGE_COUNT] = 0
            attacker.message("Your Sigil of Rampage cools down as you haven't attacked in a while.")
        }
    }

    /** The combat spell of the attack that is being dealt now, if it is a spell. */
    private fun currentSpell(player: Player): gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell? =
        ((player.attr[gg.rsmod.plugins.content.combat.Combat.CASTING_SPELL] as Any?)
            ?: (player.attr[gg.rsmod.plugins.content.combat.Combat.SPELL_OF_THIS_ATTACK] as Any?)) as? gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell

    /**
     * S27 Restoration "excludes attacks on multiple targets": the two attacks of this server that hit more than one target are a
     * Burst / Barrage spell and a thrown chinchompa, both only where they really spread - attacker and target in a multi-way area
     * (the same rule as MagicCombatStrategy.collectTargets and the chinchompa splash).
     */
    private fun multiTargetAttack(
        attacker: Player,
        target: Pawn,
        type: HitType,
    ): Boolean {
        val spreads =
            when (styleOf(type)) {
                Style.MAGIC -> currentSpell(attacker)?.multiTarget == true
                Style.RANGED ->
                    gg.rsmod.plugins.content.combat.strategy.ranged.Chinchompas.isChinchompa(attacker.getEquipment(EquipmentType.WEAPON)?.id)
                else -> false
            }
        return spreads && attacker.tile.isMulti(attacker.world) && target.tile.isMulti(attacker.world)
    }

    /** S17 Rigorous Ranger: "a 50% chance of saving ammunition when using Ranged weapons, except when throwing Chinchompas". */
    fun savesAmmo(player: Player): Boolean {
        if (!Sigils.effective(player, Sigil.THE_RIGOROUS_RANGER)) return false
        if (gg.rsmod.plugins.content.combat.strategy.ranged.Chinchompas.isChinchompa(player.getEquipment(EquipmentType.WEAPON)?.id)) return false
        return player.world.randomDouble() < 0.50
    }

    /** S15 Meticulous Mage: "a 50% chance of saving runes or staff charges when using Magic". */
    fun savesRunes(player: Player): Boolean = Sigils.effective(player, Sigil.THE_METICULOUS_MAGE) && player.world.randomDouble() < 0.50

    private fun castingBindingSpell(player: Player): Boolean {
        val spell = currentSpell(player)
        return spell == gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.BIND ||
            spell == gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.SNARE ||
            spell == gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.ENTANGLE
    }

    /** S47: the energy a special costs; 10 less (when it costs more than 10) while the Specialised Strikes window is open. */
    fun specialCost(
        player: Player,
        cost: Int,
    ): Int {
        // TOA-INVOCATIONS 1b Overly Draining (summary 6757: 'Special Attacks: Use 100% of your energy.'): inside a ToA raid with it.
        val raid = gg.rsmod.plugins.content.activity.toa.ToaLobby.of(player.world).raid(player.uid)
        if (raid != null && raid.contains(player) && "Overly Draining" in raid.settings.invocations) return 100
        return if (cost > 10 && Sigils.windowOpen(player, Sigil.SPECIALISED_STRIKES)) cost - 10 else cost
    }

    /** The window of a one-shot sigil was used up by the special attack that just fired. */
    fun windowUsed(player: Player) {
        Sigils.consumeWindow(player, Sigil.SPECIALISED_STRIKES)
        // SIGIL-TEKST-BRON 23-11: green line from the same DMM video (strikes-sheet.jpg).
        player.message("<col=006000>Your Sigil of Specialised Strikes reduces the cost of your special attack.</col>")
    }

    private val BARROWS_WEAPONS = listOf("dharok's greataxe", "verac's flail", "torag's hammers", "guthan's warspear", "karil's crossbow", "ahrim's staff")

    private fun wieldsBarrowsWeapon(player: Player): Boolean {
        val id = player.getEquipment(EquipmentType.WEAPON)?.id ?: return false
        val name = player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name.lowercase()
        return BARROWS_WEAPONS.any { name.startsWith(it) }
    }

    /** Weapons that the Gunslinger does not speed up (wiki: the Crystal bow, Bow of Faerdhinen and Morrigan's throwing axe). */
    private fun gunslingerExcluded(
        pawn: Player,
        weaponId: Int?,
    ): Boolean {
        if (weaponId == null) return false
        val name = pawn.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, weaponId).name.lowercase()
        return name.contains("crystal bow") || name.contains("faerdhinen") || name.contains("morrigan")
    }

    /** S35 Swashbuckler (melee) and S30 Gunslinger (ranged): one tick faster for a base attack speed above 4. */
    fun baseSpeed(
        pawn: Pawn,
        weaponId: Int?,
        speed: Int,
        combatClass: gg.rsmod.game.model.combat.CombatClass?,
    ): Int {
        if (pawn !is Player || speed <= 4 || !any(pawn)) return speed
        return when (combatClass) {
            gg.rsmod.game.model.combat.CombatClass.MELEE -> if (Sigils.effective(pawn, Sigil.THE_SWASHBUCKLER)) speed - 1 else speed
            gg.rsmod.game.model.combat.CombatClass.RANGED ->
                if (Sigils.effective(pawn, Sigil.THE_GUNSLINGER) && !gunslingerExcluded(pawn, weaponId)) speed - 1 else speed
            else -> speed
        }
    }

    /** S19 Arcane Swiftness: one tick faster for a magic weapon with a base attack speed above 4. */
    fun magicSpeed(
        pawn: Pawn,
        speed: Int,
    ): Int = if (pawn is Player && speed > 4 && Sigils.effective(pawn, Sigil.ARCANE_SWIFTNESS)) speed - 1 else speed

    /** S34 Lightbearer sigil: ticks between two 10% special-energy restores (25 = 15 s, 17 = 10 s with the ring), or null without the sigil. */
    fun specRegenTicks(
        player: Player,
        wearingRing: Boolean,
    ): Int? = if (Sigils.effective(player, Sigil.THE_LIGHTBEARER)) (if (wearingRing) 17 else 25) else null

    // ---- S66 Feral Fighter (SIGIL-FERAL-FIGHTER, Wiki Deadman: Reborn/Sigils, owner 04-12): "Upon dealing melee damage, you have a
    // 20% chance to set your attack speed to 1.2 seconds for your next attack against a player, or for your next two attacks
    // against monsters, within the next 12 seconds."
    const val FERAL_CHANCE = 0.20
    const val FERAL_SPEED = 2 // 1.2 seconds
    const val FERAL_WINDOW_TICKS = 20 // 12 seconds
    private val FERAL_CHARGES = gg.rsmod.game.model.attr.AttributeKey<Int>(resetOnDeath = true)
    private val FERAL_UNTIL = gg.rsmod.game.model.attr.AttributeKey<Int>(resetOnDeath = true)

    fun feralCharges(player: Player): Int =
        if (player.world.currentCycle <= (player.attr[FERAL_UNTIL] ?: -1)) player.attr[FERAL_CHARGES] ?: 0 else 0

    /** A landed melee hit of a Feral Fighter: on damage, 20% to make the next attack (two against an npc) 1.2 seconds. */
    private fun feralOnHit(
        attacker: Player,
        target: Pawn,
        hit: gg.rsmod.game.model.Hit,
        type: HitType,
    ) {
        if (type != HitType.MELEE || !Sigils.effective(attacker, Sigil.THE_FERAL_FIGHTER)) return
        hit.addAction {
            if (hitmarks.sumOf { it.damage } <= 0) return@addAction
            if (attacker.world.randomDouble() >= FERAL_CHANCE) return@addAction
            feralArm(attacker, target is Player)
        }
    }

    /**
     * Arms the Feral Fighter and speeds up the attack that is already waiting: the next swing comes [FERAL_SPEED] ticks after the
     * attack that procced it (or at once when that is already past); against an npc one more charge stays for the swing after it.
     */
    fun feralArm(
        attacker: Player,
        againstPlayer: Boolean,
    ) {
        val now = attacker.world.currentCycle
        var charges = if (againstPlayer) 1 else 2
        val last = attacker.attr[gg.rsmod.plugins.content.items.osrs.GraniteMaul.LAST_ATTACK_CYCLE]
        if (last != null && attacker.timers.has(gg.rsmod.game.model.timer.ATTACK_DELAY)) {
            val wanted = maxOf(1, FERAL_SPEED - (now - last))
            if (attacker.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] > wanted) {
                attacker.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] = wanted
            }
            charges--
        }
        attacker.attr[FERAL_CHARGES] = charges
        attacker.attr[FERAL_UNTIL] = now + FERAL_WINDOW_TICKS
        SigilFx.proc(attacker, Sigil.THE_FERAL_FIGHTER)
    }

    /** Combat.postAttack: a remaining Feral charge makes the delay after this melee attack [FERAL_SPEED] ticks. */
    fun feralAfterAttack(pawn: Pawn) {
        if (pawn !is Player) return
        val charges = feralCharges(pawn)
        if (charges <= 0) return
        if (gg.rsmod.plugins.content.combat.CombatConfigs.getCombatClass(pawn) != gg.rsmod.game.model.combat.CombatClass.MELEE) return
        val current = if (pawn.timers.has(gg.rsmod.game.model.timer.ATTACK_DELAY)) pawn.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] else 0
        if (current > FERAL_SPEED) pawn.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] = FERAL_SPEED
        pawn.attr[FERAL_CHARGES] = charges - 1
    }

    /** True when [pawn] is an npc (sigils such as Deft Strikes only work against non-player enemies). */
    fun isNpc(pawn: Pawn): Boolean = pawn is Npc
}
