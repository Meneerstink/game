package gg.rsmod.plugins.content.mechanics.worldedit

import com.google.gson.GsonBuilder
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.LocFit
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.npcwalk.NpcRandomWalk
import java.io.File

/**
 * Owner 2026-09-23: small world changes (remove / place / rotate scenery) without a server restart.
 *
 * Every such change lives in one data file, [FILE], applied at boot and re-applied live by `reloadedits` or by the
 * developer-mode right-click entries. A reload first undoes everything the previous apply did (spawned objects removed,
 * removed or replaced originals put back), then applies the file again, so the file is always the single truth.
 */
object WorldEdits {
    val FILE = gg.rsmod.util.io.SharedDataFiles.of(
        gg.rsmod.game.RspsPaths.data("world_edits.json"), createIfMissing = false,
    )

    /**
     * One edit. [op] is "remove" (take loc [id] off the tile) or "spawn" (put loc [id] there with [type]/[rot]); for
     * npcs "npc_remove" / "npc_spawn" / "npc_face"; "npc_name" (this npc, [note] = name, empty = its own name again),
     * "npc_type_name" (every npc [id], same), "npc_radius" ([rot] = walk radius); for locs "tele" ([note] = "x,z,level",
     * clicking loc [id] on the tile goes there), "passable" (loc [id] stays visible but no longer blocks), "solid" (it
     * blocks again) and "untele" (no teleport any more).
     */
    data class Edit(
        val op: String,
        val id: Int,
        val x: Int,
        val z: Int,
        val level: Int = 0,
        val type: Int = 10,
        val rot: Int = 0,
        val note: String? = null,
        /** Edits made by one click share a group, so undo takes the whole click back. */
        val group: Long = 0,
        /**
         * Per-placement fit of a "spawn" (place mode, 2026-10-06): position along / off the wall, height, uniform scale
         * and angle on top of tile + rotation ([LocFit] units). Absent (null) for every older edit and for plain placements,
         * so the file stays backwards compatible.
         */
        val fit: LocFit? = null,
    ) {
        val tile: Tile get() = Tile(x, z, level)

        /** The fit as the client gets it: ranges applied, a plain placement when it is the identity. */
        val effectiveFit: LocFit? get() = fit?.normalised()?.takeUnless { it.isIdentity }
    }

    private data class EditFile(val edits: List<Edit> = emptyList())

    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Originals taken out of the world (removed or replaced by a spawn), to put back on undo. */
    private val takenOut = ArrayList<GameObject>()

    /** Objects this system spawned, to remove on undo. */
    private val spawned = ArrayList<GameObject>()

    /** Npcs removed by an edit (put back on undo) and npcs spawned by one (removed on undo). */
    private val removedNpcs = ArrayList<Npc>()
    private val spawnedNpcs = ArrayList<Npc>()

    /** Npcs given an own name, and the walk radius each radius-edited npc had before, to put back on undo. */
    private val renamedNpcs = ArrayList<Npc>()
    private val originalRadius = java.util.IdentityHashMap<Npc, Int>()

    /** Teleport locs: "x,z,level,id" of the loc to its destination. */
    private val teleports = HashMap<String, Tile>()

    /** Locs whose collision an edit took away (they stay visible), to give it back on undo. */
    private val unclipped = ArrayList<GameObject>()

    private fun locKey(
        tile: Tile,
        id: Int,
    ) = "${tile.x},${tile.z},${tile.height},$id"

    /** Where clicking [obj] takes the player, or null when it is no teleport loc. */
    fun teleportFor(obj: GameObject): Tile? = teleports[locKey(obj.tile, obj.id)]

    fun isPassable(obj: GameObject): Boolean = unclipped.any { it === obj }

    private fun present(
        world: World,
        obj: GameObject,
    ) = objectsAt(world, obj.tile).any { it === obj }

    private fun restoreCollision(
        world: World,
        obj: GameObject,
    ) {
        if (present(world, obj)) world.collision.applyCollision(world.definitions, obj, CollisionUpdate.Type.ADD)
    }

    /** The eight facings an npc can be given, in clockwise order; an npc edit's [Edit.rot] indexes this list. */
    val FACINGS =
        listOf(
            Direction.NORTH, Direction.NORTH_EAST, Direction.EAST, Direction.SOUTH_EAST,
            Direction.SOUTH, Direction.SOUTH_WEST, Direction.WEST, Direction.NORTH_WEST,
        )

