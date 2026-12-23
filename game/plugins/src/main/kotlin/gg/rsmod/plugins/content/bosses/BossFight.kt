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

/** One player's scripted boss fight in a private room. It owns its npcs, objects and timers; [close] removes all of it. */
abstract class BossFight(val player: Player, val arena: BossArena, val map: InstancedMap) {
    val world: World get() = player.world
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
    /** Recoil, Vengeance and other reflected damage do nothing to [npc]. */
    open fun recoilImmune(npc: Npc): Boolean = false
    /** Called as [npc] starts to die, once. */
    open fun onNpcDeath(npc: Npc) {}
    /** The player is leaving, whichever way: undo what the fight did to them. */
    protected open fun onClose() {}
    /** The deathbank that keeps the player's items, or null for an ordinary gravestone at the exit. */
    open val retrieval: BossRetrieval.Holder? get() = null

    fun tile(x: Int, z: Int, height: Int = 0) = Tile(map.area.bottomLeftX + x - arena.originX, map.area.bottomLeftZ + z - arena.originZ, height)
    fun osrsX(tile: Tile) = tile.x - map.area.bottomLeftX + arena.originX
    fun osrsZ(tile: Tile) = tile.z - map.area.bottomLeftZ + arena.originZ
    fun owns(npc: Npc) = npcs.any { it === npc }
    fun alive(npc: Npc?) = npc != null && npc.isSpawned() && !npc.isDead()

    fun later(ticks: Int, action: () -> Unit) { events += Event(tick + ticks, action) }

    internal fun cycle() {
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
    fun sound(osrsSynth: Int, cycles: Int = 0) { (BossIds.synth(osrsSynth) ?: return logMissing("synth $osrsSynth")).let { player.playSound(it, delay = cycles) } }

    /** A flight as OSRS sends it: leaves on client cycle [start] and arrives on [end], heights in the packet's own unit. */
    data class Flight(val spot: Int, val start: Int, val end: Int, val from: Int, val to: Int, val angle: Int = 0, val progress: Int = 0)

    fun shoot(npc: Npc, target: Pawn, flight: Flight, from: Tile = npc.getCentreTile()) = fly(flight) { setTiles(start = from, target = target) }
    fun shoot(npc: Npc, target: Tile, flight: Flight, from: Tile = npc.getCentreTile()) = fly(flight) { setTiles(start = from, target = target) }

    private fun fly(flight: Flight, aim: Projectile.Builder.() -> Projectile.Builder) {
        val gfx = BossIds.spot(flight.spot) ?: return logMissing("spotanim ${flight.spot}")
        world.spawn(Projectile.Builder().aim().setGfx(gfx = gfx).setHeights(startHeight = flight.from, endHeight = flight.to)
            .setSlope(angle = flight.angle, steepness = flight.progress)
            .setTimes(delay = flight.start, lifespan = flight.end - flight.start).build())
    }

    // ------------------------------------------------------------------ combat

    /**
     * One rolled attack of [npc] on the player. Accuracy, damage and the protection prayer are all decided now; the hit lands [delay]
     * ticks later. [onLand] runs for an accurate attack, also when a protection prayer took its damage.
     */
    fun attack(npc: Npc, style: CombatClass, maxHit: Int, delay: Int, onLand: () -> Unit = {}) {
        npc.prepareAttack(style, when (style) {
            CombatClass.MELEE -> StyleType.CRUSH
            CombatClass.RANGED -> StyleType.RANGED
            else -> StyleType.MAGIC
        }, WeaponStyle.ACCURATE)
        val accurate = when (style) {
            CombatClass.MELEE -> MeleeCombatFormula.getUnprotectedAccuracy(npc, player)
            CombatClass.RANGED -> RangedCombatFormula.getUnprotectedAccuracy(npc, player)
            else -> MagicCombatFormula.getUnprotectedAccuracy(npc, player)
        } >= world.randomDouble()
        // A deflect curse is handled inside dealHit, as for every other monster.
        val blocked = player.isProtectedFrom(style) && !AncientCurses.deflects(player, style)
        npc.dealHit(target = player, maxHit = maxHit.toDouble(), landHit = accurate && !blocked, delay = delay,
            onHit = { if (accurate) onLand() },
            hitType = when (style) { CombatClass.MELEE -> HitType.MELEE; CombatClass.RANGED -> HitType.RANGE; else -> HitType.MAGIC })
    }

    fun distance(npc: Npc): Int {
        val o = npc.tile
        val s = npc.getSize()
        return maxOf(o.x - player.tile.x, player.tile.x - (o.x + s - 1), o.z - player.tile.z, player.tile.z - (o.z + s - 1), 0)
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

/** Every running private boss fight: entry, the one-tick clock, attack rules and every way out. */
object BossFights {
    private val INSIDE = AttributeKey<Int>(persistenceKey = "boss_fight_exit")
    private val fights = LinkedHashMap<Player, BossFight>()

    fun of(player: Player): BossFight? = fights[player]
    fun of(npc: Npc): BossFight? = fights.values.firstOrNull { it.owns(npc) }
    fun inArena(player: Player): Boolean = fights[player]?.map?.area?.contains(player.tile) == true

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
        player.world.instanceAllocator.release(player.world, fight.map)
        player.persistNow()
    }

    fun cycle(world: World) {
        for (fight in fights.values.toList()) {
            val player = fight.player
            if (player.world !== world) continue
            if (!player.isOnline || !fight.map.area.contains(player.tile)) { leave(player, moveOutside = false); continue }
            try {
                fight.cycle()
            } catch (e: Exception) {
                println("PROBLEM BOSS ${fight.arena.key}: fight of ${player.username} closed after an error")
                gg.rsmod.game.model.Trace.crash("boss fight ${fight.arena.key}", e)
                leave(player)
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
        (attacker as? Npc)?.let(::of)?.let { return target === it.player && !it.player.isDead() }
        val npc = target as? Npc ?: return true
        val fight = of(npc) ?: return true
        val credited = attacker as? Player ?: attacker.attr[DAMAGE_CREDIT_ATTR]?.get()
        return credited === fight.player && fight.mayAttack(npc)
    }

    fun recoilImmune(npc: Npc): Boolean = of(npc)?.recoilImmune(npc) == true

    fun npcDeath(npc: Npc) { of(npc)?.onNpcDeath(npc) }
}

/** Replaces the damage of every hit on this npc by [change] just before it lands. */
fun Npc.changeIncomingDamage(change: (Hit, Int) -> Int) {
    hitModifier = { hit -> hit.hitmarks.forEach { it.damage = change(hit, it.damage) } }
}
