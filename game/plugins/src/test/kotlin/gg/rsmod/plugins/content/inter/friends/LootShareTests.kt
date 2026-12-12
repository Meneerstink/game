package gg.rsmod.plugins.content.inter.friends

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.DamageMap
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.social.FriendsChat
import gg.rsmod.game.model.social.FriendsChatChannel
import gg.rsmod.game.model.social.FriendsChatRank
import gg.rsmod.game.model.social.FriendsChatSettings
import gg.rsmod.game.service.game.ItemMetadataService
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** LootShare / CoinShare (2026-09-24): the 667 varbits it drives exist, and every npc drop goes through the one shared path. */
class LootShareTests {
    @Test
    fun `three players only share eligible drops and each coin payout lands once on the ground`() {
        val world = mockk<World>(relaxed = true)
        val chat = mockk<FriendsChat>()
        val channel = FriendsChatChannel("killer", chat)
        val settings = FriendsChatSettings(lootShareRank = FriendsChatRank.RECRUIT)
        val tile = Tile(3000, 5000, 0)
        val active = DEFINITIONS.get(VarbitDef::class.java, LootShare.ACTIVE_VARBIT)
        every { world.friendsChat } returns chat
        every { world.definitions } returns DEFINITIONS
        every { world.instanceAllocator.getMap(tile) } returns null
        every { world.getMultiCombatRegions() } returns setOf(tile.regionId)
        every { chat.settingsOf(channel.owner) } returns settings
        every { chat.eachMember(any(), any(), any()) } answers {
            firstArg<Iterable<Player>>().forEach(thirdArg<(Player) -> Unit>())
        }

        fun player(name: String): Player {
            val player = mockk<Player>(relaxed = true)
            every { player.username } returns name
            every { player.world } returns world
            every { player.tile } returns tile
            every { player.uid } returns PlayerUID(name)
            every { player.isOnline } returns true
            every { player.attr } returns AttributeMap()
            every { player.varps.getBit(active.varp, active.startBit, active.endBit) } returns 1
            every { chat.channelOf(player) } returns channel
            every { chat.rankOf(channel.owner, player) } returns FriendsChatRank.RECRUIT
            channel.add(player)
            return player
        }

        val killer = player("killer")
        val second = player("second")
        val third = player("third")
        val all = listOf(killer, second, third)
        val damage = DamageMap()
        val npc = mockk<Npc>()
        every { world.npcs } returns PawnList<Npc>(arrayOf(null, npc))
        every { npc.isDead() } returns true
        every { npc.tile } returns tile
        every { npc.damageMap } returns damage
        assertNull(LootShare.sharers(killer, tile))
        damage.add(killer, 50)
        damage.add(second, 30)
        assertEquals(listOf(killer, second), LootShare.sharers(killer, tile))
        damage.add(third, 20)
        assertEquals(all, LootShare.sharers(killer, tile))

        every { third.varps.getBit(active.varp, active.startBit, active.endBit) } returns 0
        assertEquals(listOf(killer, second), LootShare.sharers(killer, tile))
        every { third.varps.getBit(active.varp, active.startBit, active.endBit) } returns 1
        every { third.isOnline } returns false
        assertEquals(listOf(killer, second), LootShare.sharers(killer, tile))
        every { third.isOnline } returns true
        channel.remove(third)
        assertEquals(listOf(killer, second), LootShare.sharers(killer, tile))
        channel.add(third)
        every { killer.varps.getBit(active.varp, active.startBit, active.endBit) } returns 0
        assertNull(LootShare.sharers(killer, tile))
        every { killer.varps.getBit(active.varp, active.startBit, active.endBit) } returns 1

        val payouts = mutableListOf<GroundItem>()
        every { world.spawn(capture(payouts)) } answers { }
        val itemDrops = mutableListOf<Pair<Item, Player>>()
        val spawn: (Item, Player) -> Unit = { item, owner -> itemDrops += item to owner }
        val valuable = Item(Items.ARMADYL_GODSWORD)
        val value = DEFINITIONS.get(ItemDef::class.java, valuable.id).cost
        assertTrue(value > LootShare.COIN_SHARE_MINIMUM)
        assertTrue(DEFINITIONS.get(ItemDef::class.java, valuable.id).tradeable)
        assertTrue(LootShare.share(world, killer, all, valuable, tile, spawn))
        assertEquals(listOf(valuable to killer), itemDrops)
        assertTrue(payouts.isEmpty())

        itemDrops.clear()
        settings.coinShare = true
        all.forEach { every { it.inventory.freeSlotCount } returns 0 }
        assertTrue(LootShare.share(world, killer, assertNotNull(LootShare.sharers(killer, tile)), valuable, tile, spawn))
        assertTrue(itemDrops.isEmpty())
        assertEquals(all.size, payouts.size)
        assertEquals(value.toLong(), payouts.sumOf { it.amount.toLong() })
        all.forEach { recipient ->
            val payout = payouts.single { it.isOwnedBy(recipient) }
            assertEquals(Items.COINS_995, payout.item)
            assertTrue(!payout.mergeStacks)
            verify(exactly = 1) {
                recipient.write(match<MessageGameMessage> {
                    it.type == ChatMessageType.FRIENDS_CHAT_NOTIFICATION.id && it.message.startsWith("You received ${payout.amount} gold")
                })
            }
        }

        val personal = Item(Items.FIRE_CAPE)
        assertTrue(!DEFINITIONS.get(ItemDef::class.java, personal.id).tradeable)
        assertTrue(LootShare.share(world, killer, all, personal, tile, spawn))
        assertEquals(listOf(personal to killer), itemDrops)
        assertEquals(all.size, payouts.size)
    }

    @Test
    fun `coin split preserves the full value across three recipients`() {
        val payouts = assertNotNull(LootShare.coinSplits(100_001L, 3))
        assertEquals(listOf(33_334, 33_334, 33_333), payouts)
        assertEquals(100_001L, payouts.sumOf { it.toLong() })
    }

    @Test
    fun `unrepresentable payouts retain the item instead of truncating coins`() {
        assertEquals(List(3) { Int.MAX_VALUE }, LootShare.coinSplits(Int.MAX_VALUE.toLong() * 3, 3))
        assertNull(LootShare.coinSplits(Int.MAX_VALUE.toLong() * 3 + 1, 3))
    }

    @Test
    fun `the lootshare and coinshare varbits exist in the 667 cache`() {
        listOf(LootShare.ACTIVE_VARBIT, LootShare.LOADING_VARBIT, LootShare.COIN_SHARE_VARBIT, LootShare.COIN_SHARE_SETTING_VARBIT).forEach { id ->
            assertNotNull(DEFINITIONS.getNullable(VarbitDef::class.java, id), "varbit $id")
        }
    }

    @Test
    fun `npc kill drops are shared in one place and non-stackable drops keep their owner`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/drops/DropTableFactory.kt").readText()
        assertTrue("LootShare.sharers(player, tile)" in source)
        assertTrue("GroundItem(item.id, 1, tile, owner as? Player)" in source, "each split item is owned by the killer")
        val friendsChat = File("src/main/kotlin/gg/rsmod/plugins/content/inter/friends/friends_chat.plugin.kts").readText()
        assertTrue("not available on this server" !in friendsChat)
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            val world = mockk<World>()
            every { world.definitions } returns DEFINITIONS
            ItemMetadataService().init(
                mockk(),
                world,
                ServerProperties().loadMap(mapOf("path" to "../../data/cfg/items.yml")),
            )
        }
    }
}
