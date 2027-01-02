package gg.rsmod.plugins.content.mechanics.doors

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectGroup
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound

/**
 * Where a player crosses a door-like loc to, from where he stands - one shared rule for every "walk through the door" script
 * (generic walkthrough doors, Barrows tunnel doors, pickable doors).
 *
 * Owner priority #1 2026-10-03 (Barrows 00:26 "noclip again": stuck at 3562,9710, no step possible). The old per-script math
 * took the axis from the rotation the wrong way round and always stepped to a neighbour of the door tile: a wall door (shape 0)
 * with rotation 2 sits on the EAST face of its tile, so it is crossed along x between its own tile and the tile east of it - the
 * script walked along z instead, with collision off, into the walled pocket south of the door. The 667 client flags a straight
 * wall by rotation 0 west, 1 north, 2 east, 3 south (`CollisionMap.flagWall`), and the server the same ([Direction.WNES]).
 *
 * - Wall doors (shapes 0-3): the far side is the door's own tile when the player stands on the tile the face looks at, and that
 *   tile when he stands on the door tile. Any other position is not a crossing (null): the caller refuses, it never walks a
 *   collision-free route from somewhere else.
 * - Diagonal wall doors (shape 9) and free-standing doors / gates (shapes 10-11, 1x1): the tile mirrored through the door tile,
 *   from a cardinally adjacent tile; anything else is null.
 */
object DoorCrossing {
    fun faceDirection(rot: Int): Direction = Direction.WNES[rot and 0x3]

    /**
     * The whole bounded crossing: the one collision-free step across [door] from where [player] stands, returning only once he
     * really stands on the far side (true) or when there is no crossing from here / the step did not happen (false, "The door
     * is blocked."). A bare `wait(1)` after the walk is checked once more in the cycle it was created in (the first suspension
     * of a task resumes a cycle early, plan 8B), which judged the step before the movement queue had taken it - the owner's
     * client crossed and still read "The door is blocked." (2026-10-03 01:32, Barrows door 6721).
     */
    suspend fun cross(
        task: gg.rsmod.game.model.queue.QueueTask,
        player: gg.rsmod.game.model.entity.Player,
        door: GameObject,
    ): Boolean {
        val destination = destination(player.tile, door)
        if (destination == null) {
            player.message("The door is blocked.")
            return false
        }
        val route = player.walkTo(task, destination, detectCollision = false)
        var waited = 0
        while (!player.tile.sameAs(destination) && waited < 4) {
            task.wait(1)
            waited++
        }
        if (!route.success || !player.tile.sameAs(destination)) {
            player.stopMovement()
            player.message("The door is blocked.")
            return false
        }
        return true
    }

    /**
     * Void `enterDoor` for every hand-written door / gate script (owner hard rule 2026-10-03 E17, "a player may never noclip";
     * audit-2026-10-03-forcedmove-vs-donors.md: about twenty area scripts walked a collision-free line from wherever the click left
     * the player, some two tiles past the door): walk with collision to the tile in front of the door on the player's side and
     * arrive there, show the door open ([openedId], back after [openTicks]), then the one bounded step through ([cross]).
     * [farSide] (optional) is where the script's own rule says the player must end up; a crossing that does not end there is
     * refused. Returns false (nothing crossed, the player stands where he was) when no crossing is possible.
     */
    suspend fun enter(
        task: gg.rsmod.game.model.queue.QueueTask,
        player: gg.rsmod.game.model.entity.Player,
        door: GameObject,
        openedId: Int = -1,
        openTicks: Int = 2,
        farSide: Tile? = null,
        /** The script's own door-open visual (a hinged double door swinging open), run instead of the [openedId] swap. */
        open: (() -> Unit)? = null,
    ): Boolean {
        val near = nearSide(player.tile, door) ?: run {
            player.message("The door is blocked.")
            return false
        }
        if (!player.tile.sameAs(near)) {
            val route = player.walkTo(task, near)
            if (!route.success || !route.tail.sameAs(near)) {
                player.stopMovement()
                player.message("I can't reach that!")
                return false
            }
            var waited = 0
            while (!player.tile.sameAs(near) && waited < near.getDistance(player.tile) * 4 + 10) {
                if (!player.movementQueue.hasDestination()) break
                task.wait(1)
                waited++
            }
            if (!player.tile.sameAs(near)) {
                player.stopMovement()
                player.message("I can't reach that!")
                return false
            }
        }
        if (farSide != null && destination(player.tile, door)?.sameAs(farSide) != true) {
            player.message("The door is blocked.")
            return false
        }
        if (open != null) {
            open()
        } else if (openedId != -1) {
            swingOpenFor(player, door, openedId, openTicks)
        }
        player.faceTile(door.tile)
        return cross(task, player, door)
    }

