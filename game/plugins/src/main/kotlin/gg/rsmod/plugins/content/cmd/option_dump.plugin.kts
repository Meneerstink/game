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

/**
 * TESTPLAN-3012 (30-12): `optall <region|region-region> ...` / `optall items` / `optall npcs` / `optall buttons` -> C:/RSPS/bugs/optall-<stamp>.tsv: every option, also the
 * answered ones, with WHAT answers it. For an object that is asked per placement: its own code, the stair/ladder table, the generic ladder route, the
 * fairy ring dial, the "not in OSRS" line, or nothing ("none"). A placement of a multi-form object is judged on its base form and on every form.
 */
gg.rsmod.game.CommandServerCommands.handlers["optall"] = { w, a ->
    val out = LinkedHashMap<String, Pair<Int, Tile>>()
    fun add(key: String, tile: Tile) { out[key] = ((out[key]?.first ?: 0) + 1) to (out[key]?.second ?: tile) }
    val teleports = gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
    val ladders = gg.rsmod.plugins.content.mechanics.ladders.GenericLadders
    val closed = gg.rsmod.plugins.content.mechanics.objteleports.UnavailableAreas

    fun answer(obj: GameObject, form: Int, def: ObjectDef, opt: Int, option: String): String {
        if (opt in w.plugins.boundObjectOptions(obj.id) || opt in w.plugins.boundObjectOptions(form)) return "code"
        val ids = setOf(form, obj.id)
        if (teleports.find(obj.tile, ids, option) != null) return "table"
        val wanted = teleports.normalise(option)
        if (wanted == "climb" && (teleports.find(obj.tile, ids, "climb-up") != null || teleports.find(obj.tile, ids, "climb-down") != null)) return "table"
        if (closed.isUnavailable(ids, obj.tile.x, obj.tile.z, obj.tile.height)) return "closed"
        if (def.name.equals("Fairy ring", ignoreCase = true) && wanted == "use") return "fairy"
        if (ladders.isLadder(def)) {
            val directions = ladders.optionDirection(option)?.let { listOf(it) } ?: if (wanted == "climb") gg.rsmod.plugins.content.mechanics.ladders.GenericLadders.Direction.values().toList() else emptyList()
            val around = listOf(obj.tile, obj.tile.transform(1, 0), obj.tile.transform(-1, 0), obj.tile.transform(0, 1), obj.tile.transform(0, -1))
            if (directions.any { d -> around.any { ladders.destination(w, obj, it, d) != null } }) return "ladder"
        }
        // The object fallbacks (bank_booths, container_locs, objects_void, prayer_altar, prospect): the same rules, asked without a player.
        val name = def.name.lowercase()
        val low = option.lowercase()
        val containers = gg.rsmod.plugins.content.objs.ContainerLocs
        if ((name in setOf("bank booth", "bank chest", "bank counter") || (name == "counter" && def.options.any { it.equals("use-quickly", true) })) &&
            low in setOf("use", "use-quickly", "bank", "collect")) return "bank"
        if (low == "search" && (containers.searchNoun(def.name) != null || name == "hay bale" || name == "hay bales")) return "search"
        if (low == "open" && obj.id == form && containers.openForm(w.definitions, form) != null) return "search"
        if ((low == "shut" || low == "close") && obj.id == form && containers.closedForm(w.definitions, form) != null) return "search"
        if ((low == "pray" || low == "pray-at") && ("altar" in name || name == "shrine")) return "pray"
        if (low == "pick" && name == "nettles" || low == "prospect") return "code"
        return "none"
    }
    if ("items" in a) {
        for (id in 0 until w.definitions.getCount(ItemDef::class.java)) {
            val def = w.definitions.getNullable(ItemDef::class.java, id) ?: continue
            if (def.noted || def.isPlaceholder) continue
            def.inventoryMenu.forEachIndexed { i, option ->
                if (!option.isNullOrBlank() && option != "null") add("item\t$id\t$id\t${def.name}\t${i + 1}\t$option\t${if (w.plugins.hasItemOption(id, i + 1)) "code" else "none"}", Tile(0, 0))
            }
            def.equipmentMenu.forEachIndexed { i, option ->
                if (!option.isNullOrBlank() && option != "null") add("worn\t$id\t$id\t${def.name}\t${i + 1}\t$option\t${if (w.plugins.hasEquipmentOption(id, i + 1)) "code" else "none"}", Tile(0, 0))
            }
        }
    }
    // Offline half: tools/cache667/if667.py knows which components have an option or a target mask (work/run-3012n/knoppen23.py).
    if ("buttons" in a) {
        w.plugins.boundButtons().sorted().forEach { add("button\t${it shr 16}\t${it and 0xFFFF}", Tile(0, 0)) }
        w.plugins.boundTargetComponents().sorted().forEach { add("target\t${it shr 16}\t${it and 0xFFFF}", Tile(0, 0)) }
    }
    if ("npcs" in a) {
        for (npc in w.npcs.entries.filterNotNull()) {
            val base = w.definitions.getNullable(NpcDef::class.java, npc.id) ?: continue
            for (form in (listOf(npc.id) + base.transforms.orEmpty().filter { it > 0 }).distinct()) {
                val def = w.definitions.getNullable(NpcDef::class.java, form) ?: continue
                def.options.forEachIndexed { i, option ->
                    if (option.isNullOrBlank() || option == "null" || option == "Attack") return@forEachIndexed
                    val bound = i + 1 in w.plugins.boundNpcOptions(npc.id) || i + 1 in w.plugins.boundNpcOptions(form)
                    add("npc\t${npc.id}\t$form\t${def.name}\t${i + 1}\t$option\t${if (bound) "code" else "none"}", npc.spawnTile)
                }
            }
        }
    }
    var seen = 0
    for (region in a.filter { it[0].isDigit() }.flatMap { s -> s.split('-').map { it.toInt() }.let { (it.first()..it.last()).toList() } }) {
        val baseX = (region shr 8) shl 6
        val baseZ = (region and 0xFF) shl 6
        for (x in baseX until baseX + 64 step 8) for (z in baseZ until baseZ + 64 step 8) {
            val chunk = w.chunks.get(Tile(x, z), createIfNeeded = true) ?: continue
            for (obj in chunk.getEntities<GameObject>(EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)) {
                seen++
                val base = w.definitions.getNullable(ObjectDef::class.java, obj.id) ?: continue
                for (form in (listOf(obj.id) + base.transforms.orEmpty().filter { it > 0 }).distinct()) {
                    val def = w.definitions.getNullable(ObjectDef::class.java, form) ?: continue
                    def.options.forEachIndexed { i, option ->
                        if (option.isNullOrBlank() || option == "null") return@forEachIndexed
                        add("obj\t${obj.id}\t$form\t${def.name}\t${i + 1}\t$option\t${answer(obj, form, def, i + 1, option)}", obj.tile)
                    }
                }
            }
        }
    }
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/optall-${java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.tsv"))
    f.parentFile.mkdirs()
    f.writeText("kind\tid\tform\tname\topt\toption\tanswer\tcount\ttile\n" + out.entries.joinToString("\n") { (k, v) -> "$k\t${v.first}\t${v.second.x},${v.second.z},${v.second.height}" } + "\n")
    "OPTALL $seen objects, ${out.size} rows -> $f"
}

/**
 * QUESTHELPER-PIJL (1-1-2027): `waydump <region|region-region> ...` -> C:/RSPS/bugs/ways-<stamp>.tsv: every placement of a climbing or entering loc that
 * is answered by code of its own, so neither the stair table nor the ladder rule knows where it leads. Bots click these once; what they find is
 * data/cfg/quest_ways.tsv (QuestRoute).
 */
gg.rsmod.game.CommandServerCommands.handlers["waydump"] = { w, a ->
    val moves =
        setOf("climb", "climb-up", "climb-down", "climb up", "climb down", "walk-up", "walk-down", "go-up", "go-down", "ascend", "descend", "enter", "exit", "leave", "crawl-down", "crawl-through", "squeeze-through", "go-through", "pass-through")
    val rows = LinkedHashSet<String>()
    for (region in a.flatMap { s -> s.split('-').map { it.toInt() }.let { (it.first()..it.last()).toList() } }) {
        val baseX = (region shr 8) shl 6
        val baseZ = (region and 0xFF) shl 6
        for (x in baseX until baseX + 64 step 8) for (z in baseZ until baseZ + 64 step 8) {
            val chunk = w.chunks.get(Tile(x, z), createIfNeeded = true) ?: continue
            for (obj in chunk.getEntities<GameObject>(EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)) {
                val def = w.definitions.getNullable(ObjectDef::class.java, obj.id) ?: continue
                def.options.forEachIndexed { i, option ->
                    if (option?.lowercase() in moves && (i + 1) in w.plugins.boundObjectOptions(obj.id)) {
                        rows += "${obj.id}\t${def.name}\t${i + 1}\t$option\t${obj.tile.x}\t${obj.tile.z}\t${obj.tile.height}\t${obj.type}\t${obj.rot}\t${def.getRotatedWidth(obj)}\t${def.getRotatedLength(obj)}"
                    }
                }
            }
        }
    }
    val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/ways-$stamp.tsv"))
    f.parentFile.mkdirs()
    f.writeText(rows.joinToString("\n") + "\n")
    "WAYDUMP ${rows.size} rows -> $f"
}
