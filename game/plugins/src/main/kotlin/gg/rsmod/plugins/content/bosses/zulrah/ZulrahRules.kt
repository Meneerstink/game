package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Form
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Spot
import kotlin.math.abs
import kotlin.math.ceil

/** Zulrah's numbers and decisions, without any game state. Sources: OSRS Wiki "Zulrah", "Zulrah/Strategies", "Snakeling"; timings TSPS-241. */
object ZulrahRules {
    const val MAX_HIT = 41
    const val STEP_TICKS = 3
    const val FIRST_STEP_TICKS = 11
    const val INTERACT_AFTER_RISE = 4
    const val DIVE_TICKS = 3
    const val RISE_TO_ACT_TICKS = 3
    /** Hits already on their way when it dives land together, this long after the dive. */
    const val DIVE_HOLDS_HITS_TICKS = 6
    /** A run of clouds or orbs takes a tick longer before an attack or the dive. */
    const val SPIT_RUN_EXTRA_TICKS = 1
    const val BLUE_RANGED_CHANCE = 0.3
    /** Wiki: after three minutes the green form may also use magic. */
    const val LONG_FIGHT_TICKS = 300
    const val LONG_GREEN_MAGIC_CHANCE = 0.1

    const val DAMAGE_CAP = 50
    const val DAMAGE_CAP_LOW = 45

    const val CLOUD_TICKS = 30
    val CLOUD_DAMAGE = 1..4

    const val SNAKELING_LIFE_TICKS = 67
    const val SNAKELING_WAKE_TICKS = 3
    const val SNAKELING_MAGIC_CHANCE = 0.5
    const val SNAKELING_SPEED = 3
    const val SNAKELING_MELEE_MAX = 15
    const val SNAKELING_MAGIC_MAX = 13
    const val SNAKELING_MAGIC_RANGE = 6

    val TAIL_DAMAGE = 20..30
    /** Three seconds. */
    const val TAIL_STUN_TICKS = 5
    const val TAIL_SECOND_AIM = 7
    const val TAIL_STRIKE_DELAY = 5
    const val TAIL_END = 15

    /** Beside the pillars, where the tail cannot reach. */
    private val tailSafe = setOf(Spot(2273, 3072), Spot(2272, 3072), Spot(2264, 3072), Spot(2263, 3072))
    /** The first swing of the first two rotations never reaches the tip in the north-east. */
    private val firstSwingSafe = Spot(2274, 3077)

    /** Wiki: a hit above 50 is replaced by one of 45 to 50. [roll] is 0.0 until 1.0. */
    fun capDamage(damage: Int, roll: Double): Int =
        if (damage <= DAMAGE_CAP) damage else DAMAGE_CAP_LOW + (roll * (DAMAGE_CAP - DAMAGE_CAP_LOW + 1)).toInt()

    /** Server ticks before a projectile that arrives on client cycle [endCycle] lands. */
    fun landTicks(endCycle: Int): Int = maxOf(1, ceil(endCycle / 30.0).toInt())

    enum class Tail(val knockback: Int) { LEFT(2), RIGHT(1) }

    /** Which way the tail swings, or null when it has no animation; [zulrahX] is its south-west tile. */
    fun tailSwing(playerX: Int, playerZ: Int, zulrahX: Int): Tail? {
        val north = playerZ >= 3074
        return when {
            playerX < zulrahX - 1 -> if (north) Tail.RIGHT else Tail.LEFT
            playerX > zulrahX + 5 -> if (north) Tail.LEFT else Tail.RIGHT
            playerZ == 3078 -> null
            playerX >= 2268 -> Tail.LEFT
            else -> Tail.RIGHT
        }
    }

    /** Whether the tail aimed at [aimed] reaches a player who now stands on [here]; the caller checks the line of sight. */
    fun tailReaches(aimed: Spot, here: Spot, firstSwing: Boolean, rotation: Int): Boolean =
        abs(aimed.x - here.x) <= 1 && abs(aimed.z - here.z) <= 1 && here !in tailSafe &&
            !(firstSwing && rotation <= 1 && here == firstSwingSafe)

    fun cloudCovers(centre: Spot, here: Spot): Boolean = abs(centre.x - here.x) <= 1 && abs(centre.z - here.z) <= 1

    /** Extra ticks after step [index] of [steps]: a run of clouds/orbs that ends here, unless a wait follows. */
    fun extraTicksAfter(steps: List<ZulrahRotations.Step>, index: Int): Int {
        val next = steps.getOrNull(index + 1)
        return if (steps[index].spit && next?.spit != true && next !is ZulrahRotations.Step.Wait) SPIT_RUN_EXTRA_TICKS else 0
    }

    fun osrsNpc(form: Form): Int = when (form) {
        Form.GREEN -> 2042
        Form.RED -> 2043
        Form.BLUE -> 2044
    }
}
