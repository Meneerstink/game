package gg.rsmod.plugins.content.areas.mosleharmless

import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * NPC-OPTIES-TELLING/05 (23-12): two cache options that did nothing.
 *
 * Bill Teach 3157 "Travel" (on The Adventurous at Port Phasmatys and at Mos Le'Harmless): the ship between the two docks. Donor =
 * Void-634 content/area/morytania/port_phasmatys/BillTeach.kt (sail(): fade, `if (tile.y > 3200) Tile(3682, 2948, 1) else
 * Tile(3714, 3499, 1)`, fade back). 3682,2948,1 is Bill Teach's own post here, so the Mos Le'Harmless side lands on the deck tile
 * of the gangplank (mos_le_harmless.plugin.kts ADVENTUROUS_DECK, MapProbe 03-10).
 *
 * Brother Tranquility "Transport" (5667 on Mos Le'Harmless, 5668 on Harmony Island): Mos Le'Harmless <-> Harmony Island. Donor =
 * Zenyte (Near Reality) plugins/renewednpc/BrotherTranquility.java: `bind("Transport", ... FadeScreen ... new Location(3797, 2869, 0))`
 * = the Harmony shore; the way back lands beside his post on Mos Le'Harmless (OSRS Wiki "Brother Tranquility": "He can teleport
 * players between Mos Le'Harmless and Harmony Island").
 *
 * OSRS asks for Cabin Fever / The Great Brain Robbery; neither quest exists here and Mos Le'Harmless is already open to everyone
 * (charter ships, fairy ring), so there is no gate. Deadman: a transport, so the 7-second timer runs first (as the carts and boats).
 */
val TEACH_PORT_PHASMATYS = Tile(3714, 3499, 1)
val TEACH_MOS_LE_HARMLESS = Tile(3684, 2950, 1)
val TRANQUILITY_HARMONY = Tile(3797, 2869, 0)
val TRANQUILITY_MOS_LE_HARMLESS = Tile(3680, 2963, 0)

val BILL_TEACH_SHIP = 3157
val TRANQUILITY_MOS = 5667
val TRANQUILITY_ISLAND = 5668

val TRAVEL_FADE_IN = 115
val TRAVEL_FADE_OUT = 170

/** A WEAK task, never a STANDARD one: a STANDARD task is paused by its own full-screen fade (N49, travel_cart.plugin.kts). */
fun transport(player: Player, to: Tile, arrival: String) {
    DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
        player.lockingQueue(TaskPriority.WEAK) {
            player.openInterface(TRAVEL_FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            player.moveTo(to)
            player.openInterface(TRAVEL_FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(2)
            player.closeMainInterface()
            player.filterableMessage(arrival)
        }
    }
}

/**
 * 3157 is a multi-npc without options of its own: varp 655 (Cabin Fever) picks what the player sees - below 140 nobody stands on the
 * ship, 140 = Bill Teach 3160 (Talk-to, -, Travel), above = 3156 (Talk-to only). The quest does not exist here, so everyone gets
 * 140, and Travel is bound on the slot of 3160 (a name lookup on 3157 itself finds no options and stops the boot).
 */
val CABIN_FEVER_VARP = 655
val CABIN_FEVER_DONE = 140
val BILL_TEACH_TRAVEL_SLOT = 3

on_login { player.setVarp(CABIN_FEVER_VARP, CABIN_FEVER_DONE) }

on_npc_option(npc = BILL_TEACH_SHIP, option = BILL_TEACH_TRAVEL_SLOT) {
    if (player.tile.z > 3200) transport(player, TEACH_MOS_LE_HARMLESS, "The ship arrives at Mos Le'Harmless.")
    else transport(player, TEACH_PORT_PHASMATYS, "The ship arrives at Port Phasmatys.")
}

on_npc_option(npc = TRANQUILITY_MOS, option = "transport") {
    transport(player, TRANQUILITY_HARMONY, "Brother Tranquility takes you to Harmony Island.")
}

on_npc_option(npc = TRANQUILITY_ISLAND, option = "transport") {
    transport(player, TRANQUILITY_MOS_LE_HARMLESS, "Brother Tranquility takes you back to Mos Le'Harmless.")
}
