package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.hud.AgilityHud
import gg.rsmod.plugins.content.skills.summoning.SkillingPets
import java.util.concurrent.ThreadLocalRandom

/**
 * OSRS rooftop agility courses (DONOR-2312-667-EN-SYSTEMEN, owner's yes 23-12): Varrock 30, Seers' Village 60, Pollnivneach 70 and Rellekka 80.
 * These four cities have the OSRS houses on the same tiles, so only the course itself came in (OsrsRooftopMapTool + `OsrsLocImportTool rooftops`,
 * the local loc ids are in [Loc]). Draynor, Al Kharid, Canifis, Falador and Ardougne were rebuilt in the 667 map and are not here.
 *
 * Moves, animations, sounds and tiles: Kronos `courses/rooftop/<X>Course.java` and Near Reality `agility/<x>rooftop`; Pollnivneach has no donor code -
 * its landing tiles are the OSRS roofs next to each obstacle. Levels, experience, failing and damage: OSRS Wiki course pages (2026-12-25).
 * Marks of grace: OSRS Wiki "Mark of Grace", Spawning mechanics (Mod Ash / Mod Lykos).
 */
object RooftopCourses {
    /** OSRS loc id -> the id it has in our cache. */
    object Loc {
        const val VARROCK_ROUGH_WALL = 73077 // 14412
        const val VARROCK_CLOTHES_LINE = 73078 // 14413
        const val VARROCK_GAP_RUINS = 73079 // 14414
        const val VARROCK_WALL = 73080 // 14832
        const val VARROCK_GAP_ROOF = 73081 // 14833
        const val VARROCK_GAP_BALCONY = 73082 // 14834
        const val VARROCK_GAP_BUILDING = 73083 // 14835
        const val VARROCK_LEDGE = 73084 // 14836
        const val VARROCK_EDGE = 73085 // 14841

        const val SEERS_WALL = 73088 // 14927
        const val SEERS_GAP_BANK = 73089 // 14928
        const val SEERS_GAP_ROPE_HOUSE = 73090 // 14929
        const val SEERS_GAP_CHURCH = 73091 // 14930
        const val SEERS_EDGE = 73092 // 14931
        const val SEERS_TIGHTROPE = 73093 // 14932

        const val POLL_BASKET = 73096 // 14935
        const val POLL_MARKET_STALL = 73097 // 14936
        const val POLL_BANNER = 73098 // 14937
        const val POLL_GAP = 73099 // 14938
        const val POLL_TREE = 73100 // 14939
        const val POLL_ROUGH_WALL = 73101 // 14940
        const val POLL_MONKEYBARS = 73102 // 14941
        const val POLL_TREE_TOP = 73105 // 14944
        const val POLL_DRYING_LINE = 73106 // 14945

        const val RELLEKKA_ROUGH_WALL = 73107 // 14946
        const val RELLEKKA_GAP = 73108 // 14947
        const val RELLEKKA_TIGHTROPE = 73109 // 14987
        const val RELLEKKA_GAP_SLOPE = 73111 // 14990
        const val RELLEKKA_GAP_HUT = 73112 // 14991
        const val RELLEKKA_LONG_TIGHTROPE = 73113 // 14992
        const val RELLEKKA_FISH = 73115 // 14994
    }

    /** One walkable roof of a course: plane and minX, minZ, maxX, maxZ (measured on the map, equal to OSRS). */
    class Roof(
        val height: Int,
        val minX: Int,
        val minZ: Int,
        val maxX: Int,
        val maxZ: Int,
    ) {
        fun contains(t: Tile) = t.height == height && t.x in minX..maxX && t.z in minZ..maxZ
    }

