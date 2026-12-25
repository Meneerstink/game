package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * Q-017: the spirit tree network. Names + tile coordinates were decoded directly from this
 * project's own 667 game cache via `ConfigDefProbeTool enum 2535` (real menu text) and
 * `enum 2536` (packed tile: plane<<28 | x<<14 | z) - an authoritative source, not a guess.
 * Cross-checked against the independently-found real static object placements
 * (`ObjectPlacementProbeTool name "spirit tree"`), which agree within a few tiles on all 5
 * always-present stations below. The four real "Spirit tree" world objects (ids
 * 1293/1294/1295/1317, real cache option "Teleport" confirmed via `ObjectDefProbeTool`) are not
 * each tied to one destination - the same ids repeat across multiple physical trees - so the
 * station the player is standing at is resolved by nearest-tile match instead, mirroring the
 * STATIONS pattern already used by gnome_glider.plugin.kts/magic_carpet.plugin.kts in this
 * package.
 *
 * Only the 5 permanent, always-present destinations (cache enum indices 0-4) are wired here.
 * Indices 5-7 (Port Sarim/Etceteria/Brimhaven) require a player-grown spirit tree farming patch
 * and index 8 (Mountains east of the Poison Waste) requires a separate unlock counter - neither
 * exists in this target's Farming subsystem yet (`Patch.kt` has no spirit tree patch entries), so
 * wiring them now would mean inventing availability state this server doesn't actually have.
 * Real, named gap - left for the Farming skill batch (R6/R12): do not mark these as always
 * available, that would be wrong.
 */
private val SPIRIT_TREE_OBJECTS =
    intArrayOf(
        Objs.SPIRIT_TREE_1293, Objs.SPIRIT_TREE_1294, Objs.SPIRIT_TREE_1295, Objs.SPIRIT_TREE_1317,
        // 8355 is the 3x3 spirit tree, and it carries the same "Teleport" option. The player-owned house's Superior
        // Garden uses it because the 4x4 trees above cannot stand in an 8x8 POH room without covering a doorway
        // (PlayerHouse.furnishGarden); it is the same network from the same tree, so it belongs on the same list.
        Objs.SPIRIT_TREE_8355,
    )

SPIRIT_TREE_OBJECTS.forEach { obj ->
    on_obj_option(obj = obj, option = "Teleport") {
        player.queue { travel(this, player) }
    }
}

/*
 * The 3x3 spirit tree (8355, the player-owned house's Superior Garden tree) also carries "Talk-to", "Inspect" and "Guide"; none
 * had a route, so each click answered "Nothing interesting happens" (owner 2026-09-24: "poh alle objecten werken niet").
 * Talk-to uses the spirit tree's own greeting (RuneScape Wiki "Spirit tree": "If you are a friend of the gnome people, you are a
 * friend of mine. Do you want to travel?"); Guide lists the same destinations; Inspect is ADAPTED flavour text.
 */
SPIRIT_TREE_OBJECTS.forEach { obj ->
    on_obj_option(obj = obj, option = "Talk-to") { player.queue { talk(this, player) } }
}

/** The greeting, travel, and where the evil tree stands (donor Void-634 SpiritTree.kt). */
suspend fun talk(
    task: gg.rsmod.game.model.queue.QueueTask,
    player: Player,
) {
    val tree = gg.rsmod.plugins.content.activity.evil_tree.EvilTree
    val ask = when {
        tree.sapling -> "interested in the strange sapling?"
        tree.alive -> "to help dispatch the evil tree?"
        else -> "to ask about the evil tree?"
    }
    task.messageBox("If you are a friend of the gnome people, you are a friend of mine. Do you wish to travel, or are you $ask")
    when (task.options("Travel.", if (tree.sapling) "Strange sapling." else "Evil tree.", "Nothing.", title = "What would you like to ask about?")) {
        1 -> travel(task, player)
        2 -> {
            val hint = tree.place?.hint
            if (hint == null || tree.dead) {
                val minutes = (if (world.timers.has(gg.rsmod.plugins.content.activity.evil_tree.EvilTreeSpawnTimer)) world.timers[gg.rsmod.plugins.content.activity.evil_tree.EvilTreeSpawnTimer] else 0) / 100
                val time = if (minutes <= 0) "a very short time" else if (minutes == 1) "1 minute" else "$minutes minutes"
                task.messageBox("The taint of the evil tree is not currently on the land. There will be an evil tree in approximately $time.")
                return
            }
            if (tree.sapling) {
                task.messageBox("I can help you to find the strange sapling, but my knowledge outside of the anima mundi is limited.")
                task.messageBox("It can be found $hint.")
                return
            }
            task.messageBox("The evil tree has taken root $hint. Would you like me to teleport you directly there?")
            when (task.options("Yes please.", "What is this 'evil tree'?", "I've changed my mind, I want to stay here.")) {
                1 -> SpiritTrees.toEvilTree(player)
                2 -> task.messageBox("It is an abomination of nature that must be destroyed as quickly as possible. We do not know where it will appear, but, when it does, you should go to it immediately and help out!")
            }
        }
    }
}

on_obj_option(obj = Objs.SPIRIT_TREE_8355, option = "Guide") {
    player.queue { travel(this, player) }
}

on_obj_option(obj = Objs.SPIRIT_TREE_8355, option = "Inspect") {
    player.message("The spirit tree can carry you to the other spirit trees of Gielinor.")
}

suspend fun travel(
    task: gg.rsmod.game.model.queue.QueueTask,
    player: Player,
) = SpiritTrees.travel(task, player)

// The destination menu's rows (interface 864, client-built; slot = enum 2535 index) - SpiritTrees.open / select.
on_button(interfaceId = SpiritTrees.INTERFACE, component = SpiritTrees.LIST) {
    SpiritTrees.select(player, player.getInteractingSlot())
}
