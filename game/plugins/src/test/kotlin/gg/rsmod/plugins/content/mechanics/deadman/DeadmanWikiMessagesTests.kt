package gg.rsmod.plugins.content.mechanics.deadman

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * DMM-OSRS-GELIJK 13: every Deadman chat message of the OSRS Wiki that this server shows (list: register/bugs/
 * INTERFACES-OSRS-GROOTTE-notities/wiki/meldingen.tsv, column dmm = ja) must keep its literal Wiki text. The behaviour behind each
 * line has its own test (CityGuardsTests, FreezeWarningTests, DeadmanPickpocketTests, ...); this nightly guard catches a reworded
 * copy anywhere in the plugin sources. Lines with a placeholder ([location], X seconds, [tier]) are checked up to the placeholder.
 */
class DeadmanWikiMessagesTests {
    private val messages =
        listOf(
            "The guards might get annoyed at you if you did that here.",
            "You can't pickpocket whilst in a guarded area, it's guarded!",
            "No Peeking! It's Deadman.",
            "The loot is worth too much for you to destroy it here. Go somewhere safe first.",
            "You have reached the limit of 5 loot keys.",
            "The emblem resists your magic.",
            "You get stung while stood within the swarm of bees.",
            "You probably don't want to do that.",
            "You've been hamstrung! For the next minute, your run energy will drain 6x faster.",
            "Flies leave the body of the bloat and swarm you.",
            "The clue box refuses to open - you already have a clue.",
            "One of your scroll boxes was destroyed as you have too many of that tier.",
            "Some of your scroll boxes were destroyed as you have too many of that tier.",
            "You can't take any more of that tier of scroll box.",
            "This isn't a very safe world for reading signposts!",
            "Your starter staff has fallen apart!",
            "You must have nothing surrounding you to open this trinket.",
            "A wizguard freezes you.",
            "The freeze cast upon you is beginning to thaw.",
            "The holding effect is beginning to fade.",
            "Check the Quest List to see your new unlocks.",
            "A Deadman's Chest has spawned at ",
            "You must be out of combat for another ",
            "You have a sneaking suspicion that you would have received a ",
        )

    @Test
    fun `every Deadman Wiki message we show keeps its literal text`() {
        val root = File("src/main/kotlin")
        assertTrue(root.isDirectory, "run from game/plugins: ${root.absolutePath}")
        val sources = root.walkTopDown().filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) }.map { it.readText() }.toList()
        val missing = messages.filter { m -> sources.none { it.contains(m) } }
        assertTrue(missing.isEmpty(), "Wiki text no longer in the sources: $missing")
    }
}
