package gg.rsmod.plugins.content.skills.prayer.burying

import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.skills.prayer.ectofuntus.Ectofuntus

// AUDIT-KLEIN-2312: the Bonecrusher ([Bonecrusher]) and the ghost disciples of the Ectofuntus who hand it out.
on_item_option(Bonecrusher.BONECRUSHER, "check") { Bonecrusher.check(player) }
on_item_option(Bonecrusher.BONECRUSHER, "activity") { Bonecrusher.toggle(player) }
on_item_option(Bonecrusher.BONECRUSHER, "uncharge") { player.message("Your bonecrusher has no charges: it works without them here.") }
on_item_option(Bonecrusher.BONECRUSHER, "destroy") {
    val slot = player.getInteractingItemSlot()
    player.queue(TaskPriority.WEAK) {
        if (confirmItemAction(
                Bonecrusher.BONECRUSHER,
                "Are you sure you want to destroy this item?",
                "You can get another bonecrusher from the Ghost Disciple at the Ectofuntus.",
            )
        ) {
            player.inventory.remove(Bonecrusher.BONECRUSHER, beginSlot = slot)
        }
    }
}

on_item_on_item(Bonecrusher.BONECRUSHER, KourendItems.DRAGONBONE_NECKLACE) { Bonecrusher.combine(player) }
on_item_on_item(Bonecrusher.BONECRUSHER, KourendItems.HYDRA_TAIL) { Bonecrusher.combine(player) }
on_item_on_item(KourendItems.DRAGONBONE_NECKLACE, KourendItems.HYDRA_TAIL) { Bonecrusher.combine(player) }

// The necklace: Wear, Check/Uncharge, Activity and Dismantle; worn its options work as well.
on_item_option(Bonecrusher.NECKLACE, "check/uncharge") { Bonecrusher.check(player) }
on_item_option(Bonecrusher.NECKLACE, "activity") { Bonecrusher.toggle(player) }
on_item_option(Bonecrusher.NECKLACE, "dismantle") { Bonecrusher.dismantle(player, player.getInteractingItemSlot()) }
on_equipment_option(Bonecrusher.NECKLACE, "activity") { Bonecrusher.toggle(player) }
on_equipment_option(Bonecrusher.NECKLACE, "check") { Bonecrusher.check(player) }
on_equipment_option(Bonecrusher.NECKLACE, "uncharge") { Bonecrusher.check(player) }

on_npc_option(npc = Npcs.GHOST_DISCIPLE, option = "talk-to") { player.queue { discipleTalk() } }

/** OSRS Wiki "Transcript:Ghost disciple" (25-12-2026). */
suspend fun QueueTask.discipleTalk() {
    val p = player
    if (!DiaryItems.ghostspeak(p)) {
        chatNpc("Woooo wooo wooooo woooo")
        return
    }
    if (Ectofuntus.tokens(p) > 0) {
        chatPlayer("Can I have the tokens I have earned?")
        val given = Ectofuntus.claimTokens(p)
        chatNpc(
            if (given != null) {
                "Certainly, mortal. Here's $given ectotokens."
            } else {
                "I have ${Ectofuntus.tokens(p)} ectotokens waiting for you mortal, but you do not have room in your inventory for them."
            },
        )
        return
    }
    if (Diaries.claimed(p, Diary.MORYTANIA) >= Bonecrusher.DIARY_TIER) {
        if (options("Can I have another bonecrusher, please?", "What is this strange fountain?", title = "Select an option") == 1) {
            chatPlayer("Can I have another bonecrusher, please?")
            if (Bonecrusher.owned(p)) {
                chatNpc("You already appear to own such a device, mortal.")
            } else if (p.inventory.add(Bonecrusher.BONECRUSHER).hasSucceeded()) {
                chatNpc("Compliments of Morytania for your efforts throughout the tasks set.")
            } else {
                messageBox("You don't have enough inventory space.")
            }
            return
        }
    }
    chatPlayer("What is this strange fountain?")
    chatNpc("This is the Ectofuntus, the most marvellous creation of Necrovarus, our glorious leader.")
    val powerLine = "You have to pour a bucket of ectoplasm into the fountain"
    while (true) {
        when (
            options(
                "What is the Ectofuntus for?",
                "Where do I get ectoplasm from?",
                "How do I grind bones?",
                "How do I receive Ectotokens?",
                "Thanks for your time.",
                title = "Select an option",
            )
        ) {
            1 -> {
                chatPlayer("What is the Ectofuntus for?")
                chatNpc("It provides the power to keep us ghosts from passing over into the next plane of existence.")
                chatPlayer("And how does it work?")
                chatNpc("$powerLine, a pot of ground bones, and then worship at the Ectofuntus. A unit of unholy power will then be created.")
                chatPlayer("Can you do it yourself?")
                chatNpc("No, we must rely upon the living, as the worship of the undead no longer holds any inherent power.")
                chatPlayer("Why would people waste their time helping you out?")
                chatNpc("For every unit of power produced we will give you five Ectotokens. These tokens can be used in Port Phasmatys to purchase various services.")
            }
            2 -> {
                chatPlayer("Where do I get ectoplasm from?")
                chatNpc(
                    "Necrovarus sensed the power bubbling beneath our feet, and we delved long and deep beneath Port Phasmatys, until we found a pool of natural ectoplasm.",
                    "You may find it by using the trapdoor over there.",
                )
            }
            3 -> {
                chatPlayer("How do I grind bones?")
                chatNpc(
                    "There is a bone grinding machine upstairs. Put bones of any type into the machine's hopper, and then turn the handle to grind them.",
                    "You will need a pot to empty the machine of ground up bones.",
                )
            }
            4 -> {
                chatPlayer("How do I receive Ectotokens?")
                chatNpc(
                    "We disciples keep track of how many units of power have been produced. Just talk to us once you have generated some and we will reimburse you with the correct amount of Ectotokens.",
                )
                chatPlayer("How do I generate units of power?")
                chatNpc("$powerLine and then worship at the Ectofuntus with a pot of ground bones. This will create a unit of unholy power.")
            }
            else -> {
                chatPlayer("Thanks for your time.")
                return
            }
        }
    }
}
