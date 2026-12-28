package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/01: the 42 OSRS melee weapons (batch punt-01-melee) - items.yml rows, Nigel as the source, the specials. */
class OsrsMeleeWeaponsTests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))
    private val weapons = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons")

    private fun row(id: Int): List<String> {
        val start = yml.indexOf("- id: $id")
        assertTrue(start >= 0, "items.yml has no row $id")
        val end = (start + 1 until yml.size).firstOrNull { yml[it].startsWith("- id: ") } ?: yml.size
        return yml.subList(start, end).map { it.trim() }
    }

    @Test
    fun `every weapon has an items yml row with its OSRS name`() {
        assertEquals(42, OsrsMeleeWeapons.ALL.size)
        OsrsMeleeWeapons.ALL.forEach { assertTrue(row(it).any { line -> line.startsWith("name: ") }, "row $it has a name") }
        assertTrue("name: \"Abyssal bludgeon\"" in row(OsrsMeleeWeapons.ABYSSAL_BLUDGEON))
        assertTrue("name: \"Scythe of vitur\"" in row(OsrsMeleeWeapons.SCYTHE_OF_VITUR).map { it.replace("Vitur", "vitur") })
    }

    @Test
    fun `Nigel sells every weapon that has no source here (scythes uncharged, no inactive variants)`() {
        val sold = NigelWares.Gear.values().map { it.item }.toSet()
        val notSold = setOf(
            OsrsMeleeWeapons.SCYTHE_OF_VITUR, OsrsMeleeWeapons.HOLY_SCYTHE_OF_VITUR, OsrsMeleeWeapons.SANGUINE_SCYTHE_OF_VITUR,
            OsrsMeleeWeapons.BLADE_OF_SAELDOR_INACTIVE, OsrsMeleeWeapons.CRYSTAL_HALBERD_INACTIVE,
            // AUDIT-KEUZES-2612/3 + 4 (owner 28-12): the Abyssal Sire and the Grotesque Guardians give these; the spear left OSRS.
            OsrsMeleeWeapons.ABYSSAL_BLUDGEON, OsrsMeleeWeapons.GRANITE_HAMMER, OsrsMeleeWeapons.SUNLIGHT_SPEAR,
        )
        notSold.forEach { assertTrue(it !in sold, "Nigel no longer sells $it") }
        (OsrsMeleeWeapons.ALL - notSold).forEach { assertTrue(it in sold, "Nigel sells $it") }
        OsrsMeleeWeapons.SCYTHE_UNCHARGED_FOR.values.forEach { assertTrue(it in sold, "uncharged scythe $it sold") }
        NigelWares.Gear.values().filter { it.item in OsrsMeleeWeapons.ALL }.forEach { assertTrue(it.price in 1_000..25_000, it.name) }
    }

    @Test
    fun `specials carry the OSRS energy and a sound`() {
        val text = File(weapons, "osrs_melee_specials.plugin.kts").readText()
        mapOf(
            "OsrsMeleeWeapons.SARADOMINS_BLESSED_SWORD" to 65, "OsrsMeleeWeapons.ABYSSAL_BLUDGEON" to 50, "OsrsMeleeWeapons.DRAGON_SWORD" to 40,
            "*OsrsMeleeWeapons.DRAGON_HASTAS" to 5, "OsrsMeleeWeapons.GRANITE_HAMMER" to 60, "OsrsMeleeWeapons.ARKAN_BLADE" to 30,
            "OsrsMeleeWeapons.INFERNAL_TECPATL" to 50, "OsrsMeleeWeapons.SUNSPEAR" to 50,
        ).forEach { (weapon, energy) ->
            assertTrue("SpecialAttacks.register($energy, $weapon" in text, "$weapon costs $energy")
        }
        val blocks = text.split("SpecialAttacks.register(").drop(1)
        assertEquals(8, blocks.size)
        blocks.forEach { assertTrue("playSound(" in it, "audible: ${it.take(60)}") }
        assertTrue("OsrsMeleeWeapons.ZAMORAKIAN_HASTA" in File(weapons, "melee_specials.plugin.kts").readText(), "Zamorakian hasta shoves")
        assertTrue("OsrsMeleeWeapons.CRYSTAL_HALBERD" in File(weapons, "melee_specials.plugin.kts").readText(), "Crystal halberd sweeps")
        assertTrue("OsrsMeleeWeapons.VESTAS_BLIGHTED_LONGSWORD" in File(weapons, "vestas_longsword.plugin.kts").readText(), "blighted Feint")
    }
}
