package gg.rsmod.plugins.content.activity.toa.het

/** TOA-COX-PUZZELHULP: what is left to do before the beam reaches the shielded statue, the fewest actions first. */
object HetSolver {
    enum class Action { ROTATE, PLACE, CLEAN, BREAK }

    /** [turns] = quarter turns clockwise (ROTATE), the mirror's wanted rotation (PLACE). */
    data class Step(val pos: HetPos, val action: Action, val turns: Int = 0)

    private const val TURN_COST = 1
    private const val PLACE_COST = 4
    private const val CLEAN_COST = 1
    private const val BREAK_COST = 2
    private const val MIRRORS = 3

    /** The steps of the cheapest route, empty when the beam already gets there, null when there is none. */
    fun solve(board: HetBoard): List<Step>? {
        val l = board.layout
        var best: List<Step>? = null
        var bestCost = Int.MAX_VALUE
        val steps = ArrayList<Step>()
        val path = HashSet<HetPos>()

        fun walk(from: HetPos, dir: HetDir, cost: Int, movableUsed: Int) {
            val walked = ArrayList<HetPos>()
            val stepsBefore = steps.size
            var at = from
            var spent = cost
            while (true) {
                if (spent >= bestCost) break
                if (at in l.target) { best = steps.toList(); bestCost = spent; break }
                if (at.x !in l.minX..l.maxX || at.z !in l.minZ..l.maxZ || at in path) break
                if (at in board.worn) {
                    val wall = l.walls.first { at in it.tiles }
                    if (steps.none { it.action == Action.BREAK && it.pos in wall.tiles }) { steps += Step(at, Action.BREAK); spent += BREAK_COST }
                } else if (board.blocked(at)) break
                path += at; walked += at
                val mirror = board.mirrorAt(at)
                if (mirror != null && !mirror.movable) {
                    if (mirror.dirty) { steps += Step(at, Action.CLEAN); spent += CLEAN_COST }
                    val (a, b) = HetMirror.FACES[mirror.rotation]
                    val out = when (dir.opposite) { a -> b; b -> a; else -> null }
                    if (out != null) walk(at.step(out), out, spent, movableUsed)
                    break
                }
                if (movableUsed < MIRRORS) for (out in HetDir.values()) {
                    if (out == dir || out == dir.opposite) continue
                    val wanted = HetMirror.rotationFor(dir, out) ?: continue
                    val turns = if (mirror == null) 0 else (wanted - mirror.rotation + 4) % 4
                    val step = when {
                        mirror == null -> Step(at, Action.PLACE, wanted)
                        turns == 0 -> null
                        else -> Step(at, Action.ROTATE, turns)
                    }
                    if (mirror == null && at in board.worn) continue
                    val price = when { mirror == null -> PLACE_COST; turns == 2 -> 2 * TURN_COST; turns == 0 -> 0; else -> TURN_COST }
                    step?.let { steps += it }
                    walk(at.step(out), out, spent + price, movableUsed + 1)
                    step?.let { steps.removeAt(steps.lastIndex) }
                }
                if (mirror != null) break // A mirror in the way always turns or stops the beam.
                at = at.step(dir)
            }
            while (steps.size > stepsBefore) steps.removeAt(steps.lastIndex)
            path.removeAll(walked.toSet())
        }

        walk(l.caster.centre.step(l.casterFacing, l.caster.size / 2 + 1), l.casterFacing, 0, 0)
        return best
    }
}
