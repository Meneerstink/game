package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.def.NpcDef
import java.io.File

/*
 * NPC-DUBBEL-0101 (run 1-1-2027): `seennpcs <player>` (command port) -> C:/RSPS/bugs/seen-<player>.tsv, one row per npc in the world that has a
 * right-click option: base id, the form THIS player sees (a multi-npc hides or changes by his varbits), name, tile. Two rows with one name next to
 * each other = the same person stands there twice.
 */
gg.rsmod.game.CommandServerCommands.handlers["seennpcs"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) {
        "usage: seennpcs <player>"
    } else {
        val rows = arrayListOf("id\tseen\tname\tx\tz\th\tattack\toptions")
        w.npcs.forEach { n ->
            val seen = runCatching { n.getTransform(p) }.getOrDefault(-1)
            val def = w.definitions.getNullable(NpcDef::class.java, seen) ?: return@forEach
            val options = def.options.filterNotNull().filter { it != "null" }
            if (options.isEmpty() || n.owner != null) return@forEach
            rows += listOf(n.id, seen, def.name, n.tile.x, n.tile.z, n.tile.height, options.any { it.equals("attack", true) }, options.joinToString(",")).joinToString("\t")
        }
        val out = File("C:/RSPS/bugs/seen-${p.username.lowercase().replace(' ', '_')}.tsv")
        out.writeText(rows.joinToString("\n"))
        "seennpcs: ${rows.size - 1} rows -> $out"
    }
}
