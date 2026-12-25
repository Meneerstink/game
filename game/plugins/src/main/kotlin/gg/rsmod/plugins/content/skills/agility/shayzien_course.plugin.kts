package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.content.skills.agility.RooftopCourses.Course

/*
 * KOUREND-RESTEN-2512: the Shayzien Agility Course, basic (level 1, 153.5 xp) and advanced (level 45, crossbow and mithril grapple, 507.5 xp).
 * OSRS Wiki "Shayzien Agility Course" (25-12-2026); moves and tiles: TSPS-241 ShayzienBasic/ShayzienAdvanced.Agility.js. No obstacle can be
 * failed. The ladder, monkey bars and first tightrope count for both laps; what the player does on the platform after them decides the lap.
 */
val GRAPPLE = 9419
val ZIP_GRIP = 1601
val ZIP_SLIDE = 1602

/** An obstacle of the shared start: xp once, both laps go on. */
fun shared(id: Int, option: String, index: Int, cross: suspend QueueTask.(Player) -> Unit) =
    shortcut(id, option) {
        obstacle {
            cross(player)
            if (index == 1) player.attr[Course.SHAYZIEN_ADVANCED.stage] = 1 else player.advanceCourse(Course.SHAYZIEN_ADVANCED.stage, index)
            RooftopCourses.finished(player, Course.SHAYZIEN, index)
        }
    }

fun obstacleOf(course: Course, id: Int, option: String, index: Int, grapple: Boolean = false, cross: suspend QueueTask.(Player) -> Unit) =
    shortcut(id, option) {
        if (!RooftopCourses.mayStart(player, course)) return@shortcut
        if (grapple && !armed(player)) return@shortcut
        obstacle {
            cross(player)
            RooftopCourses.finished(player, course, index)
        }
    }

fun armed(player: Player): Boolean {
    val weapon = player.equipment[EquipmentType.WEAPON.id]?.getDef(world.definitions)?.name.orEmpty()
    if (!weapon.contains("crossbow", ignoreCase = true)) {
        player.message("You need a crossbow equipped to do that.")
        return false
    }
    if (player.equipment[EquipmentType.AMMO.id]?.id != GRAPPLE) {
        player.message("You need a mithril grapple tipped bolt with a rope to do that.")
        return false
    }
    return true
}

/** These ropes and bars are 12 and 13 tiles long, one crossing is at most [MAX_WALK_OVER]: two pieces without a stop. */
suspend fun QueueTask.over(player: Player, to: Tile, render: Int) {
    val from = player.tile
    if (from.getDistance(to) > MAX_WALK_OVER) walkOverTile(player, Tile((from.x + to.x) / 2, to.z, from.height), render)
    walkOverTile(player, to, render)
}

suspend fun QueueTask.rope(player: Player, from: Tile, to: Tile) {
    walkToTile(player, from)
    player.playSound(SOUND_ROPE)
    over(player, to, Render.ROPE_BALANCE)
    player.resetRenderAnimation()
}

suspend fun QueueTask.hop(player: Player, to: Tile) {
    player.faceTile(to)
    player.playSound(SOUND_JUMP, delay = 15)
    darkanForceMove(player, to, startCycles = 15, speedCycles = 35, anim = ANIM_JUMP, direction = Direction.SOUTH)
    wait(1)
}

suspend fun QueueTask.swing(player: Player, from: Tile, to: Tile, direction: Direction) {
    walkToTile(player, from)
    player.faceTile(to)
    player.animate(6070)
    wait(1)
    darkanForceMove(player, to, startCycles = 15, speedCycles = 90, direction = direction)
    player.animate(-1)
}

/** The first option of the loc, whatever this cache calls it. */
fun first(id: Int): String =
    world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, id)?.options?.firstOrNull { !it.isNullOrBlank() && it != "null" } ?: "climb"

// The platforms are open on the obstacle's side: every one starts from the closest tile of the platform.
(70871..70881).forEach { world.plugins.setObjApproachDistance(it, 3) }

shared(70869, first(70869), 1) { player ->
    player.faceTile(Tile(1554, 3632))
    player.animate(ANIM_CLIMB_WALL)
    wait(2)
    player.moveTo(Tile(1554, 3632, 3))
    player.animate(-1)
}
shared(70871, first(70871), 2) { player ->
    walkToTile(player, Tile(1553, 3633, 3))
    player.faceTile(Tile(1541, 3633, 3))
    player.animate(742)
    wait(1)
    over(player, Tile(1541, 3633, 3), Render.MONKEY_BARS)
    player.animate(743)
    player.resetRenderAnimation()
    player.moveTo(Tile(1541, 3633, 2))
}
shared(70872, first(70872), 3) { player -> rope(player, Tile(1537, 3633, 2), Tile(1528, 3633, 2)) }

obstacleOf(Course.SHAYZIEN, 70873, first(70873), 4) { player ->
    walkToTile(player, Tile(1523, 3639, 2))
    player.faceTile(Tile(1523, 3640, 2))
    player.animate(742)
    wait(1)
    player.moveTo(Tile(1523, 3640, 3))
    walkOverTile(player, Tile(1523, 3643, 3), Render.MONKEY_BARS)
    player.animate(743)
    player.resetRenderAnimation()
}
obstacleOf(Course.SHAYZIEN, 70874, first(70874), 5) { player ->
    rope(player, Tile(1524, 3644, 3), Tile(1537, 3644, 3))
    player.moveTo(Tile(1538, 3644, 2))
}
obstacleOf(Course.SHAYZIEN, 70875, first(70875), 6) { player -> rope(player, Tile(1540, 3644, 2), Tile(1552, 3644, 2)) }
obstacleOf(Course.SHAYZIEN, 70876, first(70876), 7) { player ->
    walkToTile(player, Tile(1554, 3642, 2))
    roofLeap(player, Tile(1554, 3639, 0))
}

obstacleOf(Course.SHAYZIEN_ADVANCED, 70877, first(70877), 4, grapple = true) { player ->
    swing(player, Tile(1521, 3637, 2), Tile(1511, 3637, 2), Direction.WEST)
}
obstacleOf(Course.SHAYZIEN_ADVANCED, 70878, first(70878), 5) { player ->
    walkToTile(player, Tile(1510, 3635, 2))
    hop(player, Tile(1510, 3630, 2))
}
obstacleOf(Course.SHAYZIEN_ADVANCED, 70879, first(70879), 6) { player ->
    walkToTile(player, Tile(1510, 3628, 2))
    listOf(3625, 3622, 3620).forEach { hop(player, Tile(1510, it, 2)) }
}
obstacleOf(Course.SHAYZIEN_ADVANCED, 70880, first(70880), 7, grapple = true) { player ->
    swing(player, Tile(1511, 3619, 2), Tile(1521, 3619, 2), Direction.EAST)
}
obstacleOf(Course.SHAYZIEN_ADVANCED, 70881, first(70881), 8) { player ->
    walkToTile(player, Tile(1522, 3620, 2))
    player.faceTile(Tile(1522, 3626))
    player.animate(ZIP_GRIP)
    wait(1)
    player.animate(ZIP_SLIDE)
    wait(3)
    player.animate(-1)
    player.moveTo(Tile(1522, 3626, 0))
}
