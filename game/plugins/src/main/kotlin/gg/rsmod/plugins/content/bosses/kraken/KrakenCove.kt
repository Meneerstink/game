package gg.rsmod.plugins.content.bosses.kraken

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRoom
import gg.rsmod.plugins.content.bosses.cerberus.CerberusRules
import gg.rsmod.plugins.content.bosses.kraken.KrakenFight.Spot
import gg.rsmod.plugins.content.bosses.kraken.KrakenRules.Kind
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * Kraken Cove, south of the Piscatoris Fishing Colony: the cave with the cave krakens and waterfiends, the Kraken's pool behind the crevice
 * and its private copy. Tiles: OSRS map cache and TSPS-241 (recorded in OSRS); text: OSRS transcripts and the Wiki.
 */
object KrakenCove {
    const val REGION = 9116
    const val LOC_CAVE_IN = 30177
    const val LOC_CAVE_OUT = 30178
    const val LOC_CREVICE_IN = 537
    const val LOC_CREVICE_OUT = 538
    const val PRIVATE_FEE = 25_000
    private const val ANIM_CRAWL = 2796
    private const val SOUND_CRAWL = 2495

    private val SURFACE = Tile(2278, 3610)
    /** South-west tile of the 3x2 cave entrance on the surface. */
    val MOUTH = Tile(2277, 3611)
    private val CAVE = Tile(2276, 9988)
    private val POOL = Tile(2280, 10022)
    val OUTSIDE_POOL = Tile(2280, 10016)

    const val LEAVE_KRAKEN = "Oi, I'm Lieve McCracken and I say leave m' Kraken alone!"
    const val LEAVE_WATERFIEND = "Oi, I'm Lieve, and I say leave it!"
    const val STICK_TO_TASK = "Lieve McCracken wants you to stick to your Slayer assignments."

    private val ARENA = BossArena("kraken", 2264, 10016, 4, 4, exit = OUTSIDE_POOL)
    private val CAVE_ARENA = BossArena("cave kraken", 2240, 9984, 1, 1, exit = CAVE)

    val KRAKEN_POOLS = listOf(Spot(Kind.KRAKEN, 2278, 10034), Spot(Kind.TENTACLE, 2275, 10034), Spot(Kind.TENTACLE, 2275, 10038),
        Spot(Kind.TENTACLE, 2284, 10038), Spot(Kind.TENTACLE, 2284, 10034))
    val CAVE_POOLS = listOf(2245 to 10026, 2246 to 10013, 2246 to 10019, 2254 to 10035, 2255 to 10024, 2255 to 10029, 2257 to 10039, 2259 to 9996,
        2259 to 10021, 2261 to 10016, 2264 to 10003, 2266 to 10011, 2267 to 9993, 2267 to 9996, 2270 to 9989, 2274 to 10009, 2280 to 10010,
        2285 to 10005, 2291 to 10016, 2292 to 9991, 2296 to 9992, 2296 to 10002, 2297 to 9998, 2298 to 10010, 2298 to 10017)
        .map { (x, z) -> Spot(Kind.CAVE_KRAKEN, x, z) }
    val WATERFIENDS = listOf(2248 to 9994, 2248 to 9997, 2250 to 9991, 2250 to 9995, 2252 to 9993, 2255 to 9989, 2258 to 9988, 2259 to 9991,
        2261 to 9987, 2264 to 9988, 2280 to 9989, 2281 to 9987, 2285 to 9988, 2287 to 9987, 2287 to 9989)

    fun atPool(tile: Tile) = tile.height == 0 && tile.x in 2264..2295 && tile.z in 10020..10047
    fun inCave(tile: Tile) = tile.height == 0 && tile.regionId == REGION && !atPool(tile)

    private lateinit var pool: BossRoom

    fun open() {
        pool = room(ARENA, ::atPool, KRAKEN_POOLS)
        room(CAVE_ARENA, ::inCave, CAVE_POOLS)
    }

    private fun room(arena: BossArena, bounds: (Tile) -> Boolean, spots: List<Spot>) =
        BossRoom(arena, bounds, spots.map { it.kind.whirlpool to Tile(it.x, it.z) }) { player, room -> KrakenFight(player, arena, null, room, spots) }
            .also { BossFights.rooms += it }

    /** Lieve only lets her krakens be fought on a task for them; a Wilderness task is only for the Wilderness. */
    fun onTask(player: Player): Boolean = hasTask(player, SlayerAssignment.CAVE_KRAKEN, SlayerAssignment.KRAKEN)
    fun onWaterfiendTask(player: Player): Boolean = hasTask(player, SlayerAssignment.WATERFIENDS)
    private fun hasTask(player: Player, vararg any: SlayerAssignment) = gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0 &&
        player.attr[Krystilia.TASK] != true && player.getSlayerAssignment() in any

    fun refuse(player: Player, words: String) {
        player.message(STICK_TO_TASK)
        BossIds.npc(LieveMcCracken.NPC)?.let { lieve -> player.queue { chatNpc(words, npc = lieve) } }
    }

    // ------------------------------------------------------------------ ways in and out

    private fun ready(player: Player): Boolean = KrakenFight.ready().also {
        if (!it) {
            println("PROBLEM BOSS kraken: the import is not complete, the cove stays closed")
            player.message("The cave is blocked at the moment.")
        }
    }

    fun crawl(player: Player, inside: Boolean) {
        if (inside && !ready(player)) return
        player.lockingQueue(lockState = LockState.FULL) {
            if (!inside) wait(1)
            player.animate(ANIM_CRAWL)
            player.playSound(SOUND_CRAWL)
            wait(1)
            player.moveTo(if (inside) CAVE else SURFACE)
            player.animate(-1)
        }
    }

    fun enter(player: Player) { if (ready(player)) player.moveTo(POOL) }

    fun leave(player: Player) { if (BossFights.of(player) != null) BossFights.leave(player) else player.moveTo(OUTSIDE_POOL) }

    fun peek(player: Player) = player.message(CerberusRules.peek(if (::pool.isInitialized) pool.players(player.world).size else 0))

    /** A pool of your own. The coins come from the inventory, or else from the bank. */
    fun enterPrivate(player: Player) {
        if (!ready(player)) return
        player.queue {
            if (options("Yes, pay 25,000 x Coins.", "No, don't pay.", title = "Pay 25,000 x Coins?") != 1) return@queue
            // Like every other way out of reach of other players.
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { startPrivate(player) }
        }
    }

    private fun startPrivate(player: Player) {
        val from = listOf(player.inventory to "inventory", player.bank to "bank").firstOrNull { (from, _) -> from.getItemCount(Items.COINS_995) >= PRIVATE_FEE }
        if (from == null) {
            player.message("You don't have enough coins with you or in your bank to pay the fee.")
            return
        }
        if (BossFights.start(player, ARENA, POOL.x, POOL.z) { who, map -> KrakenFight(who, ARENA, map, null, KRAKEN_POOLS) } == null) {
            player.message("The private room could not be opened.")
            return
        }
        from.first.remove(Items.COINS_995, PRIVATE_FEE, assureFullRemoval = true)
        player.message("Payment has been taken from your ${from.second}: 25,000 x Coins")
        player.queue {
            wait(2)
            messageBox("<col=7f0000>Any items you leave in here will be lost.</col>")
        }
    }
}
