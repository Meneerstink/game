package gg.rsmod.plugins.content.areas.godwars.nex

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.freeze
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.setVarc


/**
 * Nex (Ancient Prison) encounter manager. One fight per world, started when the first player enters
 * the arena and torn down once the arena is empty.
 *
 * The OSRS phase thresholds unlock each mage in turn. Nex can lose another 170 hitpoints
 * below a threshold before becoming immune until the mage dies (Jagex, 25 June 2025).
 * In the Zaros phase she heals 500 hitpoints and starts with Soul Split.
 *
 * Ids, tiles, animations and graphics ported from the Novite donor (ZarosGodwars, Nex, NexCombat,
 * Fumus/Umbra/Cruor/GlaciesCombat) and the Matrix 718 combat definitions.
 */
object NexEncounter {
    val ARENA_X = 2909..2939
    val ARENA_Z = 5186..5220
    val ENTRY_TILE = Tile(2911, 5204, 0)
    val CENTRE = Tile(2924, 5202, 0)
    val NEX_SPAWN = Tile(2924, 5202, 0)

    /** North, east, south, west — "There is... NO ESCAPE!" rush start points. */
    val NO_ESCAPE_TILES = listOf(Tile(2924, 5213, 0), Tile(2934, 5202, 0), Tile(2924, 5192, 0), Tile(2913, 5202, 0))

    /** Fumus, Umbra, Cruor, Glacies spawn corners. */
    val MINION_SPAWNS = listOf(Tile(2913, 5215, 0), Tile(2937, 5215, 0), Tile(2937, 5191, 0), Tile(2913, 5191, 0))
    val MINION_IDS = intArrayOf(Npcs.FUMUS, Npcs.UMBRA, Npcs.CRUOR, Npcs.GLACIES)

    // The DSL divides historical hand-written x10 source values by ten before runtime.
    const val MAX_LIFEPOINTS = 3400
    internal const val PHASE_LIFEPOINTS = MAX_LIFEPOINTS / 5
    private const val TRANSITION_DAMAGE = 170
    const val ZAROS_HEAL = 500
    const val SOUND_START = 3295
    const val SOUND_DEATH = 3323
    const val SOUND_VIRUS = 3296
    const val SOUND_BLOOD_SACRIFICE = 3293
    const val SOUND_NO_ESCAPE_START = 3294
    const val SOUND_NO_ESCAPE_HIT = 3292
    const val SOUND_SHADOW_TRAPS = 3314
    const val SOUND_DARKNESS = 3322
    const val SOUND_SIPHON = 3317
    const val SOUND_ICE_PRISON = 3308
    const val SOUND_ICE_BARRICADE = 3316
    const val HIT_SOUND_THRESHOLD = 15
    val HIT_SOUNDS = intArrayOf(3326, 3324, 3320, 3319, 3318, 3315, 3311, 3309, 3305, 3301, 3300, 3297)

    const val ANIM_START = 6355
    const val ANIM_CALL_MINION = 6987
    const val ANIM_MAGIC = 6986
    const val ANIM_SPECIAL = 6984
    const val ANIM_SIPHON = 6948
    const val ANIM_NO_ESCAPE = 6321
    const val ANIM_DEATH = 6951
    /** C4: Darkan NexArena.java:163-164 "AT LAST!" anim 6355 + spotanim 1217 (3353 = a Matrix 718 id, not in the 667 cache). */
    const val GFX_START = 1217
    /** C4: Darkan Nex.java:230-231 "NOW, THE POWER OF ZAROS!" anim 6326 + spotanim 1204 (3376 is not in the 667 cache). */
    const val GFX_ZAROS = 1204
    const val ANIM_ZAROS = 6326
    const val GFX_WRATH = 2259
    const val GFX_DARKNESS = 1217
    const val GFX_ICE_PRISON = 1215
    const val GFX_SIPHON = 1201
    const val GFX_NO_ESCAPE = 1216
    const val GFX_SHADOW_TRAP = 383
    const val GFX_BLOOD_HIT = 376
    const val GFX_ICE_HIT = 369
    const val GFX_REAVER_SPAWN = 1315
    const val GFX_PLAYER_SACRIFICE = 2767
    const val PROJ_MAGIC = 362
    const val PROJ_SHADOW = 380
    const val PROJ_BLOOD = 374
    /** C4: Darkan NexCombat.java:96/131 - smoke and Zaros magic fly as projectile 306 (471 is the impact, not the projectile). */
    const val PROJ_SMOKE_ZAROS = 306
    /** C4: Darkan NexCombat.java:96/107/131 - impact spotanim on the target when a smoke / shadow / Zaros attack arrives. */
    const val GFX_MAGIC_IMPACT = 471
    const val PROJ_MINION_POWER = 2244
    const val PROJ_WRATH = 2261
    const val PROJ_WRATH_CENTRE = 2260
    /** C4: CS2 1170 reads VARC 1435 for overlay 601:1's transparency (Darkan sendVarc); no client script reads varp 1435. */
    const val DARKNESS_VARC = 1435

