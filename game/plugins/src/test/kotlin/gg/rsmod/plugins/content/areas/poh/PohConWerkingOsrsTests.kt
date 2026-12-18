package gg.rsmod.plugins.content.areas.poh

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CON-WERKING-OSRS-1812 (owner 18-12 'deze allemaal doe overnemen van de donor'): the Construction texts and chat menus of
 * TSPS-241 plugins/skills/construction/House.Construction.js (rsprox captures), points 02, 03, 04, 05, 07, 10, 13.
 */
class PohConWerkingOsrsTests {
    private val poh = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh")

    private fun src(name: String) = File(poh, name).readText()

    private fun body(source: String, start: String): String = source.substringAfter(start).substringBefore("\n    }\n")

    @Test
    fun `punt 02 - missing materials box lists every material, the missing ones red (TSPS 1476-1481)`() {
        assertEquals(
            "You don't have the right materials:<br>2 x Plank, <col=ef1020>2 x Nails</col>",
            PohBuild.materialsMessage(listOf(Triple(2, "Plank", false), Triple(2, "Nails", true))),
        )
        val can = body(src("PohBuild.kt"), "internal suspend fun canBuild(")
        assertTrue("task.messageBox(materialsMessage(" in can)
        assertFalse("needs \" +" in can, "the old 'The X needs ...' line is gone")
    }

    @Test
    fun `punt 03 - tools and level are game messages in the TSPS order level, tools, materials`() {
        assertEquals("You need a saw and a hammer in order to make furniture.", PohBuild.TOOLS_MESSAGE)
        assertEquals("You need Construction level 33 to build that.", PohBuild.levelMessage(33))
        val can = body(src("PohBuild.kt"), "internal suspend fun canBuild(")
        val level = can.indexOf("player.message(levelMessage(")
        val tools = can.indexOf("player.message(TOOLS_MESSAGE)")
        val materials = can.indexOf("materialsMessage(")
        assertTrue(level in 0 until tools && tools < materials, "level, then tools, then materials")
        assertFalse("You will need a hammer and saw" in src("PohBuild.kt"))
        assertFalse("You need to have a Construction level of \${deco.level} to build that." in src("PohConstruct.kt"))
    }

    @Test
    fun `punt 04 - Select an option with Build, one-door rooms only Build and Cancel (TSPS 873-888)`() {
        assertEquals("Select an option", PohConstruct.ROOM_MENU_TITLE)
        assertEquals(listOf("Rotate clockwise", "Rotate anticlockwise", "Build", "Cancel"), PohConstruct.ROOM_MENU)
        assertEquals(listOf("Build", "Cancel"), PohConstruct.ONE_DOOR_ROOM_MENU)
        val c = src("PohConstruct.kt")
        assertTrue("oneDoor = doorSides(player, type, 0).size == 1" in c)
        assertFalse("here?\"" in c, "the old 'Build a X here?' title is gone")
        assertFalse("Build (\${" in c, "no coins on the Build line")
        // NOT free rotation (owner 18-12): the preview still turns only over the rotations that keep a doorway.
        assertTrue("val rotations = rotationsFacing(player, type, side)" in c)
    }

    @Test
    fun `punt 05 - too few coins for a room is one chat line everywhere (TSPS 823)`() {
        assertEquals("You can't afford to build that room.", PohConstruct.CANT_AFFORD_ROOM)
        for (file in listOf("PohConstruct.kt", "PohLevels.kt", "PohViewer.kt")) {
            val s = src(file)
            assertFalse("coins to build" in s, "$file still says 'You need N coins'")
            assertTrue("PohConstruct.CANT_AFFORD_ROOM" in s || "player.message(CANT_AFFORD_ROOM)" in s, file)
        }
    }

    @Test
    fun `punt 07 - a built room's doorway asks Remove the parlour, Yes says Room deleted, stuck pieces stay removable`() {
        assertEquals("Remove the parlour?", PohConstruct.removeRoomTitle("Parlour"))
        assertEquals("Room deleted!", PohConstruct.ROOM_DELETED)
        val manage = body(src("PohConstruct.kt"), "private suspend fun manageRoom(")
        assertTrue("task.options(\"Yes\", \"No\", title = removeRoomTitle(name))" in manage)
        assertTrue("player.message(ROOM_DELETED)" in manage)
        assertFalse("Rotate clockwise" in manage, "turning a room is the House Viewer's, as in OSRS")
        assertFalse("everything in it" in manage)
        // CON99-REMOVE: ~36 top pieces have no Remove of their own - the doorway still offers them.
        assertEquals(listOf("Remove the room", "Remove furniture", "Cancel"), PohConstruct.STUCK_MENU)
        assertTrue("stuckPieces(player, room)" in manage && "removeFurniture(task, room, stuck[picked.obj].first)" in manage)
        // The House Viewer keeps its Rotate.
        assertTrue("fun clickRotate(" in src("PohViewer.kt"))
    }

    @Test
    fun `punt 10 - building mode messages, sitting and outside the house (TSPS 313, 1109, 1142)`() {
        assertEquals("Building mode is now on.", PohBuild.BUILD_MODE_ON)
        assertEquals("Building mode is now off.", PohBuild.BUILD_MODE_OFF)
        assertEquals("You cannot enter or leave building mode while sitting down.", PohBuild.BUILD_MODE_SITTING)
        assertEquals("Building mode really only helps if you're in a house.", PohBuild.BUILD_MODE_NO_HOUSE)
        val options = src("house_options.plugin.kts")
        assertTrue("PohBuild.toggleFromOptions(player, true)" in options && "PohBuild.toggleFromOptions(player, false)" in options)
        assertFalse("PohBuild.setBuildMode(player" in options)
        val toggle = body(src("PohBuild.kt"), "fun toggleFromOptions(")
        assertTrue("PohFurnitureUse.isSitting(player)" in toggle && "!PlayerHouse.isSafeTile(player.tile) -> BUILD_MODE_NO_HOUSE" in toggle)
        assertTrue("player.attr[SEAT] = chair.tile" in src("PohFurnitureUse.kt"))
    }

    @Test
    fun `punt 13 - climbing a two-way staircase says what TSPS captured (Stairs Construction 231)`() {
        // TSPS-241 Stairs.Construction.js:231 (rsprox captures): "Climb up or down the stairs?" / "Climb up." / "Climb down.".
        val levels = src("PohLevels.kt")
        assertEquals(2, Regex("""options\("Climb up\.", "Climb down\.", title = "Climb up or down the stairs\?"\)""").findAll(levels).count())
    }
}
