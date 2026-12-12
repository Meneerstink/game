package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.ContainerLoot
import gg.rsmod.plugins.content.items.OpeningItems
import gg.rsmod.plugins.content.skills.hunter.ImplingData
import gg.rsmod.plugins.content.skills.hunter.ImplingTier

/** A break rule for the expected quantity of each reward, expressed as integer totals over [GeHouseLoops.Route.amount] opens. */
internal object GeLootRoutes {
    fun routes(definitions: DefinitionSet): List<GeHouseLoops.Route> = buildList {
        val items = definitions.getAll(ItemDef::class.java)

        fun addLoot(input: Int, weights: Map<Int, Int>, opens: Int) {
            val parts = mutableMapOf<Int, Int>()
            for ((id, quantity) in weights) {
                val def = items[id] as? ItemDef
                parts.merge(if (def?.noted == true) def.noteLinkId else id, quantity, Int::plus)
            }
            add(GeHouseLoops.Route(input, parts, breaks = true, makes = false, amount = opens, kind = "loot"))
        }

        fun addTable(input: Int, table: ContainerLoot.Table) = addLoot(input, table.weightedItems(), table.slots)

        addTable(Items.CASKET, ContainerLoot.casket)
        addTable(Items.BIRDS_NEST_5073, ContainerLoot.seedNest)
        addTable(Items.BIRDS_NEST_5074, ContainerLoot.ringNest)
        for ((nest, egg) in listOf(
            Items.BIRDS_NEST to Items.BIRDS_EGG,
            Items.BIRDS_NEST_5071 to Items.BIRDS_EGG_5078,
            Items.BIRDS_NEST_5072 to Items.BIRDS_EGG_5079,
        )) {
            addLoot(nest, mapOf(Items.BIRDS_NEST_5075 to 1, egg to 1), 1)
        }
        // The player can choose either avatar; both have a price bound.
        for (male in listOf(false, true)) addTable(Items.CRYSTAL_KEY, ContainerLoot.crystalChest(male))

        val oyster = (0..31).flatMap { OpeningItems.rewards(Items.OYSTER, it).orEmpty() }
        addLoot(Items.OYSTER, oyster.groupingBy { it.id }.eachCount(), 32)

        for (tier in ImplingData.JAR_TIERS) {
            val (weights, opens) = jarLoot(tier, tier.common)
            addLoot(tier.jarItem, weights, opens)
        }
        val dragon = ImplingData.dragonJar
        val (weights, opens) = jarLoot(dragon, ImplingData.mainLoot(dragon, finishedMonkeyMadnessII = true))
        addLoot(dragon.jarItem, weights, opens)
    }

    private fun jarLoot(tier: ImplingTier, common: List<Pair<Int, IntRange>>): Pair<Map<Int, Int>, Int> {
        val rareChance = if (tier.rare.isEmpty()) 0 else ImplingData.RARE_PERCENT
        // A uniform quantity range averages (first + last) / 2. Multiply through by the table sizes and by two.
        val opens = 200 * common.size * tier.rare.size.coerceAtLeast(1)
        val weights = mutableMapOf(Items.IMPLING_JAR to opens / 100 * ImplingData.EMPTY_JAR_PERCENT)
        for ((table, chance) in listOf(common to 100 - rareChance, tier.rare to rareChance)) {
            if (table.isEmpty()) continue
            val weight = opens / (200 * table.size) * chance
            for ((id, range) in table) weights.merge(id, weight * (range.first + range.last), Int::plus)
        }
        // Clue scrolls from opening a jar are untradeable.
        return weights to opens
    }
}
