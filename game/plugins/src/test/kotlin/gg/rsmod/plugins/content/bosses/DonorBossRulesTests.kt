package gg.rsmod.plugins.content.bosses

import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.plugins.content.bosses.cerberus.CerberusFight
import gg.rsmod.plugins.content.bosses.cerberus.CerberusRules
import gg.rsmod.plugins.content.bosses.gorillas.DemonicGorillas
import gg.rsmod.plugins.content.bosses.kraken.KrakenFight
import gg.rsmod.plugins.content.bosses.kraken.KrakenRules
import gg.rsmod.plugins.content.bosses.sire.AbyssalSireFight
import gg.rsmod.plugins.content.bosses.sire.AbyssalSireRules
import gg.rsmod.plugins.content.bosses.smokedevil.SmokeDevilDungeon
import gg.rsmod.plugins.content.bosses.vorkath.VorkathFight
import gg.rsmod.plugins.content.bosses.vorkath.VorkathRules
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahFight
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Form
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Position
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Spot
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Step
import gg.rsmod.plugins.content.bosses.giants.BryophytaFight
import gg.rsmod.plugins.content.bosses.giants.GiantRules
import gg.rsmod.plugins.content.bosses.giants.GiantRules.OborAttack
import gg.rsmod.plugins.content.bosses.giants.OborFight
import gg.rsmod.plugins.content.bosses.vault.LithkrenVault
import gg.rsmod.plugins.content.bosses.vault.VaultDragonRules
import gg.rsmod.plugins.content.bosses.vault.VaultDragonRules.Attack
import gg.rsmod.plugins.content.bosses.vault.VaultDragons
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRules
import gg.rsmod.plugins.content.combat.formula.DragonfireTable.Potion
import gg.rsmod.plugins.content.skills.prayer.burying.DragonboneNecklace
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DONOR-2312-BAZEN-KLEIN: the numbers of Zulrah, Vorkath, Cerberus and the Kraken against the OSRS Wiki, without a world. */
class DonorBossRulesTests {
    @Test fun `everything the four bosses need is in the import table`() {
        assertTrue(ZulrahFight.ready(), "zulrah")
        assertTrue(VorkathFight.ready(), "vorkath")
        assertTrue(CerberusFight.ready(), "cerberus")
        assertTrue(KrakenFight.ready(), "kraken")
    }

    // ------------------------------------------------------------------ Zulrah

    /** OSRS Wiki "Zulrah/Strategies": forms and places of the four rotations (phase 2 onwards). */
    @Test fun `zulrah walks the four wiki rotations`() {
        fun path(index: Int) = ZulrahRotations.ROTATIONS[index].joinToString(" ") { "${it.form.name[0]}${it.position.name[0]}" }
        assertEquals("RM BM GS RM BW GS BS GW RM", path(0))
        assertEquals("RM BM GW BS RM GE BS GW RM", path(1))
        assertEquals("GE RM BW GS BE GM GW BM GE BM", path(2))
        assertEquals("BE GS BW RM GE GS BW GM BM GE BM", path(3))
    }

    @Test fun `each rotation has one jad phase and the opening only spits`() {
        val jads = ZulrahRotations.ROTATIONS.map { r -> r.flatMap { it.steps }.filterIsInstance<Step.Jad>().single() }
        assertEquals(listOf(10, 10, 10, 8), jads.map { it.count })
        assertEquals(listOf(ZulrahRotations.Style.RANGED, ZulrahRotations.Style.RANGED, ZulrahRotations.Style.MAGIC, ZulrahRotations.Style.MAGIC), jads.map { it.first })
        assertTrue(ZulrahRotations.OPENING.steps.all { it is Step.Clouds })
    }

    @Test fun `a finished rotation closes in the middle and starts over`() {
        val cursor = ZulrahRotations.Cursor { 0 }
        assertEquals(ZulrahRotations.OPENING, cursor.next())
        repeat(9) { assertEquals(ZulrahRotations.ROTATIONS[0][it], cursor.next()) }
        assertEquals(ZulrahRotations.CLOSING, cursor.next())
        assertEquals(Form.RED to Position.MIDDLE, cursor.next().let { it.form to it.position })
    }