    const val DEATH_DELAY = 6
    const val RESTART_DELAY = 100

    val SACRIFICE_TARGET = AttributeKey<Boolean>()

    enum class Phase(val minionName: String, val callout: String, val startSound: Int, val transitionSound: Int) {
        SMOKE("Fumus", "Fill my soul with smoke!", 3325, 3310),
        SHADOW("Umbra", "Darken my shadow!", 3313, 3307),
        BLOOD("Cruor", "Flood my lungs with blood!", 3299, 3298),
        ICE("Glacies", "Infuse me with the power of ice!", 3304, 3327),
        ZAROS("", "NOW, THE POWER OF ZAROS!", -1, 3312),
    }

    lateinit var world: World

    var nex: Npc? = null
        private set
    var phase = Phase.SMOKE
        private set
    val minions = arrayOfNulls<Npc>(4)
    val reavers = ArrayList<Npc>()

    /** True while Nex is waiting for the current phase's minion to die. */
    var awaitingMinion = false
        private set

    /** True from the first "AT LAST!" until Nex begins attacking. */
    var intro = false
        private set
    var firstStageAttack = false
        private set
    var fightActive = false
        private set
    var restartCountdown = -1
    var siphoning = false
    var darkness = false
        private set

    fun inArena(tile: Tile): Boolean = tile.height == 0 && tile.x in ARENA_X && tile.z in ARENA_Z

    fun players(): List<Player> {
        val list = ArrayList<Player>()
        world.players.forEach { if (inArena(it.tile) && it.isAlive()) list.add(it) }
        return list
    }

    /** Called from the arena plugin when a player enters; starts a fight if none is running. */
    fun playerEntered(player: Player) {
        if (darkness) player.setVarc(DARKNESS_VARC, darknessFor(player))
        if (!fightActive) {
            start()
        }
    }

    fun playerLeft(player: Player) {
        player.setVarc(DARKNESS_VARC, 255)
        player.attr.remove(SACRIFICE_TARGET)
        infected.remove(player)
        shades.remove(player)
        engulfed.remove(player)
        if (players().isEmpty()) {
            end()
        }
    }

    /** Processes one game tick of encounter bookkeeping; bound to a world timer in the plugin. */
    fun cycle() {
        if (restartCountdown > 0) {
            restartCountdown--
            if (restartCountdown == 0) {
                if (players().isNotEmpty()) start() else end()
            }
        }
        if (!fightActive) return
        if (players().isEmpty()) {
            end()
            return
        }
        val boss = nex ?: return
        if (!awaitingMinion && !intro && boss.isAlive()) {
            checkPhaseThreshold(boss)
        }
        cycleDarkness(boss)
        cycleVirus()
    }

