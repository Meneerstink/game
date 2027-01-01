package gg.rsmod.plugins.content.bosses.sire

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
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * The Abyssal Nexus south of the Abyss: four chambers, each with its own Abyssal Sire, the Font of Consumption and the Overseer.
 * Tiles: OSRS map cache and TSPS-241 `bosses/abyssalsire` (recorded in OSRS); texts: OSRS.
 */
object AbyssalNexus {
    /** One chamber. All tiles are the south-west chamber's, shifted. */
    class Lair(val name: String, private val dx: Int, private val dz: Int) {
        private fun at(x: Int, z: Int) = Tile(x + dx, z + dz)
        val sire = at(2967, 4791)
        val lungs = listOf(at(2957, 4770), at(2954, 4780), at(2985, 4769), at(2982, 4779))
        /** Tile and resting form of the six tentacles. */
        val tentacles = listOf(
            at(2958, 4762) to AbyssalSireFight.NPC_TENTACLE_NORTH, at(2975, 4762) to AbyssalSireFight.NPC_TENTACLE_NORTH,
            at(2960, 4771) to AbyssalSireFight.NPC_TENTACLE_UP, at(2972, 4771) to AbyssalSireFight.NPC_TENTACLE_UP,
            at(2957, 4780) to AbyssalSireFight.NPC_TENTACLE_SOUTH, at(2974, 4780) to AbyssalSireFight.NPC_TENTACLE_SOUTH)
        /** Where it stands in its second and third stage, and where it pulls the player for the explosion. */
        val wanderTile = sire.transform(0, -10)
        val panicTile = sire.transform(0, -18)
        val blastTile = sire.transform(2, -19)
        fun contains(tile: Tile) = tile.height == 0 && tile.x in 2946 + dx..2994 + dx && tile.z in 4755 + dz..4800 + dz
    }

    val LAIRS = listOf(Lair("south-west", 0, 0), Lair("north-west", 10, 64), Lair("north-east", 135, 64), Lair("south-east", 140, 0))

    const val KEY = "abyssal sire"
    const val SLAYER_LEVEL = 85
    const val NO_TASK = "The Sire takes no interest in you."
    const val TAKEN = "Someone else is fighting that."

    /** The passage in the south of the Abyss and the one at the Nexus' north end (OSRS: 3039,4804 and 3039,4801). */
    const val LOC_PASSAGE = 27054
    val PASSAGE_ABYSS = Tile(3039, 4804)
    val PASSAGE_NEXUS = Tile(3039, 4799)
    private val ARRIVE_NEXUS = Tile(3039, 4797)
    private val ARRIVE_ABYSS = Tile(3039, 4806)

    const val LOC_FONT = 27029
    const val LOC_OVERSEER = 27044
    val OVERSEER_TILE = Tile(3037, 4780)
    const val ITEM_UNSIRED = 13273
    val ITEMS_BLUDGEON = listOf(13274, 13275, 13276)
    const val ITEM_JAR = 13277
    const val ITEM_ORPHAN = 23940 // local id (data/cfg/pets/pets.tsv)
    private const val SPOT_FONT = 1276

    private val rooms = HashMap<Lair, BossRoom>()

    fun open() {
        for (lair in LAIRS) {
            val arena = BossArena(KEY, lair.sire.x / 8 * 8, lair.sire.z / 8 * 8, 1, 1, exit = ARRIVE_ABYSS)
            val resting = listOf(AbyssalSireFight.NPC_SLEEPING to lair.sire) + lair.lungs.map { AbyssalSireFight.NPC_LUNG to it } + lair.tentacles.map { it.second to it.first }
            val room = BossRoom(arena, lair::contains, resting) { player, room -> AbyssalSireFight(player, room, lair) }
            rooms[lair] = room
            BossFights.rooms += room
        }
    }

    /**
     * The four Eyes in the middle of the Nexus, each beside the way into one chamber: OSRS npc id, tile, index in [LAIRS]
     * (ids and tiles: TSPS-241 npc-spawns.json, recorded in OSRS). "Peek" tells how many adventurers are in that chamber.
     */
    val EYES = listOf(
        Triple(6479, Tile(3024, 4770), 0), Triple(6480, Tile(3027, 4786), 1),
        Triple(6480, Tile(3051, 4790), 2), Triple(6479, Tile(3051, 4771), 3))

