package gg.rsmod.plugins.content.bosses.sire

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.bosses.BossRoom
import gg.rsmod.plugins.content.bosses.changeIncomingDamage
import gg.rsmod.plugins.content.combat.Combat
import java.util.ArrayDeque

/**
 * One Abyssal Sire in its chamber of the [AbyssalNexus]. It sleeps until a player on an abyssal demon task hits it; that player owns the
 * fight until the Sire dies, the player leaves or dies, or nothing was hit for a minute. Donor: TSPS-241 `bosses/abyssalsire` (recorded
 * in OSRS) and Kronos `AbyssalSire.java`; numbers: OSRS Wiki, see [AbyssalSireRules].
 */
class AbyssalSireFight(player: Player, private val room: BossRoom, private val lair: AbyssalNexus.Lair) : BossFight(player, room.arena, null) {
    enum class Phase { SLEEPING, WAKING, AWAKE, STUNNED, MOBILISING, WANDERING, RETREATING, PANICKING, APOCALYPSE, DEAD }

    private class Pool(val at: Tile, val placedAt: Int)
    private class Minion(val npc: Npc, val bornAt: Int) { var scion = false }
    private class Tentacle(val npc: Npc, val restingForm: Int)

    var phase = Phase.SLEEPING
        private set
    var owner: Player? = null
        private set
    private var lastHit = 0
    private var nextAt = 0
    private var stunDamage = 0
    private var stunnedUntil = 0
    private var tentaclesActive = false
    private var hitFromAfar = false
    private var blasted = false
    private var waveAt = 0
    private var poolsLeft = 0
    /** Where it is walking to and what happens when it is there. */
    private var walkTarget: Tile? = null
    private var walkSince = 0
    private var onArrival: (() -> Unit)? = null
    private val pools = mutableListOf<Pool>()
    private val minions = mutableListOf<Minion>()

    val sire: Npc? = spawn(NPC_SLEEPING, lair.sire)
    private val lungs = lair.lungs.mapNotNull { spawn(NPC_LUNG, it) }.toMutableList()
    private val tentacles = lair.tentacles.mapNotNull { (at, form) -> spawn(form, at)?.let { Tentacle(it, form) } }

    init {
        // OSRS: it can only die in its last stage; before that every hit leaves it 1 hitpoint.
        sire?.let { npc -> npc.changeIncomingDamage { _, damage -> AbyssalSireRules.floored(damage, npc.getCurrentLifepoints(), phase == Phase.APOCALYPSE) } }
    }

    override val handsOver: Boolean get() = owner == null
    override fun listeners(): List<Player> = room.players(world)

    private fun isLung(npc: Npc) = lungs.any { it === npc }
    private fun isMinion(npc: Npc) = minions.any { it.npc === npc }

    override fun mayAttack(npc: Npc): Boolean = (npc === sire && phase != Phase.DEAD) || isLung(npc) || isMinion(npc)

    override fun mayFight(other: Player, npc: Npc): Boolean {
        val mine = owner
        if (npc !== sire && !isLung(npc)) return other === mine
        if (!AbyssalNexus.onTask(other)) {
            if (world.plugins.notifyAttackRefusal) other.message(AbyssalNexus.NO_TASK)
            return false
        }
        if (mine == null || other === mine) return true
        if (world.plugins.notifyAttackRefusal) other.message(AbyssalNexus.TAKEN)
        return false
    }

    override fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int {
        val who = attacker as? Player ?: owner ?: return damage
        lastHit = tick
        if (owner == null) wake(who)
        if (npc === sire) {
            when (phase) {
                Phase.AWAKE -> if (type == HitType.RANGE || type == HitType.MAGIC) {
                    stunDamage += damage
                    if (stunDamage >= AbyssalSireRules.STUN_DAMAGE) stun()
                }
                Phase.MOBILISING, Phase.RETREATING -> return damage / 2
                Phase.WANDERING -> if (distance(npc) > AbyssalSireRules.MELEE_DISTANCE) hitFromAfar = true
                else -> {}
            }
            return damage
        }
        // The lungs only take real damage while the Sire is stunned and its tentacles hang still.
        if (isLung(npc) && phase != Phase.STUNNED) return minOf(damage, world.random(AbyssalSireRules.LUNG_SHIELDED_MAX))
        return damage
    }

