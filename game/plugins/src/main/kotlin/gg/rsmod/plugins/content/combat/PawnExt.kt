package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AGGRESSOR
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.attr.LAST_HIT_ATTR
import gg.rsmod.game.model.attr.LAST_HIT_BY_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.PawnHit
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.POISON_TIMER
import gg.rsmod.game.model.timer.VENOM_TIMER
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.combat.CombatConfigs.getCombatClass
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.content.mechanics.combatresponse.DamageResponse
import gg.rsmod.plugins.content.mechanics.lifesteal.GuthanLifesteal
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.statdrain.AhrimBlightedAura
import gg.rsmod.plugins.content.mechanics.statdrain.KarilAgilityDrain
import gg.rsmod.plugins.content.mechanics.statdrain.ToragEnergyDrain
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Redemption
import gg.rsmod.plugins.content.mechanics.prayer.Smite
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import java.lang.ref.WeakReference
import kotlin.random.Random

/**
 * @author Tom <rspsmods@gmail.com>
 */

/** Default `minHit` of every [dealHit] overload: the formula-driven hit with no caller-set minimum. */
const val DEFAULT_MIN_HIT = 0.1

/**
 * OSRS damage roll (OSRS Wiki "Damage per second/Melee", "/Ranged", "/Magic"): a successful hit deals a uniformly
 * random whole number from 0 up to and including the floored max hit, and a successful hit that rolls 0 is changed
 * to 1 (the pages' average "Max hit/2 + 1/(Max hit+1)"). A caller-set minimum (special attacks, scripted damage)
 * becomes the lowest whole damage instead, so an exact hit (`minHit = maxHit - 0.1`) stays exact.
 */
fun rollDamage(
    minHit: Double,
    maxHit: Double,
    random: Random = Random.Default,
): Int {
    val high = kotlin.math.floor(maxHit + 1e-9).toInt()
    if (high <= 0) return 0
    if (minHit <= DEFAULT_MIN_HIT) return maxOf(1, random.nextInt(0, high + 1))
    val low = kotlin.math.ceil(minHit - 1e-9).toInt().coerceIn(0, high)
    return random.nextInt(low, high + 1)
}

fun Pawn.isAttacking(): Boolean = attr[COMBAT_TARGET_FOCUS_ATTR]?.get() != null

fun Pawn.isBeingAttacked(): Boolean = timers.has(ACTIVE_COMBAT_TIMER)

fun Pawn.getCombatTarget(): Pawn? = attr[COMBAT_TARGET_FOCUS_ATTR]?.get()

fun Pawn.setCombatTarget(target: Pawn) {
    attr[COMBAT_TARGET_FOCUS_ATTR] = WeakReference(target)
}

fun Pawn.clearActiveCombatTimer() {
    timers.remove(ACTIVE_COMBAT_TIMER)
    timers.remove(Combat.PJ_TIMER)
}

fun Pawn.getAggressor(): Pawn? = attr[AGGRESSOR]?.get()

fun Pawn.getLastHit(): Pawn? = attr[LAST_HIT_ATTR]?.get()

fun Pawn.getLastHitBy(): Pawn? = attr[LAST_HIT_BY_ATTR]?.get()

/**
 * The last attacker only while it still exists: an npc removed from the world (breachclose, despawn, index -1) or dead, or a
 * player who logged out, no longer counts. Deadman audit 2026-09-28 (owner live test): a removed TzTok-Jad / Porazdir kept its
 * victim "under attack" for the rest of the combat timer, so in single-way he could not attack Jad-Rek and a new breach monster
 * could not attack him.
 */
fun Pawn.liveLastHitBy(): Pawn? =
    getLastHitBy()?.takeIf { p ->
        !p.isDead() && when (p) {
            is gg.rsmod.game.model.entity.Npc -> p.world.npcs.contains(p)
            is Player -> p.isOnline
            else -> true
        }
    }

/** Single-way rule: within the PJ window ([Combat.PJ_TIMER], [Combat.pjTicks]) this pawn is being fought by someone that still exists, other than [other]. */
// Owner and his familiar are one attacker for the single-way rules (Combat.sameSide, owner A9 2026-10-11).
fun Pawn.isAttackedByOtherThan(other: Pawn): Boolean {
    if (this is Npc && gg.rsmod.plugins.content.combat.scripts.impl.GlacorCombatScript.reservedByOther(this, other)) return true
    gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.reservation(this)?.let { opponent ->
        if (!Combat.sameSide(opponent, other) && !gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.ownsOpponent(this, other)) return true
    }
    gg.rsmod.plugins.content.scrolls.ClueGuardianPvp.reservation(this)?.let { opponent ->
        if (!Combat.sameSide(opponent, other)) return true
    }
    SinglesPlus.reservation(this)?.let { opponent ->
        return !Combat.sameSide(opponent, other) && !SinglesPlus.ignoresReservation(this, other, opponent)
    }
    return timers.has(Combat.PJ_TIMER) && liveLastHitBy().let {
        it != null && !Combat.sameSide(it, other) && !safeZoneFrees(this, other, it) && !SinglesPlus.ignoresReservation(this, other, it) &&
            !gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsCombat.ignoresReservation(this, other, it) &&
            !gg.rsmod.plugins.content.scrolls.ClueGuardianPvp.ignoresNpc(this, other, it) &&
            !gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.ignoresReservation(this, other, it)
    }
}

/**
 * SPELER-20261229-32 (owner 2026-12-30: "de timer in safezones moet niet gelden"): in a guarded city nobody waits out the window. A player
 * there may turn to any monster at once, and that monster may hit back; a monster there is free as soon as the player who hit it last no longer
 * fights it. A fight that is still going on stays his, and a second monster still does not join in by itself.
 */
internal fun safeZoneFrees(
    pawn: Pawn,
    other: Pawn,
    last: Pawn,
    safe: Boolean = AreaState.isSafe(pawn.tile, pawn.world.gameContext.home),
): Boolean =
    safe &&
        when (pawn) {
            is Player -> other is Npc && pawn.getCombatTarget()?.let { Combat.sameSide(it, other) } == true
            is Npc -> {
                fun fights(a: Pawn?, b: Pawn) = a != null && Combat.sameSide(a, b)
                !fights(last.getCombatTarget(), pawn) && !fights(pawn.getCombatTarget(), last) &&
                    !fights((last as? Npc)?.owner?.getCombatTarget(), pawn)
            }
            else -> false
        }

