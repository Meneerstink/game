package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.items.combine.AttachConfirm
import gg.rsmod.plugins.content.items.combine.ItemAttachSounds
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes

/*
 * What the drops of Karuulm and the Forthos Dungeon are made into: OSRS Wiki 23-12-2026. The bonecrusher necklace (hydra tail) waits
 * for its dragonbone necklace, a drop of Vorkath.
 */

val HOLY_SANDALS = 25264
val ZAMORAKIAN_HASTA = 26059

fun make(player: Player, parts: IntArray, product: Int, sound: Boolean = true): Boolean {
    if (parts.any { !player.inventory.contains(it) }) return false
    parts.forEach { player.inventory.remove(it, 1) }
    if (!player.grantOrRefund(Item(product), parts.map { Item(it) })) return false
    if (sound) ItemAttachSounds.attached(player, *parts)
    return true
}

// Boots of Brimstone cannot be taken apart, Devout boots can.
on_item_on_item(KourendItems.DRAKES_CLAW, OsrsBootsCapes.BOOTS_OF_STONE) {
    if (make(player, intArrayOf(KourendItems.DRAKES_CLAW, OsrsBootsCapes.BOOTS_OF_STONE), OsrsBootsCapes.BOOTS_OF_BRIMSTONE)) {
        player.filterableMessage("You combine the drake's claw with the boots of stone to make a pair of boots of brimstone.")
    }
}
// Guardian boots: the core of the Grotesque Guardians on Bandos boots, for good (OSRS Wiki 'Guardian boots', with its message).
BossIds.item(21730)?.let { core ->
    AttachConfirm.route(core, Items.BANDOS_BOOTS, OsrsBootsCapes.GUARDIAN_BOOTS)
    on_item_on_item(core, Items.BANDOS_BOOTS) {
        if (make(player, intArrayOf(core, Items.BANDOS_BOOTS), OsrsBootsCapes.GUARDIAN_BOOTS)) {
            player.message(
                "The second you hold your tourmaline core by the Bandos boots, the core is absorbed rapidly. Perhaps there is some " +
                    "link between the metal in Bandos and tourmaline...",
            )
        }
    }
}
AttachConfirm.route(KourendItems.DRAKES_TOOTH, HOLY_SANDALS, OsrsBootsCapes.DEVOUT_BOOTS)
on_item_on_item(KourendItems.DRAKES_TOOTH, HOLY_SANDALS) {
    if (make(player, intArrayOf(KourendItems.DRAKES_TOOTH, HOLY_SANDALS), OsrsBootsCapes.DEVOUT_BOOTS)) {
        player.filterableMessage("You combine the drake's tooth with the holy sandals to make a pair of devout boots.")
    }
}
on_item_option(OsrsBootsCapes.DEVOUT_BOOTS, "dismantle") {
    val slot = player.getInteractingItemSlot()
    if (player.inventory[slot]?.id != OsrsBootsCapes.DEVOUT_BOOTS) return@on_item_option
    if (player.inventory.freeSlotCount == 0) {
        player.message("You don't have enough inventory space to do that.")
        return@on_item_option
    }
    if (!player.inventory.remove(Item(OsrsBootsCapes.DEVOUT_BOOTS), beginSlot = slot).hasSucceeded()) return@on_item_option
    player.inventory.add(HOLY_SANDALS)
    player.inventory.add(KourendItems.DRAKES_TOOTH)
    player.filterableMessage("You dismantle the devout boots.")
}

val RING_PARTS = intArrayOf(KourendItems.HYDRAS_EYE, KourendItems.HYDRAS_FANG, KourendItems.HYDRAS_HEART)
fun ring(player: Player) {
    if (make(player, RING_PARTS, Items.BRIMSTONE_RING)) {
        player.filterableMessage("You combine the eye, the fang and the heart of the hydra to make a brimstone ring.")
    } else {
        player.message("You need a hydra's eye, fang and heart to make a brimstone ring.")
    }
}
on_item_on_item(KourendItems.HYDRAS_EYE, KourendItems.HYDRAS_FANG) { ring(player) }
on_item_on_item(KourendItems.HYDRAS_EYE, KourendItems.HYDRAS_HEART) { ring(player) }
on_item_on_item(KourendItems.HYDRAS_FANG, KourendItems.HYDRAS_HEART) { ring(player) }

