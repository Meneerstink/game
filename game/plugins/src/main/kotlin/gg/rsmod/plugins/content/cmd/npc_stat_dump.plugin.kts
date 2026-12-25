/**
 * AUDIT 25-12: `npcdump` (command port, test server) -> C:/RSPS/bugs/npcstats-<stamp>.tsv, one row per npc id with a combat definition as it
 * really runs (JSON files and plugin code together), with the number of living spawns. work/run-2512/audit/stat_diff.py lays it next to the
 * OSRS Wiki's infobox_monster table.
 */
gg.rsmod.game.CommandServerCommands.handlers["npcdump"] = { w, _ ->
    val rows = arrayListOf(
        listOf("id", "name", "level", "size", "spawned", "hp", "stats", "speed", "style", "bonuses", "aggro", "poison", "poisonImmune", "slayerReq", "slayerXp",
            "attackAnim", "blockAnim", "deathAnim", "respawn", "drops", "options", "examine").joinToString("\t"),
    )
    val spawned = w.npcs.entries.filterNotNull().groupingBy { it.id }.eachCount()
    val tables = gg.rsmod.plugins.content.drops.DropTableFactory.tableIds()
    val defs = w.plugins.allNpcCombatDefs()
    (defs.keys + spawned.keys).toSortedSet().forEach { id ->
        val npc = w.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, id) ?: return@forEach
        val d = defs[id]
        rows += listOf(
            id, npc.name, npc.combatLevel, npc.size, spawned[id] ?: 0, d?.lifepoints ?: -1, d?.stats?.joinToString(",") ?: "", d?.attackSpeed ?: -1, d?.attackStyleType ?: "",
            d?.bonuses?.joinToString(",") ?: "", d?.aggressiveRadius ?: 0, d?.poisonDamage ?: 0, d?.poisonImmunity ?: false, d?.slayerReq ?: 0, d?.slayerXp ?: 0.0,
            d?.attackAnimation ?: -1, d?.blockAnimation ?: -1, d?.deathAnimation?.joinToString(",") ?: "", d?.respawnDelay ?: -1, id in tables,
            npc.options.joinToString("/") { it ?: "" }, npc.examine ?: "",
        ).joinToString("\t") { it.toString().replace('\t', ' ').replace('\n', ' ') }
    }
    val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/npcstats-$stamp.tsv"))
    f.parentFile.mkdirs()
    f.writeText(rows.joinToString("\n") + "\n")
    "NPCDUMP ${rows.size - 1} npcs -> $f"
}