    enum class Course(
        val title: String,
        val level: Int,
        /** OSRS Wiki obstacle xp in order; the last one is the finish of a full lap. */
        val xp: List<Double>,
        /** The finish with the hard diary of this course (Wiki), 0 = no such perk. */
        val diaryFinishXp: Double,
        val diary: Diaries.Diary?,
        /** The unboosted chance of a mark on a finished lap once the timer ran out: `markChance / 30`. */
        val markChance: Int,
        /** The squirrel's base chance: OSRS Wiki "Giant squirrel". */
        val petBase: Int,
        val roofs: List<Roof>,
        val marks: List<Tile>,
        val stage: AttributeKey<Int> = AttributeKey(),
    ) {
        VARROCK(
            "Varrock", 30, listOf(13.5, 23.0, 19.0, 28.0, 10.0, 24.5, 4.5, 3.5, 143.7), 0.0, null, 10, 24_410,
            listOf(
                Roof(3, 3214, 3410, 3219, 3419), Roof(3, 3201, 3413, 3208, 3417), Roof(1, 3194, 3416, 3197, 3416), Roof(3, 3192, 3402, 3198, 3406),
                Roof(3, 3182, 3382, 3208, 3401), Roof(3, 3218, 3393, 3232, 3403), Roof(3, 3236, 3403, 3240, 3415),
            ),
            listOf(Tile(3185, 3394, 3), Tile(3191, 3394, 3), Tile(3196, 3416, 1), Tile(3238, 3406, 3), Tile(3220, 3401, 3)),
        ),
        SEERS(
            "Seers' Village", 60, listOf(45.0, 20.0, 20.0, 35.0, 15.0, 435.0), 0.0, Diaries.Diary.KANDARIN, 10, 35_205,
            listOf(
                Roof(3, 2721, 3490, 2730, 3497), Roof(2, 2705, 3488, 2713, 3495), Roof(2, 2710, 3477, 2716, 3481), Roof(3, 2700, 3470, 2715, 3475),
                Roof(2, 2698, 3460, 2702, 3465),
            ),
            listOf(Tile(2727, 3493, 3), Tile(2707, 3493, 2), Tile(2710, 3493, 2), Tile(2712, 3481, 2), Tile(2698, 3465, 2)),
        ),
        POLLNIVNEACH(
            "Pollnivneach", 70, listOf(10.0, 45.0, 65.0, 35.0, 75.0, 5.0, 55.0, 60.0, 540.0), 666.0, Diaries.Diary.DESERT, 10, 33_422,
            listOf(
                Roof(1, 3346, 2963, 3351, 2968), Roof(1, 3352, 2972, 3356, 2976), Roof(1, 3360, 2977, 3362, 2979), Roof(1, 3364, 2974, 3369, 2976),
                Roof(1, 3365, 2981, 3369, 2986), Roof(2, 3355, 2980, 3365, 2985), Roof(2, 3357, 2990, 3370, 2995), Roof(2, 3356, 3000, 3362, 3004),
            ),
            listOf(Tile(3347, 2968, 1), Tile(3353, 2975, 1), Tile(3359, 2983, 2), Tile(3362, 2993, 2), Tile(3357, 3002, 2)),
        ),
        RELLEKKA(
            "Rellekka", 80, listOf(20.0, 30.0, 40.0, 85.0, 25.0, 105.0, 475.0), 615.0, Diaries.Diary.FREMENNIK, 12, 31_063,
            listOf(
                Roof(3, 2622, 3672, 2626, 3676), Roof(3, 2615, 3658, 2622, 3668), Roof(3, 2626, 3651, 2630, 3655), Roof(3, 2639, 3649, 2644, 3653),
                Roof(3, 2643, 3657, 2650, 3662), Roof(3, 2655, 3665, 2666, 3685),
            ),
            listOf(Tile(2623, 3675, 3), Tile(2628, 3652, 3), Tile(2629, 3653, 3), Tile(2641, 3650, 3), Tile(2642, 3651, 3)),
        ),

        // KOUREND-RESTEN-2512: the Shayzien Agility Course (OSRS Wiki, 25-12-2026); its platforms stand over the camp. Donor of the tiles:
        // TSPS-241 ShayzienBasic/ShayzienAdvanced. The first three obstacles belong to both laps (shayzien_course.plugin.kts).
        SHAYZIEN(
            "Shayzien Basic", 1, listOf(5.5, 8.0, 9.0, 7.0, 9.0, 9.0, 106.0), 0.0, null, 10, 31_804,
            listOf(Roof(2, 1507, 3616, 1557, 3647), Roof(3, 1507, 3616, 1557, 3647)),
            listOf(Tile(1553, 3632, 3), Tile(1539, 3633, 2), Tile(1524, 3636, 2)),
        ),
        SHAYZIEN_ADVANCED(
            "Shayzien Advanced", 45, listOf(5.5, 8.0, 9.0, 23.0, 18.0, 21.0, 23.0, 400.0), 0.0, null, 10, 29_738,
            listOf(Roof(2, 1507, 3616, 1557, 3647), Roof(3, 1507, 3616, 1557, 3647)),
            listOf(Tile(1553, 3632, 3), Tile(1539, 3633, 2), Tile(1524, 3636, 2)),
        ),
        ;

        val obstacles get() = xp.size
    }

