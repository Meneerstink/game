package gg.rsmod.plugins.content.areas.kourend.lizardmen

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLife
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import kotlin.math.abs
import kotlin.math.max

/**
 * The lizardman shamans of the Kebos Lowlands: in the canyon, in the caves (on a Slayer task only) and in the temple under Molch.
 * Rules and numbers: OSRS Wiki 'Lizardman shaman', its Strategies and 'Spawn (lizardman shaman)' (23-12-2026); effects and timing:
 * Zenyte LizardmanShaman / LizardmanSpawn and the captured attacks behind the shamans of the Chambers of Xeric (ShamansRoom).
 */
object LizardmanShamans : CombatScript() {
    val CANYON = intArrayOf(15481, 15482)
    val CAVES = intArrayOf(15484, 15485)
    const val TEMPLE = 15486
    const val SPAWN = 15483

    override val ids = CANYON + CAVES + TEMPLE

    const val MELEE_MAX = 31
    const val RANGED_MAX = 21
    val ACID = 20..30
    val STOMP = 20..25
    val BURST = 5..10
    const val ACID_POISON = 10

    const val RANGED = 17602 // OSRS 7193
    const val MELEE = 17598 // 7158
    const val BLOCK = 17603 // 7194
    const val DEATH = 17604 // 7196
    private const val JUMP = 17596 // 7152
    private const val LAND = 17595 // 6946
    private const val SPAWN_READY = 17599 // 7159
    private const val SPAWN_APPEARS = 17600 // 7160
    private const val ACID_LANDS = 3405 // 1294
    private const val SPAWN_BURSTS = 3406 // 1295

    val SPIT = KaruulmCombat.Shot(3403, 70, 15, 60, 5, 35) // 1291
    private val ACID_SHOT = KaruulmCombat.Shot(3404, 70, 0, 60, 30, 90) // 1293

    const val SPIT_SOUND = 385
    private const val ACID_SOUND = 1070
    private const val JUMP_SOUND = 2467
    private const val STOMP_SOUND = 1695
    private const val SPAWN_SOUND = 3033
    private const val READY_SOUND = 665
    private const val BURST_SOUND = 1021

    private const val RANGE = 8
    private const val JUMP_TICKS = 6

    /** Spawns come on average once in 60 ticks, never within 33 ticks of the last ones; judged once an attack. */
    private const val SPAWNS_ONE_IN = 15
    private const val SPAWNS_REST = 33

    private val NEXT_SPAWNS = AttributeKey<Int>()

    private fun sound(at: Tile, npc: Npc, id: Int, radius: Int = 8) = npc.world.spawn(AreaSound(at, id, radius, 1))

    /** In the caves it is single combat: only the player it fights is hit there. */
    private fun victims(npc: Npc, target: Pawn, hit: (Tile) -> Boolean): List<Player> {
        val multi = npc.tile.isMulti(npc.world)
        val found = mutableListOf<Player>()
        npc.world.players.forEach { p ->
            if (p.tile.height == npc.tile.height && !p.isDead() && (multi || p === target) && hit(p.tile)) found += p
        }
        return found
    }

    private fun square(a: Tile, b: Tile) = max(abs(a.x - b.x), abs(a.z - b.z))

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            var speed = 1
            if (npc.moveToAttackRange(it, target, distance = RANGE, projectile = true)) speed = attack(npc, target)
            npc.postAttackLogic(target)
            it.wait(speed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /** One attack; the ticks until the next one. */
    private fun attack(npc: Npc, target: Pawn): Int {
        val world = npc.world
        if (target is Player && world.random(SPAWNS_ONE_IN - 1) == 0 && world.currentCycle >= (npc.attr[NEXT_SPAWNS] ?: 0)) {
            npc.attr[NEXT_SPAWNS] = world.currentCycle + SPAWNS_REST
            callSpawns(npc, target)
        }
        val near = KaruulmCombat.near(npc, target)
        var style = world.random(if (near) 6 else 5)
        if (style == 5) {
            if (jump(npc, target)) return JUMP_TICKS + 2
            style = if (near) 6 else 4
        }
        when (style) {
            6 -> melee(npc, target)
            4 -> acid(npc, target)
            else -> ranged(npc, target)
        }
        return npc.combatDef.attackSpeed
    }

    private fun melee(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.AGGRESSIVE)
        npc.animate(MELEE)
        sound(npc.getCentreTile(), npc, STOMP_SOUND)
        val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = MELEE_MAX.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
    }

