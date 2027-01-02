package gg.rsmod.plugins.content.drops

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier
import gg.rsmod.plugins.content.scrolls.ClueOwnership
import gg.rsmod.plugins.content.scrolls.ClueScrollTier
import mu.KLogging
import java.security.SecureRandom
import java.util.*
import kotlin.collections.set

/**
 * The name of a table that always drops all of its items
 */
const val GUARANTEED_TABLE_NAME = "guaranteed"

/**
 * A utility class that assists with building dynamic drop tables.
 */
object DropTableFactory {
    /**
     * The drop tables for each npc.
     */
    private val tables =
        DropTableType.values().associateWith {
            HashMap<Int, DropTableBuilder.() -> Unit>()
        }

    /**
     * The PRNG for selecting an entry.
     */
    var prng = SecureRandom()

    /**
     * Registers a drop table.
     * @param init  The builder instance.
     */
    fun build(init: DropTableBuilder.() -> Unit): DropTableBuilder.() -> Unit {
        return init
    }

    /**
     * Registers a drop table for an npc.
     * @param table The drop table.
     * @param npcs  The list of npc ids.
     */
    fun register(
        table: DropTableBuilder.() -> Unit,
        vararg ids: Int,
        type: DropTableType = DropTableType.KILL,
    ) {
        ids.forEach { tables[type]!![it] = table }
    }

    /**
     * Tables that only exist here (charms) on top of a data-sourced table: a script gives the extras, `drop-tables.json` the loot.
     * The bulk drop plugin adds them to the npc's table, so a script never needs an own copy of the OSRS loot for its charms.
     */
    private val extras = HashMap<Int, DropTableBuilder.() -> Unit>()

    fun registerExtras(
        table: DropTableBuilder.() -> Unit,
        vararg ids: Int,
    ) {
        ids.forEach { extras[it] = table }
    }

    /** [loot] with the extras of npc [id], or [loot] itself without extras. */
    fun withExtras(
        id: Int,
        loot: DropTableBuilder.() -> Unit,
    ): DropTableBuilder.() -> Unit {
        val extra = extras[id] ?: return loot
        return build {
            loot(this)
            extra(this)
        }
    }

    /**
     * Rolled item id -> the item this player gets instead: drops OSRS hands out in a fixed order (dark totem pieces). The table keeps
     * every piece as a line, so the drop viewer shows them all.
     */
    private val resolvers = HashMap<Int, (Player) -> Int>()

    fun registerInOrder(
        vararg items: Int,
        next: (Player) -> Int,
    ) {
        items.forEach { resolvers[it] = next }
    }

    /** Npcs whose script only gives extras: every one of them needs a data-sourced table. */
    fun extraIds(): Set<Int> = extras.keys.toSet()

    /** Every registered table id of [type] (the debug toolkit's `sweep drops` rolls each one). */
    fun tableIds(type: DropTableType = DropTableType.KILL): Set<Int> = tables[type]!!.keys.toSet() +
        if (type == DropTableType.KILL) gg.rsmod.plugins.content.scrolls.ClueNpcSources.npcIds else emptySet()

    /**
     * Whether a table is registered for [id], so data-sourced fallbacks can defer to hand-written ones.
     * A sourced clue roll is an extra, not a registered loot table: bulk registration must still supply the ordinary loot.
     */
    fun hasTable(
        id: Int,
        type: DropTableType = DropTableType.KILL,
    ): Boolean = tables[type]!!.containsKey(id)

    /** Wiki Drop table: wilderness uniques are pre-rolled; a successful roll replaces the main loot, not tertiaries. */
    fun mainReplacementTable(npcId: Int, tables: List<DropTable>): DropTable? =
        tables.firstOrNull { it.name == "pre_roll" } ?: tables.firstOrNull {
            it.name == "unique" && npcId in intArrayOf(
                gg.rsmod.plugins.api.cfg.Npcs.CALLISTO_OLD, gg.rsmod.plugins.api.cfg.Npcs.VETION_OLD,
                gg.rsmod.plugins.api.cfg.Npcs.VENENATIS_OSRS, gg.rsmod.plugins.api.cfg.Npcs.SPINDEL_OSRS, gg.rsmod.plugins.api.cfg.Npcs.ARTIO, gg.rsmod.plugins.api.cfg.Npcs.CALVARION,
            )
        }

