package gg.rsmod.game.model.entity

import com.google.common.base.MoreObjects
import gg.rsmod.game.action.PlayerDeathAction
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.fs.def.VarpDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.*
import gg.rsmod.game.model.*
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.*
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.game.model.interf.InterfaceSet
import gg.rsmod.game.model.interf.listener.PlayerInterfaceListener
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.timer.*
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.game.task.rethrowIfFatal
import gg.rsmod.util.Misc
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import java.util.*
import kotlin.math.max
import kotlin.math.min

/**
 * A [Pawn] that represents a player.
 *
 * @author Tom <rspsmods@gmail.com>
 */
abstract class Player(
    world: World,
) : Pawn(world) {
    /**
     * A persistent and unique id. This is <strong>not</strong> the index
     * of our [Player] when registered to the [World], it is a value determined
     * when the [Player] first registers their account.
     */
    lateinit var uid: PlayerUID

    /**
     * The display name that will show on the player while in-game.
     */
    var username = ""

    /**
     * @see Privilege
     */
    var privilege = Privilege.DEFAULT

    /**
     * The base region [Coordinate] is the most bottom-left (south-west) tile where
     * the last known region for this player begins.
     */
    var lastKnownRegionBase: Coordinate? = null

    /**
     * Whether a loc/ground-item option on [target] can have come from this player's client: the client only offers
     * menu options for the 104 x 104 map it has loaded (the build area), and the walk there is still bounded by the
     * player route search. The old gate was a Euclidean 32-tile radius, which silently ignored clicks the client did
     * offer on a diagonal (N602, 2026-11-15: ToA Crondis corner 6807,155 -> waterfall 6820,186 = 33.6 tiles, no step,
     * no message; 6811,156 = 31.3 tiles walked). Before the first map build the old radius is used.
     */
    fun inBuildArea(target: Tile): Boolean = inBuildArea(lastKnownRegionBase, tile, target)

    /**
     * A flag that indicates whether the [login] method has been executed.
     * This is currently used so that we don't send player updates when the player
     * hasn't been fully initialized. We can test later to see if this is even
     * necessary.
     */
    var initiated = false

    /** Other players do not see this player, he himself does (Fist of Guthix: inside a teleport house). */
    var hiddenFromOthers = false

    /**
     * The index that was assigned to a [Player] when they are first registered to the
     * [World]. This is needed to remove local players from the synchronization task
     * as once that logic is reached, the local player would have an index of [-1].
     */
    var lastIndex = -1

    /**
     * Interaction/root-cause finding 6: the set of [gg.rsmod.game.model.SimplePolygonArea] hashes
     * this player is currently standing inside, tracked across ticks so
     * [gg.rsmod.game.sync.task.PlayerPostSynchronizationTask] can fire the area's enter-callback
     * only on a genuine outside->inside transition. Without this, the callback re-fired on every
     * single tile step taken while already inside the area (any move where `moved` is true and
     * `containsTile` is still true) - for `bounty_hunter_home.plugin.kts`, which resets the
     * player's face-target on every firing, that silently cancelled any multi-tile walk-to-NPC
     * interaction anywhere inside the home safe zone (`PawnPathAction.walk`'s post-route check
     * `FACING_PAWN_ATTR != other` would trip on the reset that happened mid-walk).
     */
    val insidePolygonAreas = HashSet<Int>()

    /**
     * A flag which indicates the player is attempting to log out. There can be
     * certain circumstances where the player should not be unregistered from
     * the world.
     *
     * For example: when the player is in combat.
     */
    @Volatile
    private var pendingLogout = false

    /**
     * A flag which indicates that our [FORCE_DISCONNECTION_TIMER] must be set
     * when [pendingLogout] logic is handled.
     */
    @Volatile
    private var setDisconnectionTimer = false

    val inventory = ItemContainer(world.definitions, INVENTORY_KEY)

    val equipment = ItemContainer(world.definitions, EQUIPMENT_KEY)

    val bank = ItemContainer(world.definitions, BANK_KEY)

    val randomEventGift = ItemContainer(world.definitions, RANDOM_EVENT_GIFT_KEY)

    /**
     * Death's Office: the items Death holds for this player. See [gg.rsmod.game.model.container.key.DEATH_RECOVERY_KEY].
     */
    val deathRecovery = ItemContainer(world.definitions, DEATH_RECOVERY_KEY)

    /**
     * The items waiting in this player's gravestone. See [gg.rsmod.game.model.container.key.GRAVESTONE_KEY].
     */
    val gravestone = ItemContainer(world.definitions, GRAVESTONE_KEY)

    /**
     * A flag which indicates if the map should be force
     * refreshed
     */
    var forceMapRefresh = false

    /**
     * The size of the map, used as an array index
     * e.g, sizes are { 104, 120, 136, 168 }
     */
    var mapSize = 0

    /**
     * A map that contains all the [ItemContainer]s a player can have.
     */
    val containers =
        HashMap<ContainerKey, ItemContainer>().apply {
            put(INVENTORY_KEY, inventory)
            put(EQUIPMENT_KEY, equipment)
            put(BANK_KEY, bank)
            put(RANDOM_EVENT_GIFT_KEY, randomEventGift)
            put(DEATH_RECOVERY_KEY, deathRecovery)
            put(GRAVESTONE_KEY, gravestone)
        }

    /**
     * If the client is in resizeable mode
     */
    var resizableClient = false

    val interfaces by lazy { InterfaceSet(PlayerInterfaceListener(this, world.plugins)) }

    val varps = VarpSet(varpIds = world.definitions.getAllKeys(VarpDef::class.java))

    /**
     * Current set varcs on the player
     */
    val varcs = MutableList(world.definitions.getCount(VarbitDef::class.java)) { 0 }

    /**
     * The players skills
     */
    val skills = SkillSet(maxSkills = world.gameContext.skillCount)

    /**
     * The options that can be executed on this player
     */
    val options = Array<String?>(10) { null }

    /**
     * Flag that indicates whether or not to refresh the shop the player currently
     * has open.
     */
    var shopDirty = false

    /**
     * Some areas have a 'large' viewport. Which means the player's client is
     * able to render more entities in a larger radius than normal.
     */
    private var largeViewport = false

    /**
     * The players in our viewport, including ourselves. This list should not
     * be used outside of our synchronization task.
     */
    internal val gpiLocalPlayers = arrayOfNulls<Player>(2048)

    /**
     * The indices of any possible local player in the world.
     */
    internal val gpiLocalIndexes = IntArray(2048)

    /**
     * The current local player count.
     */
    internal var gpiLocalCount = 0

    /**
     * The indices of players outside of our viewport in the world.
     */
    internal val gpiExternalIndexes = IntArray(2048)

    /**
     * The amount of players outside of our viewport.
     */
    internal var gpiExternalCount = 0

    /**
     * The inactivity flags for players.
     */
    internal val gpiInactivityFlags = IntArray(2048)

    /**
     * GPI tile hash multipliers.
     *
     * The player synchronization task will send [Tile.x] and [Tile.z] as 13-bit
     * values, which is 2^13 (8192). To send a player position higher than said
     * value in either direction, we must also send a multiplier.
     */
    internal val gpiTileHashMultipliers = IntArray(2048)

    /**
     * The npcs in our viewport. This list should not be used outside of our
     * synchronization task.
     */
    internal val localNpcs = ObjectArrayList<Npc>()

    var appearance = Appearance.DEFAULT

    /**
     * INTRO-NIEUW/18-19 Character Creator: the look being tried on. Only THIS player's own client gets it (appearance block
     * for observer == this, PlayerUpdateBlockSegment), drawn without equipment like the creator's doll; everybody else keeps
     * seeing [appearance], and nothing of it is saved - [appearance] only changes on Play!. Null = no creator open.
     */
    @Transient
    var creatorPreview: Appearance? = null

    var weight = 0.0

    var skullIcon = -1

    /**
     * Number of Deadman loot keys (0-5) drawn on the head icon next to the skull. Encoded into the
     * appearance block's pk-icon byte as `skullIcon + (keys shl 4)` (see
     * [gg.rsmod.game.sync.segment.PlayerUpdateBlockSegment]); the 2011scape client decodes the
     * same layout. Only meaningful while [skullIcon] is not -1.
     */
    var lootKeyIcons = 0

    var runEnergy = 100.0

    /**
     * The current combat level. This must be set externally by a login plugin
     * that is used on whatever revision you want.
     */
    var combatLevel = 3

    /**
     * Photo Studio (owner 2026-12-28 "me combat kunnen wijzigen, dat de hud mee veranderd, reset weer bij log out"): the level everybody sees, null =
     * the real one. Never saved, and no rule reads it: who may fight whom keeps following [combatLevel].
     */
    var photoCombatLevel: Int? = null

    var prayerPoints = 10.0

    val enabledSkillTarget = BooleanArray(25)
    val skillTargetMode = BooleanArray(25)
    val skillTargetValue = IntArray(25)

    var friends = mutableListOf<String>()

    var ignoredPlayers = mutableListOf<String>()

    var privateFilterSetting = ChatFilterType.ON
    var publicFilterSetting = ChatFilterType.ON
    var tradeFilterSetting = ChatFilterType.ON

    var movedToInstance = false
    var movedFromInstance = false

    /**
     * NPC-SYNC-VRIJE-INSTANCE: whether the last map rebuild sent was an instance (RebuildRegion) - null before the first one. The
     * client empties its npc list whenever the area mode flips between a normal map and an instance (Static165.updateLastAreaMode),
     * so the server must clear localNpcs on exactly that flip, also where the x < 6400 rule does not see it (a released instance
     * area at x >= 6400 is a normal map).
     */
    var lastRebuildWasInstance: Boolean? = null

    /** True on a cycle whose pre-synchronization sent a map rebuild; the client then drops every zone's changes. */
    var regionRebuilt = false

    val aggressionTolerance = NpcAggressionTolerance()

    /** QUESTS-VOLLEDIG/44: the world npc this player does not see, because he fights his own quest copy of it next to it. */
    var hiddenNpc: Npc? = null

    override val entityType: EntityType = EntityType.PLAYER

    /**
     * Checks if the player is running. We assume that the varp with id of
     * [173] is the running state varp.
     */
    override fun isRunning(): Boolean =
        when (movementQueue.peekLastStep()?.type) {
            // A Ctrl click inverts the run button for its own steps (CtrlClickRun).
            MovementQueue.StepType.FORCED_RUN -> true
            MovementQueue.StepType.FORCED_WALK -> false
            else -> varps[173].state == 1
        }

    fun isResting(): Boolean = varps[173].state >= 3

    override fun getSize(): Int = 1

    fun setRenderAnimation(
        i: Int,
        delay: Int = -1,
        priority: TaskPriority = TaskPriority.STANDARD,
    ) {
        if (delay > 0) {
            queue(priority) {
                setRenderAnimation(i)
                wait(delay)
                resetRenderAnimation()
            }
            return
        }
        appearance.renderAnim = i
        addBlock(UpdateBlockType.APPEARANCE)
    }

    fun resetRenderAnimation() {
        setRenderAnimation(-1)
    }

    /**
     * Crossings that passed the collision of a loc other than the obstacle being crossed (owner hard rule 2026-10-03, buglist E17:
     * "a player may never noclip"); must stay 0. Conformance checks every bot ([gg.rsmod.game.model.collision.SceneryCrossing]).
     */
    var sceneryNoclips = 0
        private set

    /**
     * Collision-free steps through a loc taken in the plain walk (no render animation): on the client the body walks through the
     * rock (owner FAIL 2026-10-03 02:24, WORK_QUEUE OB7). A climb shows the climbing render; must stay 0.
     */
    var plainWalksThroughScenery = 0
        private set

    /** The last foreign or plain-walk crossing, for the conformance detail. */
    var lastCrossingProblem: String? = null

    /**
     * Judges one crossing from [from] to [to] (a collision-free step or a forced slide, same plane): every refused step on the
     * line must belong to the obstacle being crossed ([INTERACTING_OBJ_ATTR]). A foreign loc is a noclip; a loc passed in the
     * plain walk is the OB7 walk-through-rock.
     */
    fun judgeCrossing(
        from: Tile,
        to: Tile,
        kind: String,
    ) = judgeCrossing(listOf(from, to), kind)

    /** [judgeCrossing] over a whole collision-free walk: where it starts, then every waypoint (Pawn.walkPath). */
    fun judgeCrossing(
        points: List<Tile>,
        kind: String,
    ) {
        if (points.size < 2) return
        val from = points.first()
        val to = points.last()
        if (points.any { it.height != from.height } || from.sameAs(to)) return
        // Staff no-clip (`noclip`, crown toggles) is deliberate, not a crossing; a slide out of sight (a tunnel) passes under it.
        if (attr[NO_CLIP_ATTR] == true) return
        if (kind == "slide" && lastAnimationId in gg.rsmod.game.model.collision.SceneryCrossing.HIDDEN_SEQUENCES) return
        val own = attr[INTERACTING_OBJ_ATTR]?.get()
        val blocks = gg.rsmod.game.model.collision.SceneryCrossing.pathBlocks(world, points, own)
        if (blocks.isEmpty()) return
        val foreign = blocks.filter { it.cause == gg.rsmod.game.model.collision.SceneryCrossing.Cause.FOREIGN_LOC }
        if (foreign.isNotEmpty()) {
            sceneryNoclips++
            lastCrossingProblem = "$kind ${from.x},${from.z}->${to.x},${to.z} through ${foreign.joinToString("; ")}"
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.PLUGIN) {
                "noclip: $username $lastCrossingProblem (obstacle ${own?.id}@${own?.tile?.x},${own?.tile?.z})"
            }
        }
        // Walking through a doorway or gate in a wall line (wall shapes 0-3) is how a door looks; the OB7 case is the plain walk
        // through a rock, stile, log or other solid loc.
        val throughLoc = blocks.any { it.cause != gg.rsmod.game.model.collision.SceneryCrossing.Cause.FLOOR && !it.wallOnly }
        // A passage is walked through (a barrier field, a doorway, a gate: Pass-through / Go-through / Pass / Open / Enter).
        val passage =
            own?.let { world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, it.id) }?.options?.any { o ->
                o != null && o.lowercase().let { it.startsWith("pass") || it.startsWith("go-through") || it == "open" || it.startsWith("enter") }
            } == true
        if (kind == "walk" && throughLoc && !passage && appearance.renderAnim == -1) {
            plainWalksThroughScenery++
            lastCrossingProblem = "plain walk ${from.x},${from.z}->${to.x},${to.z} through ${blocks.joinToString("; ")}"
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.PLUGIN) {
                "walk through scenery: $username $lastCrossingProblem (obstacle ${own?.id}@${own?.tile?.x},${own?.tile?.z})"
            }
        }
    }

    /**
     * Mining accumulator used for dragon pickaxe
     */

    var miningAccumulator: Double = 0.0

    /**
     * Returns the player's current lifepoints as an integer value.
     *
     * @return The current lifepoints of the player.
     */
    override fun getCurrentLifepoints(): Int = varps.getVarbit(world, skills.LIFEPOINTS_VARBIT)

    /**
     * Returns the player's maximum lifepoints in the same 1:1 unit used by the client display.
     *
     * @return The maximum lifepoints of the player.
     */
    override fun getMaximumLifepoints(): Int = skills.getMaxLevel(3)

    /**
     * Sets the player's current lifepoints to the specified value.
     *
     * @param level The new value for the player's lifepoints.
     */
    override fun setCurrentLifepoints(level: Int) {
        varps.setVarbit(world, skills.LIFEPOINTS_VARBIT, level)
        skills.setCurrentLevel(3, level)
    }

    /**
     * Returns the player's current prayer points as an integer value.
     *
     * @return The current prayer points of the player.
     */
    fun getCurrentPrayerPoints(): Int = varps.getVarbit(world, skills.PRAYER_POINTS_VARBIT)

    /** Returns the player's maximum prayer points in the server's 1:1 prayer-point unit. */
    fun getMaximumPrayerPoints(): Int = skills.getMaxLevel(5)

    /**
     * Sets the player's current prayer points to the specified value.
     *
     * @param level The new value for the player's prayer points.
     */
    fun setCurrentPrayerPoints(level: Int) {
        varps.setVarbit(world, skills.PRAYER_POINTS_VARBIT, level)
    }

    fun decreasePrayerPoints(value: Int) {
        val currentPrayerPoints = getCurrentPrayerPoints()
        val newPrayerPoints = if (currentPrayerPoints > value) currentPrayerPoints - value else 0
        varps.setVarbit(world, skills.PRAYER_POINTS_VARBIT, newPrayerPoints)
    }

    /**
     * Alters the player's lifepoints by the specified value, with an optional cap value to limit the change.
     * The cap value and value to alter lifepoints must have the same sign (positive or negative).
     *
     * @param value The value by which the player's lifepoints will be altered.
     * @param capValue An optional cap value to limit the change in lifepoints (default is 0).
     *                 If provided, it must have the same sign as the value parameter.
     * @throws IllegalArgumentException If the cap value and value parameter have different signs.
     *
     * The caps never move the value the other way (the same rule as SkillSet.alterCurrentLevel): with 115/99 Hitpoints after a
     * Saradomin brew a shark or a Guthan's heal used to put the player back on 99, and a drain of 1 took a boosted 104 prayer to 99.
     */
    fun alterLifepoints(
        value: Int,
        capValue: Int = 0,
    ) {
        check(capValue == 0 || capValue < 0 && value < 0 || capValue > 0 && value >= 0) {
            "Cap value and alter value must always be the same signum (+ or -)."
        }
        val altered =
            when {
                capValue > 0 -> max(getCurrentLifepoints(), min(getCurrentLifepoints() + value, getMaximumLifepoints() + capValue))
                capValue < 0 -> min(getCurrentLifepoints(), max(getCurrentLifepoints() + value, getMaximumLifepoints() + capValue))
                value < 0 -> getCurrentLifepoints() + value
                else -> max(getCurrentLifepoints(), min(getMaximumLifepoints(), getCurrentLifepoints() + value))
            }
        val newLevel = max(0, altered)
        val curLevel = getCurrentLifepoints()

        if (newLevel != curLevel) {
            setCurrentLifepoints(newLevel)
        }
    }

    fun alterPrayerPoints(
        value: Int,
        capValue: Int = 0,
    ) {
        check(capValue == 0 || capValue < 0 && value < 0 || capValue > 0 && value >= 0) {
            "Cap value and alter value must always be the same signum (+ or -)."
        }
        val altered =
            when {
                capValue > 0 -> max(getCurrentPrayerPoints(), min(getCurrentPrayerPoints() + value, getMaximumPrayerPoints() + capValue))
                capValue < 0 -> min(getCurrentPrayerPoints(), max(getCurrentPrayerPoints() + value, getMaximumPrayerPoints() + capValue))
                value < 0 -> getCurrentPrayerPoints() + value
                else -> max(getCurrentPrayerPoints(), min(getMaximumPrayerPoints(), getCurrentPrayerPoints() + value))
            }
        val newLevel = max(0, altered)
        val curLevel = getCurrentPrayerPoints()

        if (newLevel != curLevel) {
            setCurrentPrayerPoints(newLevel)
        }
    }

    override fun addBlock(block: UpdateBlockType) {
        if (world.playerUpdateBlocks.updateBlocks[block] != null) {
            val bits = world.playerUpdateBlocks.updateBlocks[block]!!
            blockBuffer.addBit(bits.bit)
        }
    }

    override fun hasBlock(block: UpdateBlockType): Boolean {
        // As addBlock: a world without the update-block table (unit tests) has no block of that type.
        val bits = world.playerUpdateBlocks.updateBlocks[block] ?: return false
        return blockBuffer.hasBit(bits.bit)
    }

    /**
     * Applies a forced movement to the player by setting the `forceMovement` property of the block buffer
     * and adding an `UpdateBlockType.FORCE_MOVEMENT` block to the player.
     *
     * @param movement The forced movement to be applied to the player.
     */
    private fun forceMove(movement: ForcedMovement) {
        blockBuffer.forceMovement = movement
        addBlock(UpdateBlockType.FORCE_MOVEMENT)
    }

    /**
     * Applies a forced movement to the player, waits for the specified duration, and then unlocks the player
     * if they were locked during the forced movement. This method is a suspend function and should be called
     * within a coroutine context.
     *
     * @param task The queue task that this method is called within.
     * @param animation The animation the player should use while moving.
     * @param movement The forced movement to be applied to the player.
     * @param cycleDuration The number of game cycles to wait before unlocking the player. Defaults to
     *                      `movement.maxDuration / 30`.
     */
    suspend fun forceMove(
        task: QueueTask,
        animation: Animation,
        movement: ForcedMovement,
        cycleDuration: Int = slideCycles(movement.maxDuration),
    ) {
        if (animation.id != -1) {
            animate(animation.id)
        }
        forceMove(task, movement, cycleDuration)
    }

    /**
     * Owner 2026-10-02 ("after a rock my whole character can noclip everywhere", Trollheim rocks, shortcuts, dungeons,
     * boulders): this used to set [lastTile] to the current tile before moving. [lastTile] is the tile the client last
     * saw - the player update encodes every move as a delta from it ([gg.rsmod.game.sync.segment.PlayerTeleportSegment])
     * and only the post-sync task may set it. When the player had already moved in the same cycle (a second forced
     * move after a first `wait(1)`, which resumes in the cycle it was called in; a moveTo before the slide), the client
     * got the delta from the in-between tile and stood one or more tiles off the server for good, walking every later
     * step from that wrong tile through walls. Each forced move now also ends at least one cycle after it began, so two
     * slides are never sent in one update (only the last one would show).
     */
    suspend fun forceMove(
        task: QueueTask,
        requested: ForcedMovement,
        requestedCycles: Int = slideCycles(requested.maxDuration),
        /**
         * Darkan ports (owner 2026-10-04 "port everything from darkan"): the donor's own client cycles go to the client unchanged -
         * no SlideTiming lead or shortening. Darkan Entity.forceMove sends the caller's raw startClientCycles / speedClientCycles.
         */
        verbatim: Boolean = false,
    ) {
        movementQueue.clear()

        // One shared timing rule for every slide (SlideTiming, owner 2026-10-03 20:58 "not smooth ... stands on the tile"): a phase-1
        // lead while the client still draws the approach (no snap onto the start tile), and no standing glide after a one-shot
        // animation that ends long before the slide. The animation started for the slide in this cycle moves with the lead.
        val animDef =
            if (hasBlock(UpdateBlockType.ANIMATION) && blockBuffer.animation != -1) {
                runCatching { world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, blockBuffer.animation) }.getOrNull()
            } else {
                null
            }
        val plan =
            if (verbatim) {
                gg.rsmod.game.model.SlideTiming.Plan(requested.clientDuration1, requested.clientDuration2, null, 0, null)
            } else gg.rsmod.game.model.SlideTiming.plan(
                clientDuration1 = requested.clientDuration1,
                clientDuration2 = requested.clientDuration2,
                distance = tile.getDistance(requested.finalDestination),
                cyclesSinceStep = world.currentCycle - lastStepCycle,
                anim = animDef,
                animationDelay = blockBuffer.animationDelay,
            )
        val movement = requested.copy(clientDuration1 = plan.clientDuration1, clientDuration2 = plan.clientDuration2)
        if (animDef != null && plan.animationDelay != null) blockBuffer.animationDelay = plan.animationDelay
        val cycleDuration = (requestedCycles - slideCycles(requested.maxDuration) + slideCycles(movement.maxDuration)).coerceAtLeast(1)
        if (plan.lead > 0 || plan.shortenedFrom != null) {
            gg.rsmod.game.model.AvTrace.log {
                "slide PLAYER $username ${tile.x},${tile.z} -> ${requested.finalDestination.x},${requested.finalDestination.z} " +
                    "t1=${requested.clientDuration1}->${movement.clientDuration1} t2=${requested.clientDuration2}->${movement.clientDuration2} " +
                    "lead=${plan.lead} anim=${animDef?.id ?: -1} animDelay=${plan.animationDelay ?: -1}" +
                    (plan.shortenedFrom?.let { " (ended with its animation instead of $it)" } ?: "")
            }
        }

        // The lock the slide found is the one it hands back: an obstacle task that holds a FULL lock around several slides
        // must still hold it after each of them. Ending a slide with NONE unlocked the player halfway through a course
        // obstacle - a walk click then cancelled it and left him mid-air or inside scenery (audit 2026-10-03, owner E17).
        val lockBefore = lock
        if (movement.lock != LockState.NONE) {
            lock = movement.lock
        }

        val before = Tile(tile)
        val startCycle = world.currentCycle
        // The slide is drawn on the straight line: it may pass only the obstacle's own collision (SceneryCrossing, E17).
        judgeCrossing(before, movement.finalDestination, "slide")
        beginTransit(cycleDuration.coerceAtLeast(1))
        moveTo(movement.finalDestination)
        if (tile != movement.finalDestination && tile.sameAs(before)) {
            // Held back by a MoveGate (the Dangerous-area warning): no slide on the client, no stale lock, and no
            // climb animation left looping on the near side (owner 2026-10-03, resetLoopingAnimation).
            if (movement.lock != LockState.NONE) lock = lockBefore
            resetLoopingAnimation()
            return
        }

        forceMove(movement)

        // Resume exactly when the client slide has ended: [cycleDuration] whole game cycles after the update that carried it.
        // A plain `wait(n)` is checked once more in the cycle it was created in (the first suspension of a task resumes a
        // cycle early, plan 8B), so the end is pinned to the cycle counter instead of a countdown.
        val endCycle = startCycle + cycleDuration.coerceAtLeast(1)
        task.wait { world.currentCycle >= endCycle }
        if (movement.lock != LockState.NONE) {
            lock = lockBefore
        }
        // The slide is over on the client now; a looping sequence started for it (rocks climb 740), or a body-holding one-shot
        // longer than the slide (boulder 6978), would otherwise hold the body on the landing while every later step the server
        // takes is drawn nowhere (ROOT_CAUSES #148, owner 2026-10-02 23:58 and 2026-10-03 01:53). A following animate() in
        // the same cycle wins over the reset.
        resetActionAnimation(slideCycles = cycleDuration.coerceAtLeast(1))
    }

    /**
     * A flag that indicates whether the player's weight should be recalculated.
     * The weight calculation is triggered when the player's inventory or equipment changes.
     */
    var calculateWeight = false

    /**
     * A flag that indicates whether the player's bonuses should be recalculated.
     * The bonuses calculation is triggered when the player's equipment changes.
     */
    var calculateBonuses = false

    /**
     * Logic that should be executed every game cycle, before
     * [gg.rsmod.game.sync.task.PlayerSynchronizationTask].
     *
     * Note that this method may be handled in parallel, so be careful with race
     * conditions if any logic may modify other [Pawn]s.
     */
    override fun cycle() {
        if (pendingLogout) {
            /*
             * If a channel is suddenly inactive (disconnected), we don't to
             * immediately unregister the player. However, we do want to
             * unregister the player abruptly if a certain amount of time
             * passes since their channel disconnected.
             */
            if (setDisconnectionTimer) {
                // N29 (owner VRAGEN 20 = A, 2026-10-17, OSRS): an X-logged body stays while it is being hit, but at most 60 seconds -
                // at a boss and in PvP alike (was 250 ticks = 2.5 minutes).
                timers[FORCE_DISCONNECTION_TIMER] = X_LOG_MAX_TICKS
                setDisconnectionTimer = false
            }

            /*
             * Deadman disconnects remain registered while [DEADMAN_LOGOUT_TIMER] is active.
             * Combat owns that timer for both sides of PvP and ordinary-PvM encounters; boss
             * combat deliberately does not arm it. This avoids inferring ownership from stale
             * damage-map entries and gives X-log the same seven-second rule as the logout UI.
             */
            val stopLogout = timers.has(DEADMAN_LOGOUT_TIMER)
            val deadline = if (timers.exists(FORCE_DISCONNECTION_TIMER)) timers[FORCE_DISCONNECTION_TIMER] else 1

            /*
             * Never complete a logout while the death sequence is running. handleLogout()
             * interrupts the queued death, so the player was saved with DEATH_FLAG set, at the
             * death tile, after the loot had already been removed - and the next login re-ran the
             * whole death against whatever they had left. The death queue finishes within a few
             * ticks; the forced-disconnection deadline waits for it too, at most [X_LOG_DEATH_GRACE_TICKS] longer.
             */
            val dying = attr[DEATH_FLAG] == true

            if ((!stopLogout && !dying) || (deadline <= 0 && (!dying || deadline <= -X_LOG_DEATH_GRACE_TICKS))) {
                // TODO: re-enable this after locks are properly checked
                // if (lock.canLogout()) {
                handleLogout()
                return
                // }
            }
        }

        // Audit T-02: pending hits and the varp/skill flush run even when something before them throws
        // (timerCycle already isolates each timer); the failure still reaches the cycle task's log.
        try {
            updateInventory()
            updateEquipment()
            updateBank()
            updateRandomEventGift()
            updateShop()

            if (calculateWeight) {
                calculateWeight()
            }

            if (calculateBonuses) {
                calculateBonuses()
            }

            if (timers.isNotEmpty) {
                timerCycle()
            }
        } finally {
            try {
                hitsCycle()
            } finally {
                updateVarps()
                updateSkills()
            }
        }
    }

    /**
     * Logic that should be executed every game cycle, after
     * [gg.rsmod.game.sync.task.PlayerSynchronizationTask].
     *
     * Note that this method may be handled in parallel, so be careful with race
     * conditions if any logic may modify other [Pawn]s.
     */
    fun postCycle() {
        try {
            // RSPS information overlays (ClientHud): synced last, so the client gets this cycle's final state - after the
            // queues, timers, hits, npc damage and deaths of the cycle.
            val started = System.nanoTime()
            gg.rsmod.game.model.hud.ClientHud.flushGround(this)
            gg.rsmod.game.model.hud.ClientHud.tick?.invoke(this)
            gg.rsmod.game.model.hud.ClientHud.account(world, System.nanoTime() - started)
        } catch (e: Exception) {
            // The overlays are information only: a failing sync must never cost the player this cycle's packets.
            gg.rsmod.game.model.Trace.crash("hud sync for $username", e)
        } finally {
            /*
             * Flush the channel at the end.
             */
            channelFlush()
        }
    }

    /**
     * Updates the player's inventory and sets interface events.
     */
    private fun updateInventory() {
        if (inventory.dirty) {
            // Before inventory 93: the client's spellbook redraw on 93 then already sees the pouch runes (RspsRunePouch).
            inventoryFlushHook?.invoke(this)
            write(UpdateInvFullMessage(containerKey = 93, items = inventory.rawItems))
            sendInventoryEvents()
            inventory.dirty = false
            calculateWeight = true
        }
    }

    /**
     * The inventory tab's (679:0) item ops - the cache gives its slots none. ROOT_CAUSES #143: the client drops these
     * whenever 679 is closed or mounted again (InterfaceManager.closeSubInterface -> resetServerActiveProperties), so they
     * are also sent after every re-mount of the inventory tab (PaneMountHooks, plugins); without them a left click on an
     * item sends nothing at all (2026-10-02: "Pest control teleport does nothing" after the GE's Back button).
     */
    fun sendInventoryEvents() {
        setEvents(interfaceId = 679, to = 27, setting = 0x457D8E)
        setEvents(interfaceId = 679, from = 28, to = 55, setting = 0x200000)
    }

    /**
     * Updates the player's equipment and appearance.
     */
    /** Weapon slot item id at the last equipment flush (-2 = never flushed); see [weaponChanged]. */
    private var lastSyncedWeaponId = -2

    private fun updateEquipment() {
        if (equipment.dirty) {
            write(UpdateInvFullMessage(containerKey = 94, items = equipmentDisplay?.invoke(this, equipment.rawItems) ?: equipment.rawItems))
            equipment.dirty = false
            // RANGED-ZONDER-WAPEN (29-11): the plugins keep the worn weapon's type in an attribute that only the ordinary
            // equip/unequip route refreshed - a weapon removed any other way (::setlvl requirement check, degrade, break,
            // a raid/death strip) left e.g. BOW behind and the bare-handed player "shot" with the fist from range. Any change
            // of the weapon slot (3) now goes through the plugins' one refresh.
            val weaponId = equipment[3]?.id ?: -1
            if (weaponId != lastSyncedWeaponId) {
                lastSyncedWeaponId = weaponId
                weaponChanged?.invoke(this)
            }
            calculateBonuses = true
            calculateWeight = true
            addBlock(UpdateBlockType.APPEARANCE)
        }
    }

    /**
     * Updates the player's bank.
     */
    private fun updateBank() {
        if (bank.dirty) {
            write(UpdateInvFullMessage(containerKey = 95, items = bank.rawItems))
            bank.shift()
            bank.dirty = false
        }
    }

    /**
     * Updates the player's random event gift inventory.
     */
    private fun updateRandomEventGift() {
        if (randomEventGift.dirty) {
            write(UpdateInvFullMessage(containerKey = 307, items = randomEventGift.rawItems))
            randomEventGift.dirty = false
        }
    }

    /**
     * Updates the player's current shop.
     */
    private fun updateShop() {
        if (shopDirty) {
            attr[CURRENT_SHOP_ATTR]?.let { shop ->
                write(
                    UpdateInvFullMessage(
                        containerKey = 4,
                        items =
                            shop.items
                                .map { if (it != null) Item(it.item, it.currentAmount) else null }
                                .toTypedArray(),
                    ),
                )
                // N42/N114: the price of one item of every stock row, which the window shows under the cell (ShopWindowScriptTool).
                write(
                    UpdateInvFullMessage(
                        containerKey = gg.rsmod.game.model.shop.Shop.PRICE_CONTAINER,
                        items =
                            shop.items
                                .map { if (it != null) Item(it.item, shop.currency.priceOf(world, it).coerceAtLeast(0)) else null }
                                .toTypedArray(),
                    ),
                )
                write(
                    UpdateInvFullMessage(
                        containerKey = 6,
                        items =
                            shop.sampleItems
                                .map { if (it != null) Item(it.item, it.currentAmount) else null }
                                .toTypedArray(),
                    ),
                )
            }
            shopDirty = false
        }
    }

    /**
     * Sends the changed varps now instead of at the end of the cycle. N199: an interface whose load script reads varps (the shop
     * window 620 reads its stock container ids) must get them BEFORE it opens - the end-of-cycle flush came after IF_OPENSUB, so a
     * new player's first shop drew container 0 (empty grid, sample headings) until the next opening.
     */
    fun flushVarpsNow() = updateVarps()

    /**
     * Updates the player's varps (variables that are saved on the server and can be synced with the client).
     */
    private fun updateVarps() {
        for (i in 0 until varps.maxVarps) {
            if (varps.isDirty(i)) {
                val varp = varps[i]
                val message =
                    when {
                        varp.state in -Byte.MAX_VALUE..Byte.MAX_VALUE -> VarpSmallMessage(varp.id, varp.state)
                        else -> VarpLargeMessage(varp.id, varp.state)
                    }
                write(message)
            }
        }
        varps.clean()
    }

    /**
     * What the player's follower (familiar or fighting pet) earned per skill since the skills were last sent, in whole experience: part of
     * the totals in [skills]. The client shows it as a small drop of its own under the player's (SPELER-20261228-8, owner 29-12).
     */
    val followerXp = IntArray(25)

    /** Sent just before the new totals; a client that does not know the script ignores it. */
    private fun sendFollowerXp() {
        if (followerXp.all { it == 0 }) return
        val earned = followerXp.indices.filter { followerXp[it] > 0 }.flatMap { listOf(it, followerXp[it]) }
        followerXp.fill(0)
        write(RunClientScriptMessage(FOLLOWER_XP_SCRIPT, *earned.toTypedArray()))
    }

    /**
     * Updates the player's skills.
     */
    private fun updateSkills() {
        sendFollowerXp()
        for (i in 0 until skills.maxSkills) {
            if (skills.isDirty(i)) {
                write(
                    UpdateStatMessage(
                        skill = i,
                        level = skills.getCurrentLevel(i),
                        xp = skills.getCurrentXp(i).toInt(),
                    ),
                )
                skills.clean(i)
            }
        }
    }

    /**
     * Registers this player to the [world].
     */
    fun register(): Boolean = world.register(this)

    /**
     * Handles any logic that should be executed upon log in.
     */
    fun login() {
        if (entityType.isHumanControlled) {
            // Add local player
            gpiLocalPlayers[index] = this
            gpiLocalIndexes[gpiLocalCount++] = index

            // Add external players
            for (i in 1 until 2048) {
                if (i == index) continue
                gpiExternalIndexes[gpiExternalCount++] = i
                gpiTileHashMultipliers[i] =
                    if (i < world.players.capacity) world.players[i]?.tile?.asTileHashMultiplier ?: 0 else 0
            }

            // Send RebuildLoginMessage
            val tiles =
                IntArray(gpiTileHashMultipliers.size).apply {
                    System.arraycopy(gpiTileHashMultipliers, 0, this, 0, size)
                }
            write(RebuildLoginMessage(mapSize, if (forceMapRefresh) 1 else 0, index, tile, tiles, world.xteaKeyService))
        }

        // Update reboot timer if needed
        if (world.rebootTimer != -1) {
            write(UpdateRebootTimerMessage(world.rebootTimer))
        }

        // Initiate player
        initiated = true
        interfaces.displayMode = if (resizableClient) DisplayMode.RESIZABLE_NORMAL else DisplayMode.FIXED

        // Execute login plugins
        world.plugins.executeLogin(this)

        // Check if the player died before logging out
        if (attr[DEATH_FLAG] == true) {
            PlayerDeathAction.handleDeath(this)
        }
    }

    /**
     * Requests for this player to log out. However, the player may not be able
     * to log out immediately under certain circumstances.
     */
    fun requestLogout(deadmanDelayHandled: Boolean = false) {
        if (deadmanDelayHandled) {
            timers.remove(DEADMAN_LOGOUT_TIMER)
        } else if (timers.has(DEADMAN_LOGOUT_TIMER) || timers.has(SKULL_ICON_DURATION_TIMER)) {
            // A dropped channel has no further packets with which to drive SevenSecondAction.
            // Refresh the server-side body hold here so closing the client is never faster than
            // using the visible logout button.
            // Audit X-10: extend only - never shorten a longer hold armed by a pending hit.
            if (!timers.has(DEADMAN_LOGOUT_TIMER) || timers[DEADMAN_LOGOUT_TIMER] < 12) {
                timers[DEADMAN_LOGOUT_TIMER] = 12
            }
        }
        pendingLogout = true
        setDisconnectionTimer = true
    }

    /**
     * Handles the logic that must be executed once a player has successfully
     * logged out. This means all the prerequisites have been met for the player
     * to log out of the [world].
     *
     * The [Client] implementation overrides this method and will handle saving
     * data for the player and call this super method at the end.
     *
     * N56: the player always leaves the world. Each step before the unregister runs under its own
     * non-fatal Throwable net and the unregister sits in a `finally` (2009scape
     * DisconnectionQueue.kt:43-45 `try { finishClear() } finally { removePlayer() }` and :70-71;
     * Void AccountManager.kt:120 queues the removal before the despawn handlers run). A failing step
     * used to leave a ghost in [World.players]: "already online" until a restart, no logout save.
     */
    open fun handleLogout() {
        try {
            logoutStep("interrupt queues") { interruptQueues() }
            logoutStep("unlock") { unlock() }
            logoutStep("instance logout") { world.instanceAllocator.logout(this) }
            logoutStep("logout hooks") { world.plugins.executeLogout(this) }
        } finally {
            world.unregister(this)
        }
    }

    private inline fun logoutStep(
        step: String,
        action: () -> Unit,
    ) {
        try {
            action()
        } catch (e: Throwable) {
            e.rethrowIfFatal()
            gg.rsmod.game.model.Trace.crash("logout step '$step' for $username", e)
        }
    }

    /**
     * Calculates the player's total weight based on the items in their inventory and equipment.
     * Sends an `UpdateRunWeightMessage` to update the client's weight display.
     * This method should be called when there's a change in the player's inventory or equipment.
     */
    private fun calculateWeight() {
        val inventoryWeight = inventory.totalWeight()
        val equipmentWeight = equipment.totalWeight(equipped = true)
        this.weight = inventoryWeight + equipmentWeight
        write(UpdateRunWeightMessage(this.weight.toInt()))
        calculateWeight = false
    }

    /**
     * Calculates the player's total equipment bonuses by iterating through their equipment.
     * The calculated bonuses are stored in the `equipmentBonuses` array.
     * This method should be called when there's a change in the player's equipment.
     */
    fun calculateBonuses() {
        Arrays.fill(equipmentBonuses, 0)
        for (i in 0 until equipment.capacity) {
            val item = equipment[i] ?: continue
            val def = item.getDef(world.definitions)
            def.bonuses.forEachIndexed { index, bonus -> equipmentBonuses[index] += bonus }
            wornBonuses?.invoke(item, equipmentBonuses)
        }
        calculateBonuses = false
    }

    /**
     * Sets event handlers for a specified range of interface components.
     *
     * @param interfaceId The ID of the interface containing the components.
     * @param component The ID of the component within the interface.
     * @param from The starting index of the child components for which the event handlers will be set.
     * @param to The ending index of the child components for which the event handlers will be set.
     * @param setting The setting value for the event handlers (default is 0).
     */
    fun setEvents(
        interfaceId: Int,
        component: Int = 0,
        from: Int = 0,
        to: Int,
        setting: Int = 0,
    ) {
        write(
            IfSetEventsMessage(
                hash = ((interfaceId shl 16) or component),
                fromChild = from,
                toChild = to,
                setting = setting,
            ),
        )
    }

    /**
     * Adds experience points to a specific skill for the player at the player's experience rate ([xpMultiplier]).
     *
     * @param skill The ID of the skill to add experience points to.
     * @param xp The amount of experience points to be added.
     * @param modifiers Whether the rate applies (default true); false = exact XP (AFK area, test bots).
     */
    private var accumulatedTime = 0.0 // Field to store the accumulated time

    fun addXp(
        skill: Int,
        xp: Double,
        modifiers: Boolean = true,
        disableBonusExperience: Boolean = false,
    ) {
        // DGN (owner 2026-10-11): a removed skill (Dungeoneering) never gains XP, whatever route asks.
        if (SkillSet.isRemovedSkill(skill)) return
        if (gg.rsmod.game.model.skill.ExperienceLocks.blocks(this, skill)) return
        val oldXp = skills.getCurrentXp(skill)

        if (oldXp >= SkillSet.MAX_XP) {
            return
        }

        // N92: one rate (the Annihilation tier through XpRates); no level curve, no time-played bonus (varp 1878 stays as it is).
        val modifier = xpMultiplier(skill, modifiers, disableBonusExperience)

        val newXp = min(SkillSet.MAX_XP.toDouble(), (oldXp + (xp * modifier)))

        /*
         * Amount of levels that have increased with the addition of [xp].
         */
        val increment = SkillSet.getLevelForXp(newXp) - SkillSet.getLevelForXp(oldXp)
        val oldTotal = skills.calculateTotalLevel
        /*
         * Updates the XP counter orb
         */
        varps.setState(1801, varps[1801].state + ((xp * modifier) * 10).toInt())

        /*
         * Only increment the 'current' level if it's set at its capped level.
         */
        if (skills.getCurrentLevel(skill) == skills.getMaxLevel(skill)) {
            skills.setBaseXp(skill, newXp)
        } else {
            skills.setXp(skill, newXp)
        }
        attr[EXPERIENCE_UP_SKILL_ID] = skill
        world.plugins.executeSkillExperienceUp(this)
        if (increment > 0) {
            attr[LAST_TOTAL_LEVEL] = oldTotal
            attr[LEVEL_UP_SKILL_ID] = skill
            attr[LEVEL_UP_INCREMENT] = increment
            attr[LEVEL_UP_OLD_XP] = oldXp
            world.plugins.executeSkillLevelUp(this)
        }

        val xpGained = newXp - oldXp
        val timeToSubtract = (xpGained / 85000) * 90
        accumulatedTime += timeToSubtract
        if (timers.has(ANTI_CHEAT_TIMER)) {
            val currentAntiCheatTimer = timers[ANTI_CHEAT_TIMER]
            val subtractableTime = accumulatedTime.toInt()
            accumulatedTime -= subtractableTime
            val newAntiCheatTimer = max(0, currentAntiCheatTimer - subtractableTime)
            timers[ANTI_CHEAT_TIMER] = newAntiCheatTimer
            // writeConsoleMessage("New Time: $newAntiCheatTimer Old Time: $currentAntiCheatTimer Time Subtracted: $subtractableTime Accumulated Time: $accumulatedTime XP: $xpGained")
        }
    }

    /**
     * The factor [addXp] multiplies [skill] experience by - what the player really gains per raw point. No side effects.
     * N92 (owner 2026-10-17): the ONE rate is the Deadman Annihilation tier ([gg.rsmod.game.model.skill.XpRates], installed
     * by the plugins); the 2011 level curve (x1 -> x5) and the time-played bonus XP no longer apply to normal XP.
     * [disableBonusExperience] is kept for the callers' signature and has no effect any more.
     */
    fun xpMultiplier(
        skill: Int,
        modifiers: Boolean = true,
        @Suppress("UNUSED_PARAMETER") disableBonusExperience: Boolean = false,
    ): Double = if (!modifiers) 1.0 else gg.rsmod.game.model.skill.XpRates.of(this, skill)

    /**
     * Interpolates a value based on the given level within a range defined by low and high values.
     *
     * @param low The lower bound of the interpolation range.
     * @param high The upper bound of the interpolation range.
     * @param level The current level to interpolate the value for, starting from 1.
     * @return The interpolated value for the given level.
     */
    fun interpolate(
        low: Double,
        high: Double,
        level: Int,
    ): Double {
        // Calculate the total range between the low and high values
        val range = high - low

        // Determine the increment for each level within the range
        val increment = range / 97

        // Calculate and return the interpolated value based on the level and increment
        return low + increment * (level - 1)
    }

    /**
     * Add loyalty points to this player; stops at 2,147,483,647 (N106, [PointBalance.add]). Returns the new balance.
     */
    fun addLoyalty(amount: Int): Int = PointBalance.add(attr, LOYALTY_POINTS, amount)

    /**
     * Remove loyalty points from this player; refused (false, balance unchanged) when the balance does not hold them (N106).
     */
    fun subtractLoyalty(amount: Int): Boolean = PointBalance.take(attr, LOYALTY_POINTS, amount)

    /**
     * Add slayer points to this player; stops at 2,147,483,647 (N106, [PointBalance.add]). Returns the new balance.
     */
    fun addSlayerPoints(amount: Int): Int = PointBalance.add(attr, SLAYER_POINTS, amount)

    /**
     * Remove slayer points from this player; refused (false, balance unchanged) when the balance does not hold them (N106).
     */
    fun subtractSlayerPoints(amount: Int): Boolean = PointBalance.take(attr, SLAYER_POINTS, amount)

    /**
     * Get the current count of slayer points for this player
     */
    fun getSlayerPointsCount(): Int {
        return attr[SLAYER_POINTS] ?: 0
    }

    /** His client said (`hud can petcolours`) that it reads the colours of a battle pet: [gg.rsmod.game.sync.block.UpdateBlockType.CUSTOMISE]. */
    var readsNpcColours = false
        private set

    /** Also the npcs he already saw before his client said so get their colours. */
    fun readNpcColours() {
        if (readsNpcColours) return
        readsNpcColours = true
        localNpcs.forEach { if (it.blockBuffer.npcColours.isNotEmpty()) it.addBlock(UpdateBlockType.CUSTOMISE) }
    }

    /**
     * @see largeViewport
     */
    fun hasLargeViewport(): Boolean = largeViewport

    /**
     * N462: npcs further than 15 tiles (the 5-bit add delta) reach the client only through the 78 client's NPC_INFO_LARGE (opcode 145,
     * 8-bit deltas). The big ToA rooms turn it on (Zebak 9x9 stood 17 tiles from the landing tile and was never sent). Clients without
     * that packet cannot read it - only content that needs it turns it on.
     */
    fun setLargeViewport(large: Boolean) {
        largeViewport = large
    }

    /**
     * Invoked when the player should close their current interface modal.
     */
    /**
     * Void `character.dead` (PlayerDeath sets it for the whole sequence): a player in the death sequence is dead even when something
     * puts lifepoints back above 0 before the respawn - otherwise the npcs still fighting him hit again, a second death restarted
     * the animation and the item resolution (owner 030147, seen 2026-10-05: death traced twice, 836 played twice, HP 1 at the time).
     * Hits, aggression and combat all ask this.
     */
    override fun isDead(): Boolean = super.isDead() || attr[DEATH_FLAG] == true

    /**
     * Ends the conversation in the chatbox, as every inventory action does in OSRS (HeldOpScript ifClose). Audit 30-12: wearing an item or
     * casting a spell on one left "Yes, please / No, thanks" open, so what the conversation had counted could be alched or worn before the
     * answer - and the answer still paid out. An ongoing fight keeps going ([Pawn.interruptQueues] keepPersistent).
     */
    internal fun closeDialogue() {
        if (interfaces.isOccupied(CHATBOX, 12) || interfaces.isOccupied(CHATBOX, 13)) queues.terminateTasks(keepPersistent = true)
    }

    internal fun closeInterfaceModal() {
        world.plugins.executeModalClose(this)
    }

    fun getNpcKillCount(npcId: Int): Int {
        return attr[NPC_KILL_COUNTS]?.getOrDefault(npcId.toString(), 0) ?: 0
    }

    fun getNpcKillCounts(): MutableMap<String, Int> {
        return attr.getOrDefault(NPC_KILL_COUNTS, mutableMapOf())
    }

    fun incrementNpcKillCount(
        npcId: Int,
        count: Int = 1,
    ) {
        val npcKillCounts = attr.getOrDefault(NPC_KILL_COUNTS, mutableMapOf())
        npcKillCounts[npcId.toString()] = npcKillCounts.getOrDefault(npcId.toString(), 0) + count
        attr[NPC_KILL_COUNTS] = npcKillCounts
    }

    /**
     * Sends an updated friend list to the player.
     *
     * @param loggingOut a friend in the middle of logging out: still registered in the world during on_logout, so shown as
     * offline explicitly (Void `FriendsList` playerDespawn -> `notifyBefriends(online = false)`).
     */
    fun updateFriendList(loggingOut: Player? = null) {
        val friendList = mutableListOf<Friend>()
        friends.forEach { friend ->
            val friendPlayer = world.getPlayerForName(friend)?.takeIf { it !== loggingOut }
            // The 667 client treats world 1 as the local game world. Sending 15
            // makes an actually connected friend render as offline.
            var worldId = if (friendPlayer != null) 1 else 0
            val added = attr[ADDED_FRIEND] == friend
            val playerIsRanked = privilege.id != 0

            // Check to see if this user should show offline, unless the player is a mod+
            if (friendPlayer != null && !playerIsRanked) {
                val displayName = Misc.formatForDisplay(username)
                val playerOnFriendList = friendPlayer.friends.any { Misc.formatForDisplay(it).equals(displayName, ignoreCase = true) }
                val playerOnIgnoreList = friendPlayer.ignoredPlayers.any { Misc.formatForDisplay(it).equals(displayName, ignoreCase = true) }
                // If the friend has their private off, show them as offline
                if (friendPlayer.privateFilterSetting == ChatFilterType.OFF) worldId = 0
                // If the friend has their private on friends, and you're not on their list, show them as offline
                if (friendPlayer.privateFilterSetting == ChatFilterType.FRIENDS && !playerOnFriendList) worldId = 0
                // If the friend has you on their ignore list, show them as offline
                if (playerOnIgnoreList) worldId = 0
            }

            friendList.add(
                Friend(
                    added = added,
                    username = friend,
                    world = worldId,
                    // The rank this player gave the friend in Friends Chat Setup (1108), shown beside the name in the friend list.
                    friendChatRank = world.friendsChat.friendRank(username, friend),
                ),
            )
        }

        write(UpdateFriendListMessage(friendList))
        attr[ADDED_FRIEND] = ""
    }

    /**
     * Updates the friendlists of all players that have this player on their friendlist.
     *
     * Owner bug 2026-10-11 030911 ("messaging friends in the friends list doesnt work"): this used to be a STANDARD queue task
     * on every friend (wait 1 tick, then update). Such a task waits while that friend has a window open and is dropped by any
     * walk/attack/teleport (interruptQueues), so a friend who logged in stayed "Offline" in the list; the 667 friend list
     * (script 125) then gives the row its offline "Message" op, which script 126 answers on the client with "That player is
     * currently offline." - no private message packet ever reached the server. Ported from Void `FriendsList.notifyBefriends`:
     * the update is sent at once, with an explicit online flag for a player who is logging out.
     */
    fun updateOthersFriendLists(online: Boolean = true) {
        val displayName = Misc.formatForDisplay(username)
        world.players.forEach { otherPlayer ->
            if (otherPlayer !== this && otherPlayer.friends.any { Misc.formatForDisplay(it).equals(displayName, ignoreCase = true) }) {
                otherPlayer.updateFriendList(loggingOut = if (online) null else this)
            }
        }
    }

    /**
     * Sends an updated ignore list to the player.
     */
    fun updateIgnoreList() {
        val ignorePlayers = mutableListOf<IgnoredPlayer>()
        ignoredPlayers.forEach { ignoredPlayer ->
            ignorePlayers.add(
                IgnoredPlayer(
                    ignoredPlayer,
                ),
            )
        }

        write(UpdateIgnoreListMessage(ignorePlayers))
    }

    /**
     * Checks if the player is registered to a [PawnList] as they should be
     * solely responsible for write access on the index. Being registered
     * to the list should essentially mean the player is registered to the
     * [world].
     *
     * @return
     * true if the player is registered to a [PawnList].
     */
    val isOnline: Boolean get() = index > 0

    /**
     * Indicates that this player has requested logout and inbound packets must
     * no longer be applied before the next player cycle unregisters them.
     */
    val isLogoutPending: Boolean get() = pendingLogout

    /**
     * Default method to handle any incoming [Message]s that won't be
     * handled unless the [Player] is controlled by a [Client] user.
     */
    abstract fun handleMessages()

    /**
     * Default method to write [Message]s to the attached channel that won't
     * be handled unless the [Player] is controlled by a [Client] user.
     */
    abstract fun write(vararg messages: Message)

    abstract fun write(vararg messages: Any)

    /**
     * Default method to flush the attached channel. Won't be handled unless
     * the [Player] is controlled by a [Client] user.
     */
    abstract fun channelFlush()

    /**
     * Default method to close the attached channel. Won't be handled unless
     * the [Player] is controlled by a [Client] user.
     */
    abstract fun channelClose()

    /**
     * Write a [MessageGameMessage] to the client.
     */
    internal fun writeMessage(message: String) {
        write(MessageGameMessage(type = 0, message = message, username = null))
    }

    /**
     * Write a [MessageGameMessage] to the client.
     */
    internal fun writeFilterableMessage(message: String) {
        write(MessageGameMessage(type = 109, message = message, username = null))
    }

    /**
     * Write a [MessageGameMessage] to the client.
     */
    internal fun writeConsoleMessage(message: String) {
        write(MessageGameMessage(type = 99, message = message, username = null))
    }

    /**
     * Write a [MessagePrivateReceivedMessage] to the client. The client will see a message in their
     * private chat that starts with "From:", with the sender's [gg.rsmod.game.model.social.ChatCrown] in front of the name.
     */
    internal fun receivePrivateMessage(
        message: String,
        crown: Int,
        username: String,
    ) {
        write(
            MessagePrivateReceivedMessage(
                username = username,
                crown = crown,
                messageId = gg.rsmod.game.model.social.ChatMessageIds.next(),
                message = message,
                world = world,
            ),
        )
    }

    /**
     * Write a [MessagePrivateSentMessage] to the client. The client will see a message in their
     * private chat that starts with "To:".
     */
    internal fun sendPrivateMessage(
        message: String,
        username: String,
    ) {
        write(
            MessagePrivateSentMessage(
                username = username,
                message = message,
                world = world,
            ),
        )
    }

    override fun toString(): String =
        MoreObjects
            .toStringHelper(this)
            .add("name", username)
            .add("pid", index)
            .toString()

    companion object {
        /** The chatbox interface; conversations sit on its children 12 and 13. */
        private const val CHATBOX = 752

        /** Our own number (not in the cache): RspsFollowerXp in the client reads it, pairs of skill and experience. */
        const val FOLLOWER_XP_SCRIPT = 78_012

        /** N29: the longest an X-logged (disconnected) player stays in the world: 100 ticks = 60 seconds (OSRS). */
        const val X_LOG_MAX_TICKS = 100

        /** A death sequence that runs at the deadline may finish; a stuck one is cut off after this many ticks more. */
        const val X_LOG_DEATH_GRACE_TICKS = 50

        /**
         * Runs whenever the inventory is sent to the client, just before it (plugins: the rune pouch's runes as client inventory
         * 30001 for the spellbook's rune counter, owner bug 2026-10-04 024552).
         */
        @Volatile
        var inventoryFlushHook: ((Player) -> Unit)? = null

        /**
         * Game cycles a client slide of [clientDuration] client cycles (20 ms, 30 per game cycle) occupies, rounded up: the
         * next movement update may only follow once the slide has visibly ended, or it replaces the slide mid-way (owner
         * priority #1 2026-10-03, plan 8B). Never 0.
         */
        fun slideCycles(clientDuration: Int): Int = Math.ceil(clientDuration / 30.0).toInt().coerceAtLeast(1)

        /**
         * Display-only view of the worn-equipment container (inv 94) sent to the client, set by the plugins module: it may
         * append slots the client draws but the server's equipment never holds - e.g. Dizana's quiver's stored ammunition in
         * the second ammunition slot (387:48, container slot 14). Bonuses, weight and appearance still read [equipment].
         */
        @JvmStatic
        var equipmentDisplay: ((Player, Array<Item?>) -> Array<Item?>)? = null

        /** Called from the equipment flush whenever the weapon slot holds a different item than at the last flush (plugins). */
        @JvmStatic
        var weaponChanged: ((Player) -> Unit)? = null

        /** Corrects the summed bonuses for the state of one worn item, e.g. a shield that is not fully charged (plugins). */
        @JvmStatic
        var wornBonuses: ((gg.rsmod.game.model.item.Item, IntArray) -> Unit)? = null

        /**
         * Look-only override of a worn item in the appearance block: (player, equipment slot, worn item id) -> the item id whose
         * worn model is drawn instead. Bonuses, weight and the equipment container keep the real item (night run 2026-09-19:
         * the max cape "Customise" perk).
         */
        @JvmStatic
        var appearanceItemOverride: ((Player, Int, Int) -> Int)? = null

        /**
         * How many tiles a player can 'see' at a time, normally.
         */
        const val NORMAL_VIEW_DISTANCE = 15

        /**
         * How many tiles a player can 'see' at a time when in a 'large' viewport.
         */
        const val LARGE_VIEW_DISTANCE = 127

        /**
         * How many tiles in each direction a player can see at a given time.
         * This should be as far as players can see entities such as ground items
         * and objects.
         */
        const val TILE_VIEW_DISTANCE = 32

        /** [Player.inBuildArea] for a map [base] and the player's own tile [from] (pure, for tests). */
        fun inBuildArea(
            base: Coordinate?,
            from: Tile,
            target: Tile,
        ): Boolean {
            if (target.height != from.height) return false
            if (base == null) return target.viewableFrom(from, TILE_VIEW_DISTANCE)
            val size = gg.rsmod.game.model.region.Chunk.MAX_VIEWPORT
            return target.x in base.x until base.x + size && target.z in base.z until base.z + size
        }

        const val PRAYER_VARBIT = 9816
    }
}
