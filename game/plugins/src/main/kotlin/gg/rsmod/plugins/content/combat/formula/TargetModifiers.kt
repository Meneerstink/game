package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import kotlin.math.floor

/**
 * Shared target-condition-gated equipment damage/accuracy multiplier (P9, 2026-09-02
 * autonomous run - see `RSPS_DECISIONS.md` for the master-plan section 32 "Target-specific
 * effects" this implements, and for the full audit of which items are cache-present vs.
 * blocked). Previously this exact logic (Salve amulet + black mask) was duplicated
 * byte-for-byte across `MeleeCombatFormula`/`RangedCombatFormula`/`MagicCombatFormula`, each
 * with the same `// TODO: this should only apply when target is slayer task?` marking a real,
 * live bug: both bonuses applied unconditionally to every target, not just undead (Salve) or
 * the player's actual current Slayer task (black mask/Slayer helmet). Centralising it here
 * fixes the bug once instead of three times and gives every future target-gated item
 * (dragonbane, demonbane, wilderness/revenant weapons - all currently blocked, see below) one
 * place to be added.
 */
object TargetModifiers {
    private val BLACK_MASKS =
        intArrayOf(
            Items.BLACK_MASK,
            Items.BLACK_MASK_1,
            Items.BLACK_MASK_2,
            Items.BLACK_MASK_3,
            Items.BLACK_MASK_4,
            Items.BLACK_MASK_5,
            Items.BLACK_MASK_6,
            Items.BLACK_MASK_7,
            Items.BLACK_MASK_8,
            Items.BLACK_MASK_9,
            Items.BLACK_MASK_10,
        )

    /**
     * Slayer helmet family - real, cache-present items (`Items.kt`) that were previously
     * wired into nothing at all (grep-confirmed zero prior references anywhere in the combat
     * formulas). Slayer helmets confer the exact same task-gated bonus as the black mask they
     *'re built from in real OSRS, so they're added to the same check here rather than given a
     * separate, parallel code path.
     */
    /** PROJECT48 DMM-ITEMS: the imported OSRS Slayer helmet (i) and Salve amulet (i)/(ei) (ids from the p48-items import). */
    private const val SLAYER_HELMET_I = 25484
    private const val SALVE_I = 25485
    private const val SALVE_EI = 25486

    private val SLAYER_HELMETS =
        intArrayOf(
            Items.SLAYER_HELMET,
            Items.SLAYER_HELMET_E,
            Items.SLAYER_HELMET_CHARGED,
            Items.FULL_SLAYER_HELMET,
            Items.FULL_SLAYER_HELMET_E,
            Items.FULL_SLAYER_HELMET_CHARGED,
            SLAYER_HELMET_I,
        )

    /**
     * OSRS-audit 2026-09-17b: `Items.SLAYER_HELMET_E`/`SLAYER_HELMET_CHARGED` (14636/14637) and every
     * `FULL_SLAYER_HELMET*` variant (15492/15496/15497) are the imbued Slayer helmet lineage, not the
     * plain melee-only helmet - OSRS Wiki "Slayer helmet (i)" raw wikitext: amagic +3/arange +3/dmagic
     * +10 (all confirmed matching `items.yml` for these 5 ids after this round's fix; plain
     * `Items.SLAYER_HELMET` correctly keeps the unimbued -6/-2/-1 values) and "an extra 15% boost to
     * Ranged accuracy and Ranged damage, and a 15% boost to Magic accuracy and Magic damage, against
     * monsters assigned as the player's Slayer task" (Full slayer helmet is always this imbued tier -
     * OSRS Wiki "Full slayer helmet": made from a Slayer helmet (i), so no unimbued Full helmet exists).
     * Previously every combat formula's own comment incorrectly stated "no imbued helm exists in this
     * cache" and skipped the boost entirely for ranged/magic; the melee 7/6 boost already applied
     * correctly via the generic [SLAYER_HELMETS] list above, which is unaffected by this fix.
     */
    private val IMBUED_SLAYER_HELMETS =
        intArrayOf(
            Items.SLAYER_HELMET_E,
            Items.SLAYER_HELMET_CHARGED,
            Items.FULL_SLAYER_HELMET,
            Items.FULL_SLAYER_HELMET_E,
            Items.FULL_SLAYER_HELMET_CHARGED,
            SLAYER_HELMET_I,
        )

