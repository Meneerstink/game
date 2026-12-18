package gg.rsmod.plugins.content.activity.cox

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** FREEZE-BEWEGING-GEREEDSCHAP/09: Zenyte isFreezeable() = false for the CoX npcs, mapped to our ids and registered. */
class CoxFreezeImmuneTests {
    @Test
    fun `donor values - Ice demon, Jewelled crabs, Tekton, Vasa and Vespula never freeze`() {
        assertEquals(
            setOf(7584, 7585, 7576, 7577, 7578, 7579, 7540, 7541, 7542, 7543, 7544, 7545, 7565, 7566, 7567, 7530, 7531, 7532),
            CoxFreezeImmune.OSRS,
        )
    }

    @Test
    fun `every immune npc has a local id in the CoX id table`() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "data/cfg/cox/ids.tsv").exists() }
        val table =
            File(repo, "data/cfg/cox/ids.tsv").readLines().filter { it.startsWith("npc\t") }
                .associate { it.split('\t').let { f -> f[1].toInt() to f[2].toInt() } }
        val local = CoxFreezeImmune.local { table[it] }
        assertEquals(CoxFreezeImmune.OSRS.size, local.size, "missing: ${CoxFreezeImmune.OSRS.filter { table[it] == null }}")
        assertTrue(15294 in local && 15295 in local, "Ice demon 7584/7585 -> 15294/15295")
    }

    @Test
    fun `cox_rooms registers them as freeze resistant`() {
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/activity/cox/rooms/cox_rooms.plugin.kts").readText()
        assertTrue(plugin.contains("FREEZE_RESISTANT_NPCS += gg.rsmod.plugins.content.activity.cox.CoxFreezeImmune.local()"))
    }
}
