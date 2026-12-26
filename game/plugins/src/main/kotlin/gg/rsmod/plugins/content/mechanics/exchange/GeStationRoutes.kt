package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.barbarianoutpost.OttoHastae
import gg.rsmod.plugins.content.areas.mosleharmless.Patchy
import gg.rsmod.plugins.content.areas.poh.PohWorkshop
import gg.rsmod.plugins.content.areas.wilderness.FountainOfRune
import gg.rsmod.plugins.content.areas.wilderness.bosses.VolcanicForge
import gg.rsmod.plugins.content.items.armor.BarrowsRepair
import gg.rsmod.plugins.content.items.armor.CombatPoints
import gg.rsmod.plugins.content.items.forging.AnvilForging
import gg.rsmod.plugins.content.items.osrs.BarkArmour
import gg.rsmod.plugins.content.items.pestle_and_mortar.PestleAndMortarData
import gg.rsmod.plugins.content.magic.BonesToFruit
import gg.rsmod.plugins.content.magic.jewelleryenchanting.EnchantmentData
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.poison.WeaponPoisoning
import gg.rsmod.plugins.content.objs.watersource.WaterContainerData
import gg.rsmod.plugins.content.quests.foundation.extra.ScorpionCatcher
import gg.rsmod.plugins.content.skills.crafting.other.SnelmData

/**
 * GE-HUIS-OPLADEN (2026-12-12): goods made better at a place in the world (a fountain, an anvil, an altar, a tap) or with a pestle, outside
 * the production skills of [GeSkillRecipes]. The house sold an empty skills necklace for 12,252 gp, the Fountain of Rune charged it for
 * free (notes too) and the house paid 15,523 gp for the (6). Same make rule: the house never pays more for the product than its
 * ingredients cost in the house. The tables come from the handlers; recipes that only live in a script are listed at the bottom.
 *
 * [recipes] closes the rest: the command port's `makeprobe` really uses every bound item pair, item on object and item option of the goods the
 * house deals in. It found a Black mask (9) for 3,000 gp that Remove-charge turned into a Black mask of 946k, and the Cerberus boots.
 */
