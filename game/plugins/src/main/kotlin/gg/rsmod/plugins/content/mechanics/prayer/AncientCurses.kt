package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.inter.attack.AttackTab

/**
 * Ancient Curses - the revision-appropriate 2011 book (PROJECT_PLAN SS1/SS22).
 *
 * Player-facing contract (cache-proven, see [AncientCurse] KDoc): the prayer tab (interface 271)
 * renders the curse grid when varbit [AncientCurse.BOOK_VARBIT] is 1, each slot lights up from
 * varbit 6820+slot, and a click arrives on component 8 with the book-slot index, routed here by
 * `prayers.plugin.kts` via [onBookButton]. The `curse` commands remain as admin/diagnostic tools.
 *
 * Mechanics are version-locked to 2011 (wiki.darkan.org/Ancient_Curses):
 *  * Sap: drains the target's stats by 10% rising to 20% over time; Leech: drains 10% rising to
 *    25% and boosts the caster 5% rising to 10%. Each activation on a landed hit adds one
 *    percentage point until the cap ([AncientCurse.activationChancePercent] per curse - PROVEN
 *    from Novite's rev-667 `Player.java` `handleIngoingHit`, replacing this file's former single
 *    shared 25% guess; see that field's KDoc).
 *  * Turmoil: Attack +15% + 10% of the target's Attack level, Defence +15% + 10% of the target's
 *    Defence, Strength +23% + 4% of the target's Strength (N496 owner balance 2026-10-31; 2011 was
 *    15 / 10 / 15 %; target level contribution capped at [TURMOIL_TARGET_LEVEL_CAP]).
 *  * Soul Split heals 20% of the hit (5% on a player, NERF-2612) and drains a player target's prayer by 20% of the hit;
 *    Wrath deals up to 300% of the Prayer level in a 5x5 area on the wearer's death (PROVEN from
 *    the same Novite source - `Utils.getRandom(level * 3)` - this file previously had 250%, which
 *    was a bug, not a sourced value); Deflects block like Protect prayers and reflect 10% of qualifying
 *    of hits; Berserker extends boosts by 15% (in `stat_restoration.plugin.kts`).
 */
object AncientCurses {
    private val TURMOIL_ACTIVE_ATTR = AttributeKey<Boolean>()
    private val TURMOIL_BONUS_ATTR = AttributeKey<MutableMap<Int, Int>>()

    /** Cache varbits for the target-derived Turmoil bonus per skill (see [syncTurmoilVarbits]). */
    private val TURMOIL_BONUS_VARBITS = mapOf(Skills.ATTACK to 6844, Skills.STRENGTH to 6845, Skills.DEFENCE to 6846)

    /**
     * Stands in for the real "Temple at Senntisten" unlock quest (PROJECT_PLAN SS18/SS7 confirms an
     * unlock miniquest is expected for Ancient Curses) - a one-off ritual (`curse unlock`).
     */
    val UNLOCKED_ATTR = AttributeKey<Boolean>(persistenceKey = "ancient_curses_unlocked")
    /** Set only by the Grand Exchange Azzanadra/Ancient Hymnal unlock flow. */
    val NPC_UNLOCKED_ATTR = AttributeKey<Boolean>(persistenceKey = "ancient_curses_npc_unlocked")
    const val TURMOIL_LEVEL = 95
    /** Void/Novite 667: Ancient Protect Item is level 50, unlike normal Protect Item (25). */
    const val PROTECT_ITEM_LEVEL = 50

    const val SAP_BASE_PCT = 10
    const val SAP_CAP_PCT = 20
    const val LEECH_DRAIN_BASE_PCT = 10

    /**
     * Owner 2026-10-31 (balance plan three prayer books, step 3, "laten we al je advies doen"): a Leech drains the target at most
     * 15 % (was the 2011 25 %), the same ceiling as Ruinous Umbra's Vow. At the old cap a maxed Leech set won ~1.45 : 1 against
     * every other book (dossier PRAYER-BOEKEN-OVERZICHT, model team\dossiers\prayer-balans); the caster's own boost and +5
     * levels are unchanged. The Saps keep their 20 % (drain is their whole point).
     */
    const val LEECH_DRAIN_CAP_PCT = 15
    /**
     * The +5 % cs2 1713 itself adds to the curse tab for an active Leech (varbits 6830..6834); the server writes only what lies
     * above it ([syncStatVarbits]). Since the owner's 2026-10-11 curse table this is no longer any Leech's own boost.
     */
    const val LEECH_BOOST_BASE_PCT = 5
    const val LEECH_BOOST_CAP_PCT = 10

    /**
     * Owner curse table 2026-10-11 (FINAL, dossier 4a-2, "Chivalry" values): the caster's own boost while the Leech is on -
     * Leech Attack +15 % Attack, Leech Strength +18 % Strength, Leech Defence +10 % Defence (all three were +5 %). Drain on the
     * target, +1 level per proc up to [LEECH_LEVEL_CAP] and the 20 % proc chance are unchanged.
     */
    const val LEECH_ATTACK_BOOST_PCT = 15
    const val LEECH_STRENGTH_BOOST_PCT = 18
    const val LEECH_DEFENCE_BOOST_PCT = 10

    /**
     * Owner curse table 2026-10-11 (FINAL): a Sap now boosts its caster while it is on (before: none) - Sap Warrior +10 % Attack
     * and +10 % Strength (no Defence), Sap Ranger +10 % ranged accuracy and +10 % ranged damage (Hawk Eye), Sap Mage +10 %
     * magic accuracy and no damage (Mystic Lore without its Defence). Sap Spirit and every Sap's drain on the target unchanged.
     * N496 (owner 2026-10-31 22:4x "alle 11 bouwen", ranking Ruinous > Curses > Normal for every prayer): 10 -> 15 %, level with
     * the Normal prayers of that tier (Ultimate Strength + Incredible Reflexes, Eagle Eye, Mystic Might); the drain on the target
     * is what puts Curses above them. Sap Mage also gets Mystic Might's +2 % magic damage ([SAP_MAGE_MAGIC_DAMAGE]).
     */
    const val SAP_SELF_BOOST_PCT = 15
    const val SAP_MAGE_MAGIC_DAMAGE = 0.02
    const val TURMOIL_TARGET_LEVEL_CAP = 99

    /**
     * N496 (owner 2026-10-31 22:4x): the share of the opponent's level Turmoil adds (2011: 15 / 10 / 15 %). Against a 99 opponent
     * Turmoil was Attack +29 %, Strength +32 %, Defence +29 % = 4 max hits above Piety and more Defence than Piety. Now 10 / 4 / 10 %:
     * Attack +24 %, Strength +26 % (Piety +1 max hit, Ruinous Decimate +2), Defence +24 % (never above Piety's 25 %).
     */
    const val TURMOIL_TARGET_ATTACK_PCT = 10
    const val TURMOIL_TARGET_STRENGTH_PCT = 4
    const val TURMOIL_TARGET_DEFENCE_PCT = 10

    /** Source-proven rev-667 curse-book activation visuals from Novite's Prayer.java. */
    const val PROTECT_ITEM_ACTIVATION_ANIMATION = 12567
    const val PROTECT_ITEM_ACTIVATION_GRAPHIC = 2213
    const val TURMOIL_ACTIVATION_ANIMATION = 12565
    const val TURMOIL_ACTIVATION_GRAPHIC = 2226

    /**
     * Curse audio model, CURSES-2011 (2026-09-14), PROVEN from the revision-667 cache itself
     * (`reference/curses-audio-research/FINDINGS.md`, OpenRS2 #1473 and the production cache are
     * byte-identical for every curse spotanim/seq/synth) and from the client source:
     *
     *  * The server sends **no** activation sound. Every authentic curse sound is a frame sound on the
     *    *graphic's* sequence, which the client plays by itself when the spotanim renders
     *    (`EntitySpotAnimation` -> `Animator.newFrame` -> `Static431`): Protect Item 2213/seq 12568
     *    -> synth 8117, Sap caster 2214/2217/2220/2223 -> 12570 -> 8115, Turmoil 2226 -> 12566 ->
     *    8111, Deflect reflect 2227..2230 -> 12574 -> 8107, Leech Energy/Special caster 2251/2255 ->
     *    12576 -> 8116, Wrath ring 2260 -> 12581 -> 8118 (radius 5), Berserker 2266 -> 12590 -> 8106.
     *    Every player body sequence (12565/12567/12569/12573/12575/12589) and every projectile/impact
     *    sequence is silent, and curses without an activation graphic (Sap, Leech, Deflect, Wrath,
     *    Soul Split) have no activation visual in Novite rev-667 `Prayer.switchPrayer` or Divergent
     *    667 `Prayer.java` either, so they are silent on activation.
     *  * Novite's generic 2662 (`Prayer.java:628`, the normal book's Improved Reflexes track) was the
     *    owner's live "same wrong extra sound on every curse" (client trace 2026-09-14: 2662 packet,
     *    then 2226 -> 8111 from the sequence). It is no longer sent for any curse.
     *  * Deactivation 2663 - Novite sends 2663 on an explicit toggle-off (`Prayer.java:493/499`) and
     *    Void's `prayerStop` plays `deactivate_prayer` = 2663 for both books.
     *  * A curse switched off *because another curse replaced it* is silent: Novite's `closePrayers`
     *    sends no sound.
     *
     * Still unsourced (SOURCE_BLOCKED, nothing sent rather than guessed): synths 8108/8109/8110/8112/
     * 8113/8114/8119 in the same curse range have no name hash and no sequence owner; a 2018
     * rune-server post names 8112/8113/8119 as Soul Split files without a phase mapping.
     */
    private const val CURSE_DEACTIVATE_SOUND = Sfx.CANCEL_PRAYER

    /**
     * Server-sent activation sound per curse group for the 17 curses that have no activation
     * graphic (Sap, Leech, Deflect, Wrath, Soul Split). The real 2011 server sent one, like the
     * normal book's per-prayer 2660-2690 tracks; the ids are the 7 synths of the curse block that
     * no sequence owns (8108/8109/8110/8112/8113/8114/8119). No source labels them, so an entry is
     * only filled by explicit owner decision after auditioning in game (`sound <id>`), and is
     * PROVISIONAL (owner choice), never SOURCE VERIFIED. A missing entry means silent.
     * Berserker (FREE) and Turmoil/Protect Item are graphic-borne and never listed here.
     *
     * PROVISIONAL (owner choice by ear, 2026-09-14 ~21:10): Sap 8108, Leech 8109, Deflect 8110,
     * Wrath 8114, Soul Split 8112 (toggle) with 8113/8119 for the Soul Split hit/return below.
     */
    private val ACTIVATION_SOUND_BY_CATEGORY: Map<AncientCurse.Category, Int> =
        mapOf(
            AncientCurse.Category.SAP to 8108,
            AncientCurse.Category.LEECH to 8109,
            AncientCurse.Category.WRATH to 8114,
            AncientCurse.Category.SOUL_SPLIT to 8112,
        )

    /**
     * Deflects sound like the Protect prayer they replace (owner 2026-09-29, replacing the by-ear 8110, which Darkan's
     * `PrayerManager.processLeeches` plays as the Leech impact): Darkan `Prayer.java` activation sounds DEFLECT_MAGIC 2675,
     * DEFLECT_RANGE 2677, DEFLECT_MELEE 2676 (the 667 cache's Protect from Magic / Missiles / Melee tracks) and
     * DEFLECT_SUMMONING 4262.
     */
    private val ACTIVATION_SOUND_BY_CURSE: Map<AncientCurse, Int> =
        mapOf(
            AncientCurse.DEFLECT_MAGIC to Sfx.PROTECT_FROM_MAGIC,
            AncientCurse.DEFLECT_MISSILES to Sfx.PROTECT_FROM_MISSILES,
            AncientCurse.DEFLECT_MELEE to Sfx.PROTECT_FROM_MELEE,
            AncientCurse.DEFLECT_SUMMONING to 4262,
        )

    /** PROVISIONAL (owner delegated, same date): Soul Split souls leaving the target / returning to heal. */
    const val SOUL_SPLIT_HIT_SOUND = 8113
    const val SOUL_SPLIT_RETURN_SOUND = 8119

