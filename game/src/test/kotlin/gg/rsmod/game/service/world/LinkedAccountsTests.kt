package gg.rsmod.game.service.world

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.log.ActivityLog
import gg.rsmod.game.service.world.LinkedAccounts.Link
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkedAccountsTests {
    @get:Rule
    val temporary = TemporaryFolder()

    private val noVpn = VpnNetworks(emptySequence())

    private val pcOne = "01".repeat(24)
    private val pcTwo = "02".repeat(24)

    private fun ip(address: String): InetAddress = InetAddress.getByName(address)

    @Test
    fun `accounts are linked by address and by PC, also after a restart`() {
        val file = File(temporary.root, "sub/linked.tsv")
        val links = LinkedAccounts(file, noVpn)
        links.record("Main one", ip("192.0.2.1"), pcOne)
        links.record("Same ip", ip("192.0.2.1"), pcTwo)
        links.record("Same pc", ip("192.0.2.2"), pcOne)
        links.record("Both", ip("192.0.2.1"), pcOne)
        links.record("Stranger", ip("192.0.2.3"), "03".repeat(24))

        val expected = listOf(Link("Both", true, true), Link("Same ip", true, false), Link("Same pc", false, true))
        assertEquals(expected, links.of("main ONE"))
        assertEquals(expected, LinkedAccounts(file, noVpn).of("Main one"))
        assertEquals(emptyList(), links.of("Stranger"))
        assertTrue(links.isKnown("stranger"))
        assertFalse(links.isKnown("nobody"))
    }

    @Test
    fun `an unreadable or damaged file never stops a login`() {
        val unreadable = LinkedAccounts(temporary.newFolder("linked.tsv"), noVpn)
        unreadable.record("one", ip("192.0.2.1"), pcOne)
        unreadable.record("two", ip("192.0.2.1"), pcTwo)
        assertEquals(listOf(Link("two", true, false)), unreadable.of("one"))

        val damaged = temporary.newFile("damaged.tsv").apply { writeBytes(ByteArray(64) { (0x80 + it).toByte() }) }
        assertFalse(LinkedAccounts(damaged, noVpn).isKnown("one"))
    }

    @Test
    fun `loopback and unknown PC codes link nobody and a repeated login writes one line`() {
        val file = File(temporary.root, "linked.tsv")
        val links = LinkedAccounts(file, noVpn)
        links.record("bot one", ip("127.0.0.1"), "")
        links.record("bot two", ip("127.0.0.1"), "ff".repeat(24))
        assertFalse(file.exists())

        repeat(3) { links.record("a", ip("192.0.2.1"), "") }
        links.record("b", ip("192.0.2.2"), "00".repeat(24))
        links.record("c", ip("192.0.2.3"), "")
        assertEquals(3, file.readLines().size)
        assertEquals(emptyList(), links.of("a"))
    }

    @Test
    fun `the activity log writes one clean line per event and nothing when it is off`() {
        val directory = temporary.root.toPath().resolve("spelers")
        ActivityLog.write("DROP", "account" to "off")
        ActivityLog.start(directory)
        try {
            ActivityLog.write("TRADE", "account" to ActivityLog.quoted("a" + 10.toChar() + "b"), "gave" to ActivityLog.items(listOf(Item(995, 5), Item(4151))), "none" to null)
        } finally {
            ActivityLog.stop()
        }
        ActivityLog.write("DROP", "account" to "off")
        val lines = directory.toFile().listFiles()!!.single().readLines()
        assertEquals(1, lines.size)
        assertTrue(lines.single().endsWith(" TRADE account=\"ab\" gave=[995x5,4151x1]"), lines.single())
    }

    @Test
    fun `a start deletes day files older than thirty days and nothing else`() {
        val directory = temporary.newFolder("spelers")
        val today = LocalDate.now()
        val kept = listOf("${today.minusDays(30)}.log", "$today.log", "notes.log", "${today.minusDays(90)}.txt")
        (kept + listOf("${today.minusDays(31)}.log", "2020-01-01.log")).forEach { File(directory, it).writeText("x") }
        ActivityLog.start(directory.toPath())
        ActivityLog.stop()
        assertEquals(kept.toSet(), directory.list()!!.toSet())
    }
}
