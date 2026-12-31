package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.content.skills.agility.RooftopCourses.Course
import gg.rsmod.plugins.content.skills.agility.RooftopCourses.Loc

/**
 * The obstacles of the OSRS rooftop courses of Varrock, Seers' Village, Pollnivneach and Rellekka; data, xp, marks and sources in [RooftopCourses].
 * A fall always lands on the street right under the obstacle (measured: every fall tile is reachable street).
 */

/** One obstacle: number [index] of [course]; [cross] returns false when the player fell. */
fun rooftop(
    id: Int,
    option: String,
    course: Course,
    index: Int,
    cross: suspend QueueTask.(Player) -> Boolean,
) = shortcut(id, option) {
    if (!RooftopCourses.mayStart(player, course)) return@shortcut
    obstacle {
        if (cross(player)) RooftopCourses.finished(player, course, index)
    }
}

// These six lie one or two blocked tiles off the roof or behind its edge (measured in the client), so no roof tile borders on them: the
// player walks to the closest roof tile and starts from there.
listOf(Loc.VARROCK_WALL, Loc.POLL_MARKET_STALL, Loc.POLL_BANNER, Loc.POLL_GAP, Loc.POLL_TREE, Loc.POLL_DRYING_LINE).forEach { world.plugins.setObjApproachDistance(it, 4) }

// ================================================= Varrock (level 30) =================================================

rooftop(Loc.VARROCK_ROUGH_WALL, "Climb", Course.VARROCK, 1) { player ->
    player.faceTile(Tile(3220, 3414))
    player.animate(ANIM_CLIMB_WALL)
    wait(2)
    player.moveTo(Tile(3219, 3414, 3))
    player.animate(-1)
    true
}

// Three hops along the washing: 3212, 3210, 3208 (Kronos / Near Reality). Fails until about 20 levels over the course; 3-8 damage.
rooftop(Loc.VARROCK_CLOTHES_LINE, "Cross", Course.VARROCK, 2) { player ->
    walkToTile(player, Tile(3214, 3414, 3))
    val success = agilitySuccessUntil(player, 50)
    for (x in listOf(3212, 3210, 3208)) {
        player.playSound(SOUND_JUMP, delay = 15)
        darkanForceMove(player, Tile(x, 3414, 3), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.WEST)
        wait(1)
        if (!success) {
            player.filterableMessage("You slip and fall to the street below.")
            roofFall(player, Course.VARROCK, Tile(3211, 3414), RooftopCourses.clothesLineDamage())
            return@rooftop false
        }
    }
    true
}

rooftop(Loc.VARROCK_GAP_RUINS, "Leap", Course.VARROCK, 3) { player ->
    walkToTile(player, Tile(3201, 3416, 3))
    roofLeap(player, Tile(3197, 3416, 1))
    true
}

// Near Reality BalanceWall: a run up, a jump to the wall, hand over hand along it, round the beam end and a jump up to the roof.
rooftop(Loc.VARROCK_WALL, "Balance", Course.VARROCK, 4) { player ->
    walkToTile(player, Tile(3194, 3416, 1))
    val success = agilitySuccessUntil(player, 50)
    darkanForceMove(player, Tile(3193, 3416, 1), startCycles = 0, speedCycles = 30, anim = ANIM_RUN_UP, direction = Direction.WEST)
    darkanForceMove(player, Tile(3190, 3414, 1), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.WEST)
    for (z in 3413 downTo 3410) {
        player.animate(1122)
        wait(1)
        darkanForceMove(player, Tile(3190, z, 1), startCycles = 10, speedCycles = 20, direction = Direction.WEST)
        if (!success && z == 3411) {
            player.filterableMessage("You lose your grip and fall to the street below.")
            roofFall(player, Course.VARROCK, Tile(3190, 3411), RooftopCourses.varrockWallDamage())
            return@rooftop false
        }
    }
    darkanForceMove(player, Tile(3190, 3409, 1), startCycles = 15, speedCycles = 35, anim = 1124, direction = Direction.WEST)
    player.animate(753)
    walkOverTile(player, Tile(3190, 3407, 1), LEDGE_RIGHT)
    player.resetRenderAnimation()
    player.faceTile(Tile(3192, 3406))
    player.animate(ANIM_JUMP)
    wait(1)
    player.moveTo(Tile(3192, 3406, 3))
    wait(1)
    true
}

