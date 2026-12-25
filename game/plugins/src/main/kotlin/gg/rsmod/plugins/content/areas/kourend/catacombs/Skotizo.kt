package gg.rsmod.plugins.content.areas.kourend.catacombs

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.items.osrs.Demonbane
import kotlin.math.abs
import kotlin.math.max

/**
 * Skotizo, the demon under the Catacombs of Kourend. One dark totem opens a room of his own with one Skotizo in it. Four altars in
 * the room awaken by themselves and take damage off every hit on him; they can be broken. Rules and numbers: OSRS Wiki 'Skotizo' and
 * 'Skotizo/Strategies' (23-12-2026); room, places, effects and timing: Zenyte SkotizoInstance / Skotizo / AwakenedAltar.
 */
object Skotizo : CombatScript() {
    const val SKOTIZO = 15477
    const val ALTAR = 15478
    const val DARK_ANKOU = 15479
    const val DEMON = 15480

    override val ids = intArrayOf(SKOTIZO)

    const val ALTAR_CLOSED = 71885
    const val ALTAR_OPEN = 71884
    const val EXIT_PORTAL = 72413 // OSRS 28925

    const val MAX_HIT = 38
    const val MELEE = 16154 // OSRS 64
    const val DEATH = 16156 // 67
    const val BLOCK = 16155 // 65
    private const val MAGIC = 17683 // 69
    private const val PROJECTILE = 3605 // 1242
    private const val ALTAR_AWAKENS = 18072 // 1477
    private const val ALTAR_BREAKS = 18071 // 1475
    private const val DEMON_APPEARS = 86
    private const val DEMON_CALL = "Gar mulno ful taglo!"

    private const val RANGE = 10
    private const val FIRST_ATTACK = 6

    /** OSRS Wiki gives his attack speed only as "random": four to six ticks between two attacks. */
    private val SPEED = 4..6

    /** An awake altar takes this much off a hit on Skotizo, less against Arclight and Emberlight. */
    const val ALTAR_GUARD = 0.25
    const val ALTAR_GUARD_ARCLIGHT = 0.15

    // Ticks.
    private const val DEMON_DELAY = 50
    const val ALTAR_REST = 100
    private const val LOOT_TICKS = 3_000

    val OUTSIDE = Tile(1665, 10048, 0)
    private const val BASE_X = 1664
    private const val BASE_Z = 9856

    /**
     * Where the room lies in OUR map: OSRS moved the arena from 1664,9856 to 2240,5632 (square 9048; Zenyte SkotizoInstance OFFSET_X
     * 576 / OFFSET_Y -4224), and our own 9048 is taken by rev-667 content, so import batch 'skotizo-arena' put it on square 7066.
     * The places in this file keep the old coordinates (BASE), like the donor; only the copy reads here.
     */
    private const val SOURCE_X = 1728
    private const val SOURCE_Z = 9856
    private const val CHUNKS = 8
    private val PORTAL_AT = Tile(1696, 9876, 0)

    /** The part of a hit that is left with [awake] altars burning. */
    fun taken(awake: Int, arclight: Boolean): Double = (1.0 - awake * (if (arclight) ALTAR_GUARD_ARCLIGHT else ALTAR_GUARD)).coerceIn(0.0, 1.0)

    enum class Altar(val x: Int, val z: Int, val rot: Int) {
        WEST(1678, 9888, 1),
        EAST(1714, 9888, 3),
        SOUTH(1696, 9871, 0),
        NORTH(1694, 9904, 2),
        ;

        val axis get() = rot and 1
    }

    /**
     * When the altars awaken, apart from the world so it can be tested. The first one after 25-100 ticks, the next ones 50-100 ticks
     * apart, six to ten in all. A broken altar rests a minute, and breaking two opposite each other in a row, before the first is
     * back, ends it.
     */
    class Altars(private val random: (IntRange) -> Int, now: Int) {
        private val awake = HashSet<Altar>()
        private val brokenAt = HashMap<Altar, Int>()
        private var last: Altar? = null
        private var left = random(6..10)
        private var next = now + random(25..100)
        var ended = false
            private set

        val count get() = awake.size

        fun isAwake(altar: Altar) = altar in awake

        /** The altar that awakens in this tick, or null. */
        fun due(now: Int): Altar? {
            if (ended || left <= 0 || now < next) return null
            val ready = Altar.values().filter { it !in awake && now - (brokenAt[it] ?: (now - ALTAR_REST)) >= ALTAR_REST }
            if (ready.isEmpty()) return null
            val altar = ready[random(ready.indices)]
            awake += altar
            left--
            next = now + random(50..100)
            return altar
        }

        fun broken(altar: Altar, now: Int) {
            if (!awake.remove(altar)) return
            brokenAt[altar] = now
            val before = last
            if (before != null && before != altar && before.axis == altar.axis && before !in awake) ended = true
            last = altar
        }
    }

    class Session(val player: Player, val map: InstancedMap) {
        lateinit var boss: Npc
        val started = player.world.currentCycle
        val altars = Altars({ it.first + player.world.random(it.last - it.first) }, started)
        val objects = HashMap<Altar, DynamicObject>()
        val altarNpcs = HashMap<Altar, Npc>()
        val minions = mutableListOf<Npc>()
        var nextDemons = 0
        var nextAnkou = started + ankouDelay()
        var finished = false

