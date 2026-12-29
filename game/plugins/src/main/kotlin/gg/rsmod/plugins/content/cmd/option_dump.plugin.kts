import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject

/**
 * AUDIT 25-12: `optdump <region|region-region> ...` (command port, test server) -> C:/RSPS/bugs/options-<stamp>.tsv: every right-click option
 * of the objects on those map squares, and of every npc that stands in the world, that no plugin answers ("Nothing interesting happens").
 * Without a region it lists the backpack and worn options of every item instead (BUGZOEK-2912); Wield, Wear, Drop and the like have no plugin of their own.
 * Ladders, stairs and object teleports are answered by a fallback this list cannot ask, so those rows are only a hint.
 */
gg.rsmod.game.CommandServerCommands.handlers["optdump"] = { w, a ->
    fun bound(field: String): Map<Int, Map<Int, *>> {
        val f = w.plugins.javaClass.getDeclaredField(field).also { it.isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        return f.get(w.plugins) as Map<Int, Map<Int, *>>
    }
    val objects = bound("objectPlugins")
    val npcs = bound("npcPlugins")
    val found = LinkedHashMap<String, Pair<Int, Tile>>()
    fun add(key: String, tile: Tile) { found[key] = ((found[key]?.first ?: 0) + 1) to (found[key]?.second ?: tile) }
    if (a.isEmpty()) {
        val items = bound("itemPlugins")
        val own = setOf("wield", "wear", "equip", "drop", "destroy", "discard", "remove", "examine")
        for (id in 0 until w.definitions.getCount(ItemDef::class.java)) {
            val def = w.definitions.getNullable(ItemDef::class.java, id) ?: continue
            if (def.noted || def.isPlaceholder) continue
            def.inventoryMenu.forEachIndexed { i, option ->
                if (option.isNullOrBlank() || option.lowercase() in own || option == "null" || items[id]?.containsKey(i + 1) == true) return@forEachIndexed
                add("item\t$id\t$id\t${def.name}\t${i + 1}\t$option\t0", Tile(0, 0))
            }
            def.equipmentMenu.forEachIndexed { i, option ->
                if (option.isNullOrBlank() || option.lowercase() in own || option == "null") return@forEachIndexed
                if (w.plugins.hasEquipmentOption(id, i + 1)) return@forEachIndexed
                add("worn\t$id\t$id\t${def.name}\t${i + 1}\t$option\t0", Tile(0, 0))
            }
        }
    }
    val regions = a.flatMap { s -> s.split('-').map { it.toInt() }.let { (it.first()..it.last()).toList() } }
    var seen = 0
    for (region in regions) {
        val baseX = (region shr 8) shl 6
        val baseZ = (region and 0xFF) shl 6
        for (x in baseX until baseX + 64 step 8) for (z in baseZ until baseZ + 64 step 8) {
            val chunk = w.chunks.get(Tile(x, z), createIfNeeded = true) ?: continue
            for (obj in chunk.getEntities<GameObject>(EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)) {
                seen++
                val base = w.definitions.getNullable(ObjectDef::class.java, obj.id) ?: continue
                val forms = (listOf(obj.id) + base.transforms.orEmpty().filter { it > 0 }).distinct()
                for (form in forms) {
                    val def = w.definitions.getNullable(ObjectDef::class.java, form) ?: continue
                    def.options.forEachIndexed { i, option ->
                        if (option.isNullOrBlank() || option == "null") return@forEachIndexed
                        if (objects[obj.id]?.containsKey(i + 1) == true || objects[form]?.containsKey(i + 1) == true) return@forEachIndexed
                        add("obj\t${obj.id}\t$form\t${def.name}\t${i + 1}\t$option\t$region", obj.tile)
                    }
                }
            }
        }
    }
    for (npc in w.npcs.entries.filterNotNull()) {
        val def = w.definitions.getNullable(NpcDef::class.java, npc.id) ?: continue
        def.options.forEachIndexed { i, option ->
            if (option.isNullOrBlank() || option == "null" || option == "Attack") return@forEachIndexed
            if (npcs[npc.id]?.containsKey(i + 1) == true) return@forEachIndexed
            add("npc\t${npc.id}\t${npc.id}\t${def.name}\t${i + 1}\t$option\t0", npc.spawnTile)
        }
    }
    val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/options-$stamp.tsv"))
    f.parentFile.mkdirs()
    f.writeText("kind\tid\tform\tname\topt\toption\tregion\tcount\ttile\n" + found.entries.joinToString("\n") { (k, v) -> "$k\t${v.first}\t${v.second.x},${v.second.z},${v.second.height}" } + "\n")
    "OPTDUMP $seen objects on ${regions.size} squares, ${found.size} rows -> $f"
}
