package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.content.quests.QuestList
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** NPC-OPTIES-TELLING/17: Phileas, the Lumbridge Guide, ported from the donor OpenRune-Server LumbridgeGuide.kt. */
class LumbridgeGuideTests {
    private val plugin =
        File("src/main/kotlin/gg/rsmod/plugins/content/areas/lumbridge/lumbridge_guide.plugin.kts").readText().replace("\r\n", "\n")

    @Test
    fun `quest advice is the first quest of the donor line not yet completed`() {
        assertTrue(LumbridgeGuide.suggestion { false }!!.contains("the cook is in need"))
        assertTrue(LumbridgeGuide.suggestion { it == "Cook's Assistant" }!!.contains("Father Aereck"))
        assertTrue(LumbridgeGuide.suggestion { it != "Rune Mysteries" }!!.contains("Duke of Lumbridge"))
        assertNull(LumbridgeGuide.suggestion { true })
    }

    @Test
    fun `every quest in the line exists in our quest list`() {
        val names = QuestList.ENTRIES.map { it.name }.toSet()
        LumbridgeGuide.QUEST_LINE.forEach { (name, _) -> assertTrue(name in names, "$name is not a quest here") }
        assertEquals(listOf("Cook's Assistant", "The Restless Ghost", "Rune Mysteries"), LumbridgeGuide.QUEST_LINE.map { it.first })
    }

    @Test
    fun `donor values - npc 306 as 15321, thresholds and OSRS icon items`() {
        assertEquals(15321, LumbridgeGuide.NPC)
        assertEquals(30, LumbridgeGuide.SELF_SUFFICIENT_COMBAT)
        assertEquals(20, LumbridgeGuide.EXPERIENCED_LEVEL)
        assertEquals(listOf(5080, 5082, 5088, 5090, 5092, 9003, 303), listOf(LumbridgeGuide.BANK_ICON, LumbridgeGuide.MINING_ICON, LumbridgeGuide.FISHING_ICON, LumbridgeGuide.RANGE_ICON, LumbridgeGuide.QUEST_ICON, LumbridgeGuide.SECURITY_BOOK, LumbridgeGuide.SMALL_NET))
        assertTrue(plugin.contains("on_npc_option(npc = LumbridgeGuide.NPC, option = \"talk-to\")"))
    }

    @Test
    fun `the donor menus are all there in donor order`() {
        val menus =
            listOf(
                listOf("Where can I find a quest to go on?", "What monsters should I fight?", "Where can I make money?", "Where can I find more information?", "More options..."),
                listOf("Where can I get food to heal myself?", "Where can I get better armour and weapons?", "Can I kill other players?", "Okay, thanks, I will go and kill things."),
                listOf("How do I get cabbages?", "How do I fish?", "Where can I find meat?", "I'd like to know about something else."),
                listOf("How do I make a weapon?", "Where can I buy a weapon?", "Could I get a staff like yours?", "I'd like to know about something else."),
                listOf("Tell me more about security.", "Where can I find a bank?", "I don't need any help.", "Previous options..."),
                listOf("I'd like to know about password security.", "I'd like to know more about avoiding item scamming.", "I'd like to know more about in-game moderation.", "I'd like to know about the Stronghold of Security.", "I'd like to know about something else."),
            )
        menus.forEach { menu ->
            var at = plugin.indexOf("\"${menu.first()}\"")
            assertTrue(at >= 0, "menu ${menu.first()} missing")
            menu.drop(1).forEach { option ->
                val next = plugin.indexOf("\"$option\"", at)
                assertTrue(next > at, "'$option' missing or out of order after ${menu.first()}")
                at = next
            }
        }
        assertTrue(plugin.contains("The guide hands you a book."))
    }
}