fun Pawn.removeCombatTarget() = attr.remove(COMBAT_TARGET_FOCUS_ATTR)

fun Pawn.canEngageCombat(target: Pawn): Boolean = Combat.canEngage(this, target)

fun Pawn.canAttack(
    target: Pawn,
    combatClass: CombatClass,
): Boolean = Combat.canAttack(this, target, combatClass)

fun Pawn.isAttackDelayReady(): Boolean = Combat.isAttackDelayReady(this)

/**
 * N84: a looping npc combat script waits here for its next attack instead of ending the fight. `wait(attackSpeed)` wakes one
 * tick before ATTACK_DELAY runs out (breach trace N24: delayReady=false delay=1), and a loop on `isAttackDelayReady()` then
 * dropped its target after every attack. Darkan NPCCombat.java:48-61 (process): every tick the delay counts down and the npc
 * attacks when it reaches 0; only a lost target (or the npc's own death / removal) ends the fight - there is no tick limit, as in
 * Darkan (C4 review 2026-10-21: the earlier 32-tick limit had no donor). A wait longer than [PROBLEM_WAIT_TICKS] is traced as a
 * PROBLEM line (a timer that is not counting down) but does not end the fight.
 */
suspend fun QueueTask.awaitAttackDelay(pawn: Pawn): Boolean {
    var waited = 0
    while (!pawn.isAttackDelayReady()) {
        if (pawn.isDead() || pawn.getCombatTarget() == null || (pawn is Npc && !pawn.isSpawned())) return false
        if (++waited == PROBLEM_WAIT_TICKS) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.COMBAT) {
                "awaitAttackDelay: $pawn still waits for its attack delay after $waited ticks (target ${pawn.getCombatTarget()})"
            }
        }
        wait(1)
    }
    return pawn.getCombatTarget() != null
}

/** [awaitAttackDelay]: the longest real attack pause is a few attack speeds; this long a wait is traced as a PROBLEM. */
const val PROBLEM_WAIT_TICKS = 100

fun Pawn.combatRaycast(
    target: Pawn,
    distance: Int,
    projectile: Boolean,
): Boolean = Combat.raycast(this, target, distance, projectile)

fun Pawn.isPoisoned(): Boolean = timers.has(POISON_TIMER)

fun Pawn.isEnvenomed(): Boolean = timers.has(VENOM_TIMER)

suspend fun Pawn.canAttackMelee(
    it: QueueTask,
    target: Pawn,
    moveIfNeeded: Boolean,
): Boolean =
    Combat.areBordering(
        tile.x,
        tile.z,
        getSize(),
        getSize(),
        target.tile.x,
        target.tile.z,
        target.getSize(),
        target.getSize(),
    ) ||
        moveIfNeeded &&
        moveToAttackRange(it, target, distance = 0, projectile = false)

fun Pawn.dealHit(
    target: Pawn,
    formula: CombatFormula,
    minHit: Double = 0.1,
    delay: Int,
    onHit: (PawnHit) -> Unit = {
    },
): PawnHit {
    val accuracy = formula.getAccuracy(this, target) // the sigils of the attacker are inside the formula (PROJECT48)
    // K07: a Castle wars bracelet charged this game adds 20% against a flag carrier.
    val maxHit = gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsHandler.braceMaxHit(this, target, gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.maxHit(this, target, formula.getMaxHit(this, target), formula))
    val landHit = accuracy >= world.randomDouble()
    if (this is Player && target is Player) gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.noteAccuracy(this, accuracy)
    return dealHit(target, minHit, maxHit, landHit, delay, onHit, HitType.REGULAR_HIT)
}

/**
 * Sends the dealHit method while allowing the setting of [HitType]
 * @author Kevin Senez <ksenez94@gmail.com>
 */
fun Pawn.dealHit(
    target: Pawn,
    formula: CombatFormula,
    minHit: Double = 0.1,
    delay: Int,
    type: HitType,
    onHit: (PawnHit) -> Unit = {},
): PawnHit {
    val accuracy = formula.getAccuracy(this, target) // the sigils of the attacker are inside the formula (PROJECT48)
    // K07: a Castle wars bracelet charged this game adds 20% against a flag carrier.
    val maxHit = gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsHandler.braceMaxHit(this, target, gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.maxHit(this, target, formula.getMaxHit(this, target), formula))
    val landHit = accuracy >= world.randomDouble()
    if (this is Player && target is Player) gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.noteAccuracy(this, accuracy)
    return dealHit(target, minHit, maxHit, landHit, delay, onHit, type)
}

/**
 * Deals a hit to a target Pawn from this Pawn.
 *
 * @param target The target Pawn to deal the hit to.
 * @param maxHit The maximum possible hit damage.
 * @param landHit Whether the hit should successfully land on the target.
 * @param delay The delay before the hit is executed.
 * @param onHit An optional lambda that will be executed when the hit is successful.
 * @param hitType The type of hit being performed.
 * @return A PawnHit object containing information about the hit.
 */
