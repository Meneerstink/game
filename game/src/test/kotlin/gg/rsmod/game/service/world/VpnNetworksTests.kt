package gg.rsmod.game.service.world

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VpnNetworksTests {
    @get:Rule
    val temporary = TemporaryFolder()

    private fun ip(address: String): InetAddress = InetAddress.getByName(address)

    @Test
    fun `an address is a VPN only inside a listed network`() {
        val networks = VpnNetworks(sequenceOf("203.0.113.0/25", "198.51.100.7/32", "203.0.113.128/26", "192.0.2.4/30"))

        listOf("203.0.113.0", "203.0.113.127", "203.0.113.128", "203.0.113.191", "198.51.100.7", "192.0.2.4", "192.0.2.7").forEach {
            assertTrue(ip(it) in networks, it)
        }
        listOf("203.0.112.255", "203.0.113.192", "198.51.100.6", "198.51.100.8", "192.0.2.3", "192.0.2.8", "0.0.0.0", "255.255.255.255").forEach {
            assertFalse(ip(it) in networks, it)
        }
        assertFalse(ip("2001:db8::1") in networks)
        assertFalse(null in networks)
    }

    @Test
    fun `broken lines are skipped and never flag the whole internet`() {
        val networks = VpnNetworks(sequenceOf("", "# comment", "example.org/24", "192.0.2.0/33", "192.0.2.0", "0.0.0.0/0", "198.51.100.0/24"))

        assertFalse(ip("192.0.2.1") in networks)
        assertTrue(ip("198.51.100.200") in networks)
    }

    @Test
    fun `a missing file marks nobody`() {
        assertFalse(ip("192.0.2.1") in VpnNetworks.of(File(temporary.root, "none.txt")))
    }

    @Test
    fun `an unreadable file marks nobody and a wrongly encoded one is skipped`() {
        assertFalse(ip("192.0.2.1") in VpnNetworks.of(temporary.newFolder("folder.txt")))
        val utf16 = temporary.newFile("utf16.txt").apply { writeText("192.0.2.0/24", Charsets.UTF_16) }
        assertFalse(ip("192.0.2.1") in VpnNetworks.of(utf16))
    }

    @Test
    fun `the shipped list loads every line and leaves private addresses alone`() {
        val file = File("../data/cfg/vpn_networks.txt")
        val networks = VpnNetworks.of(file)
        val listed = file.readLines().filter(String::isNotBlank)

        assertTrue(listed.size > 1_000)
        listed.forEach { assertTrue(ip(it.substringBefore('/')) in networks, it) }
        listOf("10.0.0.1", "192.168.1.1", "172.16.0.1", "127.0.0.1").forEach { assertFalse(ip(it) in networks, it) }
    }

    @Test
    fun `linked accounts tell when a shared address or a login was a VPN`() {
        val links = LinkedAccounts(File(temporary.root, "linked.tsv"), VpnNetworks(sequenceOf("203.0.113.0/24")))
        links.record("main", ip("192.0.2.1"), "")
        links.record("main", ip("203.0.113.5"), "")
        links.record("home alt", ip("192.0.2.1"), "")
        links.record("vpn stranger", ip("203.0.113.5"), "")

        assertTrue(links.usedVpn("MAIN"))
        assertFalse(links.usedVpn("home alt"))
        assertEquals(
            listOf(
                LinkedAccounts.Link("home alt", sameIp = true, samePc = false),
                LinkedAccounts.Link("vpn stranger", sameIp = true, samePc = false, onlyVpn = true),
            ),
            links.of("main"),
        )
    }
}
