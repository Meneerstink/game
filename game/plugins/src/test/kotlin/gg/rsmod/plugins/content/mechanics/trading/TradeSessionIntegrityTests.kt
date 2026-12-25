package gg.rsmod.plugins.content.mechanics.trading

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.BeforeClass

/**
 * The trade works on a snapshot of each inventory and writes it back on completion. These tests
 * pin the guard that refuses to complete when a real inventory no longer matches its snapshot
 * (death loot removal, unequip, queued task), which previously duplicated or destroyed items.
 */
class TradeSessionIntegrityTests {
    @Test
    fun `unchanged inventories complete and swap the offers`() {
        val (a, b) = pair()
        a.inventory[0] = Item(WHIP, 1)
        b.inventory[0] = Item(COINS, 1000)
        val sa = TradeSession(a, b)
        val sb = TradeSession(b, a)
        a.attr[TRADE_SESSION_ATTR] = sa
        b.attr[TRADE_SESSION_ATTR] = sb

        sa.offer(0, 1)
        sb.offer(0, 1000)
        assertEquals(1, sa.container.getItemCount(WHIP), "whip offered")
        assertEquals(1000, sb.container.getItemCount(COINS), "coins offered")
        acceptBoth(a, b)
        assertNotNull(a.getTradeSession(), "session survives the first accept round")
        assertNotNull(b.getTradeSession(), "partner session survives the first accept round")
        acceptBoth(a, b)

        assertEquals(1000, a.inventory.getItemCount(COINS))
        assertEquals(0, a.inventory.getItemCount(WHIP))
        assertEquals(1, b.inventory.getItemCount(WHIP))
        assertEquals(0, b.inventory.getItemCount(COINS))
        assertNull(a.attr[TRADE_SESSION_ATTR])
        assertNull(b.attr[TRADE_SESSION_ATTR])
    }

    @Test
    fun `an offered item removed from the real inventory mid-trade cancels instead of duplicating`() {
        val (a, b) = pair()
        a.inventory[0] = Item(WHIP, 1)
        b.inventory[0] = Item(COINS, 1000)
        val sa = TradeSession(a, b)
        val sb = TradeSession(b, a)
        a.attr[TRADE_SESSION_ATTR] = sa
        b.attr[TRADE_SESSION_ATTR] = sb

        sa.offer(0, 1)
        sb.offer(0, 1000)
        acceptBoth(a, b)

        // Death (or anything else) takes the whip out of the real inventory while the trade is open.
        a.inventory[0] = null

        acceptBoth(a, b)

        assertEquals(0, a.inventory.getItemCount(WHIP), "the removed whip must not come back")
        assertEquals(0, a.inventory.getItemCount(COINS), "no coins may move on a cancelled trade")
        assertEquals(1000, b.inventory.getItemCount(COINS))
        assertEquals(0, b.inventory.getItemCount(WHIP))
        assertNull(a.attr[TRADE_SESSION_ATTR])
        assertNull(b.attr[TRADE_SESSION_ATTR])
    }

    @Test
    fun `an item added to the real inventory mid-trade cancels instead of being destroyed`() {
        val (a, b) = pair()
        a.inventory[0] = Item(WHIP, 1)
        val sa = TradeSession(a, b)
        val sb = TradeSession(b, a)
        a.attr[TRADE_SESSION_ATTR] = sa
        b.attr[TRADE_SESSION_ATTR] = sb

        sa.offer(0, 1)
        acceptBoth(a, b)
        // e.g. an unequip landing in the real inventory after the snapshot was taken
        a.inventory[5] = Item(DAGGER, 1)
        acceptBoth(a, b)

        assertEquals(1, a.inventory.getItemCount(DAGGER), "the unequipped dagger must survive")
        assertEquals(1, a.inventory.getItemCount(WHIP))
        assertEquals(0, b.inventory.getItemCount(WHIP))
    }

    @Test
    fun `item attributes such as charges survive offer, remove and completion`() {
        val (a, b) = pair()
        a.inventory[0] = Item(WHIP, 1).apply { attr[gg.rsmod.game.model.item.ItemAttribute.CHARGES] = 42 }
        val sa = TradeSession(a, b)
        val sb = TradeSession(b, a)
        a.attr[TRADE_SESSION_ATTR] = sa
        b.attr[TRADE_SESSION_ATTR] = sb

        sa.offer(0, 1)
        assertEquals(42, sa.container[0]?.attr?.get(gg.rsmod.game.model.item.ItemAttribute.CHARGES), "charges kept in the offer")
        sa.remove(0, 1)
        assertEquals(42, sa.inventory.filterNotNull().first().attr[gg.rsmod.game.model.item.ItemAttribute.CHARGES], "charges kept after remove")
        sa.offer(0, 1)
        acceptBoth(a, b)
        acceptBoth(a, b)

        val received = b.inventory.filterNotNull().first { it.id == WHIP }
        assertEquals(42, received.attr[gg.rsmod.game.model.item.ItemAttribute.CHARGES], "charges kept by the receiver")
    }

