package gg.rsmod.plugins.content.areas.godwars

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AANVUL-GWD-NEX-MA-1512/11 (eigenaar 18-12 'OSRS-waarden'): Nex's strength 200, magic 230 and attack speed 4 follow OSRS
 * (Wiki dps-calc cdn/json/monsters.json, Nex 11278: speed 4, str 200, magic 230, atk 315, def 260, ranged 350, hp 3400).
 */
class NexOsrsStatsTests {
    @Test
    fun `Nex definition carries the OSRS levels and attack speed`() {
        val text = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/godwars/nex.plugin.kts").readText()
        val nex = text.substringAfter("set_combat_def(npc = NEX) {").substringBefore("aggro {")
        for (line in listOf("attackSpeed = 4", "attack = 315", "strength = 200", "defence = 260", "magic = 230", "ranged = 350")) {
            assertTrue(Regex("""(?m)^\s*${Regex.escape(line)}\s*$""").containsMatchIn(nex), "Nex definition misses '$line'")
        }
        val encounter = File("src/main/kotlin/gg/rsmod/plugins/content/areas/godwars/nex/NexEncounter.kt").readText()
        assertTrue(encounter.contains("const val MAX_LIFEPOINTS = 3400"), "Nex hitpoints 3400")
    }
}
