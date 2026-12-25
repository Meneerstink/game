package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.*
import gg.rsmod.game.model.path.MeleeReach
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.strategy.NaivePathFindingStrategy
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.STUN_TIMER
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/**
 * The part of the map one private boss room copies, in OSRS coordinates: [chunksX] x [chunksZ] map chunks from ([originX], [originZ]),
 * both multiples of 8. The source squares are looked up in [BossIds] because an import may have put them elsewhere.
 */
data class BossArena(val key: String, val originX: Int, val originZ: Int, val chunksX: Int, val chunksZ: Int, val exit: Tile, val planes: Int = 1) {
    val regions: Set<Int> = buildSet {
        for (x in 0 until chunksX) for (z in 0 until chunksZ) add(regionOf(originX + x * 8, originZ + z * 8))
    }

    fun chunks(region: (Int) -> Int?): InstancedChunkSet? {
        val builder = InstancedChunkSet.Builder()
        for (x in 0 until chunksX) for (z in 0 until chunksZ) {
            val osrsX = originX + x * 8
            val osrsZ = originZ + z * 8
            val local = region(regionOf(osrsX, osrsZ)) ?: return null
            for (plane in 0 until planes)
                builder.set(x, z, plane, 0, Tile((local ushr 8) * 64 + osrsX % 64, (local and 255) * 64 + osrsZ % 64, plane))
        }
        return builder.build()
    }

    private fun regionOf(x: Int, z: Int) = ((x shr 6) shl 8) or (z shr 6)
}

/**
 * One scripted boss fight: in a player's private room ([map]), or in a [BossRoom] on the real map, where [map] is null and the OSRS
 * coordinates are the real ones. It owns its npcs, objects and timers; [close] removes all of it.
 */
abstract class BossFight(player: Player, val arena: BossArena, val map: InstancedMap?) {
    /** Whom the boss fights. In a shared room it goes to the next player inside when this one leaves. */
    var player: Player = player
        internal set
    val world: World = player.world
    var tick = 0
        private set
    var closed = false
        private set
    protected val npcs = mutableListOf<Npc>()
    private val objects = mutableListOf<DynamicObject>()
    private data class Event(val tick: Int, val action: () -> Unit)
    private val events = mutableListOf<Event>()

    protected abstract fun onTick()
    abstract fun mayAttack(npc: Npc): Boolean
    /** Whether [other] and [npc] may fight each other; a private fight has one player. */
    open fun mayFight(other: Player, npc: Npc): Boolean = other === player
    /** In a shared room: whether the fight goes to the next player inside when [player] leaves. */
    open val handsOver: Boolean get() = true
    /** Recoil, Vengeance and other reflected damage do nothing to [npc]. */
    open fun recoilImmune(npc: Npc): Boolean = false
    /** What is left of [damage] that [attacker] rolls on [npc], before xp and hitsplat. */
    open fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int = damage
    /** Called as [npc] starts to die, once. */
    open fun onNpcDeath(npc: Npc) {}
    /** The player is leaving, whichever way: undo what the fight did to them. */
    protected open fun onClose() {}
    /** Who hears the fight. */
    protected open fun listeners(): List<Player> = listOf(player)
    /** The deathbank that keeps the player's items, or null for an ordinary gravestone at the exit. */
    open val retrieval: BossRetrieval.Holder? get() = null

    private val shiftX = map?.let { it.area.bottomLeftX - arena.originX } ?: 0
    private val shiftZ = map?.let { it.area.bottomLeftZ - arena.originZ } ?: 0
    fun tile(x: Int, z: Int, height: Int = 0) = Tile(x + shiftX, z + shiftZ, height)
    fun osrsX(tile: Tile) = tile.x - shiftX
    fun osrsZ(tile: Tile) = tile.z - shiftZ
    fun owns(npc: Npc) = npcs.any { it === npc }
    fun alive(npc: Npc?) = npc != null && npc.isSpawned() && !npc.isDead()

    fun later(ticks: Int, action: () -> Unit) { events += Event(tick + ticks, action) }

    /** While true nothing in the fight moves on: no attacks, no timers. */
    protected open fun paused(): Boolean = false

    internal fun cycle() {
        if (paused()) return
        tick++
        val due = events.filter { it.tick <= tick }
        events.removeAll(due)
        for (event in due) if (!closed) event.action()
        if (!closed) onTick()
    }

    internal fun close() {
        if (closed) return
        closed = true
        onClose()
        events.clear()
        npcs.toList().forEach(::remove)
        objects.toList().forEach(::remove)
    }

    // ------------------------------------------------------------------ npcs and objects

    fun spawn(osrsNpc: Int, at: Tile): Npc? {
        val id = BossIds.npc(osrsNpc) ?: return missing("npc $osrsNpc")
        val npc = Npc(id, at, world)
        npc.respawnOverride = false
        npc.naivePathfinding = true
        if (!world.spawn(npc)) return missing("spawn of npc $osrsNpc at $at")
        npcs += npc
        return npc
    }

    /** [npc] is dying and leaves the world by itself, also when the fight closes before that. */
    protected fun release(npc: Npc) { npcs.removeAll { it === npc } }