fun Pawn.dealHit(
    target: Pawn,
    minHit: Double = 0.1,
    maxHit: Double,
    landHit: Boolean,
    delay: Int,
    onHit: (PawnHit) -> Unit = {},
    hitType: HitType,
    bonusDamage: Int = 0,
    applyDeflectProtection: Boolean = true,
    sourceSpellId: Int? = null,
): PawnHit {
    SinglesPlus.recordAttack(this, target)
    // DMM-ARMAGEDDON D1 (owner 20-11): every npc attack that reaches dealHit - also a boss's special/mechanic attack outside
    // Combat.postAttack - is an npc hit for the PJ timer (2.4 s no teleport), counted from the attack like postAttack does.
    if (this is Npc && target is Player) gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate.markNpcHit(target)
    gg.rsmod.plugins.content.scrolls.ClueGuardianPvp.recordAttack(attr[DAMAGE_CREDIT_ATTR]?.get() ?: this, target)
    gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.recordAttack(attr[DAMAGE_CREDIT_ATTR]?.get() ?: this, target)
    // Calculate the 1:1 real damage, applying a random factor.
    // Combat formulas and hitpoints use the same 1:1 real-damage unit. Keep the hitmark value
    // identical to the rolled damage so server state, hitbars and client hit splats agree.
    // POH combat dummy (owner 2026-09-29): every attack lands for the attacker's max hit.
    val combatDummy = target is Npc && target.attr[gg.rsmod.plugins.content.areas.poh.PlayerHouse.COMBAT_DUMMY_ATTR] == true
    @Suppress("NAME_SHADOWING")
    val spiderling = this is Player && target is Npc && target.id in intArrayOf(
        gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat.SPIDERLING,
        gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat.SPINDEL_SPIDERLING,
    )
    // N462: a content rule (ToA) can make the attack accurate or a max hit before the roll (PlayerAttackRules).
    val attackRule = if (this is Player && target is Npc) PlayerAttackRules.of(this, target, hitType) else PlayerAttackRules.Rule.NORMAL
    val forcedMax = combatDummy || spiderling || attackRule == PlayerAttackRules.Rule.MAX_HIT
    val accuracyScaled = attackRule == PlayerAttackRules.Rule.ACCURACY_SCALED && target is Npc &&
        (hitType == HitType.RANGE || hitType == HitType.MAGIC)
    val landHit = landHit || forcedMax || attackRule == PlayerAttackRules.Rule.ACCURATE || accuracyScaled
    // OSRS Wiki "Hit delay": "If the entity receiving the hit is processed earlier than the entity dealing the hit, then the hit will
    // be delayed by an additional one tick"; NPCs are processed before players. Every delay passed in here carries that tick (melee 1
    // = 0 + 1, ranged/magic 2 + ...), right for any hit on an NPC. Between two players PID decides: a receiver processed after the
    // dealer (World.pid) takes the hit without it (PV1 2026-10-03, conform combat pid).
    @Suppress("NAME_SHADOWING")
    val delay = if (this is Player && target is Player && delay > 0 && world.pid(target) > world.pid(this)) delay - 1 else delay
    var damage =
        when {
            forcedMax -> (kotlin.math.floor(maxHit + 1e-9).toInt().coerceAtLeast(0) + bonusDamage).toDouble()
            // RAIDTIJD-OSRS/06: P2 Wardens - always lands, damage share set by the attack roll (PlayerAttackRules.accuracyScaledRange).
            accuracyScaled -> {
                val (attackRoll, defenceRoll) = if (hitType == HitType.RANGE)
                    gg.rsmod.plugins.content.combat.formula.RangedCombatFormula.rolls(this, target as Npc)
                else gg.rsmod.plugins.content.combat.formula.MagicCombatFormula.rolls(this, target as Npc)
                // The Twisted bow's accuracy factor counts a second time at the P2 Wardens (TargetModifiers.twistedBowAccuracyFactor).
                val scaledAttack = if (hitType == HitType.RANGE)
                    (attackRoll * gg.rsmod.plugins.content.combat.formula.TargetModifiers.twistedBowAccuracyFactor(this as Player, target)).toInt()
                else attackRoll
                val range = PlayerAttackRules.accuracyScaledRange(kotlin.math.floor(maxHit + 1e-9).toInt().coerceAtLeast(0), scaledAttack, defenceRoll)
                (world.random(range) + bonusDamage).toDouble()
            }
            landHit -> (rollDamage(minHit, maxHit) + bonusDamage).toDouble()
            else -> 0.0
        }
    // PROJECT48 SIGILS: the attuned sigils of the attacker (more damage) and of the target (less damage taken) - one hook.
    damage = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.modifyDamage(this, target, damage, hitType, landHit)
    // Power of Death (staff of the dead, toxic staff, staff of light): halves melee damage taken; ends on damage without the staff.
    if (target is Player) {
        damage = gg.rsmod.plugins.content.items.osrs.StaffOfTheDead.modifyIncomingDamage(target, hitType, damage.toInt()).toDouble()
        // Elysian / Divine spirit shield passive (SpiritShields).
        damage = SpiritShields.modifyIncomingDamage(target, damage.toInt()).toDouble()
        // Dinh's bulwark 'Block': -20% from NPCs only (Wiki: not in PvP), 8 ticks after switching (DinhsBulwark).
        if (this is Npc) damage = gg.rsmod.plugins.content.activity.cox.DinhsBulwark.modifyIncoming(target, damage.toInt()).toDouble()
        // OSRS-ONTBREKEND-2012/05 Justiciar set effect: defence bonus / 3,000 less damage from NPCs (OsrsRaidUpgrades).
        damage = gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.modifyIncoming(this, target, hitType, damage.toInt()).toDouble()
    }
    // Tormented demons: fire shield and style prayer (see TormentedDemonCombatScript).
    // RCV-012 B7: misses reach the rule too - both donors count every hit, a miss included, toward the prayer switch.
    if (target is Npc && target.id in gg.rsmod.plugins.content.combat.scripts.impl.TormentedDemonCombatScript.ids && damage >= 0) {
        val weapon = (this as? Player)?.equipment?.get(3)?.id ?: -1
        val style = when (hitType) {
            HitType.RANGE -> CombatClass.RANGED
            HitType.MAGIC -> CombatClass.MAGIC
            else -> CombatClass.MELEE
        }
        damage = gg.rsmod.plugins.content.combat.scripts.impl.TormentedDemonCombatScript.modifyIncomingDamage(target, this, style, damage.toInt(), weapon).toDouble()
    }
    // DONOR-2312-BAZEN-KLEIN: a demonic gorilla takes nothing from the style it prays against and follows the player's style.
    if (target is Npc && gg.rsmod.plugins.content.bosses.gorillas.DemonicGorillas.isDemonic(target)) {
        val style = when (hitType) {
            HitType.RANGE -> CombatClass.RANGED
            HitType.MAGIC -> CombatClass.MAGIC
            else -> CombatClass.MELEE
        }
        damage = gg.rsmod.plugins.content.bosses.gorillas.DemonicGorillas.damageTaken(target, style, damage.toInt()).toDouble()
    }
    // Akrisae the Doomed prays against the style that hurt him (AkrisaeFight).
    if (target is Npc && target.id == gg.rsmod.plugins.content.npcs.definitions.barrows.AkrisaeFight.NPC) {
        val style = when (hitType) {
            HitType.RANGE -> CombatClass.RANGED
            HitType.MAGIC -> CombatClass.MAGIC
            else -> CombatClass.MELEE
        }
        damage = gg.rsmod.plugins.content.npcs.definitions.barrows.AkrisaeFight.damageTaken(target, style, damage.toInt()).toDouble()
    }
    // N635: Salarin the twisted only takes Strike spells (always the highest unlocked Bolt's max), recoil and venom (OSRS Wiki).
    if (target is Npc && gg.rsmod.plugins.content.combat.scripts.impl.SalarinTheTwisted.isSalarin(target)) {
        damage = gg.rsmod.plugins.content.combat.scripts.impl.SalarinTheTwisted.modifyIncomingDamage(target, this, hitType, damage.toInt(), landHit, sourceSpellId).toDouble()
    }
    // Corporeal Beast: melee and ranged damage is halved unless dealt with a Corpbane weapon on the stab style (OSRS Wiki).
    if (target is Npc && target.id == gg.rsmod.plugins.api.cfg.Npcs.CORPOREAL_BEAST && damage > 0) {
        damage = gg.rsmod.plugins.content.combat.scripts.impl.CorporealBeastCombatScript.modifyIncomingDamage(this, hitType, damage.toInt()).toDouble()
    }
    // N415: reject Kolodion's forbidden styles before launch-time XP, as well as at impact.
    if (target is Npc && damage > 0) {
        damage = gg.rsmod.plugins.content.areas.wilderness.MageArena.modifyIncomingDamage(target, this, hitType, damage.toInt()).toDouble()
        damage = gg.rsmod.plugins.content.areas.wilderness.MageArenaIIGuardians.modifyIncomingDamage(target, hitType, damage.toInt(), sourceSpellId).toDouble()
    }
    // Desert Treasure: Fareed only takes magic damage from water spells (quests/foundation/QuestBosses).
    if (target is Npc && damage > 0) {
        damage = gg.rsmod.plugins.content.quests.foundation.QuestBosses.modifyIncomingDamage(target, this, hitType, damage.toInt()).toDouble()
    }
    // Breach physical immunity and flat armour: an accurate zero roll still receives a negative-armour bonus.
    if (target is Npc && (damage > 0 || landHit)) {
        damage = gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.modifyIncomingDamage(target, hitType, damage.toInt(), source = this, accurate = landHit).toDouble()
    }
    // N522 bundle 5: the old Vet'ion takes no damage while his skeleton hellhounds live (Kronos-184 Vetion.block).
    if (target is Npc && damage > 0) {
        damage = gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses.modifyIncomingDamage(target, damage.toInt(), hitType).toDouble()
    }
    // N522 nachtrun deel 2: Calvar'ion only takes crush damage, and none while his hellhounds live (OSRS Wiki).
    if (target is Npc && damage > 0) {
        damage = gg.rsmod.plugins.content.areas.wilderness.bosses.CalvarionCombat.modifyIncomingDamage(target, this, hitType, damage.toInt()).toDouble()
    }
    // DONOR-2312-BAZEN-KLEIN: a boss that takes less of one style (Kraken: ranged 1/7, melee nothing).
    if (target is Npc) damage = gg.rsmod.plugins.content.bosses.BossFights.damageTaken(target, this, hitType, damage.toInt()).toDouble()
    // AUDIT-2612: zogres take a quarter without brutal arrows, Slagilith a third without a pickaxe.
    if (target is Npc) damage = gg.rsmod.plugins.content.combat.formula.WeaponBanes.damageTaken(this, target, hitType, damage.toInt()).toDouble()
    // OSRS flat armour of a few monsters (gargoyles -2, drakes 2, wyrms 1 ...): a fixed amount off, or on, every hit that lands.
    if (target is Npc) damage = gg.rsmod.plugins.content.combat.formula.FlatArmour.damageTaken(this, target, hitType, damage.toInt(), landHit).toDouble()
    // Preserve the hit's declared style and the damage before Deflect reduces it to zero.
    // Reading getCombatClass again on impact can use a different style after a weapon switch.
    val curseHitStyle = when (hitType) {
        HitType.MELEE -> CombatClass.MELEE
        HitType.RANGE -> CombatClass.RANGED
        HitType.MAGIC -> CombatClass.MAGIC
        else -> getCombatClass(this)
    }
    val deflectDamage = damage.toInt()
    if (applyDeflectProtection) {
        damage = AncientCurses.deflectDamageTaken(this, target, curseHitStyle, deflectDamage).toDouble()
    }
    // PETS-TIERS-3012: the icon over Death and Cold Blooded takes a fifth off, and follows the attacks on them.
    if (target is Npc) damage = gg.rsmod.plugins.content.skills.summoning.PetPrayers.struck(target, curseHitStyle, damage.toInt()).toDouble()
    var executeHit = landHit
    if (this is Player && target is Npc && !gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.canDamage(this, target, curseHitStyle, sourceSpellId)) {
        damage = 0.0
        executeHit = false
    }
    val automaticFinish = this is Player && target is Npc && landHit &&
        gg.rsmod.plugins.content.skills.slayer.SlayerEquipment.autoFinish(this, target, damage.toInt())
    if (automaticFinish) damage = target.getCurrentLifepoints().toDouble()
    val dmg = damage.toInt()

    // Handles death blow condition for Npc targets
    if (target is Npc) {
        if (target.combatDef.deathBlowLifepoints > -1 && !automaticFinish) {
            val deathBlowLifepoints = target.combatDef.deathBlowLifepoints
            // If the damage caused the target to have less than 50 health
            if (dmg >= target.getCurrentLifepoints() && target.getCurrentLifepoints() - dmg < deathBlowLifepoints) {
                // Limit the damage to leave the target at 50 health
                if (target.getCurrentLifepoints() > deathBlowLifepoints) {
                    damage = (target.getCurrentLifepoints() - deathBlowLifepoints).toDouble()
                } else {
                    executeHit = false
                }
            }
        }
    }

    // Create the hit object with the calculated damage, type, and delay
    gg.rsmod.game.model.GearTrace.event("HIT_RESOLVE", this, target) {
        val outcome = when {
            !landHit -> "MISS"
            !executeHit -> "IMMUNE_OR_BLOCKED"
            damage.toInt() == 0 -> "LANDED_ZERO"
            else -> "LANDED"
        }
        "type=$hitType outcome=$outcome damage=${if (executeHit) damage.toInt() else 0} min=$minHit max=$maxHit delay=$delay spell=$sourceSpellId rule=$attackRule"
    }
    val hit =
        if (executeHit) {
            target.hit(damage = damage.toInt(), type = hitType.id, delay = delay)
        } else {
            target.hit(damage = 0, type = HitType.BLOCK, delay = delay)
        }
    // OSRS hitsplats (owner 2026-10-09): the attacker sees its own hit lit and, from a player, the max splat at its max hit.
    hit.source = this
    hit.sourceCombatClass = curseHitStyle
    hit.sourceSpellId = if (curseHitStyle == CombatClass.MAGIC) sourceSpellId else null
    hit.sourceMaxHit = kotlin.math.floor(maxHit + 1e-9).toInt() + bonusDamage
    gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.afterHit(this, target, hit, hitType, executeHit)

    if (this is Player && target is Npc && executeHit) {
        val owner = this
        hit.addAction {
            if (hit.hitmarks.any { it.damage > 0 }) gg.rsmod.plugins.content.mechanics.deadman.UndeadThralls.recordDamage(owner, target)
            gg.rsmod.plugins.content.items.jewellery.SilverJewellery.onHitLanded(owner, target) // Efaritay's aid charge
        }
    }
    // Any hit of a player, a 0 too; a magic splash is no hit.
    if (this is Player && target is Npc && (landHit || curseHitStyle != CombatClass.MAGIC)) {
        val owner = this
        hit.addAction {
            gg.rsmod.plugins.content.bosses.KalphiteCocoons.onQueenHit(owner, target)
            gg.rsmod.plugins.content.combat.scripts.impl.GiantMoleCombatScript.onHit(target)
        }
    }
    // RUNELITE-PLUGINS-12/10 PvP Performance Tracker: every player-on-player attack; its damage when the hitsplat lands.
    if (this is Player && target is Player) {
        val pvpStats = gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.attack(this, target, curseHitStyle, maxHit, landHit && executeHit)
        if (pvpStats != null) {
            val attacker = this
            hit.addAction { gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.landed(attacker, target, pvpStats, hit.hitmarks.sumOf { it.damage }) }
        }
    }
    val pawnHit = PawnHit(hit, executeHit)
    gg.rsmod.plugins.content.skills.summoning.BarrowsPetMoments.onHit(this, target, hit)

    // Debug toolkit (C:\RSPS\TRACES.md): every hit of every fight, with what changed the rolled damage.
    gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) {
        fun name(p: Pawn) = (p as? Player)?.username ?: (p as? Npc)?.let { "npc ${it.id}#${it.index}" } ?: p.toString()
        // Protection prayers of a player target (PvP/PvM damage reduction evidence).
        val prot =
            if (target is Player) {
                listOf(CombatClass.MELEE, CombatClass.RANGED, CombatClass.MAGIC).filter { target.isProtectedFrom(it) }.joinToString("+").ifEmpty { "none" }
            } else {
                "-"
            }
        "hit ${name(this)} -> ${name(target)} type=$hitType maxHit=$maxHit landed=$landHit damage=${if (executeHit) damage.toInt() else 0} " +
            "beforeDeflect=$deflectDamage delay=$delay targetHp=${target.getCurrentLifepoints()}/${target.getMaximumLifepoints()} protect=$prot"
    }
    if (landHit && maxHit <= 0.0) {
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.COMBAT) { "hit with max hit $maxHit from ${(this as? Player)?.username ?: this} (a landed hit that can never damage)" }
    }

    // Audit X-10: a player with a hit on its way cannot finish an x-log before it lands, and stays held 16 ticks after impact.
    if (target is Player) {
        Combat.holdLogout(target, delay + Combat.LOGOUT_HOLD_TICKS)
        hit.addAction { Combat.holdLogout(target) }
    }

    // Deadman skull (owner 2026-09-18, MAJOR): the attacker is skulled when this hitsplat registers
    // on the other player - the first hit action, so it runs the cycle the hitmark is written and
    // never for a cancelled hit. Every melee/ranged/magic/special route deals through here.
    // ROOT_CAUSES #115: a familiar fights for its owner (DAMAGE_CREDIT_ATTR) - its hit on a player is the owner's attack (skull,
    // and the victim's right to retaliate without one); it gave neither.
    val skullAttacker = this as? Player ?: (attr[DAMAGE_CREDIT_ATTR]?.get() as? Player)
    if (skullAttacker != null && target is Player) {
        // A retaliation or not is decided now, at the attack (PvpSkull.onHitRegistered).
        val retaliation = PvpSkull.isRetaliation(skullAttacker, target)
        hit.addAction { PvpSkull.onHitRegistered(skullAttacker, target, retaliation) }
    }
    // PETS-NALOPEN-2812: a blow at a player's familiar or combat pet is the first blow of that fight.
    if (skullAttacker != null && target is Npc && target.publicOwner) {
        val aimed = getCombatTarget() === target
        target.owner?.let { owner -> hit.addAction { PvpSkull.onFollowerAttacked(skullAttacker, owner, aimed) } }
    }

    // Special attacks give the normal combat experience for their damage (SpecialAttackXp, OSRS Wiki "Combat").
    if (this is Player && executeHit) {
        gg.rsmod.plugins.content.combat.specialattack.SpecialAttackXp.award(this, target, hit.hitmarks.sumOf { it.damage }, hitType)
    }

    // Amulet of blood fury: every successful melee hit (specials and multi-hits included) uses a charge and may heal (BloodFury).
    if (this is Player && hitType == HitType.MELEE && executeHit) {
        val attacker = this
        val leechTarget = target
        hit.addAction { gg.rsmod.plugins.content.items.osrs.BloodFury.onMeleeHit(attacker, if (LifeLeech.immune(leechTarget)) 0 else hit.hitmarks.sumOf { it.damage }) }
    }

    // Poisoned weapons and ammunition: 1/4 melee, 1/8 ranged on a landed non-zero hit (WeaponPoison, OSRS Wiki "Poison").
    if (this is Player) {
        gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.onPlayerHit(this, target, pawnHit, hitType)
        // Spirit scorpion Venom Shot: a charged owner's next damaging ranged hit poisons its target (Void FamiliarBoostSpecials).
        if (hitType == HitType.RANGE && executeHit && damage > 0) {
            val attacker = this
            hit.addAction { gg.rsmod.plugins.content.skills.summoning.SummoningSpecialMoves.consumeVenomShot(attacker, target) }
        }
    }

    // Crystal armour: "One charge is depleted for each successful hit that is received from combat" - from monsters and players
    // alike (the Wiki excludes only "non-monster sources such as divine potions"; audit 2026-10-04: PvP hits never counted, so the
    // armour never degraded in Deadman), nothing when a protection prayer negated the damage (CrystalEquipment).
    if (target is Player && (this is Npc || (this is Player && this !== target)) && executeHit) {
        hit.addAction {
            if (hit.hitmarks.sumOf { it.damage } > 0) gg.rsmod.plugins.content.items.osrs.CrystalEquipment.onHitReceived(target)
        }
    }

    // Charged black masks and broodoo shields, and the blackjack in a fight (WornCombatEffects, OSRS Wiki "Passive effect").
    if (this is Npc && target is Player) {
        val monster = this
        hit.addAction { gg.rsmod.plugins.content.items.charges.WornCombatEffects.onAttacked(monster, target, hit.hitmarks.sumOf { it.damage }) }
    }
    if (this is Player && executeHit) {
        val attacker = this
        hit.addAction { gg.rsmod.plugins.content.items.charges.WornCombatEffects.onMeleeHit(attacker, target, hit.hitmarks.sumOf { it.damage }, hitType) }
    }

    if (target is Npc && target.id == gg.rsmod.plugins.api.cfg.Npcs.CORPOREAL_BEAST && executeHit) {
        hit.addAction {
            gg.rsmod.plugins.content.combat.scripts.impl.CorporealBeastCombatScript.onBeastDamaged(target, this@dealHit, hit.hitmarks.sumOf { it.damage })
        }
    }

    // N522 Scorpia: every attack against her, a splash included, counts toward summoning her guardians (OSRS Wiki "Scorpia's guardian").
    if (target is Npc && target.id == gg.rsmod.plugins.api.cfg.Npcs.SCORPIA) {
        hit.addAction { gg.rsmod.plugins.content.areas.wilderness.bosses.ScorpiaCombat.onAttacked(target) }
    }
    if (target is Npc && gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses.isVetion(target.id)) {
        hit.addAction {
            val opponent = target.getCombatTarget() ?: this@dealHit
            gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses.VetionCombat.callDogs(target, opponent)
        }
    }

    // Re-check PvP safety when a delayed hit lands. This closes the boundary
    // window for projectiles/spells fired before either player entered home.
    val creditedPlayer = attr[DAMAGE_CREDIT_ATTR]?.get() as? Player
    val photoStudio = gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
    val photoImpact = photoStudio.ownerOf(this) != null || photoStudio.ownerOf(target) != null
    hit.setCancelIf {
        isDead() ||
            (this is Npc && !isSpawned()) ||
            (photoImpact && !photoStudio.canAttack(this, target)) ||
            disruptionShieldAbsorbs(this, target, damage.toInt()) ||
            when {
                photoImpact -> false
                this is Player && target is Player -> !AreaState.canPlayersFight(this, target) || !SinglesPlus.allowsImpact(this, target) ||
                    !gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.allowsImpact(this, target) ||
                    !gg.rsmod.plugins.content.scrolls.ClueGuardianPvp.allowsImpact(this, target)
                creditedPlayer != null && target is Player -> !AreaState.canPlayersFight(creditedPlayer, target) ||
                    !gg.rsmod.plugins.content.areas.wilderness.MageArenaPvp.allowsImpact(creditedPlayer, target) ||
                    !gg.rsmod.plugins.content.scrolls.ClueGuardianPvp.allowsImpact(creditedPlayer, target)
                else -> false
            }
    }

    // Animate the target blocking the hit (if not a melee hit)
    hit.addAction {
        val pawn = this@dealHit
        if (getCombatClass(pawn) != CombatClass.MELEE) {
            val blockAnimation = CombatConfigs.getBlockAnimation(target)
            target.animate(blockAnimation, priority = false)
        }
    }

    // RCV-005 shared NPC combat audio (NpcCombatAudio): every strategy and every scripted npc attack
    // deals its damage through here, so this is the one dispatch point. Void Attack.kt plays the
    // attack sound when the npc attacks; Block.kt plays the npc defend sound through the attacker.
    // Breach audit 2026-09-27 (A2): only a data section that played attack sounds of its own replaces the row; the attack
    // animation decides whether its own frame sounds already are the attack sound (A3, one source per sound).
    if (this is Npc && !gg.rsmod.plugins.content.combat.attack.NpcAttacks.playedSectionSoundsThisCycle(this)) {
        gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.onAttack(this, target, gg.rsmod.plugins.content.combat.attack.NpcAttacks.attackAnimThisCycle(this))
    }
    if (this is Npc && gg.rsmod.plugins.content.combat.audio.WildernessBossAudio.handles(id)) {
        val cue = gg.rsmod.plugins.content.combat.audio.WildernessBossAudio.action(this)
        val npc = this
        val life = gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife.token(npc)
        hit.addAction {
            if (gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife.active(npc, life))
                gg.rsmod.plugins.content.combat.audio.WildernessBossAudio.dispatch(npc, "impact.$cue", target)
        }
    }
    if (target is Npc) {
        hit.addAction {
            gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.onDefend(this@dealHit, target)
        }
    }
    // Sound audit 2026-09-29 (owner "vind rootcauses"): a player who was hit made no sound at all - every player block
    // animation is silent in the rev-667 cache (424, 1156, 4177, 1659 ...). Void Block.sounds plays the defend grunt to the hit
    // player and to his attacker on every combat hit; a magic splash keeps only its own splash sound.
    if (target is Player && !(landHit.not() && (hitType == HitType.MAGIC || hitType == HitType.CRIT_MAGIC))) {
        val attacker = this as? Player
        hit.addAction { playPlayerDefendSound(target, attacker) }
        // ESCAPE-NULHIT: the Escape crystal's auto-afk reacts to every hitsplat on the player, a 0 included (wiki).
        hit.addAction { gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems.onHitTaken(target) }
    }

    // Execute the provided onHit lambda
    hit.addAction { onHit(pawnHit) }

    // Apply post-damage effects
    hit.addAction {
        val pawn = this@dealHit
        Combat.postDamage(pawn, target)
    }

    // Update the damage map for the target
    if (landHit && !photoImpact) {
        hit.addAction {
            val pawn = this@dealHit
            val credited = pawn.attr[DAMAGE_CREDIT_ATTR]?.get() ?: pawn
            val dealt = hit.hitmarks.sumOf { it.damage }
            target.damageMap.add(credited, dealt)
            gg.rsmod.plugins.content.areas.godwars.GodWarsBodyguards.onGeneralDamaged(target, pawn, dealt)
            gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.recordDamage(target, credited, dealt)
            // Pest Control zeal and the live knight/portal health on the game overlay.
            gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.onDamage(target, credited, dealt)
        }
    }

    // Capture the special's identity now: its hit action may execute after the special context ends.
    val deflectAttackToken = attr[AncientCurses.DEFLECT_ATTACK_TOKEN_ATTR]
    // BATCH 2: Ancient Curses' Sap/Leech/Soul Split trigger once per landed hit - this is the
    // single point every combat style (melee/ranged/magic) routes through, so it only needs
    // wiring here rather than in each *CombatFormula.kt.
    if (landHit) {
        hit.addAction {
            val pawn = this@dealHit
            val totalDamage = hit.hitmarks.sumOf { it.damage }
            AncientCurses.onDamageDealt(pawn, target, totalDamage, curseHitStyle)
            if (target is Npc && totalDamage > 0) gg.rsmod.plugins.content.skills.summoning.PetPrayers.deflect(pawn, target, curseHitStyle)
            // P6 (2026-09-02): reflect/recoil/vengeance now routed through one deterministic
            // dispatcher instead of calling AncientCurses.onIncomingHit directly - Deflect
            // curse is still evaluated first inside it, unchanged, just moved up a level so
            // it shares an order with Vengeance/Ring of recoil. See DamageResponse.kt.
            AncientCurses.withDeflectAttackToken(deflectAttackToken) {
                DamageResponse.onIncomingHit(pawn, target, curseHitStyle, totalDamage, deflectDamage)
            }
            // Lifesteal further-foundations pass (2026-09-02): Guthan's Infestation set effect,
            // an attacker-side "on damage dealt" effect like Sap/Leech above it. See
            // GuthanLifesteal.kt for the sourcing note.
            if (!LifeLeech.immune(target)) GuthanLifesteal.onDamageDealt(pawn, getCombatClass(pawn), totalDamage)
            // Stat-drain further-foundations pass (2026-09-02): Ahrim's Blighted Aura set
            // effect (the "Barrows" entry of the master plan's "Stat drain" item; BGS's own
            // drain is wired separately in its own special-attack plugin.kts, and DWH is
            // blocked - absent from this cache). See AhrimBlightedAura.kt for the sourcing note.
            AhrimBlightedAura.onDamageDealt(pawn, target, getCombatClass(pawn))
            // Barrows set-effect audit 2026-09-17b: the player-worn Torag/Karil set effects were entirely
            // missing (only the NPC brothers' own attacks used them) - see ToragEnergyDrain.kt /
            // KarilAgilityDrain.kt for sourcing, both reusing BarrowsSetEffects' shared formula.
            ToragEnergyDrain.onDamageDealt(pawn, target, getCombatClass(pawn))
            KarilAgilityDrain.onDamageDealt(pawn, target, getCombatClass(pawn))
            gg.rsmod.plugins.content.mechanics.statdrain.AkrisaeDoom.onDamageDealt(pawn, target, totalDamage)
            // Prayer subsystem batch: Smite's prayer-drain effect (see Smite.kt for sourcing) -
            // same once-per-landed-hit dispatcher as the effects above it.
            Smite.onDamageDealt(pawn, target, totalDamage)
            // Prayer subsystem batch 39: Redemption's auto-heal effect (see Redemption.kt for
            // sourcing) - target-side, triggers on the victim rather than the attacker.
            Redemption.onDamageDealt(target, totalDamage)
            // N463 Ruinous Powers: Purge, Umbra's / Glacies' / Cruor's Vow (attacker side), Vindication (target side).
            gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.onDamageDealt(pawn, target, totalDamage)
        }
    }

    return pawnHit
}

