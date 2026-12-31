package gg.rsmod.plugins.content.areas.poh

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The garden every house has: the exit portal in the middle (A25, owner 2026-10-11) and nothing else (HUIS-LEEG-3112, owner 31-12). */
class PohGardenLayoutTests {
    private val source = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/PlayerHouse.kt").readText()

    @Test
    fun `the garden holds only the exit portal`() {
        assertTrue("15361 to PORTAL," in source, "the centrepiece spot is the exit portal")
        val garden = source.substringAfter("private fun furnishGarden(").substringBefore("fun spawnTheme(")
        kotlin.test.assertEquals(listOf("PORTAL_MARKER"), Regex("""room\.spawn\((\w+)""").findAll(garden).map { it.groupValues[1] }.toList())
        assertTrue(PlayerHouse.PORTAL in PlayerHouse.PLACED_OBJECTS)
    }

    /** A23: each edging space gets the piece with its own shape (OSRS cache geometry, see [PlayerHouse.OTHERWORLDLY_EDGES]). */
    @Test
    fun `Otherworldly pieces match their spaces by shape`() {
        val expected = mapOf(62932 to 62943, 62933 to 62942, 62934 to 62941, 62935 to 62939, 62936 to 62939, 62937 to 62939, 62938 to 62940)
        kotlin.test.assertEquals(expected, PlayerHouse.OTHERWORLDLY_EDGES)
    }

    /** HUIS-LEEG-3112: nobody has a theme until it is built (was: everybody, A23). */
    @Test
    fun `no house has a garden theme until it is built`() {
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        val attr = gg.rsmod.game.model.attr.AttributeMap()
        io.mockk.every { player.attr } returns attr
        assertTrue(!PlayerHouse.hasGardenTheme(player), "a fresh account has no theme")
        attr[PlayerHouse.GARDEN_THEME_ATTR] = false
        assertTrue(!PlayerHouse.hasGardenTheme(player), "removed in building mode")
        attr[PlayerHouse.GARDEN_THEME_ATTR] = true
        assertTrue(PlayerHouse.hasGardenTheme(player), "built again")
        val build = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/PohBuild.kt").readText()
        assertTrue("player.attr[PlayerHouse.GARDEN_THEME_ATTR] = false" in build.substringAfter("fun removeTheme("), "Remove remembers false")
    }
}
