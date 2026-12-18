package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.mechanics.travel.ScrollMenu
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** DMM-STARTPLEK-KEUZE: the OSRS Deadman: Annihilation start-location menu after the intro (Kourend greyed until the import). */
class DmmStartLocationTests {
    @Test
    fun `the menu offers the five OSRS places in the OSRS parchment menu with Kourend greyed`() {
        assertEquals("Where would you like to teleport to?", DmmStartLocation.TITLE)
        assertEquals(
            listOf("1: Lumbridge", "2: Varrock", "3: East Ardougne", ScrollMenu.GREY + "4: Kourend Castle", "5: Gnome Stronghold"),
            DmmStartLocation.lines(),
        )
    }

    @Test
    fun `every pickable start tile is inside a guarded safe zone`() {
        DmmStartLocation.PLACES.filter { it.tile != null }.forEach {
            assertNotNull(GuardedZones.zoneAt(it.tile!!), "${it.label} ${it.tile} is not in a guarded zone")
        }
    }

    @Test
    fun `picking a place moves the player there and the greyed Kourend row does nothing`() {
        val player = mockk<Player>(relaxed = true)
        every { player.tile } returns NewPlayerConfig.current.firstLoginTile
        DmmStartLocation.pick(player, 3)
        verify(exactly = 0) { player.moveTo(any<Tile>()) }
        DmmStartLocation.pick(player, 1)
        verify(exactly = 1) { player.moveTo(Tile(3213, 3424, 0)) }
    }

    @Test
    fun `the intro and the early portal exit both open the menu once the welcome is done`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content")
        val delegate = File(root, "newplayer/DeathsDelegate.kt").readText()
        assertTrue(delegate.indexOf("greetNewPlayer(this)") < delegate.indexOf("DmmStartLocation.open(player)"))
        assertTrue(File(root, "areas/deathsoffice/deaths_office.plugin.kts").readText().contains("DmmStartLocation.open(player)"))
    }

    @Test
    fun `the OSRS 419 start page has the five buttons at the OSRS spots in PLACES order with Kourend greyed`() {
        val tool = gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool
        val comps = tool.components(gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497))
        assertEquals(tool.COMPONENT_COUNT, comps.size)
        assertEquals(DmmStartLocation.PLACES.map { it.label }, tool.LABELS)
        assertEquals("Welcome to Deadman: Annihilation!", comps.single { it.id == 3 }.text)
        assertTrue(comps.single { it.id == 13 }.hidden, "OSRS 419 has no close button")
        assertEquals(tool.SKULL_SPRITE, comps.single { it.id == tool.SKULL }.graphic)
        // 419:37-41: 150x30, centre x -120/+120 of the 480 wide window, y 120/70/20 above the bottom of the 315 high window.
        val expected = listOf(45 to 165, 45 to 215, 45 to 265, 285 to 165, 285 to 215)
        tool.LABELS.indices.forEach { i ->
            val b = comps.single { it.id == tool.button(i) }
            assertEquals(expected[i], b.x to b.y, tool.LABELS[i])
            assertEquals(150 to 30, b.width to b.height)
            assertEquals(i, tool.buttonIndex(b.id))
            assertEquals(tool.LABELS[i], comps.single { it.id == tool.button(i) + 10 }.text)
            assertEquals(if (i == 3) emptyList() else listOf(tool.LABELS[i]), b.ops, "ops of ${tool.LABELS[i]}")
        }
        assertEquals(-1, tool.buttonIndex(tool.button(0) + 1))
    }

    @Test
    fun `a click on the Varrock button of the window moves the player to Varrock`() {
        val player = mockk<Player>(relaxed = true)
        every { player.tile } returns NewPlayerConfig.current.firstLoginTile
        DmmStartLocation.click(player, gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool.button(1))
        verify { player.moveTo(Tile(3213, 3424, 0)) }
    }
}