    @Test fun `zulrah turns a hit above fifty into 45 to 50`() {
        assertEquals(50, ZulrahRules.capDamage(50, 0.0))
        assertEquals(45, ZulrahRules.capDamage(51, 0.0))
        assertEquals(50, ZulrahRules.capDamage(99, 0.999))
    }

    @Test fun `the tail misses who steps away or stands behind a pillar`() {
        val aimed = Spot(2268, 3069)
        assertTrue(ZulrahRules.tailReaches(aimed, aimed, firstSwing = false, rotation = 0))
        assertTrue(!ZulrahRules.tailReaches(aimed, Spot(2270, 3069), firstSwing = false, rotation = 0))
        assertTrue(!ZulrahRules.tailReaches(Spot(2272, 3072), Spot(2272, 3072), firstSwing = false, rotation = 0))
    }

    @Test fun `the tail never throws a player into the water`() {
        // 24-12 rb check: water flags only its own tiles, and the old check asked only the tile being left.
        val collision = gg.rsmod.game.model.collision.CollisionManager(
            gg.rsmod.game.model.region.ChunkSet(io.mockk.mockk<gg.rsmod.game.model.World>(relaxed = true)))
        val from = gg.rsmod.game.model.Tile(2271, 3070)
        assertEquals(from.transform(2, 0), ZulrahFight.tailLanding(collision, from, 2), "open ground: the full throw")
        collision.applyUpdate(gg.rsmod.game.model.collision.CollisionUpdate.Builder().apply {
            setType(gg.rsmod.game.model.collision.CollisionUpdate.Type.ADD)
            putTile(from.transform(2, 0), false, *gg.rsmod.game.model.Direction.values().filter { it != gg.rsmod.game.model.Direction.NONE }.toTypedArray())
        }.build())
        assertEquals(from.transform(1, 0), ZulrahFight.tailLanding(collision, from, 2), "stops before the water")
        assertEquals(from.transform(1, 0), ZulrahFight.tailLanding(collision, from.transform(1, 0), 1), "beside the water: stays")
    }

    // ------------------------------------------------------------------ Vorkath

    @Test fun `vorkath only bites who stands beside her`() {
        assertEquals(99, VorkathRules.weight(beside = false))
        assertEquals(118, VorkathRules.weight(beside = true))
        val far = (0 until 99).map { VorkathRules.attack(it, beside = false) }
        assertTrue(VorkathRules.Attack.MELEE !in far)
        assertEquals(VorkathRules.Attack.values().toSet() - VorkathRules.Attack.MELEE, far.toSet())
    }

    @Test fun `her dragonfire follows the wiki protection table`() {
        fun cap(shield: Boolean = false, wyvern: Boolean = false, prayer: Boolean = false, resisted: Boolean = false) =
            VorkathRules.breathCap(VorkathRules.Protection(shield, wyvern, prayer, Potion.NONE), resisted)
        assertEquals(80, cap())
        assertEquals(20, cap(shield = true))
        assertEquals(25, cap(wyvern = true))
        assertEquals(30, cap(prayer = true))
        assertEquals(0, VorkathRules.breathDamage(20, Potion.SUPER_ANTIFIRE))
        assertEquals(20, VorkathRules.breathDamage(30, Potion.ANTIFIRE))
    }

    @Test fun `the bomb hurts half beside it and nothing two tiles away`() {
        assertEquals(listOf(120, 60, 0), (0..2).map { VorkathRules.fireballDamage(120, it) })
    }

    @Test fun `the spawn hits for its remaining hitpoints`() {
        assertEquals(60, VorkathRules.spawnDamage(38))
        assertEquals(0, VorkathRules.spawnDamage(0))
        assertEquals(30, VorkathRules.spawnDamage(19))
    }

    @Test fun `acid never lies under her and always under the player`() {
        val random = Random(7)
        repeat(50) {
            val me = VorkathRules.Spot(2272, 4054)
            val pools = VorkathRules.acidSpots(me) { random.nextInt(3) }
            assertTrue(me in pools)
            assertTrue(pools.none { it.x in 2271..2273 && it.z in 4064..4066 }, "her middle cell stays free")
            assertTrue(pools.size in 50..57, "${pools.size} pools")
        }
    }

    // ------------------------------------------------------------------ Cerberus

