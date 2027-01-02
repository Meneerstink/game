package gg.rsmod.plugins.content.magic.teleports

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.content.areas.watson.MimicEncounter
import gg.rsmod.plugins.content.areas.watson.StrangeCasket
import gg.rsmod.plugins.testutil.RealMapWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2-1-2027: the Mimic's teleport put the player outside the wall of Watson's house, in the air next to the upper floor. */
class UpstairsLandingTests {
    private val world = RealMapWorld.world

    @Test
    fun `the Mimic teleport lands in the room of the Strange casket`() {
        val landed = Landing.resolve(world.collision, MimicEncounter.OUTSIDE)
        assertEquals(MimicEncounter.OUTSIDE, landed)
        val room = Landing.pocket(world.collision, landed)
        assertTrue("the casket of loc ${StrangeCasket.LOC} at 1645,3569 is not next to the room", room.any { it.isWithinRadius(Tile(1645, 3569, 1), 1) })
        assertTrue("the room is open to the air outside: ${room.size}", room.none { it.z < 3569 })
    }

    /** Every fixed upstairs tile a teleport in the source goes to: it stays in its own room. */
    @Test
    fun `no teleport to an upper floor leaves its room`() {
        val literal = Regex("""\bTile\((?:x = )?(\d+),\s*(?:z = )?(\d+),\s*(?:height = )?([123])\)""")
        val named = Regex("""val (\w+)(?:: [\w.]+)? = (?:[\w.]+\.)?Tile\(""")
        val files = File("src/main/kotlin").walkTopDown().filter { it.extension in setOf("kt", "kts") }.associateWith { it.readLines() }
        val calls = files.values.flatten().filter { "teleport" in it.lowercase() && "(" in it }
        val words = calls.flatMap { Regex("""\w+""").findAll(it).map { w -> w.value } }.toHashSet()
        val bad = sortedSetOf<String>()
        var checked = 0
        files.forEach { (file, lines) ->
            lines.forEachIndexed { nr, line ->
                literal.findAll(line).forEach { m ->
                    val name = named.find(line)?.groupValues?.get(1)
                    if ("teleport" !in line.lowercase() && name !in words) return@forEach
                    val tile = Tile(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
                    checked++
                    val landed = Landing.resolve(world.collision, tile)
                    // The tile itself is a ladder or a door: the tile next to it is right.
                    val beside = Landing.pocket(world.collision, tile).size == 1 && landed.isWithinRadius(tile, 1)
                    if (landed != tile && !beside && tile !in NO_LANDING) bad += "${file.name}:${nr + 1} $tile -> $landed (own ${Landing.pocket(world.collision, tile).size})"
                }
            }
        }
        assertTrue("only $checked upstairs teleports found", checked >= 5)
        assertTrue("teleports that leave their room upstairs:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    private companion object {
        /** The middle of Armadyl's chasm (the grapple swings over it) and a tile of the Wardens' instance, whose source is not walkable. */
        val NO_LANDING = setOf(Tile(2872, 5274, 2), Tile(3936, 5156, 1))
    }
}