    /**
     * Owner 2026-10-09 (question "curse sound", answer C, then "both sounds"): switching a curse on plays Darkan's activation
     * animation and graphic (PrayerManager.activatePrayer `sync(anim, spotanim)`; Wrath the animation only) on top of the
     * owner's sound. Novite and Void show nothing there. Protect Item, Berserker and Turmoil keep their own visuals.
     */
    val DARKAN_ACTIVATION: Map<AncientCurse, Pair<Int, Int?>> =
        mapOf(
            AncientCurse.SAP_WARRIOR to (12569 to 2214),
            AncientCurse.SAP_RANGER to (12569 to 2217),
            AncientCurse.SAP_MAGE to (12569 to 2220),
            AncientCurse.SAP_SPIRIT to (12569 to 2223),
            AncientCurse.DEFLECT_SUMMONING to (12573 to 2227),
            AncientCurse.DEFLECT_MAGIC to (12573 to 2228),
            AncientCurse.DEFLECT_MISSILES to (12573 to 2229),
            AncientCurse.DEFLECT_MELEE to (12573 to 2230),
            AncientCurse.LEECH_ATTACK to (12575 to 2232),
            AncientCurse.LEECH_RANGED to (12575 to 2238),
            AncientCurse.LEECH_MAGIC to (12575 to 2242),
            AncientCurse.LEECH_DEFENCE to (12575 to 2246),
            AncientCurse.LEECH_STRENGTH to (12575 to 2250),
            AncientCurse.LEECH_ENERGY to (12575 to 2254),
            AncientCurse.LEECH_SPECIAL_ATTACK to (12575 to 2258),
            AncientCurse.WRATH to (12575 to null),
            AncientCurse.SOUL_SPLIT to (12575 to 2264),
        )

    fun activationSound(curse: AncientCurse): Int? = ACTIVATION_SOUND_BY_CURSE[curse] ?: ACTIVATION_SOUND_BY_CATEGORY[curse.category]

    /** Novite's Sap/Leech projectile packet: start/end 35, speed 20, delay 5, curve 0. */
    private const val CURSE_PROJECTILE_START_HEIGHT = 35
    private const val CURSE_PROJECTILE_END_HEIGHT = 35
    private const val CURSE_PROJECTILE_DELAY = 5
    private const val CURSE_PROJECTILE_LIFESPAN = 20

    /**
     * Sap/Leech stat model, from the owner-supplied 2011 Knowledge Base text (2026-09-14), which Void
     * (`Leech.kt`, `Prayer.effectiveLevelModifier`) and Novite (`adjustStat` -> varbits 6857+)
     * implement the same way:
     *
     *  * "Once a sap or leech curse is activated, it immediately drains your opponent's stat by
     *    10%": the first proc registers a **base drain**, an invisible combat modifier
     *    ([drainMultiplier]) that lasts exactly as long as the caster's curse stays active.
     *  * "Keeping the curse activated will slowly continue to drain ... up to 20% (sap) / 25%
     *    (leech)": every later proc removes one more percent of the max level as a **real level
     *    drain** ([CURSE_DRAIN_PCT_ATTR] counts the steps), so it "regenerates over time as usual".
     *  * "When the curse is deactivated, the initial 10% ... will be immediately restored":
     *    [releaseCurseEffects] drops the caster from every target's base-drain set.
     *  * "The boost to your own stat when using a leech curse works in the same way": base 5 % is a
     *    modifier while the Leech is active ([leechMultiplier]); +1 % per proc up to +10 % is a real
     *    level boost that decays like a potion.
     *
     * Player casters and victims see it in the prayer tab through varbits 6857..6861 (varp 1583,
     * 6 bits each, cache-proven; 30 = 0 %, Void: 11..42 = -25..+15 %).
     */
    /** Per-target: skill -> escalated drain steps (percent of max already removed as real levels). */
    private val CURSE_DRAIN_PCT_ATTR = AttributeKey<MutableMap<Int, Int>>()

    /** Per-target: skill -> casters whose active Sap/Leech currently applies the base 10 % modifier. */
    private val CURSE_BASE_DRAIN_ATTR = AttributeKey<MutableMap<Int, MutableSet<Player>>>()

    /** Per-caster: curse -> targets it has cursed, so deactivation can release their base drain. */
    private val CURSED_TARGETS_ATTR = AttributeKey<MutableMap<AncientCurse, MutableSet<Pawn>>>()

    /** Per-caster: skill -> escalated self-boost steps already applied as real levels by Leeches. */
    private val LEECH_BOOST_PCT_ATTR = AttributeKey<MutableMap<Int, Int>>()

    /** Per-caster: skill -> the level the stat had at the first proc of the current Leech run ([LEECH_LEVEL_CAP]). */
    private val LEECH_START_LEVEL_ATTR = AttributeKey<MutableMap<Int, Int>>()

    private val STAT_MODIFIER_VARBITS =
        mapOf(Skills.ATTACK to 6857, Skills.STRENGTH to 6858, Skills.DEFENCE to 6859, Skills.RANGED to 6860, Skills.MAGIC to 6861)

    /**
     * Combat modifier for [target]'s [skill] level while any caster's Sap/Leech base drain applies.
     * A curse must not consume a temporary potion boost: while the visible level is above the base
     * level, the potion owns that extra level and the curse drain is deferred until the potion has
     * naturally expired. Saradomin brew remains an intentional exception because it directly lowers
     * the skill when it is consumed.
     */
    fun drainMultiplier(target: Pawn, skill: Int): Double =
        if (target.attr[CURSE_BASE_DRAIN_ATTR]?.get(skill)?.isNotEmpty() == true && !hasPotionBoost(target, skill)) {
            1.0 - SAP_BASE_PCT / 100.0
        } else {
            1.0
        }

    private fun hasPotionBoost(target: Pawn, skill: Int): Boolean =
        target is Player && target.skills.getCurrentLevel(skill) > target.skills.getMaxLevel(skill)

    /**
     * Pushes the prayer-tab stat modifiers (boost minus drain) for a player caster or victim.
     *
     * Owner 2026-10-11 ("Show stat adjustments klopt niet"): the cache reads these varbits as LEVELS - cs2 1711 shows
     * `(varbit - 30) x 100 / base level` (1697 -> 1714) and itself adds the 2011 +5 % of an active Leech (1713, the curse's
     * active varbit 6830..6834), capped by 1711 ([StatAdjustmentCapCacheTool]). The old value was a percentage on Void's
     * guessed 12/15 scale with the 5 % counted again, so Leech Attack showed about +9 % for a +5 % curse. Now: the Leech
     * modifier above the client's 5 % (Leech Ranged 15 %, Leech Magic 20 %) plus the leeched levels, minus the levels an
     * enemy Sap/Leech really drained, all in levels.
     *
     * The initial 10 % an enemy Sap/Leech takes is the client's own: cs2 1712 shows -10 % while this player's "sapped" flag
     * (6847..6851) or "leeched" flag (6852..6856) is set, and 1711 then floors the total at -20 % (Sap) or -25 % (Leech) - the
     * 2011 maxima. 1710 shows only the player's OWN stats, so a Sap shows on the opponent's book, never on the caster's.
     */
    fun syncStatVarbits(player: Player) {
        STAT_MODIFIER_VARBITS.forEach { (skill, varbit) ->
            val (sapped, leeched) = drainedBy(player, skill)
            val index = varbit - STAT_MODIFIER_VARBITS.getValue(Skills.ATTACK)
            player.setVarbit(SAPPED_FLAG_VARBIT + index, if (sapped && !leeched) 1 else 0)
            player.setVarbit(LEECHED_FLAG_VARBIT + index, if (leeched) 1 else 0)
            val base = player.skills.getMaxLevel(skill).coerceAtLeast(1)
            // A Leech: its boost above the +5 % cs2 1713 adds by itself. A Sap (owner 2026-10-11): its whole +10 % (the client adds
            // nothing for a Sap).
            val modifierPct =
                if (leechSkills[skill]?.let { isCurseActive(player, it) } == true) leechBoostPct(skill) - LEECH_BOOST_BASE_PCT
                else sapBoostPct(player, skill)
            // The levels this Leech run lifted the stat above its start ([escalateBoost]), not the rounded percentage it stores.
            val start = player.attr[LEECH_START_LEVEL_ATTR]?.get(skill)
            val leechedLevels =
                if (start == null || (player.attr[LEECH_BOOST_PCT_ATTR]?.get(skill) ?: 0) <= 0) 0
                else (player.skills.getCurrentLevel(skill) - start).coerceIn(0, LEECH_LEVEL_CAP)
            // The levels the escalation really took and has not regenerated yet: never more than it recorded, and less as the
            // stat climbs back ([refreshStatAdjustments] runs on every restore step).
            val recorded = Math.round((player.attr[CURSE_DRAIN_PCT_ATTR]?.get(skill) ?: 0) * base / 100.0).toInt()
            val drainedLevels = minOf(recorded, (base - player.skills.getCurrentLevel(skill)).coerceAtLeast(0))
            val value = 30 + Math.round(modifierPct * base / 100.0).toInt() + leechedLevels - drainedLevels
            player.setVarbit(varbit, value.coerceIn(0, 63))
        }
    }

    /** Cache varbits read by cs2 1695 / 1712: this player's stat is being drained by an enemy Sap / Leech (attack .. magic). */
    const val SAPPED_FLAG_VARBIT = 6847
    const val LEECHED_FLAG_VARBIT = 6852

    /** Whether an active enemy Sap / Leech currently holds its initial drain on [target]'s [skill]. */
    private fun drainedBy(target: Pawn, skill: Int): Pair<Boolean, Boolean> {
        val casters = target.attr[CURSE_BASE_DRAIN_ATTR]?.get(skill) ?: return false to false
        var sapped = false
        var leeched = false
        for (caster in casters) {
            val cursed = caster.attr[CURSED_TARGETS_ATTR] ?: continue
            for ((curse, targets) in cursed) {
                if (skill !in curse.drains || target !in targets || !isCurseActive(caster, curse)) continue
                if (curse.name.startsWith("LEECH_")) leeched = true else sapped = true
            }
        }
        return sapped to leeched
    }

    /**
     * Keeps the curse tab's stat adjustments in step with the real levels while leeched levels decay and drained levels
     * regenerate (BoostedCombatStats / stat restoration call it). Only on the curse book: the normal book's stat varbits
     * belong to [Prayers]. Unchanged varbits send nothing.
     */
    fun refreshStatAdjustments(player: Player) {
        if (getBook(player) == PrayerBook.ANCIENT) syncStatVarbits(player)
    }

    /** Immediate release of everything bound to [curse] staying active (KB: the initial 10 % / 5 %). */
    private fun releaseCurseEffects(player: Player, curse: AncientCurse) {
        val stillDrained = activeCurses(player).filter { it != curse }.flatMap { it.drains }.toSet()
        val targets = player.attr[CURSED_TARGETS_ATTR]?.remove(curse) ?: emptySet<Pawn>()
        for (target in targets) {
            val sets = target.attr[CURSE_BASE_DRAIN_ATTR] ?: continue
            for (skill in curse.drains) {
                if (skill in stillDrained) continue
                sets[skill]?.let { casters ->
                    casters.remove(player)
                    if (casters.isEmpty()) sets.remove(skill)
                }
            }
            if (target is Player) syncStatVarbits(target)
        }
        player.attr[LEECH_BOOST_PCT_ATTR]?.let { state -> curse.drains.forEach { state.remove(it) } }
        player.attr[LEECH_START_LEVEL_ATTR]?.let { starts -> curse.drains.forEach { starts.remove(it) } }
        syncStatVarbits(player)
    }

    /**
     * Owner 2026-09-26 (new-player foundation): the Ancient Curses come only from The Temple at Senntisten - played, or
     * picked as the permanent Prayer choice at the Quest Guide - which sets [UNLOCKED_ATTR]. The old 50,000-coin ritual
     * (altar menus, `curse unlock`) was a way round that and is gone; this only explains the route.
     */
    fun unlock(player: Player) {
        if (player.attr[UNLOCKED_ATTR] == true) {
            player.filterableMessage("You already know the Ancient Curses.")
            return
        }
        player.filterableMessage("Complete The Temple at Senntisten (Azzanadra, Grand Exchange hall) to learn the Ancient Curses.")
    }
    // ---- Turmoil ------------------------------------------------------------------------------

    fun isTurmoilActive(player: Player): Boolean = player.attr[TURMOIL_ACTIVE_ATTR] == true