rooftop(Loc.VARROCK_GAP_ROOF, "Leap", Course.VARROCK, 5) { player ->
    val x = laneX(player, 3193, 3198)
    walkToTile(player, Tile(x, 3402, 3))
    jumpAndClamber(player, Tile(x, 3399, 3), Tile(x, 3398, 3))
    true
}

// Kronos 14834: a run up and a dive to the balcony rail, a swing over it and a clamber to 3218.
rooftop(Loc.VARROCK_GAP_BALCONY, "Leap", Course.VARROCK, 6) { player ->
    walkToTile(player, Tile(3208, 3399, 3))
    player.playSound(SOUND_JUMP, delay = 15)
    darkanForceMove(player, Tile(3215, 3399, 3), startCycles = 20, speedCycles = 50, anim = 4789, direction = Direction.EAST)
    wait(1)
    player.playSound(SOUND_LAND)
    darkanForceMove(player, Tile(3217, 3399, 3), startCycles = 5, speedCycles = 10, anim = 2583, direction = Direction.EAST)
    darkanForceMove(player, Tile(3218, 3399, 3), startCycles = 18, speedCycles = 27, anim = ANIM_CLAMBER, direction = Direction.EAST)
    wait(1)
    player.animate(-1)
    true
}

rooftop(Loc.VARROCK_GAP_BUILDING, "Leap", Course.VARROCK, 7) { player ->
    walkToTile(player, Tile(3232, 3402, 3))
    roofLeap(player, Tile(3236, 3403, 3))
    true
}

rooftop(Loc.VARROCK_LEDGE, "Hurdle", Course.VARROCK, 8) { player ->
    val x = laneX(player, 3236, 3240)
    walkToTile(player, Tile(x, 3408, 3))
    player.playSound(SOUND_HOP)
    darkanForceMove(player, Tile(x, 3410, 3), startCycles = 15, speedCycles = 35, anim = ANIM_HOP, direction = Direction.NORTH)
    wait(1)
    true
}

