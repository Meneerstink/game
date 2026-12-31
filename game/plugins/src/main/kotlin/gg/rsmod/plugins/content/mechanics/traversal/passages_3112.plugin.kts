package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.skills.agility.darkanForceMoveFor
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut

/*
 * SNELPLAN-3112 R3: passages whose option did nothing. Those with a fixed landing are rows of data/cfg/object-teleports/batch-31.json, the
 * forms a quest has to open are in PassageForms.kt; what needs more than a landing is here.
 */

on_login { PassageForms.refresh(player) }

PassageForms.FROM_THE_ROCK.forEach { (id, tiles) -> world.plugins.setObjApproachDistance(id, tiles) }

// The floor under the rocks of Meiyerditch, for a player who has not started the quest: kicked in once and for good (varbit 2589).
shortcut(18033, "kick-down") { PassageForms.open(player, 2589) }

// A sand pile of Enakhra's Temple: climbing out opens the secret entrance above it for good.
shortcut(10950, "climb") {
    val sand = player.getInteractingGameObj()
    PassageForms.ENAKHRA.entries.firstOrNull { it.key.x == sand.tile.x && it.key.z == sand.tile.z }?.let { PassageForms.open(player, it.value) }
    ObjectTeleports.fallback(player)
}

// The pits under Sophanem: a leap from bank to bank, as recorded from OSRS players (mejrs transports_osrs.json 6632: 3291,9193 to 3291,9197
// and back). Darkan's leap over the stone of the Lumbridge swamp (animations 1995 and 1603). The chance to fall in is not on the Wiki.
shortcut(6632, "jump-across") {
    obstacle { pit ->
        val landing = PassageForms.pitLanding(player.tile, pit.tile)
        darkanForceMoveFor(player, landing, startCycles = 0, speedCycles = 120, anim = 1995, resumeTicks = 1)
        player.animate(1603)
        wait(3)
    }
}

// The city gate of Sophanem (2009scape SophanemPlugin 28514: handleDoor).
for (option in listOf("open", "use-quickly")) {
    shortcut(28514, option) {
        val gate = player.getInteractingGameObj()
        player.queue {
            player.lock = LockState.FULL
            try {
                player.playSound(Sfx.DOOR_OPEN)
                DoorCrossing.cross(this, player, gate)
            } finally {
                player.lock = LockState.NONE
            }
        }
    }
}

// The sewer gate of East Ardougne: 'Pick-lock' is in the table (31 Thieving); from the inside it just opens (Shortest Path 11722).
for (id in 2552..2553) {
    shortcut(id, "open") {
        val gate = player.getInteractingGameObj()
        if (PassageForms.insideSewerGate(player.tile, gate.tile)) ObjectTeleports.fallback(player) else player.message("The gate is locked.")
    }
}

/*
 * The carts to Keldagrim (OSRS Wiki "Keldagrim minecarts"): 150 coins from the Dwarven Mine, 100 from the tunnel under White Wolf Mountain.
 * The lines are the conductor's (Transcript:Cart conductor). ADAPTED: he sells no tickets here, the ride is paid at the cart. The station
 * of this Keldagrim has no carts for the way back.
 */
val KELDAGRIM_STATION = Tile(2909, 10174, 0)

for ((cart, price) in listOf(7029 to 150, 7030 to 100)) {
    shortcut(cart, "ride") {
        player.queue {
            chatNpc("That'll be $price gold coins please.", npc = Npcs.CART_CONDUCTOR)
            if (options("Buy.", "Don't buy.") != 1) return@queue chatPlayer("No thanks, I changed my mind.")
            if (player.inventory.getItemCount(Items.COINS_995) < price) return@queue chatPlayer("I'm sorry, I've run out of money.")
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
                if (player.inventory.remove(Items.COINS_995, price, assureFullRemoval = true).hasSucceeded()) player.moveTo(KELDAGRIM_STATION)
            }
        }
    }
}

