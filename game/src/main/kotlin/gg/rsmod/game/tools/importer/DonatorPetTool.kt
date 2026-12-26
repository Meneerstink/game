package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * DONATOR-DINGEN 01-03 (night run 2026-12-24): eight new pets made from npcs this cache already has - the six Barrows brothers,
 * a goblin and a sheep. Per pet: a small follower copy of the npc (Pick-up, follower flag, scaled down), its "Upgraded" copy
 * (Store), an inventory item whose icon is the npc's own models merged into one mesh, and the item's "Upgraded" copy.
 *
 * Verbs:
 *  - `build [--apply]`  - items (+ merged meshes) through [ImportBatchOrchestrator], then the 16 npcs on free ids at the end of the
 *    cache, then the rows in pets_667.tsv / pet_upgrades.tsv / pet_item_upgrades.tsv. Safe to run again: what exists is kept.
 *  - `icon [--apply] [--see-through]` - rewrites the merged icon meshes of the items (same model ids) from the npc models, textures and
 *    all ([TexturedMesh667]); run it after `build`, whose own [merge] has no textures.
 *  - `options [--apply]` - rewrites the menu options of the pet npcs that exist (nothing else of them).
 *  - `camera [--apply]` - rewrites the icon camera (item ops 4-8) of the 16 items from [PETS] (tuning after a screenshot).
 *
 * NOTE: these rows sit AFTER the range [BurdenTrinketTool] numbers by index (npcs 14672.., items 24237..); that tool's `npcs` /
 * `items` verbs refuse to renumber, they must not be "fixed" to cover these eight.
 */
object DonatorPetTool {
    class Pet(
        val key: String,
        val name: String,
        val sourceNpc: Int,
        /** NPCType resize (ops 97/98), 128 = the source npc's own size. */
        val scale: Int,
        val zoom: Int,
        val xan: Int = 60,
        val yan: Int = 1900,
        val xof: Int = 0,
        val yof: Int = 0,
        /** Item opcode 113 (extra light on the icon, signed byte); 0 = none. The Barrows ghosts are dark without it. */
        val ambient: Int = 0,
        /**
         * BARROWS-PETS-2512: the chat head of a pet whose source npc has none (without one the pet had no Talk-to, so nobody could reach
         * its conversations): the brother's own helmet as a player wears it in a dialogue - item opcode 90 (male head) and the item's
         * recolours, read from the 667 cache 2026-12-25 (items 4708, 4716, 4724, 4732, 4745, 4753). -1 = none.
         */
        val headModel: Int = -1,
        val headRecolours: Map<Int, Int> = emptyMap(),
    ) {
        /**
         * BARROWS-PETS-2 (owner 2026-12-26: they fight players, so players fight them back): the brothers have an Attack option - without
         * it another player could only reach them with a spell. The server refuses it on your own pet and where the owners may not fight.
         */
        val fights: Boolean get() = sourceNpc in 2025..2030
    }

    /**
     * BARROWS-HOOFD-2612: the face inside Verac's closed helmet (skin, mouth, teeth, eyes) in the helmet's own dark colour 0x2992: his chin
     * came through the visor as a pink line. Nothing of that face belongs in sight.
     */
    val VERAC_FACE: Map<Int, Int> = listOf(0x11C6, 0x0994, 0x0540, 0x189C, 0x2856, 0x2844, 0x947F, 0x053C, 0x950B).associateWith { 0x2992 }

