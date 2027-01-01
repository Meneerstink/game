package gg.rsmod.plugins.content.bosses.cerberus

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRoom
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import java.util.ArrayDeque

/**
 * Cerberus' Lair under Taverley Dungeon: the Key Master's hall and three caves, each with its own Cerberus. Tiles: OSRS map cache and
 * TSPS-241 `Lair.Cerberus.js` (recorded in OSRS); text: OSRS transcripts.
 */
object CerberusLair {
    /** One cave: its winch in the hall, the tile you come back to, where you arrive, her south-west tile and the way the hall lies. */
    class Cave(val name: String, val winch: Tile, val outside: Tile, val entry: Tile, val home: Tile) {
        val flames = (-1..1).map { entry.transform(it, 16) }
        fun contains(tile: Tile) = tile.height == 0 && tile.x in entry.x - 16..entry.x + 16 && tile.z in entry.z - 1..entry.z + 44
        fun pastFlames(tile: Tile) = contains(tile) && tile.z > entry.z + 16
    }

    val WEST = Cave("western", winch = Tile(1291, 1254), outside = Tile(1292, 1253), entry = Tile(1240, 1226), home = Tile(1238, 1250))
    val NORTH = Cave("northern", winch = Tile(1307, 1269), outside = Tile(1309, 1269), entry = Tile(1304, 1290), home = Tile(1302, 1314))
    val EAST = Cave("eastern", winch = Tile(1328, 1254), outside = Tile(1328, 1253), entry = Tile(1368, 1226), home = Tile(1366, 1250))
    /** In the order the Key Master names them. */
    val CAVES = listOf(NORTH, WEST, EAST)

    const val NPC_KEY_MASTER = 12599
    val KEY_MASTER_TILE = Tile(1310, 1251)

    /** Key master teleport (OSRS Wiki: right beside the Key Master). */
    const val ITEM_TELEPORT = 13249
    val TELEPORT_TILE = Tile(1310, 1250)
    const val LOC_WINCH = 23104
    const val LOC_PORTCULLIS = 21772
    /** The caves in the hall, and the ones in Taverley Dungeon with their tiles in the wall there. */
    val LOCS_HALL = listOf(26564, 26565, 26566)
    val LOCS_TAVERLEY = mapOf(26567 to Tile(2874, 9846), 26569 to Tile(2874, 9847), 26568 to Tile(2874, 9848))
    private val HALL = Tile(1310, 1237)
    val TAVERLEY = Tile(2873, 9847)

    const val SLAYER_LEVEL = 91
    const val NO_TASK = "You need a hellhound or Cerberus Slayer task to fight Cerberus."
    const val FLAME_DAMAGE = 5
    private const val ANIM_CRAWL = 844

    private val rooms = HashMap<Cave, BossRoom>()

    fun open() {
        for (cave in CAVES) {
            val arena = BossArena("cerberus", cave.entry.x / 8 * 8, cave.entry.z / 8 * 8, 1, 1, exit = cave.outside)
            val room = BossRoom(arena, cave::contains, listOf(CerberusFight.NPC_SITTING to cave.home), settle = CerberusFight.ANIM_SIT,
                // OSRS: she sits until someone walks past the line of the fire wall; the passage before it is safe.
                starts = cave::pastFlames) { player, room ->
                CerberusFight(player, room, cave)
            }
            rooms[cave] = room
            BossFights.rooms += room
        }
    }

    /** The task she can be fought on. A Wilderness task is only for the Wilderness. */
    fun onTask(player: Player): Boolean = gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0 && player.attr[Krystilia.TASK] != true &&
        player.getSlayerAssignment().let { it == SlayerAssignment.HELLHOUNDS || it == SlayerAssignment.CERBERUS }

    private fun inside(player: Player, cave: Cave) = rooms[cave]?.players(player.world)?.size ?: 0
    fun caveOf(tile: Tile) = CAVES.firstOrNull { it.contains(tile) }

    // ------------------------------------------------------------------ ways in and out

    private fun ready(player: Player): Boolean = CerberusFight.ready().also {
        if (!it) {
            println("PROBLEM BOSS cerberus: the import is not complete, the lair stays closed")
            player.message("The cave is blocked at the moment.")
        }
    }

