package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import java.util.concurrent.ThreadLocalRandom

// QUESTS-VOLLEDIG 11: the Baxtorian waterfall, the dungeon behind it, Glarial's tomb and Golrie's cell (2009scape waterfall quest and
// Darkan waterfallquest). Waterfall Quest itself is on nobody's list here, so everything answers as it does after that quest.
object WaterfallDungeon {
    val RIVER_BANK = Tile(2512, 3481, 0)
    val ROPE_SPOT = Tile(2512, 3476, 0)
    val ISLAND = Tile(2511, 3467, 0)
    val LEDGE = Tile(2511, 3463, 0)
    val DOWNSTREAM = Tile(2527, 3413, 0)
    val DUNGEON_ENTRY = Tile(2575, 9861, 0)
    val TOMB_ENTRY = Tile(2555, 9844, 0)
    val TOMB_SURFACE = Tile(2557, 3444, 0)

    /** The door to the chalice: the flooded hall behind it is only seen during Waterfall Quest, afterwards it leads to the dry one. */
    internal val CHALICE_DOOR = Tile(2566, 9901, 0)
    internal val DRY_HALL_DOOR = Tile(2604, 9900, 0)
    val CHALICE_CORRIDOR = Tile(2566, 9900, 0)
    val DRY_HALL = Tile(2604, 9901, 0)
    val CHALICE_ROOM = Tile(2603, 9907, 0)

    private const val SWIM_ANIM = 164
    private const val THROW_ROPE_ANIM = 774

    // ---- the river --------------------------------------------------------------------------------------------------------------

    fun boardRaft(player: Player) =
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("You board the small raft and push off downstream.")
            wait(3)
            player.message("The raft hits a small spit of land and breaks up.")
            player.moveTo(RIVER_BANK) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        }

    fun swim(player: Player) =
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("It looks like a long way, but you swim out into the water.")
            player.animate(SWIM_ANIM)
            player.graphic(Gfx.GIANT_WATER_SPLASH)
            wait(3)
            player.message("The current is too strong. You are pulled under and washed downstream.")
            player.animate(-1)
            washAway(player)
        }

    fun ropeToIsland(player: Player) {
        if (!player.inventory.contains(Items.ROPE)) return
        if (!player.tile.sameAs(ROPE_SPOT)) {
            player.message("You are too far away to do this.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.faceTile(Tile(2512, 3468))
            player.animate(THROW_ROPE_ANIM)
            wait(2)
            player.message("You throw the rope over the rock and pull yourself through the water.")
            wait(2)
            player.moveTo(ISLAND) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        }
    }

    fun climbTree(player: Player) {
        player.message("You slip from the tree and tumble down the waterfall.")
        washAway(player)
    }

    fun ropeDownTree(player: Player) {
        if (!player.inventory.contains(Items.ROPE)) return
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("You tie the rope to the tree and let yourself down on to the ledge.")
            wait(2)
            player.moveTo(LEDGE) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        }
    }

    fun enterBarrel(player: Player) =
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("You get in the barrel and start rocking.")
            wait(2)
            player.message("The barrel falls off the ledge and carries you safely downstream.")
            player.moveTo(DOWNSTREAM) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        }

    /** Darkan 20-56 of 990 lifepoints. */
    private fun washAway(player: Player) {
        player.moveTo(DOWNSTREAM) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        player.hit(ThreadLocalRandom.current().nextInt(20, 57))
        player.forceChat("Ouch!")
    }

    // ---- the dungeon ------------------------------------------------------------------------------------------------------------

    fun enter(player: Player) = player.moveTo(DUNGEON_ENTRY) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot

    fun leave(player: Player) = player.moveTo(LEDGE)

    fun searchCrate(player: Player, key: Int, found: String) {
        if (player.inventory.contains(key)) {
            player.message("You search the crate but find nothing.")
            return
        }
        player.message(found)
        FoundationRewards.grant(player, key, 1)
    }

    suspend fun QueueTask.openDoor(door: GameObject) {
        val atChaliceDoor = door.tile.sameAs(CHALICE_DOOR)
        val inDryHall = door.tile.sameAs(DRY_HALL_DOOR)
        if (!inDryHall && !player.inventory.contains(Items.A_KEY)) {
            player.message("The door is locked.")
            return
        }
        when {
            atChaliceDoor && player.tile.z <= CHALICE_DOOR.z -> {
                player.message("You unlock the door and go inside.")
                player.moveTo(DRY_HALL) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
            }
            inDryHall -> player.moveTo(CHALICE_CORRIDOR)
            else -> if (DoorCrossing.enter(this, player, door)) player.message("You unlock the door and go through.")
        }
    }

    // ---- Glarial's tomb ---------------------------------------------------------------------------------------------------------

    /** Weapons, armour, ammunition and runes stay outside; clothes, jewellery, food and potions do not matter. */
    fun carriesWar(player: Player): Boolean =
        player.hasEntranaRestrictedEquipment() ||
            player.inventory.sequence().any { it.getName(player.world.definitions).endsWith(" rune", ignoreCase = true) }

    fun openTomb(player: Player) {
        if (!player.inventory.contains(Items.GLARIALS_PEBBLE)) return
        if (carriesWar(player)) {
            player.message("You place the pebble in the gravestone's small indent. Nothing happens.")
            player.message("Glarial was a pacifist: leave your weapons, armour, ammunition and runes behind.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.message("You place the pebble in the gravestone's small indent. It fits perfectly.")
            wait(2)
            player.message("The gravestone slides back and you climb down the ladder.")
            player.moveTo(TOMB_ENTRY) // NOT-QUEST-TRAVEL: the river and the dungeon on the spot
        }
    }

    fun readTombstone(player: Player) = player.queue { messageBox("The writing on the gravestone is elven. Below it is a small indent, the size of a pebble.") }

    // ---- Golrie -----------------------------------------------------------------------------------------------------------------

    suspend fun QueueTask.golrie() {
        chatNpc("Hello again! I am still sorting out my grandmother's old things.", npc = Npcs.GOLRIE, facialExpression = FacialExpression.HAPPY)
        if (player.inventory.contains(Items.GLARIALS_PEBBLE)) {
            chatPlayer("I'll leave you to it.")
            return
        }
        chatPlayer("Among those things, is there a pebble with elven writing on it?")
        chatNpc("This little stone? It is no use to me. Take it, and mind the hobgoblins on your way out.", npc = Npcs.GOLRIE, facialExpression = FacialExpression.CALM_TALK)
        if (player.inventory.freeSlotCount == 0) {
            player.message("You don't have enough inventory space.")
            return
        }
        player.inventory.add(Items.GLARIALS_PEBBLE)
        player.message("Golrie gives you Glarial's pebble.")
    }

    /** Locked from the outside only: nobody gets shut in with Golrie. */
    suspend fun QueueTask.golrieGate(gate: GameObject) {
        if (player.tile.z <= gate.tile.z && !player.inventory.contains(Items.A_KEY_298)) {
            player.message("The gate is locked.")
            return
        }
        if (DoorCrossing.enter(this, player, gate)) player.message("You open the gate and walk through.")
    }
}