    fun start() {
        if (fightActive) return
        // N25 round 2: a fight starts from Nex's clean rotation state - a No Escape rush left over from the last fight must not
        // keep the new Nex waiting (only on_npc_pre_death reset it before; a fight that ended by leaving/logout kept busy=true).
        NexCombatScript.reset()
        fightActive = true
        intro = true
        firstStageAttack = false
        awaitingMinion = false
        siphoning = false
        phase = Phase.SMOKE
        restartCountdown = -1
        val boss = Npc(Npcs.NEX, Tile(NEX_SPAWN), world)
        boss.respawns = false
        boss.walkRadius = 0
        // C4: Darkan NexCombat.autoAttack follows for melee with calcFollow(target, true) = the intelligent route finder
        // (Entity.java:607-616), not the straight-line npc walk that stops at the first blocked step.
        boss.smartPathfinding = true
        boss.hitModifier = { hit -> modifyHit(boss, hit) }
        world.spawn(boss)
        nex = boss
        playSound(boss, SOUND_START)
        world.queue {
            boss.forceChat("AT LAST!")
            boss.animate(ANIM_START)
            boss.graphic(GFX_START)
            wait(5)
            for (index in MINION_IDS.indices) {
                if (!fightActive) return@queue
                val minion = Npc(MINION_IDS[index], Tile(MINION_SPAWNS[index]), world)
                minion.respawns = false
                minion.walkRadius = 0
                minion.hitModifier = { hit -> if (!awaitingMinion || index != phase.ordinal) hit.hitmarks.forEach { it.damage = 0 } }
                world.spawn(minion)
                minions[index] = minion
                val phase = Phase.values()[index]
                boss.forceChat("${phase.minionName}!")
                boss.animate(ANIM_CALL_MINION)
                minion.animate(ANIM_CALL_MINION)
                playSound(boss, phase.startSound)
                world.spawn(boss.createProjectile(minion, PROJ_MINION_POWER, ProjectileType.MAGIC))
                wait(5)
            }
            if (!fightActive) return@queue
            boss.forceChat(Phase.SMOKE.callout)
            playSound(boss, Phase.SMOKE.transitionSound)
            firstStageAttack = true
            intro = false
            NexCombatScript.phaseStarted(Phase.SMOKE, boss)
            engageRandomPlayer(boss)
        }
    }

    fun end() {
        fightActive = false
        NexCombatScript.reset()
        intro = false
        firstStageAttack = false
        awaitingMinion = false
        siphoning = false
        restartCountdown = -1
        nex?.let { if (it.isSpawned()) world.remove(it) }
        nex = null
        minions.forEachIndexed { i, m -> m?.let { if (it.isSpawned()) world.remove(it) }; minions[i] = null }
        clearReavers()
        applyDarkness(false)
        infected.clear()
    }

    fun minionIndex(npc: Npc): Int = minions.indexOfFirst { it === npc }

    /** Mages.Nex.js: a mage fights only after Nex's "X, don't fail me!" (her phase waits on it). */
    fun mageActive(npc: Npc): Boolean = awaitingMinion && minionIndex(npc) == phase.ordinal

    fun engageRandomPlayer(boss: Npc) {
        val target = players().randomOrNull() ?: return
        boss.attack(target)
    }

    /**
     * The transition damage budget is shared by all splats, including multiple splats from one attack.
     */
    private fun modifyHit(boss: Npc, hit: gg.rsmod.game.model.Hit) {
        val damage = hit.hitmarks.sumOf { it.damage }
        if (shouldPlayHitSound(damage)) {
            playSound(boss, HIT_SOUNDS[boss.world.random(HIT_SOUNDS.lastIndex)])
        }
        if (intro) {
            hit.hitmarks.forEach { it.damage = 0 }
            return
        }
        if (siphoning) {
            // OSRS Siphon: every hit on her while she siphons heals her by the whole hit (no 50 cap in OSRS).
            var total = 0
            hit.hitmarks.forEach { total += it.damage.coerceAtLeast(0); it.damage = 0 }
            if (total > 0) {
                heal(boss, total)
            }
            return
        }
        limitDamage(phase, boss.getCurrentLifepoints(), hit.hitmarks)
    }

