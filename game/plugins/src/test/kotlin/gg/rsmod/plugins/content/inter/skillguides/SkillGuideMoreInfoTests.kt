package gg.rsmod.plugins.content.inter.skillguides

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.InterfaceHookProbeTool
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** STATS-MORE-INFO-1812: the component the skill guide hides is really the 'More Info' website button of the 667 cache. */
class SkillGuideMoreInfoTests {
    @Test
    fun `hidden component is the More Info website button`() {
        val data = requireNotNull(LIBRARY.data(3, SkillGuideWindow.INTERFACE, SkillGuideWindow.MORE_INFO))
        assertTrue(String(data, Charsets.ISO_8859_1).contains("More Info"))
        assertEquals("Go to", InterfaceHookProbeTool.componentOps(data).firstOrNull())
    }

    @Test
    fun `the skill guide plugin hides it on open`() {
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/inter/skillguides/skill_guides.plugin.kts").readText()
        assertTrue("setComponentHidden(SkillGuideWindow.INTERFACE, SkillGuideWindow.MORE_INFO, hidden = true)" in plugin)
    }

    companion object {
        private lateinit var LIBRARY: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun load() {
            LIBRARY = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        }

        @AfterClass
        @JvmStatic
        fun close() = LIBRARY.close()
    }
}
