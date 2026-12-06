package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.pvp.BankSecurity

/**
 * The demon butler (owner 2026-10-10 night run: free - no wage - called like OSRS; fetches planks from the bank, takes items to the
 * bank and un-notes planks). Ported from Darkan (`ServantNPC.requestType`, `ServantHouseD`, `ItemOnServantD`, `HouseServants`
 * DEMON_BUTLER: 26 items a trip, a 12-tick trip, `HouseConstants.BANKABLE_ITEMS`) with Darkan's lines; no wage, no
 * cooking (the house has no kitchen). CONSTRUCTION-99 (2026-11-26): logs used on him go to the sawmill for the operator's fee
 * ([SAWMILL]; logs and coins leave at once, the planks come back like un-noted planks - to the bank if the owner left).
 *
 * He waits in the dining room; the dining room's bell-pull calls him to the owner (OSRS; the rev-667 House Options panel has no
 * "Call Servant" button). A trip takes him out of the house for [TRIP_TICKS]: deposits leave the inventory at once (the bank's
 * own [Bank.deposit], so the Deadman deposit rules apply), fetched items arrive when he returns, un-noted planks too - and if the
 * owner logs out before that, the un-noted planks go to the bank instead, so nothing is lost or doubled.
 *
 * Deadman (handoff 9b): he is a bank, so [BankSecurity.denyBank] refuses a skulled player exactly like a bank in a guarded area.
 */
object PohServant {
    const val NPC = Npcs.DEMON_BUTLER
    const val CAPACITY = 26
    const val TRIP_TICKS = 12

    /** Darkan `HouseConstants.BANKABLE_ITEMS`. */
    val FETCHABLE =
        listOf(
            Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK, Items.SOFT_CLAY, Items.LIMESTONE_BRICK,
            Items.STEEL_BAR, Items.BOLT_OF_CLOTH, Items.GOLD_LEAF, Items.MARBLE_BLOCK, Items.MAGIC_STONE,
        )

    /**
     * CON99-BUTLER-ALLES-BANK (owner 28-11 'major bug ... dmm', choice 'alleen Construction'): OSRS lets a servant bank any item,
     * on this Deadman server that is a free safe bank in the house - he only takes building materials (what he fetches) and logs.
     */
    fun bankable(unnoted: Int): Boolean = unnoted in FETCHABLE || unnoted in SAWMILL

    /** The planks he un-notes (OSRS: a servant un-notes planks used on him). */
    val PLANKS = setOf(Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK)

    /**
     * Logs the butler takes to the sawmill -> (plank, fee per plank): the Sawmill operator's own fees (OSRS Wiki 'Sawmill' and
     * 'Demon butler': the servant charges the usual sawmill fee; Darkan `ItemOnServantD` "Take it to the sawmill.").
     */
    val SAWMILL = mapOf(
        Items.LOGS to (Items.PLANK to 100),
        Items.OAK_LOGS to (Items.OAK_PLANK to 250),
        Items.TEAK_LOGS to (Items.TEAK_PLANK to 500),
        Items.MAHOGANY_LOGS to (Items.MAHOGANY_PLANK to 1500),
    )

    enum class Kind { FETCH, DEPOSIT, UNNOTE, SAWMILL }

    data class Trip(val kind: Kind, val item: Int, val amount: Int)

    private val SERVANT_ATTR = AttributeKey<Npc>()
    val TRIP_ATTR = AttributeKey<Trip>()
    val TRIP_TIMER = TimerKey()

    /**
     * CON99-BUTLER-VERLIES 27-11: the errand also goes into the save ("KIND,item,amount"). A logout settles it before the save
     * ([settleAway] in on_logout), but a server shutdown saves every player without the logout hooks - the planks had already
     * left the inventory and the in-memory [TRIP_ATTR] was lost with them. The save now holds the trip next to that same
     * inventory, and the next login settles it once ([settleSaved]).
     */
    val TRIP_SAVED = AttributeKey<String>(persistenceKey = "poh_servant_trip_v1")

