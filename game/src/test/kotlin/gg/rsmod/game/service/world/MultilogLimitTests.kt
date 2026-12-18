package gg.rsmod.game.service.world

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.service.login.LoginService
import gg.rsmod.game.service.login.LoginServiceRequest
import gg.rsmod.net.codec.login.LoginRequest
import gg.rsmod.net.codec.login.LoginResultType
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import io.netty.channel.Channel
import io.netty.channel.ChannelFuture
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MultilogLimitTests {
    private val address = "192.0.2.10"

    @get:Rule
    val temporary = TemporaryFolder()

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
    fun `a third account on the same PC is refused across distinct IPs`() {
        val fixture = Fixture()
        val uid = "12".repeat(24)
        val first = client("test-one", ip = "192.0.2.10", uid = uid)
        val third = client("test-three", ip = "192.0.2.12", uid = uid)
        assertNull(fixture.join(first))
        assertNull(fixture.join(client("test-two", ip = "192.0.2.11", uid = uid)))
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(third))
        fixture.players.remove(first)
        assertNull(fixture.join(third))
    }

    @Test
    fun `online staff get one red line per refused account, players none`() {
        var now = 0L
        val fixture = Fixture(SimpleWorldVerificationService(alerts = StaffAlerts { now }))
        val mod = client("test-staff", ip = "192.0.2.30", rank = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER)))
        val first = client("test-one")
        val third = client("test-three")
        listOf(mod, first, client("test-two")).forEach { assertNull(fixture.join(it)) }
        val line =
            MessageGameMessage(
                type = 0,
                message = "<col=ff0000>[Anti-cheat] test-three was refused: already 2 accounts online on the same IP address.",
                username = null,
            )

        repeat(2) { assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(third)) }
        verify(exactly = 1) { mod.write(line) }
        verify(exactly = 0) { first.write(*anyVararg<Message>()) }

        now = StaffAlerts.REPEAT_MS
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(third))
        verify(exactly = 2) { mod.write(line) }
    }

    @Test
    fun `AC-01 a suspicious kill is one red staff line per pair per five minutes, players see nothing`() {
        var now = 0L
        val alerts = StaffAlerts { now }
        val fixture = Fixture()
        val mod = client("test-staff", ip = "192.0.2.30", rank = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER)))
        val player = client("test-one", ip = "192.0.2.31")
        listOf(mod, player).forEach { assertNull(fixture.join(it)) }
        val world = fixture.world
        val line =
            MessageGameMessage(
                type = 0,
                message = "<col=ff0000>[Anti-cheat] Suspicious kill: test-a killed test-b (victim dealt no damage to the killer). ::linked test-a",
                username = null,
            )
        assertTrue(alerts.suspiciousKill(world, "test-a", "test-b", "FED_KILL", "victim dealt no damage to the killer"))
        // The same pair the other way round, or again, inside the window: logged only, staff not spammed.
        assertEquals(false, alerts.suspiciousKill(world, "Test-B", "test-a", "REPEAT_VICTIM", "repeat victim inside the cooldown"))
        assertEquals(false, alerts.suspiciousKill(world, "test-a", "test-b", "FED_KILL", "victim dealt no damage to the killer"))
        verify(exactly = 1) { mod.write(line) }
        verify(exactly = 0) { player.write(*anyVararg<Message>()) }
        // Another pair is a new line at once; the first pair again after the window.
        assertTrue(alerts.suspiciousKill(world, "test-a", "test-c", "DAILY_CAP", "killer reached the daily valid-kill cap"))
        now = StaffAlerts.REPEAT_MS
        assertTrue(alerts.suspiciousKill(world, "test-a", "test-b", "FED_KILL", "victim dealt no damage to the killer"))
        verify(exactly = 2) { mod.write(line) }
    }

    @Test
    fun `unknown UIDs never match across IPs and different UIDs on the same IP still count`() {
        for (unknown in listOf("", "00".repeat(24), "ff".repeat(24))) {
            val fixture = Fixture()
            repeat(3) { assertNull(fixture.join(client("test-$it", ip = "192.0.2.${10 + it}", uid = unknown))) }
        }
        val fixture = Fixture()
        assertNull(fixture.join(client("test-one", uid = "01".repeat(24))))
        assertNull(fixture.join(client("test-two", uid = "02".repeat(24))))
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(client("test-three", uid = "03".repeat(24))))
    }

    @Test
    fun `exempt connections neither consume PC slots nor are refused by that limit`() {
        val config = temporary.newFile().apply { writeText("\"192.0.2.20\" = true\n") }
        val fixture = Fixture(SimpleWorldVerificationService(config))
        val uid = "12".repeat(24)
        val mod = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER))
        assertNull(fixture.join(client("test-one", uid = uid)))
        assertNull(fixture.join(client("test-loopback", ip = "127.0.0.1", uid = uid)))
        assertNull(fixture.join(client("test-staff", ip = "192.0.2.30", rank = mod, uid = uid)))
        assertNull(fixture.join(client("test-exempt", ip = "192.0.2.20", uid = uid)))
        assertNull(fixture.join(client("test-two", ip = "192.0.2.11", uid = uid)))
        assertEquals(LoginResultType.MAX_PLAYERS, fixture.join(client("test-three", ip = "192.0.2.12", uid = uid)))
        assertNull(fixture.join(client("test-staff2", ip = "192.0.2.31", rank = mod, uid = uid)))
        assertNull(fixture.join(client("test-loopback2", ip = "::1", uid = uid)))
        assertNull(fixture.join(client("test-exempt2", ip = "192.0.2.20", uid = uid)))
    }

    @Test
    fun `machine ban persists and applies even when the IP or rank is exempt from the cap`() {
        val uid = "ab".repeat(24)
        val file = temporary.newFile()
        val config = temporary.newFile().apply { writeText("\"$address\" = true\n") }
        val bans = BannedMachines(file)
        assertTrue(bans.ban(uid.uppercase()))
        assertEquals(false, bans.ban("ff".repeat(24)))
        val reloaded = BannedMachines(file)
        val fixture = Fixture(SimpleWorldVerificationService(config, bannedMachines = reloaded))
        val mod = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER))
        val joining = client("test-one", rank = mod, uid = uid)
        assertEquals(LoginResultType.IP_BAN, fixture.join(joining))
        assertEquals(LoginResultType.IP_BAN, fixture.join(client("test-loopback", ip = "127.0.0.1", uid = uid)))
        assertTrue(reloaded.unban(uid))
        assertEquals(false, BannedMachines(file).isBanned(uid))
        assertNull(fixture.join(joining))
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

    @Test
    fun `an IP ban persists and blocks the login queue until unbanned`() {
        val file = temporary.newFile()
        val ip = InetAddress.getByName(address)
        assertTrue(BannedAddresses(file).ban(ip))
        val reloaded = BannedAddresses(file)
        val login = LoginService(reloaded)
        login.requests = LinkedBlockingQueue<LoginServiceRequest>()
        val world = mockk<World>()
        val socket = client("test-one").channel
        val request = mockk<LoginRequest> { every { channel } returns socket }
        every { socket.writeAndFlush(LoginResultType.IP_BAN) } returns mockk<ChannelFuture>(relaxed = true)

        login.addLoginRequest(world, request)
        verify(exactly = 1) { socket.writeAndFlush(LoginResultType.IP_BAN) }
        assertTrue(login.requests.isEmpty())
        assertEquals(26, LoginResultType.IP_BAN.id)

        assertTrue(reloaded.unban(ip))
        assertEquals(false, BannedAddresses(file).isBanned(ip))
        login.addLoginRequest(world, request)
        assertEquals(request, login.requests.poll()?.login)
    }

    @Test
    fun `world verification catches an IP ban set after queuing even for staff and IP exceptions`() {
        val config = temporary.newFile().apply { writeText("\"$address\" = true\n") }
        val bans = BannedAddresses(temporary.newFile())
        val fixture = Fixture(SimpleWorldVerificationService(config, bans))
        val moderator = Privilege(1, 0, "Moderator", setOf(Privilege.MOD_POWER))
        val joining = client("test-mod", rank = moderator)
        assertTrue(bans.ban(checkNotNull(joining.ipAddress)))

        assertEquals(LoginResultType.IP_BAN, fixture.join(joining))
        assertEquals(0, fixture.players.count())
    }

    private class Fixture(
        private val service: SimpleWorldVerificationService = SimpleWorldVerificationService(),
        capacity: Int = 16,
    ) {
        val players = PawnList(arrayOfNulls<Player>(capacity))
        val world = mockk<World> {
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
        uid: String = "",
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
            every { uuid } returns uid
            every { write(*anyVararg<Message>()) } just Runs
        }
    }
}