    private fun checkPhaseThreshold(boss: Npc) {
        if (phase == Phase.ZAROS) return
        val floor = phaseFloor(phase)
        if (boss.getCurrentLifepoints() <= floor) {
            awaitingMinion = true
            boss.forceChat("${phase.minionName}, don't fail me!")
            val minion = minions[phase.ordinal]
            if (minion == null || !minion.isSpawned() || minion.isDead()) {
                onMinionDeath(phase.ordinal)
            } else {
                players().randomOrNull()?.let { minion.attack(it) }
            }
        }
    }

    /** Called from the plugin when Fumus/Umbra/Cruor/Glacies die. */
    fun onMinionDeath(index: Int) {
        val boss = nex ?: return
        if (!fightActive || boss.isDead() || !awaitingMinion || index != phase.ordinal) return
        minions[index] = null
        awaitingMinion = false
        when (phase) {
            Phase.SHADOW -> applyDarkness(false)
            Phase.BLOOD -> clearReavers()
            else -> {}
        }
        phase = Phase.values()[phase.ordinal + 1]
        firstStageAttack = true
        boss.forceChat(phase.callout)
        playSound(boss, phase.transitionSound)
        // C4: Darkan Nex.nextPhase (Nex.java:208-236) - the new phase's minion sends its power (projectile 2244) to Nex; only the
        // Zaros phase has its own animation + graphic. (Was anim 6986 + spotanim 3375 on every change: 3375 is not in the 667 cache.)
        minions.getOrNull(phase.ordinal)?.takeIf { it.isSpawned() }?.let { world.spawn(it.createProjectile(boss, PROJ_MINION_POWER, ProjectileType.MAGIC)) }
        NexCombatScript.phaseStarted(phase, boss)
        if (phase == Phase.ZAROS) {
            boss.animate(ANIM_ZAROS)
            boss.graphic(GFX_ZAROS)
            heal(boss, ZAROS_HEAL)
            NexZarosForms.apply(boss, NexZarosForms.formAfterAttacks(0))
        }
        world.queue {
            wait(2)
            if (fightActive && boss.isAlive() && boss.getCombatTargetOrNull() == null) engageRandomPlayer(boss)
        }
    }

    fun heal(boss: Npc, amount: Int) {
        val max = MAX_LIFEPOINTS
        boss.setCurrentLifepoints((boss.getCurrentLifepoints() + amount).coerceAtMost(max))
    }

    fun phaseFloor(phase: Phase): Int =
        if (phase == Phase.ZAROS) 0 else MAX_LIFEPOINTS - PHASE_LIFEPOINTS * (phase.ordinal + 1)

    internal fun limitDamage(phase: Phase, hitpoints: Int, hitmarks: Iterable<gg.rsmod.game.model.Hit.Hitmark>) {
        val floor = (phaseFloor(phase) - TRANSITION_DAMAGE).coerceAtLeast(0)
        var remaining = (hitpoints - floor).coerceAtLeast(0)
        hitmarks.forEach { mark ->
            mark.damage = minOf(mark.damage, remaining)
            remaining -= mark.damage.coerceAtLeast(0)
        }
    }

    private fun playSound(npc: Npc, id: Int) {
        if (id >= 0) npc.world.spawn(AreaSound(tile = npc.tile, id = id, radius = 10, volume = 1))
    }

    internal fun playEncounterSound(npc: Npc, id: Int) = playSound(npc, id)

    fun consumeFirstStageAttack(): Boolean {
        if (!firstStageAttack) return false
        firstStageAttack = false
        return true
    }

    fun shouldPlayHitSound(damage: Int): Boolean = damage >= HIT_SOUND_THRESHOLD

