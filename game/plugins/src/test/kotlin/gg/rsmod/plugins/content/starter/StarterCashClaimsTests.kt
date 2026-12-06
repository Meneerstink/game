package gg.rsmod.plugins.content.starter

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** STARTERPACK-OSRS/02 + 05 (owner 06-12 'Per IP'): the starter coins once per IP address, kept across a restart. */
class StarterCashClaimsTests {
    private val dir = Files.createTempDirectory("startercash").toFile()

    @AfterTest
    fun cleanup() {
        dir.deleteRecursively()
        StarterCashClaims.resetForTest(java.io.File("data"))
    }

    @Test
    fun `an address takes the coins once, also for a second new account`() {
        StarterCashClaims.resetForTest(dir)
        assertTrue(StarterCashClaims.mayClaim("ip:203.0.113.7"))
        StarterCashClaims.record("ip:203.0.113.7", "first")
        assertFalse(StarterCashClaims.mayClaim("ip:203.0.113.7"), "a new account on the same address gets no coins")
        assertTrue(StarterCashClaims.mayClaim("ip:203.0.113.8"), "another address still may")
    }

    @Test
    fun `the claimed addresses survive a restart`() {
        StarterCashClaims.resetForTest(dir)
        StarterCashClaims.record("ip:198.51.100.1", "first")
        StarterCashClaims.resetForTest(dir)
        assertFalse(StarterCashClaims.mayClaim("ip:198.51.100.1"))
    }

    @Test
    fun `no address (local test server, bots) is never limited`() {
        StarterCashClaims.resetForTest(dir)
        StarterCashClaims.record(null, "bot")
        assertTrue(StarterCashClaims.mayClaim(null as String?))
    }
}
