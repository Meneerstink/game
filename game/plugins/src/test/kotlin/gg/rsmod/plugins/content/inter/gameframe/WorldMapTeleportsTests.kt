package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.inter.gameframe.WorldMapTeleports.Entry
import gg.rsmod.plugins.content.inter.gameframe.WorldMapTeleports.Kind
import gg.rsmod.plugins.content.magic.teleports.TeleportSpell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261224-19: the teleport destinations the client puts on the world map. */
class WorldMapTeleportsTests {
    @Test
    fun `every teleport spell is on the map at its own landing spot with its Magic level`() {
        val spells = WorldMapTeleports.spells { 25 }
        assertEquals(TeleportSpell.values().size, spells.size)
        assertEquals(Entry(Kind.STANDARD, "varrock_teleport", Tile(3213, 3424), "Varrock - lvl 25"), spells.first())
        assertTrue(spells.any { it.tooltip == "Lunar - Moonclan - lvl 25" && it.kind == Kind.LUNAR })
        TeleportSpell.values().zip(spells).forEach { (spell, entry) -> assertTrue(spell.endArea.contains(entry.tile.x, entry.tile.z), "$spell at ${entry.tile}") }
    }

    @Test
    fun `the list is cut into messages that fit and nothing is lost`() {
        val spells = WorldMapTeleports.spells { 0 }
        val payloads = WorldMapTeleports.payloads(spells)
        assertEquals("tps|clear", payloads.first())
        assertTrue(payloads.all { it.length <= ClientHud.MAX_PAYLOAD }, payloads.maxOf { it.length }.toString())
        val back = payloads.drop(1).flatMap { it.removePrefix("tps|add|").split(";") }
        assertEquals(spells.size, back.size)
        assertTrue(back.all { it.split(",").size == 5 }, "a name with a comma or semicolon breaks the wire: ${back.filter { it.split(",").size != 5 }}")
    }

    /** TESTPLAN-3012 270: the memoirs, the lyre, the skillcapes and the diary items were not on the map (RuneLite TeleportLocationData). */
    @Test
    fun `books, capes and diary items are on the map`() {
        val entries = WorldMapTeleports.BOOKS_AND_CAPES
        assertEquals(entries.size, entries.map { it.tooltip }.distinct().size)
        listOf("Kharedst's memoirs - The Fisher's Flute", "Enchanted lyre - Neitiznot", "Fishing cape - Otto's Grotto", "Construction cape - Yanille").forEach { name ->
            assertTrue(entries.any { it.tooltip == name }, name)
        }
        assertTrue(WorldMapTeleports.payloads(entries).all { it.length <= ClientHud.MAX_PAYLOAD })
    }
}