    override fun onTick() {
        val npc = sire ?: return
        val mine = owner ?: return
        if (phase == Phase.DEAD) return
        if (!mine.isOnline || mine.isDead() || mine.tile !in room || tick - lastHit > AbyssalSireRules.IDLE_TICKS) {
            room.end(0)
            return
        }
        tickPools(npc)
        tickMinions(mine)
        tickTentacles(mine)
        tickWalk(npc)
        when (phase) {
            Phase.AWAKE -> awake(npc)
            Phase.STUNNED -> if (tick >= stunnedUntil) unstun(npc)
            Phase.WANDERING -> { hold(npc, lair.wanderTile); wander(npc, mine) }
            Phase.PANICKING -> { hold(npc, lair.panicTile); panic(npc) }
            Phase.APOCALYPSE -> { hold(npc, lair.panicTile); apocalypse(npc) }
            else -> {}
        }
    }

    private fun form(npc: Npc, osrs: Int) { BossIds.npc(osrs)?.let(npc::setTransmogId) }

    // ------------------------------------------------------------------ stage 1: in its seat

    private fun wake(who: Player) {
        val npc = sire ?: return
        owner = who
        player = who
        phase = Phase.WAKING
        form(npc, NPC_AWAKE)
        animate(npc, ANIM_WAKING)
        nextAt = tick + AbyssalSireRules.FIRST_ATTACK_TICKS
        later(2) { if (phase == Phase.WAKING) tentacles(active = true, ANIM_TENTACLE_WAKING) }
        later(4) { if (phase == Phase.WAKING) phase = Phase.AWAKE }
    }

    private fun tentacles(active: Boolean, anim: Int? = null, stunned: Boolean = false) {
        tentaclesActive = active
        for (t in tentacles) {
            form(t.npc, if (stunned) NPC_TENTACLE_STUNNED else if (active) NPC_TENTACLE_ACTIVE else t.restingForm)
            anim?.let { animate(t.npc, it) }
        }
    }

    private fun awake(npc: Npc) {
        if (tick < nextAt) return
        nextAt = tick + AbyssalSireRules.SEATED_ATTACK_TICKS
        if (world.random(1) == 0) throwSpawn(npc, ANIM_SPAWNS_AWAKE) else pool(npc, ANIM_MIASMA_AWAKE)
    }

    private fun stun() {
        val npc = sire ?: return
        phase = Phase.STUNNED
        stunDamage = 0
        stunnedUntil = tick + AbyssalSireRules.STUN_TICKS
        form(npc, NPC_STUNNED)
        tentacles(active = false, ANIM_TENTACLE_STUNNED, stunned = true)
        sound(2727)
        owner?.message("The Sire has been disorientated.")
    }

    private fun unstun(npc: Npc) {
        phase = Phase.AWAKE
        form(npc, NPC_AWAKE)
        tentacles(active = true, ANIM_TENTACLE_UNSTUNNED)
        nextAt = tick + 4
    }

    /** All four lungs are gone: it heals, tears itself loose and walks to the middle of the chamber. */
    private fun mobilise() {
        val npc = sire ?: return
        if (phase == Phase.DEAD || phase >= Phase.MOBILISING) return
        phase = Phase.MOBILISING
        npc.setCurrentLifepoints(npc.getMaximumLifepoints())
        form(npc, NPC_PUPPET)
        animate(npc, ANIM_MOBILISING)
        tentacles(active = false)
        later(AbyssalSireRules.MOBILISE_TICKS) {
            form(npc, NPC_WANDERING)
            walkSouth(lair.wanderTile) {
                later(2) {
                    if (phase == Phase.MOBILISING) {
                        phase = Phase.WANDERING
                        nextAt = tick + 2
                    }
                }
            }
        }
    }

