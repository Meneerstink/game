package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs

/**
 * The bulging cocoons in the Kalphite Queen's lair (OSRS Wiki "Kalphite Queen/Strategies"): "if the Kalphite Queen is near any of the
 * bulging cocoons, there is a 1/20 chance it will hatch an aggressive Kalphite Worker each time the Queen is hit" - Mod Ash 16-07-2021:
 * "She has a 1/20 chance of trying to run that code whenever she takes a hit. Including hits of 0." The workers "only stay for a while".
 * Cocoon tiles, the tile beside each one where the worker appears, "near" (10 tiles) and the stay (100 ticks): TSPS-241
 * Encounter.KalphiteQueen.
 */
object KalphiteCocoons {
    const val CHANCE = 20
    const val NEAR = 10
    const val STAY_TICKS = 100

    /** The cocoon and where its worker comes out. */
    class Cocoon(x: Int, z: Int, dx: Int, dz: Int) {
        val tile = Tile(x, z, 0)
        val hatch = Tile(x + dx, z + dz, 0)
    }

    val COCOONS =
        listOf(
            Cocoon(3502, 9501, -2, 0), Cocoon(3502, 9504, -2, 0), Cocoon(3482, 9502, -2, 0),
            Cocoon(3486, 9498, 0, -2), Cocoon(3486, 9518, 0, -2), Cocoon(3488, 9518, 0, -2),
            Cocoon(3464, 9495, 2, 0), Cocoon(3472, 9508, 2, 0), Cocoon(3477, 9481, 0, 2),
            Cocoon(3480, 9481, 0, 2), Cocoon(3486, 9506, 0, 2), Cocoon(3490, 9502, 2, 0),
            Cocoon(3493, 9483, 0, 2),
        )

    fun near(queen: Tile): List<Cocoon> = COCOONS.filter { it.tile.height == queen.height && it.tile.getDistance(queen) <= NEAR }

    fun onQueenHit(
        player: Player,
        target: Npc,
        roll: (Int) -> Int = { target.world.random(it - 1) },
    ) {
        if (target.id != Npcs.KALPHITE_QUEEN && target.id != Npcs.KALPHITE_QUEEN_1160) return
        if (target.isDead() || roll(CHANCE) != 0) return
        val cocoons = near(target.tile)
        if (cocoons.isEmpty()) return
        val world = target.world
        val worker = Npc(Npcs.KALPHITE_WORKER, cocoons[roll(cocoons.size)].hatch, world)
        worker.respawnOverride = false
        if (!world.spawn(worker)) return
        worker.attack(player)
        world.queue {
            wait(STAY_TICKS)
            if (worker.isSpawned() && !worker.isDead()) world.remove(worker)
        }
    }
}