    fun remove(npc: Npc) {
        npcs.removeAll { it === npc }
        if (npc.isSpawned()) world.remove(npc)
    }

    fun place(osrsLoc: Int, at: Tile, rotation: Int = 0, type: Int = 10): DynamicObject? {
        val id = BossIds.loc(osrsLoc) ?: return missing("loc $osrsLoc")
        return DynamicObject(id, type, rotation, at).also { world.spawn(it); objects += it }
    }

    fun remove(obj: DynamicObject) {
        objects.remove(obj)
        if (obj.isSpawned(world)) world.remove(obj)
    }

    // ------------------------------------------------------------------ looks and sounds (OSRS ids)

    fun animate(pawn: Pawn, osrsSeq: Int) { (BossIds.seq(osrsSeq) ?: return logMissing("seq $osrsSeq")).let { pawn.animate(it) } }
    fun sound(osrsSynth: Int, cycles: Int = 0) { (BossIds.synth(osrsSynth) ?: return logMissing("synth $osrsSynth")).let { id -> listeners().forEach { it.playSound(id, delay = cycles) } } }

    /** A flight as OSRS sends it: leaves on client cycle [start] and arrives on [end], heights in the packet's own unit. */
    data class Flight(val spot: Int, val start: Int, val end: Int, val from: Int, val to: Int, val angle: Int = 0, val progress: Int = 0)

    fun shoot(npc: Pawn, target: Pawn, flight: Flight, from: Tile = npc.getCentreTile()) = fly(flight) { setTiles(start = from, target = target) }
    fun shoot(npc: Npc, target: Tile, flight: Flight, from: Tile = npc.getCentreTile()) = fly(flight) { setTiles(start = from, target = target) }

    private fun fly(flight: Flight, aim: Projectile.Builder.() -> Projectile.Builder) {
        val gfx = BossIds.spot(flight.spot) ?: return logMissing("spotanim ${flight.spot}")
        world.spawn(Projectile.Builder().aim().setGfx(gfx = gfx).setHeights(startHeight = flight.from, endHeight = flight.to)
            .setSlope(angle = flight.angle, steepness = flight.progress)
            .setTimes(delay = flight.start, lifespan = flight.end - flight.start).build())
    }

    // ------------------------------------------------------------------ combat

    /**
     * One rolled attack of [npc] on [target]. Accuracy, damage and the protection prayer are all decided now; the hit lands [delay]
     * ticks later. [onLand] runs for an accurate attack, also when a protection prayer took its damage. A [typeless] attack goes through
     * protection prayers. Returns whether it was accurate.
     */
    fun attack(npc: Npc, style: CombatClass, maxHit: Int, delay: Int, target: Player = player, typeless: Boolean = false, onLand: () -> Unit = {}): Boolean {
        npc.prepareAttack(style, when (style) {
            CombatClass.MELEE -> StyleType.CRUSH
            CombatClass.RANGED -> StyleType.RANGED
            else -> StyleType.MAGIC
        }, WeaponStyle.ACCURATE)
        val accurate = when (style) {
            CombatClass.MELEE -> MeleeCombatFormula.getUnprotectedAccuracy(npc, target)
            CombatClass.RANGED -> RangedCombatFormula.getUnprotectedAccuracy(npc, target)
            else -> MagicCombatFormula.getUnprotectedAccuracy(npc, target)
        } >= world.randomDouble()
        // A deflect curse is handled inside dealHit, as for every other monster.
        val blocked = !typeless && target.isProtectedFrom(style) && !AncientCurses.deflects(target, style)
        npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = accurate && !blocked, delay = delay,
            onHit = { if (accurate) onLand() }, applyDeflectProtection = !typeless,
            hitType = when (style) { CombatClass.MELEE -> HitType.MELEE; CombatClass.RANGED -> HitType.RANGE; else -> HitType.MAGIC })
        return accurate
    }

    fun distance(npc: Npc, to: Tile = player.tile): Int {
        val o = npc.tile
        val s = npc.getSize()
        return maxOf(o.x - to.x, to.x - (o.x + s - 1), o.z - to.z, to.z - (o.z + s - 1), 0)
    }

    fun meleeReach(npc: Npc): Boolean = distance(npc) == 0 ||
        MeleeReach.bordersWithoutWall(world.collision, player.tile, 1, 1, npc.tile, npc.getSize(), npc.getSize())

    /** One step of the way to the player's side, as OSRS npcs walk (CoxRoom.chase: a plain walk to his own tile sticks on a diagonal). */
    fun chase(npc: Npc) {
        if (npc.timers.has(FROZEN_TIMER) || npc.timers.has(STUN_TIMER)) return
        val size = npc.getSize()
        val request = PathRequest.Builder().setPoints(Tile(npc.tile), Tile(player.tile)).setSourceSize(size, size).setTargetSize(1, 1)
            .setTouchRadius(1).build()
        val route = NaivePathFindingStrategy(world.collision, npc).calculateRoute(request)
        npc.walkPath(route.path, MovementQueue.StepType.NORMAL, detectCollision = true)
    }

    /** A free tile next to the player for a loot-side object, north-east first. */
    fun freeTileBeside(): Tile = listOf(Direction.NORTH_EAST, Direction.NORTH, Direction.EAST, Direction.SOUTH_EAST, Direction.NORTH_WEST,
        Direction.SOUTH, Direction.WEST, Direction.SOUTH_WEST).map { player.tile.step(it) }
        .firstOrNull { !world.collision.isClipped(it) } ?: Tile(player.tile)

    protected fun <T> missing(what: String): T? { logMissing(what); return null }
    private fun logMissing(what: String) = println("PROBLEM BOSS ${arena.key}: $what is missing")
}

