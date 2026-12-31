package gg.rsmod.plugins.content.skills.runecrafting

import kotlin.math.*

val darkMage = Npcs.DARK_MAGE_2262

on_npc_option(darkMage, option = "repair-pouches") {
    // Donor friendscape DarkMageDialogue.kt (OSRS lines); without a worn pouch he used to say nothing at all.
    player.queue {
        if (!restoreAllPouches(player)) {
            chatNpc("You don't seem to have any pouches in need of repair. Leave me alone!", npc = darkMage, facialExpression = FacialExpression.ANGRY)
        } else {
            chatNpc("There, I have repaired your pouches. Now leave me alone. I'm concentrating!", npc = darkMage, facialExpression = FacialExpression.ANGRY)
        }
    }
}

on_item_option(item = Items.GIANT_POUCH, option = "fill") {
    player.queue {
        fillPouch(this, player, Pouch.GIANT_POUCH)
    }
}

on_item_option(item = Items.LARGE_POUCH, option = "fill") {
    player.queue {
        fillPouch(this, player, Pouch.LARGE_POUCH)
    }
}

on_item_option(item = Items.MEDIUM_POUCH, option = "fill") {
    player.queue {
        fillPouch(this, player, Pouch.MEDIUM_POUCH)
    }
}

on_item_option(item = Items.SMALL_POUCH, option = "fill") {
    player.queue {
        fillPouch(this, player, Pouch.SMALL_POUCH)
    }
}

