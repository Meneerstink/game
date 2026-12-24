package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.plugins.api.cfg.Npcs

// FISHING-CONTROLE-2412 points 35-39: the ordinary fishing spots of Great Kourend and the Kebos Lowlands on their OSRS start tiles
// (OpenRune raw-cache map/npcs/kourend.toml; OSRS npc options -> our spot of the same options). Not here: aerial fishing (Lake Molch).
// The three anglerfish spots of Port Piscarilius: skills/fishing/fishing_osrs_extras.plugin.kts (LIJST 24-12 point 4).

// Small Net / Bait
listOf(
    Triple(1485, 3431, 0), Triple(1485, 3432, 0), Triple(1494, 3443, 0), Triple(1536, 3414, 0), Triple(1542, 3417, 0), Triple(1674, 3469, 0),
    Triple(1675, 3469, 0), Triple(1761, 3796, 0), Triple(1764, 3796, 0), Triple(1765, 3796, 0), Triple(1819, 3603, 0), Triple(1827, 3605, 0),
    Triple(1828, 3614, 0), Triple(1840, 3595, 0),
).forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT_NET_BAIT, x = x, z = z, height = h, walkRadius = 0) }

// Lure / Bait
listOf(
    Triple(1271, 3707, 0), Triple(1273, 3707, 0), Triple(1581, 3563, 0), Triple(1584, 3566, 0), Triple(1585, 3566, 0), Triple(1644, 3558, 0),
    Triple(1650, 3558, 0), Triple(1714, 3607, 0), Triple(1715, 3612, 0), Triple(1720, 3683, 0), Triple(1721, 3686, 0), Triple(1724, 3685, 0),
).forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT_LURE_BAIT, x = x, z = z, height = h, walkRadius = 0) }

// Big Net / Harpoon
listOf(
    Triple(1199, 3737, 0), Triple(1209, 3688, 0), Triple(1209, 3753, 0), Triple(1210, 3685, 0), Triple(1221, 3714, 0), Triple(1485, 3433, 0),
    Triple(1676, 3489, 0), Triple(1678, 3492, 0), Triple(1829, 3610, 0), Triple(1830, 3618, 0),
).forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT_NET_HARPOON, x = x, z = z, height = h, walkRadius = 0) }

// Cage / Harpoon
listOf(
    Triple(1493, 3442, 0), Triple(1668, 3475, 0), Triple(1672, 3469, 0), Triple(1747, 3802, 0), Triple(1748, 3802, 0), Triple(1841, 3627, 0),
    Triple(1842, 3619, 0),
).forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT_CAGE_HARPOON, x = x, z = z, height = h, walkRadius = 0) }

// Use-rod (Mount Quidamortem)
listOf(
    Triple(1266, 3541, 0), Triple(1272, 3546, 0),
).forEach { (x, z, h) -> spawn_npc(npc = Npcs.BARBARIAN_FISHING_SPOT, x = x, z = z, height = h, walkRadius = 0) }
