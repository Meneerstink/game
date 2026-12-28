package gg.rsmod.game.model.entity

import gg.rsmod.game.action.NpcDeathAction
import gg.rsmod.game.action.PlayerDeathAction
import gg.rsmod.game.event.Event
import gg.rsmod.game.message.impl.SetMapFlagMessage
import gg.rsmod.game.model.*
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.combat.DamageMap
import gg.rsmod.game.model.path.FutureRoute
import gg.rsmod.game.model.path.PathFindingStrategy
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.Route
import gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy
import gg.rsmod.game.model.path.strategy.SimplePathFindingStrategy
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.QueueTaskSet
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.queue.impl.PawnQueueTaskSet
import gg.rsmod.game.model.region.Chunk
import gg.rsmod.game.model.timer.*
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.game.sync.block.UpdateBlockBuffer
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.game.task.rethrowIfFatal
import kotlinx.coroutines.CoroutineScope
import mu.KotlinLogging
import java.lang.ref.WeakReference
import java.util.*

/** Audit T-02: failures in timer plugins and hit actions are logged here instead of aborting the pawn's cycle. */
private val pawnCycleLogger = KotlinLogging.logger("gg.rsmod.game.model.entity.Pawn")

/**
 * A controllable character in the world that is used by something, or someone,
 * for their own purpose.
 *
 * @author Tom <rspsmods@gmail.com>
 */