suspend fun Pawn.moveToAttackRange(
    it: QueueTask,
    target: Pawn,
    distance: Int,
    projectile: Boolean,
): Boolean = Combat.moveToAttackRange(it, this, target, distance, projectile)

fun Pawn.postAttackLogic(target: Pawn) = Combat.postAttack(this, target)

fun Pawn.createProjectile(
    srcTile: Tile,
    target: Tile,
    gfx: Int,
    type: ProjectileType,
    endHeight: Int = -1,
): Projectile {
    val builder =
        Projectile
            .Builder()
            .setTiles(start = srcTile, target = target)
            .setGfx(gfx = gfx)
            .setHeights(startHeight = type.startHeight, endHeight = if (endHeight != -1) endHeight else type.endHeight)
            .setSlope(angle = type.angle, steepness = type.steepness)
            .setTimes(delay = type.delay, lifespan = type.delay + Combat.getProjectileLifespan(this, target, type))

    return builder.build()
}

fun Pawn.createProjectile(
    target: Tile,
    gfx: Int,
    type: ProjectileType,
    endHeight: Int = -1,
): Projectile {
    val builder =
        Projectile
            .Builder()
            .setTiles(start = tile, target = target)
            .setGfx(gfx = gfx)
            .setHeights(startHeight = type.startHeight, endHeight = if (endHeight != -1) endHeight else type.endHeight)
            .setSlope(angle = type.angle, steepness = type.steepness)
            .setTimes(delay = type.delay, lifespan = type.delay + Combat.getProjectileLifespan(this, target, type))

    return builder.build()
}

