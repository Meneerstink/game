package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * Restlijst 24-12 punt 8 (owner: 'stone chests, minecart, Boaty ...'): objects of the Kourend map import whose first option answered
 * nothing. The rules are OSRS (Wiki, 25-12-2026) and stand with the data in KourendObjects.kt. A loc is only bound when this cache
 * has it and nothing else answers the option.
 */
val FADE_IN = 115
val FADE_OUT = 170

fun free(obj: Int): Boolean = world.definitions.getNullable(ObjectDef::class.java, obj) != null && 1 !in world.plugins.boundObjectOptions(obj)

/** The fade of the travel cart and the charter ships: a WEAK task, so nothing waits on its own fade (travel_cart.plugin.kts, N49). */
fun travel(player: Player, to: Tile, arrival: String) {
    player.lockingQueue(TaskPriority.WEAK) {
        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.moveTo(to)
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(2)
        player.closeMainInterface()
        player.filterableMessage(arrival)
    }
}

// ------------------------------------------------------------------------------------------------ Lovakengj Minecart Network

fun ride(player: Player, at: Tile) {
    val here = MinecartNetwork.at(at)
    player.queue {
        val others = MinecartNetwork.STATIONS.filter { it !== here }
        val pick = options(*others.map { it.label }.toTypedArray(), title = "Where would you like to go?")
        val to = others.getOrNull(pick - 1) ?: return@queue
        if (player.inventory.getItemCount(Items.COINS_995) < MinecartNetwork.FARE) {
            messageBox("You need ${MinecartNetwork.FARE} coins to travel on the minecart.")
            return@queue
        }
        // Deadman: non-teleport transport opens the 7-second timer first; the fare is taken only when the ride starts.
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            if (player.inventory.remove(Items.COINS_995, MinecartNetwork.FARE, assureFullRemoval = true).hasSucceeded()) {
                travel(player, CityGuards.nearestWalkable(world, to.cart, radius = 2) ?: to.cart, "You travel on the minecart to ${to.label}.")
            }
        }
    }
}

MinecartNetwork.CARTS.filter { free(it) }.forEach { cart ->
    on_obj_option(obj = cart, option = 1) { ride(player, player.getInteractingGameObj().tile) }
}

// The conductor next to every cart ("Travel"): the same ride. OSRS hands out the destinations of the cart he stands at.
MinecartNetwork.CONDUCTORS.filter { if_npc_has_option(it, "travel") }.forEach { conductor ->
    on_npc_option(npc = conductor, option = "travel") {
        val npc = player.getInteractingNpc()
        ride(player, npc.spawnTile)
    }
}

// ------------------------------------------------------------------------------------------------ Boats with a ferryman

KourendFerries.FERRIES.filter { if_npc_has_option(it.npc, it.option) }.forEach { ferry ->
    on_npc_option(npc = ferry.npc, option = ferry.option) {
        if (player.inventory.getItemCount(Items.COINS_995) < ferry.fare) {
            player.message("You need ${ferry.fare} coins to travel to ${ferry.to}.")
            return@on_npc_option
        }
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            if (ferry.fare == 0 || player.inventory.remove(Items.COINS_995, ferry.fare, assureFullRemoval = true).hasSucceeded()) {
                travel(player, CityGuards.nearestWalkable(world, ferry.at, radius = 4) ?: ferry.at, "You sail to ${ferry.to}.")
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------------- Boaty on Lake Molch

if (free(Boaty.BOAT)) {
    on_obj_option(obj = Boaty.BOAT, option = 1) {
        val here = Boaty.at(player.getInteractingGameObj().tile)
        player.queue {
            val others = Boaty.DOCKS.filter { it !== here }
            val pick = options(*others.map { it.label }.toTypedArray(), title = "Where would you like to go?")
            val to = others.getOrNull(pick - 1) ?: return@queue
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
                val centre = to.boat.transform(1, 1)
                travel(player, CityGuards.nearestWalkable(world, centre, radius = 3) ?: centre, "You row to ${to.label}.")
            }
        }
    }
}

// ----------------------------------------------------------------------------------------- stone chests of the Lizardman Temple

DropTableFactory.register(StoneChest.table, StoneChest.CHEST, type = DropTableType.CHEST)

if (free(StoneChest.CHEST)) {
    on_obj_option(obj = StoneChest.CHEST, option = 1) {
        val level = player.skills.getCurrentLevel(Skills.THIEVING)
        if (level < StoneChest.LEVEL) {
            player.message("You need a Thieving level of ${StoneChest.LEVEL} to pick the lock of this chest.")
            return@on_obj_option
        }
        if (!player.inventory.hasSpace) {
            player.message("Not enough inventory space.")
            return@on_obj_option
        }
        player.lockingQueue {
            player.filterableMessage("You attempt to pick the lock of the stone chest.")
            player.animate(536)
            wait(2)
            val lockpick = player.inventory.contains(Items.LOCKPICK)
            val chance =
                interpolate(
                    if (lockpick) StoneChest.LOW_LOCKPICK else StoneChest.LOW,
                    if (lockpick) StoneChest.HIGH_LOCKPICK else StoneChest.HIGH,
                    level,
                )
            if (chance > world.random(255)) {
                val loot = DropTableFactory.createDropInventory(player, StoneChest.CHEST, DropTableType.CHEST).orEmpty()
                gg.rsmod.plugins.content.quests.tab.UnlockChests.opened(player, gg.rsmod.plugins.content.quests.tab.UnlockChests.STONE, loot)
                player.addXp(Skills.THIEVING, StoneChest.XP, checkBrawlingGloves = true)
                player.filterableMessage("You pick the lock and steal from the chest.")
            } else {
                player.filterableMessage("You fail to pick the lock.")
                if (world.random(StoneChest.EJECT - 1) == 0) {
                    player.moveTo(StoneChest.OUTSIDE)
                    player.message("You set off a trap and find yourself outside the temple.")
                }
            }
        }
    }
}
