package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.message.impl.LocAddChangeMessage
import gg.rsmod.game.message.impl.LocDelMessage
import gg.rsmod.game.message.impl.UpdateZonePartialFollowsMessage
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Progress
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.agilitySuccess
import gg.rsmod.plugins.content.skills.agility.darkanCrossLedge
import gg.rsmod.plugins.content.skills.agility.darkanForceMove
import gg.rsmod.plugins.content.skills.agility.darkanRopeSwing
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.agility.walkToTile
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.abs

/**
 * The obstacles of the Underground Pass, after Darkan's underground_pass/objects (Entrance, FirstCavern, FloorGrid). Every tile is
 * Darkan's and stands on the same spot in our map; Darkan's damage is in life points (x10), ours in hitpoints.
 */
object UndergroundPassCaves {
    val SURFACE = Tile(2438, 3315, 0)
    internal val ENTRANCE = Tile(2496, 9714, 0)
    internal val SWAMP_FALL = Tile(2478, 9629, 0)

    internal val BRIDGE = Tile(2443, 9716, 0)
    internal val BRIDGE_WEST = Tile(2442, 9716, 0)
    internal val BRIDGE_EAST = Tile(2447, 9716, 0)
    internal val ROPE_SHOT = Tile(2447, 9720, 0)

    internal val PEG_WEST = Tile(2461, 9699, 0)
    internal val PEG_EAST = Tile(2467, 9699, 0)
    private const val ROPE_1 = 32768
    private const val ROPE_2 = 32769
    private const val ROPE_3 = 32770

    internal val GRID_FALL = Tile(2314, 9657, 0)
    internal val GRID_RETURN = Tile(2477, 9678, 0)
    internal val GRID_EXIT = Tile(2464, 9676, 0)
    private val PORTCULLISES = listOf(9674, 9676, 9678, 9680).map { Tile(2465, it, 0) }
    private const val GRID_SIZE = 5
    private const val GRID_IDLE_CYCLES = 33

    val LEDGE_NORTH = Tile(2373, 9644, 0)
    val LEDGE_SOUTH = Tile(2374, 9638, 0)

    /** The floor markings, each two tiles high (z and z + 1). */
    val WALL_TRAPS = listOf(Tile(2430, 9675), Tile(2432, 9675), Tile(2435, 9675), Tile(2440, 9677), Tile(2443, 9677))

    val GRID_AREA = SimplePolygonArea(arrayOf(Tile(2466, 9672), Tile(2478, 9683)))
    val TRAP_AREA = SimplePolygonArea(arrayOf(Tile(2427, 9673), Tile(2446, 9680)))

    /** Deep swamp without a loc of its own: nobody walks around the "Cross" spots (Darkan SWAMP_BARRIER_TILES). */
    val SWAMP_BARRIER = tiles(2466..2473, 9710..9717) + tiles(2433..2440, 9687..9692)

    private val SHORTCUT_BUBBLES =
        setOf(Tile(2391, 9620), Tile(2392, 9618), Tile(2394, 9619), Tile(2397, 9618), Tile(2399, 9620), Tile(2401, 9619))

    val ARROWS =
        listOf(
            Triple(Items.BRONZE_ARROW, Items.BRONZE_FIRE_ARROWS, Items.BRONZE_FIRE_ARROWS_942),
            Triple(Items.IRON_ARROW, Items.IRON_FIRE_ARROWS, Items.IRON_FIRE_ARROWS_2533),
            Triple(Items.STEEL_ARROW, Items.STEEL_FIRE_ARROWS, Items.STEEL_FIRE_ARROWS_2535),
            Triple(Items.MITHRIL_ARROW, Items.MITHRIL_FIRE_ARROWS, Items.MITHRIL_FIRE_ARROWS_2537),
            Triple(Items.ADAMANT_ARROW, Items.ADAMANT_FIRE_ARROWS, Items.ADAMANT_FIRE_ARROWS_2539),
            Triple(Items.RUNE_ARROW, Items.RUNE_FIRE_ARROWS, Items.RUNE_FIRE_ARROWS_2541),
            Triple(Items.DRAGON_ARROW, Items.DRAGON_FIRE_ARROWS, Items.DRAGON_FIRE_ARROWS_11222),
            Triple(Items.AMETHYST_ARROW, Items.AMETHYST_FIRE_ARROW, Items.AMETHYST_FIRE_ARROW_LIT),
        )