fun Pawn.createProjectile(
    target: Pawn,
    gfx: Int,
    type: ProjectileType,
    endHeight: Int = -1,
): Projectile {
    val builder =
        Projectile
            .Builder()
            .setTiles(start = getFrontFacingTile(target), target = target)
            .setGfx(gfx = gfx)
            .setHeights(startHeight = type.startHeight, endHeight = if (endHeight != -1) endHeight else type.endHeight)
            .setSlope(angle = type.angle, steepness = type.steepness)
            .setTimes(delay = type.delay, lifespan = type.delay + Combat.getProjectileLifespan(this, target.tile, type))

    return builder.build()
}

/** Explicit projectile timing for rev-667 donor routes that do not use a preset projectile type. */
fun Pawn.createProjectile(
    target: Pawn,
    gfx: Int,
    startHeight: Int,
    endHeight: Int,
    angle: Int,
    steepness: Int,
    delay: Int,
    lifespan: Int,
): Projectile {
    val builder =
        Projectile
            .Builder()
            .setTiles(start = getFrontFacingTile(target), target = target)
            .setGfx(gfx = gfx)
            .setHeights(startHeight = startHeight, endHeight = endHeight)
            .setSlope(angle = angle, steepness = steepness)
            .setTimes(delay = delay, lifespan = lifespan)
    return builder.build()
}