    fun mainTableWeight(npcId: Int, tables: List<DropTable>, rate: Double): Double =
        mainReplacementTable(npcId, tables)?.let { 1.0 - lineChances(it, rate).sum() } ?: 1.0

    /** One shared pre-roll for a group boss; personal rolls must not roll this table again. */
    fun rollMainReplacement(player: Player, npcId: Int, rate: Double): List<Item> =
        tables(player, npcId)?.let { mainReplacementTable(npcId, it) }?.let { DropEntry.TableDrop(it).getDrop(rate) }.orEmpty()

    /**
     * Gets a drop for a player killing an NPC.
     */
    fun getDrop(
        world: World,
        player: Player,
        npcId: Int,
        tile: Tile,
        type: DropTableType = DropTableType.KILL,
    ) {
        try {
            val items = getDrop(player, npcId, type, killRate(player, type, npcId)) ?: run {
                gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "drop $type table $npcId for ${player.username}: no table" }
                return
            }
            // Debug toolkit: every roll with what it gave; an item id the cache does not have is a PROBLEM (invisible drop).
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) {
                "drop $type table $npcId for ${player.username} at ${tile.x},${tile.z}: ${items.joinToString(",") { "${it.id}x${it.amount}" }.ifEmpty { "nothing" }}"
            }
            items.filter { runCatching { world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, it.id) }.getOrNull() == null }.forEach {
                gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "drop table $npcId gave item ${it.id} which does not exist in the cache" }
            }
            giveDrop(world, player, npcId, tile, items, type)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("drop table", e)
        }
    }

    /** Hand out an already rolled reward, retaining ground ownership, Loot Tracker and Collection Log. */
    fun giveDrop(
        world: World,
        player: Player,
        npcId: Int,
        tile: Tile,
        items: List<Item>,
        type: DropTableType = DropTableType.KILL,
        allowLootShare: Boolean = true,
    ) {
        // DIARIES-OSRS Wilderness elite (OSRS Wiki): "Dragon bones from dragons killed in the Wilderness are now noted" (the KBD lair is
        // not Wilderness, so he is excluded as in OSRS).
        val items = if (type == DropTableType.KILL) {
            gg.rsmod.plugins.content.diaries.DiaryItems.notedDiaryDrops(player, npcId, tile, gg.rsmod.plugins.content.diaries.DiaryItems.wildyDragonBones(player, tile, items))
        } else items
        // Boss contribution rewards already have an owner; do not distribute them a second time.
        val sharers = if (type == DropTableType.KILL && allowLootShare) gg.rsmod.plugins.content.inter.friends.LootShare.sharers(player, tile) else null
        // RuneLite Loot Tracker: what each owner really received from this kill, one event per owner.
        val received = LinkedHashMap<Player, MutableList<Item>>()
        items.forEach { item ->
            if (sharers == null) {
                createDrop(world, item, tile, player)
                received.getOrPut(player) { mutableListOf() } += item
            } else {
                gg.rsmod.plugins.content.inter.friends.LootShare.share(world, player, sharers, item, tile) { shared, owner ->
                    createDrop(world, shared, tile, owner)
                    received.getOrPut(owner) { mutableListOf() } += shared
                }
            }
        }
        if (type == DropTableType.KILL) {
            // PROJECT48 SIGILS S-K5: the Deadman-only drop table (owner 22-11: tier 1/2/3 = 1/600, 1/1200, 1/2000 per kill, Prosperity x1.2).
            gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGlobalTable(player, npcId)?.let {
                createDrop(world, it, tile, player)
                received.getOrPut(player) { mutableListOf() } += it
            }
            // DROP-MELDINGEN: OSRS 'Valuable drop' / 'Untradeable drop' chat lines, to each owner for his own share.
            received.forEach { (owner, loot) -> loot.forEach { DropNotifications.notify(owner, it) } }
            received.forEach { (owner, loot) -> gg.rsmod.plugins.content.skills.summoning.BarrowsPetMoments.loot(owner, npcId, loot) }
            if (received.isEmpty()) received[player] = mutableListOf()
            received.forEach { (owner, loot) -> gg.rsmod.plugins.content.mechanics.hud.LootTracker.npcKill(owner, npcId, loot) }
            // N104: the Collection Log, with the kill count of the Drop Viewer entry this npc belongs to.
            received.forEach { (owner, loot) ->
                runCatching {
                    val source = gg.rsmod.plugins.content.quests.tab.DropSources.forNpc(owner, npcId)?.key
                    gg.rsmod.plugins.content.quests.tab.CollectionLog.record(owner, source, loot.map { it.id to it.amount })
                }.onFailure { gg.rsmod.game.model.Trace.crash("collection log", it) }
            }
        }
    }

    /**
     * The chance factor of a monster-kill roll for [player]: 2x for everybody (XP-DROPS-PER-BRACKET-2912, owner 2026-12-29), +1 at a boss with
     * the Trinket of fortuity. Every other roll (boxes, chests, pickpocketing, stalls and the bird-nest route, which calls
     * [getDrop] without a rate) stays 1x here; a chest the owner boosted has the factor in its own roll. See [lineRate] for charms and clues.
     */
    fun killRate(
        player: Player,
        type: DropTableType = DropTableType.KILL,
        /** Null is the existing boss/Barrows/custom-table API. Generic NPC kills must pass their actual id. */
        npcId: Int? = null,
    ): Double {
        if (type != DropTableType.KILL) return 1.0
        val trinkets = gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets
        return AnnihilationTier.DROP_RATE + if (npcId == null || trinkets.fortuityBoss(player, npcId)) trinkets.bonus(player) else 0.0
    }

    private val CHARMS = setOf(Items.GOLD_CHARM, Items.GREEN_CHARM, Items.CRIMSON_CHARM, Items.BLUE_CHARM)
    private val CLUE_SCROLLS: Set<Int> by lazy { ClueScrollTier.values().flatMapTo(HashSet()) { ClueOwnership.items(it) } }

    /**
     * XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29): the factor of one line of a kill roll at [rate] ([killRate]). A clue scroll keeps its OSRS chance,
     * also with the Trinket of fortuity; charms are 3x where the rest is 2x (4x where the trinket makes it 3x). At 1x everything is plain.
     */
    fun lineRate(drop: DropEntry, rate: Double): Double {
        if (rate <= 1.0) return rate
        val items = when (drop) {
            is DropEntry.ItemDrop -> listOf(drop.item.id)
            is DropEntry.ItemRangeDrop -> listOf(drop.item.id)
            is DropEntry.MultiDrop -> drop.items.map { it.id }
            else -> return rate
        }
        return when {
            items.any { it in CLUE_SCROLLS } -> 1.0
            items.all { it in CHARMS } -> rate + AnnihilationTier.CHARM_RATE - AnnihilationTier.DROP_RATE
            else -> rate
        }
    }

    /**
     * The chance of every line of [table] for one roll at [rate] (N100, owner 2026-10-18 VRAGEN 34 a = A, "zeldzaam eerst"): the
     * ONE function the roll ([boostedDrop]) and the Drop Viewer read. At 1x it is the plain slot share, as before; an explicit
     * `nothing` line is 0 (the remainder of the roll is nothing). See [DropBoost] for the boost.
     */
    fun lineChances(
        table: DropTable,
        rate: Double,
    ): DoubleArray {
        val entries = table.entries
        if (entries.isEmpty()) return DoubleArray(0)
        val denominator = maxOf(table.totalSlots, entries.last().index).toDouble()
        var previous = 0
        val base =
            DoubleArray(entries.size) { i ->
                val entry = entries[i]
                val share = (entry.index - previous) / denominator
                previous = entry.index
                if (entry.drop is DropEntry.NothingDrop) 0.0 else share
            }
        return DropBoost.chances(base, DoubleArray(entries.size) { lineRate(entries[it].drop, rate) })
    }

    /**
     * The built tables of [tableId] without rolling them (the Drop Viewer reads the chances from these), or null without a table.
     */
    fun tables(
        player: Player,
        tableId: Int,
        type: DropTableType = DropTableType.KILL,
    ): List<DropTable>? {
        val bldr = tables[type]!![tableId]
        if (bldr == null && !(type == DropTableType.KILL && gg.rsmod.plugins.content.scrolls.ClueNpcSources.has(tableId))) return null
        return try {
            val built = DropTableBuilder(player, prng).also {
                if (bldr != null) bldr(it)
                // ZORYA-ASCENSION (owner 23-11): the Archive items drop from the wilderness bosses, as an extra table.
                if (bldr != null && type == DropTableType.KILL) gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveDrops.addTo(it, tableId)
                // Champion's scrolls: 1/5,000 from every monster of a champion's race.
                if (bldr != null && type == DropTableType.KILL) gg.rsmod.plugins.content.activity.champions.ChampionScrolls.addTo(it, player, tableId)
            }.build()
            if (type == DropTableType.KILL) killTables(player, tableId, built) else built
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("drop viewer table $tableId", e)
            null
        }
    }

    /** The tables of a kill of [npcId] as the roll and the Drop Viewer both read them. */
    private fun killTables(player: Player, npcId: Int, built: List<DropTable>): List<DropTable> =
        DragonBones.twoPerKill(npcName(player, npcId), gg.rsmod.plugins.content.scrolls.ClueNpcSources.tables(player, npcId, built))

    private fun npcName(player: Player, npcId: Int): String =
        runCatching { player.world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.name }.getOrNull().orEmpty()

    /**
     * Creates a drop but only returns the values
     */
    fun getDrop(
        player: Player,
        tableId: Int,
        type: DropTableType = DropTableType.KILL,
        rate: Double = 1.0,
        replacementLoot: List<Item>? = null,
    ): MutableList<Item>? {
        val items = mutableListOf<Item>()

        val bldr = tables[type]!![tableId]
        if (bldr == null && !(type == DropTableType.KILL && gg.rsmod.plugins.content.scrolls.ClueNpcSources.has(tableId))) return null
        try {
            val built = DropTableBuilder(player, prng).also {
                if (bldr != null) bldr(it)
                // ZORYA-ASCENSION (owner 23-11): the Archive items drop from the wilderness bosses, as an extra table.
                if (bldr != null && type == DropTableType.KILL) gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveDrops.addTo(it, tableId)
                // Champion's scrolls: 1/5,000 from every monster of a champion's race.
                if (bldr != null && type == DropTableType.KILL) gg.rsmod.plugins.content.activity.champions.ChampionScrolls.addTo(it, player, tableId)
            }.build()
            val tables = if (type == DropTableType.KILL) killTables(player, tableId, built) else built

            val guaranteed = tables.firstOrNull { it.name == GUARANTEED_TABLE_NAME }
            val remaining = tables.filterNot { it.name == GUARANTEED_TABLE_NAME }
            if (guaranteed != null) {
                // N108 (2026-10-24): every guaranteed line drops - also a quantity range ("1-6") and a multi line; before, only
                // fixed amounts did, so the bulk tables' ranged always-drops (e.g. npc 1831's 1-6) never came.
                items.addAll(guaranteedItems(guaranteed))
            }

            val replacement = mainReplacementTable(tableId, remaining)
            val unique = replacementLoot ?: replacement?.let { DropEntry.TableDrop(it).getDrop(rate) }.orEmpty()
            items.addAll(unique)
            // The builder stores tables in a HashMap: explicitly order this dependent pair.
            val longBone = remaining.firstOrNull { it.name == "long_bone" }
            if (longBone != null) items.addAll(DropEntry.TableDrop(longBone).getDrop(rate))
            val remainingTables = remaining.filter { it !== replacement && it !== longBone && (it.name != "main" || unique.isEmpty()) }.map { DropEntry.TableDrop(it) }
            remainingTables.forEach { entry ->
                // Mod Ash / Wiki Long bone: the 1/5000 curved roll only happens after the long-bone roll fails.
                if (entry.table.name != "curved_bone" || items.none { it.id == gg.rsmod.plugins.api.cfg.Items.LONG_BONE }) {
                    items.addAll(entry.getDrop(rate))
                }
            }
            // Caskets do not block clues; bank, grave and Death's Office do. Filter
            // the rolled clue without rerolling the other loot or changing its rate.
            val clueAdjusted = gg.rsmod.plugins.content.scrolls.ClueAcquisition.transform(player, items)
            items.clear()
            items.addAll(clueAdjusted.map { rolled -> resolvers[rolled.id]?.let { Item(it(player), rolled.amount) } ?: rolled })
            if (type == DropTableType.KILL) items.addAll(gg.rsmod.plugins.content.scrolls.ClueNpcSources.roll(player, tableId))
            val allowed = gg.rsmod.plugins.content.activity.champions.ChampionScrolls.filter(player, items)
            // Fist of Guthix herb gloves: half of the other herbs become the herb of the gloves.
            if (type == DropTableType.KILL) return gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.herbs(player, allowed).toMutableList()
            if (allowed.size != items.size) return allowed.toMutableList()
            return items
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("drop table", e)
        }
        return null
    }

    /** What a guaranteed table hands out on every kill (fixed amounts, a rolled amount of a range, every item of a multi line). */
    fun guaranteedItems(table: DropTable): List<Item> =
        table.entries.flatMap { entry ->
            when (val drop = entry.drop) {
                is DropEntry.ItemDrop -> listOf(drop.item)
                is DropEntry.ItemRangeDrop -> listOf(drop.getDrop())
                is DropEntry.MultiDrop -> drop.getDrop()
                else -> emptyList()
            }
        }

    /**
     * Gets a drop from a table and adds to the players inventory
     */
    fun createDropInventory(
        player: Player,
        tableId: Int,
        type: DropTableType = DropTableType.KILL,
    ): MutableList<Item>? {
        return try {
            val drops = getDrop(player, tableId, type)
            drops?.forEach { item ->
                if (gg.rsmod.plugins.content.skills.mining.MiningBags.storeGem(player, item.id, item.amount) >= item.amount) return@forEach // stolen gems, open gem bag
                if (player.inventory.hasFreeSpace() ||
                    player.inventory.contains(item.id) &&
                    item.getDef(player.world.definitions).stackable
                ) {
                    player.inventory.add(item)
                    return@forEach
                }
                val groundItem = GroundItem(item.id, item.amount, player.tile, player)
                player.world.spawn(groundItem)
            }
            drops
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("drop table", e)
            null
        }
    }

    fun hasInventorySpaceForAnyDrop(
        player: Player,
        tableId: Int,
        type: DropTableType,
    ): Boolean? {
        val bldr = tables[type]!![tableId] ?: return null
        return try {
            val table = DropTableBuilder(player, prng).apply(bldr)
            val tables = table.tables.entries.map { it.value }
            val count = tables.sumOf { requiredInventorySpacesToReceiveDrop(player, it) }
            count <= player.inventory.freeSlotCount
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("drop table", e)
            null
        }
    }

    private fun requiredInventorySpacesToReceiveDrop(
        player: Player,
        table: DropTable,
    ): Int {
        if (table.name == GUARANTEED_TABLE_NAME) {
            // For every drop in the guaranteed table, count the items that are not stackable, and the items
            // that are stackable but not yet in the inventory
            return guaranteedItems(table)
                .map { it.id }
                .count(player.inventory::requiresFreeSlotToAdd)
        }

        // For the non-guaranteed tables, at most one item can be dropped. As soon as one item is found that
        // requires inventory space, 1 can be returned
        for (entry in table.entries) {
            val required =
                when (val drop = entry.drop) {
                    is DropEntry.NothingDrop -> 0
                    is DropEntry.MultiDrop -> {
                        drop.items
                            .map {
                                if (player.inventory.requiresFreeSlotToAdd(it.id)) {
                                    1
                                } else {
                                    0
                                }
                            }.sum()
                    }
                    is DropEntry.ItemRangeDrop -> if (player.inventory.requiresFreeSlotToAdd(drop.item.id)) 1 else 0
                    is DropEntry.ItemDrop -> if (player.inventory.requiresFreeSlotToAdd(drop.item.id)) 1 else 0
                    is DropEntry.TableDrop -> requiredInventorySpacesToReceiveDrop(player, drop.table)
                }

            if (required > 0) {
                return required
            }
        }

        return 0
    }

    /**
     * Gets a drop from a table. This operates recursively on
     * nested tables.
     */
    private fun DropEntry.TableDrop.getDrop(rate: Double = 1.0): List<Item> {
        val entries = table.entries
        if (entries.isEmpty()) {
            return emptyList()
        }
        if (rate > 1.0) return boostedDrop(rate)
        // The roll denominator is the table size the script declared with `total(n)`. Slots the
        // script never filled are a chance of nothing - that is what `total(1024)` with a few rare
        // items has always meant, and the builder's own "N total slots, but M were used" check
        // proves it expected the two to agree. Until now the declared total was validated and then
        // thrown away and the roll used `entries.last().index` (the OCCUPIED slots), so an
        // under-filled table handed out its drops far more often than written: a table declaring
        // 1024 slots but filling 280 rolled one-in-280, roughly 3.7x too common, and never rolled
        // nothing at all. A table that over-fills its declared total still rolls against the
        // occupied count, so none of its entries becomes unreachable.
        val occupied = entries.last().index
        val idx = prng.nextInt(maxOf(table.totalSlots, occupied))
        // An index inside the declared-but-unfilled tail is the "nothing" remainder.
        val entry = entries.firstOrNull { it.index > idx } ?: return emptyList()

        return when (val drop = entry.drop) {
            is DropEntry.NothingDrop -> emptyList()
            is DropEntry.ItemDrop -> listOf(drop.item)
            is DropEntry.MultiDrop -> drop.getDrop()
            is DropEntry.TableDrop -> (1..drop.rolls).flatMap { drop.getDrop() }
            is DropEntry.ItemRangeDrop -> listOf(drop.getDrop())
        }
    }

    /**
     * N100, owner 2026-10-18 (VRAGEN 34 a = A "zeldzaam eerst"): at [rate] > 1 the roll is still ONE pick from the table, but the
     * chances are [lineChances] - the rarest lines get rate x their chance, the common ones give way a little ([DropBoost]).
     * Quantities are unchanged. A nested table is entered with its boosted chance and then rolled at 1x, so its items get the
     * factor exactly once (never rate x rate). Donor: Void DropTable.roll(multiplier) (engine/.../drop/DropTable.kt:29-44: the
     * factor sits in the roll, the caller passes it; rarest-first order :46-49).
     */
    private fun DropEntry.TableDrop.boostedDrop(rate: Double): List<Item> {
        val chances = lineChances(table, rate)
        val at = DropBoost.pick(chances, prng.nextDouble())
        if (at < 0) return emptyList()
        return when (val drop = table.entries[at].drop) {
            is DropEntry.ItemDrop -> listOf(drop.item)
            is DropEntry.MultiDrop -> drop.getDrop()
            is DropEntry.TableDrop -> (1..drop.rolls).flatMap { drop.getDrop() }
            is DropEntry.ItemRangeDrop -> listOf(drop.getDrop())
            DropEntry.NothingDrop -> emptyList()
        }
    }

    /**
     * Where loot or ammunition for [owner] lands: on [tile], or under the owner's feet when nobody can stand there (owner 1-1-2027: arrows
     * "die in de water bleven" at the Kraken; the same for spinolyps, waterfiends, birds over the water and monsters on a rock).
     */
    fun landing(world: World, tile: Tile, owner: Pawn?): Tile =
        if (owner is Player && world.collision.isClosedOff(tile)) Tile(owner.tile) else tile

    /**
     * Creates a dropped item.
     *
     * @param item   The item to drop.
     * @param player The player getting the loot (or null).
     * @param l      The location of the NPC dropping the loot.
     */
    private fun createDrop(
        world: World,
        item: Item,
        tile: Tile,
        owner: Pawn,
    ) {
        @Suppress("NAME_SHADOWING")
        val tile = landing(world, tile, owner)
        @Suppress("NAME_SHADOWING")
        val item = gg.rsmod.plugins.content.items.books.MyNotes.dropped(item) { world.random(it) }
        val def = world.definitions.get(ItemDef::class.java, item.id)
        // PROJECT48 S21 Sigil of Devotion: dropped bones are buried, ashes scattered at once.
        if (owner is Player && gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.devotion(owner, item)) return
        if (owner is Player && gg.rsmod.plugins.content.mechanics.deadman.items.AshSanctifier.purify(owner, item)) return
        if (owner is Player && gg.rsmod.plugins.content.skills.prayer.burying.Bonecrusher.crush(owner, item)) return
        // PROJECT48 I-A07 / I-A08: an open herb sack / seed box takes the grimy herbs / seeds that drop (what does not fit drops as usual).
        if (owner is Player) {
            val stored = gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.autoStore(owner, item.id, item.amount)
            if (stored > 0) {
                if (stored < item.amount) createDrop(world, Item(item.id, item.amount - stored), tile, owner)
                return
            }
            // Owner 2026-12-26 "ja bouw alle 5": the macaw picks up herbs (Darkan).
            val picked = gg.rsmod.plugins.content.skills.summoning.BeastOfBurden.macawCollects(owner, item.id, item.amount)
            if (picked > 0) {
                owner.filterableMessage("Your macaw picks up the ${def.name.lowercase()} from the ground.")
                if (picked < item.amount) world.spawn(GroundItem(item.id, item.amount - picked, tile, owner))
                return
            }
        }
        if (owner is Player && gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.collectDrop(owner, item, gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.valueOfDrop(owner, item))) return
        if (def.stackable) {
            val ground = GroundItem(item.id, item.amount, tile, owner as Player)
            gg.rsmod.plugins.content.scrolls.ClueGroundItems.configure(ground)
            world.spawn(ground)
        }
        else {
            // One entity per item (cbefbb361), each owned by the killer like a stackable drop: the split lost the owner, so
            // non-stackable loot (armour, weapons) was public to every player the moment it landed.
            for (i in 0 until item.amount) {
                val ground = GroundItem(item.id, 1, tile, owner as? Player)
                gg.rsmod.plugins.content.scrolls.ClueGroundItems.configure(ground)
                world.spawn(ground)
            }
        }
    }
}

