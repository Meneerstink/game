package gg.rsmod.plugins.content.activity.party_room

import com.fasterxml.jackson.databind.ObjectMapper
import getInterfaceHash
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.exchange.GePrice
import gg.rsmod.plugins.content.mechanics.ownership.HeldItems
import gg.rsmod.util.io.AtomicFiles
import gg.rsmod.util.io.SharedDataFiles
import java.io.File

/**
 * The Falador Party Room (audit 30-12: Party Pete explains the lever and the chest, and both did nothing).
 *
 * OSRS Wiki "Falador Party Room": the chest holds 216 items that cannot be taken out again; the lever costs 1,000 coins for the
 * balloons and 500 for the dancing knights; popping a balloon may yield an item from the chest; the people of Falador shout about it
 * once the chest is worth 76,000 coins. Screens 647/648, balloons, song and places: Darkan PartyRoom.java / Balloon.java.
 *
 * Ours on top of the donor: what is still in a balloon when it blows away goes back into the chest (the donor lost it), and the chest
 * is kept over a restart.
 */
object PartyRoom {
    const val CHEST_INTERFACE = 647
    const val SIDE_INTERFACE = 648
    const val ACCEPT = 21
    const val STORED = 23
    const val DROPPING = 24
    const val DEPOSIT = 25

    private const val STORED_KEY = 529
    private const val DROPPING_KEY = 91
    private const val DEPOSIT_KEY = 92
    private const val INVENTORY_KEY = 93

    const val CHEST_SIZE = 216
    const val DEPOSIT_SIZE = 8
    const val BALLOON_PRICE = 1_000
    const val KNIGHTS_PRICE = 500
    const val SHOUT_VALUE = 76_000L

    /** The time to get there after the lever; how long a balloon stays. */
    const val COUNTDOWN = 100
    const val BALLOON_TICKS = 200
    private const val SHOUT_EVERY = 15

    val BALLOONS = Objs.PARTY_BALLOON..Objs.PARTY_BALLOON_122

    /** A burst balloon is the same colour eight numbers up. */
    const val BURST = 8
    private const val STAMP = 794

    val SONG = listOf(
        "We're the knights of the party room", "We dance round and round like a loon", "Quite often we like to sing", "Unfortunately we make a din",
        "We're the knights of the party room", "Do you like our helmet plumes?", "Everyone's happy now we can move", "Like a party animal in the groove",
    )

    private val DEPOSIT_ATTR = AttributeKey<ItemContainer>()

    /** What lies in the chest, and what the balloons of this party hold. */
    class Chest(definitions: DefinitionSet, private val file: File?) {
        val stored = ItemContainer(definitions, CHEST_SIZE, ContainerStackType.NORMAL)
        val dropping = ItemContainer(definitions, CHEST_SIZE, ContainerStackType.NORMAL)

        /** The balloons that hang there, with what is inside. */
        val balloons = HashMap<Tile, Item?>()

        init {
            if (file != null && file.exists() && file.length() > 0) {
                ObjectMapper().readTree(file).forEach { row -> stored.add(row["item"].asInt(), row["amount"].asInt()) }
            }
        }

        /** Moves all of [from] into the chest, whole stacks at a time; false when something did not fit. */
        fun accept(from: ItemContainer): Boolean {
            for (slot in 0 until from.capacity) {
                val item = from[slot] ?: continue
                from.moveEach(stored, item.id, item.amount, startSlot = slot)
            }
            save()
            return from.isEmpty
        }

        /** The lever: everything in the chest hangs in the air now. */
        fun release() {
            for (slot in 0 until stored.capacity) {
                val item = stored[slot] ?: continue
                stored.moveEach(dropping, item.id, item.amount, startSlot = slot)
            }
        }

        /** Hands the items out over [tiles], one each; there are never more balloons with an item than items. */
        fun fill(tiles: List<Tile>) {
            val items = dropping.rawItems.filterNotNull()
            dropping.removeAll()
            tiles.forEachIndexed { i, tile -> balloons[tile] = items.getOrNull(i) }
            items.drop(tiles.size).forEach(::back)
            save()
        }

        /** What was in the balloon on [tile]; gone from the party, so also from the file. */
        fun pop(tile: Tile): Item? {
            val item = balloons.remove(tile)
            if (item != null) save()
            return item
        }