    private fun begin(
        player: Player,
        trip: Trip,
    ) {
        player.attr[TRIP_ATTR] = trip
        player.attr[TRIP_SAVED] = "${trip.kind.name},${trip.item},${trip.amount}"
    }

    /** Login: an errand still in the save (the server stopped during it) is settled exactly once, like a logout would have. */
    fun settleSaved(player: Player) {
        val saved = player.attr[TRIP_SAVED] ?: return
        player.attr.remove(TRIP_SAVED)
        if (player.attr.has(TRIP_ATTR)) return
        val parts = saved.split(',')
        val kind = parts.getOrNull(0)?.let { name -> Kind.values().firstOrNull { it.name == name } } ?: return
        val item = parts.getOrNull(1)?.toIntOrNull() ?: return
        val amount = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..CAPACITY } ?: return
        settleAway(player, Trip(kind, item, amount))
    }
    /** The last fetch request, item shl 8 or amount (a plain number: a persisted Pair does not survive the save, 2026-10-10). */
    private val LAST_FETCH_ATTR = AttributeKey<Int>(persistenceKey = "poh_servant_last_fetch_v2")

    private fun lastFetch(player: Player): Pair<Int, Int>? = player.attr[LAST_FETCH_ATTR]?.let { (it ushr 8) to (it and 0xFF) }

    private fun owns(
        player: Player,
        npc: Npc,
    ): Boolean = player.attr[SERVANT_ATTR] === npc

    fun servantOf(player: Player): Npc? =
        player.attr[SERVANT_ATTR]?.takeIf { it.isSpawned() && player.world.instanceAllocator.getMap(it.tile)?.area?.contains(player.tile) == true }

    /** Spawned with the dummy once the owner is inside the house it was built for. */
    fun spawn(player: Player) {
        val (map, tile) = player.attr[PlayerHouse.PENDING_SERVANT_ATTR] ?: return
        player.attr.remove(PlayerHouse.PENDING_SERVANT_ATTR)
        if (!map.area.contains(player.tile) || player.world.instanceAllocator.getMap(tile) !== map) return
        // Away on an errand (the house was reloaded meanwhile): he appears when he comes back (returnFromTrip).
        if (player.attr.has(TRIP_ATTR)) return
        val npc = Npc(NPC, tile, player.world)
        npc.walkRadius = 0
        player.world.spawn(npc)
        player.attr[SERVANT_ATTR] = npc
    }

    /** Bell-pull "Ring": the butler comes to the owner (Darkan `ServantNPC.call`). */
    fun call(player: Player) {
        player.playSound(Sfx.BELL_PEAL)
        val npc = servantOf(player)
        if (npc == null) {
            player.message(if (player.attr.has(TRIP_ATTR)) "Your servant is away on an errand." else "You have no servant here.")
            return
        }
        val spot = gg.rsmod.plugins.content.mechanics.pvp.CityGuards.nearestWalkable(player.world, player.tile.transform(1, 0), radius = 2) ?: return
        npc.moveTo(spot)
        npc.facePawn(player)
    }

    private suspend fun QueueTask.say(
        npc: Npc,
        vararg lines: String,
    ) = chatNpc(*lines, npc = npc.id, facialExpression = FacialExpression.HAPPY_TALKING)

    /** Talk-to (Darkan `ServantHouseD`). */
    suspend fun talk(
        task: QueueTask,
        npc: Npc,
    ) {
        val player = task.player
        if (!owns(player, npc)) return
        if (player.attr.has(TRIP_SAVED) && !player.attr.has(TRIP_ATTR)) {
            task.say(npc, if (handOverHeld(player)) "Here are the planks I was holding for thee, my master." else HOLDING_LINE)
            return
        }
        task.say(npc, "I am at thy command, my master.")
        when (task.options("Go to the bank...", "Un-note planks...", "Nothing, thanks.")) {
            1 -> bankOptions(task, npc)
            2 -> task.say(npc, "Hand me thy noted planks and I shall return with the planks themselves.")
        }
    }

    private suspend fun bankOptions(
        task: QueueTask,
        npc: Npc,
    ) {
        when (task.options("Take something to the bank", "Bring something from the bank", "Cancel")) {
            1 -> task.say(npc, "Give me your building materials and I shall take them swiftly to the bank where they will be safe from thieves and harm.")
            2 -> fetchMenu(task, npc)
        }
    }

    /** "Fetch-from-bank" and the bank menu's "Bring something from the bank": the last request first, then every fetchable item. */
    suspend fun fetchMenu(
        task: QueueTask,
        npc: Npc,
    ) {
        val player = task.player
        if (!owns(player, npc)) return
        val defs = player.world.definitions
        fun name(id: Int) = defs.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name
        val last = lastFetch(player)
        val entries = (listOfNotNull(last?.let { -1 }) + FETCHABLE)
        var start = 0
        while (true) {
            val rest = entries.drop(start)
            val page = if (rest.size <= 5) rest else rest.take(4)
            val labels = page.map { if (it == -1) "Fetch another ${last!!.second} x ${name(last.first).lowercase()}." else name(it) } +
                if (rest.size > 5) listOf("More...") else emptyList()
            val picked = task.options(*labels.toTypedArray(), title = "Bring something from the bank")
            if (rest.size > 5 && picked == 5) {
                start = if (start + 4 >= entries.size) 0 else start + 4
                continue
            }
            val choice = page.getOrNull(picked - 1) ?: return
            if (choice == -1) {
                request(task, npc, Kind.FETCH, last!!.first, last.second)
            } else {
                val amount = task.inputInt("How many would you like?")
                if (amount > 0) request(task, npc, Kind.FETCH, choice, amount)
            }
            return
        }
    }

    /** An item used on the butler: noted planks may be un-noted, anything else is taken to the bank (Darkan `ItemOnServantD`). */
    suspend fun itemOn(
        task: QueueTask,
        npc: Npc,
        item: Item,
    ) {
        val player = task.player
        if (!owns(player, npc)) return
        val def = item.getDef(player.world.definitions)
        val unnoted = item.toUnnoted(player.world.definitions).id
        if (!bankable(unnoted)) {
            task.say(npc, "I only deal in building materials, sir. You'll have to take that to the bank yourself.")
            return
        }
        if (def.noted && unnoted in PLANKS) {
            when (task.options("Un-note them.", "Take them to the bank.", "Cancel.")) {
                1 -> request(task, npc, Kind.UNNOTE, item.id, player.inventory.getItemCount(item.id))
                2 -> request(task, npc, Kind.DEPOSIT, item.id, player.inventory.getItemCount(item.id))
            }
            return
        }
        val held = player.inventory.getItemCount(item.id)
        if (unnoted in SAWMILL) {
            when (task.options("Take them to the sawmill.", "Take them to the bank.", "Cancel.", title = "Take this to the sawmill?")) {
                1 -> {
                    val amount = if (held <= 1) 1 else task.inputInt("How many would you like to create?")
                    if (amount > 0) request(task, npc, Kind.SAWMILL, item.id, minOf(amount, held))
                }
                2 -> {
                    val amount = if (held <= 1) 1 else task.inputInt("How many would you like me to take?")
                    if (amount > 0) request(task, npc, Kind.DEPOSIT, item.id, minOf(amount, held))
                }
            }
            return
        }
        val amount = if (held <= 1) 1 else task.inputInt("How many would you like me to take?")
        if (amount > 0) request(task, npc, Kind.DEPOSIT, item.id, minOf(amount, held))
    }

    /** Darkan `ServantNPC.requestType`, free of charge; the butler leaves at once and returns after [TRIP_TICKS]. */
    private suspend fun request(
        task: QueueTask,
        npc: Npc,
        kind: Kind,
        item: Int,
        requested: Int,
    ) {
        val player = task.player
        if (player.attr.has(TRIP_ATTR)) return
        // CON99-BUTLER-VERLIES 02: a new errand would overwrite the planks he still holds in TRIP_SAVED - hand those over first.
        if (!handOverHeld(player)) {
            task.say(npc, HOLDING_LINE)
            return
        }
        // CON99-BUTLER-ALLES-BANK (owner 28-11, Deadman): never a free bank for loot - only building materials leave this way.
        if (kind == Kind.DEPOSIT && !bankable(Item(item).toUnnoted(player.world.definitions).id)) return
        if (BankSecurity.denyBank(player)) return
        // BUTLER-DMM-CHECK/05: the Deadman rule of every bank (OSRS Wiki Deadman Mode: no deposit worth 20,000+ within 24 seconds
        // of combat) also holds for a butler's deposit - teleporting home after a fight must not bank the planks at once.
        if (kind == Kind.DEPOSIT) {
            val value = gg.rsmod.plugins.content.mechanics.pvp.LootKeys.value(player.world, listOf(Item(item, minOf(requested, CAPACITY, player.inventory.getItemCount(item)))))
            if (BankSecurity.blocksDeposit(player, value)) {
                task.say(npc, "You've only just been fighting, sir. Give it a moment before I take anything that valuable to the bank.")
                return
            }
        }
        if (kind == Kind.FETCH && player.bank.getItemCount(item) <= 0) {
            task.say(npc, "It appears you do not have this item in your bank.")
            return
        }
        if (requested > CAPACITY && kind == Kind.FETCH) {
            task.say(npc, "I'm sorry. I can only hold $CAPACITY items during a trip.")
            return
        }
        val amount = minOf(requested, CAPACITY)
        when (kind) {
            Kind.FETCH -> player.attr[LAST_FETCH_ATTR] = (item shl 8) or amount
            Kind.UNNOTE -> {
                val unnoted = Item(item).toUnnoted(player.world.definitions).id
                // Darkan requestType: an un-note trip carries no more than the free inventory slots.
                val take = minOf(amount, player.inventory.getItemCount(item), player.inventory.freeSlotCount)
                if (take <= 0) {
                    player.message("You don't have enough inventory space.")
                    return
                }
                if (take <= 0 || player.inventory.remove(item, take).completed != take) return
                begin(player, Trip(kind, unnoted, take))
            }
            Kind.SAWMILL -> {
                val (plank, fee) = SAWMILL[Item(item).toUnnoted(player.world.definitions).id] ?: return
                val take = minOf(amount, player.inventory.getItemCount(item))
                if (take <= 0) return
                if (player.inventory.getItemCount(Items.COINS_995) < take * fee) {
                    task.say(npc, "You do not have enough coins to cover the costs of the sawmill.")
                    return
                }
                if (player.inventory.remove(item, take).completed != take) return
                player.inventory.remove(Items.COINS_995, take * fee)
                begin(player, Trip(kind, plank, take))
            }
            Kind.DEPOSIT -> {
                val slot = player.inventory.getItemIndex(item, skipAttrItems = false)
                if (slot < 0) return
                val before = player.inventory.getItemCount(item)
                Bank.deposit(player, player.inventory, slot, amount)
                if (player.inventory.getItemCount(item) == before) return
            }
        }
        if (kind == Kind.FETCH) begin(player, Trip(kind, item, amount))
        if (kind == Kind.DEPOSIT) begin(player, Trip(kind, item, amount))
        player.world.remove(npc)
        player.timers[TRIP_TIMER] = TRIP_TICKS
    }

    /** The butler is back: he brings what was asked and stands beside the owner again. */
    fun returnFromTrip(player: Player) {
        val trip = player.attr[TRIP_ATTR] ?: return
        player.attr.remove(TRIP_ATTR)
        player.attr.remove(TRIP_SAVED)
        // Back in the owner's house - the same one, or the one a building-mode toggle / rotation reloaded meanwhile.
        if (!PlayerHouse.ownsHouseAt(player)) {
            settleAway(player, trip)
            return
        }
        servantOf(player)?.let { player.world.remove(it) }
        val spot = gg.rsmod.plugins.content.mechanics.pvp.CityGuards.nearestWalkable(player.world, player.tile.transform(1, 0), radius = 2) ?: player.tile
        val npc = Npc(NPC, spot, player.world)
        npc.walkRadius = 0
        player.world.spawn(npc)
        player.attr[SERVANT_ATTR] = npc
        npc.facePawn(player)
        val line =
            when (trip.kind) {
                Kind.FETCH -> {
                    val slot = player.bank.getItemIndex(trip.item, skipAttrItems = false)
                    if (slot < 0 || BankSecurity.isBankBlocked(player) || Bank.withdraw(player, trip.item, trip.amount, slot, forceUnnoted = true) <= 0) {
                        "I could not bring thee those items, my master."
                    } else {
                        "I have returned with the items you asked me to retrieve."
                    }
                }
                Kind.UNNOTE, Kind.SAWMILL -> {
                    val left = deliver(player, trip.item, trip.amount, inventoryFirst = true)
                    if (left > 0) HOLDING_LINE else "I have returned with the items you asked me to retrieve."
                }
                Kind.DEPOSIT -> "I have successfully deposited your items into your bank. No longer will the items be at risk from thieves."
            }
        player.queue { chatNpc(line, npc = npc.id, facialExpression = FacialExpression.HAPPY_TALKING) }
    }

    /** The owner left (or logged out) before the butler came back: un-noted planks go to the bank, a fetch never happens. */
    fun settleAway(
        player: Player,
        trip: Trip? = player.attr[TRIP_ATTR],
    ) {
        trip ?: return
        player.attr.remove(TRIP_ATTR)
        player.attr.remove(TRIP_SAVED)
        player.timers.remove(TRIP_TIMER)
        if (trip.kind == Kind.UNNOTE || trip.kind == Kind.SAWMILL) deliver(player, trip.item, trip.amount, inventoryFirst = false)
    }

    private const val HOLDING_LINE = "Thy bank and thy pack are full, my master. I shall hold the rest until thou hast made room - speak to me then."

    /**
     * CON99-BUTLER-VERLIES 02 (30-11, P0 itemverlies): planks the butler brings go to the inventory and the bank (in the house
     * inventory first, away bank first), one item at a time so a partial fit counts. Whatever fits nowhere stays WITH the butler:
     * it is kept in [TRIP_SAVED] (the save) as an UNNOTE errand and handed over by [settleSaved] at the next login, talk or
     * request. Before this the results of inventory.add (all-or-nothing) and bank.add were ignored, so a full bank plus a full
     * inventory deleted the planks. Returns the amount the butler still holds.
     */
    fun deliver(
        player: Player,
        item: Int,
        amount: Int,
        inventoryFirst: Boolean,
    ): Int {
        var left = amount
        val order = if (inventoryFirst) listOf(player.inventory, player.bank) else listOf(player.bank, player.inventory)
        for (container in order) {
            if (left <= 0) break
            left -= container.add(item, left, assureFullInsertion = false).completed
        }
        if (left > 0) {
            player.attr[TRIP_SAVED] = "${Kind.UNNOTE.name},$item,$left"
            player.message("Your servant still holds $left planks: make room in your bank or inventory and speak to him.")
        } else {
            player.attr.remove(TRIP_SAVED)
        }
        return left
    }

    /** Planks the butler still holds (bank and inventory were full): handed over now if there is room. True = nothing held any more. */
    private fun handOverHeld(player: Player): Boolean {
        if (player.attr.has(TRIP_ATTR) || !player.attr.has(TRIP_SAVED)) return true
        settleSaved(player)
        return !player.attr.has(TRIP_SAVED)
    }
}
