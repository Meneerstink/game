package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.Server
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfSetEventsMessage
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.message.impl.RunClientScriptMessage
import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.game.model.interf.InterfaceSet
import gg.rsmod.game.model.interf.listener.InterfaceListener
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.game.service.serializer.PlayerSerializerService
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.GeHistoryInterfaceImportTool
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.game.service.BackgroundIo
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * E6 (owner 2026-10-03): the OSRS Grand Exchange parts the 667 screens lacked - item search history, the Collect
 * buttons, the History screen - and the Steel titan pouch report (205415) through the whole offer path.
 * Sources: OSRS cache 2686 scripts 793 / 788 / 803 / 1645 / 3362 and the OSRS Wiki "Grand Exchange" changes (see
 * [GrandExchangeInterface] / [GrandExchangeHistory]); layouts from the 667 cache.
 */
class GrandExchangeOsrsButtonsTests {
    @Test
    fun `high buy prices are warned only after opting in and above exactly ten times the guide`() {
        val player = mockk<Player>()
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        val offer = GeSelection(0, OfferType.BUY, price = 101, guide = 10)

        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer))
        attributes[GrandExchangeInterface.WARN_HIGH_BUY_PRICE] = true
        assertNotNull(GrandExchangeInterface.guidePriceWarning(player, offer))
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer.copy(price = 100)))
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer.copy(guide = 0)))
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer.copy(price = Int.MAX_VALUE, guide = Int.MAX_VALUE)))
    }

    @Test
    fun `low sell prices have an independent opt in and fractional guide thresholds are exact`() {
        val player = mockk<Player>()
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        val offer = GeSelection(0, OfferType.SELL, price = 10, guide = 101)

        attributes[GrandExchangeInterface.WARN_HIGH_BUY_PRICE] = true
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer))
        attributes[GrandExchangeInterface.WARN_LOW_SELL_PRICE] = true
        assertNotNull(GrandExchangeInterface.guidePriceWarning(player, offer))
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer.copy(guide = 100)))
        assertNull(GrandExchangeInterface.guidePriceWarning(player, offer.copy(price = Int.MAX_VALUE)))
    }

    private val sent = mutableListOf<Message>()
    private val serializer = mockk<PlayerSerializerService>(relaxed = true)

    private fun messages() = sent.filterIsInstance<MessageGameMessage>().map { it.message }

    /** [playersOnly]: the house deals in nothing, so two player offers meet (owner 25-12: the best price wins, and the house has the better one for bones). */
    private fun newService(
        file: File = File(Files.createTempDirectory("ge").toFile(), "offers.json"),
        playersOnly: Boolean = false,
    ): GrandExchangeService {
        val service = if (playersOnly) spyk(GrandExchangeService(file)) else GrandExchangeService(file)
        if (playersOnly) every { service.houseQuote(any()) } returns null
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        // init() reads the buy-limit table; the tests run from game/plugins, so the path is given (as the other GE
        // tests do, GrandExchangeBuyLimitTests) and the book is written on the test thread.
        val properties =
            ServerProperties().loadMap(
                mapOf("buy-limits" to Paths.get("..", "..", "data", "cfg", "ge", "buy-limits.json").toString(), "async-writes" to false),
            )
        service.init(mockk<Server>(relaxed = true), world, properties)
        return service
    }

    private fun newPlayer(
        service: GrandExchangeService,
        name: String = "tester",
    ): Client {
        val player = mockk<Client>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { world.getService(GrandExchangeService::class.java) } returns service
        // persistNow (GeEscrow.place, collect) saves through the serializer service, as CasinoPersistenceTests sets it up.
        every { world.getService(PlayerSerializerService::class.java, true) } returns serializer
        val players = PawnList<Player>(arrayOfNulls(8))
        every { world.players } returns players
        every { player.world } returns world
        every { player.loginUsername } returns name
        every { player.username } returns name
        val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        val bank = ItemContainer(DEFINITIONS, BANK_KEY)
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { player.equipment } returns equipment
        every { player.varps } returns VarpSet((0 until 4000).toSet())
        every { player.varcs } returns MutableList(4000) { 0 }
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        every { player.tile } returns Tile(3165, 3487)
        // A real interface set (as SummoningPanelMountTests): the History / GE screens open on the resizable main screen.
        val interfaces =
            InterfaceSet(
                object : InterfaceListener {
                    override fun onInterfaceOpen(interfaceId: Int) = Unit

                    override fun onInterfaceClose(interfaceId: Int) = Unit
                },
            )
        interfaces.displayMode = DisplayMode.RESIZABLE_NORMAL
        every { player.interfaces } returns interfaces
        every { player.write(*anyVararg<Message>()) } answers { sent.addAll(firstArg<Array<Message>>()) }
        players.add(player)
        return player
    }

    @Test
    fun `steel titan pouch is bought through search, select, price, confirm, match, collect and history`() {
        // Owner report 205415: "trying to buy a steel titan pouch ... it gives a sound" (MSG_NOT_TRADEABLE + GE_TRADE_ERROR).
        val pouch = DEFINITIONS.get(ItemDef::class.java, STEEL_TITAN_POUCH)
        assertEquals("Steel titan pouch", pouch.name)
        assertTrue(GrandExchangeInterface.exchangeable(pouch), "Steel titan pouch must be exchangeable (items.yml tradeable)")
        assertEquals(STEEL_TITAN_POUCH, GrandExchangeInterface.unnoted(DEFINITIONS.get(ItemDef::class.java, pouch.noteLinkId)))

        val service = newService()
        val player = newPlayer(service)
        player.inventory.add(Items.COINS_995, 50_000_000)
        GrandExchangeInterface.beginBuy(player, 0)
        // The search answers with the item (on_obj_dialog), which the plugin also remembers as the previous search.
        assertTrue(GrandExchangeInterface.select(player, STEEL_TITAN_POUCH), "select refused: ${messages()}")
        GrandExchangeInterface.rememberSearch(player, STEEL_TITAN_POUCH)
        val selection = player.attr[GrandExchangeInterface.SELECTION_ATTR]!!
        assertEquals(STEEL_TITAN_POUCH, selection.itemId)
        assertTrue(selection.price >= 1 && selection.quantity == 1, "price ${selection.price} quantity ${selection.quantity}")
        val ask = service.houseQuote(STEEL_TITAN_POUCH)?.ask
        assertNotNull(ask, "the house must deal in the pouch, or a buy offer waits forever")
        selection.price = maxOf(selection.price, ask)

        assertTrue(GrandExchangeInterface.confirm(player), "confirm refused: ${messages()}")
        val offer = service.offerInSlot("tester", 0)
        assertNotNull(offer)
        assertEquals(1, offer.quantityFilled, "the buy offer must match (house liquidity)")
        assertTrue(messages().any { it == "Grand Exchange: Finished buying 1 x Steel titan pouch." }, messages().toString())

        val coinsAfterConfirm = player.inventory.getItemCount(Items.COINS_995)
        assertFalse(GrandExchangeInterface.confirm(player), "a repeated confirmation must be refused")
        assertEquals(coinsAfterConfirm, player.inventory.getItemCount(Items.COINS_995))
        assertEquals(listOf(offer), service.offersFor("tester"))

        assertTrue(GrandExchangeInterface.collectAll(player, toBank = false) > 0)
        assertEquals(1, player.inventory.getItemCount(STEEL_TITAN_POUCH))
        assertEquals(null, service.offerInSlot("tester", 0), "a drained offer frees its box")
        val coinsAfterCollect = player.inventory.getItemCount(Items.COINS_995)
        assertFalse(GrandExchangeInterface.confirm(player), "a stale confirmation must be refused even after the slot is freed")
        assertEquals(coinsAfterCollect, player.inventory.getItemCount(Items.COINS_995))
        assertTrue(service.offersFor("tester").isEmpty())
        val history = service.historyFor("tester")
        assertEquals(STEEL_TITAN_POUCH, history.first().itemId)
        assertEquals(false, history.first().sold)

        // The next search offers the pouch as "Previous search:".
        sent.clear()
        GrandExchangeInterface.openItemSearch(player)
        assertTrue("${GrandExchangeInterface.CLIENT_PREFIX}last|$STEEL_TITAN_POUCH" in messages(), messages().toString())
    }

    /**
     * GE-CRASH-VOLGORDE (nachtrun 03-12): in the running server the book is written in the background. Whatever the player
     * save holds must never be newer than the book on disk, or a hard crash in between duplicates (collect) or loses (place).
     */
    @Test
    fun `the book is on disk before the player save of a collect or a placed offer`() {
        val file = File(Files.createTempDirectory("ge-order").toFile(), "offers.json")
        val service = newService(file)
        val buyer = newPlayer(service, "buyer")
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 3, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 3, 0)
        service.asyncWrites = true
        val owedOnDisk = mutableListOf<Int>()
        every { serializer.saveClientData(buyer) } answers {
            val json = com.google.gson.JsonParser().parse(file.readText()).asJsonArray
            owedOnDisk += json.map { it.asJsonObject }.filter { it["username"].asString == "buyer" }.sumOf { it["collectableItems"].asInt }
            true
        }
        BackgroundIo.submit("slow disk") { Thread.sleep(300) }
        assertTrue(GrandExchangeInterface.collectAll(buyer, toBank = true) > 0)
        assertEquals(listOf(0), owedOnDisk, "the collected bones are in the player save AND still owed by the book on disk")

        val tokenInBook = mutableListOf<Boolean>()
        every { serializer.saveClientData(buyer) } answers {
            if (buyer.attr[GeEscrow.PENDING] == null) tokenInBook += file.readText().contains("placed-offer-marker")
            true
        }
        BackgroundIo.submit("slow disk") { Thread.sleep(300) }
        GeEscrow.place(buyer, listOf(Items.COINS_995 to 10), restore = {}) {
            BackgroundIo.submit("book") { file.writeText("placed-offer-marker") }
        }
        assertEquals(listOf(true), tokenInBook, "the marker is gone from the player save before the offer is in the book on disk")
    }

    /** GE-AANBOD-DETAILS: script 594 shows "Retrieving details..." and "N/A" for a placed offer while varp 1109 (the item) is -1. */
    @Test
    fun `viewing a placed offer sends its item, guide price and description`() {
        val service = newService()
        val player = newPlayer(service, "seller")
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 2_000_000, 3, 0)
        DEFINITIONS.get(ItemDef::class.java, DRAGON_BONES).examine = "test examine"
        GrandExchangeInterface.viewOffer(player, 0)
        val def = DEFINITIONS.get(ItemDef::class.java, DRAGON_BONES)
        assertEquals(DRAGON_BONES, player.varps[GrandExchangeInterface.VARP_ITEM].state)
        assertEquals(GrandExchangeInterface.offerGuide(service, def, OfferType.SELL), player.varps[GrandExchangeInterface.VARP_GUIDE].state)
        assertTrue(sent.any { it.toString().contains("test examine") }, "no description sent: $sent")
    }

    /** GE-CRASH-VOLGORDE, tester 03-12: a disk that does not answer in time must never leave a player save newer than the book. */
    @Test
    fun `a stuck disk skips the player save of a collect and the next save follows the book`() {
        val file = File(Files.createTempDirectory("ge-stuck").toFile(), "offers.json")
        val service = newService(file)
        val buyer = newPlayer(service, "buyer")
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 3, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 3, 0)
        service.asyncWrites = true
        var saves = 0
        every { serializer.saveClientData(buyer) } answers { saves++; true }
        val release = java.util.concurrent.CountDownLatch(1)
        BackgroundIo.submit("stuck disk") { release.await() }
        try {
            assertTrue(GrandExchangeInterface.collectAll(buyer, toBank = true) > 0)
            assertEquals(0, saves, "the player was saved while the book on disk still owed the bones")
        } finally {
            release.countDown()
        }
        GeEscrow.persistAfterBook(buyer)
        assertEquals(1, saves, "a save after the disk recovered goes through")
    }

    @Test
    fun `search without a previous item tells the client none and keeps the 667 instruction`() {
        val player = newPlayer(newService())
        GrandExchangeInterface.openItemSearch(player)
        assertTrue("${GrandExchangeInterface.CLIENT_PREFIX}last|-1" in messages(), messages().toString())
        assertEquals("ge_last_search", GrandExchangeInterface.LAST_SEARCH_ATTR.persistenceKey, "the previous search survives a logout")
    }

    @Test
    fun `collect to inventory gives notes for a stack and coins, collect to bank gives the items`() {
        val service = newService(playersOnly = true)
        val seller = newPlayer(service, "seller")
        val buyer = newPlayer(service, "buyer")
        // A player trade: 10 Dragon bones bought at 12,000 offered for 12,500 each - the buyer gets items + change.
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 10, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_500, 10, 0)
        GrandExchangeInterface.collectAll(buyer, toBank = false)
        val notedBar = DEFINITIONS.get(ItemDef::class.java, DRAGON_BONES).noteLinkId
        assertEquals(10, buyer.inventory.getItemCount(notedBar), "a stack of more than one comes as notes")
        assertEquals(0, buyer.inventory.getItemCount(DRAGON_BONES))
        assertEquals(5_000, buyer.inventory.getItemCount(Items.COINS_995), "the change of a cheaper fill")

        GrandExchangeInterface.collectAll(seller, toBank = true)
        assertTrue(seller.bank.getItemCount(Items.COINS_995) > 0, "the seller's coins go to the bank")
        assertEquals(0, seller.inventory.getItemCount(Items.COINS_995))
        assertEquals(null, service.offerInSlot("seller", 0))
        assertEquals(null, service.offerInSlot("buyer", 0))
    }

    @Test
    fun `the Collect button's ops and the collection box's Inventory and Bank buttons reach collect all`() {
        val service = newService()
        val buyer = newPlayer(service, "buyer")
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 3, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 3, 0)
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 2, 1)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 2, 1)
        val g = GrandExchangeInterface
        val collect = g.buttonLabelChild(g.INDEX_COLLECT_FIRST_CHILD)
        // Right-click "Collect to bank" (op2) on the GE screen: the items go to the bank as the item itself.
        assertTrue(g.pressButton(buyer, g.INDEX_BUTTONS, collect, op2 = true))
        assertEquals(5, buyer.bank.getItemCount(DRAGON_BONES))
        verify(atLeast = 1) { serializer.saveClientData(buyer) }
        assertEquals(null, service.offerInSlot("buyer", 0))
        assertEquals(null, service.offerInSlot("buyer", 1))

        // The seller's own boxes 0 and 1 still hold its uncollected coins.
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 4, 2)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 4, 0)
        // The collection box's "Inventory" button: a stack of more than one comes as notes.
        assertTrue(g.pressButton(buyer, g.COLLECTION_BOX_BUTTONS, g.buttonLabelChild(g.BOX_INVENTORY_FIRST_CHILD), op2 = false))
        assertEquals(4, buyer.inventory.getItemCount(DEFINITIONS.get(ItemDef::class.java, DRAGON_BONES).noteLinkId))
        // The sprite child (no ops) is not a button.
        assertEquals(false, g.pressButton(buyer, g.INDEX_BUTTONS, g.INDEX_COLLECT_FIRST_CHILD, op2 = false))
    }

    @Test
    fun `login exposes a retired slot through Collect all and repeated collection cannot double it`() {
        val file = Files.createTempDirectory("ge-retired-slot").resolve("offers.json").toFile()
        val offer = GrandExchangeOffer(1, "buyer", OfferType.BUY, DRAGON_BONES, 100, 2, quantityFilled = 1,
            collectableItems = 1, collectableCoins = 5, slot = 6)
        file.writeText(com.google.gson.Gson().toJson(listOf(offer)))
        val service = newService(file).apply { load() }
        val buyer = newPlayer(service, "buyer")
        val ge = GrandExchangeInterface
        ge.onLogin(buyer)
        assertTrue(messages().any { it.contains("old Grand Exchange slots") })
        repeat(buyer.inventory.capacity) { buyer.inventory.add(Items.ABYSSAL_WHIP, 1) }
        assertEquals(0, ge.collectAll(buyer, toBank = false))
        val stillOwed = assertNotNull(service.offerInSlot("buyer", 6))
        assertEquals(105L to 1, stillOwed.collectableCoins to stillOwed.collectableItems)
        assertTrue(ge.collectAll(buyer, toBank = true) > 0)
        assertEquals(1, buyer.bank.getItemCount(DRAGON_BONES))
        assertEquals(105, buyer.bank.getItemCount(Items.COINS_995))
        assertNull(service.offerInSlot("buyer", 6))
        assertEquals(0, ge.collectAll(buyer, toBank = true))
        assertEquals(1, buyer.bank.getItemCount(DRAGON_BONES))
        assertEquals(105, buyer.bank.getItemCount(Items.COINS_995))
    }

    @Test
    fun `collect keeps what does not fit in its box`() {
        val service = newService()
        val buyer = newPlayer(service, "buyer")
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 1, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 1, 0)
        repeat(28) { buyer.inventory.add(Items.ABYSSAL_WHIP, 1) }
        assertEquals(0, GrandExchangeInterface.collectAll(buyer, toBank = false))
        assertTrue(GrandExchangeInterface.MSG_NO_SPACE in messages())
        val offer = service.offerInSlot("buyer", 0)
        assertNotNull(offer, "nothing collected - the box stays")
        assertEquals(1, offer.collectableItems)
    }

    @Test
    fun `SPELER-20261205-3 a blocked collect at max cash says the coin stack is full, not no space`() {
        val service = newService()
        val buyer = newPlayer(service, "buyer")
        // Free slots and a full coin stack (the owner: 2147M and half an inventory free): the stack cap is the reason.
        buyer.inventory[0] = gg.rsmod.game.model.item.Item(Items.COINS_995, Int.MAX_VALUE)
        assertEquals(GrandExchangeInterface.MSG_MAX_COINS, GrandExchangeInterface.noSpaceMessage(buyer, Items.COINS_995))
        buyer.inventory[1] = gg.rsmod.game.model.item.Item(DRAGON_BONES + 1, Int.MAX_VALUE)
        assertEquals(GrandExchangeInterface.MSG_MAX_STACK, GrandExchangeInterface.noSpaceMessage(buyer, DRAGON_BONES + 1))
        // A really full inventory keeps the space message.
        for (slot in 2 until buyer.inventory.capacity) buyer.inventory[slot] = gg.rsmod.game.model.item.Item(Items.ABYSSAL_WHIP, 1)
        assertEquals(GrandExchangeInterface.MSG_NO_SPACE, GrandExchangeInterface.noSpaceMessage(buyer, Items.COINS_995))
    }

    @Test
    fun `history keeps the newest 20 trades with the fee a sale paid`() {
        val service = newService(playersOnly = true)
        repeat(25) { i ->
            service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000 + i, 1, 0)
            service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000 + i, 1, 0)
            listOf("seller", "buyer").forEach { name ->
                val offer = service.offerInSlot(name, 0)!!
                service.takePart(name, offer.id, coins = true)
                service.takePart(name, offer.id, coins = false)
                service.releaseIfDrained(name, offer.id)
            }
        }
        val sold = service.historyFor("seller")
        assertEquals(GrandExchangeHistory.KEPT, sold.size, "OSRS keeps 20 trades")
        assertEquals(12_024L, sold.first().coins, "newest first")
        assertTrue(sold.all { it.sold })
        assertEquals(sold.first().coins - service.taxPerItem(DRAGON_BONES, 12_024).toLong(), sold.first().coins - sold.first().fee)
    }

    @Test
    fun `history rows read like OSRS script 1645`() {
        val buyOne = GeHistoryEntry(DRAGON_BONES, 1, 12_000, sold = false)
        val buyMany = GeHistoryEntry(DRAGON_BONES, 1_000, 12_000_000, sold = false)
        val sellFee = GeHistoryEntry(DRAGON_BONES, 10, 120_000, sold = true, fee = 2_400)
        val oneCoin = GeHistoryEntry(DRAGON_BONES, 1, 1, sold = false)
        assertEquals("<col=ffb83f>12,000 coins</col>", GrandExchangeHistory.price(buyOne))
        assertEquals("<col=ffb83f>12,000,000 coins</col><br>= 12,000 each", GrandExchangeHistory.price(buyMany))
        assertEquals("<col=ffb83f>117,600 coins</col><br><col=9f9f9f>(120,000 - 2,400)</col><br>= 11,760 each", GrandExchangeHistory.price(sellFee))
        assertEquals("<col=ffb83f>1 coin</col>", GrandExchangeHistory.price(oneCoin))
        val rows = GrandExchangeHistory.rows(listOf(sellFee, buyMany)) { "Dragon bones" }
        assertEquals(GrandExchangeHistory.Row("Sold:", "Dragon bones", "10", GrandExchangeHistory.price(sellFee)), rows[0])
        assertEquals(GrandExchangeHistory.Row("Bought:", "Dragon bones", "1,000", GrandExchangeHistory.price(buyMany)), rows[1])
        assertEquals(GrandExchangeHistory.Row("", "", "", ""), rows[2])
        assertEquals(GrandExchangeHistory.KEPT, rows.size, "one row per kept trade (OSRS shows 20)")
        assertEquals(GrandExchangeHistory.LEGACY.rows, GrandExchangeHistory.rows(listOf(sellFee), GrandExchangeHistory.LEGACY.rows) { "Dragon bones" }.size)
    }

    @Test
    fun `history opens with OSRS title, row ops for filled rows and no ops for empty rows`() {
        val service = newService(playersOnly = true)
        service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000, 1, 0)
        service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000, 1, 0)
        val offer = service.offerInSlot("buyer", 0)!!
        service.takePart("buyer", offer.id, coins = false)
        service.releaseIfDrained("buyer", offer.id)
        // The 667 five-row screen (what a cache without GeHistoryInterfaceImportTool holds).
        val legacy = GrandExchangeHistory.LEGACY
        GrandExchangeHistory.open(newPlayer(service, "buyer"), legacy)
        val scripts = sent.filterIsInstance<RunClientScriptMessage>().filter { it.id == GrandExchangeHistory.SCRIPT_RSPS_SET_OPS }
        assertEquals(1, scripts.size, "one filled row")
        val events = sent.filterIsInstance<IfSetEventsMessage>().filter { it.hash shr 16 == GrandExchangeHistory.INTERFACE }
        assertEquals(legacy.rows, events.size)
        assertEquals(GrandExchangeHistory.ROW_EVENTS, events.first { it.hash and 0xFFFF == legacy.hit[0] }.setting)
        assertTrue(events.filter { it.hash and 0xFFFF != legacy.hit[0] }.all { it.setting == 0 })
        assertTrue(sent.filterIsInstance<RunClientScriptMessage>().none { it.id == DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT }, "the 667 rows do not scroll")
        assertEquals(2 or 1024, GrandExchangeHistory.ROW_EVENTS, "op1 Buy-offer (IF_BUTTON1 61) + op10 Examine (IF_BUTTON10 25)")
    }

    @Test
    fun `the 20-row history shows every kept trade, gives every filled row its ops and scrolls`() {
        val service = newService(playersOnly = true)
        val trades = 13
        repeat(trades) { i ->
            service.submit("seller", OfferType.SELL, DRAGON_BONES, 12_000 + i, 1, 0)
            service.submit("buyer", OfferType.BUY, DRAGON_BONES, 12_000 + i, 1, 0)
            listOf("seller", "buyer").forEach { name ->
                val offer = service.offerInSlot(name, 0)!!
                service.takePart(name, offer.id, coins = true)
                service.takePart(name, offer.id, coins = false)
                service.releaseIfDrained(name, offer.id)
            }
        }
        assertEquals(trades, service.historyFor("buyer").size)
        val current = GrandExchangeHistory.CURRENT
        val tool = GeHistoryInterfaceImportTool
        GrandExchangeHistory.open(newPlayer(service, "buyer"), current)
        val texts = sent.filterIsInstance<IfSetTextMessage>().filter { it.parent == GrandExchangeHistory.INTERFACE }.associate { it.child to it.text }
        // Rows beyond the 667 five (5..12) are filled on their own components; the rest are cleared.
        (0 until trades).forEach { row ->
            assertEquals("Bought:", texts[current.type[row]], "row $row type")
            assertEquals("Dragon bones", texts[current.name[row]], "row $row name")
            assertEquals("1", texts[current.amount[row]], "row $row quantity")
        }
        assertEquals("<col=ffb83f>12,012 coins</col>", texts[current.price[0]], "newest first")
        (trades until current.rows).forEach { row -> assertEquals("", texts[current.type[row]], "row $row empty") }
        assertEquals(4 * current.rows, (current.type + current.amount + current.name + current.price).distinct().size)
        // Every filled row gets Buy-offer / Examine on its own hit layer; empty rows get no ops.
        val opRows = sent.filterIsInstance<RunClientScriptMessage>().filter { it.id == GrandExchangeHistory.SCRIPT_RSPS_SET_OPS }.map { (it.args[0] as Int) and 0xFFFF }
        assertEquals((0 until trades).map { current.hit[it] }, opRows)
        val events = sent.filterIsInstance<IfSetEventsMessage>().filter { it.hash shr 16 == GrandExchangeHistory.INTERFACE }.associate { (it.hash and 0xFFFF) to it.setting }
        assertEquals(current.hit.toSet() + current.exchange, events.keys)
        assertEquals(GrandExchangeHistory.EXCHANGE_EVENTS, events[tool.EXCHANGE_BUTTON], "the Exchange button back to the offers (OSRS 383:2)")
        (0 until current.rows).forEach { row -> assertEquals(if (row < trades) GrandExchangeHistory.ROW_EVENTS else 0, events[current.hit[row]], "row $row events") }
        // The list scrolls over the trades there are.
        val scroll = sent.filterIsInstance<RunClientScriptMessage>().single { it.id == DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT }
        assertEquals(listOf<Any>((GrandExchangeHistory.INTERFACE shl 16) or tool.LIST, (GrandExchangeHistory.INTERFACE shl 16) or tool.SCROLLBAR, trades * tool.ROW_HEIGHT), scroll.args.toList())
        // A click on any row's component reaches that row (both layouts are bound by the clerk plugin).
        (0 until current.rows).forEach { row -> assertEquals(row, GrandExchangeHistory.rowOf(current.hit[row])) }
        (0 until GrandExchangeHistory.LEGACY.rows).forEach { row -> assertEquals(row, GrandExchangeHistory.rowOf(GrandExchangeHistory.LEGACY.hit[row])) }
        assertTrue(GrandExchangeHistory.ROW_COMPONENTS.containsAll(current.hit.toList() + GrandExchangeHistory.LEGACY.hit.toList()))
        assertEquals(-1, GrandExchangeHistory.rowOf(GrandExchangeHistory.TITLE))
        // The layout is chosen by 643's component count: the 667 cache (51) or the tool's list (147).
        assertTrue(GrandExchangeHistory.layoutFor(tool.LEGACY_COMPONENT_COUNT) === GrandExchangeHistory.LEGACY)
        assertTrue(GrandExchangeHistory.layoutFor(tool.COMPONENT_COUNT) === current)
        assertEquals(GrandExchangeHistory.KEPT, current.rows)
    }

    @Test
    fun `buttons carry the OSRS labels and ops and sit inside their layers`() {
        val g = GrandExchangeInterface
        assertEquals(listOf("History" to listOf("History"), "Collect" to listOf("Collect to inventory", "Collect to bank")), g.INDEX_BUTTONS.map { it.label to listOf(it.op1, it.op2).filter { o -> o.isNotEmpty() } })
        assertEquals(listOf("Inventory" to "Collect to inventory", "Bank" to "Collect to bank"), g.COLLECTION_BOX_BUTTONS.map { it.label to it.op1 })
        g.INDEX_BUTTONS.forEach { b ->
            assertTrue(b.x >= 21 && b.x + b.width <= 492 && b.y + b.height <= 80, "105:17 ${b.label} must stay above the offer boxes (y 80) inside the frame")
            assertEquals(g.MAIN, b.layer shr 16)
            assertEquals(g.INDEX_LAYER, b.layer and 0xFFFF)
        }
        g.COLLECTION_BOX_BUTTONS.forEach { b ->
            assertTrue(b.x + b.width <= 342 && b.y + b.height <= 39, "109:1 ${b.label} must stay left of the close button and above the boxes")
        }
        // Ten children per button (nine 667 stone pieces, then the label), in order without gaps (the client's CC_CREATE refuses a gap).
        assertEquals(10, g.BUTTON_CHILDREN)
        listOf(g.INDEX_BUTTONS, g.COLLECTION_BOX_BUTTONS).forEach { buttons ->
            assertEquals(buttons.indices.map { it * g.BUTTON_CHILDREN }, buttons.map { it.firstChild })
            buttons.forEach { b -> assertEquals(b.firstChild + 9, g.buttonLabelChild(b.firstChild), "${b.label}: the label is the last child") }
            // The stone border is 9 px on every side (cache script 680): a button needs room for both borders.
            buttons.forEach { b -> assertTrue(b.width > 18 && b.height > 18, "${b.label} ${b.width}x${b.height}") }
        }
        // A click on any other child (a stone piece) is no button.
        val service = newService()
        assertTrue(!g.pressButton(newPlayer(service), g.INDEX_BUTTONS, g.INDEX_HISTORY_FIRST_CHILD, op2 = false))
        assertTrue(!g.pressButton(newPlayer(service), g.INDEX_BUTTONS, g.INDEX_COLLECT_FIRST_CHILD + 4, op2 = false))
        assertEquals(6, g.INDEX_BUTTONS[1].events, "Collect: op1 + op2")
        assertEquals(2, g.INDEX_BUTTONS[0].events, "History: op1")
    }

    @Test
    fun `the button layers are layers in the 667 cache and the history rows exist`() {
        // Dynamic children are drawn only under a LAYER (client InterfaceManager.draw); new-format byte 0 = -1, byte 1 = type.
        listOf(GrandExchangeInterface.MAIN to GrandExchangeInterface.INDEX_LAYER, GrandExchangeInterface.COLLECTION_BOX to GrandExchangeInterface.COLLECTION_BOX_LAYER)
            .forEach { (i, c) ->
                val data = LIBRARY.data(3, i, c)!!
                assertEquals(-1, data[0].toInt(), "$i:$c format")
                assertEquals(0, data[1].toInt(), "$i:$c must be a LAYER")
            }
        (GrandExchangeHistory.LEGACY.hit.toList() + GrandExchangeHistory.TITLE).forEach { assertNotNull(LIBRARY.data(3, GrandExchangeHistory.INTERFACE, it), "643:$it") }
        assertNotNull(LIBRARY.data(3, GrandExchangeInterface.ITEM_SEARCH, GrandExchangeInterface.SEARCH_TEXT))
    }

    @Test
    fun `the 78 client knows the same script ids and side channel`() {
        val source = Paths.get("..", "..", "..", "..", "2011scape-client", "2011scape-client", "runescape", "src", "main", "java", "RspsGrandExchange.java").toFile()
        if (!source.isFile) return
        val text = source.readText()
        assertTrue("SCRIPT_BUTTON = ${GrandExchangeInterface.SCRIPT_RSPS_BUTTON};" in text)
        assertTrue("SCRIPT_SET_OPS = ${GrandExchangeHistory.SCRIPT_RSPS_SET_OPS};" in text)
        // Server and client agree on the button's children: nine stone pieces + the label.
        assertTrue("BUTTON_PIECES = ${GrandExchangeInterface.BUTTON_CHILDREN - 1};" in text)
        assertTrue("BUTTON_CHILDREN = BUTTON_PIECES + 1;" in text)
        assertTrue("PREFIX = \"${GrandExchangeInterface.CLIENT_PREFIX}\";" in text)
    }

    companion object {
        const val STEEL_TITAN_POUCH = 12790
        const val DRAGON_BONES = 536

        /** Any id: a bank placeholder is the linked id with amount 0 (Bank.removePlaceholder). */

        private val DEFINITIONS = DefinitionSet()
        private lateinit var LIBRARY: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            LIBRARY = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            DEFINITIONS.loadAll(LIBRARY)
            var id = -1
            File(Paths.get("..", "..", "data", "cfg", "items.yml").toFile().path).forEachLine { line ->
                when {
                    line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                    line.startsWith("  tradeable: ") && id >= 0 ->
                        DEFINITIONS.getNullable(ItemDef::class.java, id)?.tradeable = line.removePrefix("  tradeable: ").trim() == "true"
                }
            }
        }

        @AfterClass
        @JvmStatic
        fun close() {
            LIBRARY.close()
        }
    }
}
