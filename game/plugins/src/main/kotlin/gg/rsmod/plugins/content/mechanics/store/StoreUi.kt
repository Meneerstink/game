package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.shops.notEnough
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.StoreInterfaceImportTool as Ui
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Entry
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Kind
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Shop
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Store
import mu.KLogging
import java.io.File
import java.time.LocalDateTime

/**
 * The 78 Store and the Deadman Store (interface 1151). The client draws the window (RspsStoreWindow) from what [StoreWindow] tells it; of the old
 * components three still do something: the picture, the cross and the Buy button with its right-click amounts. All state lives in transient
 * attributes; the currencies are persistent account attributes ([StoreCatalogue.Currency]). Pikkupstix's shop still has the old window
 * ([gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi]).
 */
object StoreUi : KLogging() {
    // Component ids come straight from the tool that builds the window, so the two can never drift apart. Ids before the grid
    // are the same in every layout; the grid and everything after it come from [layout].
    const val INTERFACE_ID = Ui.INTERFACE_ID
    const val CLOSE = Ui.CLOSE
    const val PICTURE = Ui.BACKGROUND_FIRST

    /** Carries [StoreWindow.state]; the pieces of the catalogue are on the backgrounds of the old grid. */
    const val STATE = Ui.TAGLINE

    @Volatile
    private var detected: Ui.Layout? = null

