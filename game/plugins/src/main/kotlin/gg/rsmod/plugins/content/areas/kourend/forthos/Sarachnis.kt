package gg.rsmod.plugins.content.areas.kourend.forthos

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmCombat
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes

/**
 * Sarachnis, the giant spider in the crypt of the Forthos Dungeon. Anybody can walk in and fight her together; for 25,000 coins a
 * player gets a crypt of his own. Rules and numbers: OSRS Wiki 'Sarachnis' and 'Sarachnis/Strategies' (23-12-2026); places, effects
 * and timing: Zenyte Sarachnis / SarachnisInstance.
 */
object Sarachnis : CombatScript() {
    const val SARACHNIS = 15432
    const val MELEE_SPAWN = 15433
    const val MAGIC_SPAWN = 15434

    override val ids = intArrayOf(SARACHNIS)

    const val MAX_HIT = 31
    const val RESPAWN = 17
    const val MELEE = 18143 // OSRS 8147
    const val RANGED = 18142 // 4410
    const val DEATH = 18144 // 8318
    private const val WEB = 72012 // 34895
    private val BARB = KaruulmCombat.Shot(3603, 50, 20, 25, 15, 60) // 1686
    private val WEB_SHOT = KaruulmCombat.Shot(3604, 50, 20, 25, 15, 35) // 1687

    const val ATTACKS_PER_WEB = 4
    private const val WEB_TICKS = 6
    private const val WALK_TICKS = 8
    private const val BEFORE_WEB = 3
    const val MELEE_HEAL = 5
    const val RANGED_HEAL = 10

    const val PRICE = 25_000
    private const val LOOT_TICKS = 3_000

    val HOME = Tile(1839, 9898, 0)
    val OUTSIDE = Tile(1842, 9912, 0)
    private val INSIDE = Tile(1842, 9911, 0)
    private const val BASE_X = 1792
    private const val BASE_Z = 9856
    private const val CHUNKS = 8

    /** Where she walks to after every web. */
    val SPOTS = listOf(Tile(1837, 9906, 0), Tile(1837, 9896, 0), Tile(1846, 9896, 0), Tile(1846, 9905, 0))

    /** The spawns come out of the middle of the crypt, well apart from each other. */
    private val SPAWN_X = 1836..1848
    private val SPAWN_Z = 9895..9907
    private const val SPAWN_APART = 5

    fun inCrypt(tile: Tile) = tile.height == 0 && tile.x in 1828..1855 && tile.z in 9889..9911

    /** One life of one Sarachnis: the public one or the one in a player's own crypt. */
    class Fight(val npc: Npc, val dx: Int, val dz: Int) {
        /** The web comes first and after every fourth attack. */
        var attacks = ATTACKS_PER_WEB
        var called = 0
        val spawns = mutableListOf<Npc>()

        fun at(tile: Tile) = Tile(tile.x + dx, tile.z + dz, tile.height)

        fun inside(tile: Tile) = inCrypt(Tile(tile.x - dx, tile.z - dz, tile.height))

        fun players(): List<Player> {
            val found = mutableListOf<Player>()
            npc.world.players.forEach { p -> if (inside(p.tile) && !p.isDead()) found += p }
            return found
        }
    }

    class Session(val player: Player, val map: InstancedMap) {
        fun inside() = player.isOnline && map.area.contains(player.tile)

        fun at(tile: Tile) = Tile(map.area.bottomLeftX + tile.x - BASE_X, map.area.bottomLeftZ + tile.z - BASE_Z, tile.height)
    }

    private val FIGHT = AttributeKey<Fight>()
    private val sessions = HashMap<Player, Session>()

    fun session(player: Player): Session? = sessions[player]?.takeIf { it.inside() }

    fun fight(npc: Npc): Fight =
        npc.attr[FIGHT]
            ?: Fight(npc, npc.spawnTile.x - HOME.x, npc.spawnTile.z - HOME.z).also {
                npc.attr[FIGHT] = it
                npc.hitModifier = { hit -> onHit(it, hit) }
            }

    /** How many of her two calls for spawns are due at [share] of her health. */
    fun calls(share: Double): Int = if (share <= 0.33) 2 else if (share <= 0.66) 1 else 0

    private fun onHit(fight: Fight, hit: Hit) {
        val left = fight.npc.getCurrentLifepoints() - hit.hitmarks.sumOf { it.damage }
        if (left <= 0) return
        val due = calls(left.toDouble() / fight.npc.getMaximumLifepoints())
        while (fight.called < due) {
            fight.called++
            fight.players().forEach { call(fight, it) }
        }
    }

