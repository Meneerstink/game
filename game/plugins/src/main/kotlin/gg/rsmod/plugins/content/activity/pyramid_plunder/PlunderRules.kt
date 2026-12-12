package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items

internal object PlunderRules {
    const val DURATION = 500
    const val ENTRANCE_ROTATION = 2500
    const val ROOM_REGION = 7749

    data class Room(
        val entry: Tile,
        val urnXp: Int,
        val containerXp: Int,
        val sceptreChance: Int,
        val potteryWeight: Int,
        val goldWeight: Int,
    )

    val rooms = listOf(
        Room(Tile(1927, 4477), 60, 40, 4200, 20, 0),
        Room(Tile(1977, 4471), 90, 60, 2800, 10, 5),
        Room(Tile(1954, 4477), 150, 100, 1600, 5, 10),
        Room(Tile(1927, 4453), 215, 140, 950, 0, 10),
        Room(Tile(1965, 4444), 300, 200, 800, 0, 15),
        Room(Tile(1927, 4424), 450, 300, 750, 0, 20),
        Room(Tile(1943, 4421), 675, 450, 650, 0, 25),
        Room(Tile(1974, 4420), 825, 550, 650, 0, 30),
    )
    val urnCheckXp = intArrayOf(20, 30, 50, 70, 100, 150, 225, 275)
    val outside = listOf(Tile(3288, 2801), Tile(3295, 2795), Tile(3289, 2788), Tile(3282, 2794))
    val mummyRooms = listOf(Tile(1934, 4458, 2), Tile(1968, 4428, 2), Tile(1934, 4428, 3), Tile(1968, 4458, 3))
    val safeSpearTiles = listOf(
        Tile(1927, 4471), Tile(1976, 4464), Tile(1954, 4472), Tile(1932, 4452),
        Tile(1960, 4444), Tile(1926, 4429), Tile(1944, 4426), Tile(1974, 4425),
    )
    val spearTiles = listOf(
        trapTiles(1927..1928, 4472..4473),
        trapTiles(1976..1977, 4465..4466),
        trapTiles(1954..1955, 4473..4474),
        trapTiles(1930..1931, 4452..4453),
        trapTiles(1961..1962, 4444..4445),
        trapTiles(1926..1927, 4427..4428),
        trapTiles(1944..1945, 4424..4425),
        trapTiles(1974..1975, 4423..4424),
    )
    /** The tile before the trap on the side of the room's entry, opposite [safeSpearTiles]. */
    val spearEntryTiles = safeSpearTiles.mapIndexed { room, safe ->
        val trap = spearTiles[room]
        if (trap.any { it.x == safe.x }) {
            Tile(safe.x, trap.minOf { it.z } + trap.maxOf { it.z } - safe.z)
        } else {
            Tile(trap.minOf { it.x } + trap.maxOf { it.x } - safe.x, safe.z)
        }
    }
    private val artefacts = intArrayOf(
        Items.IVORY_COMB, Items.POTTERY_SCARAB, Items.POTTERY_STATUETTE, Items.STONE_SEAL,
        Items.STONE_SCARAB, Items.STONE_STATUETTE, Items.GOLD_SEAL, Items.GOLDEN_SCARAB, Items.GOLDEN_STATUETTE,
    )

    fun thievingLevel(room: Int) = 21 + 10 * room

    private fun trapTiles(xs: IntRange, zs: IntRange) = xs.flatMap { x -> zs.map { z -> Tile(x, z) } }

    fun successThreshold(level: Int, low: Int, high: Int): Int =
        low + (high - low) * (level.coerceIn(1, 99) - 1) / 98

    fun roll(level: Int, low: Int, high: Int, random: (Int) -> Int): Boolean =
        random(256) < successThreshold(level, low, high)

    fun urnArtefact(room: Int, random: (Int) -> Int): Int {
        val roll = random(50)
        val data = rooms[room]
        val offset = when {
            roll < data.potteryWeight -> 0
            roll >= 50 - data.goldWeight -> 6
            else -> 3
        }
        return artefacts[offset + random(3)]
    }

    fun containerArtefact(room: Int, chest: Boolean, random: (Int) -> Int): Int {
        val offset = room / 2 + if (chest) 3 else 1
        val roll = random(4)
        val item = if (room % 2 == 0) (roll + 1) / 2 else 1 + roll / 2
        return artefacts[offset + item]
    }
}

internal class PlunderRun(private val deadline: Int) {
    var room = 0
        private set
    var disarmed = false
    var onSpearTile = false
    val searchedDoors = mutableSetOf<Int>()
    private val looted = mutableSetOf<Int>()
    private var active = true
    private var pending: Action? = null

    class Action(val tile: Tile, val readyAt: Int, val complete: () -> Unit)

    fun remaining(cycle: Int) = (deadline - cycle).coerceIn(0, PlunderRules.DURATION)

    fun canAct(cycle: Int) = active && remaining(cycle) > 0

    fun containsLoot(objectId: Int) = objectId !in looted

    fun claim(objectId: Int, cycle: Int): Boolean = canAct(cycle) && looted.add(objectId)

    fun begin(action: Action, cycle: Int): Boolean {
        if (!canAct(cycle) || pending != null) return false
        pending = action
        return true
    }

    fun complete(cycle: Int, tile: Tile) {
        val action = pending ?: return
        if (!canAct(cycle) || tile != action.tile) {
            pending = null
        } else if (cycle >= action.readyAt) {
            pending = null
            action.complete()
        }
    }

    fun nextRoom() {
        room++
        pending = null
        looted.clear()
        searchedDoors.clear()
        disarmed = false
        onSpearTile = false
    }

    fun close() {
        active = false
        pending = null
    }
}