    fun toggleTurmoil(player: Player, playActivationVisual: Boolean = true) {
        if (isTurmoilActive(player)) {
            traceOff(player, "Turmoil")
            setTurmoil(player, false)
            resetTurmoilBonus(player)
            player.playSound(CURSE_DEACTIVATE_SOUND, volume = Prayers.PRAYER_SOUND_VOLUME)
            player.filterableMessage("You deactivate Turmoil.")
            return
        }
        if (getBook(player) != PrayerBook.ANCIENT) {
            refused(player, "Turmoil", "book is ${getBook(player)}")
            player.filterableMessage("You must switch to the ancient prayer book first.")
            return
        }
        if (player.attr[UNLOCKED_ATTR] != true) {
            refused(player, "Turmoil", "curses not unlocked")
            player.filterableMessage("Complete The Temple at Senntisten to use the Ancient Curses.")
            return
        }
        if (player.skills.getMaxLevel(Skills.PRAYER) < TURMOIL_LEVEL) {
            refused(player, "Turmoil", "prayer level ${player.skills.getMaxLevel(Skills.PRAYER)} < $TURMOIL_LEVEL")
            Prayers.refuseSound(player)
            player.message(Prayers.requirementText(player, curse = true, slot = AncientCurse.TURMOIL_SLOT) ?: "You need a Prayer level of at least $TURMOIL_LEVEL to use Turmoil.")
            return
        }
        if (player.getCurrentPrayerPoints() <= 0) {
            refused(player, "Turmoil", "no prayer points")
            Prayers.refuseNoPoints(player)
            return
        }
        // Turmoil never runs together with a Sap or Leech.
        activeCurses(player).filter { it.conflictsWithTurmoil }.forEach { deactivateCurse(player, it, playSound = false) }
        setTurmoil(player, true)
        traceOn(player, "Turmoil")
        player.attr[TURMOIL_BONUS_ATTR] = mutableMapOf()
        Prayers.markActivated(player, TURMOIL_KEY)
        syncTurmoilVarbits(player)
        if (playActivationVisual) {
            player.animate(TURMOIL_ACTIVATION_ANIMATION)
            player.graphic(TURMOIL_ACTIVATION_GRAPHIC)
        }
        player.filterableMessage("You activate Turmoil.")
    }

    private fun setTurmoil(
        player: Player,
        active: Boolean,
    ) {
        player.attr[TURMOIL_ACTIVE_ATTR] = active
        player.setVarbit(AncientCurse.TURMOIL_VARBIT, if (active) 1 else 0)
        syncTurmoilVarbits(player)
    }

    /**
     * Varbits 6844 / 6845 / 6846 (varp 1584, 5 bits each): the target-derived Turmoil bonus in levels. Cache clientscript 1710
     * shows the curse tab's Attack / Strength / Defence as 15 / 23 / 15 % plus clientscript 1714 (bonus x 100 / own base level)
     * while varbit 6839 is on - the server never set them, so the tab never showed the opponent part (WORK_QUEUE Q3). Void
     * prayer.varbits.toml turmoil_*_bonus = the same levels [establishTurmoilBonus] stores.
     */
    private fun syncTurmoilVarbits(player: Player) {
        val bonuses = if (isTurmoilActive(player)) player.attr[TURMOIL_BONUS_ATTR] else null
        TURMOIL_BONUS_VARBITS.forEach { (skill, varbit) -> player.setVarbit(varbit, (bonuses?.get(skill) ?: 0).coerceIn(0, 31)) }
    }

    /**
     * Turmoil multiplier for one of Attack/Strength/Defence against [target] (2011: base% plus a
     * share of the opponent's corresponding level). Without a target only the base applies.
     */
    @Suppress("UNUSED_PARAMETER")
    fun turmoilMultiplier(
        player: Player,
        skill: Int,
        target: Pawn?,
    ): Double {
        if (!isTurmoilActive(player)) return 1.0
        val base =
            when (skill) {
                Skills.ATTACK -> 15
                Skills.STRENGTH -> 23
                Skills.DEFENCE -> 15
                else -> return 1.0
            }
        // N44: [establishTurmoilBonus] stores LEVELS (15/10/15 % of the opponent's level, capped at 99); like Darkan
        // (Turmoil.java + PrayerManager) and the curse tab / tooltip (cs2 1710/1714: bonus * 100 / own level) they count as a
        // percentage of the player's own level - equal to the old sum at 99 vs 99, more for a lower own level (75 vs 99: 33%).
        val opponentBonus = player.attr[TURMOIL_BONUS_ATTR]?.get(skill) ?: 0
        val ownLevel = player.skills.getMaxLevel(skill).coerceAtLeast(1)
        return 1.0 + (base + opponentBonus * 100 / ownLevel) / 100.0
    }

    // ---- book -----------------------------------------------------------------------------

    /** N463 (owner 2026-10-31): RUINOUS = the OSRS Ruinous Powers book (RuinousPowers), the third book. */
    enum class PrayerBook { NORMAL, ANCIENT, RUINOUS }

    /**
     * Persisted as the enum *name*: the JSON player serializer hands persisted attribute values
     * back as plain [String]s, so a typed enum key would throw a ClassCastException on the first
     * login after the book was saved (and abort every login plugin queued behind it).
     */
    private val CURRENT_BOOK_ATTR = AttributeKey<String>(persistenceKey = "prayer_book")

    /** Not persisted: like the normal book, active curses are cleared on logout/death. */
    private val ACTIVE_CURSES_ATTR = AttributeKey<MutableSet<AncientCurse>>()

    fun getBook(player: Player): PrayerBook {
        val raw = player.attr[CURRENT_BOOK_ATTR] ?: return PrayerBook.NORMAL
        return PrayerBook.values().firstOrNull { it.name == raw } ?: PrayerBook.NORMAL
    }

    /** Pushes the persisted book choice to the client (login) so the prayer tab renders the right grid. */
    fun syncBookVarbit(player: Player) {
        // The Ruinous book rides the curse layout of interface 271 (varbit 6840 = 1) with its own flag varbit; the cache scripts
        // then read the Ruinous enum, 24 cells and the Ruinous varps (RuinousPowersCacheTool).
        val book = getBook(player)
        // The flag is the only bit of its varp (RuinousPowersCacheTool.BOOK_VARP, varbit BOOK_FLAG_VARBIT = bit 0).
        val flag = if (book == PrayerBook.RUINOUS) 1 else 0
        if (player.getVarp(gg.rsmod.game.tools.importer.RuinousPowersCacheTool.BOOK_VARP) != flag) {
            player.setVarp(gg.rsmod.game.tools.importer.RuinousPowersCacheTool.BOOK_VARP, flag)
        }
        player.setVarbit(AncientCurse.BOOK_VARBIT, if (book == PrayerBook.NORMAL) 0 else 1)
    }

    /**
     * Rebuilds the session-only curse runtime state from the persisted active varbits. The active
     * curse set and Turmoil flag intentionally are not serialized because they are derived from
     * the cache-backed varp state; failing to rebuild them after reconnect made curses appear
     * selected in the client while they did not drain, protect or contribute combat effects.
     */
    fun restoreActiveState(player: Player) {
        val active = activeCurses(player)
        active.clear()
        if (getBook(player) == PrayerBook.ANCIENT) {
            AncientCurse.values
                .filter { it.slot != AncientCurse.TURMOIL_SLOT && player.getVarbit(it.varbit) != 0 }
                .forEach(active::add)
            setTurmoil(player, player.getVarbit(AncientCurse.TURMOIL_VARBIT) != 0)
            if (isTurmoilActive(player)) {
                player.attr[TURMOIL_BONUS_ATTR] = mutableMapOf()
            } else {
                player.attr.remove(TURMOIL_BONUS_ATTR)
            }
            syncTurmoilVarbits(player)
        } else {
            // A valid normal-book state cannot contain active curses. Clear only stale curse bits
            // from older/broken saves; Protect Item remains shared between both books.
            AncientCurse.values
                .filter { it.slot != AncientCurse.TURMOIL_SLOT }
                .forEach { player.setVarbit(it.varbit, 0) }
            setTurmoil(player, false)
            player.attr.remove(TURMOIL_BONUS_ATTR)
        }
        refreshCurseOverhead(player)
    }

    fun switchBook(
        player: Player,
        book: PrayerBook,
    ) {
        if (book == PrayerBook.RUINOUS) {
            RuinousUnlocks.refusal(player)?.let {
                player.message(it)
                return
            }
        }
        if (book == PrayerBook.ANCIENT && player.attr[UNLOCKED_ATTR] != true) {
            player.filterableMessage("Complete The Temple at Senntisten to use the Ancient Curses.")
            return
        }
        if (getBook(player) == book) {
            player.message("You are already using the ${bookName(book)} prayer book.")
            return
        }
        // N463 (owner 2026-10-31): the book is changed at the altars, not during combat.
        if (RuinousPowers.inCombat(player)) {
            player.message("You can't do that during combat.")
            return
        }
        // The books' overhead icon and drain loops are not designed to run at once (Prayers.deactivateAll also clears Ruinous).
        Prayers.deactivateAll(player)
        deactivateAllCurses(player)
        player.attr[CURRENT_BOOK_ATTR] = book.name
        syncBookVarbit(player)
        // Novite Prayer.setPrayerBook -> InterfaceManager.sendPrayerBook: the prayer tab is sent again so the client builds the
        // grid, tooltips and slot clicks of the new book. With only the varbit the tab kept the old book's grid until a relog:
        // curse clicks did not activate (or hit another slot) and the tooltips were the other book's (owner 2026-10-11 031301,
        // 031458).
        player.openInterface(gg.rsmod.plugins.api.InterfaceDestination.PRAYER_TAB)
        player.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
        Prayers.confirmQuickPrayerSelection(player)
        // N546 (owner 2026-11-05 12:5x, choice A - no OSRS sound exists for it): every book change sounds like the hymnal unlock (N198,
        // Trailblazer 'unlock power') and says so in red, at every route (Azzanadra, altars, house altar, command).
        // GELUID-PRAYERBOOK-1812 (owner 18-12 'prayer book switch sound verkeerd haal de juiste uit de donors'): the OSRS book-change
        // sound LUNAR_CHANGE_SPELLBOOK 3613 (reference/runelite/gameval/SoundEffectID.java:3619) instead of the Trailblazer unlock.
        player.playSound(gg.rsmod.plugins.api.cfg.Sfx.LUNAR_CHANGE_SPELLBOOK)
        player.message("<col=ef1020>Your prayer book is now the ${bookTitle(book)}.</col>")
    }

    internal fun setPhotoBook(player: Player, book: PrayerBook) {
        if (gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.ownerOf(player) == null) return
        Prayers.deactivateAll(player)
        deactivateAllCurses(player)
        player.attr[CURRENT_BOOK_ATTR] = book.name
        syncBookVarbit(player)
    }

    /** N546: the book's name in the red switch line. */
    fun bookTitle(book: PrayerBook): String =
        when (book) {
            PrayerBook.RUINOUS -> "Ruinous Powers"
            PrayerBook.ANCIENT -> "Ancient Curses"
            else -> "normal prayers"
        }

    /** "normal", "ancient" (the existing messages) and "Ruinous Powers". */
    fun bookName(book: PrayerBook): String = if (book == PrayerBook.RUINOUS) "Ruinous Powers" else book.name.lowercase()

    /** N490 V6: migrate an old locked book at login, even when a saved combat timer is still running. */
    internal fun resetLockedRuinousBook(player: Player) {
        Prayers.deactivateAll(player)
        deactivateAllCurses(player)
        player.attr[CURRENT_BOOK_ATTR] = PrayerBook.NORMAL.name
        syncBookVarbit(player)
        Prayers.confirmQuickPrayerSelection(player)
        player.openInterface(gg.rsmod.plugins.api.InterfaceDestination.PRAYER_TAB)
    }

    /**
     * A click on the prayer grid (interface 271 component 8) while the curse book is shown.
     * Slot 0 uses the normal book's shared Protect Item state for drain/death integration, but
     * retains the Ancient-book level-50 and unlock requirements before entering that path.
     */
    /**
     * A curse-book click handled on its own tick (PvP run 2026-10-03, see Prayers.toggleNow): every curse and Turmoil. Protect Item
     * shares the normal book's queued path (its requirement dialogue), so it returns false.
     */
    fun onBookButtonNow(
        player: Player,
        slot: Int,
    ): Boolean {
        when (slot) {
            AncientCurse.PROTECT_ITEM_SLOT -> return false
            AncientCurse.TURMOIL_SLOT -> toggleTurmoil(player)
            else -> AncientCurse.bySlot(slot)?.let { toggleCurse(player, it) } ?: refused(player, "slot $slot", "no curse in that grid slot")
        }
        player.setVarc(Prayers.QUICK_PRAYERS_ACTIVE_VARC, 0)
        return true
    }

