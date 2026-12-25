package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.learnedBarbarianHarpooning
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.skills.fishing.Harpoons
import kotlin.math.floor
import kotlin.random.Random

/** A rectangle of tiles in OSRS coordinates. */
data class Box(val minX: Int, val minZ: Int, val maxX: Int, val maxZ: Int) {
    fun has(x: Int, z: Int): Boolean = x in minX..maxX && z in minZ..maxZ
    operator fun contains(tile: Tile): Boolean = has(tile.x, tile.z)
}

/**
 * Tempoross, the skilling boss of OSRS. Translated from donor TSPS-241 `plugins/minigames/tempoross` (messages, tiles and timings from its
 * rsprox recordings, numbers and loot from the OSRS Wiki). The lobby is [TemporossLobby], one trip is a [TemporossCove] with a
 * [TemporossFight]; this holds what a player keeps and what they fish with. Code names OSRS ids, [BossIds] knows ours.
 */
object Tempoross {
    const val FISHING_LEVEL = 35
    const val COVE_REGION = 12078

    const val RAW = 26399
    const val COOKED = 26400
    const val CRYSTALLISED = 26401
    const val CASKET = 26402
    const val TACKLE_BOX = 26403
    const val BIG_HARPOONFISH = 26404
    const val SPIRIT_HEADBAND = 26405
    const val SPIRIT_TOP = 26406
    const val SPIRIT_WADERS = 26407
    const val SPIRIT_BOOTS = 26408
    val SPIRIT_ANGLER = listOf(SPIRIT_HEADBAND, SPIRIT_TOP, SPIRIT_WADERS, SPIRIT_BOOTS)

    /** Harpoonfish, best ammunition first. They never leave the cove (Wiki). */
    val FISH = listOf(COOKED, CRYSTALLISED, RAW)

    val KILLS = AttributeKey<Int>(persistenceKey = "tempoross_kills")
    val PERMITS = AttributeKey<Int>(persistenceKey = "tempoross_permits")
    val BEST_TIME = AttributeKey<Int>(persistenceKey = "tempoross_best_time")
    val BEST_POINTS = AttributeKey<Int>(persistenceKey = "tempoross_best_points")

    /** Set while a player is in the cove: after a crash he comes back on the dock. */
    val INSIDE = AttributeKey<Boolean>(persistenceKey = "tempoross_inside")

    /** He heard Captain Pudi's explanation with 35 Fishing; most people in Unkah speak differently after that. */
    val MET_PUDI = AttributeKey<Boolean>(persistenceKey = "tempoross_met_pudi")

    const val FIRST_PERMIT = 2_000
    const val PER_PERMIT = 700
    const val MAX_PERMITS = 8_000

    fun ready(): Boolean = BossIds.region(COVE_REGION) != null && BossIds.npc(TemporossFight.BOSS) != null && BossIds.loc(TemporossLobby.LADDER) != null

    fun kills(player: Player): Int = player.attr[KILLS] ?: 0

    fun permits(player: Player): Int = player.attr[PERMITS] ?: 0

    /** One permit at 2,000 points, one more per 700, and the remainder as a chance at another (Wiki). [roll] is 0.0 until 1.0. */
    fun permitsFor(points: Int, roll: Double = Random.nextDouble()): Int {
        if (points < FIRST_PERMIT) return 0
        val over = points - FIRST_PERMIT
        return 1 + over / PER_PERMIT + if (roll < (over % PER_PERMIT).toDouble() / PER_PERMIT) 1 else 0
    }

    /** The Wiki's harpoonfish xp for a base Fishing level, before the share of each action. */
    fun xpBase(level: Int): Int {
        val capped = level.coerceIn(FISHING_LEVEL, 99)
        return if (capped < 70) 450 + (1000 - 450) * (capped - 35) / (99 - 35) else 890 + (1000 - 890) * (capped - 70) / (99 - 70)
    }

    fun xpBase(player: Player): Int = xpBase(player.skills.getMaxLevel(Skills.FISHING))

    // ---- harpoons ----

    enum class Harpoon(val low: Int, val high: Int) { PLAIN(170, 255), DRAGON(178, 267), CRYSTAL(187, 280) }

