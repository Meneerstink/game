package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.ForcedMovement
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.creditedPlayer
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import java.awt.Polygon
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * The Alchemical Hydra: a private copy of its laboratory and the four-phase fight. Order, places and effects: Zenyte
 * (kebos/alchemicalhydra); numbers and rules: OSRS Wiki 'Alchemical Hydra' and its strategies (23-12-2026), which win where they
 * differ: the shield stops 75% (Zenyte 25%), one hit of 35 in phases two and three, 55 when enraged, 25 plus a 5x5 burn from fire.
 */
object AlchemicalHydra : CombatScript() {
    override val ids = intArrayOf(KaruulmHydraIds.HYDRA)

    enum class Phase(
        val form: Int,
        /** The highest share of its health this phase starts at. */
        val below: Double,
        val vent: Vent?,
        val special: Int,
        val ranged: Int,
        val magic: Int,
        val sway: Int,
        /** Hits of one attack and the most each deals without empowerment. */
        val hits: Int,
        val maxHit: Int,
        val speed: Int,
        /** Standard attacks between two specials; the first one always comes after three. */
        val every: Int,
    ) {
        POISON(KaruulmHydraIds.HYDRA, 1.0, Vent.RED, KaruulmHydraIds.POISON_SPECIAL, KaruulmHydraIds.POISON_RANGED, KaruulmHydraIds.POISON_MAGIC, KaruulmHydraIds.SWAY_1, 2, 17, 6, 9),
        LIGHTNING(KaruulmHydraIds.HYDRA_LIGHTNING, 0.75, Vent.GREEN, KaruulmHydraIds.LIGHTNING_SPECIAL, KaruulmHydraIds.LIGHTNING_RANGED, KaruulmHydraIds.LIGHTNING_MAGIC, KaruulmHydraIds.SWAY_2, 1, 35, 6, 9),
        FLAME(KaruulmHydraIds.HYDRA_FLAME, 0.5, Vent.BLUE, KaruulmHydraIds.FLAME_SPECIAL, KaruulmHydraIds.FLAME_RANGED, KaruulmHydraIds.FLAME_MAGIC, KaruulmHydraIds.SWAY_3, 1, 35, 6, 21),
        ENRAGED(KaruulmHydraIds.HYDRA_ENRAGED, 0.25, null, -1, KaruulmHydraIds.ENRAGED_RANGED, KaruulmHydraIds.ENRAGED_MAGIC, -1, 1, 55, 4, 9),
    }

    enum class Vent(val x: Int, val z: Int, val gfx: Int) {
        RED(1371, 10263, KaruulmHydraIds.GFX_VENT_RED),
        GREEN(1371, 10272, KaruulmHydraIds.GFX_VENT_GREEN),
        BLUE(1362, 10272, KaruulmHydraIds.GFX_VENT_BLUE),
    }

    /** What the hydra does with its next attack. */
    enum class Move { MAGIC, RANGED, SPECIAL }

    /** The order of attacks, apart from the world so it can be tested. */
    class Rhythm(var magic: Boolean) {
        var phase = Phase.POISON
            private set
        private var sinceSpecial = 0
        private var specialDone = false
        private var inStyle = 0

        fun enter(next: Phase) {
            phase = next
            sinceSpecial = 0
            specialDone = false
            inStyle = 0
        }

        fun next(): Move {
            if (sinceSpecial >= (if (specialDone) phase.every else FIRST_SPECIAL)) {
                sinceSpecial = 0
                specialDone = true
                return Move.SPECIAL
            }
            // Three attacks a style; the enraged hydra changes with every attack and starts with the opposite of its last one.
            if (inStyle >= (if (phase == Phase.ENRAGED) 1 else STYLE_ATTACKS) || (phase == Phase.ENRAGED && inStyle == 0 && !specialDone && sinceSpecial == 0)) {
                magic = !magic
                inStyle = 0
            }
            inStyle++
            sinceSpecial++
            return if (magic) Move.MAGIC else Move.RANGED
        }

        /** Its heads sway back when the attack just made was the last of its style. */
        fun sways() = phase != Phase.ENRAGED && inStyle >= STYLE_ATTACKS
    }

