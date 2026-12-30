package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.playJingle
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random

/** One of the captains and mates in the cove. */
class TemporossHost(val npc: Npc?, val victory: Int, val area: String)

/** A fire of two by two tiles; it spreads twice before it settles (Wiki). */
class TemporossFire(val npc: Npc, val loc: GameObject?, val x: Int, val z: Int, var spreadAt: Int) {
    var spreads = 0

    fun covers(px: Int, pz: Int): Boolean = px in x..x + 1 && pz in z..z + 1
}

/**
 * The fight in one cove, after donor TSPS-241 `Fight` and `Attacks` (rsprox captures and the Wiki):
 *  - the HUD opens three ticks after arrival with a bar that fills, then Tempoross surfaces;
 *  - surfaced: the storm rises one a tick and at 350 the fight is lost; cannon fire takes energy; Tempoross attacks;
 *  - submerged: eleven ticks later the spirit pools open and the energy comes back in 77 ticks. Fishing the pools takes essence; none left is
 *    a win. After the third time under water the storm is out of control and the fight is soon lost.
 * Its attacks hurt nobody; they cost fish and tools. Energy and essence are ten times the Wiki's numbers.
 */
class TemporossFight(val cove: TemporossCove) {
    enum class Phase { INTRO, SURFACED, SUBMERGED, OVER }

    var phase = Phase.INTRO
        private set
    var ticks = 0
        private set
    var won: Boolean? = null
        private set
    var introBar = INTRO_FROM
        private set
    val maxEnergy = scaled(ENERGY_SOLO, ENERGY_FULL, cove.crew)
    val maxEssence = scaled(ESSENCE_SOLO, ESSENCE_FULL, cove.crew)
    var energy = maxEnergy
        private set
    var essence = maxEssence
        private set
    var storm = 0
        private set
    private var enraged = false
    private var submerges = 0
    private var submergedAt = 0
    private var firstSurface = 0
    private var boss: Npc? = null
    private val hosts = mutableListOf<TemporossHost>()
    val stations = TemporossStations(this)
    private val world get() = cove.world

    private class Event(val tick: Int, val calm: Boolean, val action: () -> Unit)

    private val events = mutableListOf<Event>()

    /** [untilOver]: dropped when the fight ends (the attacks), else only when the cove closes. */
    fun later(ticks: Int, untilOver: Boolean = false, action: () -> Unit) {
        events += Event(this.ticks + ticks, untilOver, action)
    }

    fun begin() {
        boss = cove.spawn(BOSS_SUBMERGED, BOSS_TILE)
        for ((npc, victory, at, area) in HOSTS) hosts += TemporossHost(cove.spawn(npc, at), victory, area)
        stations.setUp()
        later(1) { hostsSay("Tempoross will surface soon, prepare yourselves!") }
    }

    fun tick() {
        ticks++
        val due = events.filter { it.tick <= ticks }
        events.removeAll(due)
        due.forEach { if (!cove.closed) it.action() }
        if (cove.closed) return
        when (phase) {
            Phase.INTRO -> {
                if (ticks > HUD_DELAY) introBar += INTRO_STEP
                if (introBar >= INTRO_TO) surface(first = true)
            }
            Phase.SURFACED -> {
                storm = (storm + if (enraged) ENRAGED_STORM else 1).coerceAtMost(STORM_MAX)
                attack()
                if (storm >= STORM_MAX) lose()
            }
            Phase.SUBMERGED -> {
                if (ticks - submergedAt > REGEN_DELAY) energy = (energy + ceil(maxEnergy / REGEN_TICKS.toDouble()).toInt()).coerceAtMost(maxEnergy)
                if (energy >= maxEnergy) surface(first = false)
            }
            Phase.OVER -> Unit
        }
        if (cove.closed) return
        stations.tick()
        tickFires()
        if (ticks >= HUD_DELAY) cove.sailors.values.forEach { TemporossHud.draw(it, this) }
    }

    fun hostsSay(text: String) = hosts.forEach { it.npc?.forceChat(text) }

    // ---- phases ----

