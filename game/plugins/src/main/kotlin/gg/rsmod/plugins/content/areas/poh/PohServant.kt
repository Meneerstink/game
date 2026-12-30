package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.Skills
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
 * "Call Servant" button). A trip takes him out of the house for his trip time ([Servant.tripTicks]): deposits leave the inventory at once (the bank's
 * own [Bank.deposit], so the Deadman deposit rules apply), fetched items arrive when he returns, un-noted planks too - and if the
 * owner logs out before that, the un-noted planks go to the bank instead, so nothing is lost or doubled.
 *
 * Deadman (handoff 9b): he is a bank, so [BankSecurity.denyBank] refuses a skulled player exactly like a bank in a guarded area.
 *
 * HERC-BUTLER-PERSONEEL (24-12): all five OSRS servants, hired in the Servants' Guild in East Ardougne. Donor = Kronos-184
 * `construction/servants/ServantDefinition.java:7-11` (Construction level, items a trip, trip time in ticks, sawmill or not) and
 * `:65-115` (the OSRS lines, the demon butler's in his own colour), `guild/ServantHiring.java` + `guild/ChiefServant.java` (hire with
 * the servant, fire with the Chief servant, two bedrooms with a bed each). The wage stays out (owner 2026-10-10: free, no wage).
 */
object PohServant {
    /**
     * Kronos `ServantDefinition`: [npc] in the house, [guildNpc] = what the guild's multi-npc shows (cache: 4236/4238/4240/4242/4244
     * on varbit 2190, hidden while that servant works for you), [varbit] = his value of varbit 2190, [level] Construction to hire,
     * [capacity] items a trip, [tripTicks] the trip (OSRS 60 / 30 / 17 / 12 / 7 seconds), [sawmill] = takes logs to the sawmill.
     */
    enum class Servant(
        val npc: Int,
        val guildNpc: Int,
        val varbit: Int,
        val level: Int,
        val capacity: Int,
        val tripTicks: Int,
        val sawmill: Boolean,
    ) {
        RICK(Npcs.RICK, Npcs.RICK_11303, 1, 20, 6, 100, false),
        MAID(Npcs.MAID, Npcs.MAID_11304, 3, 25, 10, 50, false),
        COOK(Npcs.COOK_4239, Npcs.COOK_11305, 5, 30, 16, 28, true),
        BUTLER(Npcs.BUTLER, Npcs.BUTLER_11306, 6, 40, 20, 20, true),
        DEMON_BUTLER(Npcs.DEMON_BUTLER, Npcs.DEMON_BUTLER_11307, 8, 50, 26, 12, true),
        ;

        val demon: Boolean get() = this == DEMON_BUTLER

        /** Kronos `demonify`: the demon butler speaks in his own colour. */
        fun voice(text: String): String = if (demon) "<col=433e87>$text</col>" else text

        private fun line(
            demonLine: String,
            plain: String,
        ): String = if (demon) voice(demonLine) else plain

        val ownerOnly get() = line("I only serve my master.", "Sorry, I've been told to only serve the house owner.")
        val depositLine get() =
            line(
                "I shall fly on wings of unholy flame to deposit your treasured possessions where they will be safe from all worldly harm!",
                "Okay, I'll take your items to the bank.",
            )

        fun notFound(male: Boolean) =
            line(
                "My ${if (male) "Lord" else "Lady"}, I cannot conjure items out of the air. You do not have any of those items in your bank!",
                "${if (male) "Sir" else "Madam"}, you don't have any of those items in your bank.",
            )

        val found get() = line("Master, I have returned with what you asked me to retrieve.", "Here you go.")
        val tooMany get() =
            line(
                "Master, I dearly wish that I could perform your instruction in full, but alas, I can only carry 26 items.",
                "Sorry, I can only carry $capacity items.",
            )

        fun inventoryFull(amount: Int) =
            line(
                "Master, I have returned with what thou asked me to retrieve. As I see thy inventory is full, I shall wait with these $amount items until thou art ready.",
                "I've returned with your items. Your inventory is full, so I'll hold on to these $amount items until you have some free space.",
            )

        fun stillHolding(amount: Int) =
            line(
                "Master, I am still carrying $amount of thy items. Thou must take them before I may perform another service.",
                "I'm still holding $amount of your items, please free up some space.",
            )

        val agree get() = line("Very well, Master.", "As you wish.")
        val needSawmillMoney get() =
            line("Master, I will require coins to compensate the sawmill operator.", "I'll need some money to pay the sawmill operator.")
        val depositExplain get() =
            line(
                "Master, use whatever thou desire be taken to storage on myself and I shall transport it",
                "Use the item on me and I'll take it to the bank.",
            )

        companion object {
            val BY_NPC = values().associateBy { it.npc }
            val BY_GUILD_NPC = values().associateBy { it.guildNpc }
        }
    }