    class Tool(val harpoon: Harpoon, val kind: Harpoons.Kind? = null, val bareHanded: Boolean = false)

    /** The best harpoon [player] carries and may use, else bare hands after Otto's lesson (55 Fishing, 35 Strength); null = none. */
    fun toolOf(player: Player): Tool? {
        when (val kind = Harpoons.best(player)) {
            null -> Unit
            Harpoons.Kind.CRYSTAL -> return Tool(Harpoon.CRYSTAL, kind)
            else -> return Tool(Harpoon.DRAGON, kind)
        }
        if (Harpoons.has(player, Items.HARPOON) || Harpoons.has(player, Items.BARBTAIL_HARPOON)) return Tool(Harpoon.PLAIN)
        val taught = player.attr.has(learnedBarbarianHarpooning) && player.skills.getCurrentLevel(Skills.FISHING) >= 55 &&
            player.skills.getCurrentLevel(Skills.STRENGTH) >= 35
        return if (taught) Tool(Harpoon.PLAIN, bareHanded = true) else null
    }

    /** OSRS skilling success out of 256, between the values of level 1 and 99. */
    fun catchChance(level: Int, harpoon: Harpoon): Double {
        val value = floor(harpoon.low * (99 - level) / 98.0 + harpoon.high * (level - 1) / 98.0 + 0.5)
        return ((1 + value) / 256).coerceAtMost(1.0)
    }

    /** A rope ties him to a mast; the whole spirit angler outfit has a harness of its own. */
    fun canTether(player: Player): Boolean = player.inventory.contains(Items.ROPE) || SPIRIT_ANGLER.all { player.equipment.contains(it) }

    fun dropCoveItems(player: Player) = FISH.forEach { fish -> player.inventory.getItemCount(fish).takeIf { it > 0 }?.let { player.inventory.remove(fish, it) } }

    // ---- coves ----

    private val coves = LinkedHashSet<TemporossCove>()

    fun coveOf(player: Player): TemporossCove? = coves.firstOrNull { player in it }

    fun coveAt(tile: Tile): TemporossCove? = coves.firstOrNull { it.contains(tile) }

    /** Nobody fights anybody in the cove or on the waiting ship. */
    fun isSafeTile(tile: Tile): Boolean = (coves.isNotEmpty() && coveAt(tile) != null) || tile in TemporossLobby.BOAT

    fun sail(world: World, crew: List<Player>): Boolean {
        val cove = TemporossCove.open(world, crew.size) ?: return false
        coves += cove
        crew.forEachIndexed { index, player -> cove.arrive(player, index) }
        cove.fight.begin()
        return true
    }

    fun tick(world: World) {
        TemporossLobby.tick(world)
        for (cove in coves.toList()) {
            runCatching { cove.tick() }.onFailure {
                gg.rsmod.game.model.Trace.crash("tempoross tick", it)
                cove.close()
            }
            if (cove.closed) coves -= cove
        }
    }

    /** Anything he does at a station lets go of the rope first. */
    fun untether(player: Player) { coveOf(player)?.let { cove -> cove.sailors[player]?.let { cove.fight.stations.untether(it) } } }

    fun login(player: Player) {
        if (player.attr[INSIDE] != true && player.tile !in TemporossLobby.BOAT) return
        player.attr.remove(INSIDE)
        dropCoveItems(player)
        player.moveTo(TemporossLobby.DOCK)
    }

    fun logout(player: Player) {
        TemporossLobby.forget(player)
        coveOf(player)?.leave(player)
    }

    fun face(player: Player, tile: Tile) = player.faceTile(tile)

    fun stats(player: Player) {
        player.message("You have subdued Tempoross ${"%,d".format(kills(player))} time${if (kills(player) == 1) "" else "s"}.")
        player.attr[BEST_TIME]?.let { player.message("Fastest: <col=ef1020>${gg.rsmod.plugins.content.bosses.BossRecords.format(it)}</col>.") }
        player.attr[BEST_POINTS]?.let { player.message("Most points: <col=ef1020>${"%,d".format(it)}</col>.") }
    }

    internal fun wearsWeapon(player: Player): Boolean = player.equipment[EquipmentType.WEAPON.id] != null
}