    private fun surface(first: Boolean) {
        phase = Phase.SURFACED
        if (first) firstSurface = ticks
        energy = maxEnergy
        storm = 0
        enraged = !first && submerges >= MAX_SURFACINGS
        when {
            enraged -> {
                cove.message("<col=$RED>Tempoross has gathered too much energy. The storm is out of control!</col>")
                hostsSay("Tempoross has gathered too much energy!")
                if (submerges == MAX_SURFACINGS) {
                    form(BOSS)
                    cove.animate(boss, BOSS_ENRAGED_TRANSITION)
                    later(5, untilOver = true) { if (enraged) enragedForm() }
                } else enragedForm()
            }
            else -> {
                form(BOSS)
                cove.animate(boss, if (first) BOSS_SPAWN else BOSS_WHIRL_TO_READY)
                hostsSay("Tempoross has surfaced, keep those cannons firing!")
            }
        }
        stations.onSurface()
        nextAttack = ticks + FIRST_ATTACK
        nextTorrent = -1
    }

    private fun enragedForm() {
        form(BOSS_ENRAGED)
        cove.animate(boss, BOSS_ENRAGED_SPAWN)
    }

    private fun submerge() {
        phase = Phase.SUBMERGED
        submergedAt = ticks
        submerges++
        energy = 0
        storm = 0
        enraged = false
        form(BOSS_SUBMERGED)
        cove.animate(boss, BOSS_READY_TO_WHIRL)
        cove.message("<col=$CYAN>Tempoross is vulnerable!</col>")
        hostsSay("Tempoross has submerged, fish from the whirlpools!")
        nextAttack = -1
        nextTorrent = -1
        stations.onSubmerge()
    }

    private fun form(osrsNpc: Int) { BossIds.npc(osrsNpc)?.let { boss?.setTransmogId(it) } }

    /** A cannon shot lands: raw and crystallised fish take 10 energy, cooked ones 15 (Wiki). */
    fun damageEnergy(amount: Int) {
        if (phase != Phase.SURFACED) return
        energy = (energy - amount).coerceAtLeast(0)
        if (energy == 0) submerge()
    }

    fun damageEssence(amount: Int) {
        if (phase != Phase.SUBMERGED) return
        essence = (essence - amount).coerceAtLeast(0)
        if (essence == 0) win()
    }

    fun raiseStorm(amount: Int) { if (phase == Phase.SURFACED) storm = (storm + amount).coerceAtMost(STORM_MAX - 1) }

    // ---- points ----

    fun addPoints(player: Player, amount: Int) {
        val sailor = cove.sailors[player] ?: return
        if (won != null) return
        val before = sailor.points
        sailor.points = (before + amount).coerceAtMost(MAX_POINTS)
        if (before < Tempoross.FIRST_PERMIT && sailor.points >= Tempoross.FIRST_PERMIT) player.message("You have earned enough points for a reward permit.")
    }

    // ---- the end ----

    private fun over(result: Boolean) {
        won = result
        phase = Phase.OVER
        events.removeAll { it.calm }
        nextAttack = -1
        nextTorrent = -1
        clearFires()
        stations.onOver()
        cove.sailors.values.forEach { it.player.interruptQueues() }
    }

    private fun win() {
        over(true)
        val time = ticks - firstSurface
        form(BOSS_DRAWING_WATER)
        cove.animate(boss, BOSS_DEATH)
        hosts.forEach { host -> BossIds.npc(host.victory)?.let { host.npc?.setTransmogId(it) } }
        hostsSay("Tempoross has retreated to the depths!")
        cove.sailors.values.forEach { reward(it, time) }
        celebrate(1)
        later(VICTORY_TICKS) { cove.players.forEach { sendHome(it) } }
    }

    /** The hosts cheer and then dance every five ticks, the cannoneers keep cheering. */
    private fun celebrate(tick: Int) {
        for (host in hosts) if (tick == 1) host.npc?.animate(CHEER) else if (tick % 5 == 0) host.npc?.animate(if (Random.nextBoolean()) DANCE else JIG)
        stations.crates.forEach { crate -> if (tick == 1 || Random.nextInt(7) == 0) crate.cannoneer?.animate(CHEER) }
        later(1) { celebrate(tick + 1) }
    }