    private fun walkSouth(to: Tile, then: () -> Unit) {
        walkTarget = to
        walkSince = tick
        onArrival = then
    }

    /**
     * The fight walks it itself, a step a tick: the combat cycle stops an npc that is hit, so one walk order would leave it standing
     * where the first hit landed. Should it not get there in twice the time, it is put there.
     */
    private fun tickWalk(npc: Npc) {
        val to = walkTarget ?: return
        // While it walks it does not hit back: a hit would start its combat cycle again, and that stops its walk every tick.
        npc.lock = LockState.FULL
        Combat.reset(npc)
        val from = Tile(npc.tile)
        if (from.z > to.z && tick - walkSince <= 2 * (lair.sire.z - to.z) + 6) {
            npc.resetFacePawn()
            npc.walkPath(ArrayDeque((1..from.z - to.z).map { from.transform(0, -it) }), MovementQueue.StepType.NORMAL, detectCollision = false)
            return
        }
        if (from.x != to.x || from.z != to.z) npc.moveTo(to)
        npc.lock = LockState.NONE
        walkTarget = null
        val then = onArrival
        onArrival = null
        then?.invoke()
    }

    /** In its second and third stage it stands where it stopped: a step the combat cycle made it take towards its attacker is undone. */
    private fun hold(npc: Npc, at: Tile) {
        if (npc.tile.x == at.x && npc.tile.z == at.z) return
        Combat.reset(npc)
        npc.stopMovement()
        npc.moveTo(at)
    }

    // ------------------------------------------------------------------ stage 2: in the middle

    private fun wander(npc: Npc, mine: Player) {
        npc.facePawn(mine)
        if (npc.getCurrentLifepoints() * 100 < npc.getMaximumLifepoints() * AbyssalSireRules.RETREAT_PERCENT) { retreat(npc); return }
        if (tick < nextAt) return
        nextAt = tick + AbyssalSireRules.ATTACK_TICKS
        val prayed = mine.isProtectedFrom(CombatClass.MELEE)
        val far = hitFromAfar
        hitFromAfar = false
        if (distance(npc) <= AbyssalSireRules.MELEE_DISTANCE) {
            when (AbyssalSireRules.melee(world.random(99))) {
                AbyssalSireRules.Melee.POOL -> pool(npc, ANIM_MIASMA_WANDERING)
                AbyssalSireRules.Melee.DOUBLE_WHIPS -> swing(npc, ANIM_DOUBLE_WHIPS, if (prayed) 26 else 66)
                AbyssalSireRules.Melee.WHIP -> swing(npc, ANIM_WHIP, if (prayed) 6 else 15)
                AbyssalSireRules.Melee.HOOK -> swing(npc, ANIM_HOOK, if (prayed) 6 else 15)
            }
        } else if (far && world.random(1) == 0) pull(npc, mine, prayed)
        else if (world.random(3) == 0) throwSpawn(npc, ANIM_SPAWNS_WANDERING)
        else pool(npc, ANIM_MIASMA_WANDERING)
    }

    /** Its melee goes through Protect from Melee, only weaker: the prayer is already in [max]. */
    private fun swing(npc: Npc, anim: Int, max: Int) {
        animate(npc, anim)
        attack(npc, CombatClass.MELEE, max, 1, typeless = true)
    }

    /** A player who fights it from a distance is dragged to its feet and gets both hooks. */
    private fun pull(npc: Npc, mine: Player, prayed: Boolean) {
        animate(npc, ANIM_TELEPORT_PLAYER)
        nextAt = tick + AbyssalSireRules.ATTACK_TICKS + 3
        later(3) {
            if (owner !== mine || mine.isDead() || !alive(npc)) return@later
            drag(mine, npc.tile.transform(2, -1))
        }
        later(6) {
            if (owner !== mine || mine.isDead() || !alive(npc) || phase != Phase.WANDERING) return@later
            swing(npc, ANIM_DOUBLE_HOOK, if (prayed) 26 else 60)
        }
    }