/**
 * Marks a builder.
 */
@DslMarker
private annotation class BuilderDslMarker

/**
 * A DSL that assists in creating drop tables.
 * @param player    The player who killed the NPC.
 * @param npc       The NPC instance.
 * @param prng      The PRNG instance.
 */
@BuilderDslMarker
class DropTableBuilder(
    val player: Player,
    private val prng: SecureRandom,
) {
    /**
     * The tables that have been constructed.
     */
    val tables = hashMapOf<String, DropTable>()

    /**
     * Builds a table where items inside will *always* be dropped.
     */
    fun guaranteed(builder: TableBuilder.() -> Unit) = table(GUARANTEED_TABLE_NAME, builder)

    /**
     * A helper function for building a singular table.
     */
    fun main(builder: TableBuilder.() -> Unit) = table("main", builder)

    /**
     * Builds a table with a specified name.
     * @param name  The name of the table.
     */
    fun table(
        name: String,
        builder: TableBuilder.() -> Unit,
    ) {
        val bldr = TableBuilder(player, prng, name).apply(builder)
        val table = bldr.build()
        tables[name.lowercase()] = table
    }

    /**
     * Builds the drop tables.
     */
    internal fun build(): List<DropTable> {
        return tables.values.toList()
    }
}

/**
 * A DSL that assists in creating drop tables.
 * @param player    The player who killed the NPC.
 * @param npc       The NPC instance.
 * @param prng      The PRNG instance.
 * @param name      The name of the table.
 */
