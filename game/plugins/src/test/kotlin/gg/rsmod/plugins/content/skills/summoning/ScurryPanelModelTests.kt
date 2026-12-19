package gg.rsmod.plugins.content.skills.summoning

import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * FOLLOWER-DETAILS-TAB/06 (owner photo 10-12): Scurry's OSRS chathead model holds three rats (Scurry, Chewy, Nibbles) that OSRS
 * separates with a skeletal animation this client cannot play. Only Scurry shows its follower model in the Follower Details tab;
 * every other pet keeps its chathead.
 */
class ScurryPanelModelTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

        @BeforeClass
        @JvmStatic
        fun load() {
            assertTrue(Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv")) > 180)
        }
    }

    @Test
    fun `only Scurry shows its follower model in the Follower Details tab`() {
        assertTrue(SummoningUi.showsFollowerModel(14651), "Scurry")
        val npcs =
            File(DIR, "pets.tsv").readLines().drop(1).filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { it.split('\t').getOrNull(3)?.toIntOrNull() }
        assertTrue(npcs.size > 150, "read ${npcs.size} pets")
        assertEquals(listOf(14651), npcs.filter { SummoningUi.showsFollowerModel(it) }, "pets with the follower model")
    }
}