    /**
     * Void `Door.openDoor(.., ticks)` for a scripted crossing: [door] swings open as [openedId] on its hinge ([VoidDoors.plan]: the
     * opened leaf on the hinge tile turned a quarter, both leaves of a double door or gate), with the door sound, and swings shut
     * again after [ticks]. The old helpers spawned the opened id on the closed leaf's own tile and rotation - a 667 door model only
     * looks open at its hinge position, so the player walked through a door that still looked shut (audit 2026-10-04 section 2).
     */
    fun swingOpenFor(
        player: gg.rsmod.game.model.entity.Player,
        door: GameObject,
        openedId: Int,
        ticks: Int,
        /** The other leaf of a double door (closed -> opened) when the Void pair list does not have it. */
        otherLeaves: Map<Int, Int> = emptyMap(),
    ) {
        val world = player.world
        val defs = world.definitions
        val closedToOpened = HashMap(VoidDoors.knownClosedToOpened).apply { putAll(otherLeaves); put(door.id, openedId) }
        val plan =
            VoidDoors.plan(
                obj = door,
                open = true,
                closedToOpened = closedToOpened,
                openedToClosed = emptyMap(),
                objectAt = { tile, type -> ObjectType.values().firstOrNull { it.value == type }?.let { world.getObject(tile, it) } },
                defOf = { defs.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, it) },
                inPlace = { it in VoidDoors.knownInPlace },
            ) ?: listOf(VoidDoors.Replacement(door, openedId, door.tile, door.rot))
        val gate = VoidDoors.isGate(defs.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, door.id))
        plan.forEach { world.remove(it.original) }
        val spawned = plan.map { gg.rsmod.game.model.entity.DynamicObject(id = it.id, type = it.original.type, rot = it.rot, tile = Tile(it.tile)).also { o -> world.spawn(o) } }
        player.playSound(if (gate) Sfx.GATE_OPEN else Sfx.DOOR_OPEN)
        world.queue {
            wait(ticks + 1)
            spawned.forEach { world.remove(it) }
            plan.forEach { world.spawn(gg.rsmod.game.model.entity.DynamicObject(it.original)) }
            world.spawn(gg.rsmod.game.model.entity.AreaSound(tile = Tile(door.tile), id = if (gate) Sfx.GATE_CLOSE else Sfx.DOOR_CLOSE, radius = 5, volume = 1))
        }
    }

    /**
     * The open form of the free-standing doors (shape 10) that have one in the 667 cache: the nameless loc after the door, a second model
     * of the same door without options.
     */
    val FREE_STANDING_OPEN: Map<Int, Int> =
        mapOf(
            6545 to 6546, 6547 to 6548, // Pyramid entrance (Jaldraocht)
            6553 to 6554, 6555 to 6556, // doorways inside the same pyramid
            22945 to 22946, // bone door, Dorgesh-Kaan mine side
            34947 to 34948, // solid bronze door
            40907 to 40908, // old battered door
            57057 to 57058, // door, 1947,5843
        )

    /**
     * SPELER-20270102-24 (owner: "pyramid entrance character noclipt er door heen . zijn er meer deuren die deze issue hebben"): a door
     * that is no wall loc only made its sound and stayed shut while the player walked through it. It now shows its open form
     * ([FREE_STANDING_OPEN]) while he crosses, both leaves of a pair; a door without one is gone for that moment ([removeFor], as Void
     * does for such doors), and stands shut again after it.
     */
    fun showOpenFor(
        player: gg.rsmod.game.model.entity.Player,
        door: GameObject,
        ticks: Int = 2,
    ) {
        val world = player.world
        val type = ObjectType.values().firstOrNull { it.value == door.type }
        val leaves =
            listOf(door) +
                if (type == null) {
                    emptyList()
                } else {
                    Direction.NESW.mapNotNull { world.getObject(door.tile.step(it), type) }
                        .filter { it.rot == door.rot && kotlin.math.abs(it.id - door.id) <= 2 && (it.id in FREE_STANDING_OPEN) == (door.id in FREE_STANDING_OPEN) && sameName(world, it, door) }
                }
        player.playSound(Sfx.DOOR_OPEN)
        leaves.forEach { leaf ->
            val openedId = FREE_STANDING_OPEN[leaf.id]
            if (openedId == null) {
                removeFor(world, leaf, ticks)
                return@forEach
            }
            val open = gg.rsmod.game.model.entity.DynamicObject(id = openedId, type = leaf.type, rot = leaf.rot, tile = Tile(leaf.tile))
            world.remove(leaf)
            world.spawn(open)
            world.queue {
                wait(ticks + 1)
                world.remove(open)
                world.spawn(gg.rsmod.game.model.entity.DynamicObject(leaf))
            }
        }
        world.queue {
            wait(ticks + 1)
            world.spawn(gg.rsmod.game.model.entity.AreaSound(tile = Tile(door.tile), id = Sfx.DOOR_CLOSE, radius = 5, volume = 1))
        }
    }

    private fun sameName(
        world: gg.rsmod.game.model.World,
        a: GameObject,
        b: GameObject,
    ): Boolean {
        fun name(o: GameObject) = world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, o.id)?.name
        return name(a) == name(b)
    }

    /** Void `GameObject.remove(ticks)`: [door] is gone for [ticks] (the doorway shows open), then the same loc is back. */
    fun removeFor(
        world: gg.rsmod.game.model.World,
        door: GameObject,
        ticks: Int,
    ) {
        world.remove(door)
        world.queue {
            wait(ticks + 1)
            world.spawn(gg.rsmod.game.model.entity.DynamicObject(door))
        }
    }

    /**
     * The tile a crossing of [door] starts from on [playerTile]'s side: for a wall door the nearer of its own tile and the tile its
     * face looks at; for a 1x1 gate / free-standing door the nearest cardinal neighbour whose mirror through the door is a tile too.
     */
    fun nearSide(
        playerTile: Tile,
        door: GameObject,
    ): Tile? {
        val group = ObjectType.values().firstOrNull { it.value == door.type }?.group
        if (group == ObjectGroup.WALL && door.type != ObjectType.DIAGONAL_WALL.value) {
            val outside = door.tile.step(faceDirection(door.rot))
            return listOf(door.tile, outside).minByOrNull { (it.x - playerTile.x) * (it.x - playerTile.x) + (it.z - playerTile.z) * (it.z - playerTile.z) }
        }
        return Direction.NESW.map { door.tile.step(it) }.minByOrNull { (it.x - playerTile.x) * (it.x - playerTile.x) + (it.z - playerTile.z) * (it.z - playerTile.z) }
    }

    fun destination(
        playerTile: Tile,
        door: GameObject,
    ): Tile? = destination(playerTile, door.tile, door.type, door.rot)

    fun destination(
        playerTile: Tile,
        doorTile: Tile,
        type: Int,
        rot: Int,
    ): Tile? {
        if (playerTile.height != doorTile.height) return null
        val group = ObjectType.values().firstOrNull { it.value == type }?.group
        val straightWall = group == ObjectGroup.WALL && type != ObjectType.DIAGONAL_WALL.value
        if (straightWall) {
            val face = faceDirection(rot)
            val outside = doorTile.step(face)
            return when {
                playerTile.sameAs(doorTile) -> outside
                playerTile.sameAs(outside) -> doorTile
                else -> null
            }
        }
        val dx = doorTile.x - playerTile.x
        val dz = doorTile.z - playerTile.z
        if (Math.abs(dx) + Math.abs(dz) != 1) return null
        return doorTile.transform(dx, dz)
    }
}