    const val STYLE_ATTACKS = 3
    const val FIRST_SPECIAL = 3
    const val RANGE = 3
    const val RESPAWN = 43
    const val SHIELD_TAKES = 0.25
    const val EMPOWER_STEP = 0.05
    const val EMPOWER_MAX = 1.5
    const val POOL_TICKS = 16
    const val LIGHTNING_TICKS = 12
    const val LIGHTNING_MAX = 22
    const val FIRE_TICKS = 42
    const val FIRE_MAX = 25
    const val TRAIL_TICKS = 16
    const val HELD_TICKS = 7

    val OUTSIDE = Tile(1352, 10250, 0)
    private val CENTRE = Tile(1364, 10265, 0) // south-west tile of the hydra when it stands in the middle
    private const val SIZE = 6
    private const val ANIM_CLIMB = 839
    private const val ANIM_SHOVED = 1114
    private const val BASE_X = 1344
    private const val BASE_Z = 10240
    private const val CHUNKS_X = 5
    private const val CHUNKS_Z = 6

    val SESSION = AttributeKey<Session>()
    private val sessions = HashMap<Player, Session>()

    fun session(player: Player): Session? = sessions[player]

    /**
     * The room of this hydra. A respawn clears every attribute of an npc (NpcDeathAction.reset), so after a kill the room itself says which
     * hydra is its own: without that she chose her target and never attacked again (SPELER-20270101-17).
     */
    fun session(npc: Npc): Session? = npc.attr[SESSION] ?: remembered(npc, sessions.values)?.also { npc.attr[SESSION] = it }

    internal fun remembered(npc: Npc, rooms: Collection<Session>): Session? = rooms.firstOrNull { !it.finished && it.isOf(npc) }

    /** The test chamber starts at the alchemical doors; west of them is the safe observation room. */
    fun inChamber(source: Tile) = source.x >= 1356

