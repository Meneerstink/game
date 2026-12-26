package gg.rsmod.plugins.content.areas.kandarin

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject

/*
 * AUDIT-2612: the Shadow Dungeon was empty and its ladder could not be used, so the hard Kandarin diary ("Kill a Shadow Hound in the Shadow
 * dungeon") could not be done by anyone. Tiles: OSRS Wiki "Shadow Hound" and "Giant skeleton (Shadow Dungeon)" (26-12-2026).
 * ADAPTED: the ladder (6560, varbit 393 = a worn ring of visibility) is always there; nobody can get that ring here.
 */
val SHADOW_HOUNDS =
    listOf(
        2717 to 5081, 2718 to 5108, 2721 to 5104, 2726 to 5091, 2731 to 5060, 2732 to 5073,
        2740 to 5083, 2742 to 5103, 2747 to 5094, 2694 to 5067,
    )
val GIANT_SKELETONS =
    listOf(
        2654 to 5079, 2658 to 5082, 2626 to 5065, 2629 to 5061, 2638 to 5058, 2680 to 5074,
        2683 to 5059, 2693 to 5065, 2693 to 5075, 2693 to 5089, 2695 to 5089, 2697 to 5096,
        2703 to 5064, 2704 to 5091, 2710 to 5095, 2710 to 5105, 2712 to 5076, 2714 to 5108,
        2716 to 5092, 2719 to 5071, 2719 to 5078, 2719 to 5112, 2720 to 5096, 2722 to 5061,
        2726 to 5086, 2729 to 5096, 2732 to 5087, 2735 to 5061, 2739 to 5078, 2740 to 5069,
        2740 to 5085, 2740 to 5104, 2746 to 5092, 2746 to 5114, 2747 to 5083, 2685 to 5111,
        2663 to 5116, 2627 to 5093, 2637 to 5099, 2638 to 5090, 2644 to 5090, 2651 to 5105,
        2666 to 5097,
    )
val SHADOW_LADDER = Tile(2547, 3421)

SHADOW_HOUNDS.forEach { (x, z) -> spawn_npc(npc = Npcs.SHADOW_HOUND, x = x, z = z, walkRadius = 5) }
GIANT_SKELETONS.forEach { (x, z) -> spawn_npc(npc = Npcs.GIANT_SKELETON, x = x, z = z, walkRadius = 5) }

on_world_init {
    world.getObject(SHADOW_LADDER, ObjectType.INTERACTABLE)?.let { world.remove(it) }
    world.spawn(DynamicObject(Objs.LADDER_6561, 10, 0, SHADOW_LADDER))
}

on_obj_option(obj = Objs.LADDER_6561, option = "climb-down") {
    if (player.getInteractingGameObj().tile == SHADOW_LADDER) player.handleLadder(x = 2630, z = 5072)
}