abstract class Pawn(
    val world: World,
) : Entity() {
    /**
     * The index assigned when this [Pawn] is successfully added to a [PawnList].
     */
    var index = -1

    /**
     * @see UpdateBlockBuffer
     */
    internal var blockBuffer = UpdateBlockBuffer()

    /** The face-pawn index the next update block will carry (-1 = none); read-only, for diagnostics such as `guardinfo`. */
    val facePawnIndex: Int
        get() = blockBuffer.facePawnIndex

    /**
     * The 3D [Tile] that this pawn was standing on, in the last game cycle.
     */
    internal var lastTile: Tile? = null

    /** The tile the client was told after the last update (set only by the post-sync task); [lastTile] must equal it. */
    internal var clientDrawnTile: Tile? = null

    /** How many updates were based on a tile the client did not draw (ROOT_CAUSES #147); must stay 0. Conformance checks every bot. */
    var clientDesyncs = 0
        internal set

    /**
     * Where the pawn was when its current transit began: a forced movement (agility shortcut, tunnel, knockback) puts the
     * server tile on the destination at once while the client still slides there, and an obstacle ([obstacleUntilUnlocked])
     * keeps the player on the near side until it is finished. Null when no transit runs.
     */
    var transitOrigin: Tile? = null

    /** The cycle at which the current forced movement has visibly arrived. */
    var transitUntilCycle = 0

    /** True while a whole obstacle (several forced moves under one full lock) counts as one transit. */
    var obstacleUntilUnlocked = false

    /** True while a forced movement is still sliding on the client, or an obstacle still holds its lock. */
    fun inTransit(): Boolean {
        if (transitOrigin == null) return false
        if (world.currentCycle < transitUntilCycle) return true
        if (obstacleUntilUnlocked && lock != gg.rsmod.game.model.LockState.NONE) return true
        transitOrigin = null
        obstacleUntilUnlocked = false
        return false
    }

    /** Starts (or continues) a transit from the current tile that visibly lasts [cycles] game cycles. */
    fun beginTransit(cycles: Int) {
        val obstacle = obstacleUntilUnlocked
        if (!inTransit()) {
            transitOrigin = Tile(tile)
            obstacleUntilUnlocked = obstacle
        }
        transitUntilCycle = maxOf(transitUntilCycle, world.currentCycle + cycles)
    }

    /**
     * The last tile that was set for the pawn's [gg.rsmod.game.model.region.Chunk].
     */
    internal var lastChunkTile: Tile? = null

    /**
     * Whether or not this pawn can be teleported this game cycle.
     */
    internal var moved = false

    /**
     * @see [MovementQueue]
     */
    val movementQueue by lazy { MovementQueue(this) }

    /**
     * The current directions that this pawn is moving.
     */
    internal var steps: MovementQueue.StepDirection? = null

    /** The game cycle of this pawn's last walk / run step (MovementQueue); a forced move right after it gets a phase-1 lead (SlideTiming). */
    var lastStepCycle = Int.MIN_VALUE / 2

    /**
     * PATHING-DONORS deel 1: the tile this pawn last stepped OFF (for a run step the tile in between). OSRS Follow walks the
     * follower onto this tile every tick (Wiki Pathfinding "Following"; Darkan Entity.getTileBehind). Not reset on a teleport:
     * a reader checks that it is still next to the pawn.
     */
    var previousStepTile: Tile? = null

    /**
     * N245/N448: the pawn whose edge (or reach) this pawn's queued steps walk to - set by [gg.rsmod.game.action.PawnPathAction.walkTo]
     * and a follower's route, dropped by any other path, [stopMovement] and a teleport. Checked right before the pawn moves
     * ([gg.rsmod.game.action.PawnPathAction.beforeStep]): in reach = stop, target moved = route again to where it stands NOW.
     */
    var approach: gg.rsmod.game.action.PawnPathAction.Approach? = null

    /**
     * The last [Direction] this pawn was facing.
     */
    internal var lastFacingDirection: Direction = Direction.SOUTH

    /**
     * A public getter property for [lastFacingDirection].
     */
    val faceDirection: Direction
        get() = lastFacingDirection

    /**
     * Sets the direction a player who first sees this pawn gets in the add-npc segment. Plugins
     * that spawn a standing npc outside `spawn_npc` (Skully, the store npcs) use it so the npc
     * never shows the default SOUTH facing to late viewers.
     */
    fun setSpawnFacing(direction: Direction) {
        lastFacingDirection = direction
    }

    /**
     * The current [LockState] which filters what actions this pawn can perform.
     */
    var lock = LockState.NONE
        set(value) {
            val wasLocked = field != LockState.NONE
            field = value
            // RCV-012 B11: a player's lock belongs to the queue task that set it (see QueueTaskSet.onLockChanged).
            if (this is Player) {
                queues.onLockChanged(value != LockState.NONE)
                // Owner priority #1 2026-10-03: a lock marks an action in progress; its end ends the looping animation that
                // action started (a climb, a crawl), whichever way the lock goes - task end, interrupt, death, logout - so the
                // client never keeps the body on the spot while the server walks on (resetLoopingAnimation).
                if (wasLocked && value == LockState.NONE) {
                    resetLoopingAnimation()
                }
            }
        }

    /**
     * Optional hook invoked right before a pending [Hit] is applied to this pawn, allowing
     * content to alter the hitmarks (damage caps, immunity phases, damage redirection).
     */
    var hitModifier: ((Hit) -> Unit)? = null

    /**
     * The attributes attached to the pawn.
     *
     * @see AttributeMap
     */
    val attr = AttributeMap()

    /**
     * The timers attached to the pawn.
     *
     * @see TimerMap
     */
    val timers = TimerMap()

    /** Monotonic action marker for interruptible content, including actions which do not change any items. */
    var actionRevision: Long = 0
        private set

    fun recordAction() {
        actionRevision++
    }

    internal val queues: QueueTaskSet =
        PawnQueueTaskSet().also { set ->
            if (this is Player) {
                // The end of a locked action (an obstacle, a climb) also ends the looping animation it started: the lock
                // setter resets it on every locked -> NONE transition (owner priority #1 2026-10-03).
                set.releaseLock = { lock = LockState.NONE }
            }
        }

    /** The death task is under way: nothing that waits for a click may be queued in front of it. */
    val hasDeathTask: Boolean get() = queues.hasDeathTask

    /**
     * The equipment bonus for the pawn.
     */
    val equipmentBonuses = IntArray(18)

    /**
     * The current prayer icon that the pawn has active.
     */
    var prayerIcon = -1

    /**
     * Transmog is the action of turning into an npc. This value is equal to the
     * npc id of the npc you want to turn into, visually.
     */
    private var transmogId = -1

    /**
     * A list of pending [Hit]s.
     */
    private val pendingHits = mutableListOf<Hit>()

    /**
     * A [DamageMap] to keep track of who has dealt damage to this pawn. Audit T-12: hits are stamped
     * with the game cycle, so its time windows count ticks.
     */
    val damageMap = DamageMap { world.currentCycle }

    /**
     * A flag which indicates if this pawn is visible to players in the world.
     *
     * A player's own client reads it from the appearance block ("hidden" byte, PlayerUpdateBlockSegment), so a change
     * re-sends the appearance - as Darkan's Appearance.setHidden regenerates the appearance data. Without it the
     * player stayed invisible to themselves after the new-player tour (2026-10-08) until the next appearance change.
     */
    /** While true a hit to 0 lifepoints starts no death (a cutscene plays its own); see the hit processing. */
    var scriptedDeath = false

    /** Runs as a hit takes the last lifepoint; true = the death is prevented (it must have restored the lifepoints). */
    var preventDeath: (() -> Boolean)? = null

    var invisible = false
        set(value) {
            if (field == value) return
            field = value
            if (entityType.isPlayer) addBlock(UpdateBlockType.APPEARANCE)
        }

    /**
     * A flag which indicates if this pawn has teleported.
     */
    var teleported = false

    /**
     * The [FutureRoute] for the pawn, if any.
     * @see createPathFindingStrategy
     */
    private var futureRoute: FutureRoute? = null

    var walkMask = 0

    /**
     * Audit T-13: the game cycle until which the last animation is protected from a non-priority
     * animation (a block animation must not replace an attack animation from the same tick). It was
     * `currentTimeMillis() + ticks`, a window of a few milliseconds.
     */
    internal var lastAnimation = 0

    /**
     * Handles logic before any synchronization tasks are executed.
     */
    abstract fun cycle()

    open fun isDead(): Boolean = getCurrentLifepoints() == 0

    fun isAlive(): Boolean = !isDead()

    abstract fun isRunning(): Boolean

    abstract fun getSize(): Int

    abstract fun getCurrentLifepoints(): Int

    abstract fun getMaximumLifepoints(): Int

    abstract fun setCurrentLifepoints(level: Int)

    abstract fun addBlock(block: UpdateBlockType)

    abstract fun hasBlock(block: UpdateBlockType): Boolean

    /**
     * Lock the pawn to the default [LockState.FULL] state.
     */
    fun lock() {
        lock = LockState.FULL
    }

    /**
     * Unlock the pawn and set it to [LockState.NONE] state.
     */
    fun unlock() {
        lock = LockState.NONE
    }

    /**
     * Checks if the pawn has any lock state set.
     */
    fun isLocked(): Boolean = lock != LockState.NONE

    fun getTransmogId(): Int = transmogId

    fun setTransmogId(transmogId: Int) {
        this.transmogId = transmogId
        addBlock(UpdateBlockType.APPEARANCE)
    }

    fun hasMoveDestination(): Boolean = futureRoute != null || movementQueue.hasDestination()

    fun stopMovement(cancelPendingRoute: Boolean = false) {
        if (cancelPendingRoute) {
            futureRoute?.strategy?.cancel = true
            futureRoute = null
        }
        if (this is Player) {
            write(SetMapFlagMessage(255, 255))
        }
        movementQueue.clear()
        approach = null
    }

    fun getCentreTile(): Tile = tile.transform(getSize() shr 1, getSize() shr 1)

    /**
     * Gets the tile the pawn is currently facing towards.
     */
    // Credits: Kris#1337
    fun getFrontFacingTile(
        target: Tile,
        offset: Int = 0,
    ): Tile {
        val size = (getSize() shr 1)
        val centre = getCentreTile()

        val granularity = 2048
        val lutFactor = (granularity / (Math.PI * 2)) // Lookup table factor

        val theta = Math.atan2((target.z - centre.z).toDouble(), (target.x - centre.x).toDouble())
        var angle = Math.toDegrees((((theta * lutFactor).toInt() + offset) and (granularity - 1)) / lutFactor)
        if (angle < 0) {
            angle += 360
        }
        angle = Math.toRadians(angle)

        val tx = Math.round(centre.x + (size * Math.cos(angle))).toInt()
        val tz = Math.round(centre.z + (size * Math.sin(angle))).toInt()
        return Tile(tx, tz, tile.height)
    }

    /**
     * Alias for [getFrontFacingTile] using a [Pawn] as the target tile.
     */
    fun getFrontFacingTile(
        target: Pawn,
        offset: Int = 0,
    ): Tile = getFrontFacingTile(target.getCentreTile(), offset)

    /**
     * Initiate combat with [target].
     */
    fun attack(
        target: Pawn,
        notifyRefusal: Boolean = true,
    ) {
        val tracedAttack = GearTrace.intent(this, target, if (notifyRefusal) "attack-request" else "auto-retaliate")
        if (isAlive() && !invisible) {
            // Audit finding 13 (R14.26): refuse the whole attack (either direction) if a
            // registered plugin blocks it - see PluginRepository.canAttack's doc comment.
            // [notifyRefusal] is false for automatic attacks (auto-retaliate), so a refusing hook stays silent.
            if (!world.plugins.canAttack(this, target, notifyRefusal)) {
                if (gg.rsmod.game.model.BreachTrace.active() &&
                    (this is Player || (this is Npc && gg.rsmod.game.model.BreachTrace.watches(this.id)) || (target is Npc && gg.rsmod.game.model.BreachTrace.watches(target.id)))
                ) {
                    gg.rsmod.game.model.BreachTrace.log("attack.refused") {
                        "attacker=${(this as? Player)?.username ?: this.toString()} target=${(target as? Player)?.username ?: target.toString()} by=can_attack-plugin"
                    }
                }
                GearTrace.refusal(this, target, tracedAttack, "attack-rule")
                return
            }

            resetInteractions()
            interruptQueues()

            if (this is Npc && gg.rsmod.game.model.BreachTrace.watches(this.id)) {
                val old = attr[COMBAT_TARGET_FOCUS_ATTR]?.get()
                gg.rsmod.game.model.BreachTrace.log("target.set") {
                    "npc=${(this as Npc).id}#$index old=${(old as? Player)?.username ?: old?.toString() ?: "-"} new=${(target as? Player)?.username ?: target.toString()} " +
                        "caller=${Thread.currentThread().stackTrace.drop(2).firstOrNull { !it.className.startsWith("gg.rsmod.game.model.entity.Pawn") }?.let { "${it.fileName}:${it.lineNumber}" }}"
                }
            }
            attr[COMBAT_TARGET_FOCUS_ATTR] = WeakReference(target)

            /*
             * Players always have the default combat, and npcs will use default
             * combat <strong>unless</strong> they have a custom npc combat plugin
             * bound to their npc id.
             */
            if (entityType.isPlayer || this is Npc && !world.plugins.executeNpcCombat(this)) {
                world.plugins.executeCombat(this)
            }
        } else {
            GearTrace.refusal(this, target, tracedAttack, "dead or invisible")
        }
    }

    fun addHit(hit: Hit) {
        if (this is Player && attr[PHOTO_ACTOR_ATTR] != true) {
            val source = hit.source
            val npcTarget = (source as? Npc)?.attr?.get(COMBAT_TARGET_FOCUS_ATTR)?.get()
            // A monster focused on an actor can splash the scene, without hurting the director or bystanders.
            if (source?.attr?.get(PHOTO_ACTOR_ATTR) == true || npcTarget?.attr?.get(PHOTO_ACTOR_ATTR) == true) return
        }
        hit.gearAction = GearTrace.current()
        GearTrace.event(hit.gearAction, "HIT_QUEUED", this) { "delay=${hit.damageDelay} clientDelay=${hit.clientDelay} splats=${hit.hitmarks}" }
        pendingHits.add(hit)
        if (this is Player && gg.rsmod.game.model.BreachTrace.active()) {
            // Breach conformance trace: every hit a player receives (burn, explosion, stings, flies, specials ...) with its source.
            gg.rsmod.game.model.BreachTrace.log("player.hit") {
                val caller = Thread.currentThread().stackTrace.drop(2).firstOrNull { f -> !f.className.startsWith("gg.rsmod.game.model.entity") && !f.className.contains("PawnExt") }
                "player=${(this as Player).username} damage=${hit.hitmarks.joinToString("+") { "${it.damage}" }} delay=${hit.damageDelay} source=${caller?.fileName}:${caller?.lineNumber}"
            }
        }
        // Audit X-10: every hit a player receives - whatever its source (npc scripts, recoil, burn, poison) - holds a
        // disconnected body in the world until at least LOGOUT_HOLD_AFTER_HIT ticks after the hit lands.
        if (this is Player) {
            val hold = hit.damageDelay + LOGOUT_HOLD_AFTER_HIT
            if (!timers.has(DEADMAN_LOGOUT_TIMER) || timers[DEADMAN_LOGOUT_TIMER] < hold) {
                timers[DEADMAN_LOGOUT_TIMER] = hold
            }
        }
    }

    /** Hits already on their way land together no sooner than [ticks] from now (Zulrah under water). */
    fun holdHits(ticks: Int) = pendingHits.forEach { it.damageDelay = maxOf(it.damageDelay, ticks) }

    fun clearHits() {
        pendingHits.forEach { GearTrace.event(it.gearAction, "HIT_CLEARED", this) { "clearHits" } }
        pendingHits.clear()
    }

    /**
     * Handle a single cycle for [timers].
     *
     * Audit T-02: each expired timer's plugin runs in its own try/catch and the timer is removed in
     * `finally` unless it was re-armed. A throwing plugin used to leave its timer at zero, so it fired
     * again every tick, and the exception skipped the rest of the pawn's cycle - [hitsCycle] included, so
     * that pawn took no damage until it relogged or respawned. Timing is unchanged.
     */
    fun timerCycle() {
        // Most pawns have no timers. Avoid creating a HashMap iterator for every idle NPC.
        if (!timers.isNotEmpty) return
        cycleTimerMap(
            timers,
            fire = { key ->
                if (key == RESET_PAWN_FACING_TIMER) {
                    resetFacePawn()
                    // A placed npc turns back to its chosen rotation after a talk (Npc.homeFacing, SPELER-20261204-1).
                    (this as? Npc)?.homeFacing?.let { faceTile(tile.step(it)) }
                } else {
                    world.plugins.executeTimer(this, key)
                }
            },
            onFailure = { key, error ->
                pawnCycleLogger.error(error) { "Error in timer $key of $this; the timer was removed." }
            },
        )
    }

    /**
     * Handle a single cycle for [pendingHits].
     */
    fun hitsCycle() {
        // Most NPCs have no pending hit on a given tick. Avoid allocating a snapshot for each
        // idle NPC; the reentrant-hit protection below is only needed when there is work.
        if (pendingHits.isEmpty()) return
        // Iterate a snapshot rather than pendingHits itself: hit.actions (Deflect/Vengeance/Ring
        // of recoil and any future "on damage dealt/taken" hook - see
        // gg.rsmod.plugins.content.combat.PawnExt.dealHit and DamageResponse.kt) can, in general,
        // call addHit() again on this same pawn while its own actions are still running. That is
        // a same-tick reentrant write into pendingHits while a *live* Iterator over it is active,
        // which threw ConcurrentModificationException and broke this pawn's cycle (and every
        // later pawn's, since GameService.cycle stops the whole task on an uncaught exception)
        // for the rest of that tick. A hit added mid-cycle this way is simply picked up on the
        // pawn's next cycle instead - at most one tick later, never dropped - rather than
        // crashing the loop.
        val hitsToProcess = ArrayList(pendingHits)
        processing@ for (hit in hitsToProcess) {
            if (isDead()) {
                break
            }
            if (hit !in pendingHits) {
                // Already resolved (and removed) earlier in this same cycle - defensive only,
                // should not normally happen since each hit in the snapshot is only visited once.
                continue
            }

            // A damage stall (Shove stun, DAMAGE_STALL_TIMER) holds every hit like a delaying lock; they land together when it ends.
            if (lock.delaysDamage() || timers.has(gg.rsmod.game.model.timer.DAMAGE_STALL_TIMER)) {
                hit.damageDelay = Math.max(0, hit.damageDelay - 1)
                continue
            }

            if (hit.damageDelay-- == 0) {
                if (!hit.cancelCondition()) {
                    hitModifier?.invoke(hit)
                    if (hit.hitmarks.any { it.damage >= 0 }) {
                        recordAction()
                        hit.source?.recordAction()
                    }
                    blockBuffer.hits.add(hit)
                    addBlock(UpdateBlockType.HITMARK)

                    for (hitmark in hit.hitmarks) {
                        val hp = getCurrentLifepoints()
                        if (this is Npc && hit.source?.attr?.get(PHOTO_ACTOR_ATTR) == true) {
                            // Photography can show damage without completing the encounter or generating rewards.
                            hitmark.damage = minOf(hitmark.damage, (hp - 1).coerceAtLeast(0))
                        }
                        if (hitmark.damage > hp) {
                            // PvP splats show the full damage above the remaining lifepoints (OSRS 2016); the damage dealt stays capped.
                            if (entityType.isPlayer && hit.source?.entityType?.isPlayer == true) hitmark.shownDamage = hitmark.damage
                            hitmark.damage = hp
                        }
                        /*
                         * Only lower the pawn's hp if they do not have infinite
                         * health enabled.
                         */
                        if (INFINITE_VARS_STORAGE.get(this, InfiniteVarsType.HP) == 0) {
                            setCurrentLifepoints(hp - hitmark.damage)
                        }
                        /*
                         * If the pawn has less than or equal to 0 health,
                         * terminate all queues and begin the death logic.
                         */
                        GearTrace.event(hit.gearAction, "IMPACT", this, hit.source) {
                            "type=${hitmark.type} damage=${hitmark.damage} shown=${hitmark.shownDamage} hpBefore=$hp hpAfter=${getCurrentLifepoints()}"
                        }
                        if (getCurrentLifepoints() <= 0) {
                            invokeHitActions(hit)
                            // A scripted death (the new-player intro's guard scene): the hit takes the bar to 0, the scene plays
                            // the death look itself and restores the lifepoints - no real death, nothing lost.
                            if (scriptedDeath) {
                                pendingHits.remove(hit)
                                break@processing
                            }
                            if (preventDeath?.invoke() == true && !isDead()) {
                                pendingHits.remove(hit)
                                break@processing
                            }
                            if (entityType.isPlayer) {
                                executePlugin(PlayerDeathAction.deathPlugin)
                            } else {
                                executePlugin(NpcDeathAction.deathPlugin)
                            }
                            pendingHits.remove(hit)
                            break@processing
                        }
                    }
                    invokeHitActions(hit)
                } else {
                    GearTrace.event(hit.gearAction, "HIT_CANCELLED", this, hit.source) { "cancel predicate" }
                }
                pendingHits.remove(hit)
            }
        }
        if (isDead() && pendingHits.isNotEmpty()) {
            clearHits()
        }
    }

    /**
     * Audit T-02: a failing hit action (recoil, vengeance, a special attack's effect) is logged and
     * isolated to its own hit; the damage has already been applied and the pawn's other pending hits,
     * and the death plugin for a killing hit, still run.
     */
    private fun invokeHitActions(hit: Hit) {
        try {
            GearTrace.within(hit.gearAction) { hit.invokeActions() }
        } catch (e: Throwable) {
            e.rethrowIfFatal()
            pawnCycleLogger.error(e) { "Error in a hit action on $this; the hit itself was applied." }
        }
    }

    /**
     * Handle the [futureRoute] if necessary.
     */
    fun handleFutureRoute() {
        if (futureRoute?.completed == true && futureRoute?.strategy?.cancel == false) {
            val futureRoute = futureRoute!!
            walkPath(futureRoute.route.path, futureRoute.stepType, futureRoute.detectCollision)
            this.futureRoute = null
        }
    }

    /**
     * Walk to all the tiles specified in our [path] queue, using [stepType] as
     * the [MovementQueue.StepType].
     */
    fun walkPath(
        path: Queue<Tile>,
        stepType: MovementQueue.StepType,
        detectCollision: Boolean,
    ) {
        approach = null
        if (path.isEmpty()) {
            if (this is Player) {
                write(SetMapFlagMessage(255, 255))
            }
            return
        }

        attr[gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR]?.let { reason ->
            if (this is Player) writeMessage(reason)
            return
        }

        if (timers.has(FROZEN_TIMER)) {
            if (this is Player) {
                writeMessage(MAGIC_STOPS_YOU_FROM_MOVING)
            }
            return
        }

        if (timers.has(STUN_TIMER)) {
            return
        }

        movementQueue.clear()
        // A collision-free walk of a player is a crossing: the whole path is judged before it is walked (SceneryCrossing, E17/OB7).
        if (!detectCollision && this is Player) judgeCrossing(listOf(Tile(tile)) + path.toList(), "walk")
        var tail: Tile? = null
        var next = path.poll()
        while (next != null) {
            movementQueue.addStep(next, stepType, detectCollision)
            val poll = path.poll()
            if (poll == null) {
                tail = next
            }
            next = poll
        }

        /*
         * If the tail is null (should never be unless we mess with code above), or
         * if the tail is the tile we're standing on, then we don't have to move at all!
         */
        if (tail == null || tail.sameAs(tile)) {
            if (this is Player) {
                write(SetMapFlagMessage(255, 255))
            }
            movementQueue.clear()
            return
        }

        if (this is Player && lastKnownRegionBase != null) {
            write(SetMapFlagMessage(tail.x - lastKnownRegionBase!!.x, tail.z - lastKnownRegionBase!!.z))
        }
    }

    fun walkTo(
        tile: Tile,
        stepType: MovementQueue.StepType = MovementQueue.StepType.NORMAL,
        detectCollision: Boolean = true,
    ) = walkTo(tile.x, tile.z, stepType, detectCollision)

    fun walkTo(
        x: Int,
        z: Int,
        stepType: MovementQueue.StepType = MovementQueue.StepType.NORMAL,
        detectCollision: Boolean = true,
        /** PATHING-DONORS deel 2: a map click walks at most this many waypoints (OSRS 25); null = the whole route. */
        maxTurns: Int? = null,
    ) {
        /*
         * Already standing on requested destination.
         */
        if (tile.x == x && tile.z == z) {
            return
        }

        attr[gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR]?.let { reason ->
            if (this is Player) writeMessage(reason)
            return
        }

        if (timers.has(FROZEN_TIMER)) {
            if (this is Player) {
                writeMessage(MAGIC_STOPS_YOU_FROM_MOVING)
            }
            return
        }

        if (timers.has(STUN_TIMER)) {
            return
        }

        val multiThread = world.multiThreadPathFinding
        val request = PathRequest.createWalkRequest(this, x, z, projectile = false, detectCollision = detectCollision)
        val strategy = createPathFindingStrategy(copyChunks = multiThread)

        /*
         * When using multi-thread path-finding, the [PathRequest.createWalkRequest]
         * must have the [tile] in sync with the game-thread, so we need to make sure
         * that in this cycle, the pawn's [tile] does not change. The easiest way to
         * do this is by clearing their movement queue. Though it can cause weird
         */
        if (multiThread) {
            movementQueue.clear()
        }
        futureRoute?.strategy?.cancel = true

        if (multiThread) {
            futureRoute = FutureRoute.of(strategy, request, stepType, detectCollision)
        } else {
            val route = strategy.calculateRoute(request)
            val path = if (maxTurns != null) BFSPathFindingStrategy.limitTurns(Tile(tile), route.path, maxTurns) else route.path
            walkPath(path, stepType, detectCollision)
        }
    }

    suspend fun walkTo(
        it: QueueTask,
        tile: Tile,
        stepType: MovementQueue.StepType = MovementQueue.StepType.NORMAL,
        detectCollision: Boolean = true,
    ) = walkTo(it, tile.x, tile.z, stepType, detectCollision)

    suspend fun walkTo(
        it: QueueTask,
        x: Int,
        z: Int,
        stepType: MovementQueue.StepType = MovementQueue.StepType.NORMAL,
        detectCollision: Boolean = true,
    ): Route {
        /*
         * Already standing on requested destination.
         */
        if (tile.x == x && tile.z == z) {
            return Route(EMPTY_TILE_DEQUE, success = true, tail = Tile(tile))
        }
        val multiThread = world.multiThreadPathFinding
        val request = PathRequest.createWalkRequest(this, x, z, projectile = false, detectCollision = detectCollision)
        val strategy = createPathFindingStrategy(copyChunks = multiThread)

        movementQueue.clear()
        futureRoute?.strategy?.cancel = true

        if (multiThread) {
            futureRoute = FutureRoute.of(strategy, request, stepType, detectCollision)
            while (!futureRoute!!.completed) {
                it.wait(1)
            }
            return futureRoute!!.route
        }

        val route = strategy.calculateRoute(request)
        walkPath(route.path, stepType, detectCollision)
        return route
    }

    /** The world cycle of this pawn's last [teleportTo] (a real teleport, not forced movement); -1 = never. */
    var lastTeleportCycle = -1

    fun teleportTo(
        x: Int,
        z: Int,
        height: Int = 0,
    ) {
        val from = tile
        lastTeleportCycle = world.currentCycle
        moved = true
        blockBuffer.teleport = true
        tile = Tile(x, z, height)
        movementQueue.clear()
        addMovementBlocks()
        traceArrival(from, "teleport")
    }

    fun teleportTo(tile: Tile) {
        teleportTo(tile.x, tile.z, tile.height)
    }

    fun teleportNpc(
        x: Int,
        z: Int,
        height: Int = 0,
    ) {
        moved = true
        teleported = true
        invisible = true
        blockBuffer.teleport = true
        tile = Tile(x, z, height)
        movementQueue.clear()
        approach = null
        (this as? Npc)?.reRegisterChunk()
    }

    fun teleportNpc(tile: Tile) {
        teleportNpc(tile.x, tile.z, tile.height)
    }

    fun moveTo(
        x: Int,
        z: Int,
        height: Int = 0,
    ) {
        if (this is Player && gg.rsmod.game.model.MoveGate.teleport?.invoke(this, Tile(x, z, height)) == true) {
            return
        }
        val from = tile
        moved = true
        blockBuffer.teleport = !tile.isWithinRadius(x, z, height, Player.NORMAL_VIEW_DISTANCE)
        tile = Tile(x, z, height)
        movementQueue.clear()
        approach = null
        (this as? Npc)?.reRegisterChunk()
        addMovementBlocks()
        traceArrival(from, "moveTo")
    }

    /**
     * Debug toolkit (TRACES.md): every forced move of a player (teleports, stairs, ladders, agility, knockbacks, death) is traced
     * with the code that moved him, and a destination where he cannot step in any direction is a PROBLEM (ROOT_CAUSES #42, #77).
     */
    private fun traceArrival(
        from: Tile,
        how: String,
    ) {
        if (this !is Player || !gg.rsmod.game.model.Trace.enabled(gg.rsmod.game.model.Trace.Cat.NPCPATH)) return
        val to = tile
        val caller = Throwable().stackTrace.firstOrNull { !it.className.startsWith("gg.rsmod.game.model.entity.Pawn") && !it.className.startsWith("gg.rsmod.game.model.entity.Player") }
            ?.let { "${it.fileName}:${it.lineNumber}" } ?: "?"
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.NPCPATH) { "$how ${(this as Player).username} ${from.x},${from.z},${from.height} -> ${to.x},${to.z},${to.height} by $caller" }
        val directions = listOf(gg.rsmod.game.model.Direction.NORTH, gg.rsmod.game.model.Direction.EAST, gg.rsmod.game.model.Direction.SOUTH, gg.rsmod.game.model.Direction.WEST)
        val stuck = directions.none { world.collision.canTraverse(to, it, projectile = false, water = false) }
        if (stuck || to.height !in 0..3) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.NPCPATH) {
                "${(this as Player).username} was moved to ${to.x},${to.z},${to.height} where he cannot step in any direction (by $caller, from ${from.x},${from.z},${from.height})"
            }
        }
    }

    /**
     * MOVEMENT_TYPE and MOVEMENT are player-only extended-info flags: `data\blocks.yml` lists them
     * under `players` only, because the 667 client's `NPCList.processExtendedInfo` has no such
     * flags. [gg.rsmod.game.model.entity.Npc.addBlock] resolves its flag with `!!`, so asking an npc
     * for one threw `NullPointerException` and aborted whatever was moving it: every Deadman city
     * guard reposition (320 occurrences in one session's log, thrown out of the player cycle task),
     * Nex's "No escape" teleport, the Corporeal Beast's dark core, the Giant Mole's burrow and the
     * Strykewyrm relocation all died on their first move. An npc's move is already synchronised
     * through [moved] / `blockBuffer.teleport`, which `NpcSynchronizationTask` reads (RCV-012 B3/B4),
     * so an npc needs no extended-info block at all here.
     */
    private fun addMovementBlocks() {
        if (!entityType.isPlayer) {
            return
        }
        addBlock(UpdateBlockType.MOVEMENT_TYPE)
        addBlock(UpdateBlockType.MOVEMENT)
    }

    fun moveTo(tile: Tile) {
        moveTo(tile.x, tile.z, tile.height)
    }

    /**
     * True while a priority animation (e.g. an attack) still protects this pawn: a non-priority animation such as a block is
     * skipped now ([animate]). Deadman audit 2026-09-28: a hit sound that lives only on the block animation's frames is then
     * never heard (Commander Zilyana, 2-tick attacks), so NpcCombatAudio plays it itself in that case.
     */
    fun isAnimationProtected(): Boolean = lastAnimation > world.currentCycle

    fun animate(
        id: Int,
        delay: Int = 0,
        idleOnly: Boolean = false,
        priority: Boolean = true,
    ) {
        // UITERLIJK-667: a monster with a rev-667 model shows its rev-667 movement for this sequence.
        @Suppress("NAME_SHADOWING")
        val id = if (this is Npc) gg.rsmod.game.model.LookAnims.of(this.id, id) else id
        // Audit T-13: the protection window is counted in game cycles (it compared milliseconds with ticks).
        if (!priority && lastAnimation > world.currentCycle) {
            if (this is Npc) gg.rsmod.game.model.AvTrace.log { "anim NPC index=$index npc=${(this as Npc).id} id=$id SKIPPED(protected until ${lastAnimation})" }
            if (this is Player) gg.rsmod.game.model.AvTrace.log { "anim PLAYER ${(this as Player).username} id=$id SKIPPED(protected until ${lastAnimation})" }
            if (this is Npc && gg.rsmod.game.model.BreachTrace.watches((this as Npc).id)) {
                gg.rsmod.game.model.BreachTrace.log("anim.skipped") { "npc=${(this as Npc).id}#$index anim=$id protectedUntil=$lastAnimation" }
            }
            return
        }
        if (this is Npc && gg.rsmod.game.model.BreachTrace.watches((this as Npc).id)) {
            gg.rsmod.game.model.BreachTrace.log("anim.set") { "npc=${(this as Npc).id}#$index anim=$id delay=$delay prio=$priority replaces=${if (hasBlock(UpdateBlockType.ANIMATION)) blockBuffer.animation else -1}" }
        }
        if (this is Npc) gg.rsmod.game.model.AvTrace.log { "anim NPC index=$index npc=${(this as Npc).id} id=$id delay=$delay prio=$priority cycle=${world.currentCycle}" }
        // Players too, and an animation overwritten in the same tick (only the last one reaches the client, with its frame sounds).
        if (this is Player) gg.rsmod.game.model.AvTrace.log { "anim PLAYER ${(this as Player).username} id=$id delay=$delay prio=$priority cycle=${world.currentCycle}" }
        if (gg.rsmod.game.model.AvTrace.enabled && id >= 0 &&
            runCatching { world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, id) == null }.getOrDefault(false)
        ) {
            gg.rsmod.game.model.AvTrace.log { "PROBLEM anim id=$id on ${entityType} index=$index does not exist in the cache - nothing plays" }
        }
        if (hasBlock(UpdateBlockType.ANIMATION) && blockBuffer.animation != id) {
            gg.rsmod.game.model.AvTrace.log { "PROBLEM anim ${entityType} index=$index id=$id REPLACES ${blockBuffer.animation} in the same cycle=${world.currentCycle}" }
        }
        lastAnimation = if (id != -1) world.currentCycle + world.getAnimationDelay(id) else 0
        lastAnimationId = id
        blockBuffer.animation = id
        blockBuffer.animationDelay = delay
        blockBuffer.idleOnly = idleOnly
        addBlock(UpdateBlockType.ANIMATION)
        GearTrace.event("ANIMATION_QUEUED", this) { "id=$id delay=$delay priority=$priority" }
    }

    /** Debug toolkit: the animation this pawn sends this cycle, or -1 when none is pending (swing audits). */
    fun pendingAnimation(): Int = if (hasBlock(UpdateBlockType.ANIMATION)) blockBuffer.animation else -1

    fun resetAnimation() {
        lastAnimation = 0
        lastAnimationId = -1
        blockBuffer.animation = -1
        blockBuffer.animationDelay = 0
        blockBuffer.idleOnly = false
        addBlock(UpdateBlockType.ANIMATION)
    }

    /** The last animation id sent to the client (-1 after a reset): the one the client is still playing or looping. */
    var lastAnimationId = -1
        internal set

    /**
     * Owner priority #1 2026-10-03 (stuck / noclip after rocks, Trollheim 3803): the 667 client replays a sequence with a loop
     * offset up to 99 times (AnimDef.loops - rocks climb 740: 16 frames x 99 = ~96 s) and, at walking precedence 0, draws the
     * body standing still until the sequence ends while the server has long moved the player on. The server owns the end of such
     * an animation: every forced move and every locked action that started one resets it when it is over. A one-shot sequence
     * ends on the client by itself and is left alone. Returns true when a reset was sent.
     */
    fun resetLoopingAnimation(): Boolean = resetActionAnimation(slideCycles = null)

    /**
     * Ends the action animation the client would otherwise keep playing after the action is over: a looping sequence always,
     * and a one-shot sequence that holds the body (walking precedence 0) and outlives the slide it was started for
     * ([slideCycles], the God Wars boulder 6978: 9 cycles of animation on a 7-cycle slide - owner 2026-10-03 01:53, "in een
     * muur" right after it). Null [slideCycles] = the end of a locked action: every body-holding sequence ends with it.
     */
    fun resetActionAnimation(slideCycles: Int?): Boolean {
        val id = lastAnimationId
        if (id == -1) return false
        val def = runCatching { world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, id) }.getOrNull() ?: return false
        val outlives = def.holdsBody && (slideCycles == null || def.clientCycleLength > slideCycles)
        if (!def.loops && !outlives) return false
        if (this is Player) {
            gg.rsmod.game.model.AvTrace.log {
                "anim PLAYER $username ${if (def.loops) "looping" else "body-holding"} id=$id (${def.clientCycleLength} cycles) reset at the end of its action cycle=${world.currentCycle}"
            }
        }
        resetAnimation()
        return true
    }

    fun graphic(
        id: Int,
        height: Int = 0,
        delay: Int = 0,
        rotation: Int = 0,
    ) {
        // Up to four graphics per tick, each in its own client spot-anim slot (see GraphicBlock).
        val slot = blockBuffer.putGraphic(id, height, delay, rotation)
        gg.rsmod.game.model.AvTrace.log {
            "graphic ${entityType} index=$index at=$tile id=$id height=$height delay=$delay rot=$rotation slot=$slot" +
                (if (slot < 0) " (duplicate this tick)" else "")
        }
        if (gg.rsmod.game.model.AvTrace.enabled && id >= 0 &&
            runCatching { world.definitions.getNullable(gg.rsmod.game.fs.def.SpotAnimDef::class.java, id) == null }.getOrDefault(false)
        ) {
            gg.rsmod.game.model.AvTrace.log { "PROBLEM graphic id=$id on ${entityType} index=$index does not exist in the cache - nothing shows" }
        }
        if (slot >= 0) {
            addBlock(gg.rsmod.game.sync.block.GraphicBlock.SLOTS[slot])
            GearTrace.event("GFX_QUEUED", this) { "id=$id delay=$delay height=$height slot=$slot" }
        }
    }

    fun graphic(graphic: Graphic) {
        graphic(graphic.id, graphic.height, graphic.delay, graphic.rotation)
    }

    fun forceChat(message: String) {
        blockBuffer.forceChat = message
        addBlock(UpdateBlockType.FORCE_CHAT)
    }

    /**
     * Tints the whole model (DONATOR-WAPENS-CHECK/13, [UpdateBlockType.RECOL]): [hue]/[saturation]/[lightness] -128..127,
     * [amount] 0..255 (how strongly), shown from [startCycles] to [endCycles] client cycles from now (30 cycles = 1 game tick).
     */
    fun recolour(hue: Int, saturation: Int, lightness: Int, amount: Int, startCycles: Int, endCycles: Int) {
        require(hue in -128..127 && saturation in -128..127 && lightness in -128..127) { "hsl out of byte range" }
        require(amount in 0..255 && startCycles in 0..0xFFFF && endCycles in startCycles..0xFFFF) { "amount/cycles out of range" }
        blockBuffer.recolour = gg.rsmod.game.sync.block.UpdateBlockBuffer.Recolour(hue, saturation, lightness, amount, startCycles, endCycles)
        addBlock(UpdateBlockType.RECOL)
    }

    @Suppress("UNUSED_PARAMETER")
    fun faceTile(
        face: Tile,
        width: Int = 1,
        length: Int = 1,
    ) {
        if (entityType.isPlayer) {
            val srcX = tile.x
            val srcZ = tile.z
            val dstX = face.x
            val dstZ = face.z

            var degreesX = (srcX - dstX).toDouble()
            var degreesZ = (srcZ - dstZ).toDouble()

            blockBuffer.faceDegrees = (Math.atan2(degreesX, degreesZ) * 2607.5945876176133).toInt() and 0x3fff
        } else if (entityType.isNpc) {
            val faceX = (face.x * 2) + 1
            val faceZ = (face.z * 2) + 1
            blockBuffer.faceDegrees = (faceX shl 16) or faceZ
        }

        blockBuffer.facePawnIndex = -1
        addBlock(UpdateBlockType.FACE_TILE)
    }

    fun facePawn(pawn: Pawn) {
        blockBuffer.faceDegrees = 0

        val index = if (pawn.entityType.isPlayer) pawn.index + 32768 else pawn.index
        if (blockBuffer.facePawnIndex != index) {
            blockBuffer.faceDegrees = 0
            blockBuffer.facePawnIndex = index
            addBlock(UpdateBlockType.FACE_PAWN)
        }

        attr[FACING_PAWN_ATTR] = WeakReference(pawn)
    }

    fun resetFacePawn() {
        blockBuffer.faceDegrees = 0

        val index = -1
        if (blockBuffer.facePawnIndex != index) {
            blockBuffer.faceDegrees = 0
            blockBuffer.facePawnIndex = index
            addBlock(UpdateBlockType.FACE_PAWN)
        }

        attr.remove(FACING_PAWN_ATTR)
    }

    /**
     * Resets any interaction this pawn had with another pawn.
     */
    /**
     * @param preserveCombat RC-1: keep the combat target and facing, for actions that do not end
     * combat (eating, equipping, a familiar command or other interface-target action).
     */
    fun resetInteractions(preserveCombat: Boolean = false) {
        if (!preserveCombat) {
            attr.remove(COMBAT_TARGET_FOCUS_ATTR)
        }
        attr.remove(INTERACTING_NPC_ATTR)
        attr.remove(INTERACTING_PLAYER_ATTR)
        if (!preserveCombat) {
            resetFacePawn()
        }
    }

    /**
     * @param persistent see [QueueTask.persistent]; only the combat loop should set it.
     */
    fun queue(
        priority: TaskPriority = TaskPriority.STANDARD,
        persistent: Boolean = false,
        logic: suspend QueueTask.(CoroutineScope) -> Unit,
    ) {
        if (this is Player && priority == TaskPriority.STRONG) {
            this.closeInterfaceModal()
        }
        queues.queue(this, world.coroutineDispatcher, priority, logic, persistent = persistent)
    }

    /**
     * Adds a queue to the pawn that may lock
     * them while the queue executes, and upon completion
     * unlock the pawn
     */
    fun lockingQueue(
        priority: TaskPriority = TaskPriority.STANDARD,
        lockState: LockState = LockState.FULL,
        logic: suspend QueueTask.(CoroutineScope) -> Unit,
    ) {
        // set the lockstate
        lock = lockState

        // N165: a STANDARD task waits while a modal is open (PawnQueueTaskSet.isPaused), but the lock above is set now - and a
        // locked player cannot close that modal, so Bury with the skill guide open froze him until logout. The action closes it.
        if (this is Player && closesModalOnLock(priority, lockState) { world.plugins.isMenuOpened(this) }) {
            this.closeInterfaceModal()
        }
        queues.queue(this, world.coroutineDispatcher, priority, logic, lock = true)
    }

    /**
     * Terminates any on-going [QueueTask]s that are being executed by this [Pawn].
     */
    fun interruptQueues(keepPersistent: Boolean = false) {
        if (this is Player) {
            if (isResting()) {
                varps.setState(173, attr[LAST_KNOWN_RUN_STATE]!!.toInt())
            }
        }
        // B-09: a dying player keeps the death lock; the death task survives the termination and unlocks him itself.
        if (!queues.hasDeathTask) {
            unlock()
        }
        // LEVELUP-STOPT-AANVAL (30-11): keepPersistent leaves the combat loop (RC-1) running - a soft interruption such as the
        // level-up window stops skilling but never an ongoing fight (OSRS).
        queues.terminateTasks(keepPersistent)
    }

    /**
     * Terminates specific interactions/queues
     * based on parameters given
     *
     * @param preserveCombat RC-1 soft interruption: the combat target and the persistent combat
     * loop survive. Hard stops (walking, a new entity interaction, teleport) leave it false.
     */
    fun fullInterruption(
        movement: Boolean = false,
        interactions: Boolean = false,
        animations: Boolean = false,
        queue: Boolean = false,
        preserveCombat: Boolean = false,
    ) {
        recordAction()
        if (this is Player) {
            if (isResting()) {
                varps.setState(173, attr[LAST_KNOWN_RUN_STATE]!!.toInt())
            }
        }
        unlock()
        if (movement) {
            stopMovement()
        }
        if (interactions) {
            resetInteractions(preserveCombat)
        }
        if (animations) {
            animate(-1)
        }
        if (queue) {
            queues.terminateTasks(keepPersistent = preserveCombat)
        }
    }

    /**
     * Executes a plugin with this [Pawn] as its context.
     */
    fun <T> executePlugin(logic: Plugin.() -> T): T {
        val plugin = Plugin(this)
        return logic(plugin)
    }

    fun triggerEvent(event: Event) {
        world.plugins.executeEvent(this, event)
        world.getService(LoggerService::class.java, searchSubclasses = true)?.logEvent(this, event)
    }

    fun hasLineOfSightTo(
        other: Pawn,
        projectile: Boolean,
        maximumDistance: Int = 12,
    ): Boolean {
        if (this.tile.height != other.tile.height) {
            return false
        }

        if (this.tile.sameAs(other.tile)) {
            return true
        }

        if (this.tile.getDistance(other.tile) > maximumDistance) {
            return false
        }

        return this.world.collision.raycast(this.tile, getSize(), getSize(), other.tile, other.getSize(), other.getSize(), projectile)
    }

    fun faces(
        other: Pawn,
        maximumDistance: Int = 12,
    ): Boolean {
        if (this.tile.height != other.tile.height) {
            return false
        }

        if (this.tile.sameAs(other.tile)) {
            return true
        }

        if (this.tile.getDistance(other.tile) > maximumDistance) {
            return false
        }

        val deltaX = other.tile.x - this.tile.x
        val deltaZ = other.tile.z - this.tile.z

        return when (this.faceDirection) {
            Direction.NORTH_WEST -> deltaZ >= deltaX
            Direction.NORTH -> deltaZ >= 0
            Direction.NORTH_EAST -> deltaZ >= deltaX * -1
            Direction.WEST -> deltaX <= 0
            Direction.EAST -> deltaX >= 0
            Direction.SOUTH_WEST -> deltaZ <= deltaX * -1
            Direction.SOUTH -> deltaZ <= 0
            Direction.SOUTH_EAST -> deltaX >= deltaZ
            else -> false
        }
    }

    fun sees(
        other: Pawn,
        maximumDistance: Int,
    ) = faces(other, maximumDistance) && hasLineOfSightTo(other, true, maximumDistance)

    /**
     * Tiles covered by the bodies of other npcs, and tiles players stand on, within [radius] tiles - what
     * `MovementQueue.isEntityBlocked` would refuse, so a smart npc's route avoids them (breach audit 2026-09-27).
     */
    fun occupiedTiles(radius: Int = 16): Pair<Set<Tile>, Set<Tile>> {
        val bodies = HashSet<Tile>()
        val players = HashSet<Tile>()
        for (cx in ((tile.x - radius) shr 3)..((tile.x + radius) shr 3)) {
            for (cz in ((tile.z - radius) shr 3)..((tile.z + radius) shr 3)) {
                val chunk = world.chunks.get(Tile(cx shl 3, cz shl 3, tile.height), createIfNeeded = false) ?: continue
                chunk.getEntities<Npc>(EntityType.NPC).forEach { other ->
                    if (other === this || other.ignoresEntityCollision || other.tile.height != tile.height) return@forEach
                    val s = other.getSize().coerceAtLeast(1)
                    for (x in 0 until s) for (z in 0 until s) bodies += other.tile.transform(x, z)
                }
                chunk.getEntities<Player>(EntityType.CLIENT, EntityType.PLAYER).forEach { p ->
                    if (p.tile.height == tile.height) players += Tile(p.tile)
                }
            }
        }
        return bodies to players
    }

    internal fun createPathFindingStrategy(copyChunks: Boolean = false): PathFindingStrategy {
        val collision: CollisionManager =
            if (copyChunks) {
                val chunks =
                    world.chunks.copyChunksWithinRadius(
                        tile.chunkCoords,
                        height = tile.height,
                        radius = Chunk.CHUNK_VIEW_RADIUS,
                    )
                CollisionManager(chunks, createChunksIfNeeded = false)
            } else {
                world.collision
            }
        return if (this is Npc && this.smartPathfinding && !this.ignoresEntityCollision) {
            val (bodies, players) = occupiedTiles()
            BFSPathFindingStrategy(collision, bodies, players)
        } else if (entityType.isPlayer && !copyChunks) {
            // copyChunks only holds the CHUNK_VIEW_RADIUS chunks around the pawn: the wide player search would leave that copy.
            BFSPathFindingStrategy(
                collision,
                maxDistance = BFSPathFindingStrategy.PLAYER_MAX_DISTANCE,
                maxNodes = BFSPathFindingStrategy.PLAYER_MAX_NODES,
                osrsPlayerRules = true,
            )
        } else if (entityType.isPlayer || (this is Npc && this.smartPathfinding)) {
            BFSPathFindingStrategy(
                collision,
                osrsPlayerRules = entityType.isPlayer,
            )
        } else if (this is Npc) {
            // PATHING-DONORS deel 3 (owner 29-11 'alle gerelateerde subsystemen'): every npc moves as in OSRS - diagonal first, then
            // straight, no detour (OSRS Wiki Pathfinding/Safespot; Darkan DumbRouteFinder). SimplePathFindingStrategy walked an L
            // (all of z, then x, never a diagonal), so safespots and the way monsters came at a player differed from OSRS.
            // naivePathfinding is now the default; smartPathfinding (BFS) stays opt-in.
            gg.rsmod.game.model.path.strategy.NaivePathFindingStrategy(collision, this)
        } else {
            SimplePathFindingStrategy(collision, this)
        }
    }

    companion object {
        private val EMPTY_TILE_DEQUE = ArrayDeque<Tile>()

        /** N165: whether [lockingQueue] closes the open modal - a STRONG task always, a locking one when a modal is open. */
        internal fun closesModalOnLock(priority: TaskPriority, lockState: LockState, modalOpen: () -> Boolean): Boolean =
            priority == TaskPriority.STRONG || (lockState != LockState.NONE && modalOpen())

        /**
         * One timer pass for [timers] (see [timerCycle]): ticks every timer first and only then runs the
         * expired ones, because a timer plugin may add or remove *other* timers (combat reset, area
         * transitions, ...), which threw a ConcurrentModificationException while the map was still being
         * iterated and aborted the rest of the pawn's cycle for that tick.
         *
         * Deadman PvP guards plan (2026-09-16): a paused key (see [TimerMap.pause]) does not tick this
         * cycle at all - neither decremented nor eligible to expire - so whichever plugin paused it (e.g.
         * PvpSkull while the player is instanced/same-tile-stalled) can freeze the countdown without a
         * race against this same decrement pass.
         *
         * Audit T-02: [fire] runs per expired key inside its own try/catch; a failure goes to [onFailure]
         * and the key is removed, otherwise the key is removed when it was not re-armed and
         * [TimerKey.removeOnZero].
         */
        internal fun cycleTimerMap(
            timers: TimerMap,
            fire: (TimerKey) -> Unit,
            onFailure: (TimerKey, Throwable) -> Unit,
        ) {
            var expired: MutableList<TimerKey>? = null
            for (entry in timers.getTimers().entries) {
                val key = entry.key
                if (timers.isPaused(key)) {
                    continue
                }
                val updatedTime = if (key.tickForward) entry.value + 1 else entry.value - 1
                entry.setValue(updatedTime)
                if (updatedTime <= 0 && !key.tickForward) {
                    (expired ?: ArrayList<TimerKey>(2).also { expired = it }).add(key)
                }
            }
            val keys = expired ?: return
            for (key in keys) {
                var failed = false
                try {
                    fire(key)
                } catch (e: Throwable) {
                    e.rethrowIfFatal()
                    failed = true
                    onFailure(key, e)
                } finally {
                    if (!timers.has(key) && (key.removeOnZero || failed)) {
                        timers.remove(key)
                    }
                }
            }
        }
    }
}

/** Audit X-10: minimum logout hold after a received hit lands (mirrors Combat.LOGOUT_HOLD_TICKS in plugins). */
private const val LOGOUT_HOLD_AFTER_HIT = 16