    suspend fun onBookButton(
        task: QueueTask,
        slot: Int,
    ) {
        val player = task.player
        when (slot) {
            AncientCurse.PROTECT_ITEM_SLOT -> {
                // N503 D1: Protect Item does not work in Deadman Mode - the curse slot says so too (DOOD-HOUDEN-WENS/06: it
                // does with the Guardian Angel attuned).
                if (player.attr[UNLOCKED_ATTR] == true && !ProtectItemDisabled.allowed(player)) {
                    player.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
                    ProtectItemDisabled.refuse(player)
                    return
                }
                if (player.attr[UNLOCKED_ATTR] != true) {
                    player.filterableMessage("Complete The Temple at Senntisten to use the Ancient Curses.")
                    return
                }
                if (player.skills.getMaxLevel(Skills.PRAYER) < PROTECT_ITEM_LEVEL) {
                    player.message(Prayers.requirementText(player, curse = true, slot = AncientCurse.PROTECT_ITEM_SLOT) ?: "You need a Prayer level of at least $PROTECT_ITEM_LEVEL to use Protect Item.")
                    return
                }
                // Protect Item is the normal book's shared state (class KDoc), so `Prayers.toggle`
                // runs the normal activation path, which ends in
                // `Prayers.setOverhead` - that function only knows about the 7 normal Protect/
                // Retribution/Smite/Redemption prayers, none of which can be active while the
                // curses book is shown, so it unconditionally computes PrayerIcon.NONE and wipes
                // out any curse overhead (e.g. an active Deflect Melee) that was genuinely still
                // active. Re-apply the real curse overhead immediately afterward so toggling
                // Protect Item under the curses book cannot silently clear a curse's icon.
                val wasActive = Prayers.isActive(player, Prayer.PROTECT_ITEM)
                Prayers.toggle(task, Prayer.PROTECT_ITEM)
                if (!wasActive && Prayers.isActive(player, Prayer.PROTECT_ITEM)) {
                    player.animate(PROTECT_ITEM_ACTIVATION_ANIMATION)
                    player.graphic(PROTECT_ITEM_ACTIVATION_GRAPHIC)
                }
                player.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, if (Prayers.isActive(player, Prayer.PROTECT_ITEM)) 1 else 0)
                refreshCurseOverhead(player)
            }
            AncientCurse.TURMOIL_SLOT -> toggleTurmoil(player)
            else -> AncientCurse.bySlot(slot)?.let { toggleCurse(player, it) }
        }
        player.setVarc(Prayers.QUICK_PRAYERS_ACTIVE_VARC, 0)
    }

    private fun quickCurseLevel(slot: Int): Int? = when (slot) {
        AncientCurse.PROTECT_ITEM_SLOT -> PROTECT_ITEM_LEVEL
        AncientCurse.TURMOIL_SLOT -> TURMOIL_LEVEL
        else -> AncientCurse.bySlot(slot)?.level
    }

    fun selectedQuickCurseSlots(player: Player): List<Int> =
        // N503 D1: Protect Item never takes part in a quick set.
        ((AncientCurse.PROTECT_ITEM_SLOT + 1)..AncientCurse.TURMOIL_SLOT).filter {
            player.getVarbit(AncientCurse.QUICK_VARBIT_BASE + it) != 0
        }

    /** Uses the same cache selection bits and exclusions as the ordinary curse grid. */
    fun selectQuickCurse(player: Player, slot: Int) {
        val level = quickCurseLevel(slot) ?: return
        if (getBook(player) != PrayerBook.ANCIENT || player.isDead() || !player.lock.canUsePrayer()) return
        val varbit = AncientCurse.QUICK_VARBIT_BASE + slot
        if (player.getVarbit(varbit) != 0) {
            player.setVarbit(varbit, 0)
            return
        }
        if (slot == AncientCurse.PROTECT_ITEM_SLOT) {
            player.setVarbit(varbit, 0)
            ProtectItemDisabled.refuse(player)
            return
        }
        if (player.attr[UNLOCKED_ATTR] != true || player.skills.getMaxLevel(Skills.PRAYER) < level) {
            player.setVarbit(varbit, 0)
            player.filterableMessage("You have not met the requirements for this curse.")
            return
        }
        val curse = AncientCurse.bySlot(slot)
        selectedQuickCurseSlots(player).forEach { otherSlot ->
            val other = AncientCurse.bySlot(otherSlot)
            val conflicts = when {
                slot == AncientCurse.TURMOIL_SLOT -> other?.conflictsWithTurmoil == true
                otherSlot == AncientCurse.TURMOIL_SLOT -> curse?.conflictsWithTurmoil == true
                curse != null && other != null -> curse.conflictsWith(other)
                else -> false
            }
            if (conflicts) player.setVarbit(AncientCurse.QUICK_VARBIT_BASE + otherSlot, 0)
        }
        player.setVarbit(varbit, 1)
    }

    fun toggleQuickCurses(player: Player) {
        if (getBook(player) != PrayerBook.ANCIENT || player.isDead() || !player.lock.canUsePrayer()) return
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.PRAYER,
            )
        ) {
            return
        }
        val selected = selectedQuickCurseSlots(player)
        if (selected.isEmpty()) {
            player.setVarc(Prayers.QUICK_PRAYERS_ACTIVE_VARC, 0)
            player.filterableMessage("You haven't selected any quick-curses.")
            return
        }
        val active = activeCurses(player).map { it.slot }.toMutableSet()
        if (isTurmoilActive(player)) active.add(AncientCurse.TURMOIL_SLOT)
        if (Prayers.isActive(player, Prayer.PROTECT_ITEM)) active.add(AncientCurse.PROTECT_ITEM_SLOT)
        val turningOff = active == selected.toSet()
        Prayers.deactivateAll(player)
        deactivateAllCurses(player)
        if (turningOff) return
        if (player.getCurrentPrayerPoints() <= 0 || player.attr[UNLOCKED_ATTR] != true) {
            player.filterableMessage("You cannot activate your quick-curses right now.")
            return
        }
        selected.filter { player.skills.getMaxLevel(Skills.PRAYER) >= (quickCurseLevel(it) ?: Int.MAX_VALUE) }.forEach { slot ->
            when (slot) {
                // Novite rev-667 `Prayer.switchPrayer`: every curse activation visual is inside
                // `if (!usingQuickPrayer)`, so quick-curse activation is visual-free (and, with no
                // graphic, silent - see the audio KDoc above).
                AncientCurse.PROTECT_ITEM_SLOT -> Prayers.activate(player, Prayer.PROTECT_ITEM)
                AncientCurse.TURMOIL_SLOT -> toggleTurmoil(player, playActivationVisual = false)
                else -> AncientCurse.bySlot(slot)?.let { toggleCurse(player, it, playActivationVisual = false) }
            }
        }
        val anyActive = activeCurses(player).isNotEmpty() || isTurmoilActive(player) || Prayers.isActive(player, Prayer.PROTECT_ITEM)
        player.setVarc(Prayers.QUICK_PRAYERS_ACTIVE_VARC, if (anyActive) 1 else 0)
    }

    /**
     * Total drain effect of everything active on the curse book, in the shared units
     * [Prayer.drainEffect] uses. Summed into [Prayers.drainPrayer]'s counter, so curses drain on
     * exactly the same schedule and with exactly the same prayer-bonus resistance as prayers.
     */
    /** The drain key of Turmoil (it is not an [AncientCurse] entry) for [Prayers.markActivated]. */
    const val TURMOIL_KEY = "turmoil"

    fun activeCurseDrainEffect(player: Player): Int {
        // A curse switched on this tick does not drain this tick (OSRS Wiki "Prayer flicking"; Prayers.activatedThisTick).
        var rate = activeCurses(player).filter { !Prayers.activatedThisTick(player, it) }.sumOf { it.drainEffect }
        if (isTurmoilActive(player) && !Prayers.activatedThisTick(player, TURMOIL_KEY)) rate += AncientCurse.TURMOIL_DRAIN_EFFECT
        return rate
    }

    private fun activeCurses(player: Player): MutableSet<AncientCurse> {
        var set = player.attr[ACTIVE_CURSES_ATTR]
        if (set == null) {
            set = mutableSetOf()
            player.attr[ACTIVE_CURSES_ATTR] = set
        }
        return set
    }

    fun isCurseActive(
        player: Player,
        curse: AncientCurse,
    ): Boolean = activeCurses(player).contains(curse)

    // Owner 2026-10-11 ("curses sometimes do not turn on", clicked curse does not light): every curse decision is traced, a
    // refusal as a PROBLEM line with its reason - several refusals only show a filterable message the chat filter can hide.
    private fun traceOn(player: Player, name: String) =
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) { "curse on ${player.username} $name points=${player.getCurrentPrayerPoints()}" }

    private fun traceOff(player: Player, name: String) =
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) { "curse off ${player.username} $name" }

    private fun refused(player: Player, name: String, reason: String) =
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.COMBAT) { "curse $name refused for ${player.username}: $reason" }

    fun toggleCurse(
        player: Player,
        curse: AncientCurse,
        playActivationVisual: Boolean = true,
    ) {
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.PRAYER,
            )
        ) {
            refused(player, curse.curseName, "prayer restricted here")
            return
        }
        if (isCurseActive(player, curse)) {
            deactivateCurse(player, curse)
            return
        }
        if (player.attr[UNLOCKED_ATTR] != true) {
            refused(player, curse.curseName, "curses not unlocked")
            player.filterableMessage("Complete The Temple at Senntisten to use the Ancient Curses.")
            return
        }
        if (getBook(player) != PrayerBook.ANCIENT) {
            refused(player, curse.curseName, "book is ${getBook(player)}")
            player.filterableMessage("You must switch to the ancient book first - use: curse book ancient.")
            return
        }
        if (player.skills.getMaxLevel(Skills.PRAYER) < curse.level) {
            refused(player, curse.curseName, "prayer level ${player.skills.getMaxLevel(Skills.PRAYER)} < ${curse.level}")
            Prayers.refuseSound(player)
            player.message(Prayers.requirementText(player, curse = true, slot = curse.slot) ?: "You need a Prayer level of at least ${curse.level} to use ${curse.curseName}.")
            return
        }
        if (player.getCurrentPrayerPoints() <= 0) {
            refused(player, curse.curseName, "no prayer points")
            Prayers.refuseNoPoints(player)
            return
        }
        // Dragon scimitar Sever (and every other overhead-disabling effect) blocks the curse book's Deflects too; before,
        // only the normal book checked the timer, so a severed player could re-enable a Deflect at once (owner 2026-09-18).
        if (curse.category == AncientCurse.Category.DEFLECT_COMBAT && Prayers.overheadsDisabled(player)) {
            refused(player, curse.curseName, "overhead prayers disabled")
            player.setVarbit(curse.varbit, 0)
            player.message("You cannot use overhead prayers right now.")
            return
        }
        activeCurses(player).filter { curse.conflictsWith(it) }.forEach { deactivateCurse(player, it, playSound = false) }
        if (curse.conflictsWithTurmoil && isTurmoilActive(player)) {
            setTurmoil(player, false)
            resetTurmoilBonus(player)
            player.filterableMessage("You deactivate Turmoil.")
        }
        activeCurses(player).add(curse)
        player.setVarbit(curse.varbit, 1)
        // Owner 2026-10-11 (Show stat adjustments): Leech Ranged / Magic's modifier shows from the moment the curse is on, not
        // only after its first proc in a fight (tested: the tab showed only the client's own +5 %).
        syncStatVarbits(player)
        traceOn(player, curse.curseName)
        Prayers.markActivated(player, curse)
        if (playActivationVisual) {
            val darkan = DARKAN_ACTIVATION[curse]
            (curse.activationAnimation ?: darkan?.first)?.let { player.animate(it) }
            (curse.activationGraphic ?: darkan?.second)?.let { player.graphic(it) }
            // Berserker's own graphic carries its sound (client side). Every other curse keeps the owner's by-ear sound; for the Saps
            // and Deflects the Darkan graphic adds its cache sound (8115 / 8107) - both are heard (owner 2026-10-09).
            if (curse.activationGraphic == null) activationSound(curse)?.let { player.playSound(it, volume = Prayers.PRAYER_SOUND_VOLUME) }
        }
        player.filterableMessage("You activate ${curse.curseName}.")
        refreshCurseOverhead(player)
    }

    fun deactivateCurse(
        player: Player,
        curse: AncientCurse,
        playSound: Boolean = true,
    ) {
        if (activeCurses(player).remove(curse)) {
            traceOff(player, curse.curseName)
            player.setVarbit(curse.varbit, 0)
            if (playSound) player.playSound(CURSE_DEACTIVATE_SOUND, volume = Prayers.PRAYER_SOUND_VOLUME)
            player.filterableMessage("You deactivate ${curse.curseName}.")
            refreshCurseOverhead(player)
            releaseCurseEffects(player, curse)
        }
    }

    fun deactivateAllCurses(player: Player) {
        if (activeCurses(player).isEmpty() && !isTurmoilActive(player)) return
        activeCurses(player).forEach { player.setVarbit(it.varbit, 0) }
        val released = activeCurses(player).toList()
        activeCurses(player).clear()
        released.forEach { releaseCurseEffects(player, it) }
        setTurmoil(player, false)
        player.attr.remove(TURMOIL_BONUS_ATTR)
        // Bulk shutdowns (death, logout, book switch, zero prayer, pool) mirror Novite's
        // closePrayers path and are silent. Sound 2663 belongs to an explicit toggle-off only.
        refreshCurseOverhead(player)
    }

    private fun refreshCurseOverhead(player: Player) {
        // Deflect Summoning can run alongside a combat Deflect (wiki.darkan.org: "Deflect
        // Summoning can be used with other Deflect Curses, but not with Wrath, or Soul Split"), so
        // two icon-bearing curses can genuinely be active at once. The previous code had to drop
        // one of them, because only one head icon renders at a time.
        //
        // 2026-09-06: it does not have to drop anything. The decoded `headicons_prayer` sheet has
        // dedicated *combined* frames for exactly these pairings - 16/17/18 are Deflect Summoning
        // drawn together with Deflect Melee/Missiles/Magic (see [PrayerIcon]) - which is how real
        // RS shows both. Everything else stays mutually exclusive by [AncientCurse.conflictsWith],
        // so at most one non-Summoning icon can be active anyway.
        val active = activeCurses(player)
        val summoning = active.any { it.category == AncientCurse.Category.DEFLECT_SUMMONING }
        val combat = active.firstOrNull { it.icon != null && it.category != AncientCurse.Category.DEFLECT_SUMMONING }?.icon
        val icon = PrayerIcon.combinedDeflect(summoning, combat) ?: PrayerIcon.NONE
        if (player.prayerIcon != icon.id) {
            player.prayerIcon = icon.id
            player.addBlock(UpdateBlockType.APPEARANCE)
        }
    }

    // ---- Sap / Leech escalation --------------------------------------------------------------

    private fun drainState(target: Pawn): MutableMap<Int, Int> {
        var map = target.attr[CURSE_DRAIN_PCT_ATTR]
        if (map == null) {
            map = mutableMapOf()
            target.attr[CURSE_DRAIN_PCT_ATTR] = map
        }
        return map
    }

    private fun boostState(player: Player): MutableMap<Int, Int> {
        var map = player.attr[LEECH_BOOST_PCT_ATTR]
        if (map == null) {
            map = mutableMapOf()
            player.attr[LEECH_BOOST_PCT_ATTR] = map
        }
        return map
    }

    /** Called when the target dies/logs out so the next fight starts from the base drain again. */
    fun clearDrainState(target: Pawn) {
        target.attr.remove(CURSE_DRAIN_PCT_ATTR)
        target.attr.remove(CURSE_BASE_DRAIN_ATTR)
        if (target is Player) syncStatVarbits(target)
    }

    private fun baseDrainState(target: Pawn): MutableMap<Int, MutableSet<Player>> =
        target.attr[CURSE_BASE_DRAIN_ATTR] ?: mutableMapOf<Int, MutableSet<Player>>().also { target.attr[CURSE_BASE_DRAIN_ATTR] = it }

    private fun cursedTargets(caster: Player): MutableMap<AncientCurse, MutableSet<Pawn>> =
        caster.attr[CURSED_TARGETS_ATTR] ?: mutableMapOf<AncientCurse, MutableSet<Pawn>>().also { caster.attr[CURSED_TARGETS_ATTR] = it }

    private fun resetLeechBoosts(player: Player) {
        player.attr.remove(LEECH_BOOST_PCT_ATTR)
    }

    private fun resetTurmoilBonus(player: Player) {
        player.attr.remove(TURMOIL_BONUS_ATTR)
        syncTurmoilVarbits(player)
    }

    /** Novite's first successful Turmoil melee hit snapshots the opponent's base levels. */
    private fun establishTurmoilBonus(
        player: Player,
        target: Pawn,
    ) {
        val bonuses = player.attr[TURMOIL_BONUS_ATTR] ?: mutableMapOf<Int, Int>().also { player.attr[TURMOIL_BONUS_ATTR] = it }
        val attack = maxLevel(target, Skills.ATTACK, NpcSkills.ATTACK).coerceAtMost(TURMOIL_TARGET_LEVEL_CAP)
        val strength = maxLevel(target, Skills.STRENGTH, NpcSkills.STRENGTH).coerceAtMost(TURMOIL_TARGET_LEVEL_CAP)
        val defence = maxLevel(target, Skills.DEFENCE, NpcSkills.DEFENCE).coerceAtMost(TURMOIL_TARGET_LEVEL_CAP)
        bonuses[Skills.ATTACK] = attack * TURMOIL_TARGET_ATTACK_PCT / 100
        bonuses[Skills.STRENGTH] = strength * TURMOIL_TARGET_STRENGTH_PCT / 100
        bonuses[Skills.DEFENCE] = defence * TURMOIL_TARGET_DEFENCE_PCT / 100
        syncTurmoilVarbits(player)
    }

    private fun maxLevel(
        target: Pawn,
        playerSkill: Int,
        npcSkill: Int,
    ): Int =
        when (target) {
            is Player -> target.skills.getMaxLevel(playerSkill)
            is Npc -> target.stats.getMaxLevel(npcSkill)
            else -> 0
        }

    private fun currentLevel(
        target: Pawn,
        playerSkill: Int,
        npcSkill: Int,
    ): Int =
        when (target) {
            is Player -> target.skills.getCurrentLevel(playerSkill)
            is Npc -> target.stats.getCurrentLevel(npcSkill)
            else -> 0
        }

    /**
     * One escalation step of a Sap/Leech drain on [target]'s stat (see the stat-model KDoc above):
     * the first proc from [caster] applies the base modifier; every later proc removes one percent
     * of the max level as a real drain, up to `capPct - basePct` percent, never below that floor.
     * Returns false only when the target is already fully drained ("has no effect").
     */
    private fun escalateDrain(
        caster: Player,
        curse: AncientCurse,
        target: Pawn,
        playerSkill: Int,
        npcSkill: Int,
        basePct: Int,
        capPct: Int,
    ): Boolean {
        val max = maxLevel(target, playerSkill, npcSkill)
        if (max <= 0) return false
        // Owner 2026-09-19 ("it shows the message but does not drain"): the first proc used to register only the invisible base
        // modifier, and with the 45-second proc cooldown the first visible level came 45 s later - in a normal fight never.
        // Every proc (the first included) now also removes one real level; the cap and the one-proc-per-45-s rule are unchanged.
        baseDrainState(target).getOrPut(playerSkill) { mutableSetOf() }.add(caster)
        cursedTargets(caster).getOrPut(curse) { mutableSetOf() }.add(target)
        val state = drainState(target)
        val maxExtra = capPct - basePct
        val floor = max - (max * maxExtra / 100.0).toInt().coerceAtLeast(1)
        // Owner 2026-09-23 ("it did the curse animation but i didnt get 100 range"): the escalation used to be a lifetime step
        // counter that only reset when the curse was switched off, so once it had counted to the cap every later proc did
        // nothing although the drained level had long regenerated. The real level is the state now: the curse drains again
        // whenever the target is above the floor (the drain "regenerates over time as usual", KB above).
        val changed =
            when {
                currentLevel(target, playerSkill, npcSkill) <= floor && !hasPotionBoost(target, playerSkill) -> false
                else -> {
                    val step = (max / 100.0).toInt().coerceAtLeast(1)
                    val now = currentLevel(target, playerSkill, npcSkill)
                    // Owner 2026-09-19: a potion-boosted level loses at most 1 per trigger (117 -> 116), never the
                    // whole boost at once; an unboosted level drains the normal step down to the floor.
                    val wanted = maxOf(floor, now - step)
                    val drain = if (hasPotionBoost(target, playerSkill)) 1 else now - wanted
                    if (now > wanted && drain > 0) {
                        when (target) {
                            // setCurrentLevel, not alterCurrentLevel: the latter clamps to the base level with its default cap,
                            // which snapped a boosted 117 straight to 99 (the owner's reported bug).
                            is Player -> target.skills.setCurrentLevel(playerSkill, now - drain)
                            is Npc -> target.stats.alterCurrentLevel(npcSkill, -drain)
                        }
                    }
                    // Prayer-tab modifier: the percent of the max level currently drained, never above the escalation cap.
                    val drained = (max - currentLevel(target, playerSkill, npcSkill)).coerceAtLeast(0)
                    state[playerSkill] = (drained * 100 / max).coerceIn(0, maxExtra)
                    true
                }
            }
        if (target is Player) syncStatVarbits(target)
        return changed
    }

    private val leechSkills = mapOf(
        Skills.ATTACK to AncientCurse.LEECH_ATTACK,
        Skills.STRENGTH to AncientCurse.LEECH_STRENGTH,
        Skills.DEFENCE to AncientCurse.LEECH_DEFENCE,
        Skills.RANGED to AncientCurse.LEECH_RANGED,
        Skills.MAGIC to AncientCurse.LEECH_MAGIC,
    )

    /**
     * Owner balance decision 2026-09-29 (Leech Ranged / Leech Magic were far weaker than the OSRS prayers beside them):
     * while active, Leech Ranged gives exactly Rigour's offence (+20 % accuracy, +23 % damage) and Leech Magic exactly
     * Augury's offence (+25 % accuracy, +4 % magic damage); neither gives Rigour's / Augury's +25 % Defence. Their drain
     * on the target is unchanged, and they no longer add real levels per proc. Every other Leech keeps the 2011 values.
     * Owner 2026-09-29, after testing: "one hit lower" than Rigour / Augury by a lower damage percentage, accuracy kept -
     * Leech Ranged damage +18 % (Rigour +23 %), Leech Magic no magic damage (Augury +4 %); Leech Defence a flat +15 % Defence
     * while active (no real levels per proc), its drain unchanged.
     *
     * Owner decision 2026-10-06 (bug 031309 "the leech prayers do not up my combat stats", OWNER_QUESTIONS Q5 answer A) replaces
     * the 2026-09-29 rule for Leech Magic and Leech Defence: they no longer carry a hidden Augury / +15 % modifier and give a
     * visible +1 level per proc exactly like Leech Attack / Leech Strength - one shared path ([STAT_LEECHES_WITH_LEVEL_BOOST],
     * [escalateBoost], the 5 % base in [leechMultiplier]). Leech Ranged keeps its 2026-09-29 Rigour-style modifier (not part of
     * that decision). Proc chance: Darkan `CurseManager.LEECH_PROC_CHANCE` 0.20 ([LEECH_PROC_CHANCE_PERCENT]).
     */
    const val LEECH_RANGED_ACCURACY = 1.20

    /**
     * Owner 2026-10-09 (on advice): x1.13, so even at the +5 Leech maximum it stays one hit under Rigour's x1.23 (122 x 1.13 = 138 vs
     * 117 x 1.23 = 144), the 2026-09-29 rule "one hit lower" (1.18 equalled Rigour once the +1 levels came in).
     * N496 (owner 2026-10-31 22:4x, Curses ranged = Normal +1): x1.23 = Rigour, so Leech Ranged starts level with Rigour and the up
     * to 5 leeched levels give the +1 (+2 at most, never above Ruinous Annihilate x1.31). Was 2-3 max hits under Rigour.
     */
    const val LEECH_RANGED_DAMAGE = 1.23

    /**
     * Owner 2026-10-09: the 10-06 question Q5 offered "visible +1 per proc" OR "keep the hidden modifier", never both, so the
     * Augury-even Leech Magic of 2026-09-29 was dropped by mistake. Leech Magic gives Augury-level offence again (+20 % magic
     * accuracy, no magic damage, no Defence) while on, and Leech Ranged keeps Rigour's (above) - each with the visible +1 level
     * per proc on top.
     */
    /**
     * Owner 2026-10-09 (final): Leech Magic has Augury's offence - x1.25 magic accuracy and +4 % magic damage
     * ([LEECH_MAGIC_DAMAGE], MagicCombatFormula.getPrayerMagicDamage) - but not its Defence, plus the +1 Magic level per proc.
     */
    const val LEECH_MAGIC_ACCURACY = 1.25
    const val LEECH_MAGIC_DAMAGE = 0.04

    /**
     * The stat Leeches whose every proc is a visible +1 level (owner 2026-09-19 Attack/Strength; Magic/Defence 2026-10-06;
     * Ranged 2026-10-09).
     */
    val STAT_LEECHES_WITH_LEVEL_BOOST: Set<Int> = setOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)

    /** Owner 2026-10-09: a Leech lifts a stat at most this many levels above the level it had at the first proc, potion included. */
    const val LEECH_LEVEL_CAP = 5

    /** The Leech self-boost: a combat modifier that exists exactly while the Leech is active ([damage]: the damage roll). */
    fun leechMultiplier(player: Player, skill: Int, damage: Boolean = false): Double {
        val curse = leechSkills[skill] ?: return 1.0
        if (!isCurseActive(player, curse)) return 1.0
        return when (skill) {
            Skills.RANGED -> if (damage) LEECH_RANGED_DAMAGE else LEECH_RANGED_ACCURACY
            Skills.MAGIC -> if (damage) 1.0 else LEECH_MAGIC_ACCURACY
            else -> 1.0 + leechBoostPct(skill) / 100.0
        }
    }

    /**
     * The Sap self-boost ([SAP_SELF_BOOST_PCT], owner 2026-10-11): while the Sap is on - Sap Warrior Attack (accuracy) and
     * Strength (max hit), Sap Ranger ranged accuracy and damage, Sap Mage magic accuracy only ([damage]: the damage roll).
     */
    fun sapMultiplier(player: Player, skill: Int, damage: Boolean = false): Double {
        val boost = 1.0 + SAP_SELF_BOOST_PCT / 100.0
        return when {
            (skill == Skills.ATTACK || skill == Skills.STRENGTH) && isCurseActive(player, AncientCurse.SAP_WARRIOR) -> boost
            skill == Skills.RANGED && isCurseActive(player, AncientCurse.SAP_RANGER) -> boost
            skill == Skills.MAGIC && !damage && isCurseActive(player, AncientCurse.SAP_MAGE) -> boost
            else -> 1.0
        }
    }

    /**
     * What the curse book adds to [skill] in the combat formulas: the Leech or the Sap of that stat (a Sap and a Leech of the
     * same type never run together, [AncientCurse.conflictsWith]; both are off while Turmoil runs, and the formulas take
     * Turmoil instead - the owner's "no stacking with Turmoil").
     */
    fun curseBoostMultiplier(player: Player, skill: Int, damage: Boolean = false): Double =
        maxOf(leechMultiplier(player, skill, damage), sapMultiplier(player, skill, damage))

    /** Prayer-tab percentage of the caster's own active Sap boost for [skill] (0 when none). */
    private fun sapBoostPct(player: Player, skill: Int): Int =
        if (sapMultiplier(player, skill) > 1.0) SAP_SELF_BOOST_PCT else 0

    /**
     * The highest own stat varbit (6857+) value above 30 a Leech can reach for a stat of [baseLevel]: its modifier above the
     * client's own 5 % plus [LEECH_LEVEL_CAP] leeched levels ([syncStatVarbits]).
     */
    fun leechStatVarbitMax(skill: Int, baseLevel: Int): Int =
        Math.round((leechBoostPct(skill) - LEECH_BOOST_BASE_PCT) * baseLevel / 100.0).toInt() + LEECH_LEVEL_CAP

    /** Prayer-tab percentage of the Leech self-boost modifier for [skill]. */
    private fun leechBoostPct(skill: Int): Int =
        when (skill) {
            Skills.RANGED -> Math.round((LEECH_RANGED_ACCURACY - 1.0) * 100).toInt()
            Skills.MAGIC -> Math.round((LEECH_MAGIC_ACCURACY - 1.0) * 100).toInt()
            Skills.ATTACK -> LEECH_ATTACK_BOOST_PCT
            Skills.STRENGTH -> LEECH_STRENGTH_BOOST_PCT
            Skills.DEFENCE -> LEECH_DEFENCE_BOOST_PCT
            else -> 0
        }

    /**
     * Escalated self-boost: the first proc only establishes the base modifier; each later proc adds
     * one real level up to `(cap - base)` percent of the max level, which then decays like a potion.
     */
    /** Returns false when the stat is already [LEECH_LEVEL_CAP] levels above its start (the proc then lifts nothing). */
    private fun escalateBoost(
        player: Player,
        skill: Int,
    ): Boolean {
        val state = boostState(player)
        val maxExtra = LEECH_BOOST_CAP_PCT - LEECH_BOOST_BASE_PCT
        val max = player.skills.getMaxLevel(skill)
        // Every proc, the first included, is a real +1 level (owner 2026-09-19 / 09-29 "always only +1"). Owner 2026-10-09: also on
        // top of a potion (117 Ranged -> 118), at most [LEECH_LEVEL_CAP] levels above the level the stat had at the first proc; the
        // extra decays like a potion boost. A stat back at (or under) that level starts a new run from where it is now.
        val starts = player.attr[LEECH_START_LEVEL_ATTR] ?: mutableMapOf<Int, Int>().also { player.attr[LEECH_START_LEVEL_ATTR] = it }
        val current = player.skills.getCurrentLevel(skill)
        val start = starts[skill]?.takeIf { current > it } ?: current
        starts[skill] = start
        val raised = current < start + LEECH_LEVEL_CAP
        if (raised) player.skills.setCurrentLevel(skill, current + 1)
        // The curse tab shows the Leech's own share (not the potion's): the levels above the start, as a percentage.
        val leeched = (player.skills.getCurrentLevel(skill) - start).coerceAtLeast(0)
        state[skill] = (leeched * 100 / max).coerceIn(0, maxExtra).let { if (leeched > 0) it.coerceAtLeast(1) else it }
        syncStatVarbits(player)
        return raised
    }

    /**
     * Owner balance decision (2026-09-18, P0 buglist): Sap and Leech curses were draining far too much. Each Sap/Leech
     * curse may proc at most once per [SAP_LEECH_COOLDOWN_TICKS] (45 s then; 15 s since 2026-10-09) per caster, and every proc drains at most one
     * level (the escalation step), boosted stats included. Leech Special Attack is limited separately to
     * [LEECH_SPECIAL_PCT] % once per [LEECH_SPECIAL_COOLDOWN_TICKS] (60 s then; 15 s since 2026-10-09). These are owner values, not 2011 values.
     */
    // Owner 2026-10-09 (on advice): 15 s for every Sap/Leech, Leech Special Attack included, keeping its 5 %. The 45 s / 60 s of
    // 2026-09-18 were set when a proc drained a large share; with "+1 level per proc, at most +5" and the potion-like decay of
    // 1 level per 60 s a proc about every 57 s never got past +1. Novite, Darkan and Void have no cooldown at all.
    const val SAP_LEECH_COOLDOWN_TICKS = 25
    const val LEECH_SPECIAL_COOLDOWN_TICKS = 25
    const val LEECH_SPECIAL_PCT = 5
    private val CURSE_PROC_CYCLE_ATTR = AttributeKey<MutableMap<AncientCurse, Int>>()

    /**
     * The curses conformance bots use this to exercise proc effects deterministically.
     */
    val SCENE_ALWAYS_PROC = AttributeKey<Boolean>()

    private fun cooldownTicks(curse: AncientCurse): Int =
        if (curse == AncientCurse.LEECH_SPECIAL_ATTACK) LEECH_SPECIAL_COOLDOWN_TICKS else SAP_LEECH_COOLDOWN_TICKS

    internal fun offCooldown(attacker: Player, curse: AncientCurse): Boolean {
        val last = attacker.attr[CURSE_PROC_CYCLE_ATTR]?.get(curse) ?: return true
        return attacker.world.currentCycle - last >= cooldownTicks(curse)
    }

    private fun startCooldown(attacker: Player, curse: AncientCurse) {
        val map = attacker.attr[CURSE_PROC_CYCLE_ATTR] ?: mutableMapOf<AncientCurse, Int>().also { attacker.attr[CURSE_PROC_CYCLE_ATTR] = it }
        map[curse] = attacker.world.currentCycle
    }

    private fun sap(
        attacker: Player,
        curse: AncientCurse,
        target: Pawn,
        vararg skills: Pair<Int, Int>,
    ): Boolean = skills.map { (p, n) -> escalateDrain(attacker, curse, target, p, n, SAP_BASE_PCT, SAP_CAP_PCT) }.any { it }

    /** Returns false when the caster's stat was already at the Leech maximum, so the proc boosted nothing. */
    private fun leech(
        attacker: Player,
        curse: AncientCurse,
        target: Pawn,
        playerSkill: Int,
        npcSkill: Int,
    ): Boolean {
        escalateDrain(attacker, curse, target, playerSkill, npcSkill, LEECH_DRAIN_BASE_PCT, LEECH_DRAIN_CAP_PCT)
        // Leech Ranged carries its whole boost as the modifier (owner 2026-09-29): no real levels per proc. Leech Magic / Defence
        // did the same until the owner's 2026-10-06 decision (bug 031309): now +1 visible level per proc like Attack / Strength.
        val raised = playerSkill !in STAT_LEECHES_WITH_LEVEL_BOOST || escalateBoost(attacker, playerSkill)
        // The caster's prayer tab shows the boost from the first proc (Novite adjustStat on every leech proc); Leech Energy and
        // Leech Special Attack have no escalateBoost (conform curses 2026-10-09: Leech Ranged's tab stayed at 30 before 10-09).
        syncStatVarbits(attacker)
        return raised
    }

    /**
     * Combat hook for Sap/Leech/Soul Split, called once per landed hit from the single shared
     * `dealHit` entry point every combat style routes through (see combat/PawnExt.kt). Novite's
     * order is important: Soul Split always fires; only one style-matching Sap/Leech/Turmoil
     * effect can fire; Defence/Energy/Special and Sap Spirit are checked afterward.
     */
    fun onDamageDealt(
        attacker: Pawn,
        target: Pawn,
        damage: Int,
        style: CombatClass = CombatClass.MELEE,
    ) {
        if (attacker !is Player || damage <= 0) return
        val active = activeCurses(attacker)
        if (active.isEmpty() && !isTurmoilActive(attacker)) return
        if (active.contains(AncientCurse.SOUL_SPLIT)) {
            applySoulSplit(attacker, target, damage)
        }
        fun tryCurse(curse: AncientCurse): Boolean {
            val scene = attacker.attr[SCENE_ALWAYS_PROC] == true
            if (!active.contains(curse) || (!scene && (!offCooldown(attacker, curse) || !attacker.world.percentChance(curse.activationChancePercent)))) return false
            startCooldown(attacker, curse)
            applySapLeech(attacker, target, curse)
            return true
        }

        // Novite Prayer.java: Turmoil is evaluated first on a melee hit and snapshots the
        // opponent's base levels after its 1-in-5 roll succeeds.
        if (style == CombatClass.MELEE && isTurmoilActive(attacker)) {
            if (attacker.world.percentChance(20.0)) {
                establishTurmoilBonus(attacker, target)
                return
            }
        }

        val styleEffectTriggered =
            when (style) {
                CombatClass.MELEE ->
                    // The donor uses an else-if chain: when Sap Warrior is active, a failed Sap
                    // roll does not fall through to Leech Attack/Strength. Turmoil has the same
                    // gate above; only the style-independent curses may follow a failed roll.
                    if (isTurmoilActive(attacker)) {
                        false
                    } else {
                        when {
                            active.contains(AncientCurse.SAP_WARRIOR) -> tryCurse(AncientCurse.SAP_WARRIOR)
                            active.contains(AncientCurse.LEECH_ATTACK) -> tryCurse(AncientCurse.LEECH_ATTACK)
                            active.contains(AncientCurse.LEECH_STRENGTH) -> tryCurse(AncientCurse.LEECH_STRENGTH)
                            else -> false
                        }
                    }
                CombatClass.RANGED ->
                    when {
                        active.contains(AncientCurse.SAP_RANGER) -> tryCurse(AncientCurse.SAP_RANGER)
                        active.contains(AncientCurse.LEECH_RANGED) -> tryCurse(AncientCurse.LEECH_RANGED)
                        else -> false
                    }
                CombatClass.MAGIC ->
                    when {
                        active.contains(AncientCurse.SAP_MAGE) -> tryCurse(AncientCurse.SAP_MAGE)
                        active.contains(AncientCurse.LEECH_MAGIC) -> tryCurse(AncientCurse.LEECH_MAGIC)
                        else -> false
                    }
                else -> false
            }
        if (styleEffectTriggered) return

        // Novite's style-independent fall-through order. This intentionally permits only one
        // proc per landed hit, even when several compatible curses are active.
        when {
            tryCurse(AncientCurse.LEECH_DEFENCE) -> Unit
            tryCurse(AncientCurse.LEECH_ENERGY) -> Unit
            tryCurse(AncientCurse.LEECH_SPECIAL_ATTACK) -> Unit
            tryCurse(AncientCurse.SAP_SPIRIT) -> Unit
        }
    }

    /**
     * Soul Split's real visual, PROVEN from Novite `Player.handleSoulSplit`: an outgoing
     * projectile (2263) from caster to target, a graphic (2264) on the target one tick later, and
     * a return projectile (2263) from target back to caster - the "souls" travelling out and back.
     * Timing is the exact fixed 667 projectile route used by Novite's `handleSoulSplit`; the
     * outgoing and one-tick-later return packets use the same start/end heights and delay.
     */
    private const val SOUL_SPLIT_PROJECTILE_GFX = 2263
    private const val SOUL_SPLIT_TARGET_GFX = 2264

    /**
     * Soul Split heals 20 % of the damage ([soulSplitHeal]) and drains 20 % of it from the target's prayer. Per hit that is a fifth of a
     * small number, and flooring each hit on its own lost everything below 5 (owner 2026-09-22: "Soul Split: hits van 1-4
     * geven niets"). The remainder is carried per player, so every 5 damage dealt is exactly 1 point over a fight.
     */
    private val SOUL_SPLIT_HEAL_REMAINDER = AttributeKey<Int>()

    /** Owner 2026-12-26: Soul Split heals 5% of the damage done to a player (was 20%); against monsters it stays 20%. */
    const val SOUL_SPLIT_HEAL_PCT = 20
    const val SOUL_SPLIT_HEAL_PLAYER_PCT = 5

    /**
     * What Soul Split heals for [damage] on [target]. The remainder is in hundredths of a hitpoint, one for both rates, so small hits
     * still add up and changing between a player and a monster neither gains nor loses anything.
     */
    internal fun soulSplitHeal(
        attacker: Pawn,
        target: Pawn,
        damage: Int,
    ): Int {
        if (damage <= 0) return 0
        val total = (attacker.attr[SOUL_SPLIT_HEAL_REMAINDER] ?: 0) + damage * (if (target is Player) SOUL_SPLIT_HEAL_PLAYER_PCT else SOUL_SPLIT_HEAL_PCT)
        attacker.attr[SOUL_SPLIT_HEAL_REMAINDER] = total % 100
        return total / 100
    }

    private val SOUL_SPLIT_DRAIN_REMAINDER = AttributeKey<Int>()

    internal fun soulSplitFifths(
        holder: Pawn,
        key: AttributeKey<Int>,
        damage: Int,
    ): Int {
        if (damage <= 0) return 0
        val total = (holder.attr[key] ?: 0) + damage
        holder.attr[key] = total % 5
        return total / 5
    }

    private fun applySoulSplit(
        attacker: Player,
        target: Pawn,
        damage: Int,
    ) {
        attacker.world.spawn(
            attacker.createProjectile(
                target,
                SOUL_SPLIT_PROJECTILE_GFX,
                CURSE_PROJECTILE_START_HEIGHT,
                CURSE_PROJECTILE_END_HEIGHT,
                angle = 0,
                steepness = 0,
                delay = CURSE_PROJECTILE_DELAY,
                lifespan = CURSE_PROJECTILE_LIFESPAN,
            ),
        )
        if (!gg.rsmod.plugins.content.combat.LifeLeech.immune(target)) attacker.heal(soulSplitHeal(attacker, target, damage))
        if (target is Player) target.decreasePrayerPoints(soulSplitFifths(target, SOUL_SPLIT_DRAIN_REMAINDER, damage))
        attacker.playSound(SOUL_SPLIT_HIT_SOUND, volume = Prayers.PRAYER_SOUND_VOLUME)
        // Graphic packet delays are 20 ms client cycles; one game tick is 30 cycles.
        target.graphic(SOUL_SPLIT_TARGET_GFX, delay = 30)
        attacker.queue {
            wait(1)
            if (!attacker.isDead()) {
                attacker.playSound(SOUL_SPLIT_RETURN_SOUND, volume = Prayers.PRAYER_SOUND_VOLUME)
                attacker.world.spawn(
                    target.createProjectile(
                        attacker,
                        SOUL_SPLIT_PROJECTILE_GFX,
                        CURSE_PROJECTILE_START_HEIGHT,
                        CURSE_PROJECTILE_END_HEIGHT,
                        angle = 0,
                        steepness = 0,
                        delay = CURSE_PROJECTILE_DELAY,
                        lifespan = CURSE_PROJECTILE_LIFESPAN,
                    ),
                )
            }
        }
    }

    /**
     * Owner 2026-09-29: "no sounds at a curse effect". The effects were made silent on 2026-09-14 because their body, projectile
     * and impact sequences carry no frame sound in the 667 cache - but the sounds were never on those sequences: the server
     * sends them. RS Wiki "Leech Curses" trivia: "The sound of the leech curse happening is likely to be the sound of someone
     * sucking blood." Darkan (researched 727 server) sends, per proc, the cast sound when the curse fires and the impact sound
     * when its projectile lands (`PrayerManager.processLeeches`: Sap 8115 cast / 8116 impact, Leech 8109 cast / 8110 impact,
     * `soundEffect(target, id, true)` = an area sound both fighters hear; `Leech.playLeechEffect` 8109).
     * Sap's cast sound 8115 is also the radius-0 frame sound of its caster graphic's sequence (2214.. -> 12570), which only
     * the caster's own client plays, so he is left out of that area sound. Impacts land with the target graphic (delay 30).
     */
    private const val SAP_CAST_SOUND = 8115
    private const val SAP_IMPACT_SOUND = 8116
    private const val LEECH_CAST_SOUND = 8109
    private const val LEECH_IMPACT_SOUND = 8110
    private const val CURSE_EFFECT_SOUND_RADIUS = 10
    private const val CURSE_IMPACT_SOUND_DELAY = 30

    private fun playEffectSounds(
        attacker: Player,
        target: Pawn,
        curse: AncientCurse,
    ) {
        val (cast, impact) =
            when (curse.category) {
                AncientCurse.Category.SAP -> SAP_CAST_SOUND to SAP_IMPACT_SOUND
                AncientCurse.Category.LEECH -> LEECH_CAST_SOUND to LEECH_IMPACT_SOUND
                else -> return
            }
        val world = attacker.world
        world.spawn(
            gg.rsmod.game.model.entity.AreaSound(attacker.tile, cast, CURSE_EFFECT_SOUND_RADIUS, volume = 1).apply {
                if (curse.castGraphic != null && curse.category == AncientCurse.Category.SAP) excluded = attacker
            },
        )
        world.spawn(gg.rsmod.game.model.entity.AreaSound(target.tile, impact, CURSE_EFFECT_SOUND_RADIUS, volume = 1, delay = CURSE_IMPACT_SOUND_DELAY))
    }

    private fun applySapLeech(
        attacker: Player,
        target: Pawn,
        curse: AncientCurse,
    ) {
        // Conformance bots can force a proc without replacing their current attack animation.
        curse.castAnimation?.let { attacker.animate(it, priority = attacker.attr[SCENE_ALWAYS_PROC] != true) }
        curse.castGraphic?.let { attacker.graphic(it) }
        curse.projectileGraphic?.let {
            attacker.world.spawn(
                attacker.createProjectile(
                    target,
                    it,
                    CURSE_PROJECTILE_START_HEIGHT,
                    CURSE_PROJECTILE_END_HEIGHT,
                    angle = 0,
                    steepness = 0,
                    delay = CURSE_PROJECTILE_DELAY,
                    lifespan = CURSE_PROJECTILE_LIFESPAN,
                ),
            )
        }
        curse.targetGraphic?.let { target.graphic(it, delay = 30) }
        playEffectSounds(attacker, target, curse)
        when (curse) {
            AncientCurse.SAP_WARRIOR ->
                if (sap(attacker, curse, target, Skills.ATTACK to NpcSkills.ATTACK, Skills.STRENGTH to NpcSkills.STRENGTH, Skills.DEFENCE to NpcSkills.DEFENCE)) {
                    curseMessages(attacker, target, "Attack, Strength and Defence")
                } else {
                    curseNoEffectMessage(attacker, target)
                }
            AncientCurse.SAP_RANGER ->
                if (sap(attacker, curse, target, Skills.RANGED to NpcSkills.RANGED, Skills.DEFENCE to NpcSkills.DEFENCE)) {
                    curseMessages(attacker, target, "Ranged and Defence")
                } else {
                    curseNoEffectMessage(attacker, target)
                }
            AncientCurse.SAP_MAGE ->
                if (sap(attacker, curse, target, Skills.MAGIC to NpcSkills.MAGIC, Skills.DEFENCE to NpcSkills.DEFENCE)) {
                    curseMessages(attacker, target, "Magic and Defence")
                } else {
                    curseNoEffectMessage(attacker, target)
                }
            AncientCurse.SAP_SPIRIT ->
                if (target is Player) {
                    val energy = AttackTab.getEnergy(target)
                    if (energy > 0) {
                        AttackTab.setEnergy(target, (energy - 10).coerceIn(0, 100))
                        curseMessages(attacker, target, "special attack energy")
                    } else {
                        // Owner 2026-10-09 (the proc said nothing at all): both are told there was nothing to drain; the opponent gets
                        // the same line as every other curse without effect.
                        attacker.message("Your opponent has no special attack energy left.")
                        target.message("Your opponent's curse has no effect.")
                    }
                }
            AncientCurse.LEECH_ATTACK -> leech(attacker, curse, target, Skills.ATTACK, NpcSkills.ATTACK).let { raised -> if (raised) leechMessages(attacker, target, "Attack") else leechMaxMessages(attacker, target) }
            AncientCurse.LEECH_RANGED -> leech(attacker, curse, target, Skills.RANGED, NpcSkills.RANGED).let { raised -> if (raised) leechMessages(attacker, target, "Ranged") else leechMaxMessages(attacker, target) }
            AncientCurse.LEECH_MAGIC -> leech(attacker, curse, target, Skills.MAGIC, NpcSkills.MAGIC).let { raised -> if (raised) leechMessages(attacker, target, "Magic") else leechMaxMessages(attacker, target) }
            AncientCurse.LEECH_DEFENCE -> leech(attacker, curse, target, Skills.DEFENCE, NpcSkills.DEFENCE).let { raised -> if (raised) leechMessages(attacker, target, "Defence") else leechMaxMessages(attacker, target) }
            AncientCurse.LEECH_STRENGTH -> leech(attacker, curse, target, Skills.STRENGTH, NpcSkills.STRENGTH).let { raised -> if (raised) leechMessages(attacker, target, "Strength") else leechMaxMessages(attacker, target) }
            AncientCurse.LEECH_ENERGY ->
                if (target is Player) {
                    if (target.runEnergy <= 0.0) {
                        curseNoEffectMessage(attacker, target)
                    } else {
                        attacker.runEnergy = if (attacker.runEnergy > 90.0) 100.0 else attacker.runEnergy + 10.0
                        target.runEnergy = if (target.runEnergy > 10.0) target.runEnergy - 10.0 else 0.0
                        leechMessages(attacker, target, "run energy")
                    }
                }
            AncientCurse.LEECH_SPECIAL_ATTACK ->
                if (target is Player) {
                    if (AttackTab.getEnergy(target) <= 0) {
                        curseNoEffectMessage(attacker, target)
                    } else {
                        AttackTab.setEnergy(target, (AttackTab.getEnergy(target) - LEECH_SPECIAL_PCT).coerceAtLeast(0))
                        AttackTab.setEnergy(attacker, (AttackTab.getEnergy(attacker) + LEECH_SPECIAL_PCT).coerceAtMost(100))
                        leechMessages(attacker, target, "special attack energy")
                    }
                }
            else -> {}
        }
    }

    // Owner 2026-09-23 ("its also not showing chatbox messages"): these were FILTERED game messages, which the chatbox hides
    // whenever its game filter is on; the curse lines are ordinary game messages.
    private fun curseMessages(
        attacker: Player,
        target: Pawn,
        what: String,
    ) {
        attacker.message("Your curse drains $what from the enemy.")
        if (target is Player) target.message("Your $what has been drained by an enemy curse.")
    }

    private fun leechMessages(
        attacker: Player,
        target: Pawn,
        what: String,
    ) {
        attacker.message("Your curse drains $what from the enemy, boosting your $what.")
        if (target is Player) target.message("Your $what has been leeched by an enemy curse.")
    }

    /** Novite's line when a Leech proc finds the caster's stat already at its maximum (owner 2026-10-09, answer A). */
    private fun leechMaxMessages(
        attacker: Player,
        target: Pawn,
    ) {
        attacker.message("Your opponent has been weakened so much that your leech curse has no effect.")
        if (target is Player) target.message("Your opponent's curse has no effect.")
    }

    private fun curseNoEffectMessage(
        attacker: Player,
        target: Pawn,
    ) {
        attacker.message("Your opponent has been weakened so much that your curse has no effect.")
        if (target is Player) target.message("Your opponent's curse has no effect.")
    }

    // ---- Wrath / Deflect -------------------------------------------------------------------

    /** Wrath's death-explosion graphic (centre, PROVEN from Novite `Player.sendDeath`). */
    private const val WRATH_CENTRE_GFX = 2259
    const val WRATH_RING_GFX = 2260

    /** Exact Novite `World.sendProjectile` values for Wrath's expanding ring. */
    private const val WRATH_PROJECTILE_START_HEIGHT = 41
    private const val WRATH_PROJECTILE_DIAGONAL_START_HEIGHT = 24
    private const val WRATH_PROJECTILE_END_HEIGHT = 0
    private const val WRATH_PROJECTILE_DELAY = 35
    private const val WRATH_PROJECTILE_LIFESPAN = 41
    private const val WRATH_PROJECTILE_ANGLE = 30

    private val WRATH_OUTER_OFFSETS =
        listOf(
            2 to 2,
            2 to 0,
            2 to -2,
            -2 to 2,
            -2 to 0,
            -2 to -2,
            0 to 2,
            0 to -2,
        )

    private val WRATH_INNER_OFFSETS =
        listOf(
            1 to 1,
            1 to -1,
            -1 to 1,
            -1 to -1,
        )

    /**
     * Wrath: on the WEARER's own death, up to 300% of the Prayer level in a 5x5 area - called from
     * the curse plugin's `on_player_death_start` (before the death animation, Void PlayerDeath), before respawn and curses are cleared. Only pawns that could legally
     * be hit are struck: NPCs always, players only where the two could fight (Wilderness rules).
     * The 300% multiplier and centre graphic 2259 are PROVEN from Novite `Player.sendDeath`
     * (`Utils.getRandom(skills.getLevelForXp(Skills.PRAYER) * 3)`); this file previously used 2.5,
     * which was a bug carried over from documentation rather than this source.
     */
    /** Exposed for deterministic testing of the sourced 300% multiplier without mocking world dispatch. */
    internal fun wrathMaxDamage(player: Player): Int = player.skills.getMaxLevel(Skills.PRAYER) * 3 / 10

    /**
     * What a Wrath death explosion looks like: [launch] runs on the death tick, [blast] one world tick later with the hit.
     * N486 (owner 2026-10-31): Ruinous Powers Wrath shows OSRS's white clouds ([RuinousPowers.WRATH_VISUALS]); the curse Wrath keeps
     * the 667 purple blast ([CURSE_WRATH_VISUALS]).
     */
    interface WrathVisuals {
        fun launch(player: Pawn, origin: Tile)

        fun blast(player: Pawn, origin: Tile)
    }

    val CURSE_WRATH_VISUALS =
        object : WrathVisuals {
            override fun launch(player: Pawn, origin: Tile) {
                // Novite sends the outer ring as eight map projectiles immediately on death. The first
                // diagonal uses start height 24; the remaining seven use 41.
                WRATH_OUTER_OFFSETS.forEachIndexed { index, (dx, dz) ->
                    val destination = origin.transform(dx, dz)
                    val startHeight = if (index == 0) WRATH_PROJECTILE_DIAGONAL_START_HEIGHT else WRATH_PROJECTILE_START_HEIGHT
                    player.world.spawn(
                        player.createProjectile(
                            destination,
                            WRATH_RING_GFX,
                            startHeight,
                            WRATH_PROJECTILE_END_HEIGHT,
                            WRATH_PROJECTILE_ANGLE,
                            0,
                            WRATH_PROJECTILE_DELAY,
                            WRATH_PROJECTILE_LIFESPAN,
                        ),
                    )
                }
            }

            override fun blast(player: Pawn, origin: Tile) {
                player.graphic(WRATH_CENTRE_GFX)
                (WRATH_OUTER_OFFSETS + WRATH_INNER_OFFSETS).forEach { (dx, dz) ->
                    player.world.spawn(TileGraphic(origin.transform(dx, dz), id = WRATH_RING_GFX, height = 0))
                }
            }
        }

    fun wrathExplosion(
        player: Player,
        maxDamage: Int = wrathMaxDamage(player),
        visuals: WrathVisuals = CURSE_WRATH_VISUALS,
    ) {
        val damage = maxDamage
        if (damage <= 0) return
        val world = player.world
        val origin = Tile(player.tile)
        visuals.launch(player, origin)

        // Novite schedules the actual blast one world tick later. This timing matters: the centre
        // graphic, hit and twelve impact tiles are all part of the delayed explosion, not the
        // initial projectile launch.
        // Owner 2026-09-18: Wrath left no hit on players. The blast ran on the dying player's own queue, which the
        // death routine clears, and each target was checked against a player who was already dead. Like Novite's
        // WorldTask it now runs on the world queue, and eligibility is decided from the death tile: in multi-combat
        // every attackable pawn within two tiles, in single-combat only the killer (Novite `Player.sendDeath`).
        val multi = origin.isMulti(world)
        val killer = player.attr[gg.rsmod.game.model.attr.KILLER_ATTR]?.get() as? Player
        world.queue {
            wait(1)
            visuals.blast(player, origin)

            if (multi) {
                world.npcs.forEach {
                    // N24 round 3: the one silent area-victim check (SpecialAttackSupport.canSplash) - the option of the definition the
                    // player sees (an awake strykewyrm's transmog), lifepoints, the Slayer gate (Darkan Strykewyrm.kt:114-124 zeroes every hit
                    // of a player below the level), Deadman guards and the can_attack hooks (Novite Player.sendDeath: controller canHit(npc)).
                    if (gg.rsmod.plugins.content.combat.Combat.bodyWithin(origin, it, 2) &&
                        gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.canSplash(player, it)
                    ) {
                        it.hit(damage = world.random(damage), source = player)
                    }
                }
                world.players.forEach {
                    if (it != player && !it.isDead() && it.isOnline &&
                        it.tile.isWithinRadius(origin, 2) &&
                        gg.rsmod.plugins.content.mechanics.pvp.AreaState.canDeathEffectHit(player, it)
                    ) {
                        it.hit(damage = world.random(damage), source = player)
                    }
                }
            } else if (killer != null && killer != player && !killer.isDead() && killer.isOnline && killer.tile.isWithinRadius(origin, 2) &&
                gg.rsmod.plugins.content.mechanics.pvp.AreaState.canDeathEffectHit(player, killer)
            ) {
                killer.hit(damage = world.random(damage), source = player)
            }
        }
    }

    /** Melee/Ranged/Magic only - Deflect Summoning keeps its block-only behaviour. */
    private val DEFLECT_STYLE =
        mapOf(
            CombatClass.MELEE to AncientCurse.DEFLECT_MELEE,
            CombatClass.RANGED to AncientCurse.DEFLECT_MISSILES,
            CombatClass.MAGIC to AncientCurse.DEFLECT_MAGIC,
        )

    fun deflects(target: Pawn, style: CombatClass): Boolean =
        target is Player && DEFLECT_STYLE[style]?.let { isCurseActive(target, it) } == true

    /** Called with the roll BEFORE protection. NPC protection must not discard that roll. */
    fun deflectDamageTaken(attacker: Pawn, target: Pawn, style: CombatClass, damage: Int): Int =
        if (!deflects(target, style)) damage else if (attacker is Player) damage * 6 / 10 else 0

    /** Reflect 10% on a successful roll. Raw reflected damage cannot trigger another Deflect. */
    fun onIncomingHit(
        attacker: Pawn,
        target: Pawn,
        style: CombatClass,
        damage: Int,
    ) {
        if (target !is Player || damage <= 0) return
        val curse = DEFLECT_STYLE[style] ?: return
        if (!isCurseActive(target, curse)) return
        // Owner balance decision (2026-09-18): at most a 15 % chance to reflect, and at most one reflected hit per
        // attack - multi-hit attacks (claws, double hits, multi-target spells) landing on the same tick reflect once.
        val reflected = (damage * 0.10).toInt()
        // Novite Player.java:1267-1297 reflects whenever the 10% is above zero. The old `< 10` was
        // written for x10 life points and, after the 1:1 migration, blocked every hit under 100.
        if (reflected <= 0) return
        // A multi-hit special gets one roll across all of its delayed hits. Other hits use one
        // roll per attacker per cycle. Record failed rolls too, or later hits get extra chances.
        val cycle = target.world.currentCycle
        val rolls = target.attr[DEFLECT_ROLLS_ATTR] ?: DeflectRolls().also { target.attr[DEFLECT_ROLLS_ATTR] = it }
        // Entity indexes are unique within their player/NPC pools for this cycle. Store only an
        // integer so the defender's attribute cannot retain a logged-out attacker.
        val attackerKey = attacker.index + if (attacker is Player) 32768 else 0
        val history = rolls.attackers.getOrPut(attackerKey) { DeflectRollHistory() }
        val attackToken = deflectAttackTokenContext.get()
        if (attackToken == null) {
            if (history.regularCycle == cycle) return
            history.regularCycle = cycle
        } else {
            history.specialTokens.entries.removeIf { cycle - it.value > 32 }
            if (history.specialTokens.putIfAbsent(attackToken, cycle) != null) return
        }
        if (!target.world.percentChance(DEFLECT_REFLECT_CHANCE_PCT)) return
        curse.reflectAnimation?.let { target.animate(it) }
        curse.reflectGraphic?.let { target.graphic(it) }
        // The reflected-damage splat, as recoil and vengeance use (Void Weapon.mark: "deflect" -> HitSplat.Mark.Reflected); it was a
        // plain hit splat (combat run 2026-09-29).
        val reflectedHit = attacker.hit(damage = reflected, type = gg.rsmod.plugins.api.HitType.REFLECTED)
        // Kill credit like Ring of recoil and Vengeance: a player killed by reflected damage alone was a death without a killer
        // (no PvP death, no loot key for the defender) - combat run 2026-09-29.
        attacker.damageMap.add(target, reflected)
        gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.recordHit(attacker, target, reflectedHit)
    }

    const val DEFLECT_REFLECT_CHANCE_PCT = 15.0
    val DEFLECT_ATTACK_TOKEN_ATTR = AttributeKey<Long>()
    private val deflectAttackTokenContext = ThreadLocal<Long?>()

    internal fun <T> withDeflectAttackToken(token: Long?, action: () -> T): T {
        val previous = deflectAttackTokenContext.get()
        if (token == null) deflectAttackTokenContext.remove() else deflectAttackTokenContext.set(token)
        try {
            return action()
        } finally {
            if (previous == null) deflectAttackTokenContext.remove() else deflectAttackTokenContext.set(previous)
        }
    }

    private class DeflectRollHistory(var regularCycle: Int = Int.MIN_VALUE, val specialTokens: MutableMap<Long, Int> = mutableMapOf())
    private class DeflectRolls(val attackers: MutableMap<Int, DeflectRollHistory> = mutableMapOf())
    private val DEFLECT_ROLLS_ATTR = AttributeKey<DeflectRolls>()
}