    fun onTask(player: Player): Boolean {
        if (gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player)) return true
        if ((player.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] ?: 0) <= 0) return false
        return player.getSlayerAssignment() == SlayerAssignment.HYDRAS || player.getSlayerAssignment() == SlayerAssignment.ALCHEMICAL_HYDRA
    }

    fun refusal(player: Player, npc: Npc): String? {
        val session = session(npc) ?: return null
        if (session.transforming) return "You cannot attack the Alchemical Hydra while it's transforming."
        if (gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player)) return null
        if (!onTask(player) || !SlayerTaskTable.matches(player, npc)) return "You can only attack the Alchemical Hydra while on a Hydras slayer task."
        return null
    }

    // -------------------------------------------------------------------------------------------------------------------- room

    const val RETRIEVAL_FEE = 100_000

    /** OSRS Wiki "Orrvor quo Maten": he keeps what an unsafe death in the lair costs you, for 100,000 coins. */
    val ORRVOR = BossRetrieval.Holder("alchemical_hydra",
        place = "the Karuulm Slayer Dungeon, with Orrvor quo Maten",
        message = "Orrvor quo Maten has retrieved some of your items. You can collect them from him in the Karuulm Slayer Dungeon.",
        reminder = "<col=ff3045>You have items stored in an item retrieval service. Please visit Orrvor quo Maten in the Karuulm Slayer Dungeon. If you die again before retrieving them, they will be lost.</col>",
        fee = { RETRIEVAL_FEE })

    /** Who keeps the items of a death right now: Orrvor inside the lair, nobody outside it. */
    fun retrieval(player: Player): BossRetrieval.Holder? = ORRVOR.takeIf { session(player)?.inside() == true }

    class Session(val player: Player, val map: InstancedMap) {
        lateinit var hydra: Npc
        var rhythm = Rhythm(player.world.random(1) == 0)
        val phase get() = rhythm.phase
        var shielded = true
        var empowered = 1.0
        var transforming = false
        var ventDelay = 10
        var range = RANGE

        /** Burning tiles (packed) and the cycle they go out. */
        val fires = HashMap<Tile, Int>()
        val pools = HashSet<Tile>()
        var fireSafeUntil = 0
        var finished = false

        fun isOf(npc: Npc) = ::hydra.isInitialized && hydra === npc

        fun at(x: Int, z: Int) = Tile(map.area.bottomLeftX + 8 + x - BASE_X, map.area.bottomLeftZ + 8 + z - BASE_Z, 0)

        fun at(tile: Tile) = at(tile.x, tile.z)

        fun source(tile: Tile) = Tile(tile.x - map.area.bottomLeftX - 8 + BASE_X, tile.z - map.area.bottomLeftZ - 8 + BASE_Z, tile.height)

        fun inside() = !finished && player.isOnline && map.area.contains(player.tile)

        fun inChamber() = inside() && inChamber(source(player.tile))

        fun reset() {
            rhythm = Rhythm(player.world.random(1) == 0)
            shielded = true
            empowered = 1.0
            transforming = false
            range = RANGE
            fires.clear()
            pools.clear()
        }
    }

    private fun chunks(): InstancedChunkSet {
        val builder = InstancedChunkSet.Builder()
        for (x in 0 until CHUNKS_X) for (z in 0 until CHUNKS_Z) builder.set(1 + x, 1 + z, 0, 0, Tile(BASE_X + x * 8, BASE_Z + z * 8, 0))
        return builder.build()
    }

    /** Over the rocks into a room of his own. */
    fun enter(player: Player) {
        if (player.isDead() || sessions[player]?.inside() == true) return
        val world = player.world
        sessions.remove(player)?.finished = true
        val config =
            InstancedMapConfiguration.Builder()
                .setOwner(player.uid)
                .setExitTile(OUTSIDE)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT, InstancedMapAttribute.OBJECTS_OVERFLOW_INTO_NEIGHBOUR_CHUNK)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_DEATH)
                .setGroundItemDespawnCycles(LOOT_TICKS)
                .build()
        val map = world.instanceAllocator.allocate(world, chunks(), config)
        if (map == null) {
            player.message("The laboratory is not available right now. Try again in a moment.")
            return
        }
        val session = Session(player, map)
        val hydra = Npc(KaruulmHydraIds.HYDRA, session.at(CENTRE), world)
        hydra.respawns = true
        hydra.attr[SESSION] = session
        session.hydra = hydra
        if (!world.spawn(hydra)) {
            world.instanceAllocator.release(world, map)
            player.message("The laboratory is not available right now. Try again in a moment.")
            return
        }
        sessions[player] = session
        player.moveTo(session.at(OUTSIDE))
        player.timers[KaruulmArea.HEAT] = 1
        player.queue {
            wait(1)
            climb(this, player, session.at(OUTSIDE.x, OUTSIDE.z + 2))
            player.filterableMessage("You climb over the rocks.")
        }
        world.queue {
            while (session.inside()) {
                tick(session)
                wait(1)
            }
            session.finished = true
            if (sessions[player] === session) sessions.remove(player)
        }
    }

    /** He died in here: the room is his no longer. True = he respawns like after any other death, not at the door (boss_fights.plugin.kts). */
    fun died(player: Player): Boolean = sessions.remove(player)?.also { it.finished = true } != null

    /** Back over the rocks: the room and what still lies in it are gone. */
    fun leave(player: Player) {
        val session = sessions[player] ?: return
        player.queue {
            climb(this, player, session.at(OUTSIDE))
            session.finished = true
            sessions.remove(player)
            player.moveTo(OUTSIDE)
            player.world.instanceAllocator.release(player.world, session.map)
        }
    }

    private suspend fun climb(task: QueueTask, player: Player, to: Tile) {
        player.animate(ANIM_CLIMB)
        val move =
            ForcedMovement.of(player.tile, to, clientDuration1 = 0, clientDuration2 = 60, directionAngle = Direction.between(player.tile, to).ordinal, lockState = LockState.FULL)
        player.forceMove(task, move)
    }

    /** Through the alchemical doors: open while the hydra is dead or nobody is in with it, jammed during the fight. */
    fun door(player: Player) {
        val session = sessions[player] ?: return
        val source = session.source(player.tile)
        val alive = session.hydra.isSpawned() && !session.hydra.isDead() && !session.hydra.invisible
        if (inChamber(source)) {
            if (alive) {
                player.message("The doors are jammed shut while the Alchemical Hydra is in the room.")
                return
            }
            player.walkTo(session.at(1354, source.z), gg.rsmod.game.model.MovementQueue.StepType.FORCED_WALK, detectCollision = false)
            return
        }
        player.walkTo(session.at(1357, source.z), gg.rsmod.game.model.MovementQueue.StepType.FORCED_WALK, detectCollision = false)
        session.ventDelay = 10
    }

    // -------------------------------------------------------------------------------------------------------- the room's own tick

    private fun tick(session: Session) {
        val player = session.player
        val hydra = session.hydra
        val now = player.world.currentCycle
        session.fires.entries.removeIf { it.value <= now }
        if (!session.inChamber() || player.isDead()) return
        if (hydra.isSpawned() && !hydra.isDead() && !hydra.invisible && hydra.getCombatTarget() == null && !session.transforming) hydra.attack(player)
        vents(session)
        if (session.pools.contains(player.tile)) {
            player.hit(5 + player.world.random(7), HitType.POISON, source = hydra)
            player.poison(4)
        }
        if (now >= session.fireSafeUntil && session.fires.containsKey(player.tile)) scorch(session)
    }

    private fun vents(session: Session) {
        val world = session.player.world
        val player = session.player
        val hydra = session.hydra
        when (session.ventDelay) {
            5 -> Vent.values().forEach { world.spawn(TileGraphic(session.at(it.x, it.z), it.gfx, 0)) }
            3 ->
                if (session.phase != Phase.ENRAGED) {
                    Vent.values().firstOrNull { player.tile.sameAs(session.at(it.x, it.z)) }?.let {
                        player.hit(10 + world.random(10), HitType.REGULAR_HIT, source = hydra)
                        player.filterableMessage("The chemical burns you as it cascades over you.")
                    }
                    val vent = Vent.values().firstOrNull { covers(hydra, session.at(it.x, it.z)) }
                    if (vent != null && !hydra.isDead() && !hydra.invisible && !session.transforming) sprayed(session, vent)
                }
            0 -> session.ventDelay = 8
        }
        session.ventDelay--
    }

    fun covers(npc: Npc, tile: Tile) = tile.x in npc.tile.x until npc.tile.x + SIZE && tile.z in npc.tile.z until npc.tile.z + SIZE

    /** The right chemical takes its shield away, a wrong one makes it hit harder. */
    fun sprayed(session: Session, vent: Vent) {
        if (vent == session.phase.vent) {
            if (!session.shielded) return
            session.shielded = false
            session.hydra.forceChat("Roaaaaaaaaaaar!")
            session.player.filterableMessage("The chemicals neutralise the Alchemical Hydra's defence!")
        } else {
            session.empowered = (session.empowered + EMPOWER_STEP).coerceAtMost(EMPOWER_MAX)
            session.player.filterableMessage("The chemicals are absorbed by the Alchemical Hydra; empowering it further!")
        }
    }

    /** Every hit on it: a quarter while it is shielded, and the phase it leaves it in. */
    fun onHit(session: Session, hit: gg.rsmod.game.model.Hit) {
        if (session.shielded && session.phase != Phase.ENRAGED && hit.creditedPlayer() != null) {
            hit.hitmarks.forEach { it.damage = (it.damage * SHIELD_TAKES).toInt() }
            session.player.filterableMessage("The Alchemical Hydra's defences partially absorb your attack!")
        }
        val left = session.hydra.getCurrentLifepoints() - hit.hitmarks.sumOf { it.damage }
        if (left > 0) changePhase(session, left)
    }

    fun phaseAt(share: Double): Phase = Phase.values().last { share <= it.below }

    private fun changePhase(session: Session, lifepoints: Int) {
        if (session.transforming) return
        val next = phaseAt(lifepoints.toDouble() / session.hydra.getMaximumLifepoints())
        if (next.ordinal <= session.phase.ordinal) return
        val hydra = session.hydra
        val world = hydra.world
        val life = WildernessBossLife.token(hydra)
        session.transforming = true
        session.pools.clear()
        val (form, lose, arrive) =
            when (next) {
                Phase.LIGHTNING -> Triple(KaruulmHydraIds.TO_LIGHTNING, KaruulmHydraIds.LOSE_HEAD_1, KaruulmHydraIds.ARRIVE_1)
                Phase.FLAME -> Triple(KaruulmHydraIds.TO_FLAME, KaruulmHydraIds.LOSE_HEAD_2, KaruulmHydraIds.ARRIVE_2)
                else -> Triple(KaruulmHydraIds.TO_ENRAGED, KaruulmHydraIds.LOSE_HEAD_3, KaruulmHydraIds.ARRIVE_3)
            }
        val delay = if (next == Phase.FLAME) 2 else 3
        world.queue {
            hydra.stopMovement()
            hydra.setTransmogId(form)
            hydra.animate(lose)
            wait(delay)
            if (!WildernessBossLife.active(hydra, life)) return@queue
            hydra.setTransmogId(next.form)
            hydra.animate(arrive)
            wait(1)
            if (!WildernessBossLife.active(hydra, life)) return@queue
            session.rhythm.enter(next)
            session.shielded = next != Phase.ENRAGED
            session.range = RANGE
            session.transforming = false
            if (next == Phase.ENRAGED) session.player.message("The Alchemical Hydra becomes enraged!")
            changePhase(session, hydra.getCurrentLifepoints())
        }
    }

    // ------------------------------------------------------------------------------------------------------------------- fight

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        val session = session(npc) ?: return
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            if (!session.inChamber()) break
            if (session.transforming) {
                it.wait(1)
                continue
            }
            npc.facePawn(target)
            var speed = 1
            if (target is Player && npc.moveToAttackRange(it, target, distance = session.range, projectile = true)) {
                speed = session.phase.speed
                when (val move = session.rhythm.next()) {
                    Move.SPECIAL ->
                        when (session.phase) {
                            Phase.LIGHTNING -> lightning(session)
                            Phase.FLAME -> flames(it, session)
                            else -> poison(session)
                        }
                    else -> standard(session, move == Move.MAGIC)
                }
            }
            npc.postAttackLogic(target)
            it.wait(speed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private class Shot(val gfx: Int, val from: Int, val to: Int, val delay: Int, val angle: Int, val time: Int, val perTile: Int) {
        fun lifespan(distance: Int) = delay + time + distance * perTile

        fun ticks(distance: Int) = max(1, lifespan(distance) / 30)
    }

    private val MAGIC = Shot(KaruulmIds.PROJ_HYDRA_MAGIC, 22, 12, 30, 10, 30, 5)
    private val RANGED = Shot(KaruulmIds.PROJ_HYDRA_RANGED, 42, 32, 30, 2, 15, 5)
    private val POISON = Shot(KaruulmIds.PROJ_POISON, 65, 0, 37, 2, 15, 10)
    private val BALL = Shot(KaruulmHydraIds.PROJ_LIGHTNING_CENTRE, 65, 0, 37, 2, 15, 5)
    private val CURRENT = Shot(KaruulmHydraIds.PROJ_LIGHTNING_CORNER, 40, 0, 15, 2, 15, 0)
    private val FLAME = Shot(KaruulmHydraIds.PROJ_FLAME, 42, 0, 37, 2, 15, 5)

    private fun distance(a: Tile, b: Tile) = max(abs(a.x - b.x), abs(a.z - b.z))

    private fun fire(session: Session, from: Tile, to: Tile, shot: Shot, target: Pawn? = null): Int {
        val d = distance(from, to)
        val builder = Projectile.Builder().setGfx(gfx = shot.gfx).setHeights(startHeight = shot.from, endHeight = shot.to)
        if (target != null) builder.setTiles(start = from, target = target) else builder.setTiles(start = from, target = to)
        session.player.world.spawn(builder.setSlope(angle = shot.angle, steepness = 64).setTimes(delay = shot.delay, lifespan = shot.lifespan(d)).build())
        return shot.ticks(d)
    }

    /** Where the heads are that throw: offsets from the middle per eighth of a turn the hydra looks at (Zenyte get*HeadLocation). */
    private val RANGED_HEAD = listOf(-2 to -1, -1 to 1, 0 to 1, 1 to 1, 2 to 0, 2 to -1, 1 to -1, 0 to -2)
    private val MAGIC_HEAD = listOf(1 to -1, 0 to -2, -1 to -1, -1 to 1, -2 to 1, 0 to 2, 1 to 2, 2 to 0)

    /** 0 = south, clockwise in eighths, as the client's 2048 unit angle (Zenyte DirectionUtil.getFaceDirection). */
    fun eighth(dx: Int, dz: Int): Int = ((Math.atan2(-dx.toDouble(), -dz.toDouble()) * 325.949).toInt() and 0x7FF) / 256

    private fun head(npc: Npc, target: Tile, heads: List<Pair<Int, Int>>): Tile {
        val centre = npc.getCentreTile()
        val (x, z) = heads[eighth(target.x - centre.x, target.z - centre.z)]
        return centre.transform(x, z)
    }

    fun maxHit(phase: Phase, empowered: Double): Int = if (phase == Phase.ENRAGED) phase.maxHit else ceil(phase.maxHit * empowered).toInt()

    private fun standard(session: Session, magic: Boolean) {
        val npc = session.hydra
        val target = session.player
        val phase = session.phase
        if (magic) npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE) else npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(if (magic) phase.magic else phase.ranged)
        val shot = if (magic) MAGIC else RANGED
        val max = maxHit(phase, session.empowered).toDouble()
        repeat(phase.hits) { n ->
            val from = if (n == 0) npc.getCentreTile() else head(npc, target.tile, if (magic) MAGIC_HEAD else RANGED_HEAD)
            val delay = fire(session, from, target.tile, shot, target)
            val accuracy = if (magic) MagicCombatFormula.getAccuracy(npc, target) else RangedCombatFormula.getAccuracy(npc, target)
            val land = accuracy >= npc.world.randomDouble()
            npc.dealHit(target = target, maxHit = max, landHit = land, delay = delay, hitType = if (magic) HitType.MAGIC else HitType.RANGE)
        }
        if (!session.rhythm.sways()) return
        val life = WildernessBossLife.token(npc)
        npc.world.queue {
            wait(3)
            if (WildernessBossLife.active(npc, life) && session.phase == phase && !session.transforming) npc.animate(phase.sway)
        }
    }

    // ------------------------------------------------------------------------------------------------------------------- poison

    /** Four or five blobs: one on the player, the rest around him. Each splashes 3x3 and leaves a pool on its own tile. */
    private fun poison(session: Session) {
        val npc = session.hydra
        val player = session.player
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        val phase = session.phase
        val base = Tile(player.tile)
        npc.animate(if (phase == Phase.POISON) phase.special else if (world.random(1) == 0) phase.ranged else phase.magic)
        val tiles = mutableListOf(base)
        (-2..2).flatMap { x -> (-2..2).map { z -> base.transform(x, z) } }
            .filter { !it.sameAs(base) && inChamber(session.source(it)) && !world.collision.isClipped(it) }
            .shuffled(java.util.Random(world.random(Int.MAX_VALUE - 1).toLong()))
            .take(3 + world.random(1))
            .forEach { tiles += it }
        tiles.forEach { tile ->
            val delay = fire(session, npc.getCentreTile(), tile, POISON)
            world.queue {
                wait(delay)
                if (!session.inside()) return@queue
                world.spawn(TileGraphic(tile, KaruulmIds.GFX_POISON_SPLASH, 0))
                wait(1)
                if (!session.inside() || player.isDead()) return@queue
                if (distance(player.tile, tile) <= 1) {
                    player.hit(1 + world.random(6), HitType.POISON, source = npc)
                    player.poison(if (tile.sameAs(base)) 6 else 4)
                }
                world.spawn(TileGraphic(tile, KaruulmCombat.poolGfx(npc, tile), 0))
                if (!WildernessBossLife.active(npc, life) || session.phase != phase || session.transforming) return@queue
                session.pools.add(tile)
                wait(POOL_TICKS)
                session.pools.remove(tile)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------- lightning

    private val CORNERS = listOf(1372 to 10263, 1372 to 10272, 1362 to 10263, 1361 to 10272)

    /** One tile towards the player, diagonals included. */
    fun follow(from: Tile, to: Tile): Tile = from.transform((to.x - from.x).coerceIn(-1, 1), (to.z - from.z).coerceIn(-1, 1))

    /** A ball in the middle of the room; four currents run from the corners towards the player. They vanish with the phase. */
    private fun lightning(session: Session) {
        val npc = session.hydra
        val player = session.player
        val world = npc.world
        val life = WildernessBossLife.token(npc)
        npc.animate(session.phase.special)
        val centre = session.at(1367, 10268)
        fun on() = session.inside() && !player.isDead() && WildernessBossLife.active(npc, life) && session.phase == Phase.LIGHTNING && !session.transforming
        val delay = fire(session, npc.getCentreTile(), centre, BALL)
        CORNERS.forEachIndexed { index, (x, z) ->
            world.queue {
                wait(delay + index)
                if (!on()) return@queue
                if (index <= 1) world.spawn(TileGraphic(centre, KaruulmHydraIds.PROJ_LIGHTNING_CENTRE, 0))
                var at = session.at(x, z)
                wait(fire(session, centre, at, CURRENT))
                for (t in 1..LIGHTNING_TICKS) {
                    if (!on()) return@queue
                    at = follow(at, player.tile)
                    world.spawn(TileGraphic(at, KaruulmHydraIds.GFX_LIGHTNING, 0))
                    if (at.sameAs(player.tile)) {
                        player.message("<col=ff0000>The electricity temporarily paralyzes you!</col>")
                        player.freeze(2) {}
                        player.hit(world.random(LIGHTNING_MAX), HitType.REGULAR_HIT, source = npc)
                        return@queue
                    }
                    wait(1)
                }
            }
        }
    }

    // -------------------------------------------------------------------------------------------------------------------- flames

    private fun poly(vararg xz: Int) = Polygon(IntArray(xz.size / 2) { xz[it * 2] }, IntArray(xz.size / 2) { xz[it * 2 + 1] }, xz.size / 2)

    /** The eight slices of floor the hydra can set alight, seen from the middle. */
    enum class Slice(val direction: Direction, internal val area: Polygon) {
        NORTH(Direction.NORTH, poly(1365, 10279, 1365, 10271, 1369, 10271, 1369, 10279)),
        SOUTH(Direction.SOUTH, poly(1369, 10265, 1365, 10265, 1365, 10257, 1369, 10257)),
        WEST(Direction.WEST, poly(1364, 10270, 1356, 10270, 1356, 10266, 1364, 10266)),
        EAST(Direction.EAST, poly(1378, 10270, 1370, 10270, 1370, 10266, 1378, 10266)),
        SOUTH_WEST(Direction.SOUTH_WEST, poly(1356, 10257, 1359, 10257, 1366, 10264, 1366, 10265, 1364, 10265, 1364, 10267, 1356, 10259)),
        NORTH_WEST(Direction.NORTH_WEST, poly(1356, 10279, 1356, 10276, 1363, 10269, 1364, 10269, 1364, 10271, 1366, 10271, 1358, 10279)),
        NORTH_EAST(Direction.NORTH_EAST, poly(1378, 10279, 1376, 10279, 1368, 10271, 1370, 10271, 1370, 10269, 1371, 10269, 1378, 10276)),
        SOUTH_EAST(Direction.SOUTH_EAST, poly(1378, 10257, 1375, 10257, 1368, 10264, 1368, 10265, 1370, 10265, 1370, 10267, 1378, 10259)),
        ;

        /** OSRS coordinates of the tiles in this slice. */
        val tiles: List<Pair<Int, Int>> by lazy {
            val b = area.bounds
            (b.x..b.x + b.width).flatMap { x -> (b.y..b.y + b.height).map { z -> x to z } }.filter { (x, z) -> area.contains(x, z) }
        }
    }

    /** Which two slices burn, one on each side of the player, and where the fire that follows him starts. */
    enum class Wall(val trailX: Int, val trailZ: Int, val first: Slice, val second: Slice) {
        NORTH_WEST(1363, 10271, Slice.NORTH, Slice.WEST),
        SOUTH_WEST(1363, 10264, Slice.SOUTH, Slice.WEST),
        NORTH_EAST(1370, 10271, Slice.NORTH, Slice.EAST),
        SOUTH_EAST(1370, 10264, Slice.SOUTH, Slice.EAST),
        NORTH(1367, 10272, Slice.NORTH_EAST, Slice.NORTH_WEST),
        SOUTH(1366, 10263, Slice.SOUTH_EAST, Slice.SOUTH_WEST),
        EAST(1371, 10267, Slice.SOUTH_EAST, Slice.NORTH_EAST),
        WEST(1362, 10267, Slice.SOUTH_WEST, Slice.NORTH_WEST),
        ;

        companion object {
            fun of(player: Tile): Wall {
                listOf(Slice.NORTH, Slice.SOUTH, Slice.EAST, Slice.WEST).firstOrNull { it.area.contains(player.x, player.z) }?.let { return valueOf(it.name) }
                return when {
                    player.x < 1367 && player.z < 10268 -> SOUTH_WEST
                    player.x < 1367 -> NORTH_WEST
                    player.x > 1367 && player.z < 10268 -> SOUTH_EAST
                    else -> NORTH_EAST
                }
            }
        }
    }

    private fun light(session: Session, tile: Tile, delay: Int) {
        session.fires[tile] = session.player.world.currentCycle + FIRE_TICKS
        session.player.world.spawn(TileGraphic(tile, KaruulmHydraIds.GFX_FIRE, 0, delay))
    }

    /** It walks to the middle, holds the player where he stands, sets the floor on both his sides alight and sends a fire after him. */
    private suspend fun flames(task: QueueTask, session: Session) {
        val npc = session.hydra
        val player = session.player
        val world = npc.world
        val centre = session.at(CENTRE)
        fun on() = session.inChamber() && !player.isDead() && !npc.isDead() && session.phase == Phase.FLAME && !session.transforming
        npc.resetFacePawn()
        npc.walkTo(centre)
        for (t in 1..12) {
            if (npc.tile.sameAs(centre) || !on()) break
            task.wait(1)
        }
        if (!on() || !npc.tile.sameAs(centre)) return
        var wall = Wall.of(session.source(player.tile))
        if (covers(npc, player.tile)) {
            val start = session.at(wall.trailX, wall.trailZ)
            val border = (1363..1370).flatMap { x -> (10264..10271).map { z -> x to z } }.filter { (x, z) -> x == 1363 || x == 1370 || z == 10264 || z == 10271 }
            shove(player, border.map { (x, z) -> session.at(x, z) }.minByOrNull { (it.x - start.x) * (it.x - start.x) + (it.z - start.z) * (it.z - start.z) }!!)
            player.message("The Alchemical Hydra forces you out from beneath itself.")
            task.wait(1)
            wall = Wall.of(session.source(player.tile))
        }
        if (player.freeze(HELD_TICKS) {}) player.message("The Alchemical Hydra temporarily stuns you.")
        task.wait(1)
        for (slice in listOf(wall.first, wall.second)) {
            if (!on()) return
            npc.faceTile(npc.getCentreTile().transform(slice.direction.getDeltaX() * 4, slice.direction.getDeltaZ() * 4))
            npc.animate(session.phase.special)
            task.wait(1)
            if (!on()) return
            slice.tiles.map { (x, z) -> session.at(x, z) }.filterNot { world.collision.isClipped(it) }.forEach { light(session, it, distance(it, npc.getCentreTile()) * 5) }
            task.wait(2)
        }
        task.wait(2)
        if (!on()) return
        npc.facePawn(player)
        npc.animate(session.phase.special)
        val start = session.at(wall.trailX, wall.trailZ)
        val delay = fire(session, npc.getCentreTile(), start, FLAME)
        session.range = 16
        world.queue {
            wait(delay)
            if (!on()) return@queue
            var at = start
            light(session, at, 0)
            for (t in 0..TRAIL_TICKS) {
                if (!on()) return@queue
                // Two tiles a tick while he is more than two away, one every other tick when he is close.
                val steps = if (distance(at, player.tile) > 2) 2 else if (t % 2 == 1) 1 else 0
                repeat(steps) { n ->
                    val next = follow(at, player.tile)
                    if (!session.fires.containsKey(next) && !world.collision.isClipped(next)) {
                        at = next
                        light(session, at, if (n == 0 && steps == 2) 15 else 30)
                    }
                }
                wait(1)
            }
            wait(FIRE_TICKS - TRAIL_TICKS - 9)
            session.range = RANGE
        }
        // Wiki: it does not attack for roughly seven ticks after the fire is on its way.
        task.wait(HELD_TICKS - Phase.FLAME.speed)
    }

    /** Up to 25 and out of the fire, then five more hits of 5. */
    private fun scorch(session: Session) {
        val player = session.player
        val world = player.world
        session.fireSafeUntil = world.currentCycle + 2
        player.hit(world.random(FIRE_MAX), HitType.REGULAR_HIT, source = session.hydra)
        player.message("The fire scorches you leaving a lingering burn...")
        player.forceChat("Yowch!")
        val free =
            (-5..5).flatMap { x -> (-5..5).map { z -> player.tile.transform(x, z) } }
                .filter { !session.fires.containsKey(it) && !world.collision.isClipped(it) && inChamber(session.source(it)) && !covers(session.hydra, it) }
                .minByOrNull { distance(it, player.tile) * 100 + abs(it.x - player.tile.x) + abs(it.z - player.tile.z) }
        if (free != null) shove(player, free)
        val burn = Any()
        player.attr[BURN] = burn
        world.queue {
            repeat(5) {
                wait(2)
                if (!player.isOnline || player.isDead() || player.attr[BURN] !== burn) return@queue
                player.hit(5, HitType.REGULAR_HIT)
            }
        }
    }

    private val BURN = AttributeKey<Any>()

    private fun shove(player: Player, to: Tile) {
        if (player.tile.sameAs(to)) return
        player.interruptQueues()
        player.queue {
            val move =
                ForcedMovement.of(player.tile, to, clientDuration1 = 0, clientDuration2 = 30, directionAngle = Direction.between(player.tile, to).ordinal, lockState = LockState.FULL)
            player.animate(ANIM_SHOVED)
            player.forceMove(this, move)
        }
    }

    private const val LOOT_TICKS = 3 * 60 * 60 * 1000 / 600
}
