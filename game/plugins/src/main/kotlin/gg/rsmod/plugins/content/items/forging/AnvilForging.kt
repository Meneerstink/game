package gg.rsmod.plugins.content.items.forging

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.message

/**
 * BOSSES-BARROWS-GWD 27 (bot probes/gwd_godsword.py, rb 02-12): godsword shards and Corporeal Beast sigils dropped, but nothing joined
 * them ('Nothing interesting happens.'), so Godsword blades and the sigil spirit shields could not be made.
 *
 * OSRS Wiki: "Godsword shard 1" / "Godsword blade" - two different shards on an anvil with a hammer, 80 Smithing, 100 Smithing xp per
 * join (200 for a blade); "Spectral/Arcane/Elysian spirit shield" - the sigil and a blessed spirit shield on an anvil with a hammer,
 * 90 Prayer + 85 Smithing, 1,800 Smithing xp. Recipe list after Darkan ItemForging (logic read only, GPL), ids checked against Void
 * god_wars_dungeon.items.toml (1&2 = 11686, 1&3 = 11688, 2&3 = 11692, blade 11690).
 */
object AnvilForging {
    data class Recipe(
        val first: Int,
        val second: Int,
        val product: Int,
        val smithing: Int,
        val prayer: Int,
        val xp: Double,
        val done: String,
    ) {
        fun uses(item: Int) = item == first || item == second
    }

    private const val JOIN = "You join the shards together."
    private const val SIGIL = "You successfully attach the sigil to the blessed spirit shield."

    private const val VISAGE = "You attach the visage to the shield."

    val RECIPES = listOf(
        Recipe(Items.GODSWORD_SHARD_1, Items.GODSWORD_SHARD_2, Items.GODSWORD_SHARDS, 80, 0, 100.0, JOIN),
        Recipe(Items.GODSWORD_SHARD_1, Items.GODSWORD_SHARD_3, Items.GODSWORD_SHARDS_11688, 80, 0, 100.0, JOIN),
        Recipe(Items.GODSWORD_SHARD_2, Items.GODSWORD_SHARD_3, Items.GODSWORD_SHARDS_11692, 80, 0, 100.0, JOIN),
        Recipe(Items.GODSWORD_SHARDS, Items.GODSWORD_SHARD_3, Items.GODSWORD_BLADE, 80, 0, 100.0, JOIN),
        Recipe(Items.GODSWORD_SHARDS_11688, Items.GODSWORD_SHARD_2, Items.GODSWORD_BLADE, 80, 0, 100.0, JOIN),
        Recipe(Items.GODSWORD_SHARDS_11692, Items.GODSWORD_SHARD_1, Items.GODSWORD_BLADE, 80, 0, 100.0, JOIN),
        Recipe(Items.SPECTRAL_SIGIL, Items.BLESSED_SPIRIT_SHIELD, Items.SPECTRAL_SPIRIT_SHIELD, 85, 90, 1800.0, SIGIL),
        Recipe(Items.ARCANE_SIGIL, Items.BLESSED_SPIRIT_SHIELD, Items.ARCANE_SPIRIT_SHIELD, 85, 90, 1800.0, SIGIL),
        Recipe(Items.ELYSIAN_SIGIL, Items.BLESSED_SPIRIT_SHIELD, Items.ELYSIAN_SPIRIT_SHIELD, 85, 90, 1800.0, SIGIL),
        // AUDIT-2612, OSRS Wiki "Dragonfire shield": at an anvil with 90 Smithing, 2,000 xp (Oziach does it for coins).
        Recipe(Items.DRACONIC_VISAGE, Items.ANTIDRAGON_SHIELD, Items.DRAGONFIRE_SHIELD_11284, 90, 0, 2000.0, VISAGE),
        // OSRS Wiki "Dragonfire ward" (Vorkath): 90 Smithing, 2,000 xp, comes out uncharged.
        Recipe(Items.SKELETAL_VISAGE, Items.ANTIDRAGON_SHIELD, Items.DRAGONFIRE_WARD_UNCHARGED, 90, 0, 2000.0, VISAGE),
        // AUDIT-2612, OSRS Wiki "Aquanite hopper": tendon and mithril bar at an anvil, 60 Smithing, 350 xp. Message ADAPTED.
        Recipe(Items.AQUANITE_TENDON, Items.MITHRIL_BAR, Items.AQUANITE_HOPPER, 60, 0, 350.0, "You hammer the bar and the tendon into a hopper."),
    )

    /** Every item that can be used on an anvil for a recipe. */
    // A mithril bar on an anvil is ordinary smithing: that recipe starts with the tendon.
    val INPUTS: Set<Int> = RECIPES.flatMap { listOf(it.first, it.second) }.toSet() - Items.MITHRIL_BAR

    /** The first recipe that uses [used] and whose other half is also carried. */
    fun recipeFor(used: Int, carries: (Int) -> Boolean): Recipe? =
        RECIPES.firstOrNull { it.uses(used) && carries(it.first) && carries(it.second) }

    /** Why the player cannot forge [recipe] now, or null when he can. */
    fun refusal(recipe: Recipe, smithing: Int, prayer: Int, hasHammer: Boolean): String? = when {
        !hasHammer -> "You need a hammer to work the metal with."
        smithing < recipe.smithing && recipe.prayer > 0 ->
            "You need a Smithing level of ${recipe.smithing} and a Prayer level of ${recipe.prayer} to do that."
        prayer < recipe.prayer -> "You need a Smithing level of ${recipe.smithing} and a Prayer level of ${recipe.prayer} to do that."
        smithing < recipe.smithing -> "You need a Smithing level of ${recipe.smithing} to work with that metal."
        else -> null
    }

    /**
     * BOSSES-BARROWS-GWD 28: holy elixir on a spirit shield -> blessed spirit shield, anywhere. OSRS Wiki 'Blessed spirit shield':
     * 85 Prayer, boosts do not count (base level); the Wiki lists no experience. Message after Darkan ItemForging.blessSpiritShield.
     */
    const val BLESS_PRAYER = 85
    const val MSG_BLESS_LEVEL = "You need a Prayer level of 85 to bless the spirit shield."
    const val MSG_BLESSED = "You bless the spirit shield."

    fun bless(player: Player, basePrayer: Int): Boolean {
        if (basePrayer < BLESS_PRAYER) {
            player.message(MSG_BLESS_LEVEL)
            return false
        }
        val inv = player.inventory
        if (!inv.contains(Items.HOLY_ELIXIR) || !inv.contains(Items.SPIRIT_SHIELD)) return false
        if (!inv.remove(Items.HOLY_ELIXIR).hasSucceeded()) return false
        if (!inv.remove(Items.SPIRIT_SHIELD).hasSucceeded()) {
            inv.add(Items.HOLY_ELIXIR)
            return false
        }
        inv.add(Items.BLESSED_SPIRIT_SHIELD)
        player.message(MSG_BLESSED)
        return true
    }

    /** Takes both inputs and gives the product; false (nothing changed) when an input is gone. */
    fun forge(player: Player, recipe: Recipe): Boolean {
        val inv = player.inventory
        if (!inv.contains(recipe.first) || !inv.contains(recipe.second)) return false
        if (!inv.remove(recipe.first).hasSucceeded()) return false
        if (!inv.remove(recipe.second).hasSucceeded()) {
            inv.add(recipe.first)
            return false
        }
        inv.add(recipe.product)
        player.addXp(Skills.SMITHING, recipe.xp)
        player.message(recipe.done)
        return true
    }
}
