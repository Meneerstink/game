package gg.rsmod.game.model

import com.displee.cache.CacheLibrary
import com.google.common.base.Stopwatch
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.impl.LogoutFullMessage
import gg.rsmod.game.message.impl.UpdateRebootTimerMessage
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.entity.*
import gg.rsmod.game.model.instance.*
import gg.rsmod.game.model.priv.PrivilegeSet
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.QueueTaskSet
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.queue.impl.WorldQueueTaskSet
import gg.rsmod.game.model.region.ChunkSet
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.model.social.FriendsChat
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.game.service.GameService
import gg.rsmod.game.service.Service
import gg.rsmod.game.service.serializer.json.JsonPlayerSerializer
import gg.rsmod.game.service.xtea.XteaKeyService
import gg.rsmod.game.sync.block.UpdateBlockSet
import gg.rsmod.game.task.rethrowIfFatal
import gg.rsmod.util.HuffmanCodec
import gg.rsmod.util.Misc
import gg.rsmod.util.ServerProperties
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import mu.KLogging
import net.runelite.cache.fs.Store
import java.io.File
import java.security.SecureRandom
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * The game world, which stores all the entities and nodes that the world
 * needs to keep track of.
 *
 * @author Tom <rspsmods@gmail.com>
 */
data class TemporaryGameObject(
    val gameObject: GameObject,
    var timer: Int,
    val oldObj: GameObject?,
)

