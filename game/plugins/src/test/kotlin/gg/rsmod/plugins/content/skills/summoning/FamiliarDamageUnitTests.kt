package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.combat.dealHit
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RCV-010 A1 (owner live 2026-09-13: "targets die very quickly to familiars").
 *
 * Root cause: familiar damage figures are on Void's x10 life-point unit but were passed straight into
 * the 1:1 [dealHit]. These tests pin the single conversion boundary for the whole roster.
 */
class FamiliarDamageUnitTests {
    private val summoningMain = File("src/main/kotlin/gg/rsmod/plugins/content/skills/summoning")

    @Test
    fun `no familiar damage bypasses the ledger to hitpoint boundary`() {
        assertTrue(summoningMain.isDirectory, "run from the plugins module: ${summoningMain.absolutePath}")
        val offenders = summoningMain.walkTopDown()
            .filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val code = line.substringBefore("//")
                    if (Regex("""\.dealHit\(""").containsMatchIn(code)) "${file.name}:${index + 1}: ${line.trim()}" else null
                }
            }
            .toList()
        // The only raw dealHit is the one inside FamiliarCombat.dealLedgerHit itself.
        assertEquals(1, offenders.size, "raw dealHit calls in Summoning:\n" + offenders.joinToString("\n"))
        assertTrue(offenders.single().startsWith("FamiliarCombat.kt:"), offenders.single())
    }

    /** NERF-2612: the figures are the owner's, no longer Void's (FamiliarNerfTests holds them all); the unit stays Void's x10. */
    @Test
    fun `every max hit in the ledger is a whole number of hitpoints on the x10 unit`() {
        val broken =
            SummoningCombatDefinitions.executableCombatValues.filter { it.maxHit % 10 != 0 || it.maxHitPlayers % 10 != 0 || it.maxHit < 10 || it.maxHitPlayers < 10 }
        assertTrue(broken.isEmpty(), "not whole hitpoints: ${broken.map { it.pouch }}")
        assertTrue(SummoningSpecialMoves.MAX_HITS.values.all { it >= 10 && it % 10 == 0 })
    }

    @Test
    fun `dealLedgerHit hands dealHit one tenth of the ledger max for every fighting familiar`() {
        mockkStatic("gg.rsmod.plugins.content.combat.PawnExtKt")
        try {
            val familiar = mockk<Npc>(relaxed = true)
            val target = mockk<Npc>(relaxed = true)
            every { familiar.dealHit(target, any(), any(), any(), any(), any(), any()) } returns mockk(relaxed = true)
            SummoningCombatDefinitions.executableCombatValues.forEach { definition ->
                FamiliarCombat.dealLedgerHit(familiar, target, definition.maxHit.toDouble(), true, 1, HitType.MELEE)
                verify(atLeast = 1) { familiar.dealHit(target, 0.1, definition.maxHit / 10.0, true, 1, any(), HitType.MELEE) }
            }
            // Vampyre bat 30 -> 3 HP, Pack yak 60 -> 6 HP (owner 2026-12-26).
            assertEquals(3.0, FamiliarCombat.ledgerToHitpoints(SummoningCombatDefinitions.get(SummoningPouchData.VAMPYRE_BAT).maxHit.toDouble()))
            assertEquals(6.0, FamiliarCombat.ledgerToHitpoints(SummoningCombatDefinitions.get(SummoningPouchData.PACK_YAK).maxHit.toDouble()))
            // A ledger max below one real hitpoint (full-health Phoenix rebirth) never lands and never throws.
            FamiliarCombat.dealLedgerHit(familiar, target, 0.0, true, 2, HitType.MAGIC)
            verify { familiar.dealHit(target, 0.1, 1.0, false, 2, any(), HitType.MAGIC) }
        } finally {
            unmockkStatic("gg.rsmod.plugins.content.combat.PawnExtKt")
        }
    }
}