rooftop(Loc.VARROCK_EDGE, "Jump-off", Course.VARROCK, 9) { player ->
    val x = laneX(player, 3236, 3240)
    walkToTile(player, Tile(x, 3415, 3))
    darkanForceMove(player, Tile(x, 3416, 3), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    roofLeap(player, Tile(3236, 3417))
    true
}

// ================================================= Seers' Village (level 60) =================================================

rooftop(Loc.SEERS_WALL, "Climb-up", Course.SEERS, 1) { player ->
    player.faceTile(Tile(2729, 3490))
    player.animate(737)
    wait(2)
    player.moveTo(Tile(2729, 3488, 1))
    player.animate(1118)
    wait(2)
    player.moveTo(Tile(2729, 3491, 3))
    player.animate(-1)
    true
}

rooftop(Loc.SEERS_GAP_BANK, "Jump", Course.SEERS, 2) { player ->
    walkToTile(player, Tile(2721, 3494, 3))
    val success = agilitySuccessUntil(player, 79)
    roofLeap(player, Tile(2719, 3495, 2))
    if (!success) {
        player.filterableMessage("You miss the next roof and fall to the street below.")
        roofFall(player, Course.SEERS, Tile(2715, 3494), RooftopCourses.clothesLineDamage())
        return@rooftop false
    }
    roofLeap(player, Tile(2713, 3494, 2))
    true
}

rooftop(Loc.SEERS_TIGHTROPE, "Cross", Course.SEERS, 3) { player ->
    walkToTile(player, Tile(2710, 3490, 2))
    val success = agilitySuccessUntil(player, 79)
    player.playSound(SOUND_ROPE, loops = 6)
    walkOverTile(player, Tile(2710, if (success) 3480 else 3485, 2), Render.ROPE_BALANCE)
    if (!success) {
        player.filterableMessage("You lose your balance and fall to the street below.")
        roofFall(player, Course.SEERS, Tile(2710, 3485), RooftopCourses.clothesLineDamage())
        return@rooftop false
    }
    player.resetRenderAnimation()
    true
}

rooftop(Loc.SEERS_GAP_ROPE_HOUSE, "Jump", Course.SEERS, 4) { player ->
    val x = laneX(player, 2710, 2714)
    walkToTile(player, Tile(x, 3477, 2))
    jumpAndClamber(player, Tile(x, 3474, 3), Tile(x, 3472, 3))
    true
}

rooftop(Loc.SEERS_GAP_CHURCH, "Jump", Course.SEERS, 5) { player ->
    walkToTile(player, Tile(laneX(player, 2700, 2703), 3470, 3))
    roofLeap(player, Tile(2702, 3465, 2))
    true
}

rooftop(Loc.SEERS_EDGE, "Jump", Course.SEERS, 6) { player ->
    walkToTile(player, Tile(2702, player.tile.z.coerceIn(3461, 3465), 2))
    roofLeap(player, Tile(2704, 3464))
    true
}

// ================================================= Pollnivneach (level 70) =================================================

rooftop(Loc.POLL_BASKET, "Climb-on", Course.POLLNIVNEACH, 1) { player ->
    darkanForceMove(player, Tile(3351, 2962), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    player.playSound(SOUND_LAND)
    player.animate(ANIM_CLAMBER)
    player.moveTo(Tile(3351, 2964, 1))
    wait(1)
    player.animate(-1)
    true
}

// "Also known as a trampoline for ninjas": down on the canvas and up again to the kebab shop. Fails until 85, floor(hp / 17 + 2) damage.
rooftop(Loc.POLL_MARKET_STALL, "Jump-on", Course.POLLNIVNEACH, 2) { player ->
    val x = laneX(player, 3349, 3350)
    walkToTile(player, Tile(x, 2968, 1))
    val success = agilitySuccess(player, 60, 300) // OSRS Wiki "Market stall (Pollnivneach Rooftop Course)": 60 to 300 out of 256
    player.playSound(SOUND_JUMP, delay = 15)
    darkanForceMove(player, Tile(3350, 2971, 1), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    if (!success) {
        player.filterableMessage("You slip off the market stall.")
        roofFall(player, Course.POLLNIVNEACH, Tile(3352, 2970), RooftopCourses.marketStallDamage(player.getCurrentLifepoints()))
        return@rooftop false
    }
    darkanForceMove(player, Tile(3352, 2973, 1), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.EAST)
    wait(1)
    true
}

rooftop(Loc.POLL_BANNER, "Grab", Course.POLLNIVNEACH, 3) { player ->
    walkToTile(player, Tile(3355, 2976, 1))
    player.faceTile(Tile(3360, 2977))
    darkanForceMove(player, Tile(3360, 2977, 1), startCycles = 30, speedCycles = 90, anim = 751, direction = Direction.EAST)
    wait(1)
    true
}

rooftop(Loc.POLL_GAP, "Leap", Course.POLLNIVNEACH, 4) { player ->
    walkToTile(player, Tile(3362, 2977, 1))
    player.animate(ANIM_RUN_UP)
    wait(1)
    player.playSound(SOUND_HOP)
    darkanForceMove(player, Tile(3366, 2976, 1), startCycles = 8, speedCycles = 50, anim = ANIM_HOP, direction = Direction.EAST)
    wait(1)
    true
}

rooftop(Loc.POLL_TREE, "Jump-to", Course.POLLNIVNEACH, 5) { player ->
    walkToTile(player, Tile(3367, 2976, 1))
    player.playSound(SOUND_JUMP, delay = 15)
    darkanForceMove(player, Tile(3368, 2979, 1), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    darkanForceMove(player, Tile(3368, 2982, 1), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    true
}

rooftop(Loc.POLL_ROUGH_WALL, "Climb", Course.POLLNIVNEACH, 6) { player ->
    player.faceTile(Tile(3365, 2983))
    player.animate(ANIM_CLIMB_WALL)
    wait(2)
    player.moveTo(Tile(3365, 2983, 2))
    player.animate(-1)
    true
}

rooftop(Loc.POLL_MONKEYBARS, "Cross", Course.POLLNIVNEACH, 7) { player ->
    darkanCrossMonkeyBars(player, Tile(3358, 2984, 2), Tile(3358, 2991, 2), 0.0)
    true
}

rooftop(Loc.POLL_TREE_TOP, "Jump-on", Course.POLLNIVNEACH, 8) { player ->
    walkToTile(player, Tile(3360, 2995, 2))
    player.playSound(SOUND_JUMP, delay = 15)
    darkanForceMove(player, Tile(3360, 2997, 2), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    darkanForceMove(player, Tile(3359, 3000, 2), startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.NORTH)
    wait(1)
    true
}

rooftop(Loc.POLL_DRYING_LINE, "Jump-to", Course.POLLNIVNEACH, 9) { player ->
    walkToTile(player, Tile(3362, 3002, 2))
    roofLeap(player, Tile(3363, 2998))
    true
}

// ================================================= Rellekka (level 80) =================================================

rooftop(Loc.RELLEKKA_ROUGH_WALL, "Climb", Course.RELLEKKA, 1) { player ->
    player.faceTile(Tile(2625, 3676))
    player.animate(ANIM_CLIMB_WALL)
    wait(2)
    player.moveTo(Tile(2626, 3676, 3))
    player.animate(-1)
    true
}

/** Kronos 14947 / 14991: a run up on the spot, then a long hop of four tiles over the gap. */
suspend fun QueueTask.runAndHop(player: Player, to: Tile, direction: Direction) {
    player.faceTile(to)
    player.animate(ANIM_RUN_UP)
    wait(1)
    player.playSound(SOUND_HOP)
    darkanForceMove(player, to, startCycles = 8, speedCycles = 50, anim = ANIM_HOP, direction = direction)
    wait(1)
}

rooftop(Loc.RELLEKKA_GAP, "Leap", Course.RELLEKKA, 2) { player ->
    walkToTile(player, Tile(2622, 3672, 3))
    runAndHop(player, Tile(2622, 3668, 3), Direction.SOUTH)
    true
}

rooftop(Loc.RELLEKKA_TIGHTROPE, "Cross", Course.RELLEKKA, 3) { player ->
    walkToTile(player, Tile(2622, 3658, 3))
    val success = agilitySuccessUntil(player, 85)
    player.playSound(SOUND_ROPE, loops = 3)
    walkOverTile(player, if (success) Tile(2626, 3654, 3) else Tile(2624, 3656, 3), Render.ROPE_BALANCE)
    if (!success) {
        player.filterableMessage("You lose your balance and fall to the street below.")
        roofFall(player, Course.RELLEKKA, Tile(2624, 3656), RooftopCourses.tightropeDamage(player.getCurrentLifepoints()))
        return@rooftop false
    }
    walkOverTile(player, Tile(2627, 3654, 3), Render.ROPE_BALANCE) // Kronos: the last step, onto the roof itself
    player.resetRenderAnimation()
    true
}

// Kronos 14990: a jump to the sloping roof, sideways along it to 2635,3658 and over the rope to the next house.
rooftop(Loc.RELLEKKA_GAP_SLOPE, "Leap", Course.RELLEKKA, 4) { player ->
    walkToTile(player, Tile(2629, 3655, 3))
    darkanForceMove(player, Tile(2629, 3658, 3), startCycles = 25, speedCycles = 30, anim = ANIM_JUMP, direction = Direction.NORTH)
    player.animate(752)
    walkOverTile(player, Tile(2635, 3658, 3), LEDGE_LEFT)
    player.playSound(SOUND_ROPE, loops = 3)
    walkOverTile(player, Tile(2639, 3654, 3), Render.ROPE_BALANCE)
    walkOverTile(player, Tile(2639, 3653, 3), Render.ROPE_BALANCE)
    player.resetRenderAnimation()
    true
}

rooftop(Loc.RELLEKKA_GAP_HUT, "Hurdle", Course.RELLEKKA, 5) { player ->
    walkToTile(player, Tile(2643, 3653, 3))
    runAndHop(player, Tile(2643, 3657, 3), Direction.NORTH)
    true
}

rooftop(Loc.RELLEKKA_LONG_TIGHTROPE, "Cross", Course.RELLEKKA, 6) { player ->
    walkToTile(player, Tile(2647, 3662, 3))
    player.playSound(SOUND_ROPE, loops = 6)
    walkOverTile(player, Tile(2647, 3663, 3), Render.ROPE_BALANCE)
    walkOverTile(player, Tile(2654, 3670, 3), Render.ROPE_BALANCE)
    walkOverTile(player, Tile(2655, 3670, 3), Render.ROPE_BALANCE)
    player.resetRenderAnimation()
    true
}

rooftop(Loc.RELLEKKA_FISH, "Jump-in", Course.RELLEKKA, 7) { player ->
    walkToTile(player, Tile(2655, 3676, 3))
    roofLeap(player, Tile(2653, 3676))
    // Out of the pile of fish onto the street.
    walkOverTile(player, Tile(2652, 3676), Render.NONE)
    true
}