    val watchTimer = TimerKey()
    private val lastTileKey = AttributeKey<Int>()
    private val idleSinceKey = AttributeKey<Int>()
    private val disarmedKey = AttributeKey<Int>()
    private val gridPathKey = AttributeKey<Int>(persistenceKey = "underground_pass_grid")

    private fun tiles(xs: IntRange, zs: IntRange) = xs.flatMap { x -> zs.map { z -> Tile(x, z) } }

    fun forget(player: Player) {
        listOf(lastTileKey, idleSinceKey, disarmedKey, gridPathKey).forEach { player.attr.remove(it) }
    }

    internal fun success(player: Player, skill: Int, low: Int, high: Int): Boolean {
        val level = player.skills.getCurrentLevel(skill).coerceIn(1, 99)
        return (low * (99 - level) + high * (level - 1)) / 98 > ThreadLocalRandom.current().nextInt(256)
    }

    internal fun Player.hurt(damage: Int) {
        hit(damage)
        forceChat("Ouch!")
    }

    /** Shows (or with [id] -1 hides) a loc for this player only; the world keeps its own. */
    internal fun show(player: Player, id: Int, tile: Tile, rotation: Int, type: Int = 10) {
        val local = player.lastKnownRegionBase?.toLocal(tile) ?: return
        val zone = UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, tile.height)
        val hash = (tile.chunkOffsetX shl 4) or tile.chunkOffsetZ
        val settings = (type shl 2) or rotation
        player.write(zone, LocDelMessage(settings, hash))
        if (id != -1) player.write(zone, LocAddChangeMessage(id, settings, hash))
    }

    // ---- the entrance and the first bridge ----------------------------------------------------------------------------------

    fun enter(player: Player) {
        if (!UndergroundPass.reached(player, Progress.KOFTIK)) {
            player.message("You should speak to King Lathas before entering this dangerous cave.")
            return
        }
        UndergroundPass.advance(player, Progress.BRIDGE)
        player.moveTo(ENTRANCE) // NOT-QUEST-TRAVEL: an obstacle inside the pass
    }

    fun wrapArrow(player: Player, arrow: Int, unlit: Int) {
        if (!player.inventory.contains(arrow) || !player.inventory.remove(Items.DAMP_CLOTH).hasSucceeded()) return
        player.inventory.remove(arrow)
        FoundationRewards.grant(player, unlit, 1)
        player.message("You wrap the damp cloth around the arrow head.")
    }

    fun lightArrow(player: Player, unlit: Int, lit: Int) {
        if (!player.inventory.remove(unlit).hasSucceeded()) return
        FoundationRewards.grant(player, lit, 1)
        player.message("You light the cloth wrapped around the arrow head.")
    }

    suspend fun QueueTask.shootGuideRope() {
        if (player.tile.x < BRIDGE_EAST.x || !player.tile.isWithinRadius(ROPE_SHOT, 3)) {
            player.message("You can't get a clear shot at the guide rope from here.")
            return
        }
        // The rope is burnt after the first time: the bridge only has to come down again.
        if (!UndergroundPass.reached(player, Progress.ORBS)) {
            val arrow = player.getEquipment(EquipmentType.AMMO)?.id
            if (arrow == null || ARROWS.none { it.third == arrow }) {
                player.message("You need to equip a lit fire arrow to burn the guide rope.")
                return
            }
            val bow = player.getEquipment(EquipmentType.WEAPON)?.getName(player.world.definitions).orEmpty().lowercase()
            if ("bow" !in bow || "crossbow" in bow) {
                player.message("You need to equip a bow to fire the arrow.")
                return
            }
            if (!player.equipment.remove(arrow, 1).hasSucceeded()) return
            player.faceTile(Tile(2443, 9718))
            player.animate(426)
            wait(2)
            if (!success(player, Skills.RANGED, 120, 300)) {
                player.message("Your arrow misses the guide rope and disappears into the chasm.")
                return
            }
            player.message("Your arrow hits the guide rope. The rope burns through and the bridge falls into place.")
            UndergroundPass.advance(player, Progress.ORBS)
        }
        crossBridge(BRIDGE_EAST, BRIDGE_WEST)
    }

    suspend fun QueueTask.pullBridgeLever() {
        player.message("The lever lowers the bridge across the chasm.")
        crossBridge(BRIDGE_WEST, BRIDGE_EAST)
    }

    private suspend fun QueueTask.crossBridge(from: Tile, to: Tile) {
        walkToTile(player, from)
        show(player, Objs.BRIDGE_3240, BRIDGE, 3)
        player.message("You rush across the bridge.")
        walkOverTile(player, to, Render.ROPE_BALANCE)
        player.resetRenderAnimation()
        show(player, Objs.BRIDGE, BRIDGE, 3)
    }

    fun searchFoodCrate(player: Player) {
        player.animate(832)
        if (!UndergroundPass.reached(player, Progress.KOFTIK) || UndergroundPass.has(player, Flag.CRATE_FOOD)) {
            player.message("You search the crate but find nothing.")
            return
        }
        UndergroundPass.mark(player, Flag.CRATE_FOOD)
        FoundationRewards.grant(player, Items.SALMON, 2)
        FoundationRewards.grant(player, Items.MEAT_PIE, 2)
        player.message("You search the crate and find two salmon and two meat pies.")
    }

    // ---- swamps, rocks and ropes --------------------------------------------------------------------------------------------

    suspend fun QueueTask.crossSwamp(swamp: GameObject) {
        if (swamp.tile in SHORTCUT_BUBBLES) {
            player.message("A bubble bursts beneath you and the swamp drags you back!")
            player.forceChat("Gulp!")
            wait(2)
            player.moveTo(2380, 9619, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
            return
        }
        player.message("You try to cross the swamp...")
        wait(2)
        player.message("The swamp clings to your legs and drags you below.")
        player.forceChat("Gulp!")
        wait(2)
        player.message("You tumble deep into the crevasse.")
        player.moveTo(SWAMP_FALL) // NOT-QUEST-TRAVEL: an obstacle inside the pass
        player.hurt(14)
    }

    fun climbOutOfSwamp(player: Player) {
        player.message("You climb the pile of rocks and surface beside the swamp.")
        player.moveTo(2490, 9714, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
    }

    /** Onto the far side of [obj], seen from where the player stands. */
    private fun oppositeSide(player: Player, obj: Tile): Direction {
        val dx = player.tile.x - obj.x
        val dz = player.tile.z - obj.z
        return if (abs(dx) >= abs(dz)) (if (dx > 0) Direction.WEST else Direction.EAST) else (if (dz > 0) Direction.SOUTH else Direction.NORTH)
    }

    private fun Tile.towards(direction: Direction, steps: Int) = transform(direction.getDeltaX() * steps, direction.getDeltaZ() * steps)

    suspend fun QueueTask.climbRockslide(rocks: GameObject) {
        val landing = rocks.tile.towards(oppositeSide(player, rocks.tile), 1)
        player.faceTile(rocks.tile)
        player.message("You climb onto the rock...")
        if (!agilitySuccess(player, 160, 300)) {
            player.animate(839)
            wait(1)
            player.hit(3)
            player.message("...but you slip back down.")
            return
        }
        darkanForceMove(player, landing, startCycles = 10, speedCycles = 60, anim = 839)
        player.message("...and step down the other side.")
    }

    suspend fun QueueTask.swingOnRope(rope: GameObject) {
        val west = player.tile.x <= rope.tile.x
        darkanRopeSwing(player, rope, Tile(if (west) 2460 else 2467, rope.tile.z), Tile(if (west) 2467 else 2460, rope.tile.z), 0.0)
    }

    suspend fun QueueTask.balanceOnRope(spike: GameObject) {
        val west = spike.id == Objs.OLD_SPIKE
        if (west && player.tile.x > spike.tile.x || !west && player.tile.x < spike.tile.x) {
            player.message("You can't reach the old spike from this side.")
            return
        }
        walkToTile(player, if (west) PEG_WEST else PEG_EAST)
        if (!player.inventory.remove(Items.ROPE).hasSucceeded()) return
        player.faceTile(spike.tile)
        player.animate(775)
        player.message("You throw the rope around the opposite peg...")
        wait(1)
        show(player, ROPE_1, Tile(2463, 9699), 0)
        show(player, ROPE_2, Tile(2464, 9699), 0)
        show(player, ROPE_3, Tile(2465, 9699), 2)
        val safe = agilitySuccess(player, 100, 300)
        walkOverTile(player, if (!safe) Tile(2464, 9699) else if (west) PEG_EAST else PEG_WEST, Render.ROPE_BALANCE)
        player.resetRenderAnimation()
        show(player, Objs.ROPE_32771, Tile(2463, 9699), 0)
        show(player, -1, Tile(2464, 9699), 0)
        show(player, Objs.ROPE_32772, Tile(2465, 9699), 2)
        if (safe) {
            player.addXp(Skills.AGILITY, 25.0)
            player.message("You balance across, and the rope falls into the darkness below.")
        } else {
            player.message("You try to balance but fall into the darkness.")
            player.moveTo(SWAMP_FALL) // NOT-QUEST-TRAVEL: an obstacle inside the pass
            player.hurt(14)
        }
    }

    suspend fun QueueTask.squeezeThroughPipe(pipe: GameObject) {
        when {
            pipe.id == Objs.OBSTACLE_PIPE_3235 -> {
                walkToTile(player, Tile(pipe.tile.x, 9688))
                player.message("You squeeze through the pipe.")
                darkanForceMove(player, Tile(pipe.tile.x, 9694), startCycles = 10, speedCycles = 90, anim = 749)
            }
            pipe.id == Objs.OBSTACLE_PIPE_3237 && pipe.tile.x == 2418 -> {
                player.message("You squeeze through the pipe.")
                player.faceTile(Tile(2412, 9605))
                player.animate(749)
                wait(2)
                player.moveTo(2412, 9605, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
                player.animate(-1)
            }
            else -> player.message("You can't squeeze through the pipe from this side.")
        }
    }

    // ---- the floor grid -----------------------------------------------------------------------------------------------------

    fun startWatch(player: Player) {
        player.attr[lastTileKey] = player.tile.as30BitInteger
        player.attr[idleSinceKey] = player.world.currentCycle
        player.timers[watchTimer] = 1
    }

    /** Every cycle in the grid or between the floor markings; the watch ends itself outside both. */
    fun watch(player: Player) {
        val inGrid = GRID_AREA.containsTile(player.tile)
        val inTraps = TRAP_AREA.containsTile(player.tile)
        val byRocks = UndergroundPassOrbs.ROCK_AREAS.any { it.containsTile(player.tile) }
        if (player.tile.height != 0 || !inGrid && !inTraps && !byRocks) return
        player.timers[watchTimer] = 1
        val here = player.tile.as30BitInteger
        val before = player.attr[lastTileKey]?.let { Tile.from30BitHash(it) } ?: player.tile
        player.attr[lastTileKey] = here
        if (!before.sameAs(player.tile)) player.attr[idleSinceKey] = player.world.currentCycle
        // Pulling the lever, balancing, a forced walk: that crossing decides for itself.
        if (player.isLocked()) return
        if (inTraps) springTraps(player, before)
        if (byRocks) UndergroundPassOrbs.springRocks(player, before)
        if (inGrid && player.tile.x in 2467..2476 && player.tile.z in 9673..9682) {
            val idle = player.world.currentCycle - (player.attr[idleSinceKey] ?: player.world.currentCycle)
            if (idle >= GRID_IDLE_CYCLES) player.message("You linger on the floor tile for too long.")
            if (idle >= GRID_IDLE_CYCLES || !isSafe(gridPath(player), player.tile)) fallThroughGrid(player)
        }
    }

    private fun gridPath(player: Player): Int =
        player.attr[gridPathKey] ?: newGridPath().also { player.attr[gridPathKey] = it }

    /** The safe row (0..4) of each column, three bits per column; the next column is at most one row away. */
    fun newGridPath(): Int {
        var row = ThreadLocalRandom.current().nextInt(GRID_SIZE)
        var path = row
        for (column in 1 until GRID_SIZE) {
            row = (row - 1..row + 1).filter { it in 0 until GRID_SIZE }.random()
            path = path or (row shl (column * 3))
        }
        return path
    }

    /** Where the path changes row, the corner tile in the column before it is safe too, so it can be walked without a diagonal. */
    fun isSafe(path: Int, tile: Tile): Boolean {
        val column = (tile.x - 2467) / 2
        val row = (tile.z - 9673) / 2
        fun safeRow(c: Int) = path shr (c * 3) and 7
        return row == safeRow(column) || column + 1 < GRID_SIZE && row == safeRow(column + 1)
    }

    private fun fallThroughGrid(player: Player) {
        player.stopMovement()
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("It's a trap! You fall through the floor and onto some spikes.")
            wait(1)
            player.moveTo(GRID_FALL) // NOT-QUEST-TRAVEL: an obstacle inside the pass
            player.hurt(15)
        }
    }

    fun climbOutOfPit(player: Player, rocks: Tile) {
        if (rocks.isWithinRadius(GRID_FALL, 2)) player.moveTo(GRID_RETURN) else player.message("You can't climb up here.") // NOT-QUEST-TRAVEL: an obstacle inside the pass
    }

    suspend fun QueueTask.pullGridLever() {
        player.message("You pull the lever. The portcullis opens.")
        PORTCULLISES.forEach { show(player, -1, it, 3) }
        wait(1)
        walkOverTile(player, Tile(2466, 9676), Render.NONE)
        walkOverTile(player, GRID_EXIT, Render.NONE)
        PORTCULLISES.forEach { show(player, Objs.PORTCULLIS, it, 3) }
        player.message("The portcullis closes behind you.")
    }

    // ---- the floor markings -------------------------------------------------------------------------------------------------

    /** A running player can jump over the one-tile strip in a cycle, so passing it counts as well as standing on it. */
    fun crosses(trap: Tile, from: Tile, to: Tile): Boolean {
        if (to.z !in trap.z - 1..trap.z + 2 || abs(from.x - to.x) > 2 || from.x == trap.x) return false
        return to.x == trap.x || (from.x < trap.x) != (to.x < trap.x)
    }

    private fun springTraps(player: Player, before: Tile) {
        WALL_TRAPS.forEachIndexed { index, trap ->
            if (!crosses(trap, before, player.tile)) return@forEachIndexed
            val disarmed = player.attr[disarmedKey] ?: 0
            if (disarmed and (1 shl index) != 0) {
                player.attr[disarmedKey] = disarmed and (1 shl index).inv()
                player.message("You pass the disarmed floor trap safely.")
            } else {
                spring(player)
            }
        }
    }

    private fun spring(player: Player) {
        player.message("The floor trap springs as you pass!")
        player.hurt((player.getCurrentLifepoints() * 0.2).toInt().coerceAtLeast(1))
    }

    fun disarm(player: Player, markings: Tile) {
        val index = WALL_TRAPS.indexOfFirst { it.x == markings.x && it.z == markings.z }
        if (index == -1) {
            player.message("You find nothing useful.")
            return
        }
        player.animate(832)
        if (success(player, Skills.THIEVING, 160, 300)) {
            player.attr[disarmedKey] = (player.attr[disarmedKey] ?: 0) or (1 shl index)
            player.message("You disarm the floor trap.")
        } else {
            player.message("You try to disarm the floor trap and fail!")
            spring(player)
        }
    }

    // ---- the cells, the ledge and the stone bridges --------------------------------------------------------------------------

    fun digThroughMud(player: Player) {
        player.animate(830)
        player.message("You dig through the mud and crawl into a tunnel.")
        player.moveTo(2392, 9646, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
    }

    suspend fun QueueTask.pickCage(cage: GameObject) {
        val level = if (cage.id == Objs.CAGE_3268) 50 else 1
        if (player.skills.getCurrentLevel(Skills.THIEVING) < level) {
            player.message("You need a Thieving level of at least $level to pick this lock.")
            return
        }
        player.faceTile(cage.tile)
        player.animate(832)
        wait(1)
        if (!success(player, Skills.THIEVING, 128, 256)) {
            player.message("You fail to pick the lock.")
            return
        }
        player.addXp(Skills.THIEVING, 3.0)
        player.message("You pick the lock and go through the cage door.")
        DoorCrossing.enter(this, player, cage, openedId = cage.id)
    }

    suspend fun QueueTask.crossLedge() {
        if (player.tile.z < 9640) {
            player.message("You can't cross the ledge from this side.")
            return
        }
        // The ledge tiles themselves are closed ground: step onto it from the cave floor next to its north end.
        val start = Tile(2374, 9644, player.tile.height)
        walkToTile(player, LEDGE_NORTH)
        walkOverTile(player, start, 156)
        if (agilitySuccess(player, 200, 260)) {
            darkanCrossLedge(player, start, LEDGE_SOUTH, 0.0, left = true)
            return
        }
        val slip = Tile(2374, 9641, player.tile.height)
        darkanCrossLedge(player, start, slip, 0.0, left = true)
        player.message("You lose your footing and fall from the ledge.")
        darkanForceMove(player, slip.transform(-1, 0), startCycles = 0, speedCycles = 30, anim = 741)
        player.hurt(5)
    }

    suspend fun QueueTask.crossStoneBridge(bridge: GameObject) {
        val middle = Tile(bridge.tile.x, bridge.tile.z, player.tile.height)
        val direction = oppositeSide(player, middle)
        walkToTile(player, middle.towards(direction, -1))
        if (agilitySuccess(player, 100, 300)) {
            player.message("You carefully cross the stone bridge.")
            walkOverTile(player, middle.towards(direction, 2), Render.ROPE_BALANCE)
            player.resetRenderAnimation()
            return
        }
        player.message("You lose your footing on the stone bridge!")
        darkanForceMove(player, middle, startCycles = 10, speedCycles = 30, anim = 741)
        player.hurt(14)
        wait(1)
        player.moveTo(2418, 9637, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
    }

    fun useTunnel(player: Player, tunnel: Tile) {
        // NOT-QUEST-TRAVEL: a tunnel inside the pass
        player.moveTo(
            when {
                tunnel.z != 9665 -> Tile(2370, 9666)
                UndergroundPass.has(player, Flag.UNICORN_DEAD) || UndergroundPass.reached(player, Progress.PALADINS) -> Tile(2376, 9610)
                else -> Tile(2401, 9610)
            },
        )
    }

    /** The broken bridges of the great cavern: [bridge] is three tiles long, along x when its rotation is odd. */
    suspend fun QueueTask.crossBrokenBridge(bridge: GameObject) {
        val alongX = bridge.rot % 2 == 1
        val ends = if (alongX) bridge.tile.transform(-1, 0) to bridge.tile.transform(3, 0) else bridge.tile.transform(0, -1) to bridge.tile.transform(0, 3)
        val (start, end) = if (player.tile.getDistance(ends.first) <= player.tile.getDistance(ends.second)) ends else ends.second to ends.first
        walkToTile(player, start)
        player.message("You attempt to walk over the remaining bridge...")
        if (agilitySuccess(player, 160, 300)) {
            walkOverTile(player, end, Render.ROPE_BALANCE)
            player.resetRenderAnimation()
            player.message("... you manage to cross safely.")
            return
        }
        player.message("... but you slip and tumble into the darkness.")
        darkanForceMove(player, bridge.tile, startCycles = 10, speedCycles = 30, anim = 741)
        player.moveTo(2333, 9866, 0) // NOT-QUEST-TRAVEL: an obstacle inside the pass
        player.hurt((player.getCurrentLifepoints() * 0.2).toInt() + 5)
    }
}