class World(
    val gameContext: GameContext,
    val devContext: DevContext,
) {
    /**
     * The [Store] is responsible for handling the data in our cache.
     */
    lateinit var filestore: CacheLibrary

    /**
     * The [DefinitionSet] that holds general filestore data.
     */
    val definitions = DefinitionSet()

    /**
     * The [HuffmanCodec] used to compress and decompress public chat messages.
     */
    val huffman by lazy {
        val binary = filestore.index(10)
        val archive = binary.archive("huffman")!!
        val file = archive.files[0]
        HuffmanCodec(file?.data!!)
    }

    /**
     * The live friends-chat channels. Session state only - a channel exists for as long as somebody
     * is in it - so it is held here rather than persisted.
     */
    val friendsChat = FriendsChat()

    /** Clan-system entry points installed by the clan plugin (content/mechanics/clan). */
    val socialHooks = gg.rsmod.game.model.social.SocialHooks()

    /**
     * A collection of our [Service]s specified in our game [ServerProperties]
     * files.
     */
    internal val services = mutableListOf<Service>()

    lateinit var coroutineDispatcher: CoroutineDispatcher

    internal var queues: QueueTaskSet = WorldQueueTaskSet()

    val players = PawnList(arrayOfNulls<Player>(gameContext.playerLimit))

    /*
     * OSRS Wiki "Player identification number": "the engine resolves them sequentially each game tick, with lower PIDs processed
     * first", and PID is randomised "every 100 to 150 game ticks" on standard worlds. Input, queues (the combat loop) and the player
     * cycle (hits) follow this order (PV1 2026-10-03: players were cycled in index order and never reshuffled, so the lower index
     * always won simultaneous attacks). A key per player slot: a random permutation of the slots, redrawn at every reshuffle.
     */
    private val pidKeys = IntArray(gameContext.playerLimit) { it }
    private var pidReshuffleCycle = 0

    /** The player's PID: lower is processed earlier in every tick. */
    fun pid(player: Player): Int = pidKeys.getOrElse(player.index) { player.index }

    /** The online players in processing order (lower PID first). */
    fun playersInPidOrder(): List<Player> {
        val list = ArrayList<Player>(players.count())
        players.forEach { list.add(it) }
        list.sortBy { pid(it) }
        return list
    }

    private fun reshufflePid() {
        for (i in pidKeys.size - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val t = pidKeys[i]
            pidKeys[i] = pidKeys[j]
            pidKeys[j] = t
        }
        pidReshuffleCycle = currentCycle + random(100..150)
    }

    val npcs = PawnList(arrayOfNulls<Npc>(Short.MAX_VALUE.toInt()))

    val temporaryObjects = mutableListOf<TemporaryGameObject>()

    val chunks = ChunkSet(this)

    val collision = CollisionManager(chunks)

    val instanceAllocator = InstancedMapAllocator()

    /**
     * The plugin repository that's responsible for storing all the plugins found.
     */
    var plugins = PluginRepository(this)

    /**
     * The [PrivilegeSet] that is attached to our game.
     */
    val privileges = PrivilegeSet()

    /**
     * A cached value for [gg.rsmod.game.service.xtea.XteaKeyService] since it
     * is used frequently and in performance critical code. This value is set
     * when [XteaKeyService.init] is called.
     */
    var xteaKeyService: XteaKeyService? = null

    var jsonPlayerSerializer: JsonPlayerSerializer? = null

    /**
     * The [UpdateBlockSet] for players.
     */
    internal val playerUpdateBlocks = UpdateBlockSet()

    /**
     * The [UpdateBlockSet] for npcs.
     */
    /*
     * Public rather than internal so a test world can be handed the real block table loaded from
     * `data/blocks.yml`. A relaxed mock returns a mock EnumMap whose lookups yield bare Objects,
     * which turns every npc update block into a ClassCastException inside Npc.addBlock instead of
     * testing anything.
     */
    val npcUpdateBlocks = UpdateBlockSet()

    /**
     * A [Random] implementation used for pseudo-random purposes through-out
     * the game world.
     */
    val random: Random = SecureRandom()

    /**
     * The amount of game cycles that have gone by since the world was first
     * initialized. This can reset back to [0], if it's signalled to overflow
     * any time soon.
     */
    var currentCycle = 0

    /**
     * Multi-threaded path-finding should be reserved for when the average cycle
     * time is 1-2ms+. This is due to the nature of how the system and game cycles
     * work.
     *
     * Explanation:
     * The path-finder thread tries to calculate the path when the [Pawn.walkTo]
     * method is called, this happens on the following tasks:
     *
     * Plugin handler: a piece of content needs the player to walk somewhere
     * Message handler: the player's client is requesting to move
     *
     * The [gg.rsmod.game.model.path.FutureRoute.completed] flag is checked on
     * the player pre-synchronization task, right before [MovementQueue.cycle]
     * is called. If the future route is complete, the path is added to the
     * player's movement queue and data is then sent to clients on the player
     * synchronization task.
     *
     * Due to this design, it is likely that the [gg.rsmod.game.model.path.FutureRoute]
     * will not finish calculating the path if the time in between the [Pawn.walkTo]
     * being called and player pre-synchronization task being executed is fast enough
     *
     * From anecdotal experience, once the average cycle time reaches about 1-2ms+,
     * the multi-threaded path-finding becomes more responsive. However, if the
     * average cycle time is <= 0ms, the path-finder can take one cycle (usually)
     * to complete; this is not because the code is unoptimized - it is because
     * the future route has a window of "total cycle time taken" per cycle
     * to complete.
     *
     * Say a cycle took 250,000 nanoseconds to complete. This means the player
     * pre-synchronization task has already been executed within that time frame.
     * This being the case, the server already checked to see if the future route
     * has completed in those 250,000 nanoseconds. Though the path-finder isn't
     * slow, it's certainly not that fast. So now, the server has to wait until
     * next tick to check if the future route was successful (usually the case,
     * since a whole 600ms have now gone by).
     */
    internal var multiThreadPathFinding = false

    /**
     * World timers.
     *
     * @see TimerMap
     */
    val timers = TimerMap()

    /**
     * World attributes.
     *
     * @see AttributeMap
     */
    val attr = AttributeMap()

    /**
     * A local collection of [GroundItem]s that are currently spawned. We do
     * not use [ChunkSet]s to iterate through this as it takes quite a bit of
     * time to do so every cycle.
     */
    private val groundItems = ObjectArrayList<GroundItem>()

    /**
     * Any ground item that should be spawned in the future. For example, when
     * a 'permanent' ground item is despawned, it will be added here to be spawned
     * after a set amount of cycles.
     */
    private val groundItemQueue = ObjectArrayList<GroundItem>()

    /**
     * The amount of time before a server reboot takes place, in game cycles.
     */
    var rebootTimer = -1

    internal fun init() {
        getService(GameService::class.java)?.let { service ->
            coroutineDispatcher = service.dispatcher
        }
    }

    /**
     * Executed after the server has initialised everything, but is not yet bound
     * to a network port.
     */
    internal fun postLoad() {
        plugins.executeWorldInit(this)

        if (devContext.debugNpcCensus) {
            // R04.2: full NPC census, no owner login required - registries (definitions,
            // npcCombatDefs, bound npc options, static spawns) are all populated by now.
            logger.info(gg.rsmod.game.model.npc.NpcCensus.writeCsv(this))
            logger.info(gg.rsmod.game.model.item.ItemOptionCensus.writeCsv(this))
        }
    }

    /**
     * Executed every game cycle.
     */
    internal fun cycle() {
        if (currentCycle++ >= Int.MAX_VALUE - 1) {
            currentCycle = 0
            logger.info("World cycle has been reset.")
        }
        BreachTrace.cycle = currentCycle
        GearTrace.cycle(this)
        if (currentCycle >= pidReshuffleCycle) reshufflePid()

        /*
         * Copy the timers to a mutable map just in case a timer has to modify
         * the [timers] during its execution, which isn't uncommon.
         */
        val timersCopy = timers.getTimers().toMutableMap()
        timersCopy.forEach { key, time ->
            if (time <= 0) {
                /*
                 * Audit T-02: a throwing world-timer plugin is logged and its timer removed. It used to
                 * abort the rest of this world cycle (ground items, temporary objects, reboot countdown)
                 * and, left at zero, fire - and fail - again every tick.
                 */
                var failed = false
                try {
                    plugins.executeWorldTimer(this, key)
                } catch (e: Throwable) {
                    e.rethrowIfFatal()
                    failed = true
                    logger.error("Error in world timer $key; the timer was removed.", e)
                }
                if (failed || !timers.has(key)) {
                    timers.remove(key)
                }
            }
        }

        /*
         * Tick all timers down by one cycle.
         */
        timers.getTimers().entries.forEach { timer -> timer.setValue(timer.value - 1) }

        // Cycle through temporary game objects and remove them when their timers reach zero.
        val tempObjectsToRemove = mutableListOf<TemporaryGameObject>()
        temporaryObjects.forEach { tempObj ->
            tempObj.timer--
            if (tempObj.timer <= 0) {
                remove(tempObj.gameObject)
                if (tempObj.oldObj != null) {
                    spawn(DynamicObject(tempObj.oldObj))
                }
                tempObjectsToRemove.add(tempObj)
            }
        }
        temporaryObjects.removeAll(tempObjectsToRemove)

        /*
         * Cycle through ground items to handle any despawn or respawn.
         */

        /*
         * Any ground item that should be removed this cycle will be added here.
         */
        val groundItemRemoval = ObjectOpenHashSet<GroundItem>(0)

        /*
         * Iterate through our registered [groundItems] and increment their current
         * cycle.
         */
        val groundItemIterator = groundItems.iterator()
        while (groundItemIterator.hasNext()) {
            val groundItem = groundItemIterator.next()

            val remainPrivate =
                groundItem.staysPrivate ||
                    !definitions.get(ItemDef::class.java, groundItem.item).tradeable ||
                    GroundItem.neverPublic?.invoke(groundItem.item) == true
            groundItem.currentCycle++

            if ((groundItem.isPublic() || remainPrivate) &&
                groundItem.currentCycle >= groundItem.despawnAt(this) &&
                groundItem.respawnCycles == -1
            ) {
                /*
                 * If the ground item is public and its cycle count has reached the
                 * despawn delay set by our game, we add it to our removal queue.
                 */
                groundItemRemoval.add(groundItem)
            } else if (!groundItem.isPublic() && groundItem.currentCycle >= groundItem.publicAt(this)) {
                /*
                 * If the ground item is not public, but its cycle count has
                 * reached the public delay set by our game, we make it public.
                 */
                if (!remainPrivate) {
                    groundItem.removeOwner()
                    chunks.get(groundItem.tile)?.let { chunk ->
                        chunk.removeEntity(this, groundItem, groundItem.tile)
                        chunk.addEntity(this, groundItem, groundItem.tile)
                    }
                }
            }
        }

        /*
         * We now remove any ground item that was queued for removal.
         * We also check to see if they should respawn after a set amount
         * of cycles; if so, we append it to our [groundItemQueue] to be
         * spawned at a later point in time.
         */
        groundItemRemoval.forEach { item ->
            remove(item)
            if (item.respawnCycles > 0) {
                item.currentCycle = 0
                groundItemQueue.add(item)
            }
        }

        /*
         * Go over our [groundItemQueue] and respawn any ground item that has
         * met the respawn criteria.
         */
        val groundItemQueueIterator = groundItemQueue.iterator()
        while (groundItemQueueIterator.hasNext()) {
            val item = groundItemQueueIterator.next()
            item.currentCycle++
            if (item.currentCycle >= item.respawnCycles) {
                item.currentCycle = 0
                spawn(item)
                groundItemQueueIterator.remove()
            }
        }

        /*
         * Cycle through shops for their resupply ticks.
         */
        plugins.shops.values.forEach { it.cycle(this) }

        /*
         * Cycle through instanced maps.
         */
        instanceAllocator.cycle(this)

        if (rebootTimer > 0) {
            rebootTimer--

            if (rebootTimer == 0) {
                for (i in 0 until players.capacity) {
                    players[i]?.let { player ->
                        // N56: one player's failed logout must not skip everybody after him in the reboot
                        // (same per-player net as SequentialPlayerCycleTask, Audit T-01).
                        try {
                            player.handleLogout()
                            player.write(LogoutFullMessage())
                            player.channelClose()
                        } catch (e: Throwable) {
                            e.rethrowIfFatal()
                            logger.error("Reboot logout failed for ${player.username}; continuing with the next player.", e)
                            gg.rsmod.game.model.Trace.crash("reboot logout for ${player.username}", e)
                        }
                    }
                }
            }
        }
    }

    /**
     * Sends the reboot timer to all registered players.
     */
    fun sendRebootTimer(cycles: Int = rebootTimer) {
        players.forEach { p ->
            p.write(UpdateRebootTimerMessage(cycles))
        }
    }

    fun register(p: Player): Boolean {
        val registered = players.add(p)
        if (registered) {
            p.lastIndex = p.index
            return true
        }
        return false
    }

    /**
     * N56 round 2: the removal from [players] comes FIRST and nothing can stand in front of it (Void
     * AccountManager.kt:120-125 queues Players.remove before the despawn handlers; 2009scape DisconnectionQueue.kt:43-45
     * removes the player in a finally). The friends-chat leave used to run first: its broadcast writes to every
     * remaining member, and one failing member write left this function before players.remove - the leaver stayed
     * "already online" with his claim released. Every later step has its own non-fatal net so one failure cannot skip
     * the others.
     */
    fun unregister(p: Player) {
        players.remove(p)
        // N81 (2026-10-22): remove the player from the chunk he is REGISTERED in (lastChunkTile). A move just before the unregister
        // (InstancedMapAllocator.logout: moveTo(exitTile)) left him in the instance chunk - the chunk task had not run yet.
        unregisterStep(p, "chunk removal") {
            val registered = p.lastChunkTile
            if (registered != null) chunks.get(registered)?.removeEntity(this, p, registered)
            if (registered == null || !registered.sameAs(p.tile)) chunks.get(p.tile)?.removeEntity(this, p, p.tile)
            p.lastChunkTile = null
        }
        /*
         * Friends-chat membership holds a strong reference to the player, and the remaining members
         * are shown a list that would otherwise still name someone who has logged out.
         */
        unregisterStep(p, "friends chat leave") { friendsChat.leave(p, notifyLeaver = false) }
    }

    private inline fun unregisterStep(
        p: Player,
        step: String,
        action: () -> Unit,
    ) {
        try {
            action()
        } catch (e: Throwable) {
            e.rethrowIfFatal()
            logger.error("Unregister step '$step' failed for ${p.username}; the player is already out of the world.", e)
            gg.rsmod.game.model.Trace.crash("unregister step '$step' for ${p.username}", e)
        }
    }

    fun spawn(npc: Npc): Boolean {
        val added = npcs.add(npc)
        if (added) {
            // Registered in its chunk at once (breach harness 2026-10-01: Splatter walked into a Pestilent Bloat that had appeared the
            // tick before). ChunkCreationTask only registers an npc that moved or that the sync has marked active, so collision and
            // landing checks (MovementQueue.isEntityBlocked, DeadmanBreach placements) did not see a fresh npc's body for a tick or two -
            // and never saw an unseen one that stood still. Only when the chunk exists; otherwise ChunkCreationTask does it later.
            npc.reRegisterChunk()
            setNpcDefaults(npc)
            plugins.executeNpcSpawn(npc)
        }
        return added
    }

    fun remove(npc: Npc) {
        npcs.remove(npc)
        // N81: same rule for an npc - the chunk it is registered in, then its current tile's chunk.
        npc.lastChunkTile?.let { registered -> if (!registered.sameAs(npc.tile)) chunks.get(registered)?.removeEntity(this, npc, registered) }
        chunks.get(npc.tile)?.removeEntity(this, npc, npc.tile)
    }

    /**
     * The client keeps one loc per tile per layer (wall 0-3, wall decoration 4-8, scenery 9-21, ground decoration 22 -
     * `LOC_LAYERS_BY_SHAPE`): an added loc replaces whatever held that layer and a LOC_DEL empties the whole layer.
     * Replacing by exact type here let the server keep two locs the client could not both show (a type-10 wall piece
     * and a type-10/11 banner), so removing one wiped the other from the client while the server still had it
     * (owner 2026-09-23: "haalt stukje van de muur weg"). The server now replaces by layer, like the client.
     */
    fun locLayer(type: Int): Int =
        when (type) {
            in 0..3 -> 0
            in 4..8 -> 1
            22 -> 3
            else -> 2
        }

    fun spawn(obj: GameObject) {
        val tile = obj.tile
        val chunk = chunks.getOrCreate(tile)
        val oldObj =
            chunk.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).firstOrNull {
                locLayer(it.type) == locLayer(obj.type)
            }
        if (oldObj != null) {
            chunk.removeEntity(this, oldObj, tile)
        }
        chunk.addEntity(this, obj, tile)
    }

    fun remove(obj: GameObject) {
        val tile = obj.tile
        val chunk = chunks.getOrCreate(tile)

        chunk.removeEntity(this, obj, tile)
        // The client's LOC_DEL empties the whole layer on the tile (see [locLayer]). A cache tile can hold two locs in
        // one layer (e.g. a wall piece and a banner, both scenery); re-add the one that stays, as a dynamic copy, so the
        // client shows it again instead of leaving a hole the server does not know about.
        chunk.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)
            .firstOrNull { locLayer(it.type) == locLayer(obj.type) }
            ?.let { remaining -> if (remaining is StaticObject) spawn(DynamicObject(remaining)) }
    }

    fun spawnTemporaryObject(
        obj: GameObject,
        time: Int,
        oldObj: GameObject? = null,
    ) {
        // N87: remember the loc that is really spawned. The old code kept [obj] but spawned a copy, so the timer removed an object
        // the chunk never held and the copy (and its collision) stayed for good. Darkan World.spawnObjectTemporary / Void
        // GameObjects.add(ticks) remove exactly the loc they spawned.
        val spawned = DynamicObject(obj)
        temporaryObjects.add(TemporaryGameObject(spawned, time, oldObj))
        spawn(spawned)
    }

    fun spawn(item: GroundItem) {
        if (item.fromPhotoActor) return

        val tile = item.tile
        if (item.despawnCycles == null) {
            item.despawnCycles = instanceAllocator.getMap(tile)?.groundItemDespawnCycles
        }
        val chunk = chunks.getOrCreate(tile)

        val def = definitions.get(ItemDef::class.java, item.item)

        if (def.stackable && item.mergeStacks) {
            val oldItem =
                chunk.getEntities<GroundItem>(tile, EntityType.GROUND_ITEM).firstOrNull {
                    it.mergeStacks && it.item == item.item &&
                        it.ownerUID == item.ownerUID &&
                        it.sameTiming(item)
                }
            if (oldItem != null) {
                val oldAmount = oldItem.amount
                val newAmount = Math.min(Int.MAX_VALUE.toLong(), item.amount.toLong() + oldItem.amount.toLong()).toInt()
                oldItem.amount = newAmount
                chunk.updateGroundItem(this, item, oldAmount, newAmount)
                return
            }
        }

        groundItems.add(item)
        chunk.addEntity(this, item, tile)
    }

    fun remove(item: GroundItem) {
        val tile = item.tile
        val chunk = chunks.getOrCreate(tile)

        groundItems.remove(item)
        chunk.removeEntity(this, item, tile)

        if (item.respawnCycles > 0) {
            item.currentCycle = 0
            groundItemQueue.add(item)
        }
    }

    fun spawn(projectile: Projectile) {
        val tile = projectile.tile
        val chunk = chunks.getOrCreate(tile)
        AvTrace.log { "projectile gfx=${projectile.gfx} from=$tile to=${projectile.targetPawn?.let { "${it.entityType}#${it.index}" } ?: projectile.targetTile} cycle=$currentCycle" }
        if (BreachTrace.engineActive()) BreachTrace.log("projectile.spawn") { "gfx=${projectile.gfx} from=${tile.x},${tile.z} to=${projectile.targetPawn?.let { "${it.entityType}#${it.index}" } ?: projectile.targetTile}" }

        GearTrace.projectile(this, projectile)
        Probe.projectile(projectile)
        chunk.addEntity(this, projectile, tile)
    }

    /** Debug toolkit: the sound ids the cache holds (synth index 4 and vorbis index 14), read once. */
    private val cachedSoundIds: Set<Int> by lazy {
        runCatching { (filestore.index(4).archiveIds().toList() + filestore.index(14).archiveIds().toList()).toHashSet() }.getOrDefault(emptySet())
    }

    /** False only when the cache was read and has no synth or vorbis sound [id] (the client then plays nothing). */
    fun soundExists(id: Int): Boolean = id < 0 || cachedSoundIds.isEmpty() || id in cachedSoundIds

    fun spawn(sound: AreaSound) {
        val tile = sound.tile
        val chunk = chunks.getOrCreate(tile)
        AvTrace.log { "areasound id=${sound.id} at=$tile radius=${sound.radius} delay=${sound.delay} cycle=$currentCycle" }
        Trace.noteSound("t:${tile.x},${tile.z},${tile.height}", currentCycle)
        if (AvTrace.enabled && !soundExists(sound.id)) {
            AvTrace.log { "PROBLEM areasound id=${sound.id} at=$tile does not exist in the cache (synth 4 / vorbis 14) - nobody hears it" }
        }
        if (BreachTrace.engineActive()) BreachTrace.log("areasound.spawn") { "id=${sound.id} at=${tile.x},${tile.z},${tile.height} radius=${sound.radius} delay=${sound.delay}" }

        GearTrace.areaSound(this, sound)
        Probe.areaSound(sound)
        chunk.addEntity(this, sound, tile)
    }

    fun spawn(graphic: TileGraphic) {
        val tile = graphic.tile
        val chunk = chunks.getOrCreate(tile)
        if (BreachTrace.engineActive()) BreachTrace.log("tilegfx.spawn") { "id=${graphic.id} at=${tile.x},${tile.z},${tile.height}" }

        chunk.addEntity(this, graphic, tile)
    }

    /**
     * Clear an instance after its players have left, carrying their live followers to their current tiles.
     */
    internal fun clearInstance(area: Area) {
        for (i in 0 until npcs.capacity) {
            val npc = npcs[i] ?: continue
            if (area.contains(npc.tile)) {
                val owner = npc.owner
                if (npc.followsOwner && owner != null && owner.isOnline && !area.contains(owner.tile)) {
                    npc.teleportNpc(owner.tile)
                } else {
                    remove(npc)
                }
            }
        }

        // [remove] deletes the item from this same list, so walking it by a pre-computed index range
        // both skipped the element shifted into the freed slot and ran off the end once enough items
        // had been removed - live: "Error with world cycle. IndexOutOfBoundsException: Index (1153)
        // is greater than or equal to list size (1153)", which aborted the whole world cycle for
        // that tick. Decide on a snapshot first, then remove.
        groundItems.filter { area.contains(it.tile) }.forEach { remove(it) }
    }

    /**
     * Moves every ground item in [area] to the tile [to] gives for its own tile (a player house that is rebuilt on another spot). The
     * item itself moves, so its owner, amount, attributes and the time it has been lying there stay as they were.
     */
    fun moveGroundItems(
        area: Area,
        to: (Tile) -> Tile,
    ) {
        groundItems.filter { area.contains(it.tile) }.forEach { item ->
            val from = item.tile
            chunks.getOrCreate(from).removeEntity(this, item, from)
            item.tile = to(from)
            chunks.getOrCreate(item.tile).addEntity(this, item, item.tile)
        }
    }

    fun isSpawned(obj: GameObject): Boolean =
        chunks
            .getOrCreate(
                obj.tile,
            ).getEntities<GameObject>(obj.tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)
            .contains(obj)

    fun isSpawned(item: GroundItem): Boolean =
        chunks.getOrCreate(item.tile).getEntities<GroundItem>(item.tile, EntityType.GROUND_ITEM).contains(item)

    /**
     * Get any [GroundItem] that matches the [predicate].
     *
     * @return null if no ground item meets the conditions of [predicate].
     */
    fun getGroundItem(predicate: (GroundItem) -> Boolean): GroundItem? = groundItems.firstOrNull { predicate(it) }

    /**
     * Gets the [GameObject] that is located on [tile] and has a
     * [GameObject.type] equal to [type].
     *
     * @return
     * null if no [GameObject] with [type] was found in [tile].
     */
    fun getObject(
        tile: Tile,
        type: ObjectType,
    ): GameObject? =
        chunks
            .get(
                tile,
                createIfNeeded = true,
            )!!
            .getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)
            .firstOrNull {
                it.type ==
                    type.value
            }

    fun getPlayerForName(username: String): Player? {
        val requestedName = Misc.formatForDisplay(username)
        for (i in 0 until players.capacity) {
            val player = players[i] ?: continue
            // The client sends the account name in some social packets, while the
            // world update/friend list uses the persisted display name. OSRS treats
            // underscores, spaces and case as the same account name.
            val displayName = Misc.formatForDisplay(player.username)
            val loginName = (player as? Client)?.loginUsername?.let(Misc::formatForDisplay)
            if (displayName.equals(requestedName, ignoreCase = true) || loginName.equals(requestedName, ignoreCase = true)) {
                return player
            }
        }
        return null
    }

    fun getAnimationDelay(animationId: Int): Int {
        return definitions.get(AnimDef::class.java, animationId).cycleLength + 1
    }

    fun getAnimationFrames(animationId: Int): Int {
        return definitions.get(AnimDef::class.java, animationId).frameLength
    }

    fun getPlayerForUid(uid: PlayerUID): Player? = players.firstOrNull { it.uid.value == uid.value }

    fun getShop(name: String): Shop? = plugins.shops.getOrDefault(name, null)

    fun getMultiCombatChunks(): Set<Int> = plugins.multiCombatChunks

    fun getMultiCombatRegions(): Set<Int> = plugins.multiCombatRegions

    fun random(boundInclusive: Int) = random.nextInt(boundInclusive + 1)

    fun random(range: IntRange): Int = random.nextInt(range.endInclusive - range.start + 1) + range.start

    fun randomDouble(): Double = random.nextDouble()

    fun chance(
        chance: Int,
        probability: Int,
    ): Boolean {
        check(chance in 1..probability) { "Chance must be within range of (0 - probability]" }
        return random.nextInt(probability) <= chance - 1
    }

    fun percentChance(chance: Double): Boolean {
        check(chance in 0.0..100.0) { "Chance must be within range of [0.0 - 100.0]" }
        return random.nextDouble() <= (chance / 100.0)
    }

    fun findRandomTileAround(
        centre: Tile,
        radius: Int,
        centreWidth: Int = 0,
        centreLength: Int = 0,
    ): Tile? {
        val tiles = mutableListOf<Tile>()
        for (x in -radius..radius) {
            for (z in -radius..radius) {
                if (x in 0 until centreWidth && z in 0 until centreLength) {
                    continue
                }
                tiles.add(centre.transform(x, z))
            }
        }
        val filtered = tiles.filter { tile -> !collision.isClipped(tile) }
        if (filtered.isNotEmpty()) {
            return filtered.random()
        }
        return null
    }

    fun queue(logic: suspend QueueTask.(CoroutineScope) -> Unit) {
        queues.queue(this, coroutineDispatcher, TaskPriority.STANDARD, logic)
    }

    fun executePlugin(
        ctx: Any,
        logic: (Plugin).() -> Unit,
    ) {
        val plugin = Plugin(ctx)
        logic(plugin)
    }

    /** A second examine line for [npc], set by a plugin (N423: "This pet has been upgraded with a ..." - for every player), or null. */
    @Volatile
    var npcExamineExtra: ((npc: gg.rsmod.game.model.entity.Npc) -> String?)? = null

    /** N436: a second examine line for an item, per player (the bound burden trinket of an "Upgraded" pet item); null = none. */
    var itemExamineExtra: ((player: Player, item: Int) -> String?)? = null

    @Volatile
    var itemExaminePrice: ((player: Player, item: Int, quantity: Int) -> String?)? = null

    fun sendExamine(
        p: Player,
        id: Int,
        type: ExamineEntityType,
    ) = sendExamine(p, id, type, 1)

    fun sendExamine(
        p: Player,
        id: Int,
        type: ExamineEntityType,
        quantity: Int,
    ) {
        try {
            val examine =
                when (type) {
                    ExamineEntityType.ITEM -> definitions.get(ItemDef::class.java, id).examine
                    ExamineEntityType.NPC -> definitions.get(NpcDef::class.java, id).examine
                    ExamineEntityType.OBJECT -> definitions.get(ObjectDef::class.java, id).examine
                }

            val interactive =
                when (type) {
                    ExamineEntityType.OBJECT -> definitions.get(ObjectDef::class.java, id).interactive
                    else -> null
                }
            val solid =
                when (type) {
                    ExamineEntityType.OBJECT -> definitions.get(ObjectDef::class.java, id).solid
                    else -> null
                }
            if (examine != null) {
                val extension = if (devContext.debugExamines) " ($id)" else ""
                val description = if (type == ExamineEntityType.ITEM && quantity >= 100_000) {
                    val name = definitions.get(ItemDef::class.java, id).name
                    "${String.format(java.util.Locale.US, "%,d", quantity)} x $name."
                } else {
                    examine
                }
                p.writeMessage(description + extension)
                if (type == ExamineEntityType.ITEM) {
                    itemExamineExtra?.invoke(p, id)?.let { p.writeMessage(it) }
                    itemExaminePrice?.invoke(p, id, quantity)?.let { p.writeMessage(it) }
                }
                p.writeConsoleMessage(
                    "Object Definition id: $id, type: $type, interactive: $interactive, solid: $solid",
                )
            } else {
                logger.warn { "No examine info found for entity [type: $type, id: $id, interactive: $interactive, solid: $solid]" }
            }
        } catch (ex: Exception) {
            logger.error { "Error when sending examine: ${ex.message}" }
        }
    }

    fun setNpcDefaults(npc: Npc) {
        val combatDef = plugins.npcCombatDefs.getOrDefault(npc.id, null) ?: NpcCombatDef.DEFAULT
        npc.combatDef = combatDef

        npc.combatDef.bonuses.forEachIndexed { index, bonus -> npc.equipmentBonuses[index] = bonus }
        npc.respawns = npc.respawnOverride ?: (combatDef.respawnDelay > 0)

        npc.setCurrentLifepoints(npc.combatDef.lifepoints)
        combatDef.stats.forEachIndexed { index, level ->
            npc.stats.setMaxLevel(index, level)
            npc.stats.setCurrentLevel(index, level)
        }
    }

    fun characterExists(username: String): Boolean {
        if (jsonPlayerSerializer == null) {
            jsonPlayerSerializer = getService(JsonPlayerSerializer::class.java)
        }

        return jsonPlayerSerializer!!.characterExists(username.lowercase())
    }

    /**
     * Creates a temporary instance of the given instance for the provided player
     */
    fun createTemporaryInstance(
        owner: Player,
        regionId: Int,
        exitTile: Tile = gameContext.home,
    ): InstancedMap? {
        val baseX = (regionId shr 8 and 0xFF) shl 6
        val baseZ = (regionId and 0xFF) shl 6

        val bottomLeftTile = Tile(baseX, baseZ)
        val topRightTile = Tile(baseX + 63, baseZ + 63)

        val areaToCopy =
            Area(
                bottomLeftTile.x,
                bottomLeftTile.z,
                topRightTile.x + 8,
                topRightTile.z + 8,
            )
        val instancedChunkSet = generateInstanceChunkSet(areaToCopy)
        val instancedMapConfigurationBuilder = InstancedMapConfiguration.Builder()
        instancedMapConfigurationBuilder.addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT)
        instancedMapConfigurationBuilder.setOwner(owner.uid)
        instancedMapConfigurationBuilder.setExitTile(exitTile)
        val instancedMapConfiguration = instancedMapConfigurationBuilder.build()
        val instance = instanceAllocator.allocate(this, instancedChunkSet, instancedMapConfiguration)

        return instance
    }

    private fun generateInstanceChunkSet(mainMapArea: Area): InstancedChunkSet {
        val numChunksX = (mainMapArea.topRightX - mainMapArea.bottomLeftX) / 8
        val numChunksZ = (mainMapArea.topRightZ - mainMapArea.bottomLeftZ) / 8
        val instanceChunkSet = InstancedChunkSet.Builder()
        for (x in (0 until numChunksX)) {
            for (z in (0 until numChunksZ)) {
                for (height in 0..3) {
                    instanceChunkSet.set(
                        chunkX = (x),
                        chunkZ = (z),
                        height = (height),
                        rot = 0,
                        copy =
                            Tile(
                                x = (mainMapArea.bottomLeftX + (x * 8)),
                                z = (mainMapArea.bottomLeftZ + (z * 8)),
                                height = (height),
                            ),
                    )
                }
            }
        }
        return instanceChunkSet.build()
    }

    /**
     * Gets the first service that can be found which meets the criteria of:
     *
     * When [searchSubclasses] is true: the service class must be assignable to the [type].
     * When [searchSubclasses] is false: the service class must be equal to the [type].
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Service> getService(
        type: Class<out T>,
        searchSubclasses: Boolean = false,
    ): T? {
        if (searchSubclasses) {
            return services.firstOrNull { type.isAssignableFrom(it::class.java) } as T?
        }
        return services.firstOrNull { it::class.java == type } as T?
    }

    /**
     * Loads all the services listed on our game properties file.
     */
    internal fun loadServices(
        server: Server,
        gameProperties: ServerProperties,
    ) {
        val stopwatch = Stopwatch.createUnstarted()
        val foundServices = gameProperties.get<ArrayList<Any>>("services")!!
        foundServices.forEach { s ->
            val values = s as LinkedHashMap<*, *>
            val className = values["class"] as String
            val clazz = Class.forName(className).asSubclass(Service::class.java)!!
            val service = clazz.getDeclaredConstructor().newInstance()

            val properties = hashMapOf<String, Any>()
            values.filterKeys { it != "class" }.forEach { key, value ->
                properties[key as String] = value
            }

            stopwatch.reset().start()
            service.init(server, this, ServerProperties().loadMap(properties))
            stopwatch.stop()

            services.add(service)
            logger.info(
                "Initiated service '{}' in {}ms.",
                service.javaClass.simpleName,
                stopwatch.elapsed(TimeUnit.MILLISECONDS),
            )
        }
        services.forEach { s -> s.postLoad(server, this) }
        logger.info("Loaded {} game services.", services.size)
    }

    /**
     * Load the external [UpdateBlockSet] data.
     */
    internal fun loadUpdateBlocks(blocksFile: File) {
        val properties = ServerProperties().loadYaml(blocksFile)

        if (properties.has("players")) {
            playerUpdateBlocks.load(properties.extract("players"))
        }

        if (properties.has("npcs")) {
            npcUpdateBlocks.load(properties.extract("npcs"))
        }
    }

    /**
     * Invoke network related logic for all services.
     */
    internal fun bindServices(server: Server) {
        services.forEach { it.bindNet(server, this) }
    }

    /**
     * Audit finding 16: [Service.terminate] ("Called when the server is shutting off") was
     * declared but never invoked anywhere - a forced stop reached the JVM with no shutdown
     * path at all. Mirrors [loadServices]/[bindServices]'s own forEach pattern so any service
     * can now rely on its `terminate` actually running. Called from [Launcher]'s shutdown hook.
     */
    internal fun terminateServices(server: Server) {
        services.forEach { it.terminate(server, this) }
    }

    companion object : KLogging() {
        /**
         * If the [rebootTimer] is active and is less than this value, we will
         * begin to reject any log-in.
         */
        const val REJECT_LOGIN_REBOOT_THRESHOLD = 50
    }
}
