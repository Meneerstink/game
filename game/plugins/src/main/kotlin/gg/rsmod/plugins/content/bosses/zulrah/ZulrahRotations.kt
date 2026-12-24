package gg.rsmod.plugins.content.bosses.zulrah

/**
 * Zulrah's four rotations. Donor: TSPS-241 `Rotations.Zulrah.js` (itself Near-Reality's tiles, checked there against recorded OSRS
 * fights); order and forms: OSRS Wiki "Zulrah/Strategies", Rotation overview.
 *
 * The fight opens in the middle in green form with four cloud barrages. Every rotation ends the same way after five ranged attacks,
 * and that closing phase counts as the first phase of the next rotation, which is picked at random and may be the same one.
 */
object ZulrahRotations {
    enum class Form { GREEN, RED, BLUE }

    /** South-west tile of Zulrah (size 5) on each side of the shrine, in OSRS map coordinates. */
    enum class Position(val x: Int, val z: Int) { MIDDLE(2266, 3073), SOUTH(2266, 3062), WEST(2256, 3071), EAST(2276, 3071) }

    enum class Style { RANGED, MAGIC }

    data class Spot(val x: Int, val z: Int)

    sealed class Step {
        data class Ranged(val count: Int) : Step()
        /** Blue form: magic, with some ranged mixed in ([ZulrahRules.BLUE_RANGED_CHANCE]). */
        data class Magic(val count: Int) : Step()
        /** Alternates ranged and magic, beginning with [first]. */
        data class Jad(val first: Style, val count: Int) : Step()
        /** Two clouds, each a 3x3 around its spot; [first] is thrown first. */
        data class Clouds(val first: Spot, val second: Spot) : Step()
        data class Snakeling(val spot: Spot) : Step()
        /** The red form's two tail swings. */
        object Melee : Step()
        data class Wait(val ticks: Int) : Step()

        val spit: Boolean get() = this is Clouds || this is Snakeling
    }

    data class Phase(val position: Position, val form: Form, val steps: List<Step>)

    private fun c(x1: Int, z1: Int, x2: Int, z2: Int) = Step.Clouds(Spot(x1, z1), Spot(x2, z2))
    private fun s(x: Int, z: Int) = Step.Snakeling(Spot(x, z))
    private fun phase(position: Position, form: Form, vararg steps: Step) = Phase(position, form, steps.toList())
    private val melee = Step.Melee
    private val wait = Step.Wait(1)

    private val fill = arrayOf<Step>(c(2269, 3069, 2272, 3069), c(2263, 3070, 2266, 3069), c(2273, 3072, 2273, 3075), c(2263, 3076, 2263, 3073))

    val OPENING = phase(Position.MIDDLE, Form.GREEN, *fill)
    val CLOSING = phase(Position.MIDDLE, Form.GREEN, Step.Ranged(5), wait, *fill)

    private val southOrbs = arrayOf<Step>(s(2263, 3076), s(2263, 3073), c(2263, 3070, 2266, 3069), c(2272, 3069, 2273, 3072), s(2273, 3075), s(2273, 3078))
    private val southMixed = arrayOf<Step>(s(2263, 3070), c(2266, 3069, 2269, 3069), s(2263, 3076), c(2272, 3069, 2273, 3072), s(2263, 3073))
    private val jadClouds = arrayOf<Step>(c(2263, 3070, 2266, 3069), c(2269, 3069, 2272, 3069), c(2263, 3073, 2263, 3076), c(2273, 3072, 2273, 3075))