    /** Nex death: Wrath burst, drops handled by the definition plugin, restart after a minute. */
    fun onNexDeath(boss: Npc) {
        if (!fightActive) return
        // Novite Nex.sendDeath: the Wrath form (667 headIcon 19) for the death animation.
        NexZarosForms.apply(boss, NexZarosForms.DEATH_FORM)
        playSound(boss, SOUND_DEATH)
        boss.forceChat("Taste my wrath!")
        boss.graphic(GFX_WRATH)
        val centre = boss.getCentreTile()
        for (dx in -2..2 step 2) {
            for (dz in -2..2 step 2) {
                if (dx == 0 && dz == 0) continue
                world.spawn(boss.createProjectile(centre.transform(dx * 2, dz * 2), PROJ_WRATH, ProjectileType.MAGIC))
            }
        }
        // OSRS Wrath: up to 50 on tick 7 to anyone within 2 tiles of her centre.
        world.queue {
            wait(NexOsrsRules.WRATH_DELAY)
            players().filter { it.tile.isWithinRadius(centre, NexOsrsRules.WRATH_RADIUS) }.forEach { player ->
                player.hit(world.random(NexOsrsRules.WRATH_DAMAGE), HitType.REGULAR_HIT, source = boss)
            }
        }
        minions.forEachIndexed { i, m -> m?.let { if (it.isSpawned()) world.remove(it) }; minions[i] = null }
        clearReavers()
        applyDarkness(false)
        fightActive = false
        awaitingMinion = false
        siphoning = false
        nex = null
        restartCountdown = RESTART_DELAY
    }

    /* ----------------------------- smoke phase: virus ----------------------------- */

    /* ----------------------------- shadow phase: darkness ----------------------------- */

    /** Embrace darkness: ticks left (0 = none). Every player's shade moves toward his own goal ([NexOsrsRules.darknessGoal]). */
    private var darknessTicks = 0
    private val shades = HashMap<Player, Int>()
    private val engulfed = HashMap<Player, Int>()

    /** Specials.darkness: 31 ticks of darkness through VARC 1435 (CS2 1170: overlay 601:1's transparency, 255 = clear). */
    fun startDarkness() {
        darkness = true
        darknessTicks = NexOsrsRules.DARKNESS_TICKS
        shades.clear()
        engulfed.clear()
    }

    fun applyDarkness(enabled: Boolean) {
        if (enabled) {
            startDarkness()
            return
        }
        darkness = false
        darknessTicks = 0
        shades.clear()
        engulfed.clear()
        if (::world.isInitialized) world.players.forEach { if (inArena(it.tile)) it.setVarc(DARKNESS_VARC, NexOsrsRules.DARKNESS_CLEAR) }
    }

    /**
     * One tick of darkness: each player's shade steps 40 toward 50 beside her, 100 within 2, 150 within 4, else 200; after 7 ticks
     * at the darkest he is engulfed for 9-17 a tick. Off when its 31 ticks, the shadow phase or the fight end.
     */
    private fun cycleDarkness(boss: Npc) {
        if (!darkness) return
        if (phase != Phase.SHADOW || !boss.isAlive() || darknessTicks <= 0) {
            applyDarkness(false)
            return
        }
        darknessTicks--
        for (player in players()) {
            val current = shades[player] ?: NexOsrsRules.DARKNESS_CLEAR
            val shade = NexOsrsRules.darknessStep(current, NexOsrsRules.darknessGoal(distanceToBody(boss, player.tile)))
            shades[player] = shade
            if (shade != current) player.setVarc(DARKNESS_VARC, shade)
            val at = if (shade <= NexOsrsRules.DARKNESS_NEAR) (engulfed[player] ?: 0) + 1 else 0
            engulfed[player] = at
            if (at > NexOsrsRules.DARKNESS_ENGULF_AFTER) {
                player.hit(world.random(NexOsrsRules.DARKNESS_DAMAGE), HitType.REGULAR_HIT, source = boss)
            }
        }
        if (darknessTicks == 0) applyDarkness(false)
    }

    private fun darknessFor(player: Player): Int = shades[player] ?: NexOsrsRules.DARKNESS_CLEAR

    /** Chebyshev distance from [tile] to the nearest tile of [boss]'s body (0 = under her, 1 = beside her). */
    fun distanceToBody(boss: Npc, tile: Tile): Int {
        val size = boss.getSize()
        val dx = maxOf(boss.tile.x - tile.x, 0, tile.x - (boss.tile.x + size - 1))
        val dz = maxOf(boss.tile.z - tile.z, 0, tile.z - (boss.tile.z + size - 1))
        return maxOf(dx, dz)
    }

