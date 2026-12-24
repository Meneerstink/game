package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.api.cfg.Npcs

// FISHING-CONTROLE-2412 point 23: the lava eel spots (npc 800, Bait only) on their OSRS tiles in the Lava Maze and Taverley Dungeon.
// The dark crab spots (point 27) need no spawn: npc 3804 already stands on the OSRS tiles of the Wilderness east coast.
Fishing.LAVA_EEL_SPOTS.forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT_800, x = x, z = z, height = h, walkRadius = 0) }

// Point 40: the three Small Net / Bait spots on the Musa Point dock (OpenRune karamja.toml).
listOf(2923 to 3179, 2924 to 3181, 2926 to 3179).forEach { (x, z) -> spawn_npc(npc = Npcs.FISHING_SPOT_NET_BAIT, x = x, z = z, walkRadius = 0) }

// Point 43: the seven Lure / Bait spots of the Elid cave river (OpenRune elid_cave.toml).
listOf(3350 to 9567, 3354 to 9566, 3356 to 9566, 3360 to 9567, 3362 to 9588, 3371 to 9576, 3371 to 9578)
    .forEach { (x, z) -> spawn_npc(npc = Npcs.FISHING_SPOT_LURE_BAIT, x = x, z = z, walkRadius = 0) }
