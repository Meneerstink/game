package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.StoneChest
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.skills.slayer.BrimstoneChest
import gg.rsmod.plugins.content.skills.slayer.LarransChests

/**
 * LIJST-2412-RESTEN ('stone chest in dropviewer'; owner 20-12: new drops always get a drop viewer and collection log entry): the chests a
 * player opens himself - Konar's Brimstone chest, Larran's two chests and the stone chests of the Lizardman Temple - as drop sources.
 * The chances come from the tables the chests roll; the fish follow the player's own Fishing level.
 */
object UnlockChests {
    class Chest(
        val key: String,
        val name: String,
        /** The item the viewer shows. */
        val item: Int,
        val tile: Tile,
        /** How often this player opened it. */
        val opened: AttributeKey<Int>,
        val lines: (Player) -> List<DropSources.Line>,
    )

    val SMALL_OPENED = AttributeKey<Int>(persistenceKey = "larrans_small_chest_opened")
    val BIG_OPENED = AttributeKey<Int>(persistenceKey = "larrans_big_chest_opened")
    val STONE_OPENED = AttributeKey<Int>(persistenceKey = "stone_chest_opened")

    val BRIMSTONE = Chest("brimstone_chest", "Brimstone chest", BrimstoneChest.KEY, BrimstoneChest.TILE, BrimstoneChest.OPENED, ::brimstone)
    val SMALL = Chest("larrans_small_chest", "Larran's small chest", LarransChests.KEY, LarransChests.SMALL_TILE, SMALL_OPENED) { larran(it, big = false) }
    val BIG = Chest("larrans_big_chest", "Larran's big chest", LarransChests.KEY, LarransChests.BIG_TILE, BIG_OPENED) { larran(it, big = true) }
    val STONE = Chest("stone_chest", "Stone chest", Items.LOCKPICK, StoneChest.OUTSIDE, STONE_OPENED, ::stone)

    val ALL = listOf(BRIMSTONE, SMALL, BIG, STONE)

    fun byKey(key: String): Chest? = ALL.firstOrNull { it.key == key }

    /** One opening that paid out [loot]: the count and the collection log. */
    fun opened(player: Player, chest: Chest, loot: List<Item>) {
        player.attr[chest.opened] = (player.attr[chest.opened] ?: 0) + 1
        CollectionLog.record(player, chest.key, loot.map { it.id to it.amount })
    }

    /** The chance of every fish (null = the manta / turtle / shark sub-table without a fish) at Fishing [level]: [LarransChests.fish]. */
    fun fishChances(level: Int): Map<LarransChests.Fish?, Double> {
        val out = LinkedHashMap<LarransChests.Fish?, Double>()
        fun add(fish: LarransChests.Fish?, chance: Double) {
            if (chance > 0) out[fish] = (out[fish] ?: 0.0) + chance
        }
        var left = 1.0
        for ((fish, chance) in LarransChests.fishOrder(level)) {
            val hit = left * chance
            left -= hit
            if (fish == LarransChests.Fish.MANTA || fish == LarransChests.Fish.TURTLE || fish == LarransChests.Fish.SHARK) {
                add(fish, hit * 2 / 8)
                add(LarransChests.Fish.SHARK, hit * 3 / 8)
                add(null, hit * 3 / 8)
            } else {
                add(fish, hit)
            }
        }
        add(LarransChests.Fish.LOBSTER, left)
        return out
    }

    private fun rows(player: Player, table: List<LarransChests.Row>, share: Double, fish: (LarransChests.Fish?) -> Pair<Int, IntRange>?): List<DropSources.Line> {
        val world = player.world
        val total = table.sumOf { it.weight }.toDouble()
        val lines = ArrayList<DropSources.Line>()
        fun line(key: String, item: Int, range: IntRange, chance: Double) {
            val amount = if (range.first == range.last) "${range.first}" else "${range.first}-${range.last}"
            lines += DropSources.Line(key, item, DropSources.itemName(world, item), amount, chance, chance)
        }
        table.forEachIndexed { i, row ->
            val chance = row.weight / total * share
            when (row.item) {
                -1 -> {} // an OSRS row of an item this game does not have
                LarransChests.FISH ->
                    fishChances(player.skills.getMaxLevel(Skills.FISHING)).forEach { (kind, part) ->
                        fish(kind)?.let { (item, range) -> line("fish:$item", item, range, chance * part) }
                    }
                else -> line("row$i", row.item, row.min..row.max, chance)
            }
        }
        return lines
    }

    private fun unique(player: Player, item: Int, chance: Double, normal: Double = chance) = DropSources.Line("unique:$item", item, DropSources.itemName(player.world, item), "1", chance, normal)

    private fun brimstone(player: Player): List<DropSources.Line> =
        (0..999).mapNotNull { BrimstoneChest.unique(it) }.groupingBy { it }.eachCount().map { (item, n) -> unique(player, item, n / 1000.0) } +
            rows(player, BrimstoneChest.TABLE, (0..999).count { BrimstoneChest.unique(it) == null } / 1000.0) { kind ->
                (kind?.item ?: BrimstoneChest.SHARK_LURE) to BrimstoneChest.amount(kind)
            }

    private fun larran(player: Player, big: Boolean): List<DropSources.Line> =
        (if (big) LarransChests.DAGONHAI.map { unique(player, it, 1.0 * LarransChests.DAGONHAI_RATE / LarransChests.DAGONHAI_CHANCE, 1.0 / LarransChests.DAGONHAI_CHANCE) } else emptyList()) +
            rows(player, if (big) LarransChests.BIG_TABLE else LarransChests.SMALL_TABLE, 1.0) { kind ->
                (if (big) kind?.big else kind?.small)?.let { kind!!.item to it }
            }

    private fun stone(player: Player): List<DropSources.Line> =
        DropTableFactory.tables(player, StoneChest.CHEST, DropTableType.CHEST).orEmpty().flatMap { DropSources.linesOf(player.world, it) }
}
