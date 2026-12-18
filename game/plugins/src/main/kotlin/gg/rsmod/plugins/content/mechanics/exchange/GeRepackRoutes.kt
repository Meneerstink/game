package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.inter.ge.GeItemSet
import gg.rsmod.plugins.content.items.OpeningItems
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.packs.ArmourHarness
import gg.rsmod.plugins.content.items.packs.PackData
import gg.rsmod.plugins.content.items.potion.PotionDecanting
import gg.rsmod.plugins.content.skills.farming.ProduceContainers
import gg.rsmod.plugins.content.skills.farming.data.itemCreation.BasketItemCreation

/**
 * GE-HUIS-OVERGIETEN (2026-12-12): the same goods in another wrapping. OSRS prices each dose, basket, set and pack on its own, so buying
 * the cheap wrapping, repacking it on the spot and selling the dear one paid at every click (two Antipoison+ (3) for 204 gp poured into
 * three (2) brought 2,277). Every repacking a player can do without a skill is a [GeHouseLoops.Route] here.
 *
 * The tables come from the handlers themselves; the dose families and the note links need the item definitions ([GeHouseLoops.useDefinitions]).
 */
object GeRepackRoutes {
    /**
     * Never sold or bought by the house: a Random event gift costs 100 gp there (no OSRS price) while opening it gives runes, herbs, gems
     * or a lamp of the player's choice, and nothing limits how many are bought. Players can still trade it.
     * Arrow shafts (SHAFTS-OSRS-AANTAL-1812, owner 18-12 'OSRS-aantal + shaftprijs omlaag'): a willow log cuts 45 and a maple log 60
     * as in OSRS, so even the lowest house bid (1 gp, never 0) pays more than the log costs. The house keeps out of shafts; players trade them.
     */
    val NOT_DEALT = setOf(Items.RANDOM_EVENT_GIFT_14664, Items.ARROW_SHAFT)

    fun routes(definitions: DefinitionSet): List<GeHouseLoops.Route> {
        val out = mutableListOf<GeHouseLoops.Route>()

        val doseFamilies = PotionDecanting.cacheFamilies(definitions)
        for (family in doseFamilies) out += decant(family)
        out += GeStationRoutes.recipes(doseFamilies)
        out += charges(definitions)
        // Eating one portion leaves the next smaller one (cakes, pies, pizzas).
        val foods = Food.values().map { it.item }.toSet()
        Food.values().filter { it.replacement in foods }.forEach { out += portion(it.item, it.replacement) }

        for (fill in BasketItemCreation.values()) {
            out += bothWays(fill.product, mapOf(fill.produce to fill.amount, fill.basket to 1), "fill")
        }
        for (family in ProduceContainers.families) {
            out += bothWays(family.id(FULL), mapOf(family.produce to FULL, family.empty to 1), "fill")
        }
        for (set in GeItemSet.values()) {
            out += bothWays(set.id, countOf(set.items.toList()), "set")
        }
        val items = definitions.getAll(ItemDef::class.java)
        for (pack in PackData.values()) {
            val def = items[pack.content] as? ItemDef ?: continue
            out += unpack(pack.pack, mapOf((if (def.noted) def.noteLinkId else pack.content) to pack.amount))
        }
        for (harness in ArmourHarness.values()) out += unpack(harness.id, countOf(harness.components.toList()))
        for ((whole, contents) in OpeningItems.fixed) out += unpack(whole, countOf(contents))
        return out
    }

    /**
     * Pouring [from]-dose vials into [to]-dose vials keeps the doses: `to` vials of `from` doses fill `from` vials of `to` doses, with
     * `from - to` empty vials going in (or coming out when merging, hence the negative amount).
     * [family] holds the ids of 4, 3, 2 and 1 doses ([PotionDecanting.cacheFamilies]).
     */
    private fun decant(family: IntArray): List<GeHouseLoops.Route> {
        fun id(doses: Int): Int = family[PotionDecanting.DOSES - doses]
        val doses = 1..PotionDecanting.DOSES
        return doses.flatMap { from ->
            doses.filter { it != from }.map { to ->
                val parts = mapOf(id(from) to to, Items.VIAL to from - to)
                GeHouseLoops.Route(id(to), parts, breaks = false, makes = true, amount = from, kind = DECANT)
            }
        }
    }

    /**
     * Rubbing, drinking or using one charge turns "Amulet of glory (4)" into "(3)", so the house never pays more for the emptier one than it
     * asks for the fuller one (glory (4) 11,843 gp, the (3) after one teleport fetched 17,273). Read from the names, like the doses: steps
     * of one from at most 10 charges (a Milestone cape (90) is no charge count); equal names are paired in id order.
     */
    private fun charges(definitions: DefinitionSet): List<GeHouseLoops.Route> {
        val families = HashMap<String, HashMap<Int, MutableList<Int>>>()
        for (def in definitions.getAll(ItemDef::class.java).values.filterIsInstance<ItemDef>().sortedBy { it.id }) {
            if (def.noted) continue
            val (name, count) = CHARGE_NAME.matchEntire(def.name)?.destructured ?: continue
            families.getOrPut(name.lowercase()) { HashMap() }.getOrPut(count.toInt()) { mutableListOf() } += def.id
        }
        return families.values.flatMap { family ->
            (2..FULL).flatMap { count ->
                val fuller = family[count].orEmpty()
                val emptier = family[count - 1].orEmpty()
                if (fuller.size == emptier.size) fuller.zip(emptier) { a, b -> portion(a, b) } else emptyList()
            }
        }
    }

    private fun portion(
        whole: Int,
        rest: Int,
    ) = GeHouseLoops.Route(rest, mapOf(whole to 1), breaks = false, makes = true, kind = "portion")

    private fun bothWays(
        whole: Int,
        parts: Map<Int, Int>,
        kind: String,
    ) = GeHouseLoops.Route(whole, parts, breaks = true, makes = true, kind = kind)

    private fun unpack(
        whole: Int,
        parts: Map<Int, Int>,
    ) = GeHouseLoops.Route(whole, parts, breaks = true, makes = false, kind = "unpack")

    private fun countOf(ids: List<Int>): Map<Int, Int> = ids.groupingBy { it }.eachCount()

    const val DECANT = "decant"
    private const val FULL = 10
    private val CHARGE_NAME = Regex("""^(.*?) ?\((\d{1,2})\)$""")
}
