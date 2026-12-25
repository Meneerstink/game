package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import kotlin.math.floor

/**
 * Konar's Brimstone key and the Brimstone chest beside her (OSRS Wiki 'Brimstone key' / 'Brimstone chest', 25-12-2026).
 *
 * - Key: [denominator] per kill that counts for a Konar task; a superior always drops one.
 * - Chest: 1/100 a unique (broken dragon hasta 1/200, each dusk mystic piece 1/1,000), else the main table out of 60 with 3/60 the fish
 *   table (the same Fishing-level chart as [LarransChests.fish]).
 * - Left as nothing, every other rate stays OSRS: celastrus, dragonfruit tree and redwood tree seed (no such farming here).
 */
object BrimstoneChest {
    const val KEY = 26372 // OSRS 23083 (OsrsItemImportTool batch konar)
    const val BROKEN_HASTA = 26373 // OSRS 22963
    const val DRAGON_HASTA = gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.DRAGON_HASTA
    const val CHEST = 73005 // OSRS 34660 (OsrsLocImportTool batch konar)
    const val CHEST_OPEN = 73006 // OSRS 34661
    private const val SHARK_LURE = 26242

    /** The OSRS map has the chest's (empty) multiloc 34662 here, type 10, rotation 0. */
    val TILE = Tile(1309, 3783, 0)

    val OPENED = AttributeKey<Int>(persistenceKey = "brimstone_chest_opened")

    /** Mystic hat, robe top, robe bottom, gloves and boots (dusk). */
    val DUSK = listOf(26096, 26098, 26100, 26102, 26104)

    /** 1 in this many for an npc of combat level [level]; a monster with a Slayer requirement is 20% more likely. */
    fun denominator(level: Int, slayerMonster: Boolean): Int {
        val c = level.coerceAtLeast(1)
        val n = when {
            c < 100 -> 100 + (100 - c) * (100 - c) / 5
            c < 350 -> 120 - c / 5
            else -> 50
        }
        return if (slayerMonster) floor(n / 1.2).toInt() else n
    }

    /** Called once per counted kill (SlayerExt.handleDecrease). */
    fun rollKey(player: Player, npc: Npc) {
        try {
            if (npc.id !in SlayerSuperiors.BY_ID &&
                player.world.randomDouble() >= 1.0 / denominator(npc.def.combatLevel, npc.combatDef.slayerReq > 1)) return
            gg.rsmod.plugins.content.drops.DropTableFactory.giveDrop(player.world, player, npc.id, npc.tile, listOf(Item(KEY, 1)), allowLootShare = false)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("brimstone key", e)
        }
    }

    private fun row(item: Int, min: Int, max: Int, weight: Int) = LarransChests.Row(item, min, max, weight)

    val TABLE = listOf(
        row(Items.UNCUT_DIAMOND_NOTED, 25, 35, 5), row(Items.UNCUT_RUBY_NOTED, 25, 35, 5), row(Items.COAL_NOTED, 300, 500, 5),
        row(Items.COINS_995, 50_000, 150_000, 5), row(Items.GOLD_ORE_NOTED, 100, 200, 4), row(Items.DRAGON_ARROWTIPS, 50, 200, 4),
        row(Items.IRON_ORE_NOTED, 350, 500, 3), row(Items.RUNE_FULL_HELM_NOTED, 2, 4, 3), row(Items.RUNE_PLATEBODY_NOTED, 1, 2, 3),
        row(Items.RUNE_PLATELEGS_NOTED, 1, 2, 3), row(LarransChests.FISH, 0, 0, 3), row(Items.RUNITE_ORE_NOTED, 10, 15, 2),
        row(Items.STEEL_BAR_NOTED, 300, 500, 2), row(Items.MAGIC_LOGS_NOTED, 120, 160, 2), row(Items.DRAGON_DART_TIP, 40, 160, 2),
        row(Items.PALM_TREE_SEED, 2, 4, 1), row(Items.MAGIC_SEED, 2, 3, 1), row(-1, 2, 4, 1), row(-1, 2, 4, 1), row(-1, 1, 1, 1),
        row(Items.TORSTOL_SEED, 3, 5, 1), row(Items.SNAPDRAGON_SEED, 3, 5, 1), row(Items.RANARR_SEED, 3, 5, 1),
        row(Items.PURE_ESSENCE_NOTED, 3000, 6000, 1),
    )

    fun amount(fish: LarransChests.Fish?): IntRange = when (fish) {
        LarransChests.Fish.TUNA, LarransChests.Fish.LOBSTER -> 100..350
        LarransChests.Fish.SWORDFISH, LarransChests.Fish.MONKFISH -> 100..300
        LarransChests.Fish.SHARK -> 80..250
        LarransChests.Fish.TURTLE -> 80..200
        LarransChests.Fish.MANTA -> 80..160
        null -> 160..500 // shark lure
    }

    /** One of a thousand: 0-4 the broken hasta (1/200), 5-9 a dusk piece each (1/1,000), the rest no unique. */
    fun unique(roll: Int): Int? = when (roll) {
        in 0..4 -> BROKEN_HASTA
        in 5..9 -> DUSK[roll - 5]
        else -> null
    }

    /** One opening for [player]; null = a row of an item this game does not have. */
    fun open(player: Player): Item? {
        val world = player.world
        unique(world.random(999))?.let { return Item(it) }
        var pick = world.random(TABLE.sumOf { it.weight } - 1)
        val row = TABLE.first { pick -= it.weight; pick < 0 }
        return when (row.item) {
            -1 -> null
            LarransChests.FISH -> {
                val fish = LarransChests.fish(player.skills.getMaxLevel(Skills.FISHING), { world.randomDouble() }, { world.random(7) })
                Item(fish?.item ?: SHARK_LURE, world.random(amount(fish)))
            }
            else -> Item(row.item, world.random(row.min..row.max))
        }
    }
}