    /* ----------------------------- smoke phase: virus ----------------------------- */

    /** Infected players and the world cycle they caught the virus. */
    private val infected = HashMap<Player, Int>()

    /** Specials.virus: [player] is infected for 11 ticks (a player already infected keeps his own infection). */
    fun infect(player: Player) {
        if (player in infected) return
        infected[player] = world.currentCycle
    }

    fun isInfected(player: Player): Boolean = player in infected

    /** Every infected player coughs on tick 2, 5 and 8 of his infection, passing it to anyone at most a tile away. */
    private fun cycleVirus() {
        if (infected.isEmpty()) return
        val now = world.currentCycle
        val coughing = ArrayList<Player>()
        val iterator = infected.entries.iterator()
        while (iterator.hasNext()) {
            val (player, since) = iterator.next()
            val age = now - since
            if (age >= NexOsrsRules.VIRUS_TICKS || !player.isOnline || player.isDead() || !inArena(player.tile)) {
                iterator.remove()
                continue
            }
            if (age in NexOsrsRules.VIRUS_COUGH_TICKS) coughing += player
        }
        for (player in coughing) {
            NexCombatScript.virusCough(player)
            players().filter { it !== player && NexOsrsRules.virusReaches(player.tile, it.tile) }.forEach { infect(it) }
        }
    }

    /* ----------------------------- blood phase: reavers ----------------------------- */

    fun spawnReavers(boss: Npc) {
        val count = NexOsrsRules.reavers(players().size)
        repeat(count) {
            val tile = world.findRandomTileAround(boss.getCentreTile(), radius = 3) ?: return@repeat
            val reaver = Npc(13458, tile, world)
            reaver.respawns = false
            reaver.walkRadius = 3
            reaver.graphic(GFX_REAVER_SPAWN)
            if (world.spawn(reaver)) {
                reavers.add(reaver)
                players().randomOrNull()?.let { reaver.attack(it) }
            }
        }
    }

    fun clearReavers() {
        reavers.forEach { if (it.isSpawned()) world.remove(it) }
        reavers.clear()
    }

    /* ----------------------------- ice phase: containment ----------------------------- */

    /**
     * Specials.containment "Contain this!": 5 ticks after the line icicles rise on the 5x5 around her body; anyone on them takes up
     * to 60 (half praying against missiles), is held 10 ticks and cannot use protection prayers for 8.
     */
    fun containment(boss: Npc) {
        val base = boss.getCentreTile()
        world.queue {
            wait(NexOsrsRules.CONTAINMENT_TICKS)
            if (!fightActive || nex !== boss) return@queue
            for (dz in -2..2) {
                for (dx in -2..2) {
                    if (dx in -1..1 && dz in -1..1) continue
                    val tile = base.transform(dx, dz)
                    if (world.collision.isClipped(tile)) continue
                    players().filter { it.tile.sameAs(tile) }.forEach { player ->
                        val max = NexOsrsRules.containmentMax(player.isProtectedFrom(gg.rsmod.game.model.combat.CombatClass.RANGED))
                        player.animate(1113)
                        player.hit(world.random(0..max), HitType.REGULAR_HIT, source = boss)
                        player.message("The icicle spikes you to the spot!")
                        player.message(NexCombatScript.INJURED_MESSAGE)
                        player.stopMovement()
                        player.freeze(NexOsrsRules.CONTAINMENT_HOLD_TICKS)
                        NexPrayer.disableProtection(player, NexOsrsRules.PRAYER_BLOCK_TICKS)
                    }
                    world.spawnTemporaryObject(DynamicObject(Objs.STALAGMITE_57263, 10, 0, tile), NexOsrsRules.CONTAINMENT_CLEAR_TICKS)
                }
            }
        }
    }
}

/** Extension mirroring PawnExt.getCombatTarget without a plugin-scope import cycle. */
fun Npc.getCombatTargetOrNull(): Pawn? = attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get()

typealias Pawn = gg.rsmod.game.model.entity.Pawn
