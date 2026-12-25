package gg.rsmod.plugins.content.areas.kourend

import com.google.gson.Gson
import gg.rsmod.game.Server.Companion.logger
import java.io.FileReader

// Great Kourend and the Kebos Lowlands above ground: the animals, monsters and bankers that the 667 cache already has, each on its
// OSRS tile (OpenRune map/npcs tomls; data file made by work/run-2412/kourend/map3.py). `osrs` and `name` in a row are the OSRS
// npc it stands for; the npcs with Kourend clothing (guards, soldiers, citizens, shopkeepers) need an import and are not in here.

class SurfaceRow(val id: Int = -1, val x: Int = 0, val z: Int = 0, val height: Int = 0, val walk: Int = 5)

val SURFACE = kourendData("npcs/kourend-surface-spawns.json")

if (SURFACE.exists()) {
    val rows = FileReader(SURFACE).use { Gson().fromJson(it, Array<SurfaceRow>::class.java) }
    rows.forEach { spawn_npc(npc = it.id, x = it.x, z = it.z, height = it.height, walkRadius = it.walk) }
    logger.info("kourend_surface_spawns: {} npcs", rows.size)
} else {
    logger.warn("kourend_surface_spawns: {} not found", SURFACE.absolutePath)
}

// OSRS Wiki "Shayzien Crypts": "they are a multicombat area"; the Chasm of Fire and the Giants' Den are single-way.
set_multi_combat_region(6043)

// The monsters of the Chasm of Fire, Giants' Den, Shayzien Crypts and Crabclaw Caves (OpenRune map/npcs, work/kourend-resten-2512/maak.py).
val BELOW = kourendData("npcs/kourend-dungeon-spawns.json")

if (BELOW.exists()) {
    val rows = FileReader(BELOW).use { Gson().fromJson(it, Array<SurfaceRow>::class.java) }
    rows.forEach { spawn_npc(npc = it.id, x = it.x, z = it.z, height = it.height, walkRadius = it.walk) }
    logger.info("kourend_surface_spawns: {} monsters below ground", rows.size)
}