fun Pawn.createProjectile(
    target: Tile,
    gfx: Int,
    startHeight: Int,
    endHeight: Int = -1,
    angle: Int,
    steepness: Int,
    delay: Int,
    lifespan: Int,
): Projectile {
    val builder =
        Projectile
            .Builder()
            .setTiles(start = tile, target = target)
            .setGfx(gfx = gfx)
            .setHeights(startHeight = startHeight, endHeight = if (endHeight != -1) endHeight else endHeight)
            .setSlope(angle = angle, steepness = steepness)
            .setTimes(delay = delay, lifespan = lifespan)
    return builder.build()
}

fun Pawn.poison(
    initialDamage: Int,
    onPoison: (() -> Unit)? = null,
) {
    if (!Poison.isImmune(this) && Poison.poison(this, initialDamage)) {
        gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.notePoisoner(this)
        Poison.setPoisonVarp(this, Poison.OrbState.POISON)
        onPoison?.invoke()
    }
}

fun Pawn.venom(onVenom: (() -> Unit)? = null) {
    if (Venom.envenom(this)) {
        gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.notePoisoner(this)
        onVenom?.invoke()
    }
}

/**
 * Lunar Disruption Shield: nullifies the next damaging hit a player takes from another player
 * (2011 wiki: "Nullify the next hit you receive from another player"). Consumed on use.
 */