    @Test fun `cerberus opens with the triple attack and saves souls and lava for lower health`() {
        val full = (1..21).associateWith { CerberusRules.special(it, 600, skip = false) }
        assertEquals(setOf(1, 11, 21), full.filterValues { it == CerberusRules.Special.TRIPLE }.keys)
        assertEquals(setOf(CerberusRules.Special.TRIPLE), full.values.filterNotNull().toSet())
        assertEquals(CerberusRules.Special.SOULS, CerberusRules.special(7, 399, skip = false))
        assertNull(CerberusRules.special(7, 400, skip = false))
        assertNull(CerberusRules.special(7, 399, skip = true))
        assertNull(CerberusRules.special(5, 200, skip = false))
        assertEquals(CerberusRules.Special.LAVA, CerberusRules.special(5, 199, skip = false))
    }

    @Test fun `a spectral shield halves the prayer a soul takes`() {
        assertEquals(30, CerberusRules.soulDrain(spectral = false))
        assertEquals(15, CerberusRules.soulDrain(spectral = true))
    }

    // ------------------------------------------------------------------ Kraken

    @Test fun `ranged is a seventh and melee nothing against the kraken`() {
        assertEquals(listOf(0, 1, 1, 7), listOf(0, 3, 7, 49).map { KrakenRules.damageTaken(HitType.RANGE, it) })
        assertEquals(0, KrakenRules.damageTaken(HitType.MELEE, 40))
        assertEquals(40, KrakenRules.damageTaken(HitType.MAGIC, 40))
        assertEquals(28, KrakenRules.Kind.KRAKEN.maxHit)
        assertEquals(2, KrakenRules.Kind.TENTACLE.maxHit)
    }

    // ------------------------------------------------------------------ Vorkath's necklace

    @Test fun `the dragonbone necklace restores the wiki's points per bone`() {
        assertEquals(1, DragonboneNecklace.points(Items.BONES))
        assertEquals(2, DragonboneNecklace.points(Items.BIG_BONES))
        assertEquals(3, DragonboneNecklace.points(Items.BABYDRAGON_BONES))
        assertEquals(4, DragonboneNecklace.points(Items.DRAGON_BONES))
        assertEquals(5, DragonboneNecklace.points(Items.SUPERIOR_DRAGON_BONES))
        assertEquals(0, DragonboneNecklace.points(Items.ANCIENT_BONES))
    }

    // ------------------------------------------------------------------ Thermonuclear smoke devil

    @Test fun `the smoke devils are imported and their smoke asks for a facemask`() {
        assertTrue(SmokeDevilDungeon.ready(), "smoke devil dungeon")
        val row = SmokeDevilDungeon.attackRow(1, "Thermonuclear smoke devil", SmokeDevilDungeon.DEF_THERMY, SmokeDevilDungeon.MAX_THERMY)
        assertEquals(listOf("face_mask", "no_face_mask"), row.attacks.map { it.condition })
        assertEquals(listOf(80, 180), row.attacks.map { it.hits.single().max })
        assertEquals(8, row.attackRange)
        assertTrue(row.attacks.all { it.anim > 0 && it.projectiles.size == 1 && it.impactGfx.size == 1 }, "animation, projectile and impact of the smoke")
        assertTrue(row.attacks[0].drains.isEmpty() && row.attacks[1].drains.size == 7 && row.attacks[1].impactRegardless)
    }

    @Test fun `the lair is inside the dungeon and holds the boss but not the tiles outside the crevice`() {
        assertEquals(36, SmokeDevilDungeon.SMOKE_DEVILS.size)
        assertTrue(SmokeDevilDungeon.SMOKE_DEVILS.all { (x, z) -> SmokeDevilDungeon.inDungeon(gg.rsmod.game.model.Tile(x, z)) })
        assertTrue(SmokeDevilDungeon.inLair(SmokeDevilDungeon.THERMY) && SmokeDevilDungeon.inDungeon(SmokeDevilDungeon.THERMY))
        assertTrue(SmokeDevilDungeon.inLair(gg.rsmod.game.model.Tile(2376, 9452)) && !SmokeDevilDungeon.inLair(gg.rsmod.game.model.Tile(2379, 9452)))
        assertTrue(!SmokeDevilDungeon.inDungeon(SmokeDevilDungeon.MOUTH))
        assertEquals("You look inside the crevice and see 2 adventurers inside the cave.", SmokeDevilDungeon.peekText(2))
        assertEquals("Kill the Thermonuclear Smoke Devil.", gg.rsmod.plugins.content.diaries.Diaries.task(SmokeDevilDungeon.DIARY_TASK)?.text)
    }