    private fun reward(sailor: Sailor, time: Int) {
        val player = sailor.player
        // The Hoarding sigil promised this too, and only did Pest Control (found 2026-12-30).
        val earned = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling.hoardingReward(player, Tempoross.permitsFor(sailor.points))
        player.attr[Tempoross.PERMITS] = (Tempoross.permits(player) + earned).coerceAtMost(Tempoross.MAX_PERMITS)
        player.attr[Tempoross.KILLS] = Tempoross.kills(player) + 1
        player.message("<col=$PINK>The skies clear as Tempoross retreats to the depths.</col>")
        player.message("The Spirit Anglers will ferry you back to the Ruins of Unkah in 20 seconds.")
        val bestTime = player.attr[Tempoross.BEST_TIME]
        if (bestTime == null || time < bestTime) {
            player.attr[Tempoross.BEST_TIME] = time
            player.message("Subdued in <col=ef1020>${BossRecords.format(time)}</col> (new personal best).")
        } else player.message("Subdued in <col=ef1020>${BossRecords.format(time)}</col>. Personal best: ${BossRecords.format(bestTime)}.")
        val bestPoints = player.attr[Tempoross.BEST_POINTS] ?: 0
        if (sailor.points > bestPoints) {
            player.attr[Tempoross.BEST_POINTS] = sailor.points
            player.message("Points: <col=ef1020>${"%,d".format(sailor.points)}</col> (new personal best).")
        } else player.message("Points: <col=ef1020>${"%,d".format(sailor.points)}</col>. Personal best: ${"%,d".format(bestPoints)}.")
        player.message("Reward permits: <col=ef1020>$earned</col>. Total permits: <col=ef1020>${Tempoross.permits(player)}</col>.")
        player.message("Your Tempoross kill count is: <col=ff0000>${Tempoross.kills(player)}</col>.")
    }

    private fun lose() {
        over(false)
        for (player in cove.players) player.queue { messageBox("The force of Tempoross' storm forces the Spirit Anglers to sail back to safety...") }
        later(3) { cove.players.forEach { sendHome(it) } }
    }

    /** Back on the dock, with Captain Pudi's word on how it went. */
    fun sendHome(player: Player) {
        val victory = won == true
        player.playJingle(BOAT_JINGLE)
        cove.leave(player)
        player.queue {
            if (victory) {
                messageBox("Victorious, you sail back to the Ruins of Unkah to prepare for the next encounter...")
                chatNpc("Excellent work out there! The seas are safe for a little longer thanks to you!", npc = BossIds.npc(TemporossLobby.PUDI) ?: -1)
            } else {
                chatNpc("Argh, we let that storm grow too fierce... As soon as it's safe we'll 'ead straight back out!", npc = BossIds.npc(TemporossLobby.PUDI) ?: -1)
            }
        }
    }

    fun left(sailor: Sailor) = stations.untether(sailor, quiet = true)

    // ---- attacks ----

    private var nextAttack = -1
    private var nextTorrent = -1
    private var waveNext = true
    private val debris = mutableListOf<GameObject>()
    val fires = mutableListOf<TemporossFire>()
    private var waves = 0
    private var nextBurn = 0

    /** 0 = no wave on the screen, else how far the water has come (1 until 10). */
    var waveView = 0
        private set

    /** The first one comes 49 ticks after Tempoross surfaces, then every 50 to 55, wave and lightning in turn; none at or below 10% energy. */
    private fun attack() {
        if (energy <= maxEnergy / 10) {
            if (nextAttack in 0..ticks) nextAttack = ticks + CALM_TICKS
            return
        }
        if (nextTorrent in 0..ticks) {
            nextTorrent = -1
            torrent()
        }
        if (nextAttack < 0 || ticks < nextAttack) return
        val cooldown = Random.nextInt(50, 56)
        nextAttack = ticks + cooldown
        if (Random.nextInt(4) == 0) nextTorrent = ticks + cooldown / 2 + Random.nextInt(-5, 6)
        if (waveNext) wave() else lightning()
        waveNext = !waveNext
    }

    fun wave() {
        cove.message("<col=$RED>A colossal wave closes in...</col>")
        form(BOSS_DRAWING_WATER)
        cove.animate(boss, BOSS_TIDAL_WAVE)
        for (step in 1..WAVE_STEPS) later(1 + step, untilOver = true) { waveView = step }
        later(2, untilOver = true) { cove.sound(4038) }
        later(4, untilOver = true) { hostsSay("Tempoross is drawing in water, prepare yourselves!") }
        later(WAVE_TICKS) {
            waveView = 0
            if (phase == Phase.SURFACED) waveHits()
        }
    }