private fun disruptionShieldAbsorbs(
    attacker: Pawn,
    target: Pawn,
    damage: Int,
): Boolean {
    if (damage <= 0 || attacker !is Player || target !is Player) return false
    if (target.attr[gg.rsmod.game.model.attr.DISRUPTION_SHIELD_ATTR] != true) return false
    target.attr.remove(gg.rsmod.game.model.attr.DISRUPTION_SHIELD_ATTR)
    target.graphic(1841)
    target.message("Your disruption shield absorbs the attack.")
    attacker.message("${target.username}'s disruption shield absorbs your attack.")
    return true
}

/** Void sounds.toml male_defend_0..2 (Block.calculateHitSound picks nextInt(0, 3)); all exist in the rev-667 synth index. */
private val MALE_DEFEND_SOUNDS = intArrayOf(518, 519, 520)

/** Void sounds.toml female_defend_0 (Block.calculateHitSound picks nextInt(0, 1)). */
private const val FEMALE_DEFEND_SOUND = 509

/** The hit player and a player attacker hear the same defend grunt (Void Block.sounds: source.sound + target.sound). */
fun playPlayerDefendSound(
    target: Player,
    attacker: Player?,
) {
    val id = if (target.appearance.gender == gg.rsmod.game.model.Gender.FEMALE) FEMALE_DEFEND_SOUND else MALE_DEFEND_SOUNDS.random()
    target.playSound(id)
    if (attacker != null && attacker !== target) attacker.playSound(id)
}

/** Radius of a player's own combat sounds for the players around him (ADAPTED: the 667 cache gives these no radius). */
const val PLAYER_COMBAT_SOUND_RADIUS = 10

/**
 * Lets the players around [this] hear [soundId] as an area sound while [this] himself does not get it a second time - for
 * sounds his own client already plays (a radius-0 cache frame sound on his attack sequence, or a cue sent only to him).
 */
fun Player.soundToBystanders(
    soundId: Int,
    delay: Int = 0,
) {
    if (soundId <= 0) return
    world.spawn(
        gg.rsmod.game.model.entity.AreaSound(tile = tile, id = soundId, radius = PLAYER_COMBAT_SOUND_RADIUS, volume = 1, delay = delay)
            .also { it.excluded = this },
    )
}

/**
 * The attack [animation]'s own cache frame sound reaches only the local player when it has no radius; send it to the
 * players around [this] so an attack is heard by everyone nearby, like OSRS.
 */
fun Player.frameSoundToBystanders(animation: Int) {
    val def = world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, animation) ?: return
    if (def.hasFrameSounds && !def.hasAudibleFrameSounds) soundToBystanders(def.firstFrameSound)
}