    /** One spawn that bites and one that uses magic for every player in the crypt. */
    private fun call(fight: Fight, player: Player) {
        val world = player.world
        fun free(): Tile {
            repeat(40) {
                val tile = fight.at(Tile(SPAWN_X.first + world.random(SPAWN_X.last - SPAWN_X.first), SPAWN_Z.first + world.random(SPAWN_Z.last - SPAWN_Z.first), 0))
                val apart = fight.spawns.none { it.isSpawned() && it.tile.getDistance(tile) < SPAWN_APART }
                if (apart && listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1).none { (x, z) -> world.collision.isClipped(tile.transform(x, z)) }) return tile
            }
            return fight.at(Tile(1842, 9901, 0))
        }
        listOf(MELEE_SPAWN, MAGIC_SPAWN).forEach { id ->
            val spawn = Npc(id, free(), world)
            spawn.respawns = false
            spawn.walkRadius = 12
            if (!world.spawn(spawn)) return@forEach
            fight.spawns += spawn
            spawn.attack(player)
        }
        val mine = fight.spawns.toList()
        world.queue {
            // They leave when nobody is left in the crypt.
            while (mine.any { it.isSpawned() }) {
                wait(10)
                if (fight.players().isEmpty()) mine.filter { it.isSpawned() && !it.isDead() }.forEach { world.remove(it) }
            }
            fight.spawns.removeAll(mine)
        }
    }

    /** A new life: she starts with her web again and has called nobody. */
    fun reset(npc: Npc) {
        npc.attr.remove(FIGHT)
        fight(npc)
    }

    fun died(npc: Npc) {
        fight(npc).spawns.toList().filter { it.isSpawned() && !it.isDead() }.forEach { it.hit(it.getCurrentLifepoints(), HitType.REGULAR_HIT) }
    }

    // ------------------------------------------------------------------------------------------------------------------- attacks

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        val fight = fight(npc)
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            // She does not leave her crypt.
            if (!fight.inside(target.tile)) break
            npc.facePawn(target)
            val wait =
                if (fight.attacks >= ATTACKS_PER_WEB) {
                    fight.attacks = 0
                    web(fight, target)
                    WALK_TICKS
                } else {
                    fight.attacks++
                    if (KaruulmCombat.near(npc, target)) {
                        melee(npc, target)
                    } else {
                        npc.animate(RANGED)
                        (fight.players() + listOfNotNull(target as? Player)).distinct().forEach { ranged(npc, it) }
                        if (target !is Player) ranged(npc, target)
                    }
                    if (fight.attacks == ATTACKS_PER_WEB) BEFORE_WEB else npc.combatDef.attackSpeed
                }
            npc.postAttackLogic(target)
            it.wait(wait)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private fun web(fight: Fight, target: Pawn) {
        val npc = fight.npc
        val world = npc.world
        npc.forceChat("Hsss!")
        npc.animate(RANGED)
        val at = Tile(target.tile)
        val distance = KaruulmCombat.distance(npc, at)
        world.spawn(npc.createProjectile(at, WEB_SHOT.gfx, WEB_SHOT.from, WEB_SHOT.to, WEB_SHOT.delay, WEB_SHOT.angle, WEB_SHOT.lifespan(distance)))
        if (target is Player && !target.hasEquipped(EquipmentType.BOOTS, OsrsBootsCapes.ARANEA_BOOTS)) {
            if (target.freeze(WEB_TICKS) {}) {
                target.message("Sarachnis has webbed you in place!")
                val web = DynamicObject(WEB, 10, 0, at)
                world.spawn(web)
                world.queue {
                    wait(WEB_TICKS)
                    if (world.isSpawned(web)) world.remove(web)
                }
            }
        }
        val spot = SPOTS.map { fight.at(it) }.filter { npc.tile.getDistance(it) > 3 }.random()
        npc.resetFacePawn()
        npc.walkTo(spot)
    }

    private fun heals(npc: Npc, target: Pawn, style: CombatClass, landed: Boolean, amount: Int) {
        if (!landed || target.isProtectedFrom(style)) return
        npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + amount))
        (target as? Player)?.filterableMessage("Sarachnis leeches some health as she damages you.")
    }

    private fun melee(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.AGGRESSIVE)
        npc.animate(MELEE)
        val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = MAX_HIT.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE, onHit = {
            if (!npc.isDead()) heals(npc, target, CombatClass.MELEE, land, MELEE_HEAL)
        })
    }

    private fun ranged(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        val distance = KaruulmCombat.distance(npc, target.tile)
        npc.world.spawn(npc.createProjectile(target, BARB.gfx, BARB.from, BARB.to, BARB.delay, BARB.angle, BARB.lifespan(distance)))
        val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = MAX_HIT.toDouble(), landHit = land, delay = BARB.ticks(distance), hitType = HitType.RANGE, onHit = {
            if (!npc.isDead()) heals(npc, target, CombatClass.RANGED, land, RANGED_HEAL)
        })
    }

    // ------------------------------------------------------------------------------------------------------------- a crypt of his own

    /** Brings [player] into a crypt of his own; false when there is no room (nothing is paid then). */
    fun enter(player: Player): Boolean {
        val world = player.world
        val builder = InstancedChunkSet.Builder()
        for (x in 0 until CHUNKS) for (z in 0 until CHUNKS) builder.set(x, z, 0, 0, Tile(BASE_X + x * 8, BASE_Z + z * 8, 0))
        val config =
            InstancedMapConfiguration.Builder()
                .setOwner(player.uid)
                .setExitTile(OUTSIDE)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT, InstancedMapAttribute.OBJECTS_OVERFLOW_INTO_NEIGHBOUR_CHUNK)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_DEATH)
                .setGroundItemDespawnCycles(LOOT_TICKS)
                .build()
        val map = world.instanceAllocator.allocate(world, builder.build(), config) ?: return false
        val session = Session(player, map)
        val npc = Npc(SARACHNIS, session.at(HOME), world)
        npc.respawns = true
        npc.walkRadius = 5
        if (!world.spawn(npc)) {
            world.instanceAllocator.release(world, map)
            return false
        }
        sessions[player] = session
        player.moveTo(session.at(INSIDE))
        world.queue {
            wait(2)
            while (session.inside()) wait(5)
            if (sessions[player] === session) sessions.remove(player)
        }
        return true
    }

    /** He died in here: the room is his no longer. True = he respawns like after any other death, not at the door (boss_fights.plugin.kts). */
    fun died(player: Player): Boolean = sessions.remove(player) != null

    fun leave(player: Player) {
        val session = sessions.remove(player) ?: return
        player.moveTo(OUTSIDE)
        player.world.instanceAllocator.release(player.world, session.map)
    }
}
