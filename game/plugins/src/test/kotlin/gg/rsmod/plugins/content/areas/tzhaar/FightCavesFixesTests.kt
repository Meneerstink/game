package gg.rsmod.plugins.content.areas.tzhaar

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves
import gg.rsmod.plugins.content.skills.summoning.Pets
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** FC-bundel 17-12 (bouw-chat B2): FC-TOKKUL-DOOD-1712, FC-COOLDOWN-1712, FC-JADPET-1712, FC-MONSTER-STIL-1712. */
class FightCavesFixesTests {
    private val src = "src/main/kotlin/gg/rsmod/plugins/content/areas/tzhaar/fightcaves"

    private fun session(wave: Int, pending: Int = -1) =
        FightCaves.Session(mockk<Player>(relaxed = true), mockk<InstancedMap>(relaxed = true)).also {
            it.wave = wave
            it.pendingWave = pending
        }

    @Test
    fun `FC-TOKKUL-DOOD - TokKul counts the completed waves, N times N+1, plus 4000 for Jad (OSRS Wiki)`() {
        // Dying in wave 5 = 4 waves done = 20 (was 30); leaving in wave 1 = nothing (was 2).
        assertEquals(20, FightCaves.tokkulFor(FightCaves.completedWaves(session(5), false), false))
        assertEquals(0, FightCaves.tokkulFor(FightCaves.completedWaves(session(1), false), false))
        // Between waves (wave 5 cleared, 6 pending) all 5 are done.
        assertEquals(30, FightCaves.tokkulFor(FightCaves.completedWaves(session(5, pending = 6), false), false))
        // Jad: 63 * 64 + 4000.
        assertEquals(8032, FightCaves.tokkulFor(FightCaves.completedWaves(session(63), true), true))
    }

    @Test
    fun `FC-COOLDOWN - no re-entry wait after leaving the cave`() {
        val kt = File("$src/FightCaves.kt").readText()
        val kts = File("$src/fight_caves.plugin.kts").readText()
        assertFalse("cooldown attr", kt.contains("COOLDOWN_ATTR") || kt.contains("COOLDOWN_TICKS"))
        assertFalse("Mej-Jal cooldown line", kts.contains("only a moment ago"))
    }

    @Test
    fun `FC-JADPET - the Fight Cave Jad 2745 drops TzRek-Jad at 1 in 200, twice that on a TzHaar task`() {
        val tiers = Pets.parseTiers(File("../../data/cfg/pets/pet_tiers.tsv").readLines())
        val jad = tiers.single { it.pet == "TzRek-Jad" }
        assertTrue("Fight Caves Jad", Npcs.TZTOKJAD in jad.dropNpcs)
        assertTrue("breach Jad stays", 14462 in jad.dropNpcs)
        assertEquals(200, jad.rateFor(Npcs.TZTOKJAD))
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/skills/summoning/pets.plugin.kts").readText()
        assertTrue("task factor on the kill roll", plugin.contains("FightCaves.JAD_ON_TASK] == true) 2.0"))
        assertTrue("flag set at Jad's spawn", File("$src/FightCaves.kt").readText().contains("npc.attr[JAD_ON_TASK] = true"))
    }

    @Test
    fun `FC-MONSTER-STIL - every tick a wave monster without a target attacks the player again (healers excepted)`() {
        val kt = File("$src/FightCaves.kt").readText()
        assertTrue("cycle retargets", kt.contains("retarget(session)"))
        val body = kt.substringAfter("fun retarget(session: Session)").substringBefore("\n    }\n")
        assertTrue(body.contains("Npcs.YTHURKOT"))
        assertTrue(body.contains("getCombatTarget() == null) npc.attack(player)"))
    }

    @Test
    fun `FC-MONSTER-STIL - cave monsters skip the 15-tile view distance in canEngage (Darkan setNoDistanceCheck)`() {
        val kt = File("$src/FightCaves.kt").readText()
        assertEquals("wave spawn + Jad healers", 2, Regex("NO_DISTANCE_CHECK_ATTR] = true").findAll(kt).count())
        val combat = File("src/main/kotlin/gg/rsmod/plugins/content/combat/Combat.kt").readText()
        val engage = combat.substringAfter("fun canEngage(").substringBefore("val pvp =")
        assertTrue(engage.contains("!noDistanceCheck && !bodiesWithin(pawn, target, maxDistance)"))
    }

    @Test
    fun `the healers come below 150 and heal 5, a dead one only comes back after Jad was healed to full (OSRS Wiki)`() {
        assertEquals(0, FightCaves.healersDue(150, false, 0))
        assertEquals(4, FightCaves.healersDue(149, false, 0))
        assertEquals("this set is out", 0, FightCaves.healersDue(100, true, 1))
        assertEquals("after a full heal only the dead ones", 3, FightCaves.healersDue(149, false, 1))
        val scripts = File("$src/FightCaveCombatScripts.kt").readText()
        assertTrue(scripts.contains("const val HURKOT_HEAL = 5") && scripts.contains("const val MEJKOT_HEAL = 10"))
    }

    @Test
    fun `FIGHTCAVES-CONTROLE - logout between waves saves the next wave, mid-wave the current one`() {
        assertEquals(6, FightCaves.resumeWave(session(5, pending = 6)))
        assertEquals(5, FightCaves.resumeWave(session(5)))
        val kts = File("$src/fight_caves.plugin.kts").readText()
        assertTrue("logout uses resumeWave", kts.contains("WAVE_ATTR] = FightCaves.resumeWave(session)"))
    }

    @Test
    fun `FIGHTCAVES-CONTROLE - OSRS chat lines (red Wave N, Final Challenge, no wave complete line)`() {
        val kt = File("$src/FightCaves.kt").readText()
        assertTrue(kt.contains("\"<col=ef1020>Wave: \$wave\""))
        assertTrue(kt.contains("Final Challenge!"))
        assertFalse(kt.contains("complete. The next wave will begin shortly"))
    }
}
