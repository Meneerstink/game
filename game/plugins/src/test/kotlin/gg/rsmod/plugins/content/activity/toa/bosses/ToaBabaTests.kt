package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.combat.PlayerAttackRules
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

class ToaBabaTests {
    @Test fun `a baboon keeps approaching its sarcophagus on every tick and opens it with four tick hits`() {
        val f = ToaTestFixture()
        val s = BabaCombat.Session(f.npc, ToaTestContext())
        val coffin = Tile(3200, 3206)
        s.coffinTiles = mapOf(coffin to 3)
        s.configure(); s.nextAttack = Int.MAX_VALUE
        val baboon = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        every { baboon.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { baboon.isSpawned() } returns true; every { baboon.isDead() } returns false
        every { baboon.tile } returns Tile(3200, 3200)
        s.baboons += baboon
        repeat(5) { s.cycle() }
        io.mockk.verify(exactly = 5) { baboon.walkTo(coffin) }
        every { baboon.tile } returns coffin.transform(0, -1)
        val openId = assertNotNull(ToaBossFx.loc(45753))
        repeat(15) { s.cycle() } // hits at ticks 8,12,16: 60 of the 90 coffin HP
        io.mockk.verify(exactly = 0) { f.world.spawn(match<gg.rsmod.game.model.entity.DynamicObject> { it.id == openId }) }
        repeat(5) { s.cycle() } // ticks 20 and 24: fifth hit opens the coffin
        io.mockk.verify(exactly = 1) { f.world.spawn(match<gg.rsmod.game.model.entity.DynamicObject> { it.id == openId }) }
        s.close(); repeat(10) { s.cycle() }
        io.mockk.verify(exactly = 5) { baboon.walkTo(coffin) }
    }

    @Test fun `another baboon takes over after the coffin attacker dies`() {
        val f = ToaTestFixture(); val s = BabaCombat.Session(f.npc, ToaTestContext())
        val coffin = Tile(3200, 3206)
        s.coffinTiles = mapOf(coffin to 3); s.configure(); s.nextAttack = Int.MAX_VALUE
        val first = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val second = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        listOf(first, second).forEach { b ->
            every { b.attr } returns gg.rsmod.game.model.attr.AttributeMap()
            every { b.isSpawned() } returns true; every { b.isDead() } returns false
            every { b.tile } returns Tile(3200, 3200)
            s.baboons += b
        }
        s.cycle()
        every { first.isDead() } returns true
        repeat(12) { s.cycle() }
        io.mockk.verify(exactly = 1) { first.walkTo(coffin) }
        io.mockk.verify(exactly = 1) { second.walkTo(coffin) }
        s.close()
    }

    @Test fun `base shockwave is the 1447 shape - 3x3 plus one tile at distance 2 each way, 13 tiles`() {
        val c = Tile(3200, 3200)
        val tiles = BabaCombat.shockwaveTiles(c)
        assertEquals(13, tiles.size)
        for (dx in -1..1) for (dz in -1..1) assertTrue(c.transform(dx, dz) in tiles)
        listOf(2 to 0, -2 to 0, 0 to 2, 0 to -2).forEach { (dx, dz) -> assertTrue(c.transform(dx, dz) in tiles) }
        assertFalse(c.transform(2, 2) in tiles) // the old full 5x5 corner
        assertFalse(c.transform(2, 1) in tiles)
    }

    @Test fun `a walkable throne position uses normal pathing without a corrective teleport`() {
        val f = ToaTestFixture()
        every { f.world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, 1) } returns
            gg.rsmod.game.fs.def.NpcDef(1).apply { size = 5 }
        val collision = gg.rsmod.game.model.collision.CollisionManager(gg.rsmod.game.model.region.ChunkSet(f.world))
        every { f.world.collision } returns collision; every { f.world.chunks } returns collision.chunks
        val root = gg.rsmod.game.model.entity.Npc(1, Tile(3200, 3200), f.world)
        f.world.spawn(root)
        root.combatDef = BabaCombat.STATS.definition(ToaTestContext()); root.setCurrentLifepoints(380)
        root.naivePathfinding = true; root.ignoresEntityCollision = true
        root.moveTo(Tile(3215, 3200))
        val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3206, 3202)
        val s = BabaCombat.Session(root, ToaTestContext(players = listOf(p)))
        s.nextAttack = Int.MAX_VALUE; s.cycle()
        assertEquals(Tile(3215, 3200), root.tile, "an unblocked debug arena needs no throne recovery")
        assertTrue(root.movementQueue.hasDestination(), "the ordinary collision-respecting path must do the movement")
        s.close()
    }
    @Test fun `Ba-Ba actually leaves the blocked throne and walks after Rolling Stones on source collision`() {
        val f = ToaTestFixture()
        every { f.world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, 1) } returns
            gg.rsmod.game.fs.def.NpcDef(1).apply { size = 5 }
        val source = ToaSourceCollision(f.world, 15188)
        every { f.world.chunks } returns source.collision.chunks
        val root = gg.rsmod.game.model.entity.Npc(1, Tile(3804, 5406), f.world)
        f.world.spawn(root)
        root.combatDef = BabaCombat.STATS.definition(ToaTestContext())
        root.setCurrentLifepoints(380); root.naivePathfinding = true; root.ignoresEntityCollision = true
        root.moveTo(Tile(3819, 5406))
        val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3810, 5408)
        assertFalse(source.collision.canBodyStep(root.tile, 5, 5, gg.rsmod.game.model.Direction.WEST, water = false),
            "the old walkTo-only implementation cannot leave even the first throne tile")
        val s = BabaCombat.Session(root, ToaTestContext(players = listOf(p)))
        s.rolling = true; s.endRolling(); s.nextAttack = Int.MAX_VALUE
        s.cycle()
        assertEquals(Tile(3814, 5406), root.tile, "nearest complete free footprint, not an arbitrary arena teleport")
        assertTrue(root.movementQueue.hasDestination(), "the real NPC pathfinder must enqueue the chase")
        root.movementQueue.cycle()
        assertTrue(root.tile.x < 3814, "a real movement cycle must leave the throne side towards the player")
        assertFalse(source.collision.isClipped(root.tile))
        assertFalse(s.rolling)
        s.close()
    }
    @Test fun `a player can pass through a boulder side or rear without another front knockback`() {
        val rock = Tile(3815, 5402)
        val west = gg.rsmod.game.model.Direction.WEST
        for (z in 5402..5404) {
            assertTrue(BabaCombat.rollingContact(Tile(3815, z), rock, 3, west))
            assertFalse(BabaCombat.rollingContact(Tile(3816, z), rock, 3, west))
            assertFalse(BabaCombat.rollingContact(Tile(3817, z), rock, 3, west))
        }
        assertFalse(BabaCombat.rollingContact(Tile(3815, 5405), rock, 3, west))
        assertFalse(BabaCombat.rollingContact(Tile(3815, 5403, 1), rock, 3, west))
        assertTrue(BabaCombat.rollingContact(Tile(3817, 5403), rock, 3, gg.rsmod.game.model.Direction.EAST))
        assertTrue(BabaCombat.rollingContact(Tile(3816, 5402), rock, 3, gg.rsmod.game.model.Direction.SOUTH))
        assertTrue(BabaCombat.rollingContact(Tile(3816, 5404), rock, 3, gg.rsmod.game.model.Direction.NORTH))
    }
    @Test fun `default melee cutoff admits the walkable western throne edge and resumes normal combat`() {
        val f = ToaTestFixture()
        // This regression resumes a real accuracy roll after Rolling Stones.
        every { f.npc.entityType } returns gg.rsmod.game.model.EntityType.NPC
        every { f.npc.combatDef } returns BabaCombat.STATS.definition(ToaTestContext())
        every { f.npc.spawnTile } returns Tile(3804, 5406)
        every { f.npc.tile } returns Tile(3819, 5406)
        every { f.npc.getSize() } returns 5
        val p = mockk<Player>(relaxed = true)
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { p.world } returns f.world
        // Accuracy reads defence prayers through the player's actual world definitions.
        every { f.world.definitions.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers {
            gg.rsmod.game.fs.def.VarbitDef(secondArg())
        }
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.equipmentBonuses } returns IntArray(18)
        every { p.tile } returns Tile(3817, 5408)
        val s = BabaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.rolling = true
        s.incoming(Hit.Builder().addHit(1, HitType.MELEE.id).build().also { it.source = p })
        assertTrue(s.rolling, "a melee hit before the current spawn cutoff must not skip boulders")
        every { p.tile } returns Tile(3818, 5408)
        s.incoming(Hit.Builder().addHit(1, HitType.RANGE.id).build().also { it.source = p })
        assertTrue(s.rolling, "ranged from the throne edge must not skip boulders")
        s.incoming(Hit.Builder().addHit(0, HitType.BLOCK.id).build().also {
            it.source = p; it.sourceCombatClass = gg.rsmod.game.model.combat.CombatClass.MELEE
        })
        assertFalse(s.rolling, "even a melee miss at the reachable throne edge ends Rolling Stones")
        assertTrue(s.boulders.isEmpty())
        var resumed = 0
        s.specialDirector = { resumed++ }
        repeat(BabaCombat.STATS.speed + 1) { s.cycle() }
        assertEquals(1, resumed, "ordinary melee and its special counter must resume after boulders")
        assertSame(p, s.target)
        every { p.tile } returns Tile(3810, 5408)
        s.cycle()
        io.mockk.verify { f.npc.walkTo(Tile(3810, 5408)) }
        s.close()
    }
    @Test fun `default rolling goes from the cached eastern throne toward the western entrance`() {
        val f = ToaTestFixture()
        every { f.npc.getCurrentLifepoints() } returns 253; every { f.npc.getMaximumLifepoints() } returns 380
        every { f.world.collision.canStep(any<gg.rsmod.game.model.Tile>(), gg.rsmod.game.model.Direction.WEST) } returns true
        val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false; every { p.tile } returns Tile(3210, 3206)
        val s = BabaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.cycle()
        io.mockk.verify { f.npc.moveTo(Tile(3215, 3200)) } // throne dais SW (origin +15, 07-11 testclient: borders the floor)
        io.mockk.verify { p.teleportTo(Tile(3192, 3206)) }
        assertTrue(s.rolling)
        s.close()
    }
    @Test fun `the first rolling row spawns all five boulders on the floor below the throne`() {
        val f = ToaTestFixture()
        val origin = Tile(3804, 5406)
        val source = ToaSourceCollision(f.world, 15188)
        every { f.npc.spawnTile } returns origin
        every { f.npc.tile } returns origin
        every { f.npc.getCurrentLifepoints() } returns 253
        every { f.npc.getMaximumLifepoints() } returns 380

        val session = BabaCombat.Session(f.npc, ToaTestContext())
        repeat(4) { session.cycle() }
        val spawns = session.boulders.map { it.spawnTile }.toSet()
        assertEquals((5401..5413 step 3).map { Tile(3813, it) }.toSet(), spawns)
        assertTrue(source.blocksTerrain(Tile(3819, 5401)), "the source cache blocks the raised throne")
        for (spawn in spawns) {
            for (dx in 0..2) for (dz in 0..2) {
                val tile = spawn.transform(dx, dz)
                assertFalse(source.blocksTerrain(tile), "$spawn overlaps raised terrain at $tile")
            }
        }
        session.close()
    }

    @Test fun `boulder collisions use the complete footprint including its far edge`() {
        val rock = Tile(100, 100)
        assertTrue(BabaCombat.overlaps(rock, 3, Tile(102, 102), 1))
        assertFalse(BabaCombat.overlaps(rock, 3, Tile(103, 102), 1))
        assertFalse(BabaCombat.overlaps(rock, 3, Tile(101, 101, 1), 1))
        assertTrue(BabaCombat.overlaps(rock, 3, Tile(102, 102), 3))
    }
    @Test fun `all eight cached sarcophagi retain their north south facing`() {
        assertEquals(8, BabaCombat.COFFINS_OSRS.size)
        assertEquals(setOf(3803, 3808, 3813, 3818), BabaCombat.COFFINS_OSRS.keys.map { it.x }.toSet())
        assertTrue(BabaCombat.COFFINS_OSRS.all { (tile, facing) -> if (tile.z == 5400) facing == 3 else tile.z == 5416 && facing == 1 })
    }
    @Test fun `crossing rolling threshold invokes active director once and suspends autos`() {
        val f = ToaTestFixture(); every { f.npc.getCurrentLifepoints() } returns 253
        every { f.npc.getMaximumLifepoints() } returns 380
        val s = BabaCombat.Session(f.npc, ToaTestContext())
        var starts = 0; s.rollingDirector = { starts++ }
        repeat(10) { s.cycle() }
        assertEquals(1, starts); assertEquals(1, s.rollingStage); assertTrue(s.rolling)
    }
    @Test fun `default baboon count remains within published two to four for all groups`() {
        assertEquals(listOf(2, 2, 2, 2, 3, 3, 4, 4), (1..8).map(BabaCombat::baboonCount))
        // Boulderdash doubles the boulder speed, same phase length (twice the rows).
        assertEquals(6, BabaCombat.rollingInterval(false)); assertEquals(3, BabaCombat.rollingInterval(true))
        assertEquals(10, BabaCombat.rollingRows(false)); assertEquals(20, BabaCombat.rollingRows(true))
    }
    @Test fun `2025 melee prayer fully blocks Ba-Ba and ignores obsolete Quiet Prayers`() {
        assertEquals(0, ToaProtection.damage(24, true))
        assertEquals(24, ToaProtection.damage(24, false))
        assertEquals(2, ToaProtection.damage(24, true, quiet = true)) // Quiet Prayers: 10% through (TOA-INVOCATIONS 1b)
        assertEquals(24, ToaProtection.damage(24, false, quiet = true))
    }
    @Test fun `melee max and six tick speed follow context without a group damage multiplier`() {
        assertEquals(24, BabaCombat.maxHit(ToaTestContext()))
        assertEquals(60, BabaCombat.maxHit(ToaTestContext(raidLevel = 600, partySize = 8)))
        assertEquals(79, BabaCombat.maxHit(ToaTestContext(raidLevel = 600, partySize = 8, pathLevel = 6))) // path 6 = x1.33
        assertEquals(6, BabaCombat.STATS.speed)
        assertEquals(gg.rsmod.game.model.combat.StyleType.CRUSH, BabaCombat.STATS.definition(ToaTestContext()).attackStyleType)
    }
    @Test fun `rolling thresholds use thirds and can each trigger only once`() {
        assertFalse(BabaCombat.rollingThreshold(0, 254, 380))
        assertTrue(BabaCombat.rollingThreshold(0, 253, 380))
        assertFalse(BabaCombat.rollingThreshold(1, 127, 380))
        assertTrue(BabaCombat.rollingThreshold(1, 126, 380))
        assertFalse(BabaCombat.rollingThreshold(2, 0, 380))
    }
    @Test fun `ten boulder rows each have one legal cracked lane reachable from previous lane`() {
        assertTrue(BabaCombat.validCracks(listOf(1, 3, 4, 2, 0, 2, 3, 1, 0, 2)))
        assertFalse(BabaCombat.validCracks(listOf(0, 1, 2, 3, 4, 3, 2, 1, 2, 3)), "initial safe lane is one of the middle three")
        assertFalse(BabaCombat.validCracks(listOf(1, 4, 3, 2, 1, 2, 3, 2, 1, 0)), "may not shift three columns")
        assertFalse(BabaCombat.validCracks(List(9) { 2 }))
        assertEquals(listOf(25, 25, 27, 27, 31, 31, 31), (0..6).map(BabaCombat::crackedHp)) // Wiki Ba-Ba 65
        assertTrue(BabaCombat.validCracks(listOf(1, 3, 4, 2, 0, 2, 3, 1, 0, 2, 1, 3, 4, 2, 0, 2, 3, 1, 0, 2), 20))
    }
    @Test fun `boulder health follows its published half group scaling and ignores raid level`() {
        assertEquals(listOf(25, 36, 47, 55, 62, 70, 77, 85), (1..8).map { BabaCombat.boulderHp(it) })
        assertFailsWith<IllegalArgumentException> { BabaCombat.boulderHp(9) }
    }
    @Test fun `Shaking Things Up is 5x5 plus arms at three, Gotta Have Faith adds missing prayer over five, pit rows`() {
        val c = Tile(100, 100)
        assertEquals(13, BabaCombat.shockwaveTiles(c).size); assertEquals(29, BabaCombat.shakingShockwaveTiles(c).size)
        assertTrue(Tile(103, 100) in BabaCombat.shakingShockwaveTiles(c)); assertFalse(Tile(102, 102).let { it !in BabaCombat.shakingShockwaveTiles(c) })
        assertEquals(0, BabaCombat.faithBonus(99, 99)); assertEquals(19, BabaCombat.faithBonus(99, 0)); assertEquals(0, BabaCombat.faithBonus(99, 120))
        val origin = Tile(3804, 5406)
        assertTrue(BabaCombat.inPitRows(origin, Tile(3798, 5406))); assertTrue(BabaCombat.inPitRows(origin, Tile(3798, 5410)))
        assertFalse(BabaCombat.inPitRows(origin, Tile(3798, 5411))); assertFalse(BabaCombat.inPitRows(origin, Tile(3798, 5405)))
        assertEquals(3798, BabaCombat.wallX(origin))
    }
    @Test fun `rock throw spends blocker health and all blocker kinds null the player hit`() {
        assertEquals(10, BabaCombat.blockerDamage(BabaCombat.BlockerKind.DEBRIS))
        assertEquals(30, BabaCombat.blockerDamage(BabaCombat.BlockerKind.SARCOPHAGUS))
        assertEquals(12, BabaCombat.blockerDamage(BabaCombat.BlockerKind.BABOON))
        assertEquals(3, BabaCombat.BlockerKind.values().size, "players do not provide Rock Throw cover")
    }
    @Test fun `melee beyond spawn line ends rolling but a projectile cannot end it`() {
        val f = ToaTestFixture(); val s = BabaCombat.Session(f.npc, ToaTestContext())
        val p = mockk<Player>(relaxed = true)
        s.rolling = true; s.meleePastSpawnLine = { true }
        val ranged = Hit.Builder().addHit(10, HitType.RANGE.id).build().also { it.source = p }
        s.incoming(ranged); assertTrue(s.rolling)
        val melee = Hit.Builder().addHit(10, HitType.MELEE.id).build().also { it.source = p }
        s.incoming(melee); assertFalse(s.rolling)
    }
    @Test fun `death or reset invalidates a pending rolling row and removes room hazards`() {
        val f = ToaTestFixture(); val s = BabaCombat.Session(f.npc, ToaTestContext())
        s.rolling = true
        var rowSpawns = 0
        s.later(2) { rowSpawns++ }; s.endRolling(); repeat(5) { s.cycle() }
        assertEquals(0, rowSpawns)
        s.later(2) { rowSpawns++ }; s.close(); repeat(5) { s.cycle() }
        assertEquals(0, rowSpawns); assertTrue(s.boulders.isEmpty())
    }
    @Test fun `baboon max is decided before roll for points and XP and foreign players cannot damage it`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3200, 3200)
        val s = BabaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        s.summonBaboons(listOf(Tile(3205, 3205)))
        val baboon = s.baboons.single()
        assertEquals(PlayerAttackRules.Rule.MAX_HIT, ToaEncounter.playerAttackRule(p, baboon, HitType.MELEE))
        assertEquals(PlayerAttackRules.Rule.MAX_HIT, ToaEncounter.playerAttackRule(p, baboon, HitType.MAGIC))
        val outsider = mockk<Player>(relaxed = true)
        val foreign = Hit.Builder().addHit(10, HitType.MELEE.id).build().also { it.source = outsider; it.sourceMaxHit = 42 }
        baboon.hitModifier!!.invoke(foreign)
        assertEquals(0, foreign.hitmarks.single().damage)
        assertNull(ToaEncounter.playerAttackRule(outsider, baboon, HitType.MELEE))
        s.close(); assertFalse(baboon.isSpawned())
        assertNull(ToaEncounter.playerAttackRule(p, baboon, HitType.MELEE))
    }
    @Test fun `cracked boulders guarantee ranged max before the roll only`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3200, 3200)
        val s = BabaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        // The import table is owned by a concurrent import chain; this rule test only needs a scoped child actor.
        val rock = gg.rsmod.game.model.entity.Npc(2, Tile(3205, 3205), f.world)
        f.world.spawn(rock); rock.attr[ToaEncounter.MINION_SESSION] = s; s.children += rock
        s.guaranteeMaxHit(rock, rangedOnly = true)
        assertEquals(PlayerAttackRules.Rule.MAX_HIT, ToaEncounter.playerAttackRule(p, rock, HitType.RANGE))
        assertNull(ToaEncounter.playerAttackRule(p, rock, HitType.MELEE))
        assertNull(ToaEncounter.playerAttackRule(p, rock, HitType.MAGIC))
    }
    @Test fun `a launched melee miss ends rolling even if its splat is BLOCK`() {
        val f = ToaTestFixture(); val s = BabaCombat.Session(f.npc, ToaTestContext())
        val p = mockk<Player>(relaxed = true)
        s.rolling = true; s.meleePastSpawnLine = { true }
        val hit = Hit.Builder().addHit(0, HitType.BLOCK.id).build().also { it.source = p; it.sourceCombatClass = gg.rsmod.game.model.combat.CombatClass.MELEE }
        s.incoming(hit); assertFalse(s.rolling)
    }
    @Test fun `unproven baboon team mapping cannot silently create a fifth minion`() {
        val s = BabaCombat.Session(ToaTestFixture().npc, ToaTestContext())
        assertFailsWith<IllegalArgumentException> { s.summonBaboons(List(5) { Tile(3200 + it, 3200) }) }
    }
}