    const val IMBUED_SLAYER_HELMET_BOOST = 1.15

    private fun headName(player: Player): String = player.getEquipment(EquipmentType.HEAD)?.getDef(player.world.definitions)?.name?.lowercase().orEmpty()
    private fun slayerHelmetByName(player: Player): Boolean = headName(player).contains("slayer helmet")
    private fun imbuedSlayerHeadByName(player: Player): Boolean {
        val name = headName(player)
        return name.contains("(i)") && (name.contains("slayer helmet") || name.startsWith("black mask"))
    }

    /** True while [player] wears an imbued Slayer helmet AND [target] matches their current Slayer task. */
    fun hasImbuedSlayerHelmetTaskBoost(player: Player, target: Pawn): Boolean =
        isCurrentSlayerTask(player, target) && (player.hasEquipped(EquipmentType.HEAD, *IMBUED_SLAYER_HELMETS) || imbuedSlayerHeadByName(player))

    /**
     * PROJECT48 DMM-ITEMS (OSRS Wiki Salve amulet(i)/(ei), Slayer helmet (i)): the imbued bonus of Ranged and Magic. Salve (i) = 16.67% ranged and
     * 15% magic against undead, Salve (ei) = 20% for both; they do not stack with the on-task Slayer helmet (i) bonus (15%).
     */
    fun imbuedBoost(
        player: Player,
        target: Pawn,
        magic: Boolean,
    ): Double =
        when {
            isUndead(target) && player.hasEquipped(EquipmentType.AMULET, SALVE_EI) -> 1.2
            isUndead(target) && player.hasEquipped(EquipmentType.AMULET, SALVE_I) -> if (magic) 1.15 else 7.0 / 6.0
            hasImbuedSlayerHelmetTaskBoost(player, target) -> IMBUED_SLAYER_HELMET_BOOST
            else -> 1.0
        }

    /**
     * OSRS undead attribute (Salve amulet, Crumble Undead, Ruby bolts (e) immunity). Most of our npcs have no combat script
     * with a species block, so besides the UNDEAD species the npc name is matched against the OSRS Wiki list
     * 'Undead (attribute)' (22-11 SALVE-ONDOOD; names with the wiki qualifier stripped). The wiki explicitly excludes wights
     * (Barrows brothers), ghouls, ghasts, skeletal wyverns, vampyres and spiritual creatures - none of those names are listed.
     */
    fun isUndead(target: Pawn): Boolean =
        target is Npc && (target.isSpecies(NpcSpecies.UNDEAD) || target.def.name.lowercase().trim() in OSRS_UNDEAD_NAMES)

    private val OSRS_UNDEAD_NAMES =
        setOf(
        "aberrant spectre", "abhorrent spectre", "ankou", "armoured zombie", "arrav", "asyn shade", "asyn shadow", "banshee", "calvar'ion",
        "corpse", "crawling hand", "crushing hand", "dark ankou", "deviant spectre", "fiyr shade", "forgotten soul", "ghost",
        "giant skeleton", "greater skeleton hellhound", "haze", "headless beast", "loar shade", "monkey zombie", "nazastarool",
        "pestilent bloat", "phrin shade", "repugnant spectre", "revenant cyclops", "revenant dark beast", "revenant demon",
        "revenant dragon", "revenant goblin", "revenant hellhound", "revenant hobgoblin", "revenant imp", "revenant knight",
        "revenant maledictus", "revenant ork", "revenant pyrefiend", "riyl shade", "riyl shadow", "screaming banshee",
        "screaming twisted banshee", "shade", "skeletal mystic", "skeleton", "skeleton brute", "skeleton champion", "skeleton fremennik",
        "skeleton heavy", "skeleton hellhound", "skeleton hero", "skeleton mage", "skeleton thug", "skeleton warlord", "skogre",
        "slash bash", "sorebones", "summoned zombie", "tarn", "the draugen", "tormented soul", "tortured soul", "trapped soul",
        "tree spirit", "treus dayth", "twisted banshee", "ulfric", "undead binder", "undead chicken", "undead cow", "undead druid",
        "undead lumberjack", "undead one", "urium shade", "vet'ion", "vorkath", "zogre", "zombie", "zombie pirate", "zombie rat",
        "zombie swab", "zombified spawn", "loar shadow", "phrin shadow", "fiyr shadow", "urium shadow",
        )