    private fun drag(mine: Player, to: Tile) {
        mine.moveTo(to)
        mine.animate(ANIM_PLAYER_TELEPORTED)
        BossIds.spot(342)?.let { mine.graphic(it, 92) }
        sound(200)
    }

    private fun retreat(npc: Npc) {
        phase = Phase.RETREATING
        later(1) {
            form(npc, NPC_PUPPET)
            walkSouth(lair.panicTile) {
                animate(npc, ANIM_PANIC)
                later(AbyssalSireRules.PANIC_TICKS) {
                    if (phase != Phase.RETREATING) return@later
                    phase = Phase.PANICKING
                    form(npc, NPC_PANICKING)
                    repeat(4) { throwSpawn(npc, null) }
                    nextAt = tick + world.random(AbyssalSireRules.PANIC_POOL_TICKS)
                }
            }
        }
    }

    // ------------------------------------------------------------------ stage 3: panic and the explosion

    private fun panic(npc: Npc) {
        if (npc.getCurrentLifepoints() * 100 < npc.getMaximumLifepoints() * AbyssalSireRules.APOCALYPSE_PERCENT) { explode(npc); return }
        if (tick < nextAt) return
        nextAt = tick + world.random(AbyssalSireRules.PANIC_POOL_TICKS)
        pool(npc, null)
    }

    private fun explode(npc: Npc) {
        phase = Phase.APOCALYPSE
        form(npc, NPC_APOCALYPSE)
        animate(npc, ANIM_APOCALYPSE)
        val mine = owner ?: return
        later(3) { if (owner === mine && !mine.isDead()) drag(mine, lair.blastTile) }
        later(6) {
            sound(2720, 15)
            for (victim in listeners()) {
                val away = maxOf(kotlin.math.abs(victim.tile.x - lair.blastTile.x), kotlin.math.abs(victim.tile.z - lair.blastTile.z))
                if (away <= AbyssalSireRules.BLAST_RADIUS) victim.hit(world.random(AbyssalSireRules.BLAST_MAX), source = npc)
            }
            blasted = true
            repeat(6) { throwSpawn(npc, null) }
            waveAt = tick + world.random(AbyssalSireRules.WAVE_TICKS)
            poolsLeft = 3
            nextAt = tick + world.random(AbyssalSireRules.PANIC_POOL_TICKS)
        }
    }

    private fun apocalypse(npc: Npc) {
        if (!blasted) return
        if (tick >= waveAt) {
            waveAt = tick + world.random(AbyssalSireRules.WAVE_TICKS)
            repeat(world.random(2..4)) { throwSpawn(npc, null) }
        }
        if (poolsLeft > 0 && tick >= nextAt) {
            poolsLeft--
            nextAt = tick + world.random(AbyssalSireRules.PANIC_POOL_TICKS)
            pool(npc, null)
        }
    }

    // ------------------------------------------------------------------ miasma pools

    /** The pool lands on the tile the player stands on one tick later. */
    private fun pool(npc: Npc, anim: Int?) {
        anim?.let { animate(npc, it) }
        val mine = owner ?: return
        later(1) {
            if (mine.isDead() || mine.tile !in room) return@later
            val at = Tile(mine.tile)
            pools += Pool(at, tick)
            BossIds.spot(SPOT_MIASMA)?.let { world.spawn(TileGraphic(at, it, 0)) }
            sound(1930, 15)
        }
    }

    private fun tickPools(npc: Npc) {
        for (pool in pools.toList()) {
            val age = tick - pool.placedAt
            if (age > AbyssalSireRules.POOL_LAST_TICK) { pools -= pool; continue }
            for (victim in listeners()) {
                val away = maxOf(kotlin.math.abs(victim.tile.x - pool.at.x), kotlin.math.abs(victim.tile.z - pool.at.z))
                val damage = AbyssalSireRules.poolDamage(age, away) ?: continue
                victim.hit(world.random(damage), source = npc)
            }
        }
    }

