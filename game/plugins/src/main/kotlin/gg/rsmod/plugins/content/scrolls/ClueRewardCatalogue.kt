package gg.rsmod.plugins.content.scrolls

import com.google.gson.JsonParser
import gg.rsmod.game.RspsPaths
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/** Wiki row probabilities are marginal per reward roll, except explicitly grouped multi-item outcomes. */
class ClueRewardCatalogue private constructor(val tiers: Map<ClueScrollTier, List<Row>>) {
    data class Row(
        val osrsId: Int,
        val name: String,
        val minimum: Int,
        val maximum: Int,
        val numerator: Long,
        val denominator: Long,
        val bundle: String?,
        val sourceLine: Int,
        val shopOnly: Boolean,
        val section: String,
    ) {
        /** The tier's own rare items (the Wiki's "clue uniques" and mega-rare table), not the shared pages, sweets and teleports. */
        val unique: Boolean get() = section.contains("clue uniques", ignoreCase = true) || section.contains("mega", ignoreCase = true)
        val probability: Double get() = numerator.toDouble() / denominator
    }

    data class Reward(val osrsId: Int, val amount: Int, val megaRare: Boolean = false)
    data class Outcome(val probability: Double, val rows: List<Row>)

    val sourceOutcomes: Map<ClueScrollTier, List<Outcome>> = tiers.mapValues { (_, rows) ->
        rows.groupBy { it.bundle ?: "item:${it.osrsId}:${it.sourceLine}" }.values.map { group ->
            val chance = group.first().probability
            require(group.all { it.probability == chance }) { "Different probabilities inside one clue outcome" }
            require(chance > 0.0 && chance <= 1.0)
            require(group.all { it.minimum > 0 && it.maximum >= it.minimum })
            Outcome(chance, group)
        }.also { require(abs(it.sumOf { outcome -> outcome.probability } - 1.0) < 1e-12) { "Clue outcomes do not sum to one" } }
    }

    /** Owner 14-11 22:1x: shop-only kits reroll over the rest of the weighted table. The OSRS chances ("Normal" in the Drop Viewer). */
    val normalOutcomes: Map<ClueScrollTier, List<Outcome>> = sourceOutcomes.mapValues { (_, entries) ->
        val allowed = entries.filter { entry -> entry.rows.none { it.shopOnly } }
        val total = allowed.sumOf { it.probability }
        require(total > 0.0)
        allowed.map { Outcome(it.probability / total, it.rows) }
    }

    /**
     * XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29 "3x"): the chances a casket rolls at - every unique [UNIQUE_RATE] x as often, the ordinary
     * rewards make room together, the number of rolls stays the same.
     */
    val outcomes: Map<ClueScrollTier, List<Outcome>> = normalOutcomes.mapValues { (_, entries) ->
        val uniques = entries.filter { it.rows.any(Row::unique) }.sumOf { it.probability }
        val rate = if (uniques > 0.0) minOf(UNIQUE_RATE, 1.0 / uniques) else 1.0
        val rest = if (uniques < 1.0) (1.0 - rate * uniques) / (1.0 - uniques) else 0.0
        entries.map { Outcome(it.probability * (if (it.rows.any(Row::unique)) rate else rest), it.rows) }
    }

    /** Select a single event; a hard combat-potion event awards all three potions together. */
    fun roll(tier: ClueScrollTier, random: Random): List<Reward> {
        var choice = random.nextDouble()
        val entries = outcomes.getValue(tier)
        val chosen = entries.firstOrNull { entry -> choice -= entry.probability; choice < 0.0 } ?: entries.last()
        return chosen.rows.map { row -> Reward(row.osrsId, random.nextInt(row.minimum, row.maximum + 1), row.section.contains("mega-rare", ignoreCase = true)) }
    }

    /** Actual probability of at least one of an item across the tier's equally likely casket lengths. */
    fun casketChance(tier: ClueScrollTier, osrsId: Int, rolls: IntRange = tier.rewardRolls, from: Map<ClueScrollTier, List<Outcome>> = outcomes): Double {
        require(!rolls.isEmpty() && rolls.first >= 0 && rolls.last <= tier.rewardRolls.last)
        val perRoll = from.getValue(tier).filter { entry -> entry.rows.any { it.osrsId == osrsId } }.sumOf { it.probability }
        return rolls.map { 1.0 - Math.pow(1.0 - perRoll, it.toDouble()) }.average()
    }

    fun missing(tier: ClueScrollTier, local: (Int) -> Int?): Set<Int> = outcomes.getValue(tier).flatMap { it.rows }.map { it.osrsId }.filter { local(it) == null }.toSet()

    companion object {
        const val UNIQUE_RATE = 3.0

        val current by lazy { load(File(RspsPaths.data("cfg/clue/rewards.json"))) }
        val entrana by lazy { load(File(RspsPaths.data("cfg/clue/rewards-entrana.json"))) }

        fun load(file: File): ClueRewardCatalogue = fromJson(file.readText())

        fun fromJson(text: String): ClueRewardCatalogue {
            val root = JsonParser().parse(text).asJsonObject
            val tiers = ClueScrollTier.values().filter { root.has(it.name.lowercase()) }.associateWith { tier ->
                root.getAsJsonArray(tier.name.lowercase()).map { value ->
                    val obj = value.asJsonObject
                    Row(obj["osrsId"].asInt, obj["name"].asString, obj["minimum"].asInt, obj["maximum"].asInt,
                        obj["numerator"].asLong, obj["denominator"].asLong, obj["bundle"]?.asString, obj["sourceLine"].asInt,
                        obj["ownerExcluded"]?.asBoolean ?: false, obj["section"]?.asString ?: "")
                }
            }
            return ClueRewardCatalogue(tiers)
        }
    }
}