/*
 * The rift on the top floor of Draynor Manor to the plane of the killerwatts, open after Ernest the Chicken. The landing is that of the
 * recorded OSRS players, the warning is Professor Oddenstein's in 2009scape (KillerwattPlane.kt). The way back (11356) was already there.
 */
val KILLERWATT_PLANE = Tile(2677, 5214, 2)
val KILLERWATT_WARNED = AttributeKey<Boolean>("killerwatt_warning")

suspend fun QueueTask.oddenstein(vararg text: String) = chatNpc(*text, npc = Npcs.PROFESSOR_ODDENSTEIN)

suspend fun QueueTask.warnForKillerwatts() {
    oddenstein(
        "${player.username}, before you go through there I must warn you that there are flashing lights and strobe effects on the other side. " +
            "If you are an epilepsy sufferer you must NOT enter! Do you still want to go through?",
    )
    when (options("Yes I still want to go in.", "Yes I want to go in and don't show me this message again.", "No, I don't want to go in.")) {
        1 -> Unit
        2 -> player.attr[KILLERWATT_WARNED] = true
        else -> return oddenstein("That's a good decision, if you ask me.")
    }
    oddenstein("All right. Good luck then.")
    if (player.hasEquipped(intArrayOf(Items.INSULATED_BOOTS))) return player.moveTo(KILLERWATT_PLANE)
    oddenstein("Errr, just before you go through there...")
    chatPlayer("What's the problem?")
    oddenstein(
        "That portal opens into a plane populated with some very shocking creatures. You should wear some kind of insulated armour before going there.",
    )
    when (
        options(
            "Where can I get insulated armour from?",
            "Thanks, I think I'll stay here for a while then.",
            "Thanks for the warning, but I'm not scared of any monster.",
        )
    ) {
        1 -> {
            oddenstein(
                "Well there were some pretty tough people here last week. Said they were Slayer Masters. They were planning on making some protective " +
                    "boots. You should speak to one of them.",
            )
            if (options("Thanks, I'll do that.", "I don't want to run around after Slayer Masters, I'm going through.") != 2) {
                return oddenstein("No problem. See you later.")
            }
            oddenstein("Fair enough, just don't say I didn't warn you.")
            player.moveTo(KILLERWATT_PLANE)
        }
        3 -> {
            oddenstein("Ok. Just don't say I didn't warn you.")
            player.moveTo(KILLERWATT_PLANE)
        }
    }
}

shortcut(11354, "enter") { player.queue { enterRift() } }

suspend fun QueueTask.enterRift() {
    if (player.attr[KILLERWATT_WARNED] == true) player.moveTo(KILLERWATT_PLANE) else warnForKillerwatts()
}

// The chest of Gu'Tanoth, see [GutanothChest].
shortcut(GutanothChest.CLOSED, "open") {
    val chest = player.getInteractingGameObj()
    player.lockingQueue(lockState = LockState.FULL) {
        player.animate(536)
        player.playSound(52)
        val ready = GutanothChest.ready(world.currentCycle)
        val find = if (ready) GutanothChest.FINDS[world.random(GutanothChest.FINDS.size - 1)] else GutanothChest.FINDS.first { it.item == -1 && it.npc == -1 }
        if (ready) GutanothChest.nextFind = world.currentCycle + GutanothChest.RESET_TICKS
        world.spawnTemporaryObject(DynamicObject(GutanothChest.OPENED, chest.type, chest.rot, chest.tile), 5, DynamicObject(chest))
        wait(2)
        if (find.item == Items.EMERALD && player.inventory.contains(Items.EMERALD)) {
            player.message("You have already searched this chest.")
            return@lockingQueue
        }
        player.forceChat(find.line)
        if (find.item != -1 && !player.inventory.add(find.item).hasSucceeded()) world.spawn(GroundItem(Item(find.item), player.tile, player))
        if (find.npc != -1) {
            val npc = Npc(player, find.npc, player.tile, world)
            npc.respawnOverride = false
            if (world.spawn(npc)) npc.attack(player)
        }
    }
}
