package gg.rsmod.plugins.content.mechanics.deadman

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ModernCacheReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Paths

/** NIGEL-XP-GELUID (owner 05-12 'bij t disablen van xp bij nigel of enablen van xp hoor je geen geluid'). */
class NigelExperienceSoundTests {
    @Test
    fun `disabling plays the Deadman pause sound, enabling the resume sound`() {
        assertEquals(NigelExperience.PAUSE_SOUND, NigelExperience.confirmSound(nowDisabled = true))
        assertEquals(NigelExperience.RESUME_SOUND, NigelExperience.confirmSound(nowDisabled = false))
    }

    @Test
    fun `the confirm plays the sound right after the choice is saved`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/deadman/NigelExperience.kt").readText()
        val saved = src.indexOf("player.persistNow()")
        val sound = src.indexOf("player.playSound(confirmSound(nowDisabled = !disabled))")
        assertTrue("sound after persistNow", saved > 0 && sound > saved)
    }

    @Test
    fun `both sounds are the OSRS Deadman synths byte for byte`() {
        val osrsDir = File("C:/RSPS/import-source/openrs2-2686/cache")
        val rsDir = Paths.get("..", "..", "data", "cache").toFile()
        assumeTrue("pinned OSRS cache present", File(osrsDir, "main_file_cache.idx4").isFile)
        assumeTrue("667 cache present", File(rsDir, "main_file_cache.idx4").isFile)
        val rs = CacheLibrary(rsDir.toString(), false, null)
        try {
            for ((osrsId, local) in listOf(4024 to NigelExperience.PAUSE_SOUND, 4023 to NigelExperience.RESUME_SOUND)) {
                val osrs = ModernCacheReader(osrsDir).use { it.file(4, osrsId, 0) }
                assertTrue("667 synth $local == OSRS $osrsId", osrs != null && osrs.contentEquals(rs.data(4, local, 0)))
            }
        } finally {
            rs.close()
        }
    }
}