on_item_on_item(KourendItems.HYDRAS_CLAW, ZAMORAKIAN_HASTA) {
    player.queue {
        messageBox("Combining the Hydra's claw with the Zamorakian hasta cannot be undone.")
        if (options("Yes, make a Dragon hunter lance.", "No.", title = "Combine the two?") != 1) return@queue
        if (make(player, intArrayOf(KourendItems.HYDRAS_CLAW, ZAMORAKIAN_HASTA), Items.DRAGON_HUNTER_LANCE)) {
            itemMessageBox("You successfully combine the Hydra claw and the Zamorakian hasta to create the Dragon hunter lance.", Items.DRAGON_HUNTER_LANCE)
        }
    }
}

// OSRS does this at the machinery of the Lithkren Vault after Dragon Slayer II; neither is here, so a hammer is enough. It turns back too.
fun hammer(player: Player, from: Int, to: Int, line: String) {
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        if (!player.inventory.contains(from)) return@lockingQueue
        player.animate(898)
        wait(4)
        if (make(player, intArrayOf(from), to, sound = false)) player.filterableMessage(line)
    }
}
on_item_on_item(Items.HAMMER, Items.HYDRA_LEATHER) { hammer(player, Items.HYDRA_LEATHER, Items.FEROCIOUS_GLOVES, "You beat the leather into a pair of ferocious gloves.") }
on_item_on_item(Items.HAMMER, Items.FEROCIOUS_GLOVES) { hammer(player, Items.FEROCIOUS_GLOVES, Items.HYDRA_LEATHER, "You beat the gloves back into a piece of leather.") }

// The OSRS way: on the machinery of the Lithkren Vault, with a hammer (OSRS Wiki "Ferocious gloves"). The hammer alone stays as it was.
fun machinery(player: Player, from: Int, to: Int, line: String) {
    if (!player.inventory.contains(Items.HAMMER)) {
        player.message("You need a hammer to work the leather on the machinery.")
        return
    }
    hammer(player, from, to, line)
}
BossIds.loc(33608)?.let { loc ->
    on_item_on_obj(obj = loc, item = Items.HYDRA_LEATHER) {
        machinery(player, Items.HYDRA_LEATHER, Items.FEROCIOUS_GLOVES, "By feeding the tough leather through the machinery, you manage to form a pair of gloves.")
    }
    on_item_on_obj(obj = loc, item = Items.FEROCIOUS_GLOVES) {
        machinery(player, Items.FEROCIOUS_GLOVES, Items.HYDRA_LEATHER, "By feeding the gloves through the machinery, you manage to revert them into leather.")
    }
}

// ------------------------------------------------------------------------------------------------------------- Sarachnis' egg sac

/** Eggs left in the opened sac a player carries. The full sac is tradeable and never touched; the opened one is not. */
val EGGS_LEFT = AttributeKey<Int>(persistenceKey = "giant_egg_sac_left")
val EGGS = 100

fun removeEggs(player: Player) {
    if (!player.inventory.contains(KourendItems.GIANT_EGG_SAC)) return
    val left = player.attr[EGGS_LEFT] ?: 0
    val now = minOf(player.inventory.freeSlotCount, left)
    if (left > 0 && now <= 0) {
        player.message("You don't have enough inventory space to do that.")
        return
    }
    if (now > 0) player.inventory.add(Items.RED_SPIDERS_EGGS, now)
    if (left - now > 0) {
        player.attr[EGGS_LEFT] = left - now
        player.message("The egg sac still holds ${left - now} red spiders' eggs.")
    } else {
        player.attr.remove(EGGS_LEFT)
        player.inventory.remove(KourendItems.GIANT_EGG_SAC, 1)
        player.message("The egg sac is empty and falls apart.")
    }
}
fun cut(player: Player) {
    if (!player.inventory.contains(Items.KNIFE)) {
        player.message("You need a knife to cut the egg sac open.")
        return
    }
    if (player.inventory.contains(KourendItems.GIANT_EGG_SAC)) {
        player.message("Empty the egg sac you already opened first.")
        return
    }
    if (!make(player, intArrayOf(KourendItems.GIANT_EGG_SAC_FULL), KourendItems.GIANT_EGG_SAC, sound = false)) return
    player.attr[EGGS_LEFT] = EGGS
    removeEggs(player)
}
on_item_option(KourendItems.GIANT_EGG_SAC_FULL, "cut-open") { cut(player) }
on_item_on_item(Items.KNIFE, KourendItems.GIANT_EGG_SAC_FULL) { cut(player) }
on_item_option(KourendItems.GIANT_EGG_SAC_FULL, "check-eggs") { player.message("The egg sac holds $EGGS red spiders' eggs.") }
on_item_option(KourendItems.GIANT_EGG_SAC, "remove-eggs") { removeEggs(player) }
on_item_option(KourendItems.GIANT_EGG_SAC, "check-eggs") { player.message("The egg sac holds ${player.attr[EGGS_LEFT] ?: 0} red spiders' eggs.") }
