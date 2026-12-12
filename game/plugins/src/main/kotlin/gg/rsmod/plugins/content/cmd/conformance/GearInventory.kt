package gg.rsmod.plugins.content.cmd.conformance

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.tools.importer.ModernItemDef
import gg.rsmod.game.tools.importer.OsrsEquipmentStatsAudit as Audit
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import java.io.File
import java.util.Locale

/** Read-only census of the running server's definitions; inventory presence, identity and test evidence are separate. */
internal object GearInventory {
    private val slots = mapOf(0 to "head", 1 to "cape", 2 to "neck", 3 to "weapon", 4 to "body", 5 to "offhand",
        7 to "legs", 9 to "hands", 10 to "feet", 12 to "ring", 13 to "ammo")
    private val wearOptions = setOf("wear", "wield", "equip", "hold")
    private val suffix = Regex("""\s*\(([^()]*)\)$""")
    private val stateSuffix = Regex("""(?i)\s+(?:0|25|50|75|100|inactive|broken|uncharged|empty|degraded|full)$""")
    private val gearEntry = Regex("""^item (\d+) \d+""")
    private val fieldBreak = Regex("""[\t\r\n]""")
    private val gearFamilyPatterns = mapOf(
        "Blowpipes" to Regex("blowpipe"), "Serpentine helm" to Regex("serpentine helm|magma helm|tanzanite helm"),
        "Moon sets" to Regex("(eclipse|blood|blue) moon|eclipse atlatl|atlatl dart|dual macuahuitl"),
        "Barrows" to Regex("ahrim|dharok|guthan|karil|torag|verac"),
        "Venator" to Regex("venator bow"), "Powered staves" to Regex("trident of|sanguinesti|tumeken.s shadow|warp(ed)? sceptre"),
        "Enchanted bolts" to Regex("\\bbolts?\\s*\\(e\\)"),
        "Void" to Regex("void knight|void (ranger|mage|melee)|elite void"), "Crystal" to Regex("crystal (bow|shield|helm|body|legs|armour)|bow of faerdhinen"),
        "Dragon hunter" to Regex("dragon hunter"), "Ancient sceptres" to Regex("ancient sceptre"),
        "Slayer helmets" to Regex("slayer helmet"), "Defenders" to Regex("defender"), "Quivers" to Regex("quiver"),
        "Ava's devices" to Regex("ava's (attractor|accumulator|assembler|device)"),
        "Darts" to Regex("\\bdart\\b"), "Arrows" to Regex("\\barrow\\b"), "Bolts" to Regex("\\bbolts?\\b"),
    )
    private val priorEvidence = mapOf(
        Items.SCORCHING_BOW to "combat-20261212-160827: Scorching Shackles",
        Items.ABYSSAL_TENTACLE to "equipment-20261212-155806: Abyssal tentacle",
        Items.ADAMANT_PLATEBODY to "equipment-20261212-160218: Adamant platebody",
    )

    private data class Source(val version: String, val defs: Map<Int, ModernItemDef>, val undecodable: List<Int>)
    private data class Match(val verdict: String, val detail: String, val def: ModernItemDef? = null, val source: String? = null, val mappedId: Int? = null)

    internal data class Row(
        val id: Int,
        val name: String,
        val osrsId: Int?,
        val version: String?,
        val identityEvidence: String,
        val slot: String?,
        val slotId: Int?,
        val style: String,
        val family: String,
        val variant: String,
        val localBase: Int?,
        val wearability: String,
        val availability: String,
        val sourceDef: ModernItemDef?,
    )

