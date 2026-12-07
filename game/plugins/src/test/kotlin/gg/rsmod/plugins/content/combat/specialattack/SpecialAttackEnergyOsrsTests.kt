package gg.rsmod.plugins.content.combat.specialattack

import com.fasterxml.jackson.databind.ObjectMapper
import gg.rsmod.game.RspsPaths
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * GEVECHT-MECHANICS-GEREEDSCHAP/03: special-attack energy per weapon next to the OSRS Wiki (reference/weapons/osrs_weapons.json,
 * special.energy_percent). Plugins cannot run under test (see [SpecialAttackCoverageTests]), so this reads every
 * `SpecialAttacks.register(...)` / `registerInstant(...)` in content/ - a literal energy or an `Obj.NAME` / `NAME` constant - and
 * compares it with the wiki row of the same item name. Same check as work/claude-scripts/probes/spec_energy_diff.py.
 * Pitfall: the wiki's energy_text '60% |50%' is two table columns (normal | ornate handle / imbued); energy_percent is only the
 * first, so variants like the granite maul (ornate handle) and magic shortbow (i) are computed in code and not checked here.
 */
class SpecialAttackEnergyOsrsTests {
    private val root = File("src/main/kotlin/gg/rsmod/plugins/content")
    private val sources by lazy {
        root.walkTopDown().filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) }.associateWith { it.readText() }
    }

    private fun norm(s: String) = s.lowercase().replace("-", " ").replace(Regex("[^a-z0-9 ]"), "").replace(Regex("\\s+"), " ").trim()

    private fun declared(
        name: String,
        text: String,
    ): Int? = Regex("""\b(?:const )?val ${Regex.escape(name)}\s*(?::\s*Int\s*)?=\s*(\d+)\b""").find(text)?.groupValues?.get(1)?.toInt()

    private fun energy(
        expr: String,
        own: String,
    ): Int? {
        val e = expr.trim()
        e.toIntOrNull()?.let { return it }
        val parts = e.split(".")
        if (parts.size == 1) return declared(e, own)
        val obj = Regex("""\bobject ${Regex.escape(parts[parts.size - 2])}\b""")
        for (t in sources.values) {
            val o = obj.find(t) ?: continue
            val body = t.substring(o.range.last + 1)
            val next = Regex("""\n(?:internal |private )?object """).find(body)
            declared(parts.last(), if (next != null) body.substring(0, next.range.first) else body)?.let { return it }
        }
        return null
    }

    @Test
    fun `GEVECHT-MECHANICS-GEREEDSCHAP-03 every special costs the OSRS energy`() {
        val wiki = mutableMapOf<String, MutableSet<Int>>()
        for (w in ObjectMapper().readTree(File(RspsPaths.root("reference/weapons/osrs_weapons.json")))["weapons"]) {
            val pct = w["special"]?.get("energy_percent")
            if (pct != null && pct.isInt) wiki.getOrPut(norm(w["name"].asText())) { mutableSetOf() }.add(pct.asInt())
        }
        val call = Regex("""SpecialAttacks\.register(?:Instant)?\(\s*([^,]+?),\s*(.*?)\)\s*\{""", RegexOption.DOT_MATCHES_ALL)
        var checked = 0
        val wrong = mutableListOf<String>()
        for ((file, text) in sources) {
            for (m in call.findAll(text)) {
                val e = energy(m.groupValues[1], text) ?: continue
                for (item in Regex("""Items\.([A-Z0-9_]+)""").findAll(m.groupValues[2]).map { it.groupValues[1] }) {
                    val want = wiki[norm(item.replace("_", " "))] ?: continue
                    checked++
                    if (e !in want) wrong += "${file.name} Items.$item ours=$e osrs=$want"
                }
            }
        }
        assertTrue(checked >= 45, "the scan must still find the specials (found $checked)")
        assertEquals(emptyList(), wrong)
    }
}