object GeStationRoutes {
    fun routes(): List<GeHouseLoops.Route> {
        val out = mutableListOf<GeHouseLoops.Route>()

        fun make(
            product: Int,
            vararg parts: Pair<Int, Int>,
            amount: Int = 1,
        ) {
            val map = mutableMapOf<Int, Int>()
            parts.forEach { (id, n) -> map.merge(id, n, Int::plus) }
            out += GeHouseLoops.Route(product, map, breaks = false, makes = true, amount = amount, kind = "station")
        }

        // The fountain of the Heroes' Guild and the totem of the Legends' Guild stop at (4): the (6) with two charges used.
        for ((empty, charged) in FountainOfRune.CHARGES) make(charged.first, empty to 1)
        for (recipe in AnvilForging.RECIPES) make(recipe.product, recipe.first to 1, recipe.second to 1)
        make(Items.BLESSED_SPIRIT_SHIELD, Items.SPIRIT_SHIELD to 1, Items.HOLY_ELIXIR to 1)
        for (infusion in BarkArmour.INFUSIONS) make(infusion.result, infusion.splitbark to 1, infusion.rune to infusion.runes)
        for (ward in VolcanicForge.Ward.values()) make(ward.ward, *ward.shards.map { it to 1 }.toTypedArray())
        for (water in WaterContainerData.values) make(water.resultItem, water.startItem to 1)
        for (grind in PestleAndMortarData.values) make(grind.result, grind.source to 1)
        for ((staff, mystic) in ScorpionCatcher.STAVES) {
            make(mystic, staff to 1, Items.COINS_995 to ScorpionCatcher.enchantCost(hard = true, elite = true))
        }
        // Night run 26-12: what players can make since the last audits, and what the house still paid more for than the parts cost.
        // Otto turns a Zamorakian spear into a hasta (150,000 coins at the least) and back again for free.
        make(OttoHastae.HASTA, OttoHastae.SPEAR to 1, Items.COINS_995 to OttoHastae.ELITE_PRICE)
        out += GeHouseLoops.Route(OttoHastae.HASTA, mapOf(OttoHastae.SPEAR to 1), breaks = true, makes = false, kind = "station")
        for (r in Patchy.ALL) {
            make(r.product, r.first to 1, r.second to 1, Items.COINS_995 to Patchy.SEW_PRICE)
            val apart = mapOf(r.first to 1, r.second to 1, Items.COINS_995 to -Patchy.SEPARATE_PRICE)
            out += GeHouseLoops.Route(r.product, apart, breaks = true, makes = false, kind = "station")
        }
        for ((shell, snelm) in SnelmData.SHELL_TO_SNELM) make(snelm, shell to 1)
        make(DmmItems.SATURATED_HEART, DmmItems.IMBUED_HEART to 1, Items.ANCIENT_ESSENCE to DmmItems.SATURATE_ESSENCE)
        // The flatpacks of the workbench (an oak bed for 27,500 gp out of 3,317 gp of planks). Nails are left out, the safe side; the
        // stonemason sells gold leaf, marble and magic stone below the house price, so those also count in coins.
        for ((deco, pack) in PohWorkshop.PACKS) {
            val parts = deco.materials.filter { it.first > 0 }.toTypedArray()
            if (parts.isEmpty()) continue
            make(pack, *parts)
            if (parts.any { it.first in STONEMASON }) {
                make(pack, *parts.map { (id, n) -> STONEMASON[id]?.let { Items.COINS_995 to it * n } ?: (id to n) }.toTypedArray())
            }
        }
        // These repeatable dialogue sales are outside the shop registry. Karim charges 1 gp and
        // Captain Shanks can charge as little as 20 gp, below Seravel's fixed price of 25 gp.
        make(Items.KEBAB, Items.COINS_995 to 1)
        make(Items.SHIP_TICKET, Items.COINS_995 to 20)
        // Brother Jered and Father Aereck bless these items for free.
        make(Items.HOLY_SYMBOL, Items.UNBLESSED_SYMBOL to 1)
        make(Items.RING_OF_DEVOTION, Items.CLAY_RING to 1)

        // GE-HUIS-OPLADEN/03: broken Barrows and Moon pieces bought from the house, repaired at the cheapest place (the armour stand of a
        // player-owned house with the highest Smithing level) and sold whole paid 267k for five platebodies.
        for (chain in CombatPoints.chains) {
            if (chain.coinsPerPoint <= 0 || chain.unused < 0) continue
            for (used in chain.ids() - chain.unused) {
                val cost = CombatPoints.repairCost(Item(used))
                if (cost > 0) make(chain.unused, used to 1, Items.COINS_995 to BarrowsRepair.standCost(cost, BarrowsRepair.MAX_STAND_LEVEL))
            }
        }

        // items/osrs/masori_fortify.plugin.kts
        make(Items.MASORI_MASK_F, Items.MASORI_MASK to 1, Items.ARMADYLEAN_PLATE to 1)
        make(Items.MASORI_BODY_F, Items.MASORI_BODY to 1, Items.ARMADYLEAN_PLATE to 4)
        make(Items.MASORI_CHAPS_F, Items.MASORI_CHAPS to 1, Items.ARMADYLEAN_PLATE to 3)
        // items/osrs/magic_shortbow_scroll.plugin.kts, granite_maul.plugin.kts
        make(Items.MAGIC_SHORTBOW_I, Items.MAGIC_SHORTBOW to 1, Items.MAGIC_SHORTBOW_SCROLL to 1)
        make(Items.GRANITE_MAUL_ORNATE_HANDLE, Items.GRANITE_MAUL to 1, Items.ORNATE_MAUL_HANDLE to 1)
        // magic/jewelleryenchanting: the runes (or the tablet) are left out, the safe side for the house.
        for (jewel in EnchantmentData.values()) make(jewel.product, jewel.raw to 1)

        // magic/lunar/lunar_spells.plugin.kts. Runes a staff replaces are left out; astral and nature runes are always spent.
        val plankRunes = arrayOf(Items.ASTRAL_RUNE to 2, Items.NATURE_RUNE to 1)
        make(Items.PLANK, Items.LOGS to 1, Items.COINS_995 to 70, *plankRunes)
        make(Items.OAK_PLANK, Items.OAK_LOGS to 1, Items.COINS_995 to 175, *plankRunes)
        make(Items.TEAK_PLANK, Items.TEAK_LOGS to 1, Items.COINS_995 to 350, *plankRunes)
        make(Items.MAHOGANY_PLANK, Items.MAHOGANY_LOGS to 1, Items.COINS_995 to 1050, *plankRunes)
        // Superglass Make: 1.3 glass a batch on average, the bucket comes back.
        for (source in listOf(Items.SODA_ASH, Items.SEAWEED)) {
            make(Items.MOLTEN_GLASS, source to 10, Items.BUCKET_OF_SAND to 10, Items.BUCKET to -10, amount = 13)
        }
        // String Jewellery (no wool) and Make Leather (five hides a cast, no fee).
        for ((unstrung, strung) in STRING_JEWELLERY) make(strung, unstrung to 1, Items.ASTRAL_RUNE to 2)
        for ((hide, leather) in MAKE_LEATHER) make(leather, hide to 5, Items.ASTRAL_RUNE to 2, Items.BODY_RUNE to 2, amount = 5)
        // A knife cuts a leaping fish up; the roe or caviar only comes out some of the time, the rule counts the best cut.
        for ((fish, eggs) in listOf(Items.LEAPING_TROUT to Items.ROE, Items.LEAPING_SALMON to Items.ROE, Items.LEAPING_STURGEON to Items.CAVIAR)) {
            out += GeHouseLoops.Route(fish, mapOf(eggs to 1, Items.FISH_OFFCUTS to 1), breaks = true, makes = false, kind = "station")
        }
        for (bone in BonesToFruit.BONES) {
            make(Items.BANANA, bone to 1)
            make(Items.PEACH, bone to 1)
        }
        return out
    }

