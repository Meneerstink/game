package gg.rsmod.plugins.content.starter

import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.fs.def.VarpDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.message.impl.MinimapToggleMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.game.system.GameSystem
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.netty.channel.embedded.EmbeddedChannel
import java.io.File
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstLoginTests {
    @Test
    fun `first login starts at home with a welcome followed by other chat and a full hour of protection`() {
        val (client, messages) = player()
        client.attr[NEW_ACCOUNT_ATTR] = true
        client.login()

        assertInWorld(client, messages)
        assertEquals(listOf(WELCOME, OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message }.take(2))
        assertTrue(BeginnerProtection.isProtected(client))
        assertEquals(6000, client.timers[NEW_PLAYER_PROTECTION_TIMER])
    }

    @Test
    fun `relogin after immediate disconnect keeps the saved protection without replaying the welcome`() {
        val (client, _) = player()
        client.attr[NEW_ACCOUNT_ATTR] = true
        client.login()
        assertTrue(BeginnerProtection.isProtected(client))
        client.timers[NEW_PLAYER_PROTECTION_TIMER] = 5999
        client.handleLogout()
        val persisted = client.timers.toPersistentTimers().single { it.identifier == NEW_PLAYER_PROTECTION_TIMER.persistenceKey }
        assertFalse(persisted.tickOffline)

        val (returning, messages) = player()
        returning.timers[NEW_PLAYER_PROTECTION_TIMER] = persisted.timeLeft
        returning.login()
        assertInWorld(returning, messages)
        assertEquals(5999, returning.timers[NEW_PLAYER_PROTECTION_TIMER])
        assertEquals(listOf(OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message })
    }

    @Test
    fun `existing player with an unfinished legacy intro enters the world normally`() {
        val (client, messages) = player()
        val oldIntroSeen = AttributeKey<Boolean>("tutor_intro_seen")
        client.attr[oldIntroSeen] = false
        client.login()

        assertInWorld(client, messages)
        assertEquals(false, client.attr[oldIntroSeen])
        assertFalse(BeginnerProtection.isProtected(client))
        assertEquals(listOf(OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message })
    }

    private fun assertInWorld(client: Client, messages: List<Message>) {
        assertEquals(spawn, client.tile)
        assertEquals(LockState.NONE, client.lock)
        assertFalse(client.invisible)
        assertEquals(-1, client.interfaces.getModal())
        assertTrue(messages.none { it is MinimapToggleMessage && it.state != 0 })
        assertTrue(messages.filterIsInstance<MessageGameMessage>().none { it.message.startsWith("${ClientHud.PREFIX}cine|") })
    }

    private val context = mockk<GameContext>(relaxed = true) {
        every { playerLimit } returns 16
        every { skillCount } returns 25
        every { home } returns Tile(3162, 3490, 0)
    }
    private val spawn = Tile(context.home).transform(0, -1)
    private val world = spyk(World(context, mockk<DevContext>(relaxed = true))).also { world ->
        world.coroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        val prayerVarbit = VarbitDef(9816).apply {
            varp = 1
            endBit = 7
        }
        val definitions = mockk<DefinitionSet> {
            every { getAllKeys(VarpDef::class.java) } returns setOf(prayerVarbit.varp, Bank.LAST_X_INPUT)
            every { getCount(VarbitDef::class.java) } returns 1
            every { get(VarbitDef::class.java, prayerVarbit.id) } returns prayerVarbit
            every { get(ItemDef::class.java, any()) } answers {
                ItemDef(secondArg()).apply {
                    if (id == NewPlayerConfig.current.starterChestItem || id == PvpRespawnChest.ITEM) {
                        inventoryMenu[0] = "Open"
                    }
                    stacks = id == Items.COINS_995 || id == Items.TELEPORT_TO_HOUSE
                }
            }
        }
        every { world.definitions } returns definitions
        world.plugins.bindLogin { (ctx as Client).message(OTHER_LOGIN_MESSAGE) }
        val previousTestMode = System.setProperty("rsps.testServer", "true")
        try {
            scriptLoader.loadClass("gg.rsmod.plugins.content.starter.Starter_kit_plugin")
                .getConstructor(PluginRepository::class.java, World::class.java, Server::class.java)
                .newInstance(world.plugins, world, mockk<Server>(relaxed = true))
        } finally {
            if (previousTestMode == null) System.clearProperty("rsps.testServer")
            else System.setProperty("rsps.testServer", previousTestMode)
        }
    }

    private fun player(): Pair<Client, List<Message>> {
        val messages = mutableListOf<Message>()
        val system = mockk<GameSystem>(relaxed = true)
        every { system.write(any()) } answers { messages += firstArg<Message>() }
        val client = Client(EmbeddedChannel(), world).apply {
            username = "login"
            loginUsername = username
            tile = spawn
            gameSystem = system
        }
        assertTrue(world.register(client))
        return client to messages
    }

    private companion object {
        const val WELCOME = "Welcome to Deadman mode. On these worlds, you die."
        const val OTHER_LOGIN_MESSAGE = "A regular login message."
        val scriptLoader = URLClassLoader(
            arrayOf(File("scripts/build/classes/kotlin/main").toURI().toURL()),
            FirstLoginTests::class.java.classLoader,
        )
    }
}