    private fun waveHits() {
        form(if (enraged) BOSS_ENRAGED else BOSS)
        cove.animate(boss, BOSS_SPAWN)
        debris.forEach { cove.remove(it) }
        debris.clear()
        for (at in DEBRIS_TILES) {
            cove.graphic(1843, cove.tile(at))
            cove.place(DEBRIS_LOCS.random(), cove.tile(at), type = 22)?.let { debris += it }
        }
        cove.sound(2163)
        val down = mutableListOf<Player>()
        for (sailor in cove.sailors.values) {
            val player = sailor.player
            if (sailor.tether != null) {
                player.message("...the rope keeps you securely upright as the wave washes over you.")
                addPoints(player, 10)
                continue
            }
            player.interruptQueues()
            player.message("...the wave slams into you, knocking you to the ground.")
            pushDestination(cove.x(player.tile), cove.z(player.tile))?.let { (x, z) ->
                player.stopMovement()
                if (cove.tile(x, z) != player.tile) player.moveTo(cove.tile(x, z))
                player.faceTile(cove.tile(BOSS_CENTRE))
                cove.animate(player, KNOCKDOWN)
                down += player
            }
            loseItems(player, "waves")
        }
        stations.breakTethers(storm)
        waves++
        clearFires()
        later(2) {
            cove.sailors.values.forEach { stations.untether(it) }
            down.filter { it in cove }.forEach { it.resetAnimation() }
        }
    }

    /** Up to five tiles away from Tempoross in one of the eight directions, until something is in the way; null between the ammunition crates. */
    fun pushDestination(x: Int, z: Int): Pair<Int, Int>? {
        if (x to z in BETWEEN_CRATES) return null
        val (stepX, stepZ) = octant(x - BOSS_TILE.first, z - BOSS_TILE.second)
        if (stepX == 0 && stepZ == 0) return null
        var at = x to z
        repeat(5) {
            val next = at.first + stepX to at.second + stepZ
            if (next !in cove.floor || !world.collision.canTraverse(cove.tile(at), TemporossCove.direction(stepX, stepZ), false, false)) return at
            at = next
        }
        return at
    }

    fun lightning() {
        cove.message("<col=$RED>A strong wind blows as clouds roll in...</col>")
        later(13, untilOver = true) { cove.animate(boss, BOSS_LIGHTNING) }
        for (at in strikes(Random.nextInt(4, 9))) {
            val tile = cove.tile(at)
            val shadow = cove.place(LIGHTNING_SHADOW, tile)
            cove.areaSound(2186, tile, 15)
            val cloud = cove.spawn(CLOUD, at)
            later(6) { cove.animate(cloud, 8876); cove.areaSound(2941, tile, 15, 120) }
            later(11) { cove.animate(cloud, 8877) }
            later(15) {
                cove.animate(cloud, 8878)
                cove.areaSound(4433, tile, 15)
                val strike = cove.spawn(STRIKE, at)
                later(2) { cove.remove(strike) }
            }
            later(16) {
                cove.remove(shadow)
                cove.animate(cloud, 8879)
                if (phase != Phase.OVER) ignite(at)
            }
            later(20) { cove.remove(cloud) }
        }
    }

    /** By the players where possible, the others anywhere on the ships and islands. */
    private fun strikes(count: Int): List<Pair<Int, Int>> {
        val chosen = mutableListOf<Pair<Int, Int>>()
        fun free(at: Pair<Int, Int>) = burnable(at.first, at.second) && chosen.none { abs(it.first - at.first) < 2 && abs(it.second - at.second) < 2 }
        for (player in cove.players.shuffled()) {
            if (chosen.size >= (count + 1) / 2) break
            (cove.x(player.tile) + Random.nextInt(-3, 4) to cove.z(player.tile) + Random.nextInt(-3, 4)).takeIf(::free)?.let { chosen += it }
        }
        val floor = cove.floor.toList()
        repeat(200) { if (chosen.size < count) floor.random().takeIf(::free)?.let { chosen += it } }
        return chosen
    }

    private fun burnable(x: Int, z: Int): Boolean = (0..1).all { dx -> (0..1).all { dz -> x + dx to z + dz in cove.floor } } &&
        fires.none { abs(it.x - x) < 2 && abs(it.z - z) < 2 }