    val PETS =
        listOf(
            Pet(
                "ahrim", "Lil' Ahrim", 2025, 80, 3450, ambient = 80, headModel = 38094,
                headRecolours = mapOf(0x2225 to 0x2910),
            ),
            Pet(
                "dharok", "Lil' Dharok", 2026, 80, 3600, ambient = 80, headModel = 39969,
                headRecolours = mapOf(0x289A to 0x2894, 0x2894 to 0x290C),
            ),
            Pet(
                "guthan", "Lil' Guthan", 2027, 80, 3450, ambient = 80, headModel = 39782,
                headRecolours = mapOf(0x289A to 0x2894, 0x1784 to 0x2B84),
            ),
            Pet(
                "karil", "Lil' Karil", 2028, 80, 3550, ambient = 80, headModel = 39872,
                headRecolours = mapOf(0x289A to 0x2894, 0x2894 to 0x2910, 0x2912 to 0x290C, 0x298E to 0x2A08, 0x2A0A to 0x2B84),
            ),
            Pet(
                "torag", "Lil' Torag", 2029, 80, 3450, ambient = 80, headModel = 39896,
                headRecolours = mapOf(0x289A to 0x2894, 0x1784 to 0x2B84),
            ),
            Pet(
                "verac", "Lil' Verac", 2030, 80, 3650, ambient = 80, headModel = 39735,
                headRecolours = mapOf(0x28AB to 0x2894, 0x28A3 to 0x2910, 0x289A to 0x290C, 0x2916 to 0x2A08, 0x2912 to 0x2B84, 0x298E to 0x2B82) + VERAC_FACE,
            ),
            Pet("goblin", "Pet goblin", 4261, 100, 2200),
            Pet("sheep", "Pet sheep", 43, 100, 1600),
        )

    const val CLASSIC_PETS_TABLE = BurdenTrinketTool.CLASSIC_PETS_TABLE
    const val UPGRADES_TABLE = BurdenTrinketTool.UPGRADES_TABLE
    const val ITEM_UPGRADES_TABLE = BurdenTrinketTool.ITEM_UPGRADES_TABLE
    private const val INDEX_ITEM = 19
    private const val INDEX_NPC = NpcOptionsTool.INDEX_NPC

    fun itemIdentity(pet: Pet) = "donator_pet:${pet.key}"

    fun upgradedItemIdentity(pet: Pet) = "donator_pet_upgraded:${pet.key}"

    class Segment(val opcode: Int, val start: Int, val end: Int)

    /** Every opcode of an NPCType definition with its byte range (terminator excluded); same table as [NpcRenameTool.rename]. */
    fun segments(bytes: ByteArray): List<Segment> {
        val out = ArrayList<Segment>()
        var pos = 0
        fun u8(): Int = bytes[pos++].toInt() and 0xFF
        fun skip(n: Int) {
            pos += n
        }
        fun str() {
            while (bytes[pos] != 0.toByte()) pos++
            pos++
        }
        while (true) {
            val start = pos
            val opcode = u8()
            if (opcode == 0) break
            when (opcode) {
                1 -> skip(u8() * 2)
                2 -> str()
                12 -> skip(1)
                in 30 until 35, in 150 until 155 -> str()
                40, 41 -> skip(u8() * 4)
                42 -> skip(u8())
                60, 160 -> skip(u8() * 2)
                241, 242 -> skip(u8() * 4)
                93, 99, 107, 109, 111, 141, 143, 158, 159, 162 -> {}
                95, 103 -> skip(2)
                97, 98, 102, 122, 123, 137, 138, 139, 142, 127 -> skip(2)
                100, 101, 125, 128, 140, 163, 165, 168, 119 -> skip(1)
                106, 118 -> {
                    skip(4)
                    if (opcode == 118) skip(2)
                    skip((u8() + 1) * 2)
                }
                113, 164, 155 -> skip(4)
                114, 115 -> skip(2)
                121 -> skip(u8() * 3)
                134 -> skip(9)
                135, 136 -> skip(3)
                249 -> {
                    val count = u8()
                    repeat(count) {
                        val isString = u8() == 1
                        skip(3)
                        if (isString) str() else skip(4)
                    }
                }
                else -> error("unknown NPCType opcode $opcode at offset $start")
            }
            out += Segment(opcode, start, pos)
        }
        check(pos == bytes.size) { "trailing ${bytes.size - pos} byte(s) after the terminator" }
        return out
    }