    /** Phases 2 and onwards of each rotation. */
    val ROTATIONS: List<List<Phase>> = listOf(
        listOf(
            phase(Position.MIDDLE, Form.RED, melee),
            phase(Position.MIDDLE, Form.BLUE, Step.Magic(4)),
            phase(Position.SOUTH, Form.GREEN, Step.Ranged(5), *southOrbs),
            phase(Position.MIDDLE, Form.RED, melee),
            phase(Position.WEST, Form.BLUE, Step.Magic(5)),
            phase(Position.SOUTH, Form.GREEN, c(2269, 3069, 2272, 3069), c(2263, 3070, 2266, 3069), c(2263, 3073, 2263, 3076),
                s(2272, 3071), s(2273, 3075), s(2273, 3077), s(2273, 3072)),
            phase(Position.SOUTH, Form.BLUE, Step.Magic(5), *southMixed),
            phase(Position.WEST, Form.GREEN, Step.Jad(Style.RANGED, 10), *jadClouds),
            phase(Position.MIDDLE, Form.RED, melee),
        ),
        listOf(
            phase(Position.MIDDLE, Form.RED, melee),
            phase(Position.MIDDLE, Form.BLUE, Step.Magic(4)),
            phase(Position.WEST, Form.GREEN, c(2273, 3072, 2272, 3069), c(2273, 3075, 2273, 3078), c(2269, 3069, 2266, 3069), wait,
                s(2266, 3069), s(2263, 3070), s(2263, 3073), s(2263, 3076)),
            phase(Position.SOUTH, Form.BLUE, Step.Magic(5), *southOrbs),
            phase(Position.MIDDLE, Form.RED, melee),
            phase(Position.EAST, Form.GREEN, Step.Ranged(5)),
            phase(Position.SOUTH, Form.BLUE, Step.Magic(5), *southMixed),
            phase(Position.WEST, Form.GREEN, Step.Jad(Style.RANGED, 10), *jadClouds),
            phase(Position.MIDDLE, Form.RED, melee),
        ),
        listOf(
            phase(Position.EAST, Form.GREEN, Step.Ranged(5), s(2273, 3078), s(2273, 3075), s(2273, 3072)),
            phase(Position.MIDDLE, Form.RED, c(2273, 3078, 2273, 3075), s(2273, 3072), c(2272, 3070, 2269, 3069), s(2266, 3069),
                c(2263, 3070, 2263, 3073), s(2263, 3076), melee),
            phase(Position.WEST, Form.BLUE, Step.Magic(5)),
            phase(Position.SOUTH, Form.GREEN, Step.Ranged(5)),
            phase(Position.EAST, Form.BLUE, Step.Magic(5)),
            phase(Position.MIDDLE, Form.GREEN, c(2273, 3078, 2273, 3075), c(2273, 3072, 2272, 3069), c(2269, 3069, 2266, 3069),
                s(2263, 3070), s(2263, 3076), s(2263, 3073)),
            phase(Position.WEST, Form.GREEN, Step.Ranged(5)),
            phase(Position.MIDDLE, Form.BLUE, Step.Magic(5), c(2263, 3076, 2263, 3073), c(2263, 3070, 2266, 3069),
                s(2269, 3069), s(2272, 3069), s(2273, 3072)),
            phase(Position.EAST, Form.GREEN, Step.Jad(Style.MAGIC, 10)),
            phase(Position.MIDDLE, Form.BLUE, s(2263, 3076), s(2263, 3070), s(2263, 3072), s(2273, 3078)),
        ),
        listOf(
            phase(Position.EAST, Form.BLUE, s(2272, 3069), s(2273, 3078), s(2273, 3075), s(2273, 3072), Step.Magic(6)),
            phase(Position.SOUTH, Form.GREEN, Step.Ranged(4), c(2263, 3070, 2269, 3069), c(2266, 3069, 2272, 3069)),
            phase(Position.WEST, Form.BLUE, s(2263, 3076), s(2263, 3073), s(2266, 3069), s(2269, 3069), Step.Magic(4)),
            phase(Position.MIDDLE, Form.RED, melee, c(2263, 3070, 2269, 3069), c(2266, 3069, 2272, 3069)),
            phase(Position.EAST, Form.GREEN, Step.Ranged(4)),
            phase(Position.SOUTH, Form.GREEN, s(2263, 3076), s(2263, 3073), s(2263, 3070), s(2273, 3072), s(2273, 3075), s(2273, 3078), wait,
                c(2273, 3075, 2273, 3078), c(2272, 3069, 2273, 3072), c(2269, 3069, 2266, 3069)),
            phase(Position.WEST, Form.BLUE, Step.Magic(5), s(2263, 3076), s(2263, 3073), s(2263, 3070), s(2266, 3069)),
            phase(Position.MIDDLE, Form.GREEN, Step.Ranged(5)),
            phase(Position.MIDDLE, Form.BLUE, Step.Magic(4), c(2263, 3073, 2266, 3069), c(2263, 3070, 2263, 3076), c(2269, 3069, 2272, 3069)),
            phase(Position.EAST, Form.GREEN, Step.Jad(Style.MAGIC, 8)),
            phase(Position.MIDDLE, Form.BLUE, s(2263, 3076), s(2263, 3073), s(2273, 3075), s(2273, 3078)),
        ),
    )

    /** The phases in fight order: opening, a rotation, its closing phase, the next rotation, and so on. [pick] returns 0..3. */
    class Cursor(private val pick: () -> Int) {
        var rotation = pick()
            private set
        private var index = -1
        private var started = false

        fun next(): Phase {
            if (!started) {
                started = true
                return OPENING
            }
            index++
            ROTATIONS[rotation].getOrNull(index)?.let { return it }
            rotation = pick()
            index = -1
            return CLOSING
        }
    }
}
