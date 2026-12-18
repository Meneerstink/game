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
}