    /** The most a servant carries (the demon butler): the sanity bound of a saved errand. */
    const val CAPACITY = 26

    /** The servants' varbit of the guild npcs (cache npc 4236 etc.: `varbit 2190`, 0 = nobody hired). */
    const val HIRED_VARBIT = 2190

    /**
     * Who works for the player: the servant's [Servant.varbit], 0 = nobody. Not in the save yet = an account from before the
     * Servants' Guild ([migrate]).
     */
    val HIRED_ATTR = AttributeKey<Int>(persistenceKey = "poh_servant_hired_v1")

    fun hired(player: Player): Servant? = player.attr[HIRED_ATTR]?.let { value -> Servant.values().firstOrNull { it.varbit == value } }

    /**
     * Login. Until 24-12 every house had the free demon butler (owner 2026-10-10); an account that already used its house keeps
     * him, so nobody loses a servant. Every other account starts without one and hires in the guild like OSRS.
     */
    fun migrate(player: Player) {
        if (!player.attr.has(HIRED_ATTR)) {
            val usedHouse =
                player.attr.has(LAST_FETCH_ATTR) || player.attr.has(TRIP_SAVED) || player.attr.has(PohRooms.ROOMS_ATTR) ||
                    player.attr.has(PohRooms.FURNITURE_ATTR) || player.attr.has(PlayerHouse.STYLE_ATTR) ||
                    player.attr.has(PlayerHouse.ROOM_ROTATIONS_ATTR) || player.attr.has(PlayerHouse.DINING_TABLE_ATTR)
            player.attr[HIRED_ATTR] = if (usedHouse) Servant.DEMON_BUTLER.varbit else 0
        }
        player.setVarbit(HIRED_VARBIT, player.attr[HIRED_ATTR] ?: 0)
    }

    /** OSRS: "it needs to have at least 2 bedrooms and 2 beds" (Kronos `House.canHaveServant`). */
    fun canHouseServant(player: Player): Boolean {
        val bedrooms = PohRooms.rooms(player).count { it.type == PohRooms.RoomType.BEDROOM }
        val beds = PohRooms.furniture(player).values.count { PohRooms.decoKey(it) in BEDS }
        return bedrooms >= 2 && beds >= 2
    }

    /** PohFurnitureData space BED. */
    val BEDS = setOf("WOODEN_BED", "OAK_BED", "LARGE_OAK_BED", "TEAK_BED", "LARGE_TEAK_BED", "FOUR_POSTER", "GILDED_FOUR_POSTER")

    /** Null = hired; otherwise why not (Kronos `ServantHiring` "You're hired!"). */
    fun hireRefusal(
        player: Player,
        servant: Servant,
    ): String? =
        when {
            hired(player) != null ->
                "You already have another member of the guild working for you. Speak to the Chief if you want to fire them."
            !canHouseServant(player) -> "Sorry, but I can't work for you unless you have 2 bedrooms with 2 beds in your house."
            player.skills.getMaxLevel(Skills.CONSTRUCTION) < servant.level -> "Sorry, but I only work for more experienced house owners."
            else -> null
        }

    fun hire(
        player: Player,
        servant: Servant,
    ) {
        player.attr[HIRED_ATTR] = servant.varbit
        player.setVarbit(HIRED_VARBIT, servant.varbit)
    }

    /** The Chief servant sends him back to the guild; what he still holds for the owner goes to the bank first ([settleAway]). */
    fun fire(player: Player) {
        settleAway(player)
        player.attr[HIRED_ATTR] = 0
        player.setVarbit(HIRED_VARBIT, 0)
        player.attr[SERVANT_ATTR]?.let { if (it.isSpawned()) player.world.remove(it) }
        player.attr.remove(SERVANT_ATTR)
    }