    @Test
    fun `trade requests expire, drop offline senders and are capped`() {
        val (a, b) = pair()
        val world = a.world
        var cycle = 1000
        every { world.currentCycle } answers { cycle }
        every { a.isOnline } returns true
        every { b.isOnline } returns true

        b.addTradeRequest(a)
        assertTrue(b.hasTradeRequestFrom(a), "fresh request is open")
        cycle += TRADE_REQUEST_TICKS
        assertTrue(b.hasTradeRequestFrom(a), "still open at the limit")
        cycle += 1
        assertFalse(b.hasTradeRequestFrom(a), "expired one tick past the limit")

        b.addTradeRequest(a)
        every { a.isOnline } returns false
        assertFalse(b.hasTradeRequestFrom(a), "a logged-out sender is forgotten")
        every { a.isOnline } returns true

        repeat(TRADE_REQUEST_CAPACITY + 5) { i ->
            val sender = newPlayer(world, "s$i")
            every { sender.isOnline } returns true
            cycle += 1
            b.addTradeRequest(sender)
        }
        assertEquals(TRADE_REQUEST_CAPACITY, b.getTradeRequests().size, "only the newest requests are kept")
    }

    private fun openTrade(a: Player, b: Player): Pair<TradeSession, TradeSession> {
        val sessions = TradeSession(a, b) to TradeSession(b, a)
        a.attr[TRADE_SESSION_ATTR] = sessions.first
        b.attr[TRADE_SESSION_ATTR] = sessions.second
        return sessions
    }

    @Test
    fun `a window closed after accepting ends the trade and frees both players`() {
        for (secondScreen in listOf(false, true)) {
            val (a, b) = pair()
            val (sa, _) = openTrade(a, b)
            if (secondScreen) acceptBoth(a, b)
            sa.progress()
            // The first screen making way for the second one is not a close.
            if (secondScreen) sa.windowClosed(TradeSession.TRADE_INTERFACE)
            assertNotNull(a.getTradeSession())

            sa.windowClosed(if (secondScreen) TradeSession.ACCEPT_INTERFACE else TradeSession.TRADE_INTERFACE)

            assertNull(a.getTradeSession(), "second screen: $secondScreen")
            assertNull(b.getTradeSession())
            io.mockk.verify { a.unlock() }
            io.mockk.verify { b.unlock() }
        }
    }

    @Test
    fun `a stack that joins a carried one fits a full inventory, a new item does not`() {
        val (a, b) = pair()
        a.inventory[0] = Item(COINS, 50)
        for (slot in 1 until 28) a.inventory[slot] = Item(WHIP, 1)
        b.inventory[0] = Item(COINS, 1000)
        b.inventory[1] = Item(DAGGER, 1)
        val (_, sb) = openTrade(a, b)
        sb.offer(0, 1000)
        acceptBoth(a, b)
        acceptBoth(a, b)
        assertEquals(1050, a.inventory.getItemCount(COINS))
        assertEquals(0, b.inventory.getItemCount(COINS))

        val (_, again) = openTrade(a, b)
        again.offer(1, 1)
        acceptBoth(a, b)
        assertNull(a.getTradeSession(), "no slot for the dagger")
        assertEquals(1, b.inventory.getItemCount(DAGGER))
    }

    @Test
    fun `an ended session ignores a late amount prompt and the overlay reads the trade's own inventory`() {
        val (a, b) = pair()
        a.inventory[0] = Item(COINS, 1000)
        val (sa, _) = openTrade(a, b)
        sa.decline()
        sa.offer(0, 1000)
        assertEquals(0, sa.container.getItemCount(COINS))
        val plugin = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/trading/trading.plugin.kts").readText()
        assertTrue("val inventory = trade.inventory" in plugin)
        listOf("TRADE_INTERFACE", "ACCEPT_INTERFACE").forEach {
            assertTrue("on_interface_close($it) { player.getTradeSession()?.windowClosed($it) }" in plugin, it)
        }
    }

    @Test
    fun `negative offer amounts are ignored`() {
        val (a, b) = pair()
        a.inventory[0] = Item(COINS, 1000)
        val sa = TradeSession(a, b)
        a.attr[TRADE_SESSION_ATTR] = sa
        b.attr[TRADE_SESSION_ATTR] = TradeSession(b, a)

        sa.offer(0, -1)
        sa.offer(0, 0)

        assertEquals(0, sa.container.getItemCount(COINS))
        assertEquals(1000, sa.inventory.getItemCount(COINS))
    }

    private fun acceptBoth(
        a: Player,
        b: Player,
    ) {
        a.getTradeSession()?.progress()
        b.getTradeSession()?.progress()
    }

    private fun pair(): Pair<Player, Player> {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        // A15: the trade value reads the Grand Exchange price (GePrice); this fixture has no exchange service, so the OSRS/cache seed is used.
        every { world.getService(GrandExchangeService::class.java, any()) } returns null
        val a = newPlayer(world, "a")
        val b = newPlayer(world, "b")
        return a to b
    }

    private fun newPlayer(
        world: World,
        name: String,
    ): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.username } returns name
        every { player.attr } returns AttributeMap()
        every { player.tile } returns Tile(3200, 3200, 0)
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.varcs } returns MutableList(4096) { 0 }
        return player
    }

    companion object {
        private const val WHIP = 4151
        private const val COINS = 995
        private const val DAGGER = 1205

        private val DEFINITIONS = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            DEFINITIONS.loadAll(store)
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
            // `tradeable` comes from items.yml via ItemMetadataService, which this fixture does not load.
            listOf(WHIP, COINS, DAGGER).forEach { DEFINITIONS.get(ItemDef::class.java, it).tradeable = true }
        }
    }
}
