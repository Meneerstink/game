package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player

/**
 * Deadman balance settings. Percentages used in combat rolls are expressed as whole percent.
 * Second round 2026-12-30, chosen per sigil by the owner (team/dossiers/SIGIL-NERF-3012); the notes per line are about the first round.
 */
object SigilBalance {
    class Matchup(val player: Int, val monster: Int) {
        fun against(opponent: Pawn): Int = if (opponent is Player) player else monster
    }

    // owner 2026-12-26: OSRS Armageddon curse 18 (12 in 3–50), cripple 15 (10 in 3–50), doubled with no run energy.
    val MENACING_DAMAGE = Matchup(2, 4)
    val RUTHLESS_DAMAGE = Matchup(2, 4)
    const val DOT_CHANCE = 0.10
    const val RUTHLESS_ENERGY_DRAIN = 5
    const val DOT_STEPS = 5
    const val DOT_STEP_TICKS = 2

    // owner 2026-12-26: OSRS Formidable Fighter +30 melee accuracy and 30% chance of +10 damage.
    val FORMIDABLE_DAMAGE = Matchup(2, 4)
    const val FORMIDABLE_CHANCE = 0.10
    const val FORMIDABLE_ACCURACY = 5

    // owner 2026-12-26: OSRS Pious Protection 35% less / 5% more.
    val PIOUS_REDUCTION = Matchup(3, 6)
    const val PIOUS_WRONG_PRAYER = 10
    // owner 2026-12-26: OSRS Rampart +100 and Fortification +50.
    const val RAMPART_DEFENCE = 20
    const val FORTIFICATION_DEFENCE = 10
    // owner 2026-12-26: OSRS Adroit +1% per missing HP without a cap.
    const val ADROIT_PER_HP = 1
    val ADROIT_CAP = Matchup(5, 10)
    // owner 2026-12-26: OSRS Barrows +40%.
    val BARROWS_ACCURACY = Matchup(3, 6)
    // owner 2026-12-26: OSRS Binding +75% and 15-second cooldown.
    const val BINDING_ACCURACY = 10
    const val BINDING_COOLDOWN_SECONDS = 60
    // owner 2026-12-26: OSRS Porcupine 4 damage (2 in the first two brackets).
    val PORCUPINE_DAMAGE = Matchup(1, 2)
    const val PORCUPINE_SECONDS = 10
    const val PORCUPINE_COOLDOWN_SECONDS = 60
    // owner 2026-12-26: OSRS Rampage +3% per stack.
    val RAMPAGE_PER_STACK = Matchup(1, 1)
    const val RAMPAGE_MAX = 3
    // owner 2026-12-26: OSRS Consistency +1 against all targets.
    const val CONSISTENCY_DAMAGE = 1
    const val CONSISTENCY_ONE_IN = 3
    // owner 2026-12-26: OSRS Lightbearer sigil 15 seconds (10 with the ring).
    const val LIGHTBEARER_SECONDS = 27
    // owner 2026-12-26: OSRS Titanium 60%, Resistance 25% (previously 25% and 15% here).
    const val TITANIUM_REDUCTION = 5
    const val RESISTANCE_REDUCTION = 2
    // owner 2026-12-26: OSRS Meticulousness +75%, Precision +50%, Deft Strikes +20% (previously +30%, +20%, +10% here).
    const val METICULOUSNESS_ACCURACY = 5
    const val PRECISION_ACCURACY = 4
    const val DEFT_STRIKES_ACCURACY = 3
    // owner 2026-12-26: OSRS Meticulous Mage +40 and 50%, Rigorous Ranger +20 and 50%.
    const val METICULOUS_MAGE_ACCURACY = 5
    const val METICULOUS_MAGE_SAVE_CHANCE = 0.15
    const val RIGOROUS_RANGER_ACCURACY = 5
    const val RIGOROUS_RANGER_SAVE_CHANCE = 0.15
    // owner 2026-12-26: OSRS Well Fed 30%, Food Master 40% (both worked in PvP), Potion Master 20%, Faith 40%.
    const val WELL_FED_CHANCE = 0.10
    const val FOOD_MASTER_CHANCE = 0.10
    const val POTION_MASTER_CHANCE = 0.05
    const val FAITH_CHANCE = 0.08
    const val CONSUMABLE_SAVE_COOLDOWN_TICKS = 10
    // owner 2026-12-26: OSRS Resilience 15x, Preservation prevents boost decay.
    const val RESILIENCE_RATE = 3
    const val PRESERVATION_DECAY_DIVISOR = 3
    /** Of every [PRESERVATION_DECAY_DIVISOR] ticks only this many count for a boost with Preservation: a level per 150 ticks in place of 100. */
    const val PRESERVATION_DECAY_UNITS = 2
    // owner 2026-12-26: OSRS Serpent 600-second immunity and 180-second cooldown.
    const val SERPENT_IMMUNITY_SECONDS = 120
    const val SERPENT_COOLDOWN_SECONDS = 600
    // owner 2026-12-26: OSRS Revoked Limitation extends the Wilderness +50% bonus outside the Wilderness.
    const val REVOKED_LIMITATION_BONUS = 5
    // owner 2026-12-26: OSRS Onslaught adds 2 targets, against players too.
    const val ONSLAUGHT_MONSTERS = 11
    // owner 2026-12-26: OSRS Enhanced Harvest 3x and Forager 2x (previously 2x and a 50% chance of one extra here).
    const val ENHANCED_HARVEST_CHANCE = 0.15
    const val FORAGER_CHANCE = 0.10

    // owner 2026-12-26: OSRS Abyss 5x, Hunter 3 chinchompas, Treasure Hunter 3x and Exaggeration +5.
    const val ABYSS_YIELD = 1.1
    const val HUNTER_EXTRA_CHANCE = 0.15
    const val TREASURE_HUNTER_FACTOR = 1.1
    const val EXAGGERATION_BOOST = 2
    // owner 2026-12-26: OSRS Devotion 3x XP, Slaughter 50%, Hoarding 3x rewards and Nature 5x growth.
    const val DEVOTION_XP = 1.25
    const val SLAUGHTER_CHANCE = 0.10
    const val HOARDING_FACTOR = 1.1
    const val NATURE_SPEED = 1.25
    // owner 2026-12-26: OSRS Infernal Smith has a 20% roll without the local Smithing-level requirement.
    const val INFERNAL_SMITH_CHANCE = 0.10
    /** Owner 2026-12-30: and the Cooking level is needed now. */
    const val INFERNAL_CHEF_CHANCE = 0.10
    /** A teleport without its runes (it was every teleport). */
    const val MOBILITY_CHANCE = 0.50
    const val JEWELLER_CHANCE = 0.25
    /** Times your Agility level as xp per six seconds of running (it was 2). */
    const val LITHENESS_XP = 0.5
    // owner 2026-12-26: OSRS Sustenance 50%.
    const val SUSTENANCE_CHANCE = 0.10

    fun increase(percent: Int): Double = 1.0 + percent / 100.0
    fun reduction(percent: Int): Double = 1.0 - percent / 100.0
    fun percent(chance: Double): Int = (chance * 100).toInt()
    fun ticks(seconds: Int): Int = (seconds * 5 + 2) / 3
}
