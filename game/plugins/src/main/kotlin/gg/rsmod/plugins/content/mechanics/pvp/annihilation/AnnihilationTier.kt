package gg.rsmod.plugins.content.mechanics.pvp.annihilation

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.message

/**
 * XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29): the combat XP of a combat bracket - ONE table read by every experience gain (engine
 * hook [gg.rsmod.game.model.skill.XpRates], installed by `annihilation_tier.plugin.kts`), the Deadman tab and `::xprate`.
 *
 *   combat level | combat XP       skill level | skilling XP ([SkillingRate], by the level of THAT skill)
 *   3-50         | 10x             1-50        | 10x
 *   51-70        | 7x              51-70       | 7x
 *   71-90        | 5x              71-90       | 5x
 *   91-110       | 4x              91-99       | 4x
 *   111+         | 3x
 *
 * Drops are 2x for everybody ([DROP_RATE], "2x overal geen multipliers"), charms 3x ([CHARM_RATE]), clue scrolls 1x; the exact lines are in
 * [gg.rsmod.plugins.content.drops.DropTableFactory.lineRate]. These numbers are the owner's own: they replace the Armageddon table (10x-15x, 2x-4x).
 *
 * Unchanged since N92 / N100: "Prayer is counted as a combat skill for the purpose of these multipliers"; "ALL Combat skills (including
 * Hitpoints)"; Summoning (not in OSRS) and Slayer gain the skilling rate. Combat XP looks at the combat level only, also for Magic (High
 * Alchemy) and Prayer (owner 29-12 "Ja, zo laten").
 *
 * Who may attack whom is [gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.sameBracket]; this enum only holds the rates
 * (AnnihilationRatesTests checks that its levels equal the brackets).
 */
enum class AnnihilationTier(
    val levels: IntRange,
    val combatXp: Double,
) {
    TIER_3_50(3..50, 10.0),
    TIER_51_70(51..70, 7.0),
    TIER_71_90(71..90, 5.0),
    TIER_91_110(91..110, 4.0),
    TIER_111_PLUS(111..gg.rsmod.plugins.content.mechanics.pvp.AreaState.MAX_COMBAT_LEVEL, 3.0),
    ;

    /** "3-50" ... "111-126" (Character Summary / drop viewer text; the same labels as the bracket HUD). */
    val label: String get() = if (levels.last == Int.MAX_VALUE) "${levels.first}+" else "${levels.first}-${levels.last}"

    companion object {
        /** The highest tier the account ever reached (ordinal): the red rate line comes once per rise. */
        val REACHED = AttributeKey<Int>(persistenceKey = "annihilation_tier_reached")

        /** Owner 29-12: "2x overal geen multipliers" - every monster, boss, breach monster, Barrows chest and boss pet, in every bracket. */
        const val DROP_RATE = 2.0

        /** Owner 29-12: charms (Gold, Green, Crimson, Blue) 3x for everybody. */
        const val CHARM_RATE = 3.0

        fun forCombatLevel(level: Int): AnnihilationTier = values().lastOrNull { level >= it.levels.first } ?: TIER_3_50

        /** The player's tier: his combat level and nothing else (owner 29-12). */
        fun of(player: Player): AnnihilationTier = forCombatLevel(player.combatLevel)

        /**
         * Whether [skill] gains the combat rate: the combat skills incl. Prayer and Hitpoints. Summoning counts for the combat level
         * but gains the SKILLING rate (owner 2026-10-18, VRAGEN 33 = B; OSRS has no Summoning).
         */
        fun isCombatSkill(skill: Int): Boolean = skill != Skills.SUMMONING && Skills.isCombat(skill)

        /** The factor [player] gains [skill] experience at (the one rate; Player.addXp reads it through XpRates). */
        fun xpRate(
            player: Player,
            skill: Int,
        ): Double {
            val rate = if (isCombatSkill(skill)) of(player).combatXp else SkillingRate.forLevel(player.skills.getMaxLevel(skill)).xp
            val cap = AnnihilationConfig.INSTANCE_XP_CAP ?: return rate
            if (skill == Skills.SLAYER) return rate
            val instanced = runCatching { player.world.instanceAllocator.getMap(player.tile) != null }.getOrDefault(false)
            return if (instanced) minOf(rate, cap) else rate
        }

        /**
         * Login: records the tier the account is in without a message (an existing account had no rate change; a relog
         * never repeats the line). Call after the combat level is known.
         */
        fun recordAtLogin(player: Player) {
            val now = forCombatLevel(player.combatLevel).ordinal
            val reached = player.attr[REACHED]
            if (reached == null || now > reached) player.attr[REACHED] = now
        }

        /**
         * After a combat level-up: when the tier rose past the highest one reached, record it and send the red line once.
         * True when the line was sent.
         */
        fun announceIfRaised(player: Player): Boolean {
            val now = forCombatLevel(player.combatLevel)
            val reached = player.attr[REACHED]
            if (reached == null) {
                player.attr[REACHED] = now.ordinal
                return false
            }
            if (now.ordinal <= reached) return false
            player.attr[REACHED] = now.ordinal
            player.message(AnnihilationConfig.rateChangeMessage(now))
            return true
        }

        /** A skilling skill that went from [oldLevel] to [newLevel] past 50, 70 or 90: the red line with the skill's new rate. */
        fun announceSkillRate(player: Player, skill: Int, skillName: String, oldLevel: Int, newLevel: Int): Boolean {
            if (isCombatSkill(skill)) return false
            val now = SkillingRate.forLevel(newLevel)
            if (now.ordinal <= SkillingRate.forLevel(oldLevel).ordinal) return false
            player.message(AnnihilationConfig.skillRateChangeMessage(skillName, now))
            return true
        }

        fun format(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }
}

/** XP-DROPS-PER-BRACKET-2912: the XP rate of a skilling skill, by the player's level in that skill (owner "Zelfde stappen per skill"). */
enum class SkillingRate(val levels: IntRange, val xp: Double) {
    LEVEL_1_50(1..50, 10.0),
    LEVEL_51_70(51..70, 7.0),
    LEVEL_71_90(71..90, 5.0),
    LEVEL_91_99(91..99, 4.0),
    ;

    val label: String get() = "${levels.first}-${levels.last}"

    companion object {
        fun forLevel(level: Int): SkillingRate = values().lastOrNull { level >= it.levels.first } ?: LEVEL_1_50
    }
}

object AnnihilationConfig {
    /** OSRS caps every skill but Slayer at 3x in instanced areas; null = no cap (owner 29-12: "geen maximum op XP in instances"). */
    val INSTANCE_XP_CAP: Double? = null

    /** The red line at a new combat bracket (owner 10-17: red, once per change). */
    fun rateChangeMessage(tier: AnnihilationTier): String =
        "<col=ef1020>Your combat XP rate is now ${AnnihilationTier.format(tier.combatXp)}x.</col>"

    /** The same line when one skill passes level 50, 70 or 90. */
    fun skillRateChangeMessage(skillName: String, rate: SkillingRate): String =
        "<col=ef1020>Your $skillName XP rate is now ${AnnihilationTier.format(rate.xp)}x.</col>"
}
