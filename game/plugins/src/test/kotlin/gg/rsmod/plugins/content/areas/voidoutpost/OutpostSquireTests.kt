package gg.rsmod.plugins.content.areas.voidoutpost

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** PC-SQUIRES-PRATEN-1712: the wandering outpost squires get Zenyte Squire.java:15-80's Talk-to dialogue. */
class OutpostSquireTests {
    @Test
    fun `every squire spawned on the outpost region has the Talk-to dialogue`() {
        val spawns = File("src/main/kotlin/gg/rsmod/plugins/content/areas/spawns/spawns_10537.plugin.kts").readText()
        val spawned = Regex("""Npcs\.SQUIRE_(\d+)""").findAll(spawns).map { it.groupValues[1].toInt() }.toSet()
        assertTrue(spawned.isNotEmpty())
        // 3800 = the boat squire (Travel in void_outpost_boat.plugin.kts), 3799 = the general store squire (own Talk-to + Trade).
        val unhandled = spawned - OutpostSquire.IDS.toSet() - setOf(3799, 3800)
        assertTrue(unhandled.isEmpty(), "squires without dialogue: $unhandled")
        assertEquals((3790..3798).toList(), OutpostSquire.IDS)
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/areas/voidoutpost/squire.plugin.kts").readText()
        assertTrue("OutpostSquire.IDS.forEach" in plugin && "OutpostSquire.talk(this)" in plugin)
    }

    @Test
    fun `no other plugin binds a squire of IDS (double binding crashes the boot)`() {
        // 18-12 live round: squire.plugin.kts bound Talk-to on 3799 which void_knight_general_store already binds -> boot crash.
        val dir = File("src/main/kotlin/gg/rsmod/plugins/content")
        val others = dir.walkTopDown().filter { it.name.endsWith(".plugin.kts") && it.name != "squire.plugin.kts" && !it.name.startsWith("spawns_") }
        for (file in others) {
            val bound = Regex("""Npcs\.SQUIRE_(\d+)""").findAll(file.readText()).map { it.groupValues[1].toInt() }.toSet()
            val clash = bound intersect OutpostSquire.IDS.toSet()
            assertTrue(clash.isEmpty(), "${file.name} also uses squires $clash")
        }
    }

    @Test
    fun `the lines are Zenyte's word for word`() {
        assertEquals("Hi, how can I help you?", OutpostSquire.GREETING)
        assertEquals("I'm a Squire for the Void Knights.", OutpostSquire.WHO)
        assertEquals("This is our outpost. From here we send launches out to the nearby islands to beat back the invaders.", OutpostSquire.PLACE)
        assertEquals("We send launchers from our outpost to the nearby islands. If you go and wait in the lander there that'd really help.", OutpostSquire.HELP)
        assertEquals("Entry is strictly invite only, however we do need help continuing Guthix's work.", OutpostSquire.JOIN)
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/areas/voidoutpost/OutpostSquire.kt").readText()
        for (option in listOf("\"Who are you?\", \"What is this place?\", \"I'm fine thanks.\"", "\"What invaders?\", \"How can I help?\", \"Good luck with that.\"")) {
            assertTrue(option in source, option)
        }
    }
}
