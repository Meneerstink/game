package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.cmd.TestLib

/**
 * The implings that wander over Gielinor (night run 26-12: the catch, the jars and their clues were built, but not one impling stood
 * in the world, so nobody could reach any of it).
 *
 * OSRS Wiki "Impling", Spawn mechanics (26-12-2026): every thirty minutes all wandering implings leave; then 4 implings of the high
 * table, N (5..10) of the mid table and 2N of the low table are each put on a random one of the shared points, and eleven more points
 * always get one of the low table. They become visible after two minutes. A caught overworld impling is gone until the next cycle.
 *
 * Not taken over: the lucky impling (1/101 of the high table; it does not exist in the 667 cache, the roll is made again), the points
 * on map squares this world does not have (Varlamore, Prifddinas, Harmony Island), and Puro-Puro itself (owner 23-12: no).
 */
object ImplingSpawns {
    /** Thirty minutes and two minutes, in game ticks. */
    const val CYCLE_TICKS = 3000
    const val HIDDEN_TICKS = 200

    /** They stay near the point; OSRS lets them roam up to a hundred tiles. */
    const val WALK_RADIUS = 100

    /** How far one may have drifted during its two invisible minutes. */
    const val DRIFT = 15

    val CycleTimer = TimerKey()
    val AppearTimer = TimerKey()

    class Table(vararg rows: Pair<Int, Int>) {
        val rows = rows.toList()
        val total = rows.sumOf { it.second }

        /** [roll] is 0 until [total]. */
        fun pick(roll: Int): Int {
            var left = roll
            for ((npc, weight) in rows) {
                if (left < weight) return npc
                left -= weight
            }
            error("roll $roll outside $total")
        }
    }

    val LOW = Table(
        Npcs.BABY_IMPLING to 20, Npcs.YOUNG_IMPLING to 20, Npcs.GOURMET_IMPLING to 20,
        Npcs.EARTH_IMPLING to 20, Npcs.ESSENCE_IMPLING to 10, Npcs.ECLECTIC_IMPLING to 10,
    )
    val MID = Table(
        Npcs.GOURMET_IMPLING to 10, Npcs.EARTH_IMPLING to 10, Npcs.ESSENCE_IMPLING to 20, Npcs.ECLECTIC_IMPLING to 37,
        Npcs.NATURE_IMPLING to 20, Npcs.MAGPIE_IMPLING to 2, Npcs.NINJA_IMPLING to 1,
    )
    val HIGH = Table(
        Npcs.NATURE_IMPLING to 10, Npcs.MAGPIE_IMPLING to 50, Npcs.NINJA_IMPLING to 30, Npcs.DRAGON_IMPLING to 10,
    )

    private fun points(vararg xz: Int) = xz.toList().chunked(2) { Tile(it[0], it[1]) }

    /** The wiki map "Variable-tier spawns". */
    val POINTS = points(
        1254, 3559, 1275, 3749, 1705, 3479, 2203, 3236, 2331, 3639, 2394, 3512, 2459, 3418, 2584, 2972, 2592, 3252, 2739, 3342,
        2841, 2928, 2849, 3033, 3018, 3523, 3020, 3424, 3143, 3231, 3239, 3283, 3292, 3265, 3356, 3013, 3408, 3125, 3441, 3351,
        3454, 3486, 3548, 3528, 3677, 3321, 2982, 3276, 3169, 3001, 2904, 3489, 2646, 3421, 2654, 3609, 1616, 3701, 3135, 3378,
        2727, 3768, 2814, 3512, 2470, 3217, 2740, 3535, 1600, 3837, 2843, 3161, 1525, 3520, 3730, 3016, 2526, 3101, 2500, 2875,
    )

    /** The ten "Low-tier spawns" of the same map and the one of the Zanaris market. */
    val LOW_POINTS = points(
        1705, 3483, 2354, 3608, 2279, 3188, 2455, 3084, 2567, 3384, 2784, 3463, 2967, 3411, 3093, 3238, 3283, 3428, 3278, 3155,
        2481, 4442,
    )

    /** What one cycle puts down: impling to point. [random] answers 0 until its argument. */
    fun plan(random: (Int) -> Int): List<Pair<Int, Tile>> {
        val n = 5 + random(6)
        fun roll(table: Table, times: Int) = List(times) { table.pick(random(table.total)) to POINTS[random(POINTS.size)] }
        return roll(HIGH, 4) + roll(MID, n) + roll(LOW, n * 2) + LOW_POINTS.map { LOW.pick(random(LOW.total)) to it }
    }

    private var wandering = listOf<Npc>()

    fun startCycle(world: World) {
        wandering.filter { world.npcs.contains(it) }.forEach { world.remove(it) }
        wandering = emptyList()
        world.timers[AppearTimer] = HIDDEN_TICKS
        world.timers[CycleTimer] = CYCLE_TICKS
    }

    fun appear(world: World) {
        wandering = plan { world.random(it - 1) }.map { (id, point) ->
            val drifted = point.transform(world.random(-DRIFT..DRIFT), world.random(-DRIFT..DRIFT))
            val tile = TestLib.nearestStandable(world, drifted) ?: TestLib.nearestStandable(world, point) ?: point
            Npc(id, tile, world).also {
                it.respawnOverride = false
                it.walkRadius = WALK_RADIUS
                world.spawn(it)
            }
        }
    }
}