    fun crawl(player: Player, toHall: Boolean) {
        if (toHall && !ready(player)) return
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(ANIM_CRAWL)
            wait(1)
            player.moveTo(if (toHall) HALL else TAVERLEY)
            player.animate(-1)
        }
    }

    fun turnWinch(player: Player, at: Tile) {
        val cave = CAVES.firstOrNull { it.winch.sameAs(at) } ?: return
        if (!onTask(player)) {
            player.message(NO_TASK)
            return
        }
        if (ready(player)) player.moveTo(cave.entry)
    }

    fun peek(player: Player, at: Tile) {
        val cave = CAVES.firstOrNull { it.winch.sameAs(at) } ?: return
        player.message(CerberusRules.peek(inside(player, cave)))
    }

    fun leave(player: Player) { caveOf(player.tile)?.let { player.moveTo(it.outside) } }

    /** Through the fire to the other side in one stride, for 5 damage each way. */
    fun pass(player: Player, flame: Tile) {
        if (player.tile.x != flame.x || kotlin.math.abs(player.tile.z - flame.z) != 1) return
        val step = flame.z - player.tile.z
        val far = flame.transform(0, step)
        player.lockingQueue(lockState = LockState.FULL) {
            player.faceTile(far)
            wait(1)
            player.walkPath(ArrayDeque(listOf(Tile(flame), far)), MovementQueue.StepType.FORCED_RUN, detectCollision = false)
            wait(1)
            player.hit(FLAME_DAMAGE)
        }
    }

    // ------------------------------------------------------------------ the Key Master

    suspend fun listen(it: QueueTask) {
        val player = it.player
        it.chatPlayer("Can you hear many other people around here?")
        it.chatNpc(CAVES.joinToString("<br>") { cave -> CerberusRules.heard(cave.name, inside(player, cave)) }, npc = BossIds.npc(NPC_KEY_MASTER)!!)
    }

    suspend fun talk(it: QueueTask) {
        val npc = BossIds.npc(NPC_KEY_MASTER)!!
        val player = it.player
        suspend fun master(vararg lines: String) = lines.forEach { line -> it.chatNpc(line, npc = npc) }
        suspend fun me(line: String) = it.chatPlayer(line)
        master("Who goes there? This is no place for a human. You need to leave.")
        me("You're starting to scare me man...")
        master("I am no man! They changed me and cursed me to remain here...")
        while (true) {
            when (it.options("What do you mean they changed you?", "What was the curse?", "Goodbye.")) {
                1 -> {
                    me("What do you mean they changed you?")
                    master("I was once a free man, powerful and wealthy. I owned several apothecaries across Kourend and sold the tastiest potions in the land.")
                    me("What happened?")
                    master("One of my greatest inventions, it was going so well. I spent days finding the right herbs, I travelled across all of Kourend to find the most exotic weeds. Once I had gathered them all, I put them in a potion and mixed in",
                        "the final ingredient.")
                    me("Kourend? Interesting...")
                    master("Yes, yes... The potion tasted delicious but it was missing a tiny something so I added Magic roots to the potion. It started to pulsate and glow! I took a sip and I felt like a million gold! A few seconds later my eye sight",
                        "began to blur, my brain was throbbing. I fell and hit my head on my worktop, then it all went black.")
                    me("Ouch! But, you still haven't said who changed you?")
                    master("Will you let me finish?",
                        "I woke up screaming in pain. Blue foam streaming out of my mouth, my eye sight worse than before, the only things I could make out were 3 tall figures with green banners - they were of the Arceuus Elders. They",
                        "muttered to each other in Archaic Language after trying to get up several times. I lost hope and stared at the sky. I had given up when the tallest of the figures bent over and brought his face right to mine and spoke",
                        "very softly 'We can save you, but it will come at a cost'.")
                    me("So they saved you?")
                    master("Yes of course they saved me but look at the cost! I have horns coming out of my head and I'm still blind and stuck here... forever alone.")
                }
                2 -> {
                    me("What was the curse?")
                    master("I have been charged to stay here to prevent the Monstrosity from escaping. Those gates and the winches that operate them are the only thing that stops it breaking free.")
                    me("What monstrosity? What's behind those gates?")
                    master("You really do not want to know. Leave this place human.")
                    me("Hey now, I'm no wimp. What's to stop me from just turning the winch to open the gate and going in?")
                    master("Me. And of course your quick demise at the mercy of Cerberus, guardian of the river of souls.")
                    me("But I can do it!")
                    master("You are obviously passionate at trying. But only those with great skill at slaying these types of beast may enter.")
                    if (onTask(player)) {
                        me("I have been charged by the slayer masters to eliminate this type of threat.")
                        master("Then you may pass... may your soul not end up consumed and forever condemned to the-")
                    }
                    master("THE VOICES! AAAHHHHH! Leave this place human!")
                }
                3 -> { me("Goodbye."); return }
                else -> return
            }
        }
    }
}
