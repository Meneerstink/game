package gg.rsmod.plugins.content.bosses.kraken

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRoom
import gg.rsmod.plugins.content.bosses.kraken.KrakenRules.Kind

/**
 * Everything that lives in a whirlpool of the Kraken Cove: the boss with his four tentacles in the shared pool ([room]) or in a private
 * one ([map]), and the cave krakens in the rest of the cove. A whirlpool is disturbed, what comes out attacks whoever did that and later
 * whoever attacks it, and after its death the whirlpool comes back. Rules and sources: [KrakenRules].
 */
class KrakenFight(player: Player, arena: BossArena, map: InstancedMap?, private val room: BossRoom?, spots: List<Spot>) : BossFight(player, arena, map) {
    /** A whirlpool with its south-west tile. */
    data class Spot(val kind: Kind, val x: Int, val z: Int)

    private class Pool(val spot: Spot) {
        val kind get() = spot.kind
        var npc: Npc? = null
        var up = false
        var target: Player? = null
        var nextAt = 0
    }

    private val pools = spots.map(::Pool)
    private val boss: Pool? = pools.firstOrNull { it.kind == Kind.KRAKEN }
    /** The Kraken is dead: he and all his tentacles come back together. */
    private var together = false
    private var explosive = false

    /** The surfaced Kraken, for the health bar. */
    val kraken: Npc? get() = boss?.takeIf { it.up }?.npc?.takeIf(::alive)

    init { pools.forEach(::fill) }

    fun inside(who: Player): Boolean = who.isOnline && !who.isDead() && if (room != null) who.tile in room else map?.area?.contains(who.tile) == true
    override fun listeners(): List<Player> = room?.players(world) ?: listOf(player)

    private fun poolOf(npc: Npc) = pools.firstOrNull { it.npc === npc }
    override fun mayAttack(npc: Npc): Boolean = poolOf(npc)?.up == true && alive(npc)
    override fun mayFight(other: Player, npc: Npc): Boolean {
        if (!inside(other)) return false
        if (poolOf(npc) == null) return false
        if (KrakenCove.onTask(other)) return true
        if (world.plugins.notifyAttackRefusal) KrakenCove.refuse(other, KrakenCove.LEAVE_KRAKEN)
        return false
    }

    // ------------------------------------------------------------------ whirlpools

    private fun fill(pool: Pool) {
        if (pool.npc != null) return
        pool.up = false
        pool.target = null
        pool.npc = spawn(pool.kind.whirlpool, tile(pool.spot.x, pool.spot.z))
    }

    private fun surface(pool: Pool, disturber: Player?, attackDelay: Int = 0) {
        if (pool.up || pool.npc == null) return
        pool.npc?.let(::remove)
        val npc = spawn(pool.kind.surfaced, tile(pool.spot.x, pool.spot.z))
        pool.npc = npc ?: return
        pool.up = true
        pool.target = disturber?.takeIf(::inside)
        pool.nextAt = tick + 1 + attackDelay
        animate(npc, pool.kind.rise)
    }

    fun disturb(by: Player, npc: Npc) {
        val pool = poolOf(npc) ?: return
        if (pool.up || !inside(by)) return
        if (!KrakenCove.onTask(by)) { KrakenCove.refuse(by, KrakenCove.LEAVE_KRAKEN); return }
        if (pool === boss) {
            if (explosive) return
            if (pools.any { it !== boss && it.npc != null && !it.up }) { by.message("Nothing happens."); return }
        }
        surface(pool, by)
    }

    /** A fishing explosive on the great whirlpool wakes all of them, the tentacles first. */
    fun throwExplosive(by: Player, npc: Npc, item: Int) {
        val pool = poolOf(npc) ?: return
        if (pool !== boss || pool.up) { by.message("Nothing interesting happens."); return }
        if (explosive || !inside(by)) return
        if (!KrakenCove.onTask(by)) { KrakenCove.refuse(by, KrakenCove.LEAVE_KRAKEN); return }
        if (!by.inventory.remove(item, 1).hasSucceeded()) return
        explosive = true
        val away = distance(npc, by.tile)
        val end = KrakenRules.explosiveEnd(away)
        by.faceTile(npc.getCentreTile())
        animate(by, ANIM_THROW)
        BossIds.spot(SPOT_THROW)?.let { by.graphic(it, 96) }
        BossIds.spot(EXPLOSIVE.spot)?.let { shoot(by, npc, EXPLOSIVE.copy(start = KrakenRules.EXPLOSIVE_START, end = end)) }
        by.playSound(2379, delay = end)
        later(KrakenRules.tentaclesRise(away)) {
            if (!inside(by) || pool.up || pool.npc == null) { explosive = false; return@later }
            pools.filter { it !== boss }.forEach { surface(it, by, KrakenRules.RISE_ATTACK_DELAY) }
            later(KrakenRules.KRAKEN_AFTER) {
                explosive = false
                surface(pool, by, KrakenRules.RISE_ATTACK_DELAY)
            }
        }
    }

