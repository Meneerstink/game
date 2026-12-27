package gg.rsmod.plugins.content.items.osrs

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.BowType
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.Bows
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS-IMPORT batch "bows" against the OSRS Wiki item pages and the wiki DPS calculator. */
class OsrsBowsImportTests {
    @Test
    fun `revenant bows - activation, ether cap, uncharge and Swarm`() {
        assertEquals(0, RevenantBows.etherToTake(Item(Items.CRAWS_BOW_U), 999), "activation needs 1,000 ether")
        assertEquals(1_000, RevenantBows.etherToTake(Item(Items.CRAWS_BOW_U), 1_000))
        assertEquals(17_000, RevenantBows.etherToTake(Item(Items.CRAWS_BOW_U), 30_000), "1,000 activation + 16,000 ammo")
        val charged = RevenantBows.charge(Item(Items.WEBWEAVER_BOW_U), 17_000)
        assertEquals(Items.WEBWEAVER_BOW, charged.id)
        assertEquals(16_000, RevenantBows.ether(charged))
        assertEquals(0, RevenantBows.etherToTake(charged, 500))
        val (uncharged, returned) = RevenantBows.uncharge(charged)
        assertEquals(Items.WEBWEAVER_BOW_U, uncharged.id)
        assertEquals(17_000, returned)
        assertEquals(12.0, RevenantBows.swarmMaxHit(30.0), "40 % of 30, rounded up")
        assertEquals(13.0, RevenantBows.swarmMaxHit(31.0), "40 % of 31 = 12.4, rounded up")
    }

    @Test
    fun `venator bow, tonalztics and scorching bow values`() {
        assertEquals(26.0, VenatorBow.bounceMaxHit(40.0))
        assertEquals(Items.VENATOR_BOW_UNCHARGED, VenatorBow.withEssence(Item(Items.VENATOR_BOW), 0).id)
        assertEquals(50_000, VenatorBow.essence(VenatorBow.withEssence(Item(Items.VENATOR_BOW_UNCHARGED), 60_000)))
        assertEquals(30.0, Tonalztics.maxHit(40.0))
        assertEquals(31, Tonalztics.divisionDrain(250))
        assertEquals(2, Tonalztics.hits(Tonalztics.withCharges(Item(Items.TONALZTICS_OF_RALOS_UNCHARGED), 5)))
        assertEquals(1, Tonalztics.hits(Item(Items.TONALZTICS_OF_RALOS_UNCHARGED)))
        assertEquals(30, ScorchingBow.DEMONBANE_PERCENT)
        // WAPENS-GEAR-GEREEDSCHAP/03: scimgg registry.ts:298-315 (OSRS captures) - bind 21 from shot+2, 6 burn pulses from shot+3, hit at +3.
        assertEquals(21, ScorchingBow.BIND_TICKS)
        assertEquals(2, ScorchingBow.BIND_DELAY_TICKS)
        assertEquals(6, ScorchingBow.BURN_HITS)
        assertEquals(3, ScorchingBow.BURN_FIRST_PULSE_TICKS)
        assertEquals(3, ScorchingBow.HIT_DELAY_TICKS)
    }

    @Test
    fun `requirements, rosters and combat wiring`() {
        val yml = ObjectMapper(YAMLFactory()).readTree(Paths.get("..", "..", "data", "cfg", "items.yml").toFile())
            .filter { it.path("id").asInt() in Items.CRYSTAL_BOW_OSRS..Items.HEAVY_BALLISTA_OR }.associateBy { it.path("id").asInt() }
        fun reqs(id: Int) = yml.getValue(id).path("equipment").path("skill_reqs").associate { it.path("skill").asInt() to it.path("level").asInt() }
        assertEquals(mapOf(4 to 70, 16 to 50), reqs(Items.CRYSTAL_BOW_OSRS))
        assertEquals(mapOf(4 to 60), reqs(Items.CRAWS_BOW_U))
        assertEquals(mapOf(4 to 70), reqs(Items.WEBWEAVER_BOW_U))
        assertEquals(mapOf(4 to 80), reqs(Items.VENATOR_BOW))
        assertEquals(mapOf(4 to 77), reqs(Items.SCORCHING_BOW))
        assertEquals(mapOf(4 to 75), reqs(Items.TONALZTICS_OF_RALOS))
        assertEquals(mapOf(4 to 75), reqs(Items.HEAVY_BALLISTA_OR))
        assertTrue(Items.CRYSTAL_BOW_OSRS in Bows.CRYSTAL_BOWS && CrystalEquipment.INACTIVE_FOR[Items.CRYSTAL_BOW_OSRS] == Items.CRYSTAL_BOW_OSRS_INACTIVE)
        assertTrue(BowType.values.first { it.item == Items.SCORCHING_BOW }.ammo.contentEquals(BowType.TWISTED_BOW.ammo))
        assertTrue(OsrsOrnamentKits.forPvpConversion(Items.HEAVY_BALLISTA_OR) == null)
        val strategy = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/RangedCombatStrategy.kt").readText()
        assertTrue("RevenantBows.NO_ETHER_MESSAGE" in strategy && "VenatorBow.bounceMaxHit(maxHit)" in strategy && "Tonalztics.afterThrow" in strategy)
        val formula = File("src/main/kotlin/gg/rsmod/plugins/content/combat/formula/RangedCombatFormula.kt").readText()
        assertEquals(2, Regex("RevenantBows.damageAndAccuracyFactor").findAll(formula).count(), "accuracy and max hit")
        assertEquals(2, Regex("ScorchingBow.demonbane").findAll(formula).count(), "accuracy and max hit")
        val specials = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/osrs_bow_specials.plugin.kts").readText()
        assertTrue("Items.WEBWEAVER_BOW" in specials && "Items.SCORCHING_BOW" in specials && "Tonalztics.DIVISION_ENERGY" in specials)
    }