        /** The party is over: what nobody burst goes back into the chest. */
        fun end() {
            balloons.values.filterNotNull().forEach(::back)
            balloons.clear()
            save()
        }

        /** Back into the chest; when others filled it meanwhile it waits for the next balloons. */
        private fun back(item: Item) {
            if (!stored.addPreservingAttr(item).hasSucceeded()) dropping.addPreservingAttr(item)
        }

        /** Everything that is still the chest's, so a restart in the middle of a party loses nothing. */
        fun save() {
            val file = file ?: return
            val all = stored.rawItems.filterNotNull() + dropping.rawItems.filterNotNull() + balloons.values.filterNotNull()
            AtomicFiles.writeText(file, ObjectMapper().writeValueAsString(all.map { mapOf("item" to it.id, "amount" to it.amount) }))
        }
    }

    private var chest: Chest? = null
    private var busy = false
    private var dancing = false

    fun chest(world: World): Chest =
        chest ?: Chest(world.definitions, SharedDataFiles.of(RspsPaths.data("party_room.json"))).also { chest = it }

    fun value(world: World, items: ItemContainer): Long = items.rawItems.sumOf { GePrice.stack(world, it) }

    // The chest

    fun open(player: Player) {
        if (player.attr.has(DEPOSIT_ATTR)) return
        player.attr[DEPOSIT_ATTR] = HeldItems.open(player, HeldItems.PARTY_ROOM)
        player.openInterface(CHEST_INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(SIDE_INTERFACE, InterfaceDestination.TAB_AREA)
        // Ops 1-5 and 10 (Examine) on the backpack; op 1 and 10 on the chest.
        player.setInterfaceEvents(SIDE_INTERFACE, 0, 0 until 28, 1086)
        for ((component, slots) in listOf(STORED to CHEST_SIZE, DROPPING to CHEST_SIZE, DEPOSIT to DEPOSIT_SIZE)) {
            player.setInterfaceEvents(CHEST_INTERFACE, component, 0 until slots, 1026)
        }
        player.runClientScript(
            INTERFACE_INV_INIT_BIG, SIDE_INTERFACE.getInterfaceHash(), INVENTORY_KEY, 4, 7, 0, -1,
            "Deposit", "Deposit-5", "Deposit-10", "Deposit-All", "Deposit-X",
        )
        grid(player, STORED, STORED_KEY, 6, 36, "Value")
        grid(player, DROPPING, DROPPING_KEY, 6, 36, "Value")
        grid(player, DEPOSIT, DEPOSIT_KEY, 8, 1, "Withdraw")
        player.inventory.dirty = true
        refresh(player)
    }

    private fun grid(player: Player, component: Int, key: Int, columns: Int, rows: Int, option: String) =
        player.runClientScript(INTERFACE_INV_INIT_BIG, CHEST_INTERFACE.getInterfaceHash(component), key, columns, rows, 0, -1, option, "", "", "", "")

    fun isOpen(player: Player): Boolean = player.attr.has(DEPOSIT_ATTR)

    fun offered(player: Player): ItemContainer? = player.attr[DEPOSIT_ATTR]

    fun refresh(player: Player) {
        val offered = offered(player) ?: return
        val chest = chest(player.world)
        player.sendItemContainer(STORED_KEY, chest.stored)
        player.sendItemContainer(DROPPING_KEY, chest.dropping)
        player.sendItemContainer(DEPOSIT_KEY, offered)
    }

    private fun refreshAll(world: World) = world.players.forEach { if (isOpen(it)) refresh(it) }

    fun deposit(player: Player, slot: Int, amount: Int) {
        val offered = offered(player) ?: return
        val item = player.inventory[slot] ?: return
        val plain = item.toUnnoted(player.world.definitions).id
        if (item.attr.isNotEmpty() || player.world.definitions.getNullable(ItemDef::class.java, plain)?.tradeable != true) {
            player.message("You can't deposit that.")
            return
        }
        val count = minOf(amount, player.inventory.getItemCount(item.id))
        if (count <= 0) return
        if (player.inventory.moveEach(offered, item.id, count, startSlot = slot).moved < count) {
            player.message("Please deposit or withdraw some items before putting more in.")
        }
        refresh(player)
    }

    fun withdraw(player: Player, slot: Int) {
        val offered = offered(player) ?: return
        val item = offered[slot] ?: return
        if (offered.moveEach(player.inventory, item.id, item.amount, startSlot = slot).moved < item.amount) {
            player.message("You don't have enough space in your inventory.")
        }
        refresh(player)
    }

    fun accept(player: Player) {
        val offered = offered(player) ?: return
        if (offered.isEmpty) return
        if (!chest(player.world).accept(offered)) player.message("There was not enough room in the chest for all those items.")
        // The chest is on disk now; the player too, or a crash before the autosave leaves the items with both.
        player.persistNow()
        refreshAll(player.world)
    }

    /** Every way out of the screen: what was not accepted yet is still the player's. */
    fun close(player: Player) {
        val offered = player.attr[DEPOSIT_ATTR] ?: return
        player.attr.remove(DEPOSIT_ATTR)
        offered.rawItems.filterNotNull().forEach { giveOrDrop(player, it) }
        offered.removeAll()
        player.closeInterface(SIDE_INTERFACE)
        player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
        player.inventory.dirty = true
    }

    // The lever

    private fun pay(player: Player, price: Int): Boolean {
        if (player.inventory.remove(Items.COINS_995, price, assureFullRemoval = true).hasSucceeded()) return true
        player.message("You need ${"%,d".format(java.util.Locale.US, price)} coins for that.")
        return false
    }

    fun balloonBonanza(player: Player) {
        if (busy) {
            player.message("Please wait for the previous party to end.")
            return
        }
        if (!pay(player, BALLOON_PRICE)) return
        busy = true
        val world = player.world
        val chest = chest(world)
        chest.release()
        refreshAll(world)
        val shout = value(world, chest.dropping) >= SHOUT_VALUE
        // An empty chest only has balloons: nobody has to travel for them.
        val wait = if (chest.dropping.isEmpty) 5 else COUNTDOWN
        world.queue {
            for (tick in 0 until wait) {
                if (shout && tick % SHOUT_EVERY == 0) shout(world, "Quick! Get to the party room!")
                wait(1)
            }
            val tiles = freeTiles(world).shuffled(java.util.Random(world.random(Int.MAX_VALUE - 1).toLong()))
            chest.fill(tiles)
            refreshAll(world)
            tiles.forEach { world.spawn(DynamicObject(world.random(BALLOONS), 10, 0, it)) }
            wait(BALLOON_TICKS)
            tiles.forEach { tile -> balloonAt(world, tile)?.let { world.remove(it) } }
            chest.end()
            refreshAll(world)
            busy = false
        }
    }

    /** The floor of the hall, without the table the knights dance on. */
    private fun freeTiles(world: World): List<Tile> =
        (3038..3053).flatMap { x -> (3373..3383).map { z -> Tile(x, z, 0) } }
            .filterNot { it.z == 3378 && it.x in 3042..3049 }
            .filter { !world.collision.isClipped(it) && world.getObject(it, ObjectType.INTERACTABLE) == null }

    private fun balloonAt(world: World, tile: Tile) = world.getObject(tile, ObjectType.INTERACTABLE)?.takeIf { it.id in BALLOONS }

    private fun shout(world: World, line: String) =
        world.npcs.forEach { npc ->
            if (npc.tile.height == 0 && npc.tile.x in 2940..3070 && npc.tile.z in 3310..3395 && (npc.id == Npcs.PARTY_PETE || npc.def.name in setOf("Banker", "Guard"))) {
                npc.forceChat(line)
            }
        }

    fun burst(player: Player, obj: gg.rsmod.game.model.entity.GameObject) {
        val world = player.world
        if (!world.isSpawned(obj)) return
        val item = chest(world).pop(obj.tile)
        world.remove(obj)
        world.spawnTemporaryObject(DynamicObject(obj.id + BURST, obj.type, obj.rot, obj.tile), 2)
        player.animate(STAMP)
        if (item != null) world.spawn(GroundItem(item, obj.tile, player))
    }

    fun nightlyDance(player: Player) {
        if (dancing) {
            player.message("The knights are already dancing.")
            return
        }
        if (!pay(player, KNIGHTS_PRICE)) return
        dancing = true
        val world = player.world
        val knights = (0 until 6).map { Npc(Npcs.KNIGHT, Tile(3043 + it, 3378, 0), world) }
        knights.forEach { it.respawns = false; world.spawn(it) }
        world.queue {
            for (line in SONG) {
                knights[2].forceChat(line)
                wait(3)
            }
            knights.forEach { world.remove(it) }
            dancing = false
        }
    }
}
