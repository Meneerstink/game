package gg.rsmod.plugins.content.skills.fletching.ballista

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.grantOrRefund

/**
 * HERC-LIGHT-BALLISTA (17-12): the OSRS Light ballista assembly, the same 3 steps as heavy_ballista.plugin.kts with the light frame.
 * OSRS Wiki "Light ballista" / "Incomplete light ballista" / "Unstrung light ballista" (fetched 2026-12-17): 47 Fletching for each
 * step; 15 + 15 + 300 = 330 XP; no quest requirement (the heavy one needs Monkey Madness II). Kronos skill guide
 * ([proc,skill_guide_data].cs2:2297) lists "Light ballistae" at 47 Fletching. Zenyte BallistaCreationAction.java uses 73/220 XP for
 * both ballistae, which does not match the Wiki, so only its item pairs are taken over.
 */
val LIGHT_LEVEL_REQUIRED = 47

on_item_on_item(item1 = Items.BALLISTA_LIMBS, item2 = Items.LIGHT_FRAME) {
    if (player.skills.getCurrentLevel(Skills.FLETCHING) < LIGHT_LEVEL_REQUIRED) {
        player.message("You need a Fletching level of $LIGHT_LEVEL_REQUIRED to attach the limbs to the frame.")
        return@on_item_on_item
    }
    player.inventory.remove(Items.BALLISTA_LIMBS, 1, assureFullRemoval = true)
    player.inventory.remove(Items.LIGHT_FRAME, 1, assureFullRemoval = true)
    if (!player.grantOrRefund(
            Item(Items.INCOMPLETE_LIGHT_BALLISTA, 1),
            listOf(Item(Items.BALLISTA_LIMBS, 1), Item(Items.LIGHT_FRAME, 1)),
        )
    ) {
        return@on_item_on_item
    }
    player.addXp(Skills.FLETCHING, 15.0)
    gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player)
    player.filterableMessage("You attach the limbs to the frame.")
}

on_item_on_item(item1 = Items.INCOMPLETE_LIGHT_BALLISTA, item2 = Items.BALLISTA_SPRING) {
    if (player.skills.getCurrentLevel(Skills.FLETCHING) < LIGHT_LEVEL_REQUIRED) {
        player.message("You need a Fletching level of $LIGHT_LEVEL_REQUIRED to attach the spring.")
        return@on_item_on_item
    }
    player.inventory.remove(Items.INCOMPLETE_LIGHT_BALLISTA, 1, assureFullRemoval = true)
    player.inventory.remove(Items.BALLISTA_SPRING, 1, assureFullRemoval = true)
    if (!player.grantOrRefund(
            Item(Items.UNSTRUNG_LIGHT_BALLISTA, 1),
            listOf(Item(Items.INCOMPLETE_LIGHT_BALLISTA, 1), Item(Items.BALLISTA_SPRING, 1)),
        )
    ) {
        return@on_item_on_item
    }
    player.addXp(Skills.FLETCHING, 15.0)
    gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player)
    player.filterableMessage("You attach the spring to the ballista.")
}

on_item_on_item(item1 = Items.UNSTRUNG_LIGHT_BALLISTA, item2 = Items.MONKEY_TAIL) {
    if (player.skills.getCurrentLevel(Skills.FLETCHING) < LIGHT_LEVEL_REQUIRED) {
        player.message("You need a Fletching level of $LIGHT_LEVEL_REQUIRED to attach the monkey tail.")
        return@on_item_on_item
    }
    player.inventory.remove(Items.UNSTRUNG_LIGHT_BALLISTA, 1, assureFullRemoval = true)
    player.inventory.remove(Items.MONKEY_TAIL, 1, assureFullRemoval = true)
    if (!player.grantOrRefund(
            Item(Items.LIGHT_BALLISTA, 1),
            listOf(Item(Items.UNSTRUNG_LIGHT_BALLISTA, 1), Item(Items.MONKEY_TAIL, 1)),
        )
    ) {
        return@on_item_on_item
    }
    player.addXp(Skills.FLETCHING, 300.0)
    gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player)
    player.filterableMessage("You attach the monkey tail, completing the light ballista.")
}