on_item_option(item = Items.GIANT_POUCH_5515, option = "fill") {
    player.message("Your giant pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.LARGE_POUCH_5513, option = "fill") {
    player.message("Your large pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.MEDIUM_POUCH_5511, option = "fill") {
    player.message("Your medium pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.GIANT_POUCH, option = "empty") {
    player.queue {
        emptyPouch(this, player, Pouch.GIANT_POUCH)
    }
}

on_item_option(item = Items.LARGE_POUCH, option = "empty") {
    player.queue {
        emptyPouch(this, player, Pouch.LARGE_POUCH)
    }
}

on_item_option(item = Items.MEDIUM_POUCH, option = "empty") {
    player.queue {
        emptyPouch(this, player, Pouch.MEDIUM_POUCH)
    }
}
on_item_option(item = Items.SMALL_POUCH, option = "empty") {
    player.queue {
        emptyPouch(this, player, Pouch.SMALL_POUCH)
    }
}

on_item_option(item = Items.GIANT_POUCH_5515, option = "empty") {
    player.message("Your giant pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.LARGE_POUCH_5513, option = "empty") {
    player.message("Your large pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.MEDIUM_POUCH_5511, option = "empty") {
    player.message("Your medium pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.GIANT_POUCH, option = "check") {
    player.queue {
        checkPouch(player, Pouch.GIANT_POUCH)
    }
}

on_item_option(item = Items.LARGE_POUCH, option = "check") {
    player.queue {
        checkPouch(player, Pouch.LARGE_POUCH)
    }
}

on_item_option(item = Items.MEDIUM_POUCH, option = "check") {
    player.queue {
        checkPouch(player, Pouch.MEDIUM_POUCH)
    }
}

on_item_option(item = Items.SMALL_POUCH, option = "check") {
    player.queue {
        checkPouch(player, Pouch.SMALL_POUCH)
    }
}

on_item_option(item = Items.GIANT_POUCH_5515, option = "check") {
    player.message("Your giant pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.LARGE_POUCH_5513, option = "check") {
    player.message("Your large pouch is worn out. Talk to the Dark mage to repair it.")
}

on_item_option(item = Items.MEDIUM_POUCH_5511, option = "check") {
    player.message("Your medium pouch is worn out. Talk to the Dark mage to repair it.")
}

/** True when at least one pouch was worn. */
fun restoreAllPouches(player: Player): Boolean {
    var repaired = false
    PouchRepair.POUCHES.forEach { pouchInfo ->
        val worn = pouchInfo.degradedItemId != pouchInfo.repairedItemId || player.getPouchDegradation(pouchInfo.pouch) > 0
        if (worn && player.inventory.contains(pouchInfo.degradedItemId)) {
            repaired = true
            player.inventory.remove(pouchInfo.degradedItemId)
            player.inventory.add(pouchInfo.repairedItemId)
            player.setVarp(pouchDegradationVarpId(pouchInfo.pouch), 0)
            player.message("The Dark mage has repaired your ${pouchInfo.pouchSize} pouch.")
        }
    }
    return repaired
}

suspend fun fillPouch(
    it: QueueTask,
    player: Player,
    pouch: Pouch,
) {
    val currentAmount = player.getVarp(pouchVarpId(pouch))
    val degradationCount = player.getPouchDegradation(pouch)

    val degradationCapacityLoss =
        when (pouch) {
            Pouch.GIANT_POUCH -> if (degradationCount > pouch.uses) degradationCount - pouch.uses else 0
            Pouch.LARGE_POUCH -> if (degradationCount > pouch.uses) degradationCount - pouch.uses else 0
            Pouch.MEDIUM_POUCH -> if (degradationCount > pouch.uses) degradationCount - pouch.uses else 0
            else -> 0
        }

    val remainingCapacity = maxOf(pouch.capacity - degradationCapacityLoss, 0)
    val maxCapacity = remainingCapacity - currentAmount
    val runeEssenceToAdd = min(maxCapacity, player.inventory.getItemCount(Items.RUNE_ESSENCE))
    val pureEssenceToAdd = min(maxCapacity - runeEssenceToAdd, player.inventory.getItemCount(Items.PURE_ESSENCE))

    if (player.skills.getCurrentLevel(Skills.RUNECRAFTING) < pouch.requiredLevel) {
        it.messageBox("You need a Runecrafting level of ${pouch.requiredLevel} to use this pouch.")
        return
    }

    if (!player.inventory.contains(Items.RUNE_ESSENCE) && !player.inventory.contains(Items.PURE_ESSENCE)) {
        player.message("You don't have any essence to fill your ${pouch.name.lowercase().replace("_", " ")} with.")
        return
    }

    if (currentAmount >= remainingCapacity && currentAmount != 0) {
        player.message("Your ${pouch.name.lowercase().replace("_", " ")} is already full.")
        return
    }

    degradePouch(player, pouch)
    it.wait(1)

    // Only what really left the pack goes into the pouch: essence can be gone a tick after it was counted.
    val runeAdded = player.inventory.remove(Items.RUNE_ESSENCE, runeEssenceToAdd).completed
    val totalEssenceToAdd = runeAdded + player.inventory.remove(Items.PURE_ESSENCE, pureEssenceToAdd).completed

    player.attr[pouchRuneKey(pouch)] = player.runeEssenceIn(pouch) + runeAdded
    player.setPouchAmount(pouch, player.getPouchAmount(pouch) + totalEssenceToAdd)
    if (totalEssenceToAdd != 0) {
        gg.rsmod.plugins.content.mechanics.ItemMoveSounds.putIn(player) // N366: storing in an item sounds
        player.message("You fill your ${pouch.name.lowercase().replace("_", " ")} with $totalEssenceToAdd essence.")
    }
}

suspend fun emptyPouch(
    it: QueueTask,
    player: Player,
    pouch: Pouch,
) {
    val currentAmount = player.getPouchAmount(pouch)
    val spaceInInventory = player.inventory.freeSlotCount
    val essenceToAdd = minOf(spaceInInventory, currentAmount)

    if (currentAmount == 0) {
        player.message("Your ${pouch.name.lowercase().replace("_", " ")} is already empty.")
        return
    }

    if (player.inventory.isFull) {
        it.messageBox("Your inventory is too full to take anything out of the pouch.")
        return
    }

    val runeBack = minOf(essenceToAdd, player.runeEssenceIn(pouch))
    player.attr[pouchRuneKey(pouch)] = player.runeEssenceIn(pouch) - runeBack
    player.inventory.add(Items.RUNE_ESSENCE, runeBack)
    player.inventory.add(Items.PURE_ESSENCE, essenceToAdd - runeBack)
    gg.rsmod.plugins.content.mechanics.ItemMoveSounds.takeOut(player)
    player.setPouchAmount(pouch, currentAmount - essenceToAdd)
    player.message(
        "You empty $essenceToAdd essence from your ${pouch.name.lowercase().replace("_", " ")} to your inventory.",
    )
}

fun checkPouch(
    player: Player,
    pouch: Pouch,
) {
    val currentAmount = player.getPouchAmount(pouch)
    player.message(
        "You currently have $currentAmount essence stored in your ${pouch.name.lowercase().replace("_", " ")}.",
    )
}

fun degradePouch(
    player: Player,
    pouch: Pouch,
) {
    // OSRS Wiki "Runecraft cape": "When worn, prevents essence pouches from degrading when filling them" - every max cape too.
    if (gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.SkillcapePerks.VariantPerk.ESSENCE_POUCHES)) return
    if (PouchRepair.useStrength(player, pouch)) return
    val degradationCount = player.getPouchDegradation(pouch) + 1

    val capacityLoss: Int =
        when (pouch) {
            Pouch.GIANT_POUCH -> maxOf(degradationCount - pouch.uses, 0)
            Pouch.LARGE_POUCH -> maxOf(degradationCount - pouch.uses, 0)
            Pouch.MEDIUM_POUCH -> maxOf(degradationCount - pouch.uses, 0)
            else -> 0
        }

    if (capacityLoss > 0) {
        val remainingCapacity = pouch.capacity - capacityLoss
        if (remainingCapacity > 0) {
            player.setPouchAmount(pouch, minOf(player.getPouchAmount(pouch), remainingCapacity))
            player.message(
                "Your ${pouch.name.lowercase().replace("_", " ")} has degraded and can now hold fewer essence.",
            )
        } else {
            if (player.getPouchAmount(pouch) == 0) {
                player.inventory.remove(pouch.id)
                when (pouch) {
                    Pouch.GIANT_POUCH -> player.inventory.add(Items.GIANT_POUCH_5515)
                    Pouch.LARGE_POUCH -> player.inventory.add(Items.LARGE_POUCH_5513)
                    Pouch.MEDIUM_POUCH -> player.inventory.add(Items.MEDIUM_POUCH_5511)
                    else -> {}
                }
                player.message(
                    "Your ${pouch.name.lowercase().replace(
                        "_",
                        " ",
                    )} has degraded completely and can no longer hold essence.",
                )
            } else {
                player.message(
                    "Your ${pouch.name.lowercase().replace("_", " ")} has degraded and can now hold fewer essence.",
                )
            }
        }
    }
    player.setPouchDegradation(pouch, degradationCount)
}
