package gg.rsmod.plugins.content.activity.cox.rooms

/**
 * TOA-COX-PUZZELHULP: where the crabs have to stand for the orb to reach a crystal. The orb goes straight on and turns right at every crab
 * (CrabsRoom.moveFocus); two crabs in a row on the same tile fizzle it.
 */
object CrabRoute {
    data class Spot(val x: Int, val z: Int)
    private data class State(val at: Spot, val direction: Int, val turned: Boolean)
    private class Node(val state: State, val crabs: List<Spot>, val path: Set<Spot>)

    private const val MAX_CRABS = 4

    /** The fewest crab tiles that bring the orb from [start] to [target]; null = no way. [open] = the orb can step from the first to the second. */
    fun find(start: Spot, direction: Int, turn: Int, target: Spot, crystals: Set<Spot>, open: (Spot, Spot) -> Boolean): List<Spot>? {
        fun next(s: Spot, d: Int) = CrabsRoom.DIRECTIONS[d].let { (dx, dz) -> Spot(s.x + dx, s.z + dz) }
        var layer = listOf(Node(State(start, direction, false), emptyList(), setOf(start)))
        val seen = HashSet<State>()
        for (crabs in 0..MAX_CRABS) {
            val turned = ArrayList<Node>()
            for (first in layer) {
                var at = first.state.at
                val d = first.state.direction
                val path = first.path.toMutableSet()
                var turnedHere = first.state.turned
                while (seen.add(State(at, d, turnedHere))) {
                    val ahead = next(at, d)
                    if (ahead == target) return first.crabs
                    if (ahead in crystals || ahead in first.crabs || !open(at, ahead)) break
                    // A crab on the tile ahead, unless the orb came over that tile: it turns here and has to have a way out.
                    val right = (d + turn) and 3
                    val out = next(at, right)
                    if (ahead !in path && !turnedHere) {
                        if (out == target) return first.crabs + ahead
                        if (out !in crystals && out !in first.crabs && open(at, out)) turned += Node(State(at, right, true), first.crabs + ahead, path.toSet())
                    }
                    at = ahead
                    turnedHere = false
                    path += at
                }
            }
            layer = turned
        }
        return null
    }
}