    fun export(run: Conformance.Run, coverage: Map<Int, String> = emptyMap()): List<Row> {
        val yaml = Audit.loadYml().associateBy { it.path("id").asInt() }
        val mappingFile = File(RspsPaths.root("OSRS_IMPORT_MASTER.yml"))
        val importIds = Audit.importedMapping(mappingFile)
        val ledger = ObjectMapper(YAMLFactory()).readTree(mappingFile).path("roster").path("entries")
            .filter { it.path("local_item_id").isIntegralNumber }.associateBy { it.path("local_item_id").asInt() }
        val rosterIds = ledger.mapNotNull { (id, row) ->
            row.path("upstream_item_id").asInt(-1).takeIf { it >= 0 }?.let { id to it }
        }.toMap()
        val mapping = rosterIds + importIds
        val baseline = source("OpenRS2 2686 / build 240", "openrs2-2686/cache")
        val later = source("OpenRS2 2762 / build 242", "openrs2-2762/source/cache")
        val sources = listOf(baseline, later)
        val definitions = run.world.definitions
        val defs = definitions.getAllKeys(ItemDef::class.java)
            .mapNotNull { definitions.getNullable(ItemDef::class.java, it) }.associateBy(ItemDef::id)
        val selected = File(RspsPaths.data("cfg/osrs_gear_testlist.txt")).useLines { lines ->
            lines.mapNotNull { gearEntry.find(it)?.groupValues?.get(1)?.toInt() }.toSet()
        }
        val sourceGear = sources.flatMap { source ->
            source.defs.values.filter { Audit.osrsWearable(it) || it.wearPos1 >= 0 && !isTemplate(it) && it.name != "null" }
        }
        val byName = sourceGear.groupBy { nameKey(it.name) }
        val sourceNames = byName.keys.mapTo(HashSet(), ::baseName)
        val templates = sources.flatMap { source ->
            source.defs.values.mapNotNull { def ->
                when {
                    def.notedTemplate >= 0 -> ("NOTED" to def.notedId) to (source.version to def)
                    def.placeholderTemplateId >= 0 -> ("PLACEHOLDER" to def.placeholderId) to (source.version to def)
                    else -> null
                }
            }
        }.groupBy({ it.first }, { it.second })

        val seed = defs.values.filter { def ->
            val equipment = yaml[def.id]?.path("equipment")
            def.equipSlot >= 0 || wears(def) || equipment?.has("equip_slot") == true || def.id in selected ||
                mapping[def.id]?.let { id -> sources.any { it.defs[id]?.let(Audit::osrsWearable) == true } } == true
        }.mapTo(mutableSetOf(), ItemDef::id)
        val localNames = seed.mapNotNull { defs[it]?.name?.let(::baseName) }.toSet()
        for (def in defs.values) {
            val name = nameKey(def.name)
            val base = baseName(name)
            if (base != name && base in localNames && (def.maleWornModel >= 0 || def.id in mapping || base in sourceNames)) {
                seed += def.id
            }
        }
        val roster = defs.values.filter { it.id in seed || linkedBase(it) in seed }.sortedBy(ItemDef::id)
        val wikiFile = File(RspsPaths.root("reference/weapons/osrs_weapons.json"))
        val wiki = if (wikiFile.isFile) ObjectMapper().readTree(wikiFile).path("weapons").associateBy { nameKey(it.path("name").asText()) } else emptyMap()
        val matches = mutableMapOf<Int, Match>()
        fun match(def: ItemDef): Match = matches.getOrPut(def.id) {
            val equipment = yaml[def.id]?.path("equipment")?.takeUnless { it.isMissingNode || it.isNull }
            val base = linkedBase(def)?.let(defs::get)?.takeUnless { linkedBase(it) != null }
            val slot = def.equipSlot.takeIf { it >= 0 } ?: base?.equipSlot?.takeIf { it >= 0 }
                ?: equipment?.get("equip_slot")?.asInt()
            resolve(def, slot, equipment?.let(Audit::localStats), mapping[def.id], sources, byName, templates, base?.let(::match))
        }
        val storeSources = StoreCatalogue.Shop.values().flatMap { shop ->
            StoreCatalogue.entries(shop)
                .filter { it.kind != StoreCatalogue.Kind.UNLOCK && it.stock > 0 }
                .map { it.purchaseItem to "${shop.title} catalogue, stock=${it.stock}" }
        }.groupBy({ it.first }, { it.second })
        val rows = ArrayList<Row>(roster.size)
        val totals = sortedMapOf<String, Int>()
        val families = sortedMapOf<String, MutableMap<String, Int>>()
        File(run.dir, "gear-inventory.tsv").bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine(tsv("local_id", "name", "osrs_id", "osrs_name", "source_version", "identity", "identity_evidence",
                "slot", "slot_id", "style", "family", "variant", "local_base_id", "wear_option", "wearability",
                "availability", "spawn_blocked", "import_status", "import_evidence", "items_yml_slot", "osrsgear_selection", "effect_reference", "test_coverage",
                "acquisition_status", "acquisition_evidence"))
            for (def in roster) {
                val yamlSlot = yaml[def.id]?.path("equipment")?.get("equip_slot")?.asInt()
                val base = linkedBase(def)?.let(defs::get)
                val slot = def.equipSlot.takeIf { it >= 0 } ?: base?.equipSlot?.takeIf { it >= 0 } ?: yamlSlot
                val match = match(def)
                val ledgerEntry = ledger[def.id]
                val variant = variant(def, match.def, ledgerEntry?.path("variant")?.asText()?.takeIf(String::isNotBlank))
                val name = nameKey(base?.name ?: def.name)
                val family = gearFamilyPatterns.entries.firstOrNull { it.value.containsMatchIn(name) }?.key
                    ?: slots[slot]?.replaceFirstChar { it.uppercase() } ?: "Other"
                val blocked = RemovedItems.blocksSpawn(def) || base?.let(RemovedItems::blocksSpawn) == true
                val availability = when {
                    blocked -> "SPAWN_BLOCKED"
                    def.isPlaceholder -> "PLACEHOLDER"
                    def.noted -> "NOTED"
                    def.lendTemplateId >= 0 || match.def?.let(Audit::isCopyDefinition) == true -> "RESTRICTED_COPY"
                    ledgerEntry?.path("status")?.asText() == "BLOCKED" -> "IMPORT_BLOCKED_ACQUISITION_UNVERIFIED"
                    else -> "LOADED_ACQUISITION_UNVERIFIED"
                }
                val wearability = when {
                    base != null -> "TEMPLATE"
                    wears(def) && def.equipSlot >= 0 -> "EQUIP_CANDIDATE"
                    wears(def) -> "OPTION_WITHOUT_SLOT"
                    else -> "NO_WEAR_OPTION"
                }
                val acquisition = storeSources[def.id].orEmpty()
                val acquisitionState = when {
                    availability == "PLACEHOLDER" -> "NVT"
                    acquisition.isNotEmpty() -> "CONFIGURED_ROUTE"
                    else -> "NOT_TESTED"
                }
                val test = coverage[def.id] ?: priorEvidence[def.id] ?: "NOT_TESTED"
                val ref = match.def?.takeIf { match.verdict == "SOURCED" && variant != "MINIGAME_COPY" }
                    ?.let { EquipmentReferences.resolve(def.id, it.name, wiki) }
                val special = ref?.path("special")?.takeUnless { it.isMissingNode || it.isNull }
                val effect = when {
                    def.id == Items.TOXIC_BLOWPIPE -> "Venom; internal darts/scales; Toxic Siphon (OSRS Wiki: Toxic blowpipe)"
                    def.id == Items.SERPENTINE_HELM -> "Venom/poison immunity; NPC venom synergy (OSRS Wiki: Serpentine helm)"
                    special != null -> special.toString()
                    else -> ""
                }
                val localName = def.name.takeUnless { it.isBlank() || it == "null" }
                    ?: base?.name?.takeUnless { it.isBlank() || it == "null" }?.let { "$it ($variant)" }
                    ?: ledgerEntry?.path("name")?.asText()?.takeIf(String::isNotBlank)
                    ?: def.name
                val combatStyle = style(base ?: def, slot)
                out.appendLine(tsv(def.id, localName, match.def?.id ?: match.mappedId, match.def?.name, match.source, match.verdict,
                    match.detail, slots[slot], slot, combatStyle, family, variant, base?.id, wearOption(def), wearability, availability,
                    blocked, ledgerEntry?.path("status")?.asText(), ledgerEntry?.path("evidence")?.asText(),
                    yamlSlot, def.id in selected, effect, test, acquisitionState,
                    acquisition.joinToString().ifBlank { if (availability == "PLACEHOLDER") "bank display template" else "no verified player route in this census" }))
                rows += Row(def.id, localName, match.def?.id, match.source, match.detail, slots[slot], slot,
                    combatStyle, family, variant, base?.id, wearability, availability, match.def)
                totals.merge(match.verdict, 1, Int::plus)
                val counts = families.getOrPut(family) { sortedMapOf() }
                counts.merge("rows", 1, Int::plus)
                counts.merge(match.verdict, 1, Int::plus)
                counts.merge(variant, 1, Int::plus)
                counts.merge(if (test == "NOT_TESTED") "NOT_TESTED" else "WITH_EVIDENCE", 1, Int::plus)
            }
        }
        val configured = yaml.values.count { it.path("equipment").path("equip_slot").asInt(-1) >= 0 }
        val loadedWithSlot = defs.values.count { it.equipSlot >= 0 }
        val wearableOptions = defs.values.count(::wears)
        val configuredWithWear = defs.values.count { it.equipSlot >= 0 && wears(it) }
        val missingSelected = selected - roster.mapTo(HashSet(), ItemDef::id)
        File(run.dir, "gear-inventory-summary.txt").writeText(buildString {
            appendLine("Loaded ItemDefs: ${defs.size}")
            appendLine("items.yml equip_slot >= 0: $configured (previous 5865; delta ${configured - 5865})")
            appendLine("Loaded equipSlot >= 0: $loadedWithSlot; loaded wear menu across all slots: $wearableOptions (${wearableOptions - configuredWithWear} without an equip slot)")
            appendLine("Loaded equipSlot >= 0 plus wear menu: $configuredWithWear (previous 5552; delta ${configuredWithWear - 5552})")
            appendLine("Wear menu means Wear/Wield/Equip/Hold. Search wearability and items_yml_slot in the TSV for the individual rows.")
            appendLine("Inventory rows: ${roster.size}; ::osrsgear unique IDs: ${selected.size}; missing IDs: ${missingSelected.sorted()}")
            appendLine("Identity totals: $totals. An UNSOURCED row can be local-only, ambiguous or absent from the source cache.")
            appendLine("Availability verifies loaded definitions and RemovedItems.blocksSpawn. Player acquisition remains unverified unless separately evidenced.")
            appendLine("Existing gear reports count as evidence for their own checks only. The blowpipe scenario covers selected setups, not every item effect.")
            for (source in sources) appendLine("${source.version}: ${source.defs.size} decoded; ${source.undecodable.size} undecodable")
            for ((family, counts) in families) appendLine("$family\t${counts.entries.joinToString { "${it.key}=${it.value}" }}")
        })
        run.note("Gear inventory: ${roster.size} local IDs; $totals; gear-inventory.tsv and gear-inventory-summary.txt")
        return rows
    }

    private fun source(version: String, relative: String): Source {
        val file = File(RspsPaths.root("import-source/$relative"))
        require(file.isDirectory) { "OSRS source cache missing: $file" }
        val undecodable = mutableListOf<Int>()
        return Source(version, Audit.loadSource(undecodable, file), undecodable)
    }

    private fun resolve(
        def: ItemDef, slot: Int?, stats: Map<String, Int>?, mapped: Int?, sources: List<Source>, byName: Map<String, List<ModernItemDef>>,
        templates: Map<Pair<String, Int>, List<Pair<String, ModernItemDef>>>,
        base: Match?,
    ): Match {
        if (mapped != null) {
            val candidates = sources.mapNotNull { source -> source.defs[mapped]?.let { source.version to it } }
            val exact = candidates.firstOrNull { (_, modern) ->
                val modernName = nameKey(modern.name)
                val localName = nameKey(def.name)
                when {
                    def.noted -> modern.notedTemplate >= 0 && (base?.def == null || modern.notedId == base.def.id)
                    def.isPlaceholder -> modern.placeholderTemplateId >= 0 && (base?.def == null || modern.placeholderId == base.def.id)
                    def.lendTemplateId >= 0 -> false // Native 667 lending needs its own OSRS variant proof.
                    else -> !isTemplate(modern) && modernName == localName &&
                        (modern.wearPos1 < 0 || slot == null || modern.wearPos1 == slot)
                }
            }
            return if (exact == null) Match("UNSOURCED", "explicit mapping; source missing or variant/slot needs review", mappedId = mapped)
            else Match("SOURCED", "explicit import mapping + cache", exact.second, exact.first)
        }
        Audit.ALL_FIELDS_EXCLUDED[def.id]?.let { return Match("UNSOURCED", it) }
        EquipmentReferences.exclusion(def)?.let { return Match("UNSOURCED", it) }
        if (def.lendTemplateId >= 0) return Match("UNSOURCED", "native 667 lend template; base local ID ${linkedBase(def)}")
        if (def.noted || def.isPlaceholder) {
            val upstream = base?.def?.id
                ?: return Match("UNSOURCED", "local template has no confirmed upstream base (local ID ${linkedBase(def)})")
            val candidates = templates[("NOTED".takeIf { def.noted } ?: "PLACEHOLDER") to upstream].orEmpty()
            val ids = candidates.map { it.second.id }.distinct()
            if (ids.size == 1) {
                val (version, template) = candidates.first()
                return Match("SOURCED", "OSRS ${if (def.noted) "note" else "placeholder"} links to confirmed base $upstream", template, version)
            }
            return Match("UNSOURCED", "OSRS template candidates for confirmed base $upstream: $ids")
        }
        val pinnedId = Audit.SAME_ITEM_BY_NAME[def.id] ?: def.id.takeIf { it in Audit.SAME_ITEM_BY_ID }
        val id = pinnedId ?: def.id
        val sameId = sources.firstNotNullOfOrNull { source ->
            source.defs[id]?.takeIf {
                it.wearPos1 == slot && !isTemplate(it) && it.name != "null" &&
                    (pinnedId != null || nameKey(it.name) == nameKey(def.name)) &&
                    Audit.isCopyDefinition(it) == localCopy(def)
            }?.let { Match("SOURCED", if (pinnedId != null) "reviewed audit identity + slot" else "same ID + exact name + slot + copy type", it, source.version) }
        }
        if (sameId != null) return sameId
        val candidates = byName[nameKey(def.name)].orEmpty().filter {
            it.wearPos1 == slot && Audit.isCopyDefinition(it) == localCopy(def)
        }
        if (stats != null && stats.values.any { it != 0 }) {
            val exact = candidates.filter { Audit.osrsStats(it) == stats }.distinctBy(ModernItemDef::id).singleOrNull()
            if (exact != null) {
                val version = sources.first { it.defs[exact.id] === exact }.version
                return Match("SOURCED", "unique same name + slot + copy type + matching equipment stats", exact, version)
            }
        }
        val names = byName[nameKey(def.name)].orEmpty()
        val sameIdCandidates = sources.mapNotNull { source ->
            source.defs[def.id]?.takeUnless { it.name == "null" }?.let { "${source.version}:${it.name}/slot ${it.wearPos1}" }
        }.distinct()
        val why = when {
            candidates.isNotEmpty() -> "same-name/slot/type candidates lack matching identity evidence: ${candidates.map { it.id }.distinct().sorted()}"
            names.isNotEmpty() -> "same-name candidates disagree on slot or copy type: ${names.map { "${it.id}/${it.wearPos1}" }.distinct()}"
            sameIdCandidates.isNotEmpty() -> "same ID disagrees on name, slot or copy type: ${sameIdCandidates.joinToString()}"
            else -> "no same-name candidate or matching numeric ID in OpenRS2 2686 and 2762"
        }
        return Match("UNSOURCED", why)
    }

    private fun isTemplate(def: ModernItemDef) = def.notedTemplate >= 0 || def.placeholderTemplateId >= 0 || def.boughtTemplateId >= 0

    private fun linkedBase(def: ItemDef): Int? = when {
        def.noted -> def.noteLinkId
        def.isPlaceholder -> def.placeholderLink
        def.lendTemplateId >= 0 -> def.lendId
        else -> null
    }?.takeIf { it > 0 && it != def.id }

    private fun localCopy(def: ItemDef) = def.params[59] == 1 || def.inventoryMenu.any { it == "Kill Area" }

    private fun variant(def: ItemDef, source: ModernItemDef?, ledgerVariant: String?): String = when {
        def.noted -> "NOTED"
        def.isPlaceholder -> "PLACEHOLDER"
        def.lendTemplateId >= 0 -> "LOAN"
        localCopy(def) || source?.let(Audit::isCopyDefinition) == true -> "MINIGAME_COPY"
        def.recolourTemplateId >= 0 -> "RECOLOURED"
        ledgerVariant != null -> ledgerVariant.uppercase(Locale.ROOT)
        else -> suffix.find(def.name)?.groupValues?.get(1) ?: stateSuffix.find(def.name)?.value?.trim() ?: when (def.id) {
            Items.TOXIC_BLOWPIPE, Items.SERPENTINE_HELM -> "CHARGED"
            else -> "BASE"
        }
    }

    private fun style(def: ItemDef, slot: Int?): String {
        if (slot == null) return ""
        val melee = def.bonuses.take(3).any { it > 0 }
        val magic = def.bonuses[3] > 0
        val range = slot == 13 || def.bonuses[4] > 0 || def.bonuses[15] > 0
        return listOfNotNull("melee".takeIf { melee }, "magic".takeIf { magic }, "ranged".takeIf { range }).joinToString("/")
    }

    private fun wearOption(def: ItemDef) = def.inventoryMenu.firstOrNull { it?.let(::nameKey) in wearOptions }
    private fun wears(def: ItemDef) = wearOption(def) != null
    private fun nameKey(name: String) = name.trim().lowercase(Locale.ROOT).replace(" (", "(")
    private fun baseName(name: String) = stateSuffix.replace(suffix.replace(nameKey(name), ""), "")
    private fun tsv(vararg fields: Any?) = fields.joinToString("\t") { fieldBreak.replace(it?.toString().orEmpty(), " ") }
}