    /** OSRS Wiki Deadman Mode: "No dungeons or Rooftop Agility Courses are considered safezones, even if accessible from safe city limits". */
    fun onRoof(tile: Tile): Boolean = tile.height > 0 && Course.values().any { c -> c.roofs.any { it.contains(tile) } }

    /** The xp of obstacle [index] (1-based) for a player with or without the hard diary of the course. */
    fun experience(
        course: Course,
        index: Int,
        hardDiary: Boolean,
    ): Double = if (index == course.obstacles && hardDiary && course.diaryFinishXp > 0.0) course.diaryFinishXp else course.xp[index - 1]

    private fun hardDiary(
        player: Player,
        course: Course,
    ) = course.diary != null && Diaries.tierDone(player, course.diary, Diaries.Tier.HARD)

    /** Refuses a player below the course level; every obstacle asks it (OSRS: "You need an Agility level of N ..."). */
    fun mayStart(
        player: Player,
        course: Course,
    ): Boolean = player.hasAgility(course.level, "You need an Agility level of ${course.level} to attempt this.")

    /**
     * Obstacle [index] is done: its xp, the lap stage, and on the last one the lap itself. The finish pays its big xp only for a lap that passed
     * every obstacle in order (the stage), like the other courses here.
     */
    fun finished(
        player: Player,
        course: Course,
        index: Int,
    ) {
        if (index == 1) player.attr[course.stage] = 1 else player.advanceCourse(course.stage, index)
        val last = index == course.obstacles
        val lap = last && player.courseStage(course.stage) == index
        if (!last || lap) player.addXp(Skills.AGILITY, experience(course, index, hardDiary(player, course)))
        if (last) player.attr[course.stage] = 0
        if (lap) {
            SkillingPets.agilityLap(player, course.petBase, "lap:${course.name.lowercase()}")
            rollMark(player, course)
        }
    }

    // ---- marks of grace ----

    /** The minute (epoch) the player's last mark appeared: "This timer persists even after logging out". */
    val LAST_MARK_MINUTE = AttributeKey<Int>("rooftop_mark_minute")

    private const val MARK_COOLDOWN_MINUTES = 3

    /** "players have 10 minutes to pick it up". */
    const val MARK_CYCLES = 1000

    /**
     * Wiki: 2/5 on Rellekka and 2/6 on the others once 3 minutes went by since the last mark; at 20 or more levels over the course (unboosted) the
     * chance is 80% lower. In 150ths, so both are whole numbers.
     */
    fun markChanceOf150(
        course: Course,
        level: Int,
    ): Int = if (level >= course.level + 20) course.markChance else course.markChance * 5

    /** The second roll after a failed one: Seers' Village 5, 10 or 15% with the easy, medium or hard Kandarin diary. */
    fun rerollPercent(
        course: Course,
        tierDone: (Diaries.Tier) -> Boolean,
    ): Int =
        when {
            course != Course.SEERS || !tierDone(Diaries.Tier.EASY) -> 0
            !tierDone(Diaries.Tier.MEDIUM) -> 5
            !tierDone(Diaries.Tier.HARD) -> 10
            else -> 15
        }