    /**
     * The grid layout the cache holds (owner 2026-10-03: 7x6 in a larger window, applied by `StoreInterfaceImportTool --apply`
     * while the servers are down). Read once from interface [INTERFACE_ID]'s component count, so this server build drives the
     * old 6x5 window correctly until the cache is updated, and the new one after.
     */
    fun layout(world: World): Ui.Layout =
        detected ?: run {
            val count = runCatching { world.filestore.index(INTERFACE_INDEX).archive(INTERFACE_ID)?.fileIds()?.size ?: 0 }.getOrDefault(0)
            val layout = Ui.layoutFor(count)
            if (layout !== Ui.CURRENT) {
                gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERFACE) {
                    "store interface $INTERFACE_ID has $count components, not the ${Ui.CURRENT.componentCount} of the bank-size layout: the cache " +
                        "still holds an older store window - run StoreInterfaceImportTool --apply with the servers stopped"
                }
            }
            logger.info { "Store window: interface $INTERFACE_ID has $count components -> ${layout.columns}x${layout.rows} grid" }
            detected = layout
            layout
        }

    private const val INTERFACE_INDEX = 3

    fun layout(player: Player): Ui.Layout = layout(player.world)

    /** Every component a click can arrive on, in any layout (the plugin binds them all and [click] dispatches). */
    val CLICKABLE: Set<Int> =
        listOf(Ui.CURRENT, Ui.WIDE_7X7, Ui.SECTIONS_7X6, Ui.PREVIOUS, Ui.LEGACY).flatMap { l ->
            listOf(CLOSE, PICTURE, l.pagePrevious, l.pageNext, l.carouselPrevious, l.carouselNext, l.buyLayer) +
                (0 until Store.values().size).map { Ui.TAB_FIRST + it * Ui.TAB_STRIDE } +
                (0 until l.slotCount).map { l.slotFirst + it } +
                (if (l.sections) (0 until Ui.SECTION_COUNT).map { l.sectionFirst + it * Ui.SECTION_STRIDE } else emptyList())
        }.toSortedSet()

    /** A click on [component] of the store window; [number] = what was clicked on the picture. */
    fun click(
        player: Player,
        component: Int,
        opcode: Int,
        number: Int,
    ) {
        when (component) {
            CLOSE -> close(player)
            PICTURE ->
                when (number) {
                    in StoreWindow.ASK_TAB until StoreWindow.ASK_TAB + Store.values().size -> open(player, Store.values()[number - StoreWindow.ASK_TAB])
                    StoreWindow.ASK_MORE -> more(player)
                    else -> select(player, number)
                }
            layout(player).buyLayer -> buyClicked(player, opcode)
        }
    }

    /** Get tokens: the website; Earn points: how the Deadman Points come, in the Deadman Info window. */
    private fun more(player: Player) {
        if (store(player) == Store.DEADMAN) {
            gg.rsmod.plugins.content.quests.tab.DeadmanInfoUi.open(player, gg.rsmod.plugins.content.quests.tab.DeadmanInfoUi.POINTS)
        } else {
            tokensLink(player)
        }
    }

    private fun tokensLink(player: Player) =
        gg.rsmod.plugins.content.inter.gameframe.AccountManagement.link(player, "Get 78 Tokens", gg.rsmod.plugins.content.inter.gameframe.AccountManagement.STORE)

    private val SHOP_ATTR = AttributeKey<Int>()
    private val SELECTED_ATTR = AttributeKey<Int>()

    /** The entry at the top of the window, another one every time it opens. */
    private val FEATURED_ATTR = AttributeKey<Int>()

    /** Which sending of the catalogue the window has. */
    private val NUMBER_ATTR = AttributeKey<Int>()

    /** Catalogue index the player pressed Buy on once; the second press on the same entry buys (spending points is final). */
    private val CONFIRM_ATTR = AttributeKey<Int>()

    /** How many the armed purchase buys (Buy 5 / 10 / X, owner 2026-10-10). */
    private val CONFIRM_AMOUNT_ATTR = AttributeKey<Int>()

    private const val OP1 = 0x2
    private const val OP1_OP4 = 0x2 or 0x4 or 0x8 or 0x10

    fun store(player: Player): Store = Store.values().getOrElse(player.attr[SHOP_ATTR] ?: 0) { Store.SEVENTY_EIGHT }

    fun entries(player: Player): List<Entry> = StoreCatalogue.entries(store(player))

    fun isOpen(player: Player): Boolean = player.isInterfaceVisible(INTERFACE_ID)

    fun close(player: Player) = player.closeInterface(INTERFACE_ID)

    fun open(
        player: Player,
        shop: Shop,
    ) = open(player, Store.of(shop))

    fun open(
        player: Player,
        store: Store,
    ) {
        // Bug search 2026-10-02: the store is reachable without walking to it (`store`/`deadmanstore`/... commands, the
        // Deadman's skull "Shop" option) and sells real PvP gear, so it was a mid-fight restock anywhere. The shared
        // remote-service rule applies to every route (safe zone, out of combat); the store npcs stand in safe zones.
        if (gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.refuse(player, "use the store")) return
        // A16: the window may hold Pikkupstix's summoning shop, which draws it in the old way: that one closes first.
        if (gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.active(player)) close(player)
        gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.leave(player)
        player.attr[SHOP_ATTR] = store.ordinal
        player.attr.remove(CONFIRM_ATTR)
        val list = entries(player)
        val his = list.indices.filter { yours(player, list[it]) }.toSet()
        val featured = (list.indices - his - setOf(player.attr[FEATURED_ATTR] ?: -1)).randomOrNull() ?: 0
        player.attr[FEATURED_ATTR] = featured
        player.attr[SELECTED_ATTR] = featured
        if (!isOpen(player)) {
            // Owner 2026-10-11 ("stores moeten niet overlappen zeker niet in fixed mode", answer: bank size): the window is 512x334
            // and opens in the game view's modal slot like the bank (fixed 548, resizable 746), so it never covers the chat, the
            // tabs or the minimap.
            ClientHud.send(player, "store78|1")
            player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
            val l = layout(player)
            // What the client still uses must be there, whatever the cache says.
            listOf(PICTURE, CLOSE, l.previewLayer, l.previewModel, l.buyLayer).forEach { player.setComponentHidden(INTERFACE_ID, it, false) }
            player.setInterfaceEvents(INTERFACE_ID, CLOSE, -1..-1, OP1)
            player.setInterfaceEvents(INTERFACE_ID, PICTURE, -1..-1, OP1)
            player.setInterfaceEvents(INTERFACE_ID, l.buyLayer, -1..-1, OP1_OP4)
        }
        val number = (player.attr[NUMBER_ATTR] ?: 0) + 1
        player.attr[NUMBER_ATTR] = number
        StoreWindow.catalogue(store, player.world.definitions, !player.appearance.gender.isMale(), number)
            .forEachIndexed { i, piece -> player.setComponentText(INTERFACE_ID, layout(player).slotBackgroundFirst + i, piece) }
        refresh(player)
    }

    /** The window's state: after a choice, a purchase or a change of his points. */
    fun refresh(player: Player) {
        if (gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.active(player)) return
        val list = entries(player)
        val chosen = player.attr[SELECTED_ATTR] ?: 0
        player.setComponentText(
            INTERFACE_ID,
            STATE,
            StoreWindow.state(
                player, player.attr[NUMBER_ATTR] ?: 0, store(player), player.attr[FEATURED_ATTR] ?: 0, chosen,
                if (player.attr[CONFIRM_ATTR] == chosen) (player.attr[CONFIRM_AMOUNT_ATTR] ?: 1).coerceAtLeast(1) else 0,
                list.indices.filter { yours(player, list[it]) },
                list.indices.filter { list[it].kind == Kind.UPGRADE && !player.inventory.contains(list[it].requiredBaseItems.first()) },
            ),
        )
    }

    /** Nothing left to buy: a look he unlocked, a pet he has. */
    private fun yours(
        player: Player,
        entry: Entry,
    ): Boolean =
        alreadyUnlocked(player, entry) ||
            gg.rsmod.plugins.content.skills.summoning.Pets.variantOfItem(entry.purchaseItem)
                ?.let { gg.rsmod.plugins.content.skills.summoning.Pets.whereOwned(player, it.pet) } != null

    fun select(
        player: Player,
        index: Int,
    ) {
        if (index !in entries(player).indices) return
        player.attr[SELECTED_ATTR] = index
        player.attr.remove(CONFIRM_ATTR)
        refresh(player)
    }

    fun selected(player: Player): Entry? = entries(player).getOrNull(player.attr[SELECTED_ATTR] ?: 0)

    private fun name(
        player: Player,
        item: Int,
    ): String = player.world.definitions.getNullable(ItemDef::class.java, item)?.name ?: "item $item"

    /** A look of the max cape this player bought before: nothing left to buy. */
    private fun alreadyUnlocked(
        player: Player,
        entry: Entry,
    ): Boolean = entry.kind == Kind.UNLOCK && entry.purchaseItem in gg.rsmod.plugins.content.items.osrs.MaxCapeLooks.unlocked(player)

    /** Right-click quantities of the Buy button (op1 = Buy, op2..op4 = Buy 5 / Buy 10 / Buy X, if-button opcodes 61/64/4/52). */
    private val BUY_OPCODES = listOf(61, 64, 4, 52)
    private val BUY_AMOUNTS = listOf(1, 5, 10)
    private const val BUY_X = 3

    /**
     * Entries several of which can be bought at once: items and kits (look unlocks and upgrades are one per purchase). N437: never a
     * pet - one of each pet per account.
     */
    fun multiple(entry: Entry): Boolean =
        (entry.kind == Kind.ITEM || entry.kind == Kind.KIT) && !gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(entry.purchaseItem)

    /** How many kits one purchase of [entry] gives (N323: one per piece of the set), from the live equipment slots. */
    fun kitsPerPurchase(
        world: World,
        entry: Entry,
    ): Int = entry.kitsPerPurchase { world.definitions.getNullable(ItemDef::class.java, it)?.equipSlot ?: -1 }

    /** Caps whole purchases by free slots so a set of [kits] is never delivered partially. */
    fun fittingPurchases(
        kits: Int,
        wanted: Int,
        freeSlots: Int,
        stackable: Boolean,
    ): Int = if (stackable) wanted.coerceAtLeast(0) else minOf(wanted.coerceAtLeast(0), freeSlots.coerceAtLeast(0) / kits.coerceAtLeast(1))

    fun itemCountForPurchases(
        kits: Int,
        purchases: Int,
    ): Int = purchases.coerceAtLeast(0) * kits.coerceAtLeast(1)

    /**
     * A click on Buy. Owner 2026-10-10 ("je kunt telkens maar 1 morrigans javelin kopen ... x en dan aantal invullen"): every item
     * and kit can be bought 1 / 5 / 10 / X at a time, as in the OSRS shops; Buy X asks for the number.
     */
    fun buyClicked(
        player: Player,
        opcode: Int,
    ) {
        val op = BUY_OPCODES.indexOf(opcode).coerceAtLeast(0)
        val entry = selected(player) ?: return
        val other = StoreCatalogue.otherPrice(entry)
        when {
            // A look with two prices asks which currency pays; the answer is the confirmation.
            other != null && !alreadyUnlocked(player, entry) ->
                player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
                    val offers = listOf(entry, other)
                    val choice = options(*(offers.map { "${it.price.format()} ${it.currency.plural}" } + "Never mind.").toTypedArray(), title = "Pay with")
                    val offer = offers.getOrNull(choice - 1) ?: return@queue
                    if (isOpen(player) && selected(player) == entry) buy(player, null, offer, confirmed = true)
                }
            op == 0 || !multiple(entry) -> buy(player, null)
            op != BUY_X -> buy(player, BUY_AMOUNTS[op])
            else ->
                player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
                    val asked = inputInt("How many would you like to buy?")
                    // The window may have changed while the number was typed: only the same open entry is bought.
                    if (asked > 0 && isOpen(player) && selected(player) == entry) buy(player, asked)
                }
        }
    }

    /**
     * Buys the selected entry: [requested] of it ([multiple] entries only; null = a plain left click on Buy). The first press arms
     * the purchase (the button asks Confirm with the amount and total), the second press on the same entry and amount completes
     * it - a left click confirms whatever is armed. The amount is capped by the balance and, for unstackable items, by the free
     * inventory slots; the currency is only taken for what reached the inventory (full inventory and a missing base item leave
     * the balance untouched), and every purchase is appended to `data/logs/store_purchases.log` so a rollback can be traced.
     */
    fun buy(
        player: Player,
        requested: Int? = null,
        offer: Entry? = null,
        confirmed: Boolean = false,
    ) {
        // Re-checked at the purchase: the screen can still be open after walking out of the safe zone or into a fight.
        if (gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.refuse(player, "use the store")) return
        val entry = offer ?: selected(player) ?: return
        if (alreadyUnlocked(player, entry)) {
            player.message("You have already unlocked that look.")
            return
        }
        val currency = entry.currency
        val balance = player.attr[currency.attr] ?: 0
        if (balance < entry.price) {
            player.notEnough("You need ${entry.price.format()} ${currency.plural} to buy that; you have ${balance.format()}.") // N89: + sound
            if (currency == StoreCatalogue.Currency.DONATOR) tokensLink(player)
            return
        }
        val index = player.attr[SELECTED_ATTR] ?: 0
        val armed = player.attr[CONFIRM_ATTR] == index
        val armedAmount = (player.attr[CONFIRM_AMOUNT_ATTR] ?: 1).coerceAtLeast(1)
        val wanted = if (!multiple(entry)) 1 else requested ?: if (armed) armedAmount else 1
        val affordableCount = balance / entry.price
        val amount = minOf(wanted, affordableCount)
        // First press arms the purchase, the second (same entry and amount, nothing changed in between) completes it.
        if (!confirmed && (!armed || amount != armedAmount)) {
            if (amount < wanted) player.message("You can afford ${affordableCount.format()} of those.")
            player.attr[CONFIRM_ATTR] = index
            player.attr[CONFIRM_AMOUNT_ATTR] = amount
            refresh(player)
            return
        }
        player.attr.remove(CONFIRM_ATTR)
        player.attr.remove(CONFIRM_AMOUNT_ATTR)
        val bought: Int =
            when (entry.kind) {
                Kind.UNLOCK -> {
                    val unlocked = gg.rsmod.plugins.content.items.osrs.MaxCapeLooks.unlock(player, entry.purchaseItem)
                    if (!unlocked) player.message("You have already unlocked that look.")
                    if (unlocked) 1 else 0
                }
                Kind.KIT, Kind.ITEM -> if (gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(entry.purchaseItem)) buyPets(player, entry, amount) else {
                    val stackable = player.world.definitions.getNullable(ItemDef::class.java, entry.purchaseItem)?.stackable == true
                    val kits = kitsPerPurchase(player.world, entry)
                    val fits = fittingPurchases(kits, amount, player.inventory.freeSlotCount, stackable)
                    val itemCount = itemCountForPurchases(kits, fits)
                    val added = fits > 0 && player.inventory.add(entry.purchaseItem, itemCount, assureFullInsertion = true).hasSucceeded()
                    if (!added) {
                        player.message("You don't have enough inventory space.")
                        0
                    } else {
                        if (fits < amount) player.message("You only have room for ${fits.format()}.")
                        fits
                    }
                }
                Kind.UPGRADE -> {
                    val base = entry.requiredBaseItems.first()
                    val slot = player.inventory.getItemIndex(base, skipAttrItems = false)
                    if (slot == -1) {
                        player.message("You need a ${name(player, base)} in your inventory for this upgrade.")
                        0
                    } else {
                        // N82: the item handed in becomes the result with its data (an (r)'s recoil charges and recoil setting,
                        // ROOT_CAUSES #133) - a fresh Item wiped up to 100,000 charges.
                        val handedIn = player.inventory[slot]!!
                        player.inventory[slot] = gg.rsmod.plugins.content.items.osrs.RingOfSuffering.exchanged(handedIn, entry.resultItems.first())
                        1
                    }
                }
            }
        if (bought <= 0) {
            refresh(player)
            return
        }
        val cost = entry.price * bought
        // N106: through the one balance helper; cost <= balance (affordableCount), so the take always succeeds here.
        if (!gg.rsmod.game.model.attr.PointBalance.take(player.attr, currency.attr, cost)) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "78 Store: ${player.username} got $bought x ${entry.purchaseItem} but ${cost} ${currency.plural} could not be taken from $balance" }
        }
        audit(player, entry, bought, cost)
        // Owner 2026-09-23: every shop (Loyalty, Deadman, Donator stores included) plays the shared purchase sound.
        player.playSound(gg.rsmod.plugins.content.mechanics.shops.ShopSounds.TRANSACTION)
        when {
            entry.kind == Kind.UNLOCK ->
                player.message("You unlock the ${name(player, entry.purchaseItem).lowercase()} look for ${cost.format()} ${currency.plural}. Use Customise on your max cape.")
            entry.kind == Kind.KIT && kitsPerPurchase(player.world, entry) > 1 ->
                player.message(
                    "You buy ${itemCountForPurchases(kitsPerPurchase(player.world, entry), bought).format()} x ${name(player, entry.purchaseItem)} " +
                        "(${if (bought == 1) "a full set" else "${bought.format()} full sets"}) for ${cost.format()} ${currency.plural}.",
                )
            bought > 1 -> player.message("You buy ${bought.format()} x ${name(player, entry.purchaseItem)} for ${cost.format()} ${currency.plural}.")
            else -> player.message("You buy ${name(player, entry.purchaseItem)} for ${cost.format()} ${currency.plural}.")
        }
        // N423 (owner: "alle 5 in de Collection Log"): a bought burden trinket fills its Collection Log slot too and is remembered
        // for Perdu (never lost).
        if (gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.isTrinket(entry.purchaseItem)) {
            gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.recordOwned(player)
            runCatching { gg.rsmod.plugins.content.quests.tab.CollectionLog.record(player, "store", listOf(entry.purchaseItem to bought)) }
        }
        refresh(player)
    }

    /**
     * N216/N243 (owner 2026-10-23): a bought pet comes as a pet - the follower when none is out, else the backpack, else the bank - with
     * the OSRS message and the "Getting pet" sound ([gg.rsmod.plugins.content.skills.summoning.Pets.award]); never lost, so the
     * purchase stops when neither backpack nor bank has room. Returns how many were delivered.
     *
     * N437 (owner 2026-10-30: "altijd maar 1 pet"): one of each pet per account, a bought one too - a pet the player already has
     * anywhere (any form or colour, following, bank, Death's Office, the Grand Exchange ...) is refused before anything is paid, and
     * one purchase is one pet whatever amount was asked ([multiple]).
     */
    private fun buyPets(
        player: Player,
        entry: Entry,
        @Suppress("UNUSED_PARAMETER") amount: Int,
    ): Int {
        val pets = gg.rsmod.plugins.content.skills.summoning.Pets
        val pet = pets.variantOfItem(entry.purchaseItem)?.pet ?: return 0
        pets.whereOwned(player, pet)?.let { where ->
            val place =
                when (where) {
                    "following you" -> "it's following you"
                    "the Grand Exchange" -> "it's on the Grand Exchange"
                    else -> "it's in $where"
                }
            player.message("You already have this pet - $place. You can only have one of each pet.")
            return 0
        }
        if (pets.awardOutcome(false, pets.hasFollower(player), player.inventory.hasSpace, player.bank.hasSpace) == gg.rsmod.plugins.content.skills.summoning.Pets.Award.LOST) {
            player.message("You don't have enough inventory or bank space.")
            return 0
        }
        // Paid only for a pet that really arrived (follower, backpack or bank).
        val outcome = pets.awardItem(player, entry.purchaseItem, purchased = true)
        return if (outcome == null || outcome == gg.rsmod.plugins.content.skills.summoning.Pets.Award.DUPLICATE || outcome == gg.rsmod.plugins.content.skills.summoning.Pets.Award.LOST) 0 else 1
    }

    /** One line in `data/logs/store_purchases.log` (also Perdu's imbue, which sells the same catalogue entry). */
    fun audit(
        player: Player,
        entry: Entry,
        amount: Int,
        cost: Int,
    ) {
        // Columns as before (the price column is the total paid); the amount is appended so older log readers keep working.
        val line = "${LocalDateTime.now()}\t${player.username}\t${entry.shop}\t${entry.purchaseItem}\t$cost\t${entry.currency}" +
            "\tbalance=${player.attr[entry.currency.attr] ?: 0}\tamount=$amount"
        runCatching {
            val file = gg.rsmod.util.io.SharedDataFiles.of("data/logs/store_purchases.log", createIfMissing = false)
            file.parentFile?.mkdirs()
            file.appendText(line + System.lineSeparator())
        }.onFailure { logger.error(it) { "Could not log store purchase: $line" } }
    }
}
