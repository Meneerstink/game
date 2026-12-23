package gg.rsmod.plugins.content.areas.kourend

import com.google.gson.Gson
import gg.rsmod.game.Server.Companion.logger
import java.io.File
import java.io.FileReader

// DONOR-2312-KOUREND-MONSTERS: every monster of the Catacombs, Forthos Dungeon and the lizardmen on its OSRS Wiki place
// (osrs-spawns.json, made by tools/npc-combat-defs/osrs-wiki-npcs.py). The Karuulm monsters stand in karuulm_monsters.plugin.kts.

class SpawnRow(val area: String = "", val id: Int = -1, val x: Int = 0, val z: Int = 0, val height: Int = 0)

val SPAWNS = File("./data/cfg/npcs/osrs-spawns.json")

if (SPAWNS.exists()) {
    val rows = FileReader(SPAWNS).use { Gson().fromJson(it, Array<SpawnRow>::class.java) }
    rows.forEach { spawn_npc(npc = it.id, x = it.x, z = it.z, height = it.height, walkRadius = 5) }
    logger.info("kourend_spawns: {} monsters", rows.size)
} else {
    logger.warn("kourend_spawns: {} not found", SPAWNS.absolutePath)
}