    // ------------------------------------------------------------------ Demonic gorillas

    @Test fun `a demonic gorilla follows the player's style after fifty damage`() {
        assertTrue(DemonicGorillas.ready(), "crash site cavern")
        // SPELER-20261224-38: the OSRS rule - 50 damage, however many hits it took.
        assertTrue(DemonicGorillas.switchesPrayer(1, 50) && DemonicGorillas.switchesPrayer(4, 70))
        assertTrue(!DemonicGorillas.switchesPrayer(3, 49) && !DemonicGorillas.switchesPrayer(9, 49))
        val ids = DemonicGorillas.demonicIds
        assertEquals(6, ids.size)
        val order = listOf(CombatClass.MELEE, CombatClass.RANGED, CombatClass.MAGIC)
        assertEquals(order + order, ids.map(DemonicGorillas::prayedStyle))
        assertEquals(ids[2], DemonicGorillas.variantFor(ids[0], CombatClass.MAGIC))
        assertEquals(ids[3], DemonicGorillas.variantFor(ids[5], CombatClass.MELEE))
        assertEquals(2, DemonicGorillas.torturedIds.size)
        assertEquals(null, DemonicGorillas.prayedStyle(DemonicGorillas.torturedIds.first()))
    }

    @Test fun `a gorilla picks another style, never melee when the player is out of reach, and its boulder cannot kill`() {
        for (style in listOf(CombatClass.MELEE, CombatClass.RANGED, CombatClass.MAGIC))
            assertTrue((0..5).all { DemonicGorillas.nextStyle(style, it) != style }, "another style than $style")
        assertTrue((0..5).all { DemonicGorillas.nextStyle(CombatClass.MELEE, it, melee = false) != CombatClass.MELEE })
        assertTrue((0..5).all { DemonicGorillas.nextStyle(CombatClass.RANGED, it, melee = false) == CombatClass.MAGIC })
        assertEquals(33, DemonicGorillas.boulderDamage(99))
        assertEquals(0, DemonicGorillas.boulderDamage(2))
        assertTrue(DemonicGorillas.inCavern(DemonicGorillas.CAVERN) && !DemonicGorillas.inCavern(DemonicGorillas.MOUTH))
    }

    @Test fun `the abyssal sire is imported, spits a pool one time in seven and cannot die before its last stage`() {
        assertTrue(AbyssalSireFight.ready(), "abyssal nexus")
        assertEquals(AbyssalSireRules.Melee.POOL, AbyssalSireRules.melee(13))
        assertEquals(AbyssalSireRules.Melee.DOUBLE_WHIPS, AbyssalSireRules.melee(14))
        assertEquals(AbyssalSireRules.Melee.HOOK, AbyssalSireRules.melee(99))
        assertEquals(8..26, AbyssalSireRules.poolDamage(2, 0))
        assertNull(AbyssalSireRules.poolDamage(5, 0))
        assertNull(AbyssalSireRules.poolDamage(2, 2))
        assertEquals(9, AbyssalSireRules.floored(50, 10, false))
        assertEquals(50, AbyssalSireRules.floored(50, 10, true))
        assertEquals(24, AbyssalSireRules.tentacleMax(true))
    }