        fun ankouDelay() = 125 + player.world.random(42)

        fun at(x: Int, z: Int) = Tile(map.area.bottomLeftX + x - BASE_X, map.area.bottomLeftZ + z - BASE_Z, 0)

        fun inside() = !finished && player.isOnline && map.area.contains(player.tile)

        fun fighting() = boss.isSpawned() && !boss.isDead()

        fun alive(id: Int) = minions.count { it.id == id && it.isSpawned() && !it.isDead() }
    }

    val SESSION = AttributeKey<Session>()
    private val ALTAR_KEY = AttributeKey<Altar>()
    private val sessions = HashMap<Player, Session>()

    fun session(player: Player): Session? = sessions[player]

    // -------------------------------------------------------------------------------------------------------------------- room

    private fun chunks(): InstancedChunkSet {
        val builder = InstancedChunkSet.Builder()
        for (x in 0 until CHUNKS) for (z in 0 until CHUNKS) builder.set(x, z, 0, 0, Tile(SOURCE_X + x * 8, SOURCE_Z + z * 8, 0))
        return builder.build()
    }

    /** Takes the totem and brings the player into the room; false when there is no room (he keeps the totem then). */
    fun enter(player: Player): Boolean {
        if (player.isDead() || sessions[player]?.inside() == true) return false
        val world = player.world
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
            player.message("The altar does not respond. Try again in a moment.")
            return false
        }
        val session = Session(player, map)
        val bossTile = free(session, 1682..1707, 9875..9896, 5)
        val boss = Npc(SKOTIZO, bossTile, world)
        boss.respawns = false
        boss.attr[SESSION] = session
        session.boss = boss
        if (!world.spawn(boss) || !player.inventory.remove(KourendItems.DARK_TOTEM).hasSucceeded()) {
            if (boss.isSpawned()) world.remove(boss)
            world.instanceAllocator.release(world, map)
            player.message("The altar does not respond. Try again in a moment.")
            return false
        }
        sessions.put(player, session)?.finished = true
        boss.hitModifier = { onHit(session, it) }
        world.spawn(DynamicObject(EXIT_PORTAL, 10, 0, session.at(PORTAL_AT.x, PORTAL_AT.z)))
        val arrive = generateSequence { free(session, 1682..1710, 9874..9890, 1) }.take(TRIES).let { tiles ->
            tiles.firstOrNull { distance(it, bossTile.transform(2, 2)) > 7 } ?: tiles.first()
        }
        player.moveTo(arrive)
        world.queue {
            wait(FIRST_ATTACK)
            while (session.inside()) {
                tick(session)
                wait(1)
            }
            session.finished = true
            if (sessions[player] === session) sessions.remove(player)
        }
        return true
    }

    /** He died in here: the room is his no longer. True = he respawns like after any other death, not at the door (boss_fights.plugin.kts). */
    fun died(player: Player): Boolean = sessions.remove(player)?.also { it.finished = true } != null

    fun leave(player: Player) {
        val session = sessions.remove(player) ?: return
        session.finished = true
        player.moveTo(OUTSIDE)
        player.world.instanceAllocator.release(player.world, session.map)
    }

    private const val TRIES = 40

    private fun distance(a: Tile, b: Tile) = max(abs(a.x - b.x), abs(a.z - b.z))

    /** A random tile of the arena where something of [size] can stand. */
    private fun free(session: Session, xs: IntRange, zs: IntRange, size: Int): Tile {
        val world = session.player.world
        repeat(TRIES) {
            val tile = session.at(xs.first + world.random(xs.last - xs.first), zs.first + world.random(zs.last - zs.first))
            if ((0 until size).all { x -> (0 until size).all { z -> !world.collision.isClipped(tile.transform(x, z)) } }) return tile
        }
        return session.at(1694, 9886)
    }

    private fun tick(session: Session) {
        if (session.player.isDead() || !session.fighting()) return
        val boss = session.boss
        val now = boss.world.currentCycle
        if (boss.getCombatTarget() == null) boss.attack(session.player)
        session.altars.due(now)?.let { awaken(session, it) }
        if (now >= session.nextAnkou) {
            session.nextAnkou = now + session.ankouDelay()
            if (session.altars.count > 0 && session.alive(DARK_ANKOU) == 0) summon(session, DARK_ANKOU, free(session, 1680..1712, 9873..9902, 1))
        }
        // After two thirds of his health is gone (OSRS Wiki).
        if (boss.getCurrentLifepoints() <= boss.getMaximumLifepoints() / 3 && now >= session.nextDemons) {
            session.nextDemons = now + DEMON_DELAY
            val missing = 3 - session.alive(DEMON)
            if (missing > 0) {
                boss.forceChat(DEMON_CALL)
                val corner = free(session, 1680..1702, 9873..9892, 1)
                repeat(missing) {
                    val near = generateSequence { corner.transform(boss.world.random(9), boss.world.random(9)) }.take(TRIES)
                    val tile = near.firstOrNull { !boss.world.collision.isClipped(it) } ?: corner
                    boss.world.spawn(TileGraphic(tile, DEMON_APPEARS, 0))
                    summon(session, DEMON, tile)
                }
            }
        }
    }

    private fun summon(session: Session, id: Int, tile: Tile) {
        val minion = Npc(id, tile, session.player.world)
        minion.respawns = false
        minion.walkRadius = 32
        if (!minion.world.spawn(minion)) return
        session.minions += minion
        minion.attack(session.player)
    }

    // ------------------------------------------------------------------------------------------------------------------ altars

    private fun place(session: Session, altar: Altar, id: Int): DynamicObject {
        val obj = DynamicObject(id, 10, altar.rot, session.at(altar.x, altar.z))
        session.player.world.spawn(obj)
        session.objects[altar] = obj
        return obj
    }

    private fun awaken(session: Session, altar: Altar) {
        val world = session.player.world
        val closed = session.objects[altar] ?: place(session, altar, ALTAR_CLOSED)
        session.player.write(LocAnimMessage(closed, ALTAR_AWAKENS))
        world.queue {
            wait(5)
            if (!session.inside() || !session.fighting()) return@queue
            place(session, altar, ALTAR_OPEN)
            val npc = Npc(ALTAR, session.at(altar.x, altar.z), world)
            npc.respawns = false
            npc.attr[SESSION] = session
            npc.attr[ALTAR_KEY] = altar
            npc.hitModifier = { hit -> onAltarHit(session, npc, hit) }
            if (world.spawn(npc)) session.altarNpcs[altar] = npc
        }
    }

    /** Arclight and Emberlight break an altar with one hit. */
    private fun onAltarHit(session: Session, npc: Npc, hit: Hit) {
        if (hasArclight(session.player)) hit.hitmarks.firstOrNull()?.damage = npc.getCurrentLifepoints()
    }

    fun altarBroken(npc: Npc) {
        val session = npc.attr[SESSION] ?: return
        val altar = npc.attr[ALTAR_KEY] ?: return
        val world = npc.world
        session.altarNpcs.remove(altar)
        session.altars.broken(altar, world.currentCycle)
        session.nextDemons = max(session.nextDemons, world.currentCycle + DEMON_DELAY)
        session.objects[altar]?.let { session.player.write(LocAnimMessage(it, ALTAR_BREAKS)) }
        world.queue {
            wait(2)
            if (session.inside()) place(session, altar, ALTAR_CLOSED)
        }
    }

    // ------------------------------------------------------------------------------------------------------------------ Skotizo

    private fun hasArclight(player: Player) = player.hasEquipped(EquipmentType.WEAPON, *Demonbane.ARCLIGHT_CLASS)

    private fun onHit(session: Session, hit: Hit) {
        val left = taken(session.altars.count, hasArclight(session.player))
        if (left < 1.0) hit.hitmarks.forEach { it.damage = (it.damage * left).toInt() }
    }

    /** His minions and altars fall with him. */
    fun died(npc: Npc) {
        val session = npc.attr[SESSION] ?: return
        npc.world.queue {
            wait(1)
            session.minions.filter { it.isSpawned() && !it.isDead() }.forEach { npc.world.remove(it) }
            session.altarNpcs.values.toList().filter { it.isSpawned() && !it.isDead() }.forEach { altar ->
                altarBroken(altar)
                npc.world.remove(altar)
            }
        }
    }

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            var speed = 1
            if (npc.moveToAttackRange(it, target, distance = RANGE, projectile = true)) {
                speed = SPEED.first + npc.world.random(SPEED.last - SPEED.first)
                val near = besides(npc, target.tile)
                if (near && npc.world.random(2) != 0) melee(npc, target) else magic(npc, target)
            }
            npc.postAttackLogic(target)
            it.wait(speed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /** In melee distance: next to one of his sides, not at a corner. */
    fun besides(npc: Npc, at: Tile): Boolean {
        val size = npc.getSize()
        val dx = max(npc.tile.x - at.x, at.x - (npc.tile.x + size - 1)).coerceAtLeast(0)
        val dz = max(npc.tile.z - at.z, at.z - (npc.tile.z + size - 1)).coerceAtLeast(0)
        return dx + dz == 1
    }

    private fun melee(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.SLASH, WeaponStyle.AGGRESSIVE)
        npc.animate(MELEE)
        val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = MAX_HIT.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
    }

    private fun magic(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(MAGIC)
        val lifespan = 60 + 4 * distance(npc.getCentreTile(), target.tile)
        npc.world.spawn(
            Projectile.Builder()
                .setGfx(gfx = PROJECTILE)
                .setHeights(startHeight = 90, endHeight = 20)
                .setTiles(start = npc.getCentreTile(), target = target)
                .setSlope(angle = 8, steepness = 64)
                .setTimes(delay = 30, lifespan = lifespan)
                .build(),
        )
        val land = MagicCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = MAX_HIT.toDouble(), landHit = land, delay = max(1, lifespan / 30), hitType = HitType.MAGIC)
    }
}