    private fun u16At(
        bytes: ByteArray,
        at: Int,
    ) = ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)

    /** The npc's body models (op 1). */
    fun models(npc: ByteArray): List<Int> {
        val s = segments(npc).firstOrNull { it.opcode == 1 } ?: return emptyList()
        val count = npc[s.start + 1].toInt() and 0xFF
        return List(count) { u16At(npc, s.start + 2 + it * 2) }
    }

    /** The npc's recolours (op 40): model colour -> shown colour. */
    fun recolours(npc: ByteArray): Map<Int, Int> {
        val s = segments(npc).firstOrNull { it.opcode == 40 } ?: return emptyMap()
        val count = npc[s.start + 1].toInt() and 0xFF
        return (0 until count).associate { u16At(npc, s.start + 2 + it * 4) to u16At(npc, s.start + 4 + it * 4) }
    }

    fun hasChathead(npc: ByteArray) = segments(npc).any { it.opcode == 60 || it.opcode == 242 }

    fun baseOptions(source: ByteArray): Array<String?> =
        if (hasChathead(source)) arrayOf("Talk-to", null, "Pick-up", null, null) else arrayOf(null, null, "Pick-up", null, null)

    /**
     * The follower: the source npc with the pet's name, no combat level, only the pet options, scaled to [Pet.scale] and flagged
     * as a follower (op 141) - everything else (models, colours, animations, size, chat head) is the source's own.
     */
    fun petNpcBytes(
        source: ByteArray,
        pet: Pet,
        /** The colours of the body models: opcode 40 recolours body and head alike, so a colour the body uses keeps its own look. */
        bodyColours: Set<Int> = emptySet(),
    ): ByteArray {
        val ownHead = pet.headModel >= 0 && !hasChathead(source)
        val options = if (ownHead) arrayOf("Talk-to", null, "Pick-up", null, null) else baseOptions(source)
        if (pet.fights) options[1] = "Attack"
        val renamed = NpcRenameTool.rename(NpcOptionsTool.withOptions(source, options), pet.name, newLevel = 0).renamed
        val out = ByteArrayOutputStream(renamed.size + 8)
        for (s in segments(renamed)) {
            if (s.opcode == 97 || s.opcode == 98 || s.opcode == 141) continue
            check(s.opcode != 106 && s.opcode != 118) { "npc ${pet.sourceNpc} has varbit transforms - a copy would turn into another npc" }
            out.write(renamed, s.start, s.end - s.start)
        }
        for (op in intArrayOf(97, 98)) {
            out.write(op)
            out.write((pet.scale ushr 8) and 0xFF)
            out.write(pet.scale and 0xFF)
        }
        if (ownHead) {
            require(pet.headModel <= 0xFFFF && recolours(source).isEmpty()) { "${pet.name}: head model ${pet.headModel} / a source with recolours" }
            fun u16(v: Int) {
                out.write((v ushr 8) and 0xFF)
                out.write(v and 0xFF)
            }
            val colours = pet.headRecolours.filterKeys { it !in bodyColours }
            if (colours.isNotEmpty()) {
                out.write(40)
                out.write(colours.size)
                colours.forEach { (from, to) ->
                    u16(from)
                    u16(to)
                }
            }
            out.write(60)
            out.write(1)
            u16(pet.headModel)
        }
        out.write(141)
        out.write(0)
        return out.toByteArray()
    }

    fun upgradedNpcBytes(
        petNpc: ByteArray,
        pet: Pet,
    ): ByteArray {
        val options = BurdenTrinketTool.upgradedOptions(baseOptions(petNpc).toList())
        // The server attacks on option 2 only (OpNpc2Handler), so Store moves to the free place after Pick-up.
        if (pet.fights) {
            options[1] = "Attack"
            options[3] = "Store"
        }
        return NpcRenameTool.rename(NpcOptionsTool.withOptions(petNpc, options), "Upgraded ${pet.name}").renamed
    }

    /**
     * The npc's models as one untextured version-13 mesh (the 667 encoder writes no complex texture mappings, and every source
     * model has them): vertices in fine units, per-face priorities, colours with the npc's recolours applied. Face alpha is dropped: the
     * mesh is only the inventory icon, and a see-through ghost (the Barrows brothers) draws there as a dark blot.
     */
    fun merge(
        parts: List<ModelData>,
        recolours: Map<Int, Int>,
    ): ModelData {
        val out = ModelData(parts.sumOf { it.vertexCount }, parts.sumOf { it.faceCount }, 0)
        out.version = 13
        val priority = ByteArray(out.faceCount)
        val shading = ByteArray(out.faceCount)
        var v = 0
        var f = 0
        for (mesh in parts) {
            val scale = if (mesh.version < 13) 4 else 1
            for (i in 0 until mesh.vertexCount) {
                out.vertexX[v + i] = mesh.vertexX[i] * scale
                out.vertexY[v + i] = mesh.vertexY[i] * scale
                out.vertexZ[v + i] = mesh.vertexZ[i] * scale
            }
            for (i in 0 until mesh.faceCount) {
                out.faceA[f + i] = mesh.faceA[i] + v
                out.faceB[f + i] = mesh.faceB[i] + v
                out.faceC[f + i] = mesh.faceC[i] + v
                val colour = mesh.faceColour[i].toInt() and 0xFFFF
                out.faceColour[f + i] = (recolours[colour] ?: colour).toShort()
                priority[f + i] = mesh.facePriority?.get(i) ?: mesh.globalPriority
                shading[f + i] = mesh.shadingType?.get(i) ?: 0
            }
            v += mesh.vertexCount
            f += mesh.faceCount
        }
        out.facePriority = priority
        if (parts.any { it.shadingType != null }) out.shadingType = shading
        return out
    }

    fun itemBytes(
        pet: Pet,
        name: String,
        model: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun u8(v: Int) = out.write(v and 0xFF)
        fun u16(v: Int) {
            u8(v ushr 8)
            u8(v)
        }
        // A model id above 0xFFFF does not fit opcode 1's u16: the 78 client's wide opcode 240 (g1 target opcode + g4 id) sets it.
        if (ModelArchive.isWide(model)) {
            require(model <= ModelArchive.MAX_MODEL_ID) { "model $model past ${ModelArchive.MAX_MODEL_ID}" }
            u8(ModelArchive.OBJ_WIDE_MODEL); u8(1); u16(model ushr 16); u16(model)
        } else {
            u8(1); u16(model)
        }
        u8(2)
        out.write(name.toByteArray(Charsets.ISO_8859_1))
        u8(0)
        u8(4); u16(pet.zoom)
        u8(5); u16(pet.xan)
        u8(6); u16(pet.yan)
        u8(7); u16(pet.xof and 0xFFFF)
        u8(8); u16(pet.yof and 0xFFFF)
        u8(12); u16(0); u16(1)
        u8(16)
        u8(0)
        return withAmbient(out.toByteArray(), pet.ambient)
    }

    /** [item] with opcode 113 set to [ambient] (0 = no opcode); [item] must not carry the opcode yet. */
    fun withAmbient(
        item: ByteArray,
        ambient: Int,
    ): ByteArray {
        if (ambient == 0) return item
        require(ambient in -128..127 && item.last().toInt() == 0) { "ambient $ambient / item without terminator" }
        return item.copyOf(item.size - 1) + byteArrayOf(113, ambient.toByte(), 0)
    }

    private fun rows(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }

    private fun appendRow(
        path: String,
        row: String,
    ) {
        val file = File(path)
        val text = file.readText()
        if (text.lines().any { it == row }) return
        file.writeText(text + (if (text.endsWith("\n")) "" else "\n") + row + "\n")
    }

    private fun commit(
        mutations: List<CacheMutation>,
        apply: Boolean,
        what: String,
    ): Boolean {
        if (mutations.isEmpty()) {
            println("$what: NOTHING_TO_DO")
            return true
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("$what: DRY_RUN transaction=${transaction.id} mutations=${mutations.size}")
            return false
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("$what: APPLIED transaction=${applied.transactionId} writes=${applied.applied} VERIFY_OK")
        return true
    }

    private fun dims(m: ModelData): String {
        val s = if (m.version < 13) 4 else 1
        fun span(a: IntArray) = if (a.isEmpty()) 0 else (a.max() - a.min()) * s
        return "x=${span(m.vertexX)} y=${span(m.vertexY)} z=${span(m.vertexZ)}"
    }

    private fun build(apply: Boolean) {
        val targets = OsrsItemImportTool.TARGETS
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val sources = HashMap<String, ByteArray>()
        val meshes = HashMap<String, ByteArray>()
        val direct = HashMap<String, Int>()
        val bodyColours = HashMap<String, Set<Int>>()
        var library = CacheLibrary(targets[0])
        try {
            for (pet in PETS) {
                val npc = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                sources[pet.key] = npc
                val ids = models(npc)
                val recol = recolours(npc)
                check(ids.isNotEmpty()) { "npc ${pet.sourceNpc} has no models" }
                if (pet.headModel >= 0) {
                    fun colours(model: Int) =
                        Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }, geometryOnly = true)
                            .let { m -> (0 until m.faceCount).map { m.faceColour[it].toInt() and 0xFFFF }.toSet() }
                    val body = ids.flatMap { colours(it) }.toSet()
                    bodyColours[pet.key] = body
                    val head = colours(pet.headModel)
                    println("HEAD ${pet.name}: model ${pet.headModel}, recoloured ${pet.headRecolours.keys.count { it in head && it !in body }}, " +
                        "left as they are because the body has them ${pet.headRecolours.keys.filter { it in head && it in body }.map { "0x%04X".format(it) }}")
                }
                if (ids.size == 1 && recol.isEmpty()) {
                    // One model and no recolour: the item shows the npc's own model, textures and all.
                    direct[pet.key] = ids[0]
                    val m = Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, ids[0])), geometryOnly = true)
                    println("MESH ${pet.name}: npc model ${ids[0]} used as it is (${dims(m)})")
                } else {
                    val parts = ids.map { Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, it)) { "model $it missing" }, geometryOnly = true) }
                    val merged = merge(parts, recol)
                    val bytes = Rev667ModelEncoder.encode(merged)
                    val differences = ModelConvertTool.compare(merged, Rev667ModelDecoder.decode(bytes))
                    check(differences.isEmpty()) { "${pet.name}: the merged mesh does not decode back: $differences" }
                    meshes[pet.key] = bytes
                    println("MESH ${pet.name}: models $ids recolours=${recol.size} -> vertices=${merged.vertexCount} faces=${merged.faceCount} bytes=${bytes.size} (${dims(merged)})")
                }
            }
        } finally {
            library.close()
        }

        // ---- items -------------------------------------------------------------------------------------------------------------
        val mapped = ImportBatchOrchestrator.readExistingMapping(assetMap).itemLocalIdBySourceIdentity
        val identities = PETS.flatMap { listOf(itemIdentity(it), upgradedItemIdentity(it)) }
        val itemIds = HashMap<String, Int>()
        val known = identities.filter { it in mapped }
        if (known.size == identities.size) {
            identities.forEach { itemIds[it] = mapped.getValue(it) }
            println("ITEMS: all 16 already imported (${itemIds.values.min()}..${itemIds.values.max()})")
        } else {
            check(known.isEmpty()) { "only part of the items is in the asset map: $known" }
            val census = ModelNamespaceCensusTool.census(targets[0], targets[1], assetMap)
            check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
            val candidates = OsrsItemImportTool.meshModelCandidates(census)
            val batch =
                PETS.flatMap { pet ->
                    val mesh = meshes[pet.key]?.let { ImportBatchOrchestrator.ModelSource("donator_pet_mesh:${pet.key}", "model", it) }
                    fun model(local: Map<String, Int>) = if (mesh != null) local.getValue(mesh.sourceIdentity) else direct.getValue(pet.key)
                    listOf(
                        ImportBatchOrchestrator.ItemSource(itemIdentity(pet), pet.name, listOfNotNull(mesh)) { local -> itemBytes(pet, pet.name, model(local)) },
                        ImportBatchOrchestrator.ItemSource(upgradedItemIdentity(pet), "Upgraded ${pet.name}", listOfNotNull(mesh)) { local ->
                            itemBytes(pet, "Upgraded ${pet.name}", model(local))
                        },
                    )
                }
            val result =
                ImportBatchOrchestrator.orchestrate(
                    targets = targets,
                    batch = batch,
                    assetMapFile = assetMap,
                    modelSafeFreeStart = census.safeFreeRange.first,
                    modelSafeFreeEnd = census.safeFreeRange.last,
                    apply = apply,
                    modelCandidates = candidates,
                ) { plan ->
                    plan.items.forEach {
                        itemIds[it.source.sourceIdentity] = it.localId
                        println("PLAN item ${it.localId} '${it.source.name}' models=${it.models.map { m -> m.localId }} bytes=${it.bytes.size}")
                    }
                }
            println("ITEMS: transaction ${result.transactionId} applied=${result.applyResult != null} finalized=${result.newlyFinalized.size}")
        }

        // ---- npcs --------------------------------------------------------------------------------------------------------------
        val classicRows = rows(CLASSIC_PETS_TABLE)
        val upgradeRows = rows(UPGRADES_TABLE)
        val mutations = ArrayList<CacheMutation>()
        val npcIds = HashMap<String, Pair<Int, Int>>()
        library = CacheLibrary(targets[0])
        try {
            var highest = -1
            for (id in 0 until 40_000) if (library.data(INDEX_NPC, id ushr 7, id and 0x7F) != null) highest = id
            var free = highest + 1
            println("NPCS: highest npc in the cache = $highest")
            for (pet in PETS) {
                val petBytes = petNpcBytes(sources.getValue(pet.key), pet, bodyColours[pet.key].orEmpty())
                val upBytes = upgradedNpcBytes(petBytes, pet)
                val knownNpc = classicRows.firstOrNull { it[0] == pet.name }?.get(2)?.trim()?.toInt()
                val knownUp = knownNpc?.let { base -> upgradeRows.firstOrNull { it[0].trim().toInt() == base }?.get(1)?.trim()?.toInt() }
                val petId = knownNpc ?: free++
                val upId = knownUp ?: free++
                npcIds[pet.key] = petId to upId
                for ((id, bytes, name) in listOf(Triple(petId, petBytes, pet.name), Triple(upId, upBytes, "Upgraded ${pet.name}"))) {
                    val def = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(bytes)) }
                    check(def.name == name && def.transforms == null && def.combatLevel <= 0) { "npc $id '$name' decodes as '${def.name}' level ${def.combatLevel}" }
                    check(def.options.any { it.equals("Pick-up", ignoreCase = true) }) { "npc $id '$name' has no Pick-up: ${def.options.toList()}" }
                    val current = library.data(INDEX_NPC, id ushr 7, id and 0x7F)
                    when {
                        current == null ->
                            mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "DONATOR-DINGEN npc $id = $name (from ${pet.sourceNpc})")
                        current.contentEquals(bytes) -> {}
                        else -> {
                            // Only a pet this tool made itself may be rewritten (a new scale).
                            check(id == knownNpc || id == knownUp) { "npc $id is taken by other content - refusing to overwrite" }
                            mutations +=
                                CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "DONATOR-DINGEN npc $id = $name (rewritten)", CacheItemProbeTool.sha1(current))
                        }
                    }
                    println("PLAN npc $id '$name' options=${def.options.toList().take(5)} size=${def.size} bytes=${bytes.size}")
                }
            }
        } finally {
            library.close()
        }
        val written = commit(mutations, apply, "NPCS")
        if (!apply || !written) return

        // ---- tables ------------------------------------------------------------------------------------------------------------
        for (pet in PETS) {
            val item = itemIds.getValue(itemIdentity(pet))
            val upItem = itemIds.getValue(upgradedItemIdentity(pet))
            val (npc, upNpc) = npcIds.getValue(pet.key)
            appendRow(CLASSIC_PETS_TABLE, "${pet.name}\t$item\t$npc")
            appendRow(UPGRADES_TABLE, "$npc\t$upNpc\tUpgraded ${pet.name}")
            appendRow(ITEM_UPGRADES_TABLE, "$item\t$upItem\tUpgraded ${pet.name}")
            println("PET ${pet.name}: item $item / $upItem, npc $npc / $upNpc")
        }
        println("TABLES written: $CLASSIC_PETS_TABLE, $UPGRADES_TABLE, $ITEM_UPGRADES_TABLE")
    }

    /** Rewrites the options of the fighting pets' npcs in place: Attack for the brothers ([Pet.fights]). */
    private fun options(apply: Boolean) {
        val classicRows = rows(CLASSIC_PETS_TABLE)
        val upgradeRows = rows(UPGRADES_TABLE)
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS.filter { it.fights }) {
                val npc = classicRows.first { it[0] == pet.name }[2].trim().toInt()
                val upgraded = upgradeRows.first { it[0].trim().toInt() == npc }[1].trim().toInt()
                for ((id, options) in listOf(npc to arrayOf("Talk-to", "Attack", "Pick-up", null, null), upgraded to arrayOf("Talk-to", "Attack", "Pick-up", "Store", null))) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    check(before.name.endsWith(pet.name)) { "npc $id is '${before.name}', not ${pet.name}" }
                    val next = NpcOptionsTool.withOptions(current, options)
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name == before.name && after.size == before.size) { "npc $id does not decode back" }
                    println("PLAN npc $id '${before.name}' ${before.options.toList().take(5)} -> ${after.options.toList().take(5)}")
                    if (!next.contentEquals(current)) {
                        mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "BARROWS-PETS-2 npc $id options", CacheItemProbeTool.sha1(current))
                    }
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "OPTIONS")
    }

    /** Rewrites the icon camera of the 16 items from [PETS]. */
    private fun camera(apply: Boolean) {
        val mapped = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).itemLocalIdBySourceIdentity
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS) {
                for (identity in listOf(itemIdentity(pet), upgradedItemIdentity(pet))) {
                    val id = requireNotNull(mapped[identity]) { "$identity is not imported yet - run build first" }
                    val current = requireNotNull(library.data(INDEX_ITEM, id ushr 8, id and 0xFF)) { "item $id missing" }
                    val next =
                        withAmbient(
                            ItemDefCodec.cloneWithOverrides(
                                current,
                                emptyMap(),
                                shortOverrides = mapOf(4 to pet.zoom, 5 to pet.xan, 6 to pet.yan, 7 to (pet.xof and 0xFFFF), 8 to (pet.yof and 0xFFFF)),
                                removedOpcodes = setOf(113),
                            ),
                            pet.ambient,
                        )
                    if (next.contentEquals(current)) continue
                    println("PLAN item $id '${ItemDefCodec.readName(current)}' camera zoom=${pet.zoom} xan=${pet.xan} yan=${pet.yan} xof=${pet.xof} yof=${pet.yof} ambient=${pet.ambient}")
                    mutations += CacheMutation(INDEX_ITEM, id ushr 8, id and 0xFF, next, "DONATOR-DINGEN item $id icon camera", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "CAMERA")
    }

    /** Rewrites the merged icon meshes in place (the model id comes from the item's wide model opcode). */
    private fun icon(
        apply: Boolean,
        seeThrough: Boolean,
    ) {
        val mapped = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).itemLocalIdBySourceIdentity
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS.filter { it.fights }) {
                val npc = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                val ids = models(npc)
                val recol = recolours(npc)
                if (ids.size == 1 && recol.isEmpty()) continue
                val item = requireNotNull(mapped[itemIdentity(pet)]) { "${pet.name} is not imported yet - run build first" }
                val def = requireNotNull(library.data(INDEX_ITEM, item ushr 8, item and 0xFF)) { "item $item missing" }
                check((def[0].toInt() and 0xFF) == ModelArchive.OBJ_WIDE_MODEL && def[1].toInt() == 1) { "item $item does not start with a wide model" }
                val model = (1..4).fold(0) { acc, i -> (acc shl 8) or (def[1 + i].toInt() and 0xFF) }
                val current = requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }
                // BARROWS-PETS-2 (owner 2026-12-26: "de originele maar hogere kwaliteit"): with the npc's own textures; see-through only on request.
                check(recol.isEmpty()) { "${pet.name}: a textured merge keeps the model's own colours" }
                val parts =
                    ids.map { id ->
                        val source = requireNotNull(ModelArchive.read(library, id)) { "model $id missing" }
                        TexturedMesh667.decode(source).also { part ->
                            check(TexturedMesh667.decode(part.encode()).sameAs(part)) { "model $id does not survive a round trip" }
                        }
                    }
                val merged = TexturedMesh667.merge(parts, opaque = !seeThrough)
                val bytes = merged.encode()
                check(TexturedMesh667.decode(bytes).sameAs(merged)) { "${pet.name}: the merged mesh does not decode back" }
                println("MESH ${pet.name}: ${merged.vertices.size} vertices, ${merged.faces.size} faces, ${merged.spaces.size} texture spaces")
                if (bytes.contentEquals(current)) continue
                println("PLAN model $model (${pet.name}, item $item) ${current.size} -> ${bytes.size} bytes")
                mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "DONATOR-DINGEN icon mesh $model (${pet.name})", CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "ICON")
    }

    @JvmStatic
    fun main(args: Array<String>) {
        when (args.getOrNull(0)) {
            "build" -> build("--apply" in args)
            "options" -> options("--apply" in args)
            "camera" -> camera("--apply" in args)
            "icon" -> icon("--apply" in args, "--see-through" in args)
            else -> error("Usage: build [--apply] | options [--apply] | camera [--apply] | icon [--apply] [--see-through]")
        }
    }
}