/** Every running boss fight, private or in a [BossRoom]: entry, the one-tick clock, attack rules and every way out. */
object BossFights {
    private val INSIDE = AttributeKey<Int>(persistenceKey = "boss_fight_exit")
    private val fights = LinkedHashMap<Player, BossFight>()

    fun of(player: Player): BossFight? = fights[player]
    fun of(npc: Npc): BossFight? = fights.values.firstOrNull { it.owns(npc) } ?: rooms.firstNotNullOfOrNull { room -> room.fight?.takeIf { it.owns(npc) } }
    fun inArena(player: Player): Boolean = fights[player]?.map?.area?.contains(player.tile) == true

    /** The shared rooms on the real map; a plugin adds its own once its import is complete. */
    val rooms = mutableListOf<BossRoom>()
    fun roomOf(tile: Tile): BossRoom? = rooms.firstOrNull { tile in it }

    /** Puts [player] on [arrival] (OSRS coordinates) of a fresh copy of [arena]; null when there is no room for it. */
    fun <T : BossFight> start(player: Player, arena: BossArena, arrivalX: Int, arrivalZ: Int, create: (Player, InstancedMap) -> T): T? {
        if (player.isDead() || fights.containsKey(player)) return null
        val chunks = arena.chunks(BossIds::region) ?: return null
        val config = InstancedMapConfiguration.Builder().setOwner(player.uid).setExitTile(arena.exit)
            .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT).addAttribute(InstancedMapAttribute.DEALLOCATE_ON_DEATH).build()
        val map = player.world.instanceAllocator.allocate(player.world, chunks, config) ?: return null
        val fight = create(player, map)
        fights[player] = fight
        player.attr[INSIDE] = arena.exit.as30BitInteger
        player.teleportTo(fight.tile(arrivalX, arrivalZ))
        player.persistNow()
        return fight
    }

    fun leave(player: Player, moveOutside: Boolean = true) {
        val fight = fights.remove(player) ?: return
        fight.close()
        player.attr.remove(INSIDE)
        if (moveOutside) player.teleportTo(fight.arena.exit)
        fight.map?.let { player.world.instanceAllocator.release(player.world, it) }
        player.persistNow()
    }

    fun cycle(world: World) {
        for (fight in fights.values.toList()) {
            val player = fight.player
            if (player.world !== world) continue
            if (!player.isOnline || fight.map?.area?.contains(player.tile) != true) { leave(player, moveOutside = false); continue }
            try {
                fight.cycle()
            } catch (e: Exception) {
                println("PROBLEM BOSS ${fight.arena.key}: fight of ${player.username} closed after an error")
                gg.rsmod.game.model.Trace.crash("boss fight ${fight.arena.key}", e)
                leave(player)
            }
        }
        for (room in rooms) {
            try {
                room.cycle(world)
            } catch (e: Exception) {
                println("PROBLEM BOSS ${room.arena.key}: the room was reset after an error")
                gg.rsmod.game.model.Trace.crash("boss room ${room.arena.key}", e)
                room.empty()
            }
        }
    }

    /** A login inside a room that no longer exists goes to that boss's exit. */
    fun recover(player: Player) {
        val exit = player.attr[INSIDE] ?: return
        player.attr.remove(INSIDE)
        player.moveTo(Tile.from30BitHash(exit))
    }

    fun canAttack(attacker: Pawn, target: Pawn): Boolean {
        (attacker as? Npc)?.let { npc -> of(npc)?.let { return target is Player && !target.isDead() && it.mayFight(target, npc) } }
        val npc = target as? Npc ?: return true
        val fight = of(npc) ?: return rooms.none { it.waits(npc) }
        val credited = attacker as? Player ?: attacker.attr[DAMAGE_CREDIT_ATTR]?.get() as? Player
        return credited != null && fight.mayAttack(npc) && fight.mayFight(credited, npc)
    }

    fun recoilImmune(npc: Npc): Boolean = of(npc)?.recoilImmune(npc) == true

    /** Hook of dealHit for every attack on a boss npc. */
    fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int = of(npc)?.damageTaken(npc, attacker, type, damage) ?: damage

    fun npcDeath(npc: Npc) { of(npc)?.onNpcDeath(npc) }
}

/** Replaces the damage of every hit on this npc by [change] just before it lands. */
fun Npc.changeIncomingDamage(change: (Hit, Int) -> Int) {
    hitModifier = { hit -> hit.hitmarks.forEach { it.damage = change(hit, it.damage) } }
}
