package gg.rsmod.plugins.content.mechanics.pvp

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * SPELER-20261220-4 (owner 20-12 "OSRS-regel, overal gelijk ... geen enkel gat"): every teleport a player can start (spell,
 * tablet, house tablet, jewellery, POH portal/nexus/jewellery box, capes, diary items, seed pod ...) must pass the one Deadman
 * gate (DeadmanTimerGate via canTeleport / teleportRefusal / requestRoute). Audit 20-12: no route was missing it; this test keeps
 * it that way - a new file that calls the shared teleport with a TeleportType but never asks the gate fails here.
 */
class DeadmanTeleportNoGapTests {
    private val content = File("src/main/kotlin/gg/rsmod/plugins/content")

    /** Not a player-chosen escape: each moves the player as part of an event, or is staff-only. */
    private val notAPlayerTeleport =
        mapOf(
            // Kolodion moves the player into the arena duel and back to the bank after the final form (quest event, OSRS same).
            "areas/wilderness/MageArena.kt" to "Mage Arena event",
            // Crown of Helios: admin tool (CrownOfHelios.isAdmin / moderator menu), never in a player's hands.
            "items/helios/crown_of_helios.plugin.kts" to "staff tool",
        )

    private val sharedTeleport = Regex("""teleport\([^)]*(TeleportType\.|\.type\))""")
    private val gate = listOf("canTeleport", "teleportRefusal", "requestRoute")

    @Test
    fun `every teleport route asks the Deadman gate`() {
        val gaps =
            content.walkTopDown()
                .filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) }
                .map { it.relativeTo(content).invariantSeparatorsPath to it.readText() }
                .filter { (path, _) -> !path.startsWith("cmd/") && !path.contains("onformance") }
                .filter { (_, text) -> sharedTeleport.containsMatchIn(text) && gate.none { text.contains(it) } }
                .map { it.first }
                .filter { it !in notAPlayerTeleport }
                .toList()
        assertTrue(gaps.isEmpty(), "teleport without the Deadman gate (canTeleport): $gaps")
    }

    @Test
    fun `the exceptions still exist`() {
        notAPlayerTeleport.keys.forEach { assertTrue(File(content, it).isFile, "$it moved - update the exception list") }
    }
}