    private fun rollMark(
        player: Player,
        course: Course,
    ) {
        val random = ThreadLocalRandom.current()
        val minute = (System.currentTimeMillis() / 60_000).toInt()
        // Pollnivneach and Rellekka: a 1/3 chance that the timer is two minutes with the hard diary.
        val shorter = course.diaryFinishXp > 0.0 && hardDiary(player, course) && random.nextInt(3) == 0
        val since = minute - (player.attr[LAST_MARK_MINUTE] ?: 0)
        if (since in 0 until (if (shorter) MARK_COOLDOWN_MINUTES - 1 else MARK_COOLDOWN_MINUTES)) return
        val hit = random.nextInt(150) < markChanceOf150(course, player.skills.getMaxLevel(Skills.AGILITY)) ||
            random.nextInt(100) < rerollPercent(course) { Diaries.tierDone(player, Diaries.Diary.KANDARIN, it) }
        if (!hit) return
        player.attr[LAST_MARK_MINUTE] = minute
        dropMark(player, course.marks[random.nextInt(course.marks.size)])
    }

    /** One mark for this player only; a mark still lying there grows and starts its 10 minutes again. */
    fun dropMark(
        player: Player,
        tile: Tile,
    ) {
        player.world.spawn(
            GroundItem(Graceful.MARK_OF_GRACE, 1, tile, player).also {
                it.publicCycles = Int.MAX_VALUE
                it.despawnCycles = MARK_CYCLES
            },
        )
    }

    // ---- failing ----

    /** OSRS Wiki damage per obstacle that can be failed. */
    fun clothesLineDamage(): Int = 3 + ThreadLocalRandom.current().nextInt(6) // 3-8

    fun varrockWallDamage(): Int = 2 + ThreadLocalRandom.current().nextInt(4) // 2-5

    /** "floor(1/17 Hitpoints + 2)" of the current hitpoints. */
    fun marketStallDamage(lifepoints: Int): Int = lifepoints / 17 + 2

    /** "10% of the player's current hitpoints, rounded down". */
    fun tightropeDamage(lifepoints: Int): Int = lifepoints / 10
}

const val ANIM_JUMP = 741
const val ANIM_LEAP = 2586
const val ANIM_LAND = 2588
const val ANIM_CLIMB_WALL = 828
const val ANIM_CLAMBER = 2585
const val ANIM_RUN_UP = 1995
const val ANIM_HOP = 1603
const val SOUND_JUMP = 2461
const val SOUND_LEAP = 2462
const val SOUND_LAND = 2468
const val SOUND_ROPE = 2495
const val SOUND_HOP = 1936

/** Body sets of the 667 cache: sideways along a ledge, back to it (ready 755 / walk 754) and facing it (ready 757 / walk 756). */
const val LEDGE_LEFT = 156
const val LEDGE_RIGHT = 157

/** Jump off this roof and land on [to]: leap 2586, a tick later on the other side with the landing 2588 (Kronos, every "Jump" gap). */
suspend fun QueueTask.roofLeap(
    player: Player,
    to: Tile,
) {
    player.faceTile(to)
    player.playSound(SOUND_LEAP, delay = 15)
    player.animate(ANIM_LEAP)
    wait(1)
    player.moveTo(to)
    player.animate(ANIM_LAND)
    wait(1)
}

/** A fall: the player lands on the street at [to], takes [damage] and starts the lap again. */
suspend fun QueueTask.roofFall(
    player: Player,
    course: RooftopCourses.Course,
    to: Tile,
    damage: Int,
) {
    player.resetRenderAnimation()
    player.moveTo(to)
    player.animate(ANIM_LAND)
    player.attr[course.stage] = 0
    player.hit(damage)
    wait(1)
}

/** The tile of the platform the obstacle starts from, in the player's own lane of a wide obstacle. */
fun laneX(
    player: Player,
    min: Int,
    max: Int,
) = player.tile.x.coerceIn(min, max)

/** The gaps that end hanging on a gutter (Varrock 14833, Seers 14929): jump south to the gutter three tiles on, clamber up one more. */
suspend fun QueueTask.jumpAndClamber(
    player: Player,
    gutter: Tile,
    up: Tile,
) {
    player.faceTile(up)
    player.playSound(SOUND_JUMP, delay = 15)
    player.animate(ANIM_JUMP)
    wait(1)
    player.moveTo(gutter)
    player.playSound(SOUND_LAND)
    player.animate(ANIM_CLAMBER)
    darkanForceMove(player, up, startCycles = 17, speedCycles = 27, direction = Direction.between(gutter, up))
    wait(1)
    player.animate(-1)
}
