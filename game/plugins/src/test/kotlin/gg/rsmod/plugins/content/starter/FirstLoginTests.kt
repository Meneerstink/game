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
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.attr.FIRST_LOGIN_SETUP
import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.FIRST_LOGIN_WELCOME
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.game.service.serializer.PlayerLoadResult
import gg.rsmod.game.service.serializer.PlayerSerializerService
import gg.rsmod.game.service.serializer.json.JsonPlayerSerializer
import gg.rsmod.game.system.GameSystem
import gg.rsmod.net.codec.login.LoginRequest
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection
import gg.rsmod.plugins.content.mechanics.pvp.DangerWarning
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.newplayer.DeathsDelegate
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig
import gg.rsmod.plugins.content.quests.foundation.QuestChoices
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.netty.channel.embedded.EmbeddedChannel
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FirstLoginTests {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `first login starts in Lumbridge with a welcome followed by other chat and a full hour of protection`() {
        val (client, messages) = player()
        client.attr[NEW_ACCOUNT_ATTR] = true
        client.login()

        // The account is created on its tile by the engine (PlayerSerializerService.newPlayerTile); the login hook never moves it.
        assertInWorld(client, messages)
        assertEquals(listOf(WELCOME, OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message })
        assertTrue(BeginnerProtection.isProtected(client))
        assertEquals(6000, client.timers[NEW_PLAYER_PROTECTION_TIMER])
        // INTRO-NIEUW/05 (owner 04-12): the dangerous-area warning starts on for a new character.
        assertTrue(DangerWarning.isActive(client))
        // INTRO-NIEUW/07-08: Death's Delegate's welcome is pending until he (or the office portal) sends the player on.
        assertTrue(gg.rsmod.plugins.content.newplayer.DeathsDelegate.pending(client))
    }

    @Test
    fun `the first-login tile and Nigel stand in the guarded Lumbridge zone`() {
        assertEquals("Lumbridge", GuardedZones.zoneAt(NewPlayerConfig.FIRST_LOGIN_TILE)?.name)
        // OSRS Wiki Nigel map2 (Deadman worlds): Lumbridge graveyard 3245/3200 r=3 - data/world_edits.json npc_spawn 15316.
        for (dx in -3..3) for (dz in -3..3) {
            assertEquals("Lumbridge", GuardedZones.zoneAt(Tile(3245 + dx, 3200 + dz, 0))?.name, "Nigel tile ${3245 + dx},${3200 + dz}")
        }
        // INTRO-NIEUW/04: loading the config hands the tile to the engine, which creates a new account there (before its first map).
        val loaded = NewPlayerConfig.reload(File("../../data/cfg/new_player.yml"))
        assertEquals(NewPlayerConfig.FIRST_LOGIN_TILE, loaded.firstLoginTile)
        // INTRO-NIEUW/07-08: created in Death's Office; Death's Delegate sends the player on to FIRST_LOGIN_TILE.
        assertEquals(gg.rsmod.plugins.content.newplayer.DeathsDelegate.START_TILE, gg.rsmod.game.service.serializer.PlayerSerializerService.newPlayerTile)
        gg.rsmod.game.service.serializer.PlayerSerializerService.newPlayerTile = null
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
        assertEquals(listOf(WORLD_WELCOME, OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message })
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
        assertEquals(listOf(WORLD_WELCOME, OTHER_LOGIN_MESSAGE), messages.filterIsInstance<MessageGameMessage>().map { it.message })
    }

    @Test
    fun `registration resumes through both welcome screens without reissuing the starter pack`() {
        val serializer = serializer()
        val request = registerAccount(serializer)

        repeat(2) {
            val interrupted = loadAccount(serializer, request)
            assertEquals(DeathsDelegate.START_TILE, interrupted.tile)
            assertEquals(FIRST_LOGIN_SETUP, interrupted.attr[FIRST_LOGIN_STAGE])
            assertTrue(interrupted.attr[NEW_ACCOUNT_ATTR] == true)
            assertFalse(DeathsDelegate.pending(interrupted))
        }

        val starting = loadAccount(serializer, request)
        runLogin(starting)
        val pack = NewPlayerConfig.current.starterChestItem
        assertEquals(1, starting.inventory.getItemCount(pack))
        assertEquals(QuestChoices.ARMAGEDDON, QuestChoices.cohort(starting))

        val beforePlay = loadAccount(serializer, request)
        assertEquals(FIRST_LOGIN_WELCOME, beforePlay.attr[FIRST_LOGIN_STAGE])
        assertFalse(beforePlay.attr[NEW_ACCOUNT_ATTR] == true)
        assertTrue(beforePlay.attr[CharacterCreatorRules.CREATOR_PENDING] == true)
        assertTrue(DeathsDelegate.pending(beforePlay))
        assertEquals(QuestChoices.ARMAGEDDON, QuestChoices.cohort(beforePlay))
        DeathsDelegate.sendOn(beforePlay)
        assertEquals(DeathsDelegate.START_TILE, beforePlay.tile)
        assertTrue(DeathsDelegate.pending(beforePlay))

        // Simulate the save inside reclaim, immediately before grantStarterPack marks the pack as given.
        beforePlay.attr.remove(NewPlayerStart.STARTER_PACK_GIVEN)
        beforePlay.persistNow()
        val retryGrant = loadAccount(serializer, request)
        runLogin(retryGrant)
        assertTrue(retryGrant.attr[NewPlayerStart.STARTER_PACK_GIVEN] == true)
        assertEquals(1, retryGrant.inventory.getItemCount(pack))

        // The Play! handler persists the finished appearance and drops only the creator flag.
        retryGrant.attr[CharacterCreatorRules.CREATOR_PENDING] = false
        retryGrant.persistNow()
        val beforeDelegate = loadAccount(serializer, request)
        assertFalse(beforeDelegate.attr[CharacterCreatorRules.CREATOR_PENDING] == true)
        assertTrue(DeathsDelegate.pending(beforeDelegate))
        assertEquals(FIRST_LOGIN_WELCOME, beforeDelegate.attr[FIRST_LOGIN_STAGE])
        // The temporary-save fixture has no map cache for the optional collision diagnostic.
        val tracePathing = Trace.enabled(Trace.Cat.NPCPATH)
        Trace.set(Trace.Cat.NPCPATH, false)
        try {
            DeathsDelegate.sendOn(beforeDelegate)
        } finally {
            Trace.set(Trace.Cat.NPCPATH, tracePathing)
        }

        val complete = loadAccount(serializer, request)
        runLogin(complete)
        assertEquals(NewPlayerConfig.current.firstLoginTile, complete.tile)
        assertNull(complete.attr[FIRST_LOGIN_STAGE])
        assertFalse(complete.attr[CharacterCreatorRules.CREATOR_PENDING] == true)
        assertFalse(DeathsDelegate.pending(complete))
        assertEquals(QuestChoices.ARMAGEDDON, QuestChoices.cohort(complete))
        assertEquals(1, complete.inventory.getItemCount(pack))
    }

    @Test
    fun `old save without a registration marker keeps the legacy cohort even inside the office`() {
        val serializer = serializer()
        val request = registerAccount(serializer)
        val legacy = loadAccount(serializer, request)
        legacy.attr.remove(FIRST_LOGIN_STAGE, NEW_ACCOUNT_ATTR)
        legacy.attr[CharacterCreatorRules.CREATOR_PENDING] = true
        legacy.attr[DeathsDelegate.PENDING] = true
        assertTrue(serializer.saveClientData(legacy))

        val returning = loadAccount(serializer, request)
        runLogin(returning)
        assertEquals(DeathsDelegate.START_TILE, returning.tile)
        assertNull(returning.attr[FIRST_LOGIN_STAGE])
        assertTrue(returning.attr[CharacterCreatorRules.CREATOR_PENDING] == true)
        assertFalse(DeathsDelegate.pending(returning))
        assertEquals(QuestChoices.LEGACY, QuestChoices.cohort(returning))
        assertEquals(0, returning.inventory.getItemCount(NewPlayerConfig.current.starterChestItem))
    }

    private fun serializer(): JsonPlayerSerializer {
        world.privileges.load(ServerProperties().loadMap(mapOf("privileges" to arrayListOf<Any>())))
        return JsonPlayerSerializer().also { serializer ->
            serializer.init(mockk<Server>(relaxed = true), world, ServerProperties().loadMap(mapOf("path" to temporary.root.path)))
            every { world.getService(PlayerSerializerService::class.java, searchSubclasses = true) } returns serializer
        }
    }

    private fun registerAccount(serializer: JsonPlayerSerializer): LoginRequest {
        val request = LoginRequest(EmbeddedChannel(), "Intropause", "Example123", 667, IntArray(4), false, 0, "", 765, 503, false)
        val previousTile = PlayerSerializerService.newPlayerTile
        try {
            PlayerSerializerService.newPlayerTile = DeathsDelegate.START_TILE
            val firstAttempt = Client.fromRequest(world, request)
            assertEquals(PlayerLoadResult.NEW_ACCOUNT, serializer.loadClientData(firstAttempt, request))
            assertTrue(firstAttempt.attr[NEW_ACCOUNT_ATTR] == true)
            assertEquals(FIRST_LOGIN_SETUP, firstAttempt.attr[FIRST_LOGIN_STAGE])
        } finally {
            PlayerSerializerService.newPlayerTile = previousTile
        }
        assertTrue(serializer.characterExists("intropause"))
        return request
    }

    private fun loadAccount(serializer: JsonPlayerSerializer, request: LoginRequest): Client {
        val retry = request.copy(channel = EmbeddedChannel(), username = "intropause")
        val returning = Client.fromRequest(world, retry)
        assertEquals(PlayerLoadResult.LOAD_ACCOUNT, serializer.loadClientData(returning, retry))
        returning.gameSystem = mockk<GameSystem>(relaxed = true)
        return returning
    }

    private fun runLogin(client: Client) {
        assertTrue(world.register(client))
        try {
            client.login()
        } finally {
            world.unregister(client)
        }
    }

    private fun assertInWorld(client: Client, messages: List<Message>, expected: Tile = spawn) {
        assertEquals(expected, client.tile)
        assertEquals(LockState.NONE, client.lock)
        assertFalse(client.invisible)
        assertEquals(-1, client.interfaces.getModal())
        assertTrue(messages.none { it is MinimapToggleMessage && it.state != 0 })
        assertTrue(messages.filterIsInstance<MessageGameMessage>().none { it.message.startsWith("${ClientHud.PREFIX}cine|") })
    }

    private val context = mockk<GameContext>(relaxed = true) {
        every { name } returns "78legacy"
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
            // DangerWarning.WARNING_VARP: the first login switches the dangerous-area warning on (INTRO-NIEUW/05).
            every { getAllKeys(VarpDef::class.java) } returns setOf(prayerVarbit.varp, Bank.LAST_X_INPUT, DangerWarning.WARNING_VARP)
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
        world.plugins.bindLogin {
            val client = ctx as Client
            NewPlayerStart.sendWorldWelcome(client)
            client.message(OTHER_LOGIN_MESSAGE)
        }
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
        const val WORLD_WELCOME = "Welcome to 78legacy."
        const val OTHER_LOGIN_MESSAGE = "A regular login message."
        val scriptLoader = URLClassLoader(
            arrayOf(File("scripts/build/classes/kotlin/main").toURI().toURL()),
            FirstLoginTests::class.java.classLoader,
        )
    }
}
