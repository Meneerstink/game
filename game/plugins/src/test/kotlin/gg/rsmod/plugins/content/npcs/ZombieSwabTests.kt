package gg.rsmod.plugins.content.npcs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.plugins.api.cfg.Npcs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ZombieSwabTests {
    @Test
    fun `every Zombie swab has an Intimidate binding`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/zombie_swab.plugin.kts")
        val bindings = if (source.isFile) {
            Regex("""on_npc_option\(Npcs\.(ZOMBIE_SWAB(?:_284[4-8])?), "Intimidate"\)""")
                .findAll(source.readText())
                .map { it.groupValues[1] }
                .toList()
        } else {
            emptyList()
        }

        assertEquals(listOf("ZOMBIE_SWAB") + (2844..2848).map { "ZOMBIE_SWAB_$it" }, bindings)
    }

    @Test
    fun `intimidation applies to each swab for the player who clicked and survives a reload`() {
        val firstPlayer = AttributeMap()
        val secondPlayer = AttributeMap()
        for (id in Npcs.ZOMBIE_SWAB..Npcs.ZOMBIE_SWAB_2848) {
            assertFalse(ZombieSwabs.leavesAlone(firstPlayer, id))
            assertTrue(ZombieSwabs.intimidate(firstPlayer, id))
            assertFalse(ZombieSwabs.intimidate(firstPlayer, id))
            assertTrue(ZombieSwabs.leavesAlone(firstPlayer, id))
            assertFalse(ZombieSwabs.leavesAlone(secondPlayer, id))
        }

        assertFalse(ZombieSwabs.leavesAlone(firstPlayer, Npcs.ZOMBIE_SWAB - 1))
        assertFalse(ZombieSwabs.leavesAlone(firstPlayer, Npcs.ZOMBIE_SWAB_2848 + 1))

        val saved = firstPlayer.toPersistentMap()
        val reloaded = AttributeMap().apply {
            saved.forEach { (key, value) -> put(AttributeKey<Any>(key), value) }
        }
        for (id in Npcs.ZOMBIE_SWAB..Npcs.ZOMBIE_SWAB_2848) {
            assertTrue(ZombieSwabs.leavesAlone(reloaded, id))
        }
    }

    @Test
    fun `Fycie Thora and the Mercenary Captain bind their 667 option labels`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/legacy_npc_options.plugin.kts").readText()
        // Big Chompy Bird Hunting (097744d74) moved Fycie's option to the chompy plugin.
        val chompy = File("src/main/kotlin/gg/rsmod/plugins/content/activity/chompy/chompy.plugin.kts").readText()
        assertTrue("""on_npc_option(Npcs.FYCIE, "Talk")""" in chompy)
        assertTrue("""on_npc_option(Npcs.THORA_THE_BARKEEP, "Talk to")""" in source)
        assertTrue("""on_npc_option(Npcs.MERCENARY_CAPTAIN, "Watch")""" in source)
    }
}
