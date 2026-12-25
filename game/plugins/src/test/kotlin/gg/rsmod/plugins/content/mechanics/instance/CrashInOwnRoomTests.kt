package gg.rsmod.plugins.content.mechanics.instance

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.service.serializer.PlayerLoadResult
import gg.rsmod.game.service.serializer.json.JsonPlayerSerializer
import gg.rsmod.net.codec.login.LoginRequest
import gg.rsmod.plugins.content.areas.poh.PlayerHouse
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import gg.rsmod.util.ServerProperties
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * A hard server stop (no logout) while a player is in a private room: the save on disk was written inside the room. The room is gone
 * after the restart - or its place holds someone else's room - so the player has to come back at the room's own exit, as after a logout.
 */
class CrashInOwnRoomTests {
    private val dir: Path = Files.createTempDirectory("crash-saves")
    private val home = BacklogBundleWorld.world.gameContext.home.transform(0, -1)

    private val serializer =
        JsonPlayerSerializer().also {
            val player = linkedMapOf("id" to 0, "name" to "player", "powers" to listOf<String>())
            BacklogBundleWorld.world.privileges.load(ServerProperties().loadMap(mapOf("privileges" to arrayListOf(player))))
            it.init(mockk(relaxed = true), BacklogBundleWorld.world, ServerProperties().loadMap(mapOf("path" to dir.toString())))
        }

    private fun client(name: String): Client =
        BacklogBundleWorld.player().apply {
            loginUsername = name
            username = name
            uid = PlayerUID(name)
            passwordHash = "x"
            currentXteaKeys = XTEAS
        }

    private fun login(name: String): Client {
        val client = BacklogBundleWorld.player().apply { loginUsername = name }
        val request = LoginRequest(client.channelForTest(), name, "", 667, XTEAS, false, 0, "", 765, 503, reconnecting = true)
        assertEquals(PlayerLoadResult.LOAD_ACCOUNT, serializer.loadClientData(client, request))
        return client
    }

    private fun Client.channelForTest() = mockk<io.netty.channel.Channel>(relaxed = true)

    private fun room(exit: Tile) =
        assertNotNull(
            BacklogBundleWorld.world.instanceAllocator.allocate(
                BacklogBundleWorld.world,
                InstancedChunkSet.Builder().apply { for (x in 0 until 8) for (z in 0 until 8) set(x, z, 0, 0, Tile(3200 + x * 8, 3200 + z * 8, 0)) }.build(),
                InstancedMapConfiguration.Builder().setExitTile(exit).addAttribute(InstancedMapAttribute.MANAGED_LIFETIME).setBypassObjectChunkBounds(true).build(),
            ),
        )

    @Test
    fun `a player saved in a private room comes back at the exit of that room`() {
        val world = BacklogBundleWorld.world
        val exit = Tile(1351, 10251, 0)
        val map = room(exit)
        try {
            val player = client("crashroom")
            val inside = Tile(map.area.bottomLeftX + 20, map.area.bottomLeftZ + 20, 0)
            player.tile = inside
            assertTrue(serializer.saveClientData(player))
            assertEquals(inside, player.tile, "saving does not move the player")
        } finally {
            world.instanceAllocator.release(world, map)
        }
        assertEquals(exit, login("crashroom").tile)
    }

    @Test
    fun `a player saved in his house comes back at the house portal, also when another room lies there now`() {
        val world = BacklogBundleWorld.world
        val player = client("crashhouse")
        assertTrue(PlayerHouse.enter(player))
        val house = assertNotNull(world.instanceAllocator.getMap(player.tile))
        val portal = PlayerHouse.locationOf(player).exit
        assertTrue(serializer.saveClientData(player))
        world.instanceAllocator.release(world, house)
        val other = room(Tile(3000, 3000, 0))
        try {
            assertEquals(portal, login("crashhouse").tile)
        } finally {
            world.instanceAllocator.release(world, other)
        }
    }

    @Test
    fun `an older save that still holds a tile in a private room comes back at home`() {
        val player = client("crashold")
        player.tile = Tile(3200, 3200, 0)
        assertTrue(serializer.saveClientData(player))
        val file = dir.resolve("crashold")
        @Suppress("DEPRECATION")
        val json: JsonObject = JsonParser().parse(Files.readString(file)).asJsonObject
        json.addProperty("x", 6453)
        json.addProperty("z", 104)
        Files.writeString(file, json.toString())
        assertEquals(home, login("crashold").tile)
    }

    @Test
    fun `a player saved in the open world comes back on the same tile`() {
        val player = client("crashworld")
        player.tile = Tile(3222, 3218, 1)
        assertTrue(serializer.saveClientData(player))
        assertEquals(Tile(3222, 3218, 1), login("crashworld").tile)
    }

    private companion object {
        val XTEAS = intArrayOf(1, 2, 3, 4)
    }
}