    /**
     * True only while [target] is an [Npc] whose [gg.rsmod.game.model.combat.NpcCombatDef.slayerAssignment]
     * matches [player]'s own current Slayer task ([getSlayerAssignment]) - the real condition
     * the black mask/Slayer helmet bonus requires, and the exact thing the pre-existing
     * `// TODO` comment flagged as missing.
     */
    fun isCurrentSlayerTask(
        player: Player,
        target: Pawn,
    ): Boolean {
        // The POH combat dummy "functions as any slayer task" (OSRS Wiki "Ornate undead combat dummy").
        if (gg.rsmod.plugins.content.areas.poh.PlayerHouse.isCombatDummy(target)) return true
        if (player.attr[gg.rsmod.plugins.content.skills.slayer.Krystilia.TASK] == true) {
            return target is Npc && gg.rsmod.plugins.content.skills.slayer.Krystilia.matches(player, target)
        }
        return target is Npc && gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.matches(player, target)
    }

    /**
     * Salve amulet ((e)) vs. undead, black mask/Slayer helmet vs. the player's current Slayer
     * task. `Items.SALVE_AMULET_I`/`SALVE_AMULET_EI` (real, later OSRS content - Salve (i)/(ei)
     * apply to ranged/magic as well as melee, per the master plan's section 32) have no item
     * ids anywhere in this cache (grep-confirmed against `Items.kt`) and are therefore not
     * implemented - documented, not guessed, matching this project's standing rule.
     */
    fun equipmentMultiplier(
        player: Player,
        target: Pawn,
    ): Double =
        when {
            isUndead(target) && player.hasEquipped(EquipmentType.AMULET, Items.SALVE_AMULET, SALVE_I) -> 7.0 / 6.0
            isUndead(target) && player.hasEquipped(EquipmentType.AMULET, Items.SALVE_AMULET_E, SALVE_EI) -> 1.2
            isCurrentSlayerTask(player, target) &&
                (player.hasEquipped(EquipmentType.HEAD, *BLACK_MASKS, *SLAYER_HELMETS) || slayerHelmetByName(player) || imbuedSlayerHeadByName(player)) -> 7.0 / 6.0
            else -> 1.0
        }