    /**
     * OSRS-IMPORT audit round 2026-09-17b: Division's defence-reduction only compounds onto the special's own second
     * hit against NPCs (OSRS Wiki "Tonalztics of Ralos", Mod Ash quote: "on an NPC ... any defence reduction from the
     * 1st calculated hit can help with the 2nd roll ... on a player ... the target's effective defence would not be
     * recalculated within that tick"). Guards the fix: NPC drains apply inline (so the live stat read inside the next
     * roll sees it), Player drains are deferred until after both rolls.
     */
    @Test
    fun `Division only compounds its defence drain onto the second hit against NPCs, not players`() {
        val specials = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/osrs_bow_specials.plugin.kts").readText()
        val divisionBlock = specials.substringAfter("Tonalztics.ALL.forEach")
        assertTrue("deferredPlayerDrains" in divisionBlock, "player drains must be tracked separately from the inline NPC drain")
        assertTrue(
            "victim is Player) deferredPlayerDrains++ else divisionDrain(victim)" in divisionBlock,
            "NPC targets must drain immediately inside the hit loop so the next roll's live stat read sees it",
        )
        assertTrue(
            "repeat(deferredPlayerDrains) { divisionDrain(victim) }" in divisionBlock,
            "player drains must apply only after both accuracy rolls have already been computed",
        )
        // The deferred repeat call must come after the hit-loop's own repeat(...) block, never inside it.
        val loopStart = divisionBlock.indexOf("repeat(Tonalztics.hits(")
        val loopEnd = divisionBlock.indexOf("\n        }\n", loopStart)
        val deferredCallIndex = divisionBlock.indexOf("repeat(deferredPlayerDrains)")
        assertTrue(loopStart in 0 until loopEnd, "hit loop must be found")
        assertTrue(deferredCallIndex > loopEnd, "the deferred player drain must run after the hit loop closes, not inside it")
    }

    /** VENATOR-RICOCHET-AV/01: donor scimgg values (ricochet.ts:50-53+151, playerEffectDescriptors.ts:77-112, coreAudioRules.ts:69-74). */
    @Test
    fun `Venator ricochet flies the OSRS hop projectile with the donor timing and plays one ricochet sound per hop`() {
        assertEquals(15, VenatorBow.RICOCHET_FLIGHT_CYCLES)
        assertEquals(listOf(48, 63), listOf(0, 1).map { VenatorBow.ricochetStartCycles(48, it) }, "scimgg ricochet.test.ts:135")
        assertEquals(127, VenatorBow.RICOCHET_HEIGHT)
        assertEquals(127, VenatorBow.RICOCHET_ANGLE)
        assertEquals(0, VenatorBow.RICOCHET_PROGRESS)
        assertEquals(listOf(11124, 11125), VenatorBow.RICOCHET_SOUNDS, "OSRS 6672 / 6735 -> local synths of batch venator-ricochet")
        assertEquals(VenatorBow.BOUNCES, VenatorBow.RICOCHET_SOUNDS.size)
        assertEquals(3575, OsrsGfx.VENATOR_RICOCHET, "OSRS 2007 -> local spotanim of batch venator-ricochet")
        val strategy = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/RangedCombatStrategy.kt").readText()
        val ricochet = strategy.substringAfter("VenatorBow.BOUNCES)").substringBefore("from = next")
        assertTrue("OsrsGfx.VENATOR_RICOCHET" in ricochet && "249" !in ricochet, "no 667 crystal-arrow stand-in any more")
        assertTrue("ricochetStartCycles(venatorPrimaryEnd, it)" in ricochet && "lifespan = hopStart + venatorBow.RICOCHET_FLIGHT_CYCLES" in ricochet)
        assertTrue("RICOCHET_SOUNDS[it]" in ricochet && "soundToBystanders(sound)" in ricochet)
        assertTrue("venatorPrimaryEnd = primary.lifespan" in strategy)
        val tool = File("../src/main/kotlin/gg/rsmod/game/tools/importer/OsrsFxImportTool.kt").readText()
        assertTrue("\"venator-ricochet\" to listOf(2007)" in tool && "\"venator-ricochet\" to listOf(6672, 6735)" in tool)
    }

    /** VENATOR-SCHOT-GELUID: every Venator bow shot plays OSRS 6797 (scimgg coreAudioRules.ts:73 + 812-813), not the shortbow cue. */
    @Test
    fun `Venator bow shoots with the OSRS venator bow fire sound`() {
        assertEquals(11126, OsrsSfx.VENATOR_BOW_ATTACK, "OSRS 6797 -> local synth of batch venator-shot-sfx")
        val strategy = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/RangedCombatStrategy.kt").readText()
        assertTrue("OsrsSfx.VENATOR_BOW_ATTACK" in strategy && "id == Items.VENATOR_BOW }" in strategy)
        assertTrue("shot(venatorSound ?: crystalSound ?: Sfx.SHORTBOW)" in strategy)
        val tool = File("../src/main/kotlin/gg/rsmod/game/tools/importer/OsrsFxImportTool.kt").readText()
        assertTrue("\"venator-shot-sfx\" to listOf(6797)" in tool)
    }
}
