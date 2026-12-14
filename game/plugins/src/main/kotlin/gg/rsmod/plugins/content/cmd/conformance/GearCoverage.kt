package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.def.ItemDef
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Format shared by per-item checkpoints and the flattened, searchable coverage report. */
internal class GearCoverage(
    private val dir: File,
    private val roster: List<GearInventory.Row>,
    private val fingerprint: String,
) {
    private val records = File(dir, "items")
    private val header = tsv("local_id", "name", "family", "variant", "slot", "osrs_id", "check", "verdict",
        "expected", "source_version", "measured", "setup", "timeline", "evidence")
    private val statuses = setOf("PASS", "FAIL", "UNSOURCED", "NOT_TESTED", "NVT")
    private val wearChecks = listOf("equip and slot", "requirements (levels, quests and conditional gates)", "full inventory / hand switch",
        "bonuses", "equipment menu/options", "defensive stats and incoming combat", "male worn model and combinations",
        "female worn model and combinations", "client stance, walk, attack and block", "client item icon and examine",
        "client interface and charges", "client output timing and hearing distance")
    private val weaponChecks = listOf("styles, speed and reach", "accuracy and maximum hit", "combat XP", "ammo / runes / charges",
        "PvM/PvP and prayer interactions", "attack and projectile timing", "gear switch in flight")
    private val generalChecks = listOf("repair / uncharge / degradation / ornaments", "bank / relog / death state",
        "active and passive effects (including set combinations)", "trade and availability")

    init {
        Files.createDirectories(records.toPath())
        val manifest = File(dir, "manifest.txt")
        if (manifest.isFile) {
            require(manifest.readText() == fingerprint) { "Build, cache, source data or checkpoint format changed. Choose a new resume key." }
        } else {
            require(records.list()?.isEmpty() == true) { "Missing manifest for existing checkpoints. Choose a new resume key." }
            replace(manifest, fingerprint)
        }
    }

    fun complete(id: Int): Boolean = saved(id) != null

    fun save(item: GearInventory.Row, checks: List<Conformance.Result>, timeline: File, setup: String) {
        require(timeline.isFile && timeline.length() > 0) { "Missing timeline for local ID ${item.id}" }
        val text = buildString {
            appendLine(header)
            for (check in checks) {
                val status = if (check.verdict == Conformance.Verdict.CONFLICT) "UNSOURCED" else check.verdict.name
                val source = if (status == "UNSOURCED" || status == "NOT_TESTED") "" else item.version.orEmpty()
                val measured = check.measured
                val acceptable = status != "PASS" || measured.isNotBlank() && measured != "-"
                appendLine(row(item, check.check, if (acceptable) status else "NOT_TESTED", check.expected,
                    source, measured, setup, timeline.absolutePath, timeline.absolutePath))
            }
            appendLine("END\t${item.id}\t$fingerprint")
        }
        replace(checkpoint(item.id), text)
    }

    fun export(output: File) {
        val totals = sortedMapOf<String, MutableMap<String, Int>>()
        File(output, "gear-coverage.tsv").bufferedWriter().use { out ->
            out.appendLine(header)
            for (item in roster) {
                val evidence = saved(item.id).orEmpty().filter { it.startsWith("${item.id}\t") }
                val inventory = File(output, "gear-inventory.tsv").absolutePath
                val identity = row(item, "OSRS identity", if (item.osrsId == null) "UNSOURCED" else "PASS",
                    "verified item ID and variant", item.version, item.identityEvidence, "loaded ItemDefs + exact cache definition", "", inventory)
                val completed = evidence.map { it.split('\t', limit = 14)[6] }.toSet()
                val rows = listOf(identity) + evidence + pending(item, completed, inventory)
                for (line in rows) {
                    out.appendLine(line)
                    val status = line.split('\t', limit = 9)[7]
                    for ((group, label) in listOf("family" to item.family, "variant" to item.variant, "slot" to (item.slot ?: "(none)"))) {
                        totals.getOrPut("$group\t$label") { sortedMapOf() }.merge(status, 1, Int::plus)
                    }
                }
            }
        }
        File(output, "gear-coverage-summary.tsv").bufferedWriter().use { out ->
            val columns = statuses.sorted()
            out.appendLine("group\tname\t" + columns.joinToString("\t"))
            for ((group, counts) in totals) out.appendLine("$group\t" + columns.joinToString("\t") { (counts[it] ?: 0).toString() })
        }
    }

    private fun pending(item: GearInventory.Row, completed: Set<String>, inventory: String): List<String> {
        val template = item.wearability == "TEMPLATE"
        val blocked = item.availability == "SPAWN_BLOCKED"
        val noWeapon = item.slot != "weapon"
        val checks = wearChecks + weaponChecks + generalChecks + "refusal or state transition"
        return checks.filterNot { it in completed }.map { check ->
            val reason = when {
                template && check in wearChecks + weaponChecks -> "Template has no independent worn or combat state; base ID ${item.localBase}."
                noWeapon && check in weaponChecks.take(3) -> "This slot does not define the weapon's attack style, base reach or XP style."
                else -> null
            }
            row(item, check, if (reason != null) "NVT" else "NOT_TESTED",
                reason ?: if (blocked) "Spawn policy blocks a disposable fixture; acquisition and legal setup need individual verification."
                else "No completed scenario with evidence for this control.", item.version, "", item.wearability, "", inventory)
        }
    }

    private fun saved(id: Int): List<String>? {
        val file = checkpoint(id)
        if (!file.isFile) return null
        val lines = file.readLines()
        if (lines.size < 3 || lines.first() != header || lines.last() != "END\t$id\t$fingerprint") return null
        val checks = lines.subList(1, lines.lastIndex)
        if (checks.any {
            val fields = it.split('\t', limit = 14)
            fields.size != 14 || fields[0] != id.toString() || fields[7] !in statuses ||
                !File(fields[13]).let { evidence -> evidence.isFile && evidence.length() > 0 }
        }) return null
        return checks
    }

    private fun checkpoint(id: Int) = File(records, "$id.tsv")

    private fun row(item: GearInventory.Row, check: String, status: String, expected: String, version: String?,
                    measured: String?, setup: String, timeline: String, evidence: String) =
        tsv(item.id, item.name, item.family, item.variant, item.slot, item.osrsId, check, status, expected,
            version, measured, setup, timeline, evidence)

    companion object {
        private fun tsv(vararg fields: Any?) = fields.joinToString("\t") {
            it?.toString()?.replace('\t', ' ')?.replace('\r', ' ')?.replace('\n', ' ').orEmpty()
        }

        private fun replace(output: File, text: String) {
            val temporary = Files.createTempFile(output.toPath().parent, ".gear-", ".tmp")
            try {
                Files.writeString(temporary, text)
                Files.move(temporary, output.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }

        fun fingerprint(): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val localCache = File("data/cache").listFiles { file -> file.isFile && file.name.startsWith("main_file_cache.") }.orEmpty()
            require(localCache.any { it.name.endsWith(".dat2") }) { "Cannot identify the running local cache for resume." }
            val code = listOf(EquipmentSuite::class.java, ItemDef::class.java).map {
                File(it.protectionDomain.codeSource.location.toURI())
            }.distinct()
            val build = code.flatMap { location ->
                if (location.isFile) listOf(location) else location.walkTopDown().filter { it.isFile && it.extension in setOf("class", "kotlin_module") }.toList()
            }
            require(build.isNotEmpty()) { "Cannot identify the running build for resume." }
            val sources = listOf(
                File(RspsPaths.root("OSRS_IMPORT_MASTER.yml")),
                File(RspsPaths.root("reference/weapons/osrs_weapons.json")),
                File(RspsPaths.data("cfg/items.yml")),
            ) + listOf("openrs2-2686/cache", "openrs2-2762/source/cache").flatMap { relative ->
                File(RspsPaths.root("import-source/$relative")).listFiles { file ->
                    file.isFile && file.name.startsWith("main_file_cache.")
                }.orEmpty().toList()
            }
            digest.update("gear-coverage-v1".toByteArray())
            for (file in (build + localCache + sources).distinct().sortedBy(File::getPath)) {
                digest.update(file.name.toByteArray())
                digest.update(0)
                file.inputStream().buffered().use { stream ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                digest.update(0)
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