    /**
     * S3, 2026-09-03: Twisted bow (`Items.TWISTED_BOW`, local id 22326 - see
     * `RSPS_IMPORT_MANIFEST.yml`) target-Magic-scaled accuracy/damage passive.
     *
     * SOURCE: OSRS Wiki "Twisted bow" page, Passive effect section, quoting a real Jagex
     * developer statement (Mod Kieren) as its primary reference:
     * `Acc modifier: 140 + (3*Magic - 10)/100 - ((3*Magic/10 - 100)^2)/100, capped at 140`
     * `Dmg modifier: 250 + (3*Magic - 14)/100 - ((3*Magic/10 - 140)^2)/100, capped at 250`
     * (both additionally floored at 0, per the wiki's own stated domain `Accuracy in [0, 140]`,
     * `Damage in [0, 250]`). Cross-checked independently against two of the wiki's own worked
     * table entries, both matching this formula to the hundredths place: Magic 99 -> accuracy
     * 93.45% (140 + 2.87 - 49.42 = 93.45); Magic 350 -> damage 248.11% inside Chambers of Xeric
     * (250 + 10.36 - 12.25 = 248.11). `Magic` is "the target's Magic level or Magic accuracy,
     * whichever is higher"; the level/accuracy input itself is capped at 250 outside Chambers of
     * Xeric and 350 inside it. This server has no Chambers of Xeric content (grep-confirmed no
     * "Chambers of Xeric"/"CoX"/"Olm" location anywhere in the plugins module), so only the
     * flat 250 cap applies here - the 350-inside-raids branch is source-real but genuinely out
     * of scope for this codebase rather than omitted by guesswork.
     *
     * UNSOURCED, DOCUMENTED ENGINEERING DECISION: no source (wiki page, developer tweet, or
     * talk-page discussion) states whether the percentage is floored to a whole number before
     * being applied. The wiki's own illustrative table reports fractional percentages (93.45%,
     * 248.11%) rather than integers, which is why this implementation applies the *continuous*
     * fraction (`percent / 100.0`) as a `Double` multiplier - exactly like every other
     * `TargetModifiers` multiplier (Salve's `7.0 / 6.0`, the black mask's `7.0 / 6.0`) - and
     * relies on the same downstream integer truncation `RangedCombatFormula` already applies to
     * every other multiplier (`floor(hit)` after the damage-stage multiply, `.toInt()` on the
     * attack roll), rather than introducing a second, bow-specific rounding rule.
     */
    private const val TWISTED_BOW_ACCURACY_CAP_PERCENT = 140.0
    private const val TWISTED_BOW_DAMAGE_CAP_PERCENT = 250.0

    // Outside Chambers of Xeric; CoX monsters (CoxRooms.owner) use the 350 cap below (the source note above predates CoX).
    private const val TWISTED_BOW_MAGIC_INPUT_CAP = 250
    private const val TWISTED_BOW_MAGIC_INPUT_CAP_COX = 350

    fun isWieldingTwistedBow(player: Player): Boolean =
        player.hasEquipped(EquipmentType.WEAPON, Items.TWISTED_BOW) || gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.TWISTED_BOW.matches(player.equipment[EquipmentType.WEAPON.id]?.id)

    /**
     * The target Magic value the Twisted bow's passive scales against: the higher of the
     * target's current (boosted) Magic level and their Magic attack bonus, per the sourced
     * "whichever is higher" rule above, capped at [TWISTED_BOW_MAGIC_INPUT_CAP].
     */
    private fun twistedBowMagicInput(target: Pawn): Int {
        val magicLevel =
            when (target) {
                is Player -> target.skills.getCurrentLevel(Skills.MAGIC)
                is Npc -> target.stats.getCurrentLevel(NpcSkills.MAGIC)
                else -> 0
            }
        val magicAccuracyBonus = target.getBonus(BonusSlot.ATTACK_MAGIC)
        // HERCONTROLE-COX (04-12): Chambers of Xeric now exists - its monsters (Wiki: 'Xerician') use the 350 cap.
        val cap = if (target is Npc && gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms.owner.containsKey(target))
            TWISTED_BOW_MAGIC_INPUT_CAP_COX else TWISTED_BOW_MAGIC_INPUT_CAP
        return maxOf(magicLevel, magicAccuracyBonus).coerceAtMost(cap)
    }

    /**
     * RAIDTIJD-OSRS/06: the bow's accuracy factor alone (1.0 without a Twisted bow). The P2 Wardens apply it a second time
     * (Weird Gloop OSRS DPS Calc: 'Game update on 2023-06-21 caused this bonus to be applied twice at P2 Wardens').
     */
    fun twistedBowAccuracyFactor(player: Player, target: Pawn): Double =
        if (isWieldingTwistedBow(player)) twistedBowAccuracyPercent(twistedBowMagicInput(target)) / 100.0 else 1.0