@BuilderDslMarker
class TableBuilder(
    val player: Player,
    val prng: SecureRandom,
    val name: String? = null,
) {
    /**
     * The total number of slots.
     */
    private var totalSlots = if (name == GUARANTEED_TABLE_NAME) 128 else 0

    /**
     * The number of occupied slots.
     */
    private var occupiedSlots = 0

    /**
     * The drop entries for this table.
     */
    private var entries = mutableListOf<Entry>()

    /**
     * Specifies the total number of slots for this drop table.
     * @param total The total number of slots.
     */
    fun total(total: Int) {
        totalSlots = total
    }

    /**
     * Adds an item to be dropped.
     * @param name      The name of the item.
     * @param quantity  The quantity of the item to drop.
     * @param slots     The number of slots this drop should occupy in the table.
     */
    fun obj(
        id: Int,
        quantity: Int = 1,
        slots: Int = 1,
    ) {
        val item = Item(id, quantity)

        occupiedSlots += slots
        entries.add(Entry(occupiedSlots, DropEntry.ItemDrop(item)))
    }

    fun obj(
        id: Int,
        quantityRange: IntRange,
        slots: Int = 1,
        step: Int = 1,
    ) {
        val item = Item(id, quantityRange.first)

        occupiedSlots += slots
        entries.add(Entry(occupiedSlots, DropEntry.ItemRangeDrop(item, quantityRange, step)))
    }

    fun objs(
        vararg item: Item,
        slots: Int = 1,
    ) {
        occupiedSlots += slots
        entries.add(Entry(occupiedSlots, DropEntry.MultiDrop(*item)))
    }

    /**
     * Adds a table to be dropped.
     * @param table The table.
     * @param slots The number of slots this table occupies.
     */
    fun table(
        table: DropTableBuilder.() -> Unit,
        slots: Int = 1,
        label: String? = DropTableNames.of(table),
        /** N614: rolls of the nested table per hit (OSRS Nechryael rare seed table = 2). */
        rolls: Int = 1,
        /** One roll that gives this many of whatever it lands on (OSRS Sarachnis: 3 of the same rare seed), where [rolls] picks again each time. */
        quantity: Int = 1,
    ) {
        val tab =
            DropTableBuilder(player, prng)
                .apply(table)
                .build()
                .first()
                .times(quantity)

        occupiedSlots += slots
        entries.add(Entry(occupiedSlots, DropEntry.TableDrop(tab, label, rolls)))
    }

    /** This table with every amount multiplied by [quantity]; the chances stay as they are. */
    private fun DropTable.times(quantity: Int): DropTable {
        if (quantity == 1) return this
        fun Item.more() = Item(this, amount * quantity)
        return copy(
            entries =
                entries.map { entry ->
                    val drop =
                        when (val d = entry.drop) {
                            is DropEntry.ItemDrop -> DropEntry.ItemDrop(d.item.more())
                            is DropEntry.MultiDrop -> DropEntry.MultiDrop(*d.items.map { it.more() }.toTypedArray())
                            is DropEntry.ItemRangeDrop ->
                                DropEntry.ItemRangeDrop(d.item, d.quantityRange.first * quantity..d.quantityRange.last * quantity, d.step * quantity)
                            is DropEntry.TableDrop -> DropEntry.TableDrop(d.table.times(quantity), d.label, d.rolls)
                            DropEntry.NothingDrop -> d
                        }
                    entry.copy(drop = drop)
                }.toTypedArray(),
        )
    }

    /**
     * Adds a chance to drop nothing.
     * @param slots The number of slots.
     */
    fun nothing(slots: Int) {
        occupiedSlots += slots
        entries.add(Entry(occupiedSlots, DropEntry.NothingDrop))
    }

    /**
     * Builds this drop table.
     */
    internal fun build(): DropTable {
        if (occupiedSlots != totalSlots && name != GUARANTEED_TABLE_NAME) {
            // The declared total is NOT the roll denominator - `DropEntry.TableDrop.getDrop` rolls
            // against `entries.last().index`, i.e. the occupied slots - so a mismatch silently
            // changes every rate in this table. The old message named neither the table nor its
            // contents, which made the boot warning unactionable; the sampled item ids identify it.
            val sample =
                entries
                    .mapNotNull { entry ->
                        when (val drop = entry.drop) {
                            is DropEntry.ItemDrop -> drop.item.id
                            is DropEntry.ItemRangeDrop -> drop.item.id
                            is DropEntry.MultiDrop -> drop.items.firstOrNull()?.id
                            else -> null
                        }
                    }.take(5)
            if (occupiedSlots > totalSlots) {
                // The declared total is too small to hold what the table contains, so it cannot be
                // the denominator; the occupied count is used instead and the written rates are
                // diluted. Only the script can say which number is the right one.
                logger.warn(
                    "Drop table '${name ?: "unnamed"}' declares $totalSlots slots but fills $occupiedSlots; " +
                        "the declared total is too small and is ignored, so every rate in it is diluted. Item ids: $sample.",
                )
            } else {
                // Under-filled is legitimate and now behaves as written: the unfilled slots are the
                // table's chance of dropping nothing. Logged at debug only, as a sanity aid.
                logger.debug(
                    "Drop table '${name ?: "unnamed"}' fills $occupiedSlots of $totalSlots slots; " +
                        "the remaining ${totalSlots - occupiedSlots} are its chance of nothing. Item ids: $sample.",
                )
            }
        }

        return DropTable(name, entries.toTypedArray(), totalSlots)
    }

    data class Entry(
        val index: Int,
        val drop: DropEntry,
    )

    companion object : KLogging()
}
