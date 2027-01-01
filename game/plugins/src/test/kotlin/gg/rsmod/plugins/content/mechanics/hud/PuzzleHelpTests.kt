package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.activity.cox.rooms.CrabRoute
import gg.rsmod.plugins.content.activity.cox.rooms.CrabsRoom
import gg.rsmod.plugins.content.activity.cox.rooms.IceDemonRoom
import gg.rsmod.plugins.content.activity.toa.het.HetBoard
import gg.rsmod.plugins.content.activity.toa.het.HetLayouts
import gg.rsmod.plugins.content.activity.toa.het.HetPos
import gg.rsmod.plugins.content.activity.toa.het.HetSolver
import gg.rsmod.plugins.content.activity.toa.puzzles.ScabarasPuzzle
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** TOA-COX-PUZZELHULP: every step the help shows really solves the puzzle. */
class PuzzleHelpTests {
    @Test
    fun `long lists go out in pieces the client can read`() {
        val marks = (0 until 40).map { PuzzleHelp.Mark(Tile(13000 + it, 9000), label = "Anticlockwise") }
        val out = PuzzleHelp.payloads(marks)
        assertTrue(out.size > 1 && out.all { it.length <= ClientHud.MAX_PAYLOAD })
        assertTrue(out.first().startsWith("pz|") && out.drop(1).all { it.startsWith("pz+|") })
        assertEquals(40, out.sumOf { it.substringAfter('|').split(";").size })
        assertEquals(listOf("pz|"), PuzzleHelp.payloads(emptyList()))
    }

    @Test
    fun `the walk over the numbers reaches every target from every side`() {
        val edge = (0..24).filter { it / 5 in listOf(0, 4) || it % 5 in listOf(0, 4) }
        for (target in 20..45) for (first in edge) {
            val sum = ScabarasPuzzle.Addition(target).apply { unlock(true) }
            val walk = assertNotNull(sum.walk(listOf(first) + edge), "$target from $first")
            walk.zipWithNext { a, b -> assertTrue(maxOf(abs(a / 5 - b / 5), abs(a % 5 - b % 5)) == 1, "$target: $walk") }
            val results = walk.map { sum.step(it) }
            assertEquals(ScabarasPuzzle.Result.SOLVED, results.last(), "$target: $walk")
            assertFalse(ScabarasPuzzle.Result.WRONG in results)
        }
    }

    @Test
    fun `memory and obelisks point at the next one only`() {
        val memory = ScabarasPuzzle.Memory(9, resetOnWrong = true)
        assertEquals(null, memory.next)
        val token = memory.show(listOf(4, 7, 2))!!
        assertEquals(null, memory.next)
        memory.finishPlayback(token)
        repeat(3) { memory.step(memory.next!!) }
        assertTrue(memory.complete && memory.next == null)
        val obelisks = ScabarasPuzzle.Obelisks(listOf(3, 1, 4, 0, 2), resetOnWrong = true)
        repeat(5) { obelisks.strike(obelisks.next!!) }
        assertTrue(obelisks.complete)
    }

    @Test
    fun `following the pairs finishes the matching room`() {
        val matching = ScabarasPuzzle.Matching((1..9).shuffled(), (1..9).shuffled(), 2, emptySet())
        var steps = 0
        while (!matching.complete) {
            val (board, cell) = matching.next().first()
            assertTrue(matching.activate(board, cell) != ScabarasPuzzle.Result.WRONG)
            check(++steps <= 18)
        }
    }

    private fun follow(board: HetBoard) {
        val steps = assertNotNull(HetSolver.solve(board))
        for (s in steps) when (s.action) {
            HetSolver.Action.ROTATE -> repeat(s.turns) { board.mirrorAt(s.pos)!!.rotate(true) }
            HetSolver.Action.PLACE -> assertTrue(board.place(s.pos, s.turns))
            HetSolver.Action.CLEAN -> assertTrue(board.clean(s.pos))
            HetSolver.Action.BREAK -> board.layout.walls.first { s.pos in it.tiles }.tiles.forEach { board.breakWorn(it) }
        }
        assertTrue(board.trace().hitTarget, "$steps")
        assertEquals(emptyList(), HetSolver.solve(board))
    }

    @Test
    fun `the mirror steps bring the beam onto the statue`() {
        for (layout in HetLayouts.ALL) for (group in listOf(false, true)) {
            follow(HetBoard(layout, group))
            // One mirror picked up: it has to go back somewhere.
            val board = HetBoard(layout, group)
            board.pickUp(board.mirrors.first { it.movable }.pos)
            follow(board)
            // Every mirror picked up.
            val empty = HetBoard(layout, group)
            empty.mirrors.filter { it.movable }.map { it.pos }.forEach { empty.pickUp(it) }
            follow(empty)
        }
        assertEquals(3, HetSolver.solve(HetBoard(HetLayouts.ENERGY_BEAM, false))!!.count { it.action == HetSolver.Action.ROTATE })
        assertNotNull(HetBoard(HetLayouts.ENERGY_BEAM, false).mirrorAt(HetPos(3673, 5280)))
    }

    /** CrabsRoom.moveFocus: straight on, right at every crab. */
    private fun orb(start: CrabRoute.Spot, direction: Int, crabs: List<CrabRoute.Spot>, target: CrabRoute.Spot): Boolean {
        var at = start
        var d = direction
        repeat(200) {
            var turns = 0
            while (true) {
                val (dx, dz) = CrabsRoom.DIRECTIONS[d]
                val ahead = CrabRoute.Spot(at.x + dx, at.z + dz)
                if (ahead in crabs) { if (++turns >= 2) return false; d = (d + 1) and 3; continue }
                if (ahead == target) return true
                if (ahead.x !in 0..15 || ahead.z !in 0..15) return false
                at = ahead
                break
            }
        }
        return false
    }

    @Test
    fun `crabs on the shown tiles bring the orb to the crystal`() {
        val start = CrabRoute.Spot(2, 14)
        var found = 0
        for (x in 1..14) for (z in 1..13) {
            val target = CrabRoute.Spot(x, z)
            val crabs = CrabRoute.find(start, 1, 1, target, setOf(target)) { _, to -> to.x in 0..15 && to.z in 0..15 } ?: continue
            found++
            assertTrue(crabs.size <= 4 && orb(start, 1, crabs, target), "$target: $crabs")
        }
        assertTrue(found > 150, "only $found crystals reachable")
    }

    @Test
    fun `a brazier lights at least four times in ten`() {
        assertEquals(0.4, IceDemonRoom.lightChance(1))
        assertEquals(0.78, IceDemonRoom.lightChance(99), 1e-9)
    }
}
