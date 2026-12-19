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

    @Test
    fun `VOID-KNIGHT-PRAAT-1812 the outpost Void Knights talk (Zenyte Squire java + 2009scape VoidKnightDialogue)`() {
        assertEquals(listOf(3786, 3788, 3789, 5956), OutpostSquire.KNIGHT_IDS)
        assertEquals(
            "I'm a Void Knight, one of the order of Guthix. We are warriors of balance who do Guthix's work here in Gielinor.",
            OutpostSquire.KNIGHT_WHO,
        )
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/areas/voidoutpost/squire.plugin.kts").readText()
        assertTrue("OutpostSquire.KNIGHT_IDS.forEach" in plugin && "OutpostSquire.talk(this, knight = true)" in plugin)
        // Only Exchange is bound elsewhere; a second Talk-to binding would crash the boot.
        val dir = File("src/main/kotlin/gg/rsmod/plugins/content")
        for (file in dir.walkTopDown().filter { it.name.endsWith(".plugin.kts") && it.name != "squire.plugin.kts" }) {
            val text = file.readText()
            for (id in OutpostSquire.KNIGHT_IDS) {
                assertTrue(!Regex("""on_npc_option\([^)]*VOID_KNIGHT_$id[^)]*talk-to""", RegexOption.IGNORE_CASE).containsMatchIn(text), "${file.name} binds Talk-to on $id")
            }
        }
    }
    @Test
    fun `the boat squires talk like OSRS and sail like Travel (VOID-KNIGHT-PRAAT deel 2)`() {
        assertEquals("To the Void Knight outpost. It's a small island just off Karamja.", OutpostSquire.WHERE)
        val boat = File("src/main/kotlin/gg/rsmod/plugins/content/areas/voidoutpost/void_outpost_boat.plugin.kts").readText()
        assertTrue("OutpostSquire.portSarimSquire(this)" in boat && "OutpostSquire.outpostBoatSquire(this)" in boat)
        assertEquals(2, Regex("""on_npc_option\(npc = Npcs\.SQUIRE_3801, option = "travel"\)|on_npc_option\(npc = Npcs\.SQUIRE_3800, option = "travel"\)""").findAll(boat).count())
        assertEquals(1, Regex("""on_npc_option\(npc = Npcs\.SQUIRE_3801, option = "talk-to"\)""").findAll(boat).count())
        val census = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/talk_to_fallback.plugin.kts").readText()
        assertTrue("talk_to census" in census && "greetingIds" in census)
    }
}