    /**
     * What `makeprobe` made or took apart on the test server (resources/ge/make-recipes.tsv, written by probes/ge_recepten.py).
     * A negative amount is a left-over container. Recipes that only pour doses around ([doseFamilies]) are [GeRepackRoutes]' decant routes.
     */
    fun recipes(doseFamilies: List<IntArray>): List<GeHouseLoops.Route> {
        val familyOf = HashMap<Int, Int>()
        doseFamilies.forEachIndexed { index, family -> family.forEach { familyOf[it] = index } }
        return checkNotNull(javaClass.getResourceAsStream(RECIPES)) { "missing $RECIPES" }.bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
                val (rule, item, amount, parts) = line.split("\t")
                val map = parts.split(",").associate { part -> part.split(":").let { it[0].toInt() to it[1].toInt() } }
                GeHouseLoops.Route(item.toInt(), map, breaks = rule == "break", makes = rule == "make", amount = amount.toInt(), kind = "probe")
            }.filterNot { route ->
                // Emptying a potion (break: a vial comes out) is no pouring around, that rule stays.
                val family = familyOf[route.whole]
                route.makes && family != null && route.parts.keys.all { it == Items.VIAL || familyOf[it] == family }
            }.toList()
        }
    }

    /** Stock prices of the Keldagrim Stonemason. */
    private val STONEMASON = mapOf(Items.GOLD_LEAF_8784 to 130_000, Items.MARBLE_BLOCK to 325_000, Items.MAGIC_STONE_8788 to 975_000)

    /** A vial of weapon poison over one weapon or five of a stack, and the cleaning cloth (kept) that wipes it off again. */
    fun poisons(definitions: DefinitionSet): List<GeHouseLoops.Route> =
        WeaponPoisoning.pairs(WeaponPoisoning.names(definitions)).flatMap { (clean, mark, poisoned) ->
            val vial = WeaponPoisoning.VIALS.entries.first { it.value == mark }.key
            val count = if (definitions.get(ItemDef::class.java, clean).stackable) WeaponPoisoning.PER_VIAL else 1
            listOf(
                GeHouseLoops.Route(poisoned, mapOf(clean to count, vial to 1), breaks = false, makes = true, amount = count, kind = "poison"),
                GeHouseLoops.Route(poisoned, mapOf(clean to 1), breaks = true, makes = false, kind = "poison"),
            )
        }

    private val STRING_JEWELLERY =
        listOf(
            Items.GOLD_AMULET to Items.GOLD_AMULET_1692,
            Items.SAPPHIRE_AMULET to Items.SAPPHIRE_AMULET_1694,
            Items.EMERALD_AMULET to Items.EMERALD_AMULET_1696,
            Items.RUBY_AMULET to Items.RUBY_AMULET_1698,
            Items.DIAMOND_AMULET to Items.DIAMOND_AMULET_1700,
            Items.DRAGONSTONE_AMMY to Items.DRAGONSTONE_AMMY_1702,
            Items.ONYX_AMULET_6579 to Items.ONYX_AMULET_6581,
            Items.UNSTRUNG_SYMBOL to Items.HOLY_SYMBOL,
            Items.UNSTRUNG_EMBLEM to Items.UNHOLY_SYMBOL,
        )

    private val MAKE_LEATHER =
        listOf(
            Items.COWHIDE to Items.LEATHER,
            Items.SNAKE_HIDE to Items.SNAKESKIN,
            Items.GREEN_DRAGONHIDE to Items.GREEN_DRAGON_LEATHER,
            Items.BLUE_DRAGONHIDE to Items.BLUE_DRAGON_LEATHER,
            Items.RED_DRAGONHIDE to Items.RED_DRAGON_LEATHER,
            Items.BLACK_DRAGONHIDE to Items.BLACK_DRAGON_LEATHER,
        )

    private const val RECIPES = "/ge/make-recipes.tsv"
}