    @Test fun `obor and bryophyta are imported and choose as the wiki says`() {
        assertTrue(OborFight.ready(), "obor's lair")
        assertTrue(BryophytaFight.ready(), "bryophyta's lair")
        // Obor: out of reach he stamps; the prayers decide beside him.
        for (roll in 0..5) {
            assertEquals(OborAttack.RANGED, GiantRules.oborAttack(false, false, false, roll))
            assertEquals(OborAttack.MELEE, GiantRules.oborAttack(true, false, false, roll))
        }
        assertEquals(3, (0..5).count { GiantRules.oborAttack(true, true, false, it) == OborAttack.RANGED })
        assertEquals(2, (0..5).count { GiantRules.oborAttack(true, false, true, it) == OborAttack.RANGED })
        assertTrue(GiantRules.oborApproaches(true, 2))
        assertEquals(1, (0..2).count { GiantRules.oborApproaches(false, it) })
        assertEquals(26, GiantRules.stampMax(false))
        assertEquals(13, GiantRules.stampMax(true))
        assertEquals(3, (0..11).count { GiantRules.club(it) != GiantRules.Club.PLAIN })
        assertEquals(1, (0..11).count { GiantRules.club(it) == GiantRules.Club.KNOCKDOWN })
        // Bryophyta: growthlings below three quarters, one attack in five, and none while the last ones live or just died.
        assertTrue(GiantRules.callsGrowthlings(86, 115, 0, 20, 0))
        assertTrue(!GiantRules.callsGrowthlings(87, 115, 0, 20, 0))
        assertTrue(!GiantRules.callsGrowthlings(50, 115, 1, 20, 0))
        assertTrue(!GiantRules.callsGrowthlings(50, 115, 0, 19, 0))
        assertEquals(1, (0..4).count { GiantRules.callsGrowthlings(50, 115, 0, 20, it) })
        assertEquals(0, GiantRules.bryophytaDamage(12, 1))
        assertEquals(12, GiantRules.bryophytaDamage(12, 0))
        // A growthling keeps its last hitpoint without an axe or secateurs.
        assertEquals(9, GiantRules.growthlingDamage(10, 10, false))
        assertEquals(10, GiantRules.growthlingDamage(10, 10, true))
        assertEquals(4, GiantRules.growthlingDamage(4, 10, false))
        assertTrue(GiantRules.weakEnough(2))
        assertTrue(!GiantRules.weakEnough(3))
    }

    @Test fun `the vault's dragons are imported and choose as the wiki says`() {
        assertTrue(VaultDragons.ready(), "the lithkren vault")
        // Rune: half dragonfire, a quarter magic, one lightning, one life leech.
        val rune = (0..7).map { VaultDragonRules.rune(it, lightningActive = false, fullHealth = false) }
        assertEquals(4, rune.count { it == Attack.DRAGONFIRE })
        assertEquals(2, rune.count { it == Attack.MAGIC })
        assertEquals(1, rune.count { it == Attack.LIGHTNING })
        assertEquals(1, rune.count { it == Attack.LEECH })
        // Lightning that still sparks and a leech at full health become dragonfire.
        assertEquals(6, (0..7).count { VaultDragonRules.rune(it, lightningActive = true, fullHealth = true) == Attack.DRAGONFIRE })
        // Adamant: half dragonfire, then magic, the poison pool and blood forfeit.
        val adamant = (0..5).map(VaultDragonRules::adamant)
        assertEquals(3, adamant.count { it == Attack.DRAGONFIRE })
        assertEquals(listOf(Attack.MAGIC, Attack.POISON, Attack.FORFEIT), adamant.drop(3))
        assertEquals(1, (0..2).count(VaultDragonRules::closeIsDistance))
        assertEquals(4..7, VaultDragonRules.lightningDamage(false))
        assertEquals(1..2, VaultDragonRules.lightningDamage(true))
        assertEquals(14..25, VaultDragonRules.poisonDamage(false))
        assertEquals(4..8, VaultDragonRules.poisonDamage(true))
        for (pick in 0..3) {
            assertEquals(2, VaultDragonRules.lightningTiles(pick).distinct().size)
            assertTrue(VaultDragonRules.lightningTiles(pick).all { (x, z) -> Math.abs(x) + Math.abs(z) == 1 })
            assertEquals(1, VaultDragonRules.splashTiles(pick, 1).size)
            assertTrue(VaultDragonRules.splashTiles(pick, 2).all { (x, z) -> Math.abs(x) + Math.abs(z) == 2 })
        }
        assertEquals(19, VaultDragonRules.forfeitDamage(99))
        assertEquals(99, VaultDragonRules.forfeitDamage(600))
        assertEquals(29, VaultDragonRules.forfeitCost(295))
        // A barrier is passed straight: one tile behind it, on the side away from the player.
        assertEquals(Tile(11, 5), LithkrenVault.behind(Tile(9, 5), Tile(10, 5)))
        assertEquals(Tile(9, 5), LithkrenVault.behind(Tile(11, 5), Tile(10, 5)))
        assertEquals(Tile(4, 9), LithkrenVault.behind(Tile(4, 11), Tile(4, 10)))
    }
}