    // ------------------------------------------------------------------ spawns and tentacles

    private fun throwSpawn(npc: Npc, anim: Int?) {
        anim?.let { animate(npc, it) }
        val mine = owner ?: return
        if (minions.size >= AbyssalSireRules.MINION_CAP) return
        val under = Tile(mine.tile)
        val at = (1..8).map { under.transform(world.random(-2..2), world.random(-2..2)) }.firstOrNull { it in room && !world.collision.isClipped(it) } ?: under
        shoot(npc, at, Flight(SPOT_SPAWN, start = 108, end = 180, from = 91, to = 0, angle = 5))
        later(AbyssalSireRules.MINION_LAND_TICKS) {
            if (phase == Phase.DEAD || minions.size >= AbyssalSireRules.MINION_CAP) return@later
            sound(232)
            spawn(NPC_SPAWN, at)?.let { minions += Minion(it, tick) }
        }
    }

    private fun tickMinions(mine: Player) {
        for (minion in minions.toList()) {
            val npc = minion.npc
            if (!alive(npc)) continue
            val age = tick - minion.bornAt
            if (!minion.scion && age >= AbyssalSireRules.MINION_GROWN_TICKS) {
                minion.scion = true
                form(npc, NPC_SCION)
                animate(npc, ANIM_SCION_SPAWN)
                continue
            }
            npc.facePawn(mine)
            val close = distance(npc) <= 1
            if (age % AbyssalSireRules.MINION_ATTACK_TICKS != 0) {
                if (!close && !minion.scion) chase(npc)
                continue
            }
            when {
                close -> {
                    animate(npc, if (minion.scion) ANIM_SCION_MELEE else ANIM_SPAWN_ATTACK)
                    sound(236)
                    attack(npc, CombatClass.MELEE, if (minion.scion) AbyssalSireRules.SCION_MELEE_MAX else AbyssalSireRules.SPAWN_MAX, 0)
                }
                minion.scion -> {
                    animate(npc, ANIM_SCION_RANGED)
                    shoot(npc, mine, Flight(32, start = 20, end = 60, from = 6, to = 16, angle = 10, progress = 64))
                    attack(npc, CombatClass.RANGED, AbyssalSireRules.SCION_RANGED_MAX, 2)
                }
                else -> chase(npc)
            }
        }
    }

    /** A waking tentacle lashes at whoever stands under it. */
    private fun tickTentacles(mine: Player) {
        if (!tentaclesActive || tick % AbyssalSireRules.TENTACLE_TICKS != 0) return
        for (t in tentacles) {
            if (distance(t.npc, mine.tile) > 0) continue
            animate(t.npc, ANIM_TENTACLE_ATTACK)
            attack(t.npc, CombatClass.MELEE, AbyssalSireRules.tentacleMax(mine.isProtectedFrom(CombatClass.MELEE)), 1, typeless = true)
        }
    }

    // ------------------------------------------------------------------ the end

    override fun onNpcDeath(npc: Npc) {
        when {
            npc === sire -> {
                if (phase == Phase.DEAD) return
                phase = Phase.DEAD
                pools.clear()
                minions.toList().forEach { remove(it.npc) }
                minions.clear()
                BossRecords.finish(owner ?: player, arena.key, tick)
            }
            isLung(npc) -> {
                lungs.removeAll { it === npc }
                release(npc)
                if (lungs.isEmpty()) later(2) { mobilise() }
            }
            isMinion(npc) -> {
                minions.removeAll { it.npc === npc }
                release(npc)
            }
        }
    }

    /** It has gone; a new one sleeps here a little later. */
    fun finish(npc: Npc) {
        release(npc)
        room.end(AbyssalSireRules.RESPAWN_TICKS)
    }

