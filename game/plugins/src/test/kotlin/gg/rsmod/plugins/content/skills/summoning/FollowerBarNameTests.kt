package gg.rsmod.plugins.content.skills.summoning

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.plugins.content.quests.tab.N108Ui
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Owner 2026-10-30 (V3): a name too wide for the Follower Details name bar (662:54, 165 px in the small font) is shortened there;
 * every other follower name stays whole. Since 2026-12-30 every upgraded pet is called "Upgr. <name>" everywhere, so one is left. Measured with the production cache's own p11 glyph widths.
 */
class FollowerBarNameTests {
    companion object {
        /** The N423 "Upgr. <name>" npc copies (pet_upgrades.tsv). */
        private val UPGRADED = 14672..15051

        private val world: World by lazy {
            val w = mockk<World>(relaxed = true)
            every { w.filestore } returns CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            w
        }

        private fun name(id: Int) = SummoningTestCache.definitions.getNullable(NpcDef::class.java, id)?.name.orEmpty()
    }

    @Test
    fun `the one name too wide for the bar is shortened and fits whole`() {
        val long = UPGRADED.map(::name).filter { N108Ui.p11(world, it) > 165 }.sorted()
        assertEquals(listOf("Upgr. Tumeken's Damaged Guardian"), long)
        // 176 px, wider than the bar graphic itself; owner 2026-10-30 (V5): it reads "Upgr. Tumeken's Dmg. Guardian", whole.
        val bar = SummoningUi.barName(world, long.single())
        assertEquals("Upgr. Tumeken's Dmg. Guardian", bar)
        assertTrue(N108Ui.p11(world, bar) <= 165, "$bar is ${N108Ui.p11(world, bar)} px")
    }

    @Test
    fun `every other upgraded name and the plain pet name stays whole`() {
        for (id in UPGRADED) {
            val n = name(id)
            if (N108Ui.p11(world, n) > 165) continue
            assertEquals(n, SummoningUi.barName(world, n))
        }
        assertEquals("Tumeken's Damaged Guardian", SummoningUi.barName(world, "Tumeken's Damaged Guardian"))
    }
}