    /** Servants' Guild: talk to a servant (Kronos `ServantHiring.sendOptions`; the fee question is out, there is no wage here). */
    suspend fun guildTalk(
        task: QueueTask,
        servant: Servant,
    ) {
        val player = task.player
        suspend fun say(text: String) = task.chatNpc(servant.voice(text), npc = servant.guildNpc, facialExpression = FacialExpression.HAPPY_TALKING)
        while (true) {
            when (task.options("What services do you offer?", "How many items can you carry at once?", "You're hired!", "That's all, thanks.")) {
                1 ->
                    say(
                        if (servant.sawmill) "I can take items to the bank, retrieve items from the bank, un-note items, and take logs to the sawmill."
                        else "I can take items to the bank, retrieve items from the bank, and un-note items.",
                    )
                2 -> say("I may carry up to ${servant.capacity} items at once.")
                3 -> {
                    val refusal = hireRefusal(player, servant)
                    if (refusal == null) {
                        say("Perfect. I'll make my way to your house.")
                        hire(player, servant)
                        return
                    }
                    say(refusal)
                    if (player.skills.getMaxLevel(Skills.CONSTRUCTION) < servant.level && hired(player) == null && canHouseServant(player)) {
                        task.messageBox("A Construction level of at least ${servant.level} is required to hire that servant.")
                    }
                }
                else -> return
            }
        }
    }

    /** Servants' Guild: the Chief servant (Kronos `ChiefServant`). */
    suspend fun chiefTalk(task: QueueTask) {
        val player = task.player
        suspend fun say(vararg lines: String) = task.chatNpc(*lines, npc = Npcs.CHIEF_SERVANT, facialExpression = FacialExpression.HAPPY_TALKING)
        say("Hello ${player.username}, how can I be of assistance today?")
        while (true) {
            when (task.options("What services do servants offer?", "I want to hire a servant.", "I want to fire my servant.", "Nevermind.")) {
                1 -> {
                    say("That depends on which servant we're talking about, though all of them can fetch and take items to the bank.")
                    say("More expensive servants can also carry more items in a single trip and perform their tasks faster,")
                    say("however they will only be willing to work for you if you have a certain Construction level.")
                }
                2 ->
                    when {
                        hired(player) != null ->
                            say("You already have a servant. If you want to hire a different one, please fire your current servant first.")
                        !canHouseServant(player) ->
                            say("I'm sorry, but since servants stay at your house full time, it needs to have at least 2 bedrooms and 2 beds.")
                        else -> {
                            say("Great! You can speak directly to the servants here in the guild to hire one of them.")
                            return
                        }
                    }
                3 -> {
                    if (hired(player) == null) {
                        say("I must apologize, but I am confused. According to my records, you don't have a servant.")
                    } else {
                        say("As you wish. I will contact them and request their return to the guild.")
                        fire(player)
                        return
                    }
                }
                else -> return
            }
        }
    }