    /** The npc with [id] posted at [tile] (spawn tile first, then where it stands now, then within 3 tiles). */
    fun npcAt(
        world: World,
        tile: Tile,
        id: Int,
    ): Npc? =
        world.npcs.firstOrNull { it.id == id && it.spawnTile.sameAs(tile) }
            ?: world.npcs.firstOrNull { it.id == id && it.tile.sameAs(tile) }
            ?: world.npcs.firstOrNull { it.id == id && it.tile.height == tile.height && it.tile.isWithinRadius(tile, 3) }

    fun face(
        npc: Npc,
        rot: Int,
    ) {
        val index = ((rot % 8) + 8) % 8
        val direction = FACINGS[index]
        facings[npc] = index
        npc.setSpawnFacing(direction)
        npc.homeFacing = direction
        npc.faceTile(npc.tile.step(direction))
    }

    fun load(): MutableList<Edit> =
        if (!FILE.exists()) {
            mutableListOf()
        } else {
            (gson.fromJson(FILE.readText(), EditFile::class.java)?.edits ?: emptyList()).toMutableList()
        }

    fun save(edits: List<Edit>) {
        FILE.parentFile?.mkdirs()
        FILE.writeText(gson.toJson(EditFile(edits)))
    }

    fun objectsAt(
        world: World,
        tile: Tile,
    ): List<GameObject> =
        world.chunks.getOrCreate(tile)
            .getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)
            .toList()

    private fun undo(world: World) {
        // Collision back first: the spawned locs removed below take theirs off again.
        unclipped.forEach { restoreCollision(world, it) }
        unclipped.clear()
        teleports.clear()
        originalRadius.forEach { (npc, radius) -> npc.walkRadius = radius }
        originalRadius.clear()
        renamedNpcs.forEach { it.nameOverride = null }
        renamedNpcs.clear()
        if (Npc.typeNames.isNotEmpty()) {
            val ids = HashSet(Npc.typeNames.keys)
            Npc.typeNames.clear()
            world.npcs.forEach { if (it.id in ids) it.refreshName() }
        }
        spawned.forEach { world.remove(it) }
        spawned.clear()
        takenOut.asReversed().forEach { world.spawn(it) }
        takenOut.clear()
        spawnedNpcs.forEach { world.remove(it) }
        spawnedNpcs.clear()
        removedNpcs.forEach { world.spawn(it) }
        removedNpcs.clear()
    }

    /**
     * Re-places code-made dressing UNDER the owner's edits (ROOT_CAUSES #144): undoes the edits, runs [rebuild], applies the
     * edits again; returns the number applied. The home dressing (home_decor.txt) is placed at tick 5 and again on every save
     * of that file, after the edits' boot pass at tick 2 - so every loc the owner removed or moved from it in developer mode
     * came back (2026-10-02: the casino he moved to the top floor stood on the first floor again, its card table walling off
     * the west staircase - "I can't reach that!").
     */
    fun underEdits(
        world: World,
        rebuild: () -> Unit,
    ): Int {
        undo(world)
        rebuild()
        return reload(world)
    }

    /**
     * SPELER-20261224-10: the danger signs at the guarded-zone edges became the map's signpost
     * ([gg.rsmod.plugins.content.mechanics.pvp.DangerSigns.OBJECT_ID]); the owner's saved moves of the old sign
     * (remove + spawn of loc 1032) follow it, so a moved sign stays where he put it and no old sign comes back beside a new one.
     */
    fun locId(id: Int): Int =
        if (id == gg.rsmod.plugins.api.cfg.Objs.DANGER_SIGN) gg.rsmod.plugins.content.mechanics.pvp.DangerSigns.OBJECT_ID else id

    /** Undoes the previous apply and applies the file again; returns the number of edits applied. */
    fun reload(world: World): Int {
        undo(world)
        val edits = load()
        var applied = 0
        // A move is an npc_remove + npc_spawn in one click (group): the moved npc keeps the name the owner gave it
        // (owner 2026-09-27: the renamed casino dealers came back as plain "Gambler" after a move and a restart).
        val movedNames = HashMap<Pair<Long, Int>, String>()
        for (edit in edits) {
            when (edit.op) {
                "remove" -> {
                    val targets = objectsAt(world, edit.tile).filter { it.id == locId(edit.id) }
                    targets.forEach {
                        world.remove(it)
                        if (it in spawned) spawned.remove(it) else takenOut += it
                    }
                    if (targets.isNotEmpty()) applied++
                }
                "spawn" -> {
                    // World.spawn replaces the object in the same client layer on the tile; keep that one to put back.
                    objectsAt(world, edit.tile).firstOrNull { world.locLayer(it.type) == world.locLayer(edit.type) }?.let {
                        if (it in spawned) spawned.remove(it) else takenOut += it
                    }
                    val obj = DynamicObject(locId(edit.id), edit.type, edit.rot and 3, edit.tile)
                    obj.fit = edit.effectiveFit
                    world.spawn(obj)
                    spawned += obj
                    applied++
                }
                "npc_remove" -> {
                    val npc = npcAt(world, edit.tile, edit.id) ?: continue
                    npc.nameOverride?.let { movedNames[edit.group to edit.id] = it }
                    world.remove(npc)
                    if (npc in spawnedNpcs) spawnedNpcs.remove(npc) else removedNpcs += npc
                    applied++
                }
                "npc_spawn" -> {
                    val npc = Npc(edit.id, edit.tile, world).also {
                        it.respawnOverride = true
                        it.static = true
                        it.walkRadius = 0
                    }
                    if (world.spawn(npc)) {
                        spawnedNpcs += npc
                        movedNames[edit.group to edit.id]?.let {
                            npc.nameOverride = it
                            renamedNpcs += npc
                        }
                        // A service npc shows no combat level, as when code posted it (StoreNpcs / home_decor npc lines).
                        if (npc.def.options.none { it != null && it.equals("Attack", ignoreCase = true) }) npc.setCombatLevel(0)
                        face(npc, edit.rot)
                        applied++
                    }
                }
                "npc_face" -> {
                    val npc = npcAt(world, edit.tile, edit.id) ?: continue
                    face(npc, edit.rot)
                    applied++
                }
                "npc_name" -> {
                    val npc = npcAt(world, edit.tile, edit.id) ?: continue
                    npc.nameOverride = edit.note?.takeIf { it.isNotBlank() }
                    if (npc !in renamedNpcs) renamedNpcs += npc
                    applied++
                }
                "npc_type_name" -> {
                    val name = edit.note?.takeIf { it.isNotBlank() }
                    if (name == null) Npc.typeNames.remove(edit.id) else Npc.typeNames[edit.id] = name
                    world.npcs.forEach { if (it.id == edit.id) it.refreshName() }
                    applied++
                }
                "npc_radius" -> {
                    val npc = npcAt(world, edit.tile, edit.id) ?: continue
                    if (!originalRadius.containsKey(npc)) originalRadius[npc] = npc.walkRadius
                    npc.walkRadius = edit.rot.coerceAtLeast(0)
                    // The random-walk timer only runs for npcs that roamed at spawn; start it (radius 0 walks home).
                    npc.timers[NpcRandomWalk.TIMER] = 1
                    applied++
                }
                "tele" -> {
                    val to = edit.note?.split(',')?.mapNotNull { it.trim().toIntOrNull() } ?: continue
                    if (to.size < 3) continue
                    teleports[locKey(edit.tile, edit.id)] = Tile(to[0], to[1], to[2])
                    applied++
                }
                "passable" -> {
                    val obj = objectsAt(world, edit.tile).firstOrNull { it.id == edit.id } ?: continue
                    if (isPassable(obj)) continue
                    world.collision.applyCollision(world.definitions, obj, CollisionUpdate.Type.REMOVE)
                    unclipped += obj
                    applied++
                }
                "untele" -> {
                    teleports.remove(locKey(edit.tile, edit.id))
                    applied++
                }
                "solid" -> {
                    unclipped.filter { it.id == edit.id && it.tile.sameAs(edit.tile) }.forEach {
                        restoreCollision(world, it)
                        unclipped.remove(it)
                    }
                    applied++
                }
            }
        }
        // World-map icons of the moved npcs (the minimap follows the npc by itself).
        NpcMapIcons.broadcast(world)
        return applied
    }

    /** What already holds [type]'s client layer on [tile] (a new loc there would replace it), or null when free. */
    fun occupant(
        world: World,
        tile: Tile,
        type: Int,
    ): GameObject? = objectsAt(world, tile).firstOrNull { world.locLayer(it.type) == world.locLayer(type) }

    /** Moves (or with [copy], duplicates) loc [id] from [from] to [to], keeping its type and rotation. */
    fun moveLoc(
        world: World,
        from: Tile,
        id: Int,
        to: Tile,
        copy: Boolean,
    ): Boolean {
        val obj = objectsAt(world, from).firstOrNull { it.id == id } ?: return false
        val action = ArrayList<Edit>()
        if (!copy) action += Edit("remove", id, from.x, from.z, from.height)
        // A placed decoration keeps its fit (height, scale, angle ...) when it is moved or copied.
        action += Edit("spawn", id, to.x, to.z, to.height, obj.type, obj.rot, fit = obj.fit)
        commit(world, action)
        return true
    }

    /**
     * Npcs and locs that code posts with logic tied to their post (Skully and his Loot Chest - SkullyRoster blocks his tile and
     * owns the chest; the Quest Guide - its Talk-to only answers on the new_player.yml tile). An editor move, copy or remove
     * of one only looks right: the code keeps the old post (2026-10-01: the owner's moves left an invisible blocked tile, a
     * Quest Guide that refused to talk, and two sources for one npc). The value says where the post is set instead.
     */
    private val codePosts = java.util.WeakHashMap<Any, String>()

    /** Marks [entity] (an [Npc] or [GameObject]) as posted by code; [source] is where its post is set. */
    fun registerCodePost(
        entity: Any,
        source: String,
    ) {
        codePosts[entity] = source
    }

    /** Where [entity]'s post is set when code posts it, or null when the editor may move it. */
    fun codePostOf(entity: Any): String? = codePosts[entity]

    /** Facing index in [FACINGS] last given to an npc by an edit. */
    private val facings = java.util.WeakHashMap<Npc, Int>()

    /** Current facing index of [npc] in [FACINGS] (SOUTH when no edit has turned it yet). */
    fun facingIndex(npc: Npc): Int = facings[npc] ?: 4

    /** Npc edits: remove / rotate an eighth clockwise / move / copy. Returns false when no such npc is there. */
    fun editNpc(
        world: World,
        op: String,
        tile: Tile,
        id: Int,
        to: Tile? = null,
    ): Boolean {
        val npc = npcAt(world, tile, id) ?: return false
        val post = npc.spawnTile
        val action = ArrayList<Edit>()
        when (op) {
            "remove" -> action += Edit("npc_remove", id, post.x, post.z, post.height)
            "rotate" -> action += Edit("npc_face", id, post.x, post.z, post.height, rot = (facingIndex(npc) + 1) % 8)
            "move", "copy" -> {
                val target = to ?: return false
                if (op == "move") action += Edit("npc_remove", id, post.x, post.z, post.height)
                action += Edit("npc_spawn", id, target.x, target.z, target.height, rot = facingIndex(npc))
            }
            else -> return false
        }
        commit(world, action)
        return true
    }

    /**
     * Appends one click's edits under a fresh group number, saves and re-applies live. Edits are only ever appended
     * (a rotate or move of an already edited thing is a new remove + spawn), so [undo] can always take exactly one
     * click back by dropping its group.
     */
    fun commit(
        world: World,
        action: List<Edit>,
    ): Int {
        // ROOT_CAUSES #171: an edit inside the dynamic-instance area (x >= 6400, player houses and every other instance) would
        // re-appear in every instance later allocated on those coordinates, so it is refused instead of saved.
        if (action.any { it.x >= INSTANCE_MIN_X }) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "world edit refused inside the instance area: $action" }
            world.players.forEach { p -> if (action.any { e -> p.tile.x >= INSTANCE_MIN_X && kotlin.math.abs(p.tile.x - e.x) < 64 }) p.message("World edits can't be made inside an instance (a house, a minigame): they would appear in every later one.") }
            return 0
        }
        val edits = load()
        val group = (edits.maxOfOrNull { it.group } ?: 0L) + 1
        edits += action.map { it.copy(group = group) }
        save(edits)
        return reload(world)
    }

    /** The first x of the dynamic-instance area (InstancedMapAllocator.VALID_AREA). */
    const val INSTANCE_MIN_X = 6400

    fun add(
        world: World,
        edit: Edit,
    ): Int = commit(world, listOf(edit))

    fun removeLoc(
        world: World,
        tile: Tile,
        id: Int,
    ): Int = commit(world, listOf(Edit("remove", id, tile.x, tile.z, tile.height)))

    /** Turns loc [id] on [tile] a quarter clockwise; returns false when no such loc stands there. */
    fun rotateLoc(
        world: World,
        tile: Tile,
        id: Int,
    ): Boolean {
        val obj = objectsAt(world, tile).firstOrNull { it.id == id } ?: return false
        commit(
            world,
            listOf(
                Edit("remove", id, tile.x, tile.z, tile.height),
                Edit("spawn", id, tile.x, tile.z, tile.height, obj.type, (obj.rot + 1) and 3, fit = obj.fit),
            ),
        )
        return true
    }

    /** Takes back the last [count] clicks (whole groups); returns how many edits were dropped. */
    fun undo(
        world: World,
        count: Int,
    ): Int {
        val edits = load()
        var dropped = 0
        repeat(count) {
            val last = edits.lastOrNull() ?: return@repeat
            val group = last.group
            while (edits.isNotEmpty() && edits.last().group == group) {
                edits.removeAt(edits.size - 1)
                dropped++
                if (group == 0L) break
            }
        }
        if (dropped > 0) {
            save(edits)
            reload(world)
        }
        return dropped
    }
}