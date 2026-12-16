package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.plugins.api.NpcSkills
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 12 (kaart COX rij E34, nachtrun 02-12). OSRS Wiki Elder maul 'Pulverize': a successful hit lowers the target's current
 * Defence by 35% (rounded down, stacking from the current level); against Tekton a miss still lowers it by 5%. Dinh's bulwark 'Shield
 * Bash': every target hit loses 5% of its highest offensive stat. The stats of the CoX weapons (elder maul, DHCB, Kodai, twisted bow,
 * bulwark) are fixed by OsrsEquipmentStatsAuditTests against the pinned OSRS item params; the twisted bow passive by
 * TwistedBowPassiveTests.
 */
class CoxWeaponSpecialsTests {
    @Test fun `pulverize lowers the current defence by 35 percent and stacks`() {
        assertEquals(67, CoxWeaponSpecials.lowered(102, CoxWeaponSpecials.PULVERIZE_PERCENT)) // 102 * 35 / 100 = 35 (rounded down)
        assertEquals(44, CoxWeaponSpecials.lowered(67, CoxWeaponSpecials.PULVERIZE_PERCENT))
        assertEquals(1, CoxWeaponSpecials.lowered(1, CoxWeaponSpecials.PULVERIZE_PERCENT))
        assertEquals(0, CoxWeaponSpecials.lowered(0, CoxWeaponSpecials.PULVERIZE_PERCENT))
        assertEquals(234, CoxWeaponSpecials.lowered(246, CoxWeaponSpecials.TEKTON_MISS_PERCENT)) // Tekton defence 246, a miss -5%
    }

    @Test fun `shield bash drains the highest offensive stat with melee first on a tie`() {
        assertEquals(listOf(NpcSkills.ATTACK, NpcSkills.STRENGTH), CoxWeaponSpecials.bashDrains(300, 200, 100, 100))
        assertEquals(listOf(NpcSkills.RANGED), CoxWeaponSpecials.bashDrains(100, 100, 250, 200))
        assertEquals(listOf(NpcSkills.MAGIC), CoxWeaponSpecials.bashDrains(100, 100, 200, 250))
        assertEquals(listOf(NpcSkills.ATTACK, NpcSkills.STRENGTH), CoxWeaponSpecials.bashDrains(200, 100, 200, 200))
        assertEquals(listOf(NpcSkills.RANGED), CoxWeaponSpecials.bashDrains(100, 100, 200, 200))
        assertEquals(95, CoxWeaponSpecials.lowered(100, CoxWeaponSpecials.BASH_DRAIN_PERCENT))
    }

    @Test fun `the plugin uses these numbers for the maul, tekton miss and bash`() {
        val roots = listOf("src/main/kotlin", "game/plugins/src/main/kotlin")
        val rel = "gg/rsmod/plugins/content/combat/specialattack/weapons/cox_weapon_specials.plugin.kts"
        val src = roots.map { File(it, rel) }.first { it.isFile }.readText()
        listOf("lowerDefence(victim, CoxWeaponSpecials.PULVERIZE_PERCENT)", "lowerDefence(victim, CoxWeaponSpecials.TEKTON_MISS_PERCENT)",
            "CoxWeaponSpecials.bashDrains(", "specialAttackMultiplier = 1.25", "SpecialAttacks.register(50, maul)", "SpecialAttacks.register(50, bulwark)")
            .forEach { assertTrue(it in src, "cox_weapon_specials.plugin.kts must contain '$it'") }
    }
    /** STATIUS-SMASH-TEKTON: OSRS Wiki Statius's warhammer (Deadman Mode) - the first special on Tekton always hits, later ones roll. */
    @Test fun `statius warhammer guarantees only its first special on each tekton`() {
        val guard = CoxWeaponSpecials.TektonFirstSpecial()
        val tekton = Any(); val other = Any()
        assertTrue(guard.claim(tekton))
        assertEquals(false, guard.claim(tekton))
        assertTrue(guard.claim(other))
        assertTrue(CoxWeaponSpecials.isTektonName("Tekton") && CoxWeaponSpecials.isTektonName("tekton"))
        assertEquals(false, CoxWeaponSpecials.isTektonName("Tekton (enraged)") || CoxWeaponSpecials.isTektonName(null))
        val roots = listOf("src/main/kotlin", "game/plugins/src/main/kotlin")
        val rel = "gg/rsmod/plugins/content/combat/specialattack/weapons/statiuss_warhammer.plugin.kts"
        val src = roots.map { File(it, rel) }.first { it.isFile }.readText()
        listOf("CoxWeaponSpecials.TektonFirstSpecial()", "tektonFirst.claim(victim)", "val landHit = firstOnTekton ||")
            .forEach { assertTrue(it in src, "statiuss_warhammer.plugin.kts must contain '$it'") }
    }
    /** DWH-TEKTON-EERSTE: "Like the dragon warhammer, the first special ... is guaranteed to hit against Tekton" - the DWH uses its own guard. */
    @Test fun `dragon warhammer guarantees its first special on tekton`() {
        val roots = listOf("src/main/kotlin", "game/plugins/src/main/kotlin")
        val rel = "gg/rsmod/plugins/content/combat/specialattack/weapons/dragon_warhammer.plugin.kts"
        val src = roots.map { File(it, rel) }.first { it.isFile }.readText()
        listOf("private val tektonFirst = CoxWeaponSpecials.TektonFirstSpecial()", "CoxWeaponSpecials.isTektonName(", "tektonFirst.claim(victim)",
            "val landHit = firstOnTekton ||")
            .forEach { assertTrue(it in src, "dragon_warhammer.plugin.kts must contain '$it'") }
    }
}
