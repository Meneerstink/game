package gg.rsmod.game.model.region

import gg.rsmod.game.message.impl.UpdateZoneFullFollowsMessage
import gg.rsmod.game.message.impl.UpdateZonePartialFollowsMessage
import gg.rsmod.game.model.*
import gg.rsmod.game.model.collision.CollisionMatrix
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.*
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.region.update.*
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

/**
 * Represents an 8x8 tile in the game map.
 *
 * @author Tom <rspsmods@gmail.com>
 */
class Chunk(
    val coords: ChunkCoords,
    val heights: Int,
) {
    constructor(other: Chunk) : this(other.coords, other.heights) {
        copyMatrices(other)
    }

    /**
     * The array of matrices of 8x8 tiles. Each index representing a height.
     */
    private val matrices: Array<CollisionMatrix> =
        CollisionMatrix.createMatrices(
            Tile.TOTAL_HEIGHT_LEVELS,
            CHUNK_SIZE,
            CHUNK_SIZE,
        )

    internal val blockedTiles = ObjectOpenHashSet<Tile>()

    internal val waterTiles = ObjectOpenHashSet<Tile>()

    /**
     * Tiles the cache's own map data marks as roofed (CollisionManager.ROOF_TILE, bit 0x4 of
     * the tile setting byte read in DefinitionSet.createRegion - a real cache flag this
     * codebase already declared but never read out into a queryable form before). Used to tell
     * a real building interior from the street outside when a purely wall/door/collision-based
     * boundary isn't enough proof on its own - see BankZones.
     */
    internal val roofedTiles = ObjectOpenHashSet<Tile>()

    /**
     * The [Entity]s that are currently registered to the [Tile] key. This is
     * not used for [gg.rsmod.game.model.entity.Pawn], but rather [Entity]s
     * that do not regularly change [Tile]s.
     */
    private lateinit var entities: MutableMap<Tile, MutableList<Entity>>

    /**
     * A list of [EntityUpdate]s that will be sent to players who have just entered
     * a region that has this chunk as viewable.
     */
    private lateinit var updates: MutableList<EntityUpdate<*>>

    /**
     * Create the collections used for [Entity]s and [EntityUpdate]s.
     * @see entities
     * @see updates
     */
    fun createEntityContainers() {
        entities = Object2ObjectOpenHashMap()
        updates = ObjectArrayList()
    }

    fun getMatrix(height: Int): CollisionMatrix = matrices[height]

    fun setMatrix(
        height: Int,
        matrix: CollisionMatrix,
    ) {
        matrices[height] = matrix
    }

    private fun copyMatrices(other: Chunk) {
        other.matrices.forEachIndexed { index, matrix ->
            matrices[index] = CollisionMatrix(matrix)
        }
    }

    /**
     * Check if [tile] belongs to this chunk.
     */
    fun contains(tile: Tile): Boolean = coords == tile.chunkCoords

    fun isBlocked(
        tile: Tile,
        direction: Direction,
        projectile: Boolean,
    ): Boolean =
        matrices[tile.height].isBlocked(
            tile.x % CHUNK_SIZE,
            tile.z % CHUNK_SIZE,
            direction,
            projectile,
        )

    fun isClipped(tile: Tile): Boolean = matrices[tile.height].isClipped(tile.x % CHUNK_SIZE, tile.z % CHUNK_SIZE)

    fun isWater(tile: Tile): Boolean = waterTiles.contains(tile)

    /** SPELER-20261224-26: the map itself blocks this tile (sea, lava, cliff: tile setting BLOCKED_TILE) - nobody ever stands here. */
    fun isTerrainBlocked(tile: Tile): Boolean = blockedTiles.contains(tile)

    fun isRoofed(tile: Tile): Boolean = roofedTiles.contains(tile)

    fun addEntity(
        world: World,
        entity: Entity,
        tile: Tile,
    ) {
        /*
         * Objects will affect the collision map.
         */
        if (entity.entityType.isObject) {
            world.collision.applyCollision(world.definitions, entity as GameObject, CollisionUpdate.Type.ADD)
        }

        /*
         * Transient entities will <strong>not</strong> be registered to one of
         * our [Chunk]'s tiles.
         */
        if (!entity.entityType.isTransient) {
            val list = entities[tile] ?: ObjectArrayList(1)
            list.add(entity)
            entities[tile] = list
        }

        /*
         * Create an [EntityUpdate] for our local players to receive and view.
         */
        val update = createUpdateFor(entity, spawn = true)
        if (update != null) {
            /*
             * [EntityType.STATIC_OBJECT]s shouldn't be sent to local players
             * for them to view since the client is already aware of them as
             * they are loaded from the game resources (cache).
             */
            if (entity.entityType == EntityType.STATIC_OBJECT) {
                /*
                 * A cache object that was removed earlier and is now put back (a world edit undone): drop the removal
                 * this chunk kept for players who enter later, and show it again to everyone in view. Without this
                 * the client kept the LOC_DEL, so the object stayed invisible while the server had it back with its
                 * collision (owner 2026-09-24: a Grand Exchange wall piece stayed a hole after undo).
                 */
                val obj = entity as GameObject
                val wasRemoved =
                    updates.removeIf {
                        val other = it.entity
                        other is GameObject && other.entityType == EntityType.STATIC_OBJECT && other.id == obj.id &&
                            other.type == obj.type && other.tile.sameAs(obj.tile)
                    }
                if (wasRemoved) {
                    sendUpdate(world, update)
                }
            } else {
                /*
                 * [EntityType]s marked as transient will only be sent to local
                 * players who are currently in the viewport, but will now be
                 * sent to players who enter the region later on.
                 */
                if (!entity.entityType.isTransient) {
                    updates.add(update)
                }
                /*
                 * Send the update to all players in viewport.
                 */
                sendUpdate(world, update)
                /*
                 * A spawned loc with a per-placement fit (LocFit): the LOC_CUSTOMISE follows its LOC_ADD_CHANGE, live
                 * and for players who enter the chunk later (kept in [updates] in that order; removeEntity drops both).
                 */
                val fit = (entity as? GameObject)?.fit
                if (fit != null && !fit.isIdentity) {
                    val customise = LocCustomiseUpdate(EntityUpdateType.CUSTOMISE_OBJECT, entity)
                    updates.add(customise)
                    sendUpdate(world, customise)
                }
            }
        }
    }

    fun removeEntity(
        world: World,
        entity: Entity,
        tile: Tile,
    ) {
        /*
         * Transient entities do not get added to our [Chunk]'s tiles, so no use
         * in trying to remove it.
         */
        check(!entity.entityType.isTransient) { "Transient entities cannot be removed from chunks." }

        /*
         * [EntityType]s that are considered objects will be removed from our
         * collision map.
         */
        if (entity.entityType.isObject) {
            // Objects sharing its tiles keep their collision (CollisionManager.removeKeepingOthers): the largest loc footprint
            // here is 5 tiles, so everything within 5 tiles on the plane is a candidate.
            val obj = entity as GameObject
            val near = ArrayList<GameObject>()
            for (dx in -5..5) {
                for (dz in -5..5) {
                    val t = Tile(tile.x + dx, tile.z + dz, tile.height)
                    world.chunks.get(t, createIfNeeded = false)?.getEntities<GameObject>(t, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)?.let { near.addAll(it) }
                }
            }
            world.collision.removeKeepingOthers(world.definitions, obj, near)
        }

        entities[tile]?.remove(entity)

        /*
         * Create an [EntityUpdate] for our local players to receive and view.
         */
        val update = createUpdateFor(entity, spawn = false)
        if (update != null) {
            /*
             * If the entity is an [EntityType.STATIC_OBJECT], we want to cache
             * an [EntityUpdate] that will remove the entity when new players come
             * into this [Chunk]'s viewport.
             *
             * This is done because the client will always load [EntityType.STATIC_OBJECT]
             * through the game resources and have to be removed manually by our server.
             */
            if (entity.entityType == EntityType.STATIC_OBJECT) {
                updates.add(update)
            } else {
                updates.removeIf { it.entity == entity }
            }

            /*
             * Send the update to all players in viewport.
             */
            sendUpdate(world, update)
        }
    }

    /**
     * Update the item amount of an existing [GroundItem] in [entities].
     */
    fun updateGroundItem(
        world: World,
        item: GroundItem,
        oldAmount: Int,
        newAmount: Int,
    ) {
        val update = ObjCountUpdate(EntityUpdateType.UPDATE_GROUND_ITEM, item, oldAmount, newAmount)
        sendUpdate(world, update)

        if (updates.removeIf { it.entity == item }) {
            updates.add(createUpdateFor(item, spawn = true)!!)
        }
    }

    /**
     * Whether this chunk lies inside the 104 x 104 map the client of [p] has loaded. The client draws every chunk of
     * that map, so every spawned or removed object in it must reach the client - not only those within
     * [CHUNK_VIEW_RADIUS]: a building of spawned objects (the Royal Hall) otherwise showed only its near half from a
     * distance, and after a map rebuild its far half stayed bare map (owner 2026-09-26).
     */
    fun inBuildArea(p: Player): Boolean {
        val base = p.lastKnownRegionBase ?: return false
        // ChunkCoords hold the chunk index minus 6 (Tile.topLeftRegionX); compare in tiles.
        val tile = coords.toTile()
        return tile.x in base.x until base.x + MAX_VIEWPORT && tile.z in base.z until base.z + MAX_VIEWPORT
    }

    private fun traceName(entity: Entity): String =
        when (entity) {
            is AreaSound -> "sound=${entity.id} radius=${entity.radius} at=${entity.tile.x},${entity.tile.z}"
            is Projectile -> "projectile=${entity.gfx} at=${entity.tile.x},${entity.tile.z}"
            is TileGraphic -> "tilegfx=${entity.id} at=${entity.tile.x},${entity.tile.z}"
            else -> entity.entityType.toString()
        }

    /**
     * Send the [update] to every player whose loaded map contains this chunk.
     */
    private fun sendUpdate(
        world: World,
        update: EntityUpdate<*>,
    ) {
        val traced = BreachTrace.engineActive() && (update.entity is AreaSound || update.entity is Projectile || update.entity is TileGraphic)
        val sound = update.entity as? AreaSound
        world.players.forEach { client ->
            // AvTrace (owner 2026-09-28 "we hebben nog steeds veel sound issues"): per nearby player, did the area sound reach him, and
            // is he inside its radius? The client only plays an area sound within its radius, so "recv ... audible=false" is silent.
            // The excluded player already gets this cue directly (soundToBystanders), so skipping him is not a problem (sound audit 2026-09-29).
            if (sound != null && sound.excluded !== client && gg.rsmod.game.model.AvTrace.enabled && client.tile.height == sound.tile.height && client.tile.isWithinRadius(sound.tile, 32)) {
                val dist = client.tile.getDistance(sound.tile)
                val sent = inBuildArea(client) && canBeViewed(client, sound)
                gg.rsmod.game.model.AvTrace.log {
                    (if (!sent || dist > sound.radius) "PROBLEM " else "") + "areasound.${if (sent) "recv" else "skip"} id=${sound.id} player=${client.username} dist=$dist radius=${sound.radius} " +
                        "audible=${sent && dist <= sound.radius} buildArea=${inBuildArea(client)} cycle=${world.currentCycle}"
                }
            }
            if (!inBuildArea(client) || !canBeViewed(client, update.entity)) {
                // Breach conformance trace: a nearby player who does NOT get the sound/projectile/graphic is the bug case.
                if (traced && (sound == null || sound.excluded !== client) && client.tile.height == update.entity.tile.height && client.tile.isWithinRadius(update.entity.tile, 32)) {
                    BreachTrace.log("zone.skip") { "${traceName(update.entity)} player=${client.username} dist=${client.tile.getDistance(update.entity.tile)} buildArea=${inBuildArea(client)}" }
                    BreachTrace.log("PROBLEM") { "not sent to a nearby player: ${traceName(update.entity)} player=${client.username} dist=${client.tile.getDistance(update.entity.tile)}" }
                }
                return@forEach
            }
            if (traced) {
                BreachTrace.log("zone.recv") { "${traceName(update.entity)} player=${client.username} dist=${client.tile.getDistance(update.entity.tile)}" }
            }
            val local = client.lastKnownRegionBase!!.toLocal(update.entity.tile)
            client.write(UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, update.entity.tile.height))
            client.write(update.toMessage())
            // Ground Items overlay: despawn time and value of this tile's stack, right after the obj add/del/count it belongs to.
            (update.entity as? GroundItem)?.let { ClientHud.queueGround(client, listOf(groundEntry(world, client, it.tile, it.item))) }
        }
    }

    private fun groundEntry(
        world: World,
        p: Player,
        tile: Tile,
        itemId: Int,
    ): String =
        ClientHud.groundEntry(world, p, tile.height, tile.x, tile.z, itemId, entities[tile]?.filterIsInstance<GroundItem>() ?: emptyList())

    /**
     * Sends all [updates] from this chunk to the player [p].
     *
     * @param gameService
     * Game service is required to get the XTEA service.
     */
    fun sendUpdates(p: Player) {
        val messages = ObjectArrayList<EntityGroupMessage>()

        updates.forEach { update ->
            val message = EntityGroupMessage(update.type.id, update.toMessage())
            if (canBeViewed(p, update.entity)) {
                messages.add(message)
            }
        }

        if (messages.isNotEmpty()) {
            var local = p.lastKnownRegionBase!!.toLocal(coords.toTile())
            p.write(UpdateZoneFullFollowsMessage(local.x shr 3, local.z shr 3, p.tile.height))
            updates.forEach {
                if (canBeViewed(p, it.entity)) {
                    local = p.lastKnownRegionBase!!.toLocal(it.entity.tile)
                    p.write(UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, it.entity.tile.height))
                    p.write(it.toMessage())
                }
            }
            // Ground Items overlay: one entry per visible tile + item id of this zone (region entry, teleport, relog).
            val ground = LinkedHashSet<String>()
            updates.forEach {
                val item = it.entity as? GroundItem ?: return@forEach
                if (canBeViewed(p, item)) ground += groundEntry(p.world, p, item.tile, item.item)
            }
            ClientHud.queueGround(p, ground)
        }
    }

    /**
     * Checks to see if player [p] is able to view [entity].
     */
    private fun canBeViewed(
        p: Player,
        entity: Entity,
    ): Boolean {
        if (entity.entityType.isGroundItem) {
            if (p.tile.height != entity.tile.height) {
                return false
            }
            val item = entity as GroundItem
            return item.isPublic() || item.isOwnedBy(p)
        }
        if (entity is AreaSound && entity.excluded === p) return false
        return true
    }

    /**
     * N606 12-11 (ToA visual trace): every zone update the server creates for a tile graphic, a loc spawn/removal or a loc animation, so
     * the server side of each graphic is in the log next to the client's [effect] lines (projectiles and entity graphics already were).
     */
    private fun <T : Entity> createUpdateFor(
        entity: T,
        spawn: Boolean,
    ): EntityUpdate<*>? {
        // Own flag (effecttrace.on, laptop only): live runs with avtrace on, and logging every loc swap of a ToA room change cost a
        // 2-4 s tick on the test server (12-11 22:2x) - this trace must never ride along on AvTrace alone.
        if (EFFECT_TRACE && AvTrace.enabled) {
            val t = entity.tile
            val line = when (entity) {
                is TileGraphic -> "tilegfx id=${entity.id} at=${t.x},${t.z},${t.height} height=${entity.height} delay=${entity.delay} rot=${entity.rotation}"
                is TileAnimation -> "locanim loc=${entity.gameObject.id} at=${t.x},${t.z},${t.height} anim=${entity.animation}"
                // Only locs placed/removed while the game runs (mechanics): every static map loc also passes here at world load
                // (N606 first run: ~1 million lines, the test server never came up).
                is GameObject -> if (entity.entityType != EntityType.DYNAMIC_OBJECT) null else
                    "loc ${if (spawn) "spawn" else "remove"} id=${entity.id} at=${t.x},${t.z},${t.height} type=${entity.type} rot=${entity.rot}"
                else -> null
            }
            if (line != null) AvTrace.log { line }
        }
        return createUpdateFor0(entity, spawn)
    }

    private fun <T : Entity> createUpdateFor0(
        entity: T,
        spawn: Boolean,
    ): EntityUpdate<*>? =
        when (entity.entityType) {
            EntityType.DYNAMIC_OBJECT, EntityType.STATIC_OBJECT ->
                if (spawn) {
                    LocAddChangeUpdate(EntityUpdateType.SPAWN_OBJECT, entity as GameObject)
                } else {
                    LocDelUpdate(EntityUpdateType.REMOVE_OBJECT, entity as GameObject)
                }

            EntityType.GROUND_ITEM ->
                if (spawn) {
                    ObjAddUpdate(EntityUpdateType.SPAWN_GROUND_ITEM, entity as GroundItem)
                } else {
                    ObjDelUpdate(EntityUpdateType.REMOVE_GROUND_ITEM, entity as GroundItem)
                }

            EntityType.PROJECTILE ->
                if (spawn) {
                    MapProjAnimUpdate(EntityUpdateType.SPAWN_PROJECTILE, entity as Projectile)
                } else {
                    throw RuntimeException("${entity.entityType} can only be spawned, not removed!")
                }

            EntityType.AREA_SOUND ->
                if (spawn) {
                    SoundAreaUpdate(EntityUpdateType.PLAY_TILE_SOUND, entity as AreaSound)
                } else {
                    throw RuntimeException("${entity.entityType} can only be spawned, not removed!")
                }

            EntityType.MAP_ANIM ->
                if (spawn) {
                    MapAnimUpdate(EntityUpdateType.MAP_ANIM, entity as TileGraphic)
                } else {
                    throw RuntimeException("${entity.entityType} can only be spawned, not removed!")
                }

            EntityType.LOC_ANIM ->
                if (spawn) {
                    LocAnimUpdate(EntityUpdateType.ANIMATE_OBJECT, entity as TileAnimation)
                } else {
                    throw RuntimeException("${entity.entityType} can only be spawned, not removed!")
                }

            else -> null
        }

    /**
     * Single-type fast path used by the hot client/entity scans. Avoids a vararg array and the
     * chunk-wide `flatten().filter()` pair that previously allocated two temporary lists per call.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> getEntities(type: EntityType): List<T> {
        if (entities.isEmpty()) return emptyList()
        val result = ObjectArrayList<T>()
        entities.values.forEach { list ->
            list.forEach { entity ->
                if (entity.entityType == type) result.add(entity as T)
            }
        }
        return if (result.isEmpty()) emptyList() else result
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getEntities(vararg types: EntityType): List<T> {
        if (entities.isEmpty() || types.isEmpty()) return emptyList()
        val result = ObjectArrayList<T>()
        entities.values.forEach { list ->
            list.forEach { entity ->
                if (entity.entityType in types) result.add(entity as T)
            }
        }
        return if (result.isEmpty()) emptyList() else result
    }

    /** Single-type tile lookup fast path; preserves the empty immutable-list contract. */
    @Suppress("UNCHECKED_CAST")
    fun <T> getEntities(
        tile: Tile,
        type: EntityType,
    ): List<T> {
        val list = entities[tile] ?: return emptyList()
        val result = ObjectArrayList<T>()
        list.forEach { entity ->
            if (entity.entityType == type) result.add(entity as T)
        }
        return if (result.isEmpty()) emptyList() else result
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getEntities(
        tile: Tile,
        vararg types: EntityType,
    ): List<T> {
        val list = entities[tile] ?: return emptyList()
        if (types.isEmpty()) return emptyList()
        val result = ObjectArrayList<T>()
        list.forEach { entity ->
            if (entity.entityType in types) result.add(entity as T)
        }
        return if (result.isEmpty()) emptyList() else result
    }

    companion object {
        /** N606 visual trace switch: only where the file exists (never on live). */
        private val EFFECT_TRACE: Boolean = java.io.File(gg.rsmod.game.RspsPaths.root("effecttrace.on")).exists()
        /**
         * The size of a chunk, in tiles.
         */
        const val CHUNK_SIZE = 8

        /**
         * The amount of chunks in a region.
         */
        const val CHUNKS_PER_REGION = 13

        /**
         * The amount of [Chunk]s that can be viewed at a time by a player.
         */
        const val CHUNK_VIEW_RADIUS = 3

        /**
         * The chunks of the 104 x 104 map whose south-west tile is ([baseX], [baseZ]). ChunkCoords hold the chunk index
         * minus 6 (Tile.topLeftRegionX), so they are derived from each chunk's tile, never from base / 8.
         */
        fun buildAreaChunks(
            baseX: Int,
            baseZ: Int,
        ): List<ChunkCoords> =
            (0 until CHUNKS_PER_REGION).flatMap { dx ->
                (0 until CHUNKS_PER_REGION).map { dz -> ChunkCoords.fromTile(Tile(baseX + dx * CHUNK_SIZE, baseZ + dz * CHUNK_SIZE)) }
            }

        /**
         * The size of a region, in tiles.
         */
        const val REGION_SIZE = CHUNK_SIZE * CHUNK_SIZE

        /**
         * The size of the viewport a [gg.rsmod.game.model.entity.Player] can
         * 'see' at a time, in tiles.
         */
        const val MAX_VIEWPORT = CHUNK_SIZE * CHUNKS_PER_REGION
    }
}
