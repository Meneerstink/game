package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** DMM-STARTPLEK-KEUZE: the OSRS Deadman: Annihilation start-location menu after the intro (Kourend Castle to pick since 25-12). */
class DmmStartLocationTests {
    @Test
    fun `the menu offers the five OSRS places in the OSRS parchment menu, all five to pick`() {
        assertEquals("Where would you like to teleport to?", DmmStartLocation.TITLE)
        assertEquals(
            listOf("1: Lumbridge", "2: Varrock", "3: East Ardougne", "4: Kourend Castle", "5: Gnome Stronghold"),
            DmmStartLocation.lines(),
        )
    }

    @Test
    fun `the Kourend Castle start is the free safe tile nearest to the OSRS arrival and leads out of the castle to it`() {
        val world = gg.rsmod.plugins.testutil.BacklogBundleWorld.world
        val osrs = Tile(1641, 3673, 0) // the middle of the Kourend Castle Teleport square, by the statue of King Rada I
        val start = DmmStartLocation.KOUREND_CASTLE
        val reachable = gg.rsmod.game.model.collision.Landing.pocket(world.collision, osrs, limit = 8192)
        val nearest =
            reachable.filter { GuardedZones.zoneAt(it) != null && !world.collision.isClipped(it) }
                .minOf { (it.x - osrs.x) * (it.x - osrs.x) + (it.z - osrs.z) * (it.z - osrs.z) }
        assertEquals("Kourend Castle", GuardedZones.zoneAt(start)?.name)
        assertTrue(!world.collision.isClipped(start), "$start is free")
        assertTrue(start in reachable, "$start is connected to the courtyard")
        assertEquals(nearest, (start.x - osrs.x) * (start.x - osrs.x) + (start.z - osrs.z) * (start.z - osrs.z), "no nearer safe tile")
    }

    @Test
    fun `every pickable start tile is inside a guarded safe zone`() {
        DmmStartLocation.PLACES.forEach {
            assertNotNull(GuardedZones.zoneAt(it.tile), "${it.label} ${it.tile} is not in a guarded zone")
        }
    }

    @Test
    fun `picking a place moves the player there`() {
        val player = mockk<Player>(relaxed = true)
        every { player.tile } returns NewPlayerConfig.current.firstLoginTile
        DmmStartLocation.pick(player, 3)
        verify(exactly = 1) { player.moveTo(DmmStartLocation.KOUREND_CASTLE) }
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
    fun `the OSRS 419 start page has the five buttons at the OSRS spots in PLACES order`() {
        val tool = gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool
        val comps = tool.components(gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497))
        assertEquals(tool.COMPONENT_COUNT, comps.size)
        assertEquals(DmmStartLocation.PLACES.map { it.label }, tool.LABELS)
        // STARTPLEK-TITEL-1812: owner 18-12 chose our own title instead of the OSRS season name.
        assertEquals("Welcome to 78 Legacy Deadman!", comps.single { it.id == 3 }.text)
        assertTrue(comps.none { it.text.contains("Annihilation") }, "no OSRS season name on the start page")
        assertTrue(comps.single { it.id == 13 }.hidden, "OSRS 419 has no close button")
        assertEquals(tool.SKULL_SPRITE, comps.single { it.id == tool.SKULL }.graphic)
        // 419:37-41: 150x30, centre x -120/+120 of the 480 wide window, y 120/70/20 above the bottom of the 315 high window.
        val expected = listOf(45 to 165, 45 to 215, 45 to 265, 285 to 165, 285 to 215)
        tool.LABELS.indices.forEach { i ->
            val b = comps.single { it.id == tool.button(i) }
            assertEquals(expected[i], b.x to b.y, tool.LABELS[i])
            assertEquals(150 to 30, b.width to b.height)
            assertEquals(i, tool.buttonIndex(b.id))
            assertEquals(tool.LABELS[i], comps.single { it.id == tool.labelOf(tool.button(i)) }.text)
            // STARTPLEK-TEKST-WIT-1812: OSRS player_design_button_draw draws the label white with a shadow.
            val label = comps.single { it.id == tool.labelOf(tool.button(i)) }
            assertEquals(0xFFFFFF, label.colour, "colour of ${tool.LABELS[i]}")
            assertTrue(label.textShadow, "shadow on ${tool.LABELS[i]}")
            assertEquals(listOf(tool.LABELS[i]), b.ops, "ops of ${tool.LABELS[i]}")
        }
        assertEquals(-1, tool.buttonIndex(tool.button(0) + 1))
        assertEquals(-1, tool.buttonIndex(tool.hover(tool.button(0))))
    }

    @Test
    fun `STARTPLEK-HOVER - each button has the OSRS normal look shown and the OSRS hover look hidden, swapped by its hooks`() {
        val tool = gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool
        val office = gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
        val comps = tool.components(gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)).associateBy { it.id }
        tool.LABELS.indices.forEach { i ->
            val button = tool.button(i)
            val normal = comps.getValue(tool.normal(button))
            val hover = comps.getValue(tool.hover(button))
            assertEquals(button, normal.parent)
            assertEquals(button, hover.parent)
            assertEquals(false, normal.hidden)
            assertEquals(true, hover.hidden, "the hover look starts hidden")
            // OSRS v2_stone_button_filled: tradebacking 297 + v2_stone_button 913-920; v2_stone_button_in_filled: tradebacking_dark 897 + 921-928.
            assertEquals(listOf(297) + (913..920), (1..9).map { reverseSprite(comps.getValue(normal.id + it).graphic) })
            assertEquals(listOf(897) + (921..928), (1..9).map { reverseSprite(comps.getValue(hover.id + it).graphic) })
            (1..9).forEach { assertEquals(normal.id, comps.getValue(normal.id + it).parent); assertEquals(hover.id, comps.getValue(hover.id + it).parent) }
            // The label is the button's last child: drawn over both looks.
            assertEquals(comps.values.filter { it.parent == button }.maxOf { it.id }, tool.labelOf(button))
            val packed = { c: Int -> (tool.INTERFACE_ID shl 16) or c }
            assertEquals(listOf(tool.HOVER_SCRIPT, packed(normal.id), packed(hover.id)), tool.mouseOver(button))
            assertEquals(listOf(tool.HOVER_SCRIPT, packed(hover.id), packed(normal.id)), tool.mouseLeave(button))
            // The encoded button carries both hooks; the plain encoding (no hooks) is the same minus those bytes.
            val plain = office.encode(comps.getValue(button))
            val hooked = tool.encoded(comps.getValue(button))
            assertEquals(plain.size + 2 * (3 * 5), hooked.size)
            assertTrue(hooked.toList().windowed(5).contains(listOf(0, 0, 0, 0x15, 0x5C).map { it.toByte() }), "script 5468 in the hooks")
        }
        // Only the button layers get hooks.
        val other = comps.getValue(tool.labelOf(tool.button(0)))
        assertTrue(tool.encoded(other).contentEquals(office.encode(other)))
    }

    @Test
    fun `STARTPLEK-HOVER - the hover script hides its first argument and shows its second`() {
        val bytes = gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool.hoverScript()
        // name 0, then: push 1, iload 0, if_sethide | push 0, iload 1, if_sethide | return
        val expected =
            byteArrayOf(0) +
                byteArrayOf(0, 0, 0, 0, 0, 1) + byteArrayOf(0, 33, 0, 0, 0, 0) + byteArrayOf(0x07, 0xD3.toByte(), 0) +
                byteArrayOf(0, 0, 0, 0, 0, 0) + byteArrayOf(0, 33, 0, 0, 0, 1) + byteArrayOf(0x07, 0xD3.toByte(), 0) +
                byteArrayOf(0, 21, 0)
        assertTrue(bytes.copyOfRange(0, expected.size).contentEquals(expected), bytes.joinToString(" "))
    }

    @Test
    fun `a click on the Kourend Castle button of the window moves the player to Kourend Castle`() {
        val player = mockk<Player>(relaxed = true)
        every { player.tile } returns NewPlayerConfig.current.firstLoginTile
        DmmStartLocation.click(player, gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool.button(3))
        verify { player.moveTo(DmmStartLocation.KOUREND_CASTLE) }
    }

    @Test
    fun `STARTPLEK-KOUREND-CHAT - opening the window enables the click on all five buttons, Kourend included`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/newplayer/DmmStartLocation.kt").readText()
        val open = src.substringAfter("fun open(").substringBefore("fun click(")
        assertTrue(open.contains("PLACES.indices.forEach"), "events for every button")
        assertTrue(open.contains("<col=ffffff>"), "the cache still has the grey Kourend label: written white")
    }

    private fun reverseSprite(id: Int): Int {
        val office = gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
        return listOf(297, 897).plus(913..928).first { office.sprite(it) == id }
    }

    @Test
    fun `a click on the Varrock button of the window moves the player to Varrock`() {
        val player = mockk<Player>(relaxed = true)
        every { player.tile } returns NewPlayerConfig.current.firstLoginTile
        DmmStartLocation.click(player, gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool.button(1))
        verify { player.moveTo(Tile(3213, 3424, 0)) }
    }
}
