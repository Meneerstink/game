package gg.rsmod.plugins.content.combat.magic

import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Soort 1 'data naast OSRS' (LANCERING-TESTPLAN/11) voor het systeem magic: base max hit, xp per cast en Magic-level van de
 * elementaire spreuken (standaardboek) en de Ancient Magicks moeten de OSRS-waarden zijn.
 * Bron: OSRS Wiki, de eigen pagina per spreuk (16-12-2026; bv. 'Earth Surge' xp 48.2, 'Shadow Barrage' xp 49 - de verzamelpagina's
 * wijken daar onderling af, de spreukpagina geldt) + 'Ancient Magicks'; levels/xp ook naast RuneLite skillcalculator MagicAction.
 */
class CombatSpellOsrsAuditTests {
    private data class Osrs(val maxHit: Int, val xp: Double)

    private val osrs =
        mapOf(
            CombatSpell.WIND_STRIKE to Osrs(2, 5.5),
            CombatSpell.WATER_STRIKE to Osrs(4, 7.5),
            CombatSpell.EARTH_STRIKE to Osrs(6, 9.5),
            CombatSpell.FIRE_STRIKE to Osrs(8, 11.5),
            CombatSpell.WIND_BOLT to Osrs(9, 13.5),
            CombatSpell.WATER_BOLT to Osrs(10, 16.5),
            CombatSpell.EARTH_BOLT to Osrs(11, 19.5),
            CombatSpell.FIRE_BOLT to Osrs(12, 22.5),
            CombatSpell.WIND_BLAST to Osrs(13, 25.5),
            CombatSpell.WATER_BLAST to Osrs(14, 28.5),
            CombatSpell.EARTH_BLAST to Osrs(15, 31.5),
            CombatSpell.FIRE_BLAST to Osrs(16, 34.5),
            CombatSpell.WIND_WAVE to Osrs(17, 36.0),
            CombatSpell.WATER_WAVE to Osrs(18, 37.5),
            CombatSpell.EARTH_WAVE to Osrs(19, 40.0),
            CombatSpell.FIRE_WAVE to Osrs(20, 42.5),
            CombatSpell.WIND_SURGE to Osrs(21, 44.5),
            CombatSpell.WATER_SURGE to Osrs(22, 46.5),
            CombatSpell.EARTH_SURGE to Osrs(23, 48.2),
            CombatSpell.FIRE_SURGE to Osrs(24, 50.5),
            CombatSpell.SMOKE_RUSH to Osrs(13, 30.0),
            CombatSpell.SHADOW_RUSH to Osrs(14, 31.0),
            CombatSpell.BLOOD_RUSH to Osrs(15, 33.0),
            CombatSpell.ICE_RUSH to Osrs(16, 34.0),
            CombatSpell.SMOKE_BURST to Osrs(17, 36.0),
            CombatSpell.SHADOW_BURST to Osrs(18, 37.0),
            CombatSpell.BLOOD_BURST to Osrs(21, 39.0),
            CombatSpell.ICE_BURST to Osrs(22, 40.0),
            CombatSpell.SMOKE_BLITZ to Osrs(23, 42.0),
            CombatSpell.SHADOW_BLITZ to Osrs(24, 43.0),
            CombatSpell.BLOOD_BLITZ to Osrs(25, 45.0),
            CombatSpell.ICE_BLITZ to Osrs(26, 46.0),
            CombatSpell.SMOKE_BARRAGE to Osrs(27, 48.0),
            CombatSpell.SHADOW_BARRAGE to Osrs(28, 49.0),
            CombatSpell.BLOOD_BARRAGE to Osrs(29, 51.0),
            CombatSpell.ICE_BARRAGE to Osrs(30, 52.0),
        )

    @Test
    fun `base max hit and xp per cast equal OSRS`() {
        for ((spell, want) in osrs) {
            assertEquals(want.maxHit, spell.maxHit, "max hit $spell")
            assertEquals(want.xp, spell.experience, 0.0001, "xp $spell")
        }
    }

    @Test
    fun `elemental spell levels equal OSRS`() {
        val want =
            listOf(
                listOf(1, 5, 9, 13),
                listOf(17, 23, 29, 35),
                listOf(41, 47, 53, 59),
                listOf(62, 65, 70, 75),
                listOf(81, 85, 90, 95),
            )
        assertEquals(want, CombatSpell.ELEMENTAL_TIERS.map { row -> row.map { it.second } })
    }

    @Test
    fun `elemental max hit scales with the unlocked tier (OSRS 29-05-2024)`() {
        assertEquals(10, CombatSpell.baseMaxHit(CombatSpell.WATER_BOLT, 23))
        assertEquals(12, CombatSpell.baseMaxHit(CombatSpell.WATER_BOLT, 35))
        assertEquals(2, CombatSpell.baseMaxHit(CombatSpell.WIND_STRIKE, 1))
        assertEquals(24, CombatSpell.baseMaxHit(CombatSpell.WIND_SURGE, 99))
        assertEquals(19, CombatSpell.baseMaxHit(CombatSpell.MAGIC_DART, 99))
    }
}