    /** The sourced accuracy-modifier formula, as a raw percentage capped to `[0, 140]`. */
    private fun twistedBowAccuracyPercent(magic: Int): Double {
        val scaledMagic = 3.0 * magic / 10.0
        val squaredTerm = (scaledMagic - 100.0) * (scaledMagic - 100.0)
        val raw = TWISTED_BOW_ACCURACY_CAP_PERCENT + (3.0 * magic - 10.0) / 100.0 - squaredTerm / 100.0
        return raw.coerceIn(0.0, TWISTED_BOW_ACCURACY_CAP_PERCENT)
    }

    /** The sourced damage-modifier formula, as a raw percentage capped to `[0, 250]`. */
    private fun twistedBowDamagePercent(magic: Int): Double {
        val scaledMagic = 3.0 * magic / 10.0
        val squaredTerm = (scaledMagic - 140.0) * (scaledMagic - 140.0)
        val raw = TWISTED_BOW_DAMAGE_CAP_PERCENT + (3.0 * magic - 14.0) / 100.0 - squaredTerm / 100.0
        return raw.coerceIn(0.0, TWISTED_BOW_DAMAGE_CAP_PERCENT)
    }

    /**
     * Composes the generic [equipmentMultiplier] (Salve/black mask) with the Twisted bow's
     * accuracy passive, applied only while [player] has the Twisted bow equipped as their
     * weapon - `1.0` (no effect) otherwise, and never applied at all for any other bow. This is
     * the ONLY function `RangedCombatFormula`'s accuracy/attack-roll stage should call; it must
     * not also call [equipmentMultiplier] directly, or Salve/black mask would apply twice.
     */
    /**
     * OSRS-exact audit 2026-09-13: the plain Salve amulet, Salve amulet (e), black mask and Slayer helmet are
     * melee-only ("Maximum ranged hit": ranged needs the imbued (i)/(ei) versions, 1.15 / 7/6 / 1.2). Salve (i)/(ei)
     * have no item ids anywhere in this cache and stay unimplemented; the imbued Slayer helmet DOES exist in this
     * cache (see [IMBUED_SLAYER_HELMETS], fixed 2026-09-17b) and gets its 1.15 task-gated boost below.
     */
    fun rangedAccuracyMultiplier(
        player: Player,
        target: Pawn,
    ): Double {
        var multiplier = 1.0
        if (isWieldingTwistedBow(player)) {
            multiplier *= twistedBowAccuracyPercent(twistedBowMagicInput(target)) / 100.0
        }
        if (isDragonbaneRanged(player, target)) {
            multiplier *= DHCB_ACCURACY
        }
        multiplier *= imbuedBoost(player, target, magic = false)
        return multiplier
    }

    /**
     * OSRS-IMPORT dragonbane passives (OSRS Wiki item pages + "Draconic (attribute)", 2026-09-14):
     * - Dragon hunter crossbow: "30% increase in ranged accuracy and 25% increase in damage" against draconic targets;
     *   it "stacks additively with the Slayer helm (i)" (no imbued helm exists in this cache) and multiplicatively with
     *   Void and salve amulets - applied in the ranged target-specific gear bonus stage ("Damage per second/Ranged").
     * - Dragon hunter lance: "20% increased accuracy and damage", "stacks multiplicatively" with Void and the Slayer
     *   helm - applied as its own floored step after the melee target-specific gear bonus ("Damage per second/Melee").
     * Floor order: the wiki's own DPS calculator (weirdgloop/osrs-dps-calc `src/lib/PlayerVsNPCCalc.ts`, read 2026-09-14)
     * applies the lance as a separate truncated factor [6, 5] on the attack roll and max hit, and the crossbow as
     * `Math.trunc(attackRoll * 13 / 10)` and `Math.trunc(maxHit * 5 / 4)`. The crossbow shares this ranged stage only with
     * the Twisted bow, which can never be wielded at the same time, so one floor here is identical.
     */
    /**
     * Demonbane melee weapons present in this cache. OSRS Wiki "Silverlight": "the player's maximum hit and accuracy are
     * increased by 60%"; "Darklight": "a 60% increase in accuracy and damage" against demonic monsters (2026-09-14). The
     * wiki DPS calculator applies it as `trackAddFactor(x, demonbaneFactor(60))` = x + trunc(x × 60 / 100), after the
     * Salve / black mask step and before the Dragon hunter lance. No monster here has a modified demonbane effectiveness
     * (e.g. Duke Sucellus 70 %), so the calculator's default 100 % applies.
     */
    const val SILVERLIGHT_DEMONBANE_PERCENT = 60