    // ------------------------------------------------------------------ the fight

    override fun onTick() {
        for (pool in pools) {
            val npc = pool.npc ?: continue
            if (!pool.up || !alive(npc)) continue
            val target = pool.target?.takeIf { inside(it) && distance(npc, it.tile) <= LOSE_SIGHT }
            if (target == null) {
                if (pool.target != null) { pool.target = null; npc.resetFacePawn() }
                continue
            }
            npc.facePawn(target)
            if (tick < pool.nextAt) continue
            val away = distance(npc, target.tile)
            if (away > KrakenRules.REACH || !world.collision.raycast(npc.tile, npc.getSize(), npc.getSize(), target.tile, 1, 1, projectile = true)) continue
            pool.nextAt = tick + pool.kind.attackTicks
            attack(pool, npc, target, away)
        }
    }

    private fun attack(pool: Pool, npc: Npc, target: Player, away: Int) {
        val end = KrakenRules.flightEnd(away)
        animate(npc, pool.kind.attack)
        shoot(npc, target, Flight(pool.kind.projectile, start = 0, end = end, from = 43, to = 31))
        val accurate = attack(npc, CombatClass.MAGIC, pool.kind.maxHit, KrakenRules.hitTicks(away), target, typeless = pool.kind.typeless)
        if (accurate) BossIds.spot(pool.kind.impact)?.let { target.graphic(it, 96, end) } else target.graphic(SPLASH, 96, end)
    }

    /** Only Magic does its full damage; whoever hits something without a target becomes that target. */
    override fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int {
        val pool = poolOf(npc) ?: return damage
        // OSRS: cave krakens are immune to thralls.
        if (attacker !is Player) return if (pool.kind == Kind.CAVE_KRAKEN) 0 else damage
        if (pool.target == null) pool.target = attacker
        if (type == HitType.MELEE) attacker.message("You can't attack it properly like that.")
        return KrakenRules.damageTaken(type, damage)
    }

    override fun onNpcDeath(npc: Npc) {
        val pool = poolOf(npc) ?: return
        pool.npc = null
        pool.up = false
        when {
            pool.kind == Kind.CAVE_KRAKEN -> later(pool.kind.deathTicks + KrakenRules.CAVE_RESPAWN) { fill(pool) }
            pool === boss -> krakenDied()
            // Killed while the Kraken is up it stays away until all of them come back.
            boss?.up == true || together -> Unit
            else -> later(pool.kind.deathTicks + KrakenRules.TENTACLE_RESPAWN) { if (boss?.up != true && !together) fill(pool) }
        }
    }

    private fun krakenDied() {
        together = true
        for (tentacle in pools) {
            val npc = tentacle.npc ?: continue
            tentacle.npc = null
            tentacle.up = false
            npc.resetFacePawn()
            animate(npc, tentacle.kind.death)
            later(tentacle.kind.deathTicks) { remove(npc) }
        }
        later(Kind.KRAKEN.deathTicks + KrakenRules.RESPAWN.random()) {
            together = false
            pools.forEach(::fill)
        }
    }

    /** Its loot is given; the engine takes the body away. */
    fun gone(npc: Npc) = release(npc)

    /** Loot in the lake cannot be picked up: the Kraken's lands on the shore, a cave kraken's under who killed it. */
    fun lootTile(npc: Npc, killer: Player): Tile = if (npc.id == BossIds.npc(Kind.KRAKEN.surfaced)) tile(SHORE_X, SHORE_Z) else Tile(killer.tile)

    companion object {
        const val ANIM_THROW = 385
        const val SPOT_THROW = 50
        private val EXPLOSIVE = Flight(49, start = 0, end = 0, from = 41, to = 0, angle = 50, progress = 32)
        private const val SPLASH = 85
        private const val LOSE_SIGHT = 16
        const val SHORE_X = 2280
        const val SHORE_Z = 10031

        fun ready() = BossIds.ready(npcs = Kind.values().flatMap { listOf(it.whirlpool, it.surfaced) }, regions = listOf(KrakenCove.REGION),
            locs = listOf(KrakenCove.LOC_CREVICE_IN, KrakenCove.LOC_CREVICE_OUT),
            seqs = Kind.values().flatMap { listOf(it.rise, it.attack, it.death) } + ANIM_THROW,
            spots = Kind.values().flatMap { listOf(it.projectile, it.impact) } + EXPLOSIVE.spot + SPOT_THROW)

        val EXPLOSIVES = listOf(Items.FISHING_EXPLOSIVE, Items.FISHING_EXPLOSIVE_6664)
    }
}