    /** Darkan `HouseConstants.BANKABLE_ITEMS`. */
    val FETCHABLE =
        listOf(
            Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK, Items.SOFT_CLAY, Items.LIMESTONE_BRICK,
            Items.STEEL_BAR, Items.BOLT_OF_CLOTH, Items.GOLD_LEAF_8784, Items.MARBLE_BLOCK, Items.MAGIC_STONE_8788,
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

    /** The servant standing in front of the player (the owner's own npc), by its npc id. */
    private fun typeOf(npc: Npc): Servant = Servant.BY_NPC[npc.id] ?: Servant.DEMON_BUTLER

    private fun male(player: Player): Boolean = player.appearance.gender == Gender.MALE

    fun servantOf(player: Player): Npc? =
        player.attr[SERVANT_ATTR]?.takeIf { it.isSpawned() && player.world.instanceAllocator.getMap(it.tile)?.area?.contains(player.tile) == true }

    /** Spawned with the dummy once the owner is inside the house it was built for. */
    fun spawn(player: Player) {
        val (map, tile) = player.attr[PlayerHouse.PENDING_SERVANT_ATTR] ?: return
        player.attr.remove(PlayerHouse.PENDING_SERVANT_ATTR)
        if (!map.area.contains(player.tile) || player.world.instanceAllocator.getMap(tile) !== map) return
        // Away on an errand (the house was reloaded meanwhile): he appears when he comes back (returnFromTrip).
        if (player.attr.has(TRIP_ATTR)) return
        val servant = hired(player) ?: return
        val npc = Npc(servant.npc, tile, player.world)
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
        val servant = typeOf(npc)
        if (!owns(player, npc)) {
            task.say(npc, servant.ownerOnly)
            return
        }
        if (player.attr.has(TRIP_SAVED) && !player.attr.has(TRIP_ATTR)) {
            task.say(npc, if (handOverHeld(player)) servant.found else servant.stillHolding(heldAmount(player)))
            return
        }
        when (task.options("Take something to the bank", "Un-note an item", "Bring something from the bank", "Nothing, thanks.", title = "Choose a task")) {
            1 -> task.say(npc, servant.depositExplain)
            2 -> task.say(npc, servant.depositExplain)
            3 -> fetchMenu(task, npc)
        }
    }

    /** "Fetch-from-bank" and the bank menu's "Bring something from the bank": the last request first, then every fetchable item. */
    suspend fun fetchMenu(
        task: QueueTask,
        npc: Npc,
    ) {
        val player = task.player
        if (!owns(player, npc)) {
            task.say(npc, typeOf(npc).ownerOnly)
            return
        }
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
        val servant = typeOf(npc)
        if (!owns(player, npc)) {
            task.say(npc, servant.ownerOnly)
            return
        }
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
        if (unnoted in SAWMILL && servant.sawmill) {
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

    /** Darkan `ServantNPC.requestType`, free of charge; the butler leaves at once and returns after his [Servant.tripTicks]. */
    private suspend fun request(
        task: QueueTask,
        npc: Npc,
        kind: Kind,
        item: Int,
        requested: Int,
    ) {
        val player = task.player
        val servant = typeOf(npc)
        val capacity = servant.capacity
        if (player.attr.has(TRIP_ATTR)) return
        // CON99-BUTLER-VERLIES 02: a new errand would overwrite the planks he still holds in TRIP_SAVED - hand those over first.
        if (!handOverHeld(player)) {
            task.say(npc, servant.stillHolding(heldAmount(player)))
            return
        }
        if (kind == Kind.SAWMILL && !servant.sawmill) return
        // CON99-BUTLER-ALLES-BANK (owner 28-11, Deadman): never a free bank for loot - only building materials leave this way.
        if (kind == Kind.DEPOSIT && !bankable(Item(item).toUnnoted(player.world.definitions).id)) return
        if (BankSecurity.denyBank(player)) return
        // BUTLER-DMM-CHECK/05: the Deadman rule of every bank (OSRS Wiki Deadman Mode: no deposit worth 20,000+ within 24 seconds
        // of combat) also holds for a butler's deposit - teleporting home after a fight must not bank the planks at once.
        if (kind == Kind.DEPOSIT) {
            val value = gg.rsmod.plugins.content.mechanics.pvp.LootKeys.value(player.world, listOf(Item(item, minOf(requested, capacity, player.inventory.getItemCount(item)))))
            if (BankSecurity.blocksDeposit(player, value)) {
                task.say(npc, "You've only just been fighting, sir. Give it a moment before I take anything that valuable to the bank.")
                return
            }
        }
        if (kind == Kind.FETCH && player.bank.getItemCount(item) <= 0) {
            task.say(npc, servant.notFound(male(player)))
            return
        }
        if (requested > capacity && kind == Kind.FETCH) {
            task.say(npc, servant.tooMany)
            return
        }
        val amount = minOf(requested, capacity)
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
                    task.say(npc, servant.needSawmillMoney)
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
        player.timers[TRIP_TIMER] = servant.tripTicks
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
        // Fired while he was away: the errand is settled like an owner who left, he does not come back.
        val servant = hired(player) ?: return settleAway(player, trip)
        val npc = Npc(servant.npc, spot, player.world)
        npc.walkRadius = 0
        player.world.spawn(npc)
        player.attr[SERVANT_ATTR] = npc
        npc.facePawn(player)
        val line =
            when (trip.kind) {
                Kind.FETCH -> {
                    val slot = player.bank.getItemIndex(trip.item, skipAttrItems = false)
                    if (slot < 0 || BankSecurity.isBankBlocked(player) || Bank.withdraw(player, trip.item, trip.amount, slot, forceUnnoted = true) <= 0) {
                        servant.notFound(male(player))
                    } else {
                        servant.found
                    }
                }
                Kind.UNNOTE, Kind.SAWMILL -> {
                    val left = deliver(player, trip.item, trip.amount, inventoryFirst = true)
                    if (left > 0) servant.inventoryFull(left) else servant.found
                }
                Kind.DEPOSIT -> servant.depositLine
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

    /** How many items the servant still holds for the owner ([TRIP_SAVED] without a running errand). */
    private fun heldAmount(player: Player): Int = player.attr[TRIP_SAVED]?.split(',')?.getOrNull(2)?.toIntOrNull() ?: 0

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
            player.message("Your servant still holds $left planks: make room in your bank or inventory and speak to your servant.")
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
