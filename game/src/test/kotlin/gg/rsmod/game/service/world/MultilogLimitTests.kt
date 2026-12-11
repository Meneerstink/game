package gg.rsmod.game.service.world

import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.net.codec.login.LoginResultType
import io.mockk.every
import io.mockk.mockk
import io.netty.channel.Channel
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MultilogLimitTests {
    private val address = "192.0.2.10"

    @Test
    fun `queued registrations share the online limit and logout frees a slot`() {
        val fixture = Fixture()
        val first = client("test-one")
        val second = client("test-two")
        val third = client("test-three")

        assertNull(fixture.join(first))
        assertEquals(listOf(null, LoginResultType.MAX_PLAYERS), listOf(second, third).map(fixture::join))
        // A closed channel's avatar can stay registered during the logout hold.
        every { second.channel.isActive } returns false
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(third))
        fixture.players.remove(second)
        assertNull(fixture.join(third))
        assertEquals(2, fixture.players.count())
        assertEquals(9, LoginResultType.MAX_PLAYERS.id)
    }

    @Test
    fun `staff can join as the third account and take no ordinary slots`() {
        val fixture = Fixture()
        val moderator = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER))
        assertNull(fixture.join(client("test-one")))
        assertNull(fixture.join(client("test-two")))
        assertNull(fixture.join(client("test-staff", rank = moderator)))
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(client("test-three")))
        assertNull(fixture.join(client("test-other", ip = "192.0.2.11")))

        val staffFirst = Fixture()
        assertNull(staffFirst.join(client("test-staff", rank = moderator)))
        assertNull(staffFirst.join(client("test-one")))
        assertNull(staffFirst.join(client("test-two")))
        assertEquals(LoginResultType.MAX_PLAYERS, staffFirst.join(client("test-three")))
    }

    @Test
    fun `loopback and configured IPs can register more than two clients`() {
        val config = File.createTempFile("ip-exceptions", ".toml")
        try {
            config.writeText("# shared event connection\n\"$address\" = true # enabled\n")
            for (ip in listOf("127.0.0.1", "::1", address)) {
                val fixture = Fixture(SimpleWorldVerificationService(config))
                repeat(4) { assertNull(fixture.join(client("test-$it", ip = ip)), ip) }
            }
        } finally {
            config.delete()
        }
    }

    @Test
    fun `world full uses code seven`() {
        val fixture = Fixture(capacity = 4)
        repeat(3) { assertNull(fixture.join(client("test-$it", ip = "127.0.0.1"))) }
        assertEquals(LoginResultType.WORLD_FULL, fixture.join(client("test-four", ip = "127.0.0.1")))
        assertEquals(7, LoginResultType.WORLD_FULL.id)
    }

    private class Fixture(
        private val service: SimpleWorldVerificationService = SimpleWorldVerificationService(),
        capacity: Int = 16,
    ) {
        val players = PawnList(arrayOfNulls<Player>(capacity))
        private val world = mockk<World> {
            every { rebootTimer } returns -1
            every { players } returns this@Fixture.players
            every { getPlayerForName(any()) } returns null
        }

        fun join(client: Client): LoginResultType? {
            val result = service.interceptLoginResult(world, client)
            return result ?: if (players.add(client)) null else LoginResultType.COULD_NOT_COMPLETE_LOGIN
        }
    }

    private fun client(
        name: String,
        ip: String = address,
        rank: Privilege = Privilege.DEFAULT,
    ): Client {
        val remote = InetSocketAddress(InetAddress.getByName(ip), 12345)
        val socket = mockk<Channel> {
            every { remoteAddress() } returns remote
            every { isActive } returns true
        }
        var slot = -1
        return mockk {
            every { channel } returns socket
            every { ipAddress } returns remote.address
            every { index } answers { slot }
            every { index = any() } answers { slot = firstArg() }
            every { username } returns name
            every { loginUsername } returns name
            every { privilege } returns rank
        }
    }
}
