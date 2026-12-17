package gg.rsmod.plugins.content.areas.watson

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.plugins.content.scrolls.ClueScrollTier
import gg.rsmod.plugins.content.scrolls.ClueItems
import io.mockk.*
import kotlin.random.Random
import kotlin.test.*

class MimicAttackTests {
    @AfterTest fun cleanup()=unmockkAll()
    private fun at(n:Double)=object:Random() { override fun nextBits(bitCount:Int)=0;override fun nextDouble()=n }
    @Test fun `attack choices use only supplied measured weights and reject impossible distributions`() {
        assertEquals(MimicAttacks.Choice.CANDY,MimicAttacks.choose(0.25,0.25,at(0.0)))
        assertEquals(MimicAttacks.Choice.FORWARD,MimicAttacks.choose(0.25,0.25,at(0.25)))
        assertEquals(MimicAttacks.Choice.MELEE,MimicAttacks.choose(0.25,0.25,at(0.5)))
        assertEquals(MimicAttacks.Choice.MELEE,MimicAttacks.choose(0.0,0.0,at(0.0)))
        for((a,b) in listOf(-0.1 to 0.0,0.7 to 0.4,Double.NaN to 0.0,0.0 to Double.POSITIVE_INFINITY))
            assertFailsWith<IllegalArgumentException> { MimicAttacks.choose(a,b,at(0.0)) }
        assertNotNull(MimicAttacks.plan) // 18-11 night run: spread/ballistics measured from uncut OSRS videos (mimic-encounter.json 'measurement').
    }
    private fun account():MimicEncounter.Session {
        mockkObject(MimicEncounter,ClueItems)
        every { ClueItems.local(23184) } returns 23729
        val defs=mockk<DefinitionSet>();every { defs.get(ItemDef::class.java,any()) } answers { ItemDef(secondArg()) }
        val world=mockk<World>(relaxed=true);every { world.currentCycle } returns 0
        val p=mockk<Player>(relaxed=true);every { p.world } returns world;every { p.isOnline } returns true
        every { p.tile } returns Tile(6417,6412,1)
        every { p.inventory } returns ItemContainer(defs,28,ContainerStackType.NORMAL)
        val box=MimicChallenge.create(23729,ClueScrollTier.ELITE);p.inventory[0]=box
        val token=MimicChallenge.begin(box)!!
        val map=mockk<InstancedMap>();every { map.area } returns Area(6400,6400,6463,6463)
        val s=MimicEncounter.Session(p,map,box,token)
        val npc=mockk<Npc>(relaxed=true);every { npc.world } returns world;every { npc.tile } returns Tile(6410,6410,1)
        every { npc.isSpawned() } returns true;every { npc.getSize() } returns 5;every { npc.timers } returns TimerMap()
        s.boss=npc;every { MimicEncounter.session(p) } returns s
        return s
    }
    @Test fun `forward checks the whole five tile body collision freeze and instance bounds`() {
        val s=account();val npc=s.boss!!;val world=s.player.world
        val collision=world.collision;val origin=npc.tile
        every { collision.canBodyStep(origin,5,5,Direction.EAST,false) } returns true
        assertTrue(MimicAttacks.forward(s));verify(exactly=1) { npc.moveTo(Tile(6411,6410,1)) }
        npc.timers[FROZEN_TIMER]=10;assertFalse(MimicAttacks.forward(s));npc.timers.remove(FROZEN_TIMER)
        every { collision.canBodyStep(origin,5,5,Direction.EAST,false) } returns false
        assertFalse(MimicAttacks.forward(s))
        every { npc.tile } returns Tile(6459,6410,1);every { s.player.tile } returns Tile(6463,6412,1)
        assertFalse(MimicAttacks.forward(s))
        verify(exactly=1) { npc.moveTo(any<Tile>()) }
    }
    @Test fun `six actual candy projectiles preserve measured deadline Zenyte colour order and fixed launch position`() {
        val s=account();val world=s.player.world
        every { world.collision.isClipped(any()) } returns false
        every { world.collision.raycast(any(),any(),any()) } returns true
        // Synthetic ballistics test the transport contract; these are NOT OSRS constants.
        val pattern=MimicAttacks.Plan(listOf(0 to 0,1 to 0,2 to 0,0 to 1,1 to 1,2 to 1),MimicAttacks.Flight(80,0,32,0,30))
        val projectiles=mutableListOf<Projectile>()
        every { world.spawn(capture(projectiles)) } just Runs
        assertTrue(MimicAttacks.candy(s,MimicEncounter.Assets(true,1,0.0,4,0.0,true),pattern))
        assertEquals(6,projectiles.size)
        // HERC-MIMIC-ZENYTE: Zenyte Candy.immutableCandyList PINK, PINK, PINK, RED, GREEN, BLUE.
        assertEquals(listOf(3012,3012,3012,3014,3013,3015),projectiles.map { it.gfx })
        assertTrue(projectiles.all { it.delay==30 && it.lifespan==120 && it.tile==Tile(6412,6412,1) })
        val targets=projectiles.map { it.targetTile }
        assertEquals(Tile(6417,6412,1),targets.first()) // findLocations: the player's tile first (pink)
        assertEquals(6,targets.distinct().size)
        assertTrue(targets.all { kotlin.math.abs(it.x-6417)<=3 && kotlin.math.abs(it.z-6412)<=3 })
        assertTrue(targets.none { it.x in 6410..6414 && it.z in 6410..6414 }) // never under the Mimic
        every { s.player.tile } returns Tile(6440,6440,1)
        assertEquals(Tile(6417,6412,1),projectiles.first().targetTile)
        MimicCandies.cancel(s)
    }
    private fun pick(v:Int)=object:Random() { override fun nextBits(bitCount:Int)=0;override fun nextInt(until:Int)=v.also { require(it<until) } }
    @Test fun `Zenyte attack choice - in melee 1 in 3 melee walk candy, out of melee 1 in 2 walk candy`() {
        assertEquals(MimicAttacks.Choice.CANDY,MimicAttacks.choose(true,pick(0)))
        assertEquals(MimicAttacks.Choice.FORWARD,MimicAttacks.choose(true,pick(1)))
        assertEquals(MimicAttacks.Choice.MELEE,MimicAttacks.choose(true,pick(2)))
        assertEquals(MimicAttacks.Choice.CANDY,MimicAttacks.choose(false,pick(0)))
        assertEquals(MimicAttacks.Choice.FORWARD,MimicAttacks.choose(false,pick(1)))
        assertTrue((1..2000).none { MimicAttacks.choose(false,Random(it)) == MimicAttacks.Choice.MELEE }) // out of melee: never melee
        val counts=IntArray(3);val r=Random(7)
        repeat(30000) { counts[MimicAttacks.choose(true,r).ordinal]++ }
        assertTrue(counts.all { it in 9000..11000 },counts.toList().toString())
        assertEquals(8,MimicAttacks.PINK_MIN);assertEquals(12,MimicAttacks.PINK_MAX)
    }
    @Test fun `no candy volley when six free in-sight landing tiles cannot be found`() {
        val s=account();val world=s.player.world
        every { world.collision.isClipped(any()) } returns true
        assertNull(MimicAttacks.landingTiles(s,s.boss!!,Random(1)))
        every { world.collision.isClipped(any()) } returns false
        every { world.collision.raycast(any(),any(),any()) } returns false
        assertNull(MimicAttacks.landingTiles(s,s.boss!!,Random(1)))
    }
}