    private fun ranged(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(RANGED)
        sound(npc.getCentreTile(), npc, SPIT_SOUND, 10)
        val distance = KaruulmCombat.distance(npc, target.tile)
        npc.world.spawn(npc.createProjectile(target, SPIT.gfx, SPIT.from, SPIT.to, SPIT.delay, SPIT.angle, SPIT.lifespan(distance)))
        val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = RANGED_MAX.toDouble(), landHit = land, delay = SPIT.ticks(distance), hitType = HitType.RANGE)
    }

    /** A ball of acid at the place where the player stands now; no prayer or armour stops it. */
    private fun acid(npc: Npc, target: Pawn) {
        val at = Tile(target.tile)
        val life = WildernessBossLife.token(npc)
        npc.animate(RANGED)
        sound(npc.getCentreTile(), npc, SPIT_SOUND, 10)
        val distance = KaruulmCombat.distance(npc, at)
        npc.world.spawn(npc.createProjectile(at, ACID_SHOT.gfx, ACID_SHOT.from, ACID_SHOT.to, ACID_SHOT.delay, ACID_SHOT.angle, ACID_SHOT.lifespan(distance)))
        npc.world.queue {
            wait(ACID_SHOT.ticks(distance))
            if (!WildernessBossLife.active(npc, life)) return@queue
            npc.world.spawn(TileGraphic(at, ACID_LANDS, 0))
            sound(at, npc, ACID_SOUND)
            victims(npc, target) { square(it, at) <= 1 }.forEach { p ->
                p.hit(ACID.random(), HitType.POISON)
                if (npc.world.random(3) == 0) p.poison(ACID_POISON)
            }
        }
    }

    /** Where it comes down: the player's place is its middle, or its north-east corner for the small shamans of the temple. */
    fun landing(at: Tile): Tile = at.transform(-1, -1)

    fun stomps(at: Tile, size: Int, tile: Tile): Boolean {
        val corner = landing(at)
        return tile.x in corner.x until corner.x + size && tile.z in corner.z until corner.z + size
    }

    private fun jump(npc: Npc, target: Pawn): Boolean {
        val world = npc.world
        val at = Tile(target.tile)
        val to = landing(at)
        val size = npc.getSize()
        for (x in 0 until size) for (z in 0 until size) if (world.collision.isClipped(to.transform(x, z))) return false
        if (world.collision.isBlocked(at, Direction.SOUTH, false) || world.collision.isBlocked(at, Direction.WEST, false)) return false
        val life = WildernessBossLife.token(npc)
        npc.stopMovement()
        npc.animate(JUMP)
        sound(npc.getCentreTile(), npc, JUMP_SOUND)
        world.queue {
            wait(JUMP_TICKS)
            if (!WildernessBossLife.active(npc, life)) return@queue
            npc.moveTo(to)
            npc.animate(LAND)
            sound(at, npc, STOMP_SOUND)
            victims(npc, target) { stomps(at, size, it) }.forEach { it.hit(STOMP.random(), HitType.REGULAR_HIT) }
        }
        return true
    }

    /** Three spawns: one under the player and two beside him. They follow him, raise their hands and burst. */
    private fun callSpawns(npc: Npc, player: Player) {
        val world = npc.world
        val at = Tile(player.tile)
        val beside = (-1..1).flatMap { x -> (-1..1).map { z -> at.transform(x, z) } }
            .filter { !it.sameAs(at) && !world.collision.isClipped(it) }.shuffled().take(2)
        val radius = if (npc.id == TEMPLE) 1 else 2
        val multi = npc.tile.isMulti(world)
        (listOf(at) + beside).forEachIndexed { index, tile ->
            val spawn = Npc(SPAWN, tile, world)
            spawn.respawns = false
            if (!world.spawn(spawn)) return@forEachIndexed
            spawn.animate(SPAWN_APPEARS)
            sound(tile, npc, SPAWN_SOUND, 5)
            world.queue {
                wait(1)
                // The one under the player bursts first.
                repeat(5 + index) {
                    if (player.isOnline && !player.isDead() && player.tile.height == spawn.tile.height && square(player.tile, spawn.tile) in 1..12) {
                        spawn.walkTo(player.tile)
                    }
                    wait(1)
                }
                spawn.stopMovement()
                spawn.animate(SPAWN_READY)
                sound(spawn.tile, npc, READY_SOUND, 7)
                wait(3)
                if (!spawn.isSpawned()) return@queue
                val centre = Tile(spawn.tile)
                world.spawn(TileGraphic(centre, SPAWN_BURSTS, 0))
                sound(centre, npc, BURST_SOUND, 5)
                world.players.forEach { p ->
                    val near = p.tile.height == centre.height && square(p.tile, centre) <= radius
                    if (near && !p.isDead() && (multi || p === player)) p.hit(BURST.random(), HitType.REGULAR_HIT)
                }
                world.remove(spawn)
            }
        }
    }

    // -------------------------------------------------------------------------------------------------------------------- task

    /** The shamans of the caves are for players with a lizardman task (Wiki: Captain Cleive stops the others). */
    fun refusal(player: Player, npc: Npc): String? {
        if (npc.id !in CAVES || gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player)) return null
        if (player.getSlayerAssignment() == SlayerAssignment.LIZARDMEN && SlayerTaskTable.matches(player, npc)) return null
        return "You can only kill lizardmen in this area if you're assigned to kill them."
    }
}