    fun peekText(inside: Int) = when (inside) {
        0 -> "You peek through the eye and see no adventurers inside the chamber."
        1 -> "You peek through the eye and see 1 adventurer inside the chamber."
        else -> "You peek through the eye and see $inside adventurers inside the chamber."
    }

    /** Peek through the Eye standing at [eye]: the chamber it belongs to is the one of the nearest entry in [EYES]. */
    fun peek(player: Player, eye: Tile) {
        val lair = LAIRS[EYES.minByOrNull { (_, tile, _) -> Math.abs(tile.x - eye.x) + Math.abs(tile.z - eye.z) }!!.third]
        player.message(peekText(rooms[lair]?.players(player.world)?.size ?: 0))
    }

    /** The task the Sire can be fought on. A Wilderness task is only for the Wilderness. */
    fun onTask(player: Player): Boolean = gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0 && player.attr[Krystilia.TASK] != true &&
        player.getSlayerAssignment().let { it == SlayerAssignment.ABYSSAL_DEMON || it == SlayerAssignment.ABYSSAL_SIRE }

    fun pass(player: Player, toNexus: Boolean) {
        if (toNexus && !AbyssalSireFight.ready()) {
            println("PROBLEM BOSS $KEY: the import is not complete, the Nexus stays closed")
            player.message("The passage is blocked at the moment.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            wait(1)
            player.moveTo(if (toNexus) ARRIVE_NEXUS else ARRIVE_ABYSS)
        }
    }

    // ------------------------------------------------------------------ the Font of Consumption and the Overseer

    /** OSRS Wiki "Unsired": 128 slots. A bludgeon piece is one the player does not have yet, until all three are there. */
    fun fontReward(player: Player, roll: Int): Int? {
        val pieces = ITEMS_BLUDGEON.mapNotNull(BossIds::item)
        return when {
            roll < 62 -> pieces.filter { !player.inventory.contains(it) && !player.bank.contains(it) }.ifEmpty { pieces }.randomOrNull()
            roll < 88 -> Items.ABYSSAL_DAGGER
            roll < 100 -> Items.ABYSSAL_WHIP
            roll < 113 -> BossIds.item(ITEM_JAR)
            roll < 123 -> Items.ABYSSAL_HEAD
            else -> ITEM_ORPHAN
        }
    }

    fun consume(player: Player) {
        val unsired = BossIds.item(ITEM_UNSIRED) ?: return
        if (!player.inventory.contains(unsired)) return
        player.lockingQueue(lockState = LockState.FULL) {
            if (!player.inventory.contains(unsired)) return@lockingQueue
            player.animate(827)
            player.message("You place the Unsired into the Font of Consumption...")
            wait(2)
            BossIds.spot(SPOT_FONT)?.let { player.graphic(it) }
            player.playSound(2496)
            wait(2)
            val reward = fontReward(player, player.world.random(127)) ?: return@lockingQueue
            // Audit 30-12: the Unsired goes in the tick the reward comes; taken four ticks earlier, a logout in between cost it.
            if (!player.inventory.remove(item = unsired, amount = 1).hasSucceeded()) return@lockingQueue
            player.inventory.add(item = reward, amount = 1)
            player.message("The Font consumes the Unsired and returns you a reward.")
        }
    }

    /** The Overseer makes the bludgeon out of its three pieces. */
    fun overseer(player: Player) {
        val pieces = ITEMS_BLUDGEON.mapNotNull(BossIds::item)
        if (pieces.size < 3 || pieces.any { !player.inventory.contains(it) }) {
            player.message("The Overseer wants the three pieces of the bludgeon: a spine, a claw and an axon.")
            return
        }
        pieces.forEach { player.inventory.remove(item = it, amount = 1) }
        player.inventory.add(item = OsrsMeleeWeapons.ABYSSAL_BLUDGEON, amount = 1)
        player.message("The Overseer presents you with an abyssal bludgeon.")
    }
}
