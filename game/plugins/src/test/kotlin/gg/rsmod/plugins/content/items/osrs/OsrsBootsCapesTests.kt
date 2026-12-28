package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/07 + 08: the imported OSRS boots and capes (25997-26017) and where each comes from. */
class OsrsBootsCapesTests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))

    private fun block(id: Int): List<String> {
        val at = yml.indexOf("- id: $id")
        assertTrue(at >= 0, "items.yml has $id")
        val end = (at + 1 until yml.size).firstOrNull { yml[it].startsWith("- id: ") } ?: yml.size
        return yml.subList(at, end)
    }

    private fun name(id: Int) = block(id)[1].removePrefix("  name: \"").removeSuffix("\"")

    @Test
    fun `every imported id has its OSRS name and the wearable ones an equipment slot`() {
        val names = mapOf(
            OsrsBootsCapes.BOOTS_OF_STONE to "Boots of stone", OsrsBootsCapes.BOOTS_OF_BRIMSTONE to "Boots of Brimstone",
            OsrsBootsCapes.DEVOUT_BOOTS to "Devout boots", OsrsBootsCapes.GUARDIAN_BOOTS to "Guardian boots",
            OsrsBootsCapes.GRANITE_BOOTS to "Granite boots", OsrsBootsCapes.ARANEA_BOOTS to "Aranea boots",
            OsrsBootsCapes.SOUL_CAPE to "Soul cape", OsrsBootsCapes.MUSIC_CAPE to "Music cape", OsrsBootsCapes.MUSIC_HOOD to "Music hood",
            OsrsBootsCapes.SARADOMIN_MAX_CAPE to "Saradomin max cape", OsrsBootsCapes.SARADOMIN_MAX_HOOD to "Saradomin max hood",
            OsrsBootsCapes.ZAMORAK_MAX_CAPE to "Zamorak max cape", OsrsBootsCapes.ZAMORAK_MAX_HOOD to "Zamorak max hood",
            OsrsBootsCapes.GUTHIX_MAX_CAPE to "Guthix max cape", OsrsBootsCapes.GUTHIX_MAX_HOOD to "Guthix max hood",
            OsrsBootsCapes.ARDOUGNE_MAX_CAPE to "Ardougne max cape", OsrsBootsCapes.ARDOUGNE_MAX_HOOD to "Ardougne max hood",
            OsrsBootsCapes.MYTHICAL_MAX_CAPE to "Mythical max cape", OsrsBootsCapes.MYTHICAL_MAX_HOOD to "Mythical max hood",
            OsrsBootsCapes.MYTHICAL_CAPE to "Mythical cape",
        )
        assertEquals(OsrsBootsCapes.ALL.toSet(), names.keys)
        names.forEach { (id, named) ->
            assertEquals(named, name(id))
            assertTrue(block(id).any { it.startsWith("    equip_slot: ") }, "$named is wearable")
        }
        assertTrue(yml.indexOf("- id: 26003") < 0, "26003 (the unwearable OSRS 21913) stays out of items.yml")
    }

    @Test
    fun `OSRS wear requirements`() {
        fun reqs(id: Int) = block(id).firstOrNull { it.startsWith("    skill_reqs: ") }.orEmpty()
        assertEquals("    skill_reqs: [{'skill': 18, 'level': 44}]", reqs(OsrsBootsCapes.BOOTS_OF_STONE))
        assertEquals(
            "    skill_reqs: [{'skill': 1, 'level': 70}, {'skill': 4, 'level': 70}, {'skill': 6, 'level': 70}, {'skill': 18, 'level': 44}]",
            reqs(OsrsBootsCapes.BOOTS_OF_BRIMSTONE),
        )
        assertEquals("    skill_reqs: [{'skill': 5, 'level': 60}]", reqs(OsrsBootsCapes.DEVOUT_BOOTS))
        assertEquals("    skill_reqs: [{'skill': 1, 'level': 75}]", reqs(OsrsBootsCapes.GUARDIAN_BOOTS))
        assertEquals("    skill_reqs: [{'skill': 1, 'level': 50}, {'skill': 2, 'level': 50}]", reqs(OsrsBootsCapes.GRANITE_BOOTS))
        assertEquals("    skill_reqs: [{'skill': 5, 'level': 70}]", reqs(OsrsBootsCapes.SOUL_CAPE))
    }

    @Test
    fun `sources - Nigel sells what has no source here, max cape variants combine`() {
        val nigel = NigelWares.Gear.values().map { it.item }.toSet()
        listOf(
            OsrsBootsCapes.GRANITE_BOOTS, OsrsBootsCapes.ARANEA_BOOTS, OsrsBootsCapes.MYTHICAL_CAPE, OsrsBootsCapes.SOUL_CAPE, OsrsBootsCapes.MUSIC_CAPE,
        ).forEach { assertTrue(it in nigel, "Nigel sells ${name(it)}") }
        assertTrue(OsrsBootsCapes.GUARDIAN_BOOTS !in nigel, "AUDIT-KEUZES-2612/3: the Grotesque Guardians drop the core")
        assertEquals(OsrsBootsCapes.MUSIC_HOOD, NigelWares.Gear.MUSIC_CAPE.extra)
        NigelWares.Gear.values().filter { it.item in OsrsBootsCapes.ALL }.forEach { assertTrue(it.named.equals(name(it.item), ignoreCase = true), it.name) }
        mapOf(
            Items.SARADOMIN_CAPE to OsrsBootsCapes.SARADOMIN_MAX_CAPE, Items.ZAMORAK_CAPE to OsrsBootsCapes.ZAMORAK_MAX_CAPE,
            Items.GUTHIX_CAPE to OsrsBootsCapes.GUTHIX_MAX_CAPE, Items.ARDOUGNE_CLOAK_4 to OsrsBootsCapes.ARDOUGNE_MAX_CAPE,
            OsrsBootsCapes.MYTHICAL_CAPE to OsrsBootsCapes.MYTHICAL_MAX_CAPE,
        ).forEach { (component, cape) -> assertEquals(cape, MaxCapes.forComponent(component)?.cape) }
        assertTrue(OsrsBootsCapes.SARADOMIN_MAX_CAPE in MaxCapes.WEARABLE_VARIANTS, "max cape requirements apply")
        assertTrue(MaxCapes.OSRS_CAPE_VARIANTS.none { it in MaxCapes.STORE_LOOK_VARIANTS }, "no store look price for the new variants")
    }
}