    private fun ignite(at: Pair<Int, Int>) {
        if (!burnable(at.first, at.second)) return
        val npc = cove.spawn(FIRE, at) ?: return
        BossIds.spot(1840)?.let { npc.graphic(it) }
        val loc = cove.place(FIRE_VISUALS, cove.tile(at), rotation = Random.nextInt(4))
        cove.areaSound(159, cove.tile(at), 5)
        fires += TemporossFire(npc, loc, at.first, at.second, ticks + FIRE_SPREAD)
    }

    fun extinguish(fire: TemporossFire) {
        fires -= fire
        cove.remove(fire.npc)
        cove.remove(fire.loc)
    }

    private fun clearFires() = fires.toList().forEach { extinguish(it) }

    private fun tickFires() {
        if (fires.isEmpty()) return
        for (fire in fires.toList()) {
            if (ticks < fire.spreadAt || fire.spreads >= 2) continue
            fire.spreadAt = ticks + FIRE_SPREAD
            val to = listOf(2 to 0, -2 to 0, 0 to 2, 0 to -2).map { fire.x + it.first to fire.z + it.second }.filter { burnable(it.first, it.second) }.randomOrNull() ?: continue
            fire.spreads++
            cove.projectile(1839, cove.tile(fire.x, fire.z), cove.tile(to), cycles = 60, startHeight = 1, endHeight = 0, angle = 30)
            val wave = waves
            later(2, untilOver = true) { if (waves == wave) ignite(to) }
        }
        if (ticks < nextBurn) return
        nextBurn = ticks + 2
        for (player in cove.players) if (fires.any { it.covers(cove.x(player.tile), cove.z(player.tile)) }) loseItems(player, "fire")
    }

    fun burningIn(area: String): Boolean = fires.any { areaOf(it.x, it.z) == area }

    /** Lightning from the water to a cannon: it can't be loaded for a while and stuns whoever is loading it. */
    fun torrent() {
        val open = stations.crates.filter { !it.disabled(ticks) }
        val crate = open.filter { c -> cove.sailors.values.any { it.loading === c && ticks - it.loadedAt <= 2 } }.ifEmpty { open }.randomOrNull() ?: return
        cove.animate(boss, BOSS_TORRENT)
        val from = cove.tile(BOSS_CENTRE)
        cove.graphic(1841, from)
        cove.projectile(1842, from, cove.tile(crate.spec.cannonAt), cycles = 120, startHeight = 90, endHeight = 0)
        later(6, untilOver = true) { stations.disable(crate) }
    }

    /** A wave or a fire takes one of the cove's tools and a few harpoonfish. */
    private fun loseItems(player: Player, cause: String) {
        val parts = mutableListOf<String>()
        var fish = Random.nextInt(1, 4)
        for (id in listOf(Tempoross.RAW, Tempoross.COOKED, Tempoross.CRYSTALLISED)) {
            val taken = player.inventory.getItemCount(id).coerceAtMost(fish)
            if (taken <= 0) continue
            player.inventory.remove(id, taken)
            fish -= taken
            if ("fish" !in parts.joinToString()) parts += "some <col=$RED>fish</col>"
        }
        LOSABLE.entries.filter { player.inventory.contains(it.key) }.randomOrNull()?.let { (id, name) ->
            player.inventory.remove(id, 1)
            parts += "a <col=$RED>$name</col>"
        }
        if (parts.isNotEmpty()) player.message("You lose ${parts.joinToString(" and ")} to the $cause.")
    }

    fun douse(player: Player, npc: Npc) {
        val fire = fires.firstOrNull { it.npc === npc } ?: return
        if (!player.inventory.remove(Items.BUCKET_OF_WATER, 1).hasSucceeded()) {
            player.message("You need a bucket of water to put out the fire.")
            return
        }
        player.inventory.add(Items.BUCKET, 1)
        player.faceTile(npc.tile)
        player.animate(DOUSE)
        player.playSound(1733)
        player.playSound(2412)
        player.message("You extinguish the fire.")
        addPoints(player, 40)
        extinguish(fire)
    }

    fun fishingXp(player: Player, share: Double) = player.addXp(Skills.FISHING, Tempoross.xpBase(player) * share)

