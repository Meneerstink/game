package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

class ToaKephriTests {
    // NACHTRUN 20-11 B2 (dossier DUNG-ONDERZOEK.txt, owner video 4AqB1Tf1LhQ): the strike throws the player to the wall and the piles fall on EVERY
    // tile of the line from the platform edge (distance 3 from Kephri's centre) to the wall, landing tile included; repeat strikes on the same
    // line stack (no new piles); a pile that lands on the player pushes them to a free tile.
    @Test fun `dung strike fills the whole line from the platform edge to the wall and later strikes on the same line stack`() {
        val centre = Tile(3202, 3202)
        for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            val f = ToaTestFixture()
            val p = mockk<Player>(relaxed = true)
            every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
            every { p.isOnline } returns true
            every { p.isDead() } returns false
            val start = Tile(centre.x + dx * 4, centre.z + dz * 4)
            var playerTile = start
            every { p.tile } answers { playerTile }
            every { p.teleportTo(any<Tile>()) } answers { playerTile = firstArg() }
            val s = io.mockk.spyk(KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p))))
            s.autoDirector = {}; s.specialDirector = {}
            var removed = 0
            val placedSources = mutableListOf<Int>()
            every { s.placeObject(any(), any(), any()) } answers { placedSources += firstArg<Int>(); { removed++; Unit } }
            every { f.world.collision.isClipped(any<Tile>()) } returns false
            every { f.world.collision.canStep(any<Tile>(), any<gg.rsmod.game.model.Direction>()) } answers {
                val tile = firstArg<Tile>()
                val direction = secondArg<gg.rsmod.game.model.Direction>()
                tile.transform(direction.getDeltaX(), direction.getDeltaZ()) !in s.dung
            }
            s.dungDirector(s, listOf(p)); repeat(14) { s.cycle() } // strike 3 + fall start 3 + spread 1 + pile drop 3
            val firstLine = s.dung.toSet()
            val expected = (3..(4 + KephriCombat.DUNG_RAY_MAX)).map { k -> Tile(centre.x + dx * k, centre.z + dz * k) }.toSet()
            assertEquals(expected, firstLine, "$dx,$dz: dung covers every tile from the platform edge to the wall")
            assertEquals(setOf(45504), placedSources.toSet(), "OSRS KEPHRI_DUNG must replace the projectile-blocking static decor")
            assertTrue(playerTile !in s.dung, "a pile that lands on the player pushes them onto a free tile")
            playerTile = start
            s.dungDirector(s, listOf(p)); repeat(14) { s.cycle() }
            assertEquals(firstLine, s.dung, "a second strike on the same line stacks instead of adding or rotating piles")
            s.newPhase()
            assertEquals(firstLine, s.dung, "changing phase does not expire dung")
            s.close(); s.close()
            assertEquals(firstLine.size, removed, "each original pile is removed once at encounter cleanup")
        }
    }

    @Test fun `Agile retreat consumes two real movement steps and respects a solid destination tile`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        val collision = gg.rsmod.game.model.collision.CollisionManager(gg.rsmod.game.model.region.ChunkSet(f.world))
        every { f.world.collision } returns collision; every { f.world.chunks } returns collision.chunks
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { p.world } returns f.world
        every { f.world.definitions.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers {
            gg.rsmod.game.fs.def.VarbitDef(secondArg())
        }
        every { p.equipmentBonuses } returns IntArray(18)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        var playerTile = Tile(3200, 3200)
        every { p.tile } answers { playerTile }
        val scarab = gg.rsmod.game.model.entity.Npc(2, Tile(3201, 3200), f.world)
        f.world.spawn(scarab)
        scarab.combatDef = KephriCombat.AGILE_STATS.definition(ToaTestContext()); scarab.setCurrentLifepoints(30)
        scarab.naivePathfinding = true; scarab.ignoresEntityCollision = true
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.agile += scarab; s.children += scarab; s.applyBonuses(scarab)
        s.autoDirector = {}; s.specialDirector = {}
        s.cycle(); scarab.movementQueue.cycle()
        assertEquals(Tile(3203, 3200), scarab.tile, "FORCED_RUN must move two tiles even without player run enabled")
        collision.applyUpdate(gg.rsmod.game.model.collision.CollisionUpdate.Builder().apply {
            setType(gg.rsmod.game.model.collision.CollisionUpdate.Type.ADD)
            putTile(Tile(3205, 3200), false, *gg.rsmod.game.model.Direction.NESW)
        }.build())
        playerTile = Tile(3202, 3200)
        s.cycle(); scarab.movementQueue.cycle()
        assertEquals(Tile(3204, 3200), scarab.tile, "the first retreat step is valid; the solid second tile is not")
        s.cycle(); scarab.movementQueue.cycle()
        assertEquals(Tile(3204, 3200), scarab.tile, "continued pressure cannot push a scarab through the blocked edge")
        s.close(); assertFalse(scarab.isSpawned())
    }
    @Test fun `Agile retreats at running speed between attacks and stops at a real blocked edge`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        // Generic relaxed AttributeMap.get otherwise invents Object for the prayer-book String.
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { p.world } returns f.world
        // Do not let the generic relaxed DefinitionSet invent an untyped Definition.
        every { f.world.definitions.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers {
            gg.rsmod.game.fs.def.VarbitDef(secondArg())
        }
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3200, 3200)
        every { p.equipmentBonuses } returns IntArray(18)
        val scarab = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        every { scarab.tile } returns Tile(3201, 3200)
        every { scarab.isSpawned() } returns true; every { scarab.isDead() } returns false
        every { scarab.world } returns f.world
        every { scarab.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { scarab.equipmentBonuses } returns IntArray(18)
        val east = gg.rsmod.game.model.Direction.EAST
        every { f.world.collision.canStep(Tile(3201, 3200), east) } returns true
        every { f.world.collision.canStep(Tile(3202, 3200), east) } returns true
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.agile += scarab; s.autoDirector = {}; s.specialDirector = {}
        repeat(2) { s.cycle() }
        io.mockk.verify(exactly = 2) {
            scarab.walkTo(Tile(3203, 3200), gg.rsmod.game.model.MovementQueue.StepType.FORCED_RUN)
        }
        every { f.world.collision.canStep(Tile(3202, 3200), east) } returns false
        s.cycle()
        io.mockk.verify(exactly = 1) {
            scarab.walkTo(Tile(3202, 3200), gg.rsmod.game.model.MovementQueue.StepType.FORCED_RUN)
        }
        s.close()
    }
    @Test fun `Agile hatch ignores raid level while preserving infobox group health`() = withToaNpcMappings(11728, 11729) {
        val s = KephriCombat.Session(ToaTestFixture().npc, ToaTestContext(partySize = 8, raidLevel = 600, pathLevel = 6))
        s.autoDirector = {}; s.specialDirector = {}
        s.incubation(mapOf(Tile(3205, 3205) to true), 2, 24, 2); repeat(3) { s.cycle() }
        val scarab = s.agile.single()
        assertEquals(174, scarab.getCurrentLifepoints()); assertEquals(40, scarab.stats.getCurrentLevel(4))
        assertEquals(5, scarab.stats.getCurrentLevel(2)); s.close()
    }
    @Test fun `arcane follows specific one-hit39 threshold and third player hit includes a miss`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3200, 3200)
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p), raidLevel = 150))
        val start = Tile(3208, 3196); val next = Tile(3196, 3208)
        val scarab = assertNotNull(s.spawnOverlord(ToaBossNpcs.ARCANE, start))
        fun hit(damage: Int, type: gg.rsmod.plugins.api.HitType = gg.rsmod.plugins.api.HitType.MELEE) {
            scarab.hitModifier!!.invoke(gg.rsmod.game.model.Hit.Builder().addHit(damage, type.id).build().also { it.source = p; it.sourceMaxHit = 50 })
        }
        hit(20); hit(20)
        assertEquals(start, scarab.tile, "two20s in four ticks are not one39+ hit")
        hit(0, gg.rsmod.plugins.api.HitType.BLOCK)
        assertEquals(next, scarab.tile)
        hit(39); assertNotEquals(next, scarab.tile)
        s.close()
    }
    @Test fun `default specials hatch only two dark eggs and reset removes the resulting scarabs`() = withToaNpcMappings(11728, 11729) {
        val f = ToaTestFixture(); val s = KephriCombat.Session(f.npc, ToaTestContext())
        repeat(72) { s.cycle() } // ToA Extended cadence: 3 fireballs, dung tick18, 5 fireballs, eggs tick54, hatch 15 ticks later (69).
        assertTrue(s.eggs.isEmpty()); assertEquals(2, s.agile.size)
        val children = s.agile.toList()
        s.close()
        assertTrue(children.none { it.isSpawned() }); assertTrue(s.children.isEmpty())
    }
    @Test fun `raid extremes and path level scale Kephri health and damage`() {
        // TOA-INVOCATIONS 1b: path level 6 = x1.33 (Wiki). Rows: path, solo hp, group hp, solo damage, group damage.
        for ((path, soloHp, groupHp, soloDmg, groupDmg) in listOf(listOf(0, 150, 2958, 24, 60), listOf(6, 199, 3934, 31, 79))) {
            val solo = ToaTestContext(pathLevel = path)
            val group = ToaTestContext(raidLevel = 600, partySize = 8, pathLevel = path)
            assertEquals(soloHp, KephriCombat.STATS.definition(solo).lifepoints) // OSRS 150
            assertEquals(groupHp, KephriCombat.STATS.definition(group).lifepoints) // 150 x 850/250 x 5.8 x path
            assertEquals(272, KephriCombat.STATS.definition(group).stats[2])
            assertEquals(soloDmg, ToaScale.damage(24, solo)); assertEquals(groupDmg, ToaScale.damage(24, group))
            assertEquals(8, ToaProtection.damage(24, true, 1, 3))
            assertEquals(20, ToaProtection.damage(60, true, 1, 3))
        }
    }
    @Test fun `specific Soldier swarm restores final health independently of passive regeneration`() {
        val f = ToaTestFixture(); val root = gg.rsmod.game.model.entity.Npc(1, Tile(3200, 3200), f.world)
        f.world.spawn(root)
        val s = KephriCombat.Session(root, ToaTestContext())
        s.configure(); s.phase = KephriCombat.Phase.FINAL
        assertNotNull(s.spawnOverlord(ToaBossNpcs.SOLDIER, Tile(3205, 3205)))
        root.setCurrentLifepoints(40)
        repeat(9) { s.cycle() }
        assertEquals(54, root.getCurrentLifepoints()) // two full-health Soldier pulses of7 at ticks0/8.
        s.close()
    }
    @Test fun `eggs and swarms select max damage before accuracy for points and XP`() = withToaNpcMappings(11723, 11728, 11729) {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3200, 3200)
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.incubation(mapOf(Tile(3205, 3205) to true), 6, 24, 2)
        val egg = s.eggs.keys.single()
        assertEquals(gg.rsmod.plugins.content.combat.PlayerAttackRules.Rule.MAX_HIT,
            ToaEncounter.playerAttackRule(p, egg, gg.rsmod.plugins.api.HitType.MELEE))
        assertEquals(gg.rsmod.plugins.content.combat.PlayerAttackRules.Rule.MAX_HIT,
            ToaEncounter.playerAttackRule(p, egg, gg.rsmod.plugins.api.HitType.RANGE))
        s.shieldBreaks = 1; s.phase = KephriCombat.Phase.RECHARGE
        s.swarms(List(28) { (if (it == 0) 0 else 1000) to Tile(3208, 3208) }, List(28) { 0 }, { 10 }, 172)
        val swarm = s.children.single { it !== egg }
        assertEquals(40, swarm.attr[gg.rsmod.plugins.content.combat.formula.ElementalWeakness.INSTANCE]!!.percent)
        assertEquals(gg.rsmod.plugins.content.combat.PlayerAttackRules.Rule.MAX_HIT,
            ToaEncounter.playerAttackRule(p, swarm, gg.rsmod.plugins.api.HitType.MAGIC))
        s.close()
        assertNull(ToaEncounter.playerAttackRule(p, egg, gg.rsmod.plugins.api.HitType.MAGIC))
    }
    @Test fun `the specific egg source makes dark eggs hatch without a light egg explosion`() = withToaNpcMappings(11728, 11729) {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3205, 3205)
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.autoDirector = {}; s.specialDirector = {}
        s.incubation(mapOf(Tile(3205, 3205) to true), 2, 24, 2)
        repeat(3) { s.cycle() }
        assertEquals(1, s.agile.size)
        io.mockk.verify(exactly = 0) { p.addHit(any()) }
        s.close()
    }
    @Test fun `removed participant cannot hatch into a target and reset removes every egg`() = withToaNpcMappings(11728, 11729) {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3200, 3200)
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.incubation(mapOf(Tile(3205, 3205) to true), 2, 24, 2)
        val egg = s.eggs.keys.single()
        every { p.isOnline } returns false
        assertNull(ToaEncounter.playerAttackRule(p, egg, gg.rsmod.plugins.api.HitType.MELEE))
        s.close(); repeat(4) { s.cycle() }
        assertFalse(egg.isSpawned()); assertTrue(s.agile.isEmpty())
    }
    @Test fun `autonomous shield phase keeps six tick fireball cadence before a special`() {
        val f = ToaTestFixture(); val s = KephriCombat.Session(f.npc, ToaTestContext())
        var autos = 0; var specials = 0
        s.autoDirector = { autos++ }; s.specialDirector = { specials++ }
        repeat(25) { s.cycle() }
        // ToA Extended Kephri: three fireballs, then the special REPLACES the fourth attack (tick 18), then fireballs again.
        assertEquals(4, autos); assertEquals(1, specials)
        assertEquals(KephriCombat.Phase.SHIELD, s.phase)
    }
    @Test fun `Kephri carries the kalphite tag used by the Keris combat formulas`() {
        assertTrue(gg.rsmod.plugins.api.NpcSpecies.KALPHITE in KephriCombat.STATS.definition(ToaTestContext()).species)
    }
    @Test fun `source infobox shield is150 and final health is80, not summary200`() {
        assertEquals(ToaDuration.boss(150), KephriCombat.STATS.hp); assertEquals(ToaDuration.boss(80), KephriCombat.FINAL_HP)
        assertEquals(6, KephriCombat.STATS.speed)
        assertEquals(80, KephriCombat.STATS.defence)
    }
    @Test fun `More Overlords adds the soldier to the first break and the spitter to the second`() {
        assertEquals(setOf(ToaBossNpcs.SPITTING), KephriCombat.overlords(1, false))
        assertEquals(setOf(ToaBossNpcs.SPITTING, ToaBossNpcs.SOLDIER), KephriCombat.overlords(1, true))
        assertEquals(setOf(ToaBossNpcs.SOLDIER, ToaBossNpcs.ARCANE), KephriCombat.overlords(2, false))
        assertEquals(setOf(ToaBossNpcs.SOLDIER, ToaBossNpcs.ARCANE, ToaBossNpcs.SPITTING), KephriCombat.overlords(2, true))
        assertTrue(KephriCombat.overlords(3, true).isEmpty())
    }
    @Test fun `first intermission schedule is28 swarms, second is24 without invented final batch`() {
        assertEquals(28, KephriCombat.swarmCount(1)); assertEquals(24, KephriCombat.swarmCount(2))
        assertEquals(18, KephriCombat.healingSwarms(1)); assertEquals(14, KephriCombat.healingSwarms(2))
        assertEquals(List(4) { 4 } + List(4) { 3 } + List(4) { 2 } + List(16) { 1 }, (0..27).map(KephriCombat::firstSwarmInterval))
        assertFailsWith<IllegalArgumentException> { KephriCombat.firstSwarmInterval(28) }
    }
    @Test fun `misses count toward arcane relocation but party size changes threshold from3 to10`() {
        assertEquals(3, KephriCombat.arcaneHitCount(1)); assertEquals(10, KephriCombat.arcaneHitCount(8))
    }
    @Test fun `Blowing Mud targets two players per dung, solo stays one`() {
        val f = ToaTestFixture()
        val party = List(3) { mockk<Player>(relaxed = true) }
        party.forEach { p -> every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3200, 3200) }
        val s = KephriCombat.Session(f.npc, ToaTestContext(players = party, partySize = 3, invocations = setOf("Blowing Mud")))
        assertEquals(listOf(party[0], party[1]), s.dungTargets())
        assertEquals(listOf(party[2], party[0]), s.dungTargets())
        assertEquals(1, KephriCombat.dungTargetCount(false, 3)); assertEquals(3, KephriCombat.darkEggs(true, 0)); assertEquals(5, KephriCombat.darkEggs(true, 2))
        val solo = KephriCombat.Session(f.npc, ToaTestContext(players = party.take(1), invocations = setOf("Blowing Mud")))
        assertEquals(party.take(1), solo.dungTargets())
    }
    @Test fun `third shield break enters final phase once, with no fourth recharge`() {
        val f = ToaTestFixture(); val s = KephriCombat.Session(f.npc, ToaTestContext())
        s.breakShield(); assertEquals(KephriCombat.Phase.RECHARGE, s.phase)
        s.finishRecharge(100); s.breakShield(); assertEquals(KephriCombat.Phase.RECHARGE, s.phase)
        s.finishRecharge(100); s.breakShield(); assertEquals(KephriCombat.Phase.FINAL, s.phase)
        assertEquals(3, s.shieldBreaks)
        s.breakShield(); assertEquals(3, s.shieldBreaks)
    }
    @Test fun `bomber autos continue during recharge while shield specials are suspended`() {
        val s = KephriCombat.Session(ToaTestFixture().npc, ToaTestContext())
        s.phase = KephriCombat.Phase.RECHARGE
        var bombers = 0; var specials = 0
        s.autoDirector = { bombers++ }; s.specialDirector = { specials++ }
        repeat(13) { s.cycle() }
        assertEquals(3, bombers); assertEquals(0, specials)
    }
    @Test fun `overlord defence stays80 atRL600 and minions retain Kalphite and Fire50 weakness`() {
        val s = KephriCombat.Session(ToaTestFixture().npc, ToaTestContext(raidLevel = 600, partySize = 8, pathLevel = 6))
        val child = assertNotNull(s.spawnOverlord(ToaBossNpcs.ARCANE, Tile(3205, 3205)))
        assertEquals(80, child.combatDef.stats[2]); assertEquals(80, child.stats.getCurrentLevel(2))
        assertEquals(340, child.combatDef.stats[3])
        assertTrue(gg.rsmod.plugins.api.NpcSpecies.KALPHITE in child.combatDef.species)
        val weakness = child.attr[gg.rsmod.plugins.content.combat.formula.ElementalWeakness.INSTANCE]!!
        assertEquals(50, weakness.percent)
        s.close(); assertFalse(child.isSpawned())
    }
    @Test fun `real lethal shield hits never start NPC death and the third break leaves80 real health`() {
        val f = ToaTestFixture()
        val root = gg.rsmod.game.model.entity.Npc(1, Tile(3200, 3200), f.world)
        f.world.spawn(root)
        val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3200, 3200)
        val s = KephriCombat.Session(root, ToaTestContext(players = listOf(p)))
        s.configure()
        fun strike(amount: Int) {
            val hit = gg.rsmod.game.model.Hit.Builder().addHit(amount, gg.rsmod.plugins.api.HitType.MELEE.id).build()
            hit.source = p; hit.sourceMaxHit = amount
            root.addHit(hit); root.hitsCycle()
        }
        strike(150)
        assertEquals(KephriCombat.Phase.RECHARGE, s.phase); assertEquals(1, root.getCurrentLifepoints())
        s.finishRecharge(100); strike(100)
        assertEquals(KephriCombat.Phase.RECHARGE, s.phase); assertEquals(1, root.getCurrentLifepoints())
        s.finishRecharge(100); strike(100)
        assertEquals(KephriCombat.Phase.FINAL, s.phase); assertEquals(KephriCombat.FINAL_HP, root.getCurrentLifepoints())
        assertEquals(KephriCombat.FINAL_HP, root.getMaximumLifepoints()); assertEquals(3, s.shieldBreaks)
        assertEquals(35, root.attr[gg.rsmod.plugins.content.combat.formula.ElementalWeakness.INSTANCE]!!.percent)
        s.close(); assertTrue(s.children.isEmpty())
    }
    @Test fun `reset clears dung collision callbacks exactly once and cancels eggs and swarms`() {
        val s = KephriCombat.Session(ToaTestFixture().npc, ToaTestContext())
        var removed = 0; var lateHatch = 0
        s.cleanupDung += { removed++ }; s.dung += Tile(3200, 3200)
        s.later(2) { lateHatch++ }; s.close(); s.close(); repeat(5) { s.cycle() }
        assertEquals(1, removed); assertEquals(0, lateHatch); assertTrue(s.dung.isEmpty())
    }
}

/** Mechanics tests use isolated local ids when Claude's concurrently generated import manifest is incomplete.
 * This supplies no cache data and proves no visual import. The real import preflight remains a separate handoff gate.
 */
internal fun withToaNpcMappings(vararg osrsIds: Int, block: () -> Unit) {
    val reader = gg.rsmod.plugins.content.activity.toa.ToaIds
    io.mockk.mockkObject(reader)
    try {
        every { reader.npc(any()) } answers {
            val source = firstArg<Int>()
            if (source in osrsIds) 20000 + source - 11600 else callOriginal()
        }
        block()
    } finally { io.mockk.unmockkObject(reader) }
}