    /**
     * OSRS import run 2026-09-17: the calculator applies Arclight/Emberlight (70), Silverlight/Darklight (60, also the inactive Arclight,
     * which "functions identically to Darklight") and Bone/Burning claws (5) at this same trackAddFactor step - one weapon at a time,
     * so a single percentage is exact. Rules and sources in [gg.rsmod.plugins.content.items.osrs.Demonbane].
     */
    fun meleeDemonbanePercent(player: Player, target: Pawn): Int = gg.rsmod.plugins.content.items.osrs.Demonbane.meleePercent(player, target)

    /** `trackAddFactor`: value + trunc(value × percent / 100), truncated. */
    fun addPercent(value: Double, percent: Int): Double = floor(value + floor(value * percent / 100.0))

    const val DHCB_ACCURACY = 1.30
    const val DHCB_DAMAGE = 1.25
    const val LANCE_ACCURACY = 1.20
    const val LANCE_DAMAGE = 1.20

    fun isDragonbaneRanged(player: Player, target: Pawn): Boolean =
        player.hasEquipped(EquipmentType.WEAPON, Items.DRAGON_HUNTER_CROSSBOW) && Draconic.isDraconic(target)

    fun isDragonbaneMelee(player: Player, target: Pawn): Boolean =
        player.hasEquipped(EquipmentType.WEAPON, Items.DRAGON_HUNTER_LANCE) && Draconic.isDraconic(target)

    /** Melee dragonbane accuracy step (Dragon hunter lance), 1.0 otherwise. */
    fun meleeDragonbaneAccuracy(player: Player, target: Pawn): Double = if (isDragonbaneMelee(player, target)) LANCE_ACCURACY else 1.0

    /** Melee dragonbane damage step (Dragon hunter lance), 1.0 otherwise. */
    fun meleeDragonbaneDamage(player: Player, target: Pawn): Double = if (isDragonbaneMelee(player, target)) LANCE_DAMAGE else 1.0

    /**
     * Composes the generic [equipmentMultiplier] (Salve/black mask) with the Twisted bow's
     * damage passive, applied only while [player] has the Twisted bow equipped as their weapon.
     * See [rangedAccuracyMultiplier] - the damage-stage counterpart, same double-application
     * caveat applies to `RangedCombatFormula`'s max-hit stage.
     */
    fun rangedDamageMultiplier(
        player: Player,
        target: Pawn,
    ): Double {
        var multiplier = 1.0
        if (isWieldingTwistedBow(player)) {
            multiplier *= twistedBowDamagePercent(twistedBowMagicInput(target)) / 100.0
        }
        // AUDIT-2612: "stacks additively with the Slayer helmet (i)" - 23/20 and 5/20 make 28/20, not 1.15 x 1.25 (damage only).
        if (isDragonbaneRanged(player, target)) {
            multiplier *= DHCB_DAMAGE
            if (imbuedBoost(player, target, magic = false) == IMBUED_SLAYER_HELMET_BOOST) return multiplier + (IMBUED_SLAYER_HELMET_BOOST - 1.0)
        }
        multiplier *= imbuedBoost(player, target, magic = false)
        return multiplier
    }
}