    companion object {
        const val BOSS = 10572
        const val BOSS_DRAWING_WATER = 10573
        const val BOSS_SUBMERGED = 10574
        const val BOSS_ENRAGED = 10575
        const val CLOUD = 10580
        const val STRIKE = 10581
        const val FIRE = 8643
        const val LIGHTNING_SHADOW = 41006
        const val FIRE_VISUALS = 37582
        val DEBRIS_LOCS = 41292..41295
        val DEBRIS_TILES = listOf(3055 to 2832, 3060 to 2861)

        val BOSS_TILE = 3043 to 2845

        /** The middle of its 9x9: where the shots go and the torrent starts. */
        val BOSS_CENTRE = 3047 to 2849

        private const val BOSS_SPAWN = 8897
        private const val BOSS_READY_TO_WHIRL = 8900
        private const val BOSS_WHIRL_TO_READY = 8901
        private const val BOSS_TIDAL_WAVE = 8902
        private const val BOSS_TORRENT = 8903
        private const val BOSS_DEATH = 8904
        private const val BOSS_LIGHTNING = 8905
        private const val BOSS_ENRAGED_TRANSITION = 8906
        private const val BOSS_ENRAGED_SPAWN = 8908
        private const val KNOCKDOWN = 7211

        // The same animation in both caches.
        private const val CHEER = 862
        private const val DANCE = 866
        private const val JIG = 2106
        private const val DOUSE = 2771
        const val BOAT_JINGLE = 171

        private data class HostSpec(val npc: Int, val victory: Int, val at: Pair<Int, Int>, val area: String)

        private val HOSTS = listOf(HostSpec(10587, 10588, 3036 to 2852, "west"), HostSpec(10585, 10586, 3058 to 2846, "east"),
            HostSpec(10593, 10595, 3043 to 2869, "north"), HostSpec(10596, 10597, 3041 to 2834, "south"))

        val LOSABLE = mapOf(Items.HAMMER to "Hammer", Items.ROPE to "Rope", Items.BUCKET to "Bucket", Items.BUCKET_OF_WATER to "Bucket of water")

        /** The dark shades OSRS uses on a chatbox that is not see-through; ours never is. */
        const val RED = "ef1020"
        const val CYAN = "005f7f"
        const val PINK = "a53fff"

        const val MAX_PLAYERS = 40
        const val HUD_DELAY = 3
        const val INTRO_FROM = 130
        const val INTRO_TO = 240
        private const val INTRO_STEP = 2
        const val STORM_MAX = 350
        private const val ENRAGED_STORM = 12
        private const val REGEN_DELAY = 11
        private const val REGEN_TICKS = 77
        private const val MAX_SURFACINGS = 3
        private const val FIRST_ATTACK = 49
        private const val CALM_TICKS = 25
        private const val WAVE_TICKS = 13
        const val WAVE_STEPS = 10
        private const val FIRE_SPREAD = 40
        private const val VICTORY_TICKS = 31
        private const val MAX_POINTS = 32_000

        /** For one player and per player with a full ship; in between it goes down with every player (Wiki, Mod Squid). */
        private const val ENERGY_SOLO = 2683
        private const val ENERGY_FULL = 1800
        private const val ESSENCE_SOLO = 2492
        private const val ESSENCE_FULL = 1700

        fun scaled(solo: Int, full: Int, players: Int): Int {
            val n = players.coerceIn(1, MAX_PLAYERS)
            return ((solo + (full - solo) * (n - 1) / (MAX_PLAYERS - 1).toDouble()) * n).roundToInt()
        }

        /** Between the two crates of a ship nobody is pushed (Wiki). */
        val BETWEEN_CRATES = setOf(3038 to 2849, 3056 to 2849)

        /** The nearest of the eight directions; diagonal unless one side is more than twice the other. */
        fun octant(dx: Int, dz: Int): Pair<Int, Int> = when {
            abs(dx) > abs(dz) * 2 -> dx.sign to 0
            abs(dz) > abs(dx) * 2 -> 0 to dz.sign
            else -> dx.sign to dz.sign
        }

        fun areaOf(x: Int, z: Int): String = if (z >= 2859) "north" else if (z < 2840) "south" else if (x <= 3046) "west" else "east"
    }
}