    companion object {
        const val NPC_SLEEPING = 5886
        const val NPC_AWAKE = 5887
        const val NPC_STUNNED = 5888
        const val NPC_PUPPET = 5889
        const val NPC_WANDERING = 5890
        const val NPC_PANICKING = 5891
        const val NPC_APOCALYPSE = 5908
        const val NPC_TENTACLE_NORTH = 5909
        const val NPC_TENTACLE_SOUTH = 5910
        const val NPC_TENTACLE_UP = 5911
        const val NPC_TENTACLE_ACTIVE = 5912
        const val NPC_TENTACLE_STUNNED = 5913
        const val NPC_LUNG = 5914
        const val NPC_SPAWN = 5916
        const val NPC_SCION = 5918

        private const val ANIM_WAKING = 4528
        private const val ANIM_SPAWNS_AWAKE = 4530
        private const val ANIM_MIASMA_AWAKE = 4531
        private const val ANIM_MOBILISING = 4532
        private const val ANIM_HOOK = 5366
        private const val ANIM_MIASMA_WANDERING = 5367
        private const val ANIM_TELEPORT_PLAYER = 5368
        private const val ANIM_WHIP = 5369
        private const val ANIM_DOUBLE_HOOK = 5751
        private const val ANIM_DOUBLE_WHIPS = 5755
        private const val ANIM_SPAWNS_WANDERING = 7095
        private const val ANIM_PANIC = 7096
        private const val ANIM_APOCALYPSE = 7098
        const val ANIM_DEATH = 7100
        const val ANIM_LUNG_DEATH = 7102
        private const val ANIM_TENTACLE_WAKING = 7108
        private const val ANIM_TENTACLE_ATTACK = 7109
        private const val ANIM_TENTACLE_STUNNED = 7112
        private const val ANIM_TENTACLE_UNSTUNNED = 7114
        const val ANIM_SPAWN_DEATH = 4521
        private const val ANIM_SPAWN_ATTACK = 4522
        private const val ANIM_SCION_SPAWN = 7123
        private const val ANIM_SCION_MELEE = 7126
        private const val ANIM_SCION_RANGED = 7127
        /** Rev 667 id: the player lands after being pulled. */
        private const val ANIM_PLAYER_TELEPORTED = 1816

        private const val SPOT_SPAWN = 1274
        private const val SPOT_MIASMA = 1275

        fun ready() = BossIds.ready(
            npcs = listOf(NPC_SLEEPING, NPC_AWAKE, NPC_STUNNED, NPC_PUPPET, NPC_WANDERING, NPC_PANICKING, NPC_APOCALYPSE, NPC_TENTACLE_NORTH,
                NPC_TENTACLE_SOUTH, NPC_TENTACLE_UP, NPC_TENTACLE_ACTIVE, NPC_TENTACLE_STUNNED, NPC_LUNG, NPC_SPAWN, NPC_SCION),
            regions = listOf(11850, 11851, 12106, 12362, 12363), locs = listOf(AbyssalNexus.LOC_PASSAGE, AbyssalNexus.LOC_FONT, AbyssalNexus.LOC_OVERSEER),
            seqs = listOf(ANIM_WAKING, ANIM_SPAWNS_AWAKE, ANIM_MIASMA_AWAKE, ANIM_MOBILISING, ANIM_HOOK, ANIM_MIASMA_WANDERING, ANIM_TELEPORT_PLAYER,
                ANIM_WHIP, ANIM_DOUBLE_HOOK, ANIM_DOUBLE_WHIPS, ANIM_SPAWNS_WANDERING, ANIM_PANIC, ANIM_APOCALYPSE, ANIM_DEATH, ANIM_LUNG_DEATH,
                ANIM_TENTACLE_WAKING, ANIM_TENTACLE_ATTACK, ANIM_TENTACLE_STUNNED, ANIM_TENTACLE_UNSTUNNED, ANIM_SPAWN_DEATH, ANIM_SPAWN_ATTACK,
                ANIM_SCION_SPAWN, ANIM_SCION_MELEE, ANIM_SCION_RANGED),
            spots = listOf(SPOT_SPAWN, SPOT_MIASMA, 342, 32))
    }
}
