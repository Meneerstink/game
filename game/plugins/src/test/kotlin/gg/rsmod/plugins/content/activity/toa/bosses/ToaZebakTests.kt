package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import kotlin.test.*

class ToaZebakTests {
    @Test fun `body and tail share the OSRS model origin and face the eastern platform in translated raids`() {
        // Cache2686 NPC11730/11731 both size9, models46399/46400 share origin (adjacent z bounds44/47).
        // Map15700 and the Wiki fighting screenshot place the platform to their east, not their south.
        for (origin in listOf(Tile(3917, 5404), Tile(10397, 284))) {
            val f = ToaTestFixture()
            io.mockk.every { f.npc.spawnTile } returns origin
            io.mockk.every { f.npc.tile } returns origin
            io.mockk.every { f.world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, any()) } answers {
                gg.rsmod.game.fs.def.NpcDef(secondArg()).apply { size = 9 }
            }
            val s = ZebakCombat.Session(f.npc, ToaTestContext())
            s.configure()
            val tail = assertNotNull(s.tail)
            assertEquals(origin, tail.spawnTile)
            assertEquals(9, tail.getSize())
            assertEquals(Direction.EAST, tail.faceDirection)
            assertTrue(tail.static)
            io.mockk.verify(exactly = 1) { f.npc.setSpawnFacing(Direction.EAST) }
            io.mockk.verify(exactly = 1) { f.npc.static = true }
            s.close()
            assertFalse(tail.isSpawned(), "reset must remove the joined tail with the body")
        }
    }

    @Test fun `water crocodiles use NPC11741 combat data rather than the Crondis NPC11705 infobox`() {
        // Immutable cache2686 npc-defs.json:11741, op74=250/op76=70/params14=2/params10=0.
        val f = ToaTestFixture(); val p = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true); io.mockk.every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        io.mockk.every { p.isOnline } returns true; io.mockk.every { p.isDead() } returns false
        val s = ZebakCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        io.mockk.every { p.tile } returns s.centre.transform(9, 0)
        s.enterWater(p, p.tile)
        val croc = s.children.single()
        assertEquals(ToaBossNpcs.local(11741), croc.id)
        assertEquals(250, croc.stats.getCurrentLevel(0)); assertEquals(70, croc.stats.getCurrentLevel(1))
        assertEquals(2, croc.combatDef.attackSpeed); assertEquals(0, croc.equipmentBonuses[11])
        assertEquals(8.0, gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula.getMaxHit(croc, p, 1.0, 1.0))
        assertEquals(8, ZebakCombat.CROC_MAX_HIT)
        s.close(); assertFalse(croc.isSpawned())
    }
    @Test fun `a wave over the platform edge moves the player into the walk-blocked moat`() {
        // Wiki Zebak (Tidal Waves): 'If the wave pushes the player over into the water, they will need to quickly scale back up a ramp'.
        val f = ToaTestFixture(); val p = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true); io.mockk.every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        io.mockk.every { p.isOnline } returns true; io.mockk.every { p.isDead() } returns false
        val s = ZebakCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        val edge = s.centre.transform(0, 8)
        io.mockk.every { p.tile } returns edge
        io.mockk.every { f.world.collision.canStep(any(), any()) } returns false // the moat is walk-blocked (cache2686 15700)
        s.wave(listOf(edge), Direction.NORTH, 1, 1, 8) { pl, tile -> s.enterWater(pl, tile) }
        io.mockk.verify { p.teleportTo(s.centre.transform(0, 9)) }
        assertEquals(1, s.children.count { it.id == ToaBossNpcs.local(11741) }, "a moat crocodile joins the player in the water")
        s.close()
    }
    @Test fun `autonomous director attacks at published intervals and queues threshold special only once`() {
        val f = ToaTestFixture()
        io.mockk.every { f.npc.getMaximumLifepoints() } returns 580
        io.mockk.every { f.npc.getCurrentLifepoints() } returns 493
        val s = ZebakCombat.Session(f.npc, ToaTestContext())
        var autos = 0; var specials = 0
        s.autoSelector = { autos++; ToaAutoAttack(16, CombatClass.RANGED, 4) }
        s.specialDirector = { _, kind -> assertEquals(ZebakCombat.Special.ROAR, kind); specials++ }
        repeat(15) { s.cycle() }
        assertEquals(3, autos); assertEquals(1, specials); assertEquals(1, s.thresholdIndex)
    }
    @Test fun `legacy path level never changes base seven tick and enraged four tick speed`() {
        assertEquals(List(7) { 7 }, (0..6).map { ZebakCombat.attackInterval(false, it) })
        assertEquals(List(7) { 4 }, (0..6).map { ZebakCombat.attackInterval(true, it) })
    }
    @Test fun `ranged and magic remain fully blocked even with an obsolete Quiet Prayers flag`() {
        assertEquals(0, ToaProtection.damage(16, true))
        assertEquals(1, ToaProtection.damage(16, true, quiet = true)) // Quiet Prayers: 10% through (TOA-INVOCATIONS 1b)
        assertEquals(16, ToaProtection.damage(16, false))
    }
    @Test fun `autos have separate 38 melee and 16 ranged magic maxima, with group-independent damage`() {
        val zero = ToaTestContext()
        assertEquals(38, ZebakCombat.maxHit(CombatClass.MELEE, zero))
        assertEquals(16, ZebakCombat.maxHit(CombatClass.RANGED, zero))
        assertEquals(16, ZebakCombat.maxHit(CombatClass.MAGIC, zero))
        val high = zero.copy(raidLevel = 600, partySize = 8, pathLevel = 6)
        assertEquals(53, ZebakCombat.maxHit(CombatClass.RANGED, high)) // path 6 = x1.33 (TOA-INVOCATIONS 1b)
        assertEquals(126, ZebakCombat.maxHit(CombatClass.MELEE, high))
    }
    @Test fun `enrage is below a quarter and clears every queued threshold`() {
        assertFalse(ZebakCombat.enraged(145, 580))
        assertTrue(ZebakCombat.enraged(144, 580))
        val f = ToaTestFixture()
        val s = ZebakCombat.Session(f.npc, ToaTestContext())
        s.pending.addLast(ZebakCombat.Special.ROAR)
        s.pending.addLast(ZebakCombat.Special.WAVES)
        io.mockk.every { f.npc.getMaximumLifepoints() } returns 580
        io.mockk.every { f.npc.getCurrentLifepoints() } returns 144
        s.cycle()
        assertTrue(s.isEnraged); assertTrue(s.pending.isEmpty())
        repeat(10) { s.cycle() }
        assertTrue(s.pending.isEmpty(), "crossing four thresholds during enrage must not enqueue delayed specials")
    }
    @Test fun `Upset Stomach swaps acid and jug areas, base encounter keeps base acid size`() {
        assertEquals(2, ZebakCombat.waterRadius(false)); assertEquals(1, ZebakCombat.waterRadius(true)) // Upset Stomach: jugs 3x3
        assertEquals(1, ZebakCombat.acidRadius(false)); assertEquals(2, ZebakCombat.acidRadius(true)) // Upset Stomach: acid 5x5
        val f = ToaTestFixture()
        val s = ZebakCombat.Session(f.npc, ToaTestContext())
        s.addAcid(Tile(3200, 3200)); assertEquals(9, s.acid.size)
        val upset = ZebakCombat.Session(f.npc, ToaTestContext(invocations = setOf("Upset Stomach")))
        upset.addAcid(Tile(3200, 3200)); assertEquals(25, upset.acid.size) // Strategies 896: 5x5
    }

    @Test fun `a newly landed acid pool cannot hit until the next tick`() {
        val f = ToaTestFixture()
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { player.isOnline } returns true
        val session = ZebakCombat.Session(f.npc, ToaTestContext(players = listOf(player)))
        io.mockk.every { player.tile } returns session.centre
        session.nextAttack = 100
        var exposures = 0
        session.acidDirector = { _, _ -> exposures++ }
        session.later(1) { session.addAcid(player.tile) }

        repeat(2) { session.cycle() }
        assertEquals(0, exposures)
        session.cycle()
        assertEquals(1, exposures)
    }

    @Test fun `poison splatter always hits the impact tile, stays inside its 3x3 and never on a rock`() {
        // N609 14-11: wiki Strategies0819 'random tile ... may splatter additional times in a 3x3 radius around the impact tile'
        val f = ToaTestFixture()
        repeat(40) {
            val s = ZebakCombat.Session(f.npc, ToaTestContext())
            val impact = Tile(3200, 3200); val rock = Tile(3201, 3200)
            s.splatter(impact, listOf(rock))
            assertTrue(s.acid.any { it.x == impact.x && it.z == impact.z }, "impact tile must always be acid")
            assertTrue(s.acid.none { it.x == rock.x && it.z == rock.z }, "never acid under a rock")
            assertTrue(s.acid.all { kotlin.math.abs(it.x - impact.x) <= 1 && kotlin.math.abs(it.z - impact.z) <= 1 })
            assertTrue(s.acid.size in 1..8)
        }
    }
    @Test fun `roar safety extends three tiles behind a rock, never to the fourth or the wrong plane`() {
        val rock = Tile(100, 100)
        assertTrue(ZebakCombat.behindRock(Tile(101, 100), rock, Direction.EAST))
        assertTrue(ZebakCombat.behindRock(Tile(103, 100), rock, Direction.EAST))
        assertFalse(ZebakCombat.behindRock(Tile(104, 100), rock, Direction.EAST))
        assertFalse(ZebakCombat.behindRock(Tile(101, 100, 1), rock, Direction.EAST))
        assertFalse(ZebakCombat.behindRock(Tile(100, 101), rock, Direction.EAST))
    }
    @Test fun `three roars consume a rock once per wave even without players behind it`() {
        val f = ToaTestFixture(); val s = ZebakCombat.Session(f.npc, ToaTestContext())
        val rock = ZebakCombat.Rock(Tile(3202, 3202)); s.rocks += rock
        s.roar(firstImpact = 1, spacing = 2, baseDamage = 1, direction = Direction.SOUTH)
        repeat(7) { s.cycle() }
        assertEquals(0, rock.hp)
    }
    @Test fun `every two path levels narrow the wave gap by one tile`() {
        assertEquals(listOf(5, 5, 4, 4, 3, 3, 2), (0..6).map { ZebakCombat.narrowedGap(5, it) }) // Wiki Zebak 97
    }
    @Test fun `close removes persistent acid rocks and queued roar without late damage`() {
        val f = ToaTestFixture(); val s = ZebakCombat.Session(f.npc, ToaTestContext())
        val rock = ZebakCombat.Rock(Tile(3202, 3202)); s.rocks += rock; s.addAcid(rock.tile)
        s.roar(2, 2, 1, Direction.SOUTH); s.close(); repeat(10) { s.cycle() }
        assertTrue(s.acid.isEmpty()); assertTrue(s.rocks.isEmpty()); assertEquals(150, rock.hp)
    }
}
