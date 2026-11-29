package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.freeze
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

class ToaAkkhaTests {
    @Test fun `Memory Blast hides Akkha after the disappearance clip and restores him on completion enrage or reset`() {
        for (exit in listOf("complete", "enrage", "reset", "early reset")) {
            val f = ToaTestFixture(); val root = Npc(1, Tile(3200, 3200), f.world)
            f.world.spawn(root)
            root.combatDef = AkkhaCombat.STATS.definition(ToaTestContext()); root.setCurrentLifepoints(400)
            val s = AkkhaCombat.Session(root, ToaTestContext())
            s.nextAttack = Int.MAX_VALUE
            root.movementQueue.addStep(Tile(3201, 3200), gg.rsmod.game.model.MovementQueue.StepType.NORMAL, false)
            s.memoryBlast(listOf(AkkhaCombat.Quadrant.FIRE, AkkhaCombat.Quadrant.SHADOW), 3, 22)
            assertFalse(root.movementQueue.hasDestination(), "a vanished boss must stop the old chase path")
            assertFalse(root.invisible, "allow the one-tick disappearance clip to play")
            if (exit == "early reset") {
                s.close(); repeat(15) { s.cycle() }
                assertFalse(root.invisible, "reset before the hide tick must cancel the pending disappearance")
                continue
            }
            repeat(2) { s.cycle() }
            assertTrue(root.invisible, "the one-tick clip alone previously returned to visible idle during the blast")
            assertTrue(s.immune())
            gg.rsmod.game.sync.task.NpcPostSynchronizationTask.run(root)
            assertTrue(root.invisible, "normal NPC post-sync must preserve the Memory Blast state")
            when (exit) {
                "complete" -> { repeat(10) { s.cycle() }; assertFalse(s.memoryActive) }
                "enrage" -> { s.enterEnrage(); assertTrue(s.enraged) }
                else -> s.close()
            }
            assertFalse(root.invisible, "Akkha must be visible again after $exit")
            s.close(); repeat(15) { s.cycle() }
            assertFalse(root.invisible, "a cancelled hide callback must not hide the actor later")
        }
    }
    @Test fun `kiting timeout counts a full minute from the last auto rather than the style change`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3201, 3199); every { p.equipmentBonuses } returns IntArray(18)
        every { p.equipment[3] } returns null
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        val s = AkkhaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        val auto = mockk<ToaAutoAttack>(relaxed = true)
        s.autoEvidence = CombatClass.values().associateWith { auto }; s.target = p
        s.shadowChargeDirector = {}
        repeat(19) { s.cycle() } // Four autos at0,6,12,18; no style change or special.
        io.mockk.verify(exactly = 4) { auto.fire(s, p) }
        every { p.tile } returns Tile(3210, 3210)
        repeat(100) { s.cycle() }
        assertEquals(CombatClass.MELEE, s.style, "recent attacks must reset the one-minute inability timer")
        io.mockk.verify(exactly = 4) { auto.fire(s, p) }
        s.cycle()
        assertEquals(CombatClass.RANGED, s.style, "more than100 ticks without an attack permits a style change")
        s.close()
    }
    @Test fun `protection icons follow every style and enrage then clear on close`() {
        val icons = gg.rsmod.plugins.content.activity.toa.ToaHeadIcons
        io.mockk.mockkObject(icons)
        try {
            val f = ToaTestFixture(); val frames = mutableListOf<Int>()
            every { icons.show(f.npc, any()) } answers { frames += secondArg<Int>(); true }
            every { icons.clear(f.npc) } returns Unit
            val s = AkkhaCombat.Session(f.npc, ToaTestContext())
            s.configure(); s.style = CombatClass.RANGED; s.style = CombatClass.MAGIC; s.enterEnrage()
            assertEquals(listOf(0, 1, 2, 6), frames)
            s.close(); io.mockk.verify(exactly = 1) { icons.clear(f.npc) }
        } finally { io.mockk.unmockkObject(icons) }
    }
    @Test fun `incoming protection uses launch style after a weapon switch`() {
        val s = AkkhaCombat.Session(ToaTestFixture().npc, ToaTestContext())
        val hit = Hit.Builder().addHit(10, HitType.RANGE.id).build().also { it.sourceCombatClass = CombatClass.MELEE }
        s.incoming(hit); assertEquals(0, hit.hitmarks.single().damage)
    }
    @Test fun `autonomous director performs six autos then special at tick36 and changes style`() {
        val f = ToaTestFixture(); val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3201, 3199); every { p.equipmentBonuses } returns IntArray(18)
        every { p.equipment[3] } returns null
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        val s = AkkhaCombat.Session(f.npc, ToaTestContext(players = listOf(p)))
        val auto = mockk<ToaAutoAttack>(relaxed = true)
        s.autoEvidence = CombatClass.values().associateWith { auto }; s.target = p
        var specials = 0; s.specialDirector = { specials++ }; s.shadowChargeDirector = {}
        repeat(37) { s.cycle() }
        io.mockk.verify(exactly = 6) { auto.fire(s, p) }
        assertEquals(1, specials); assertEquals(CombatClass.RANGED, s.style)
        assertEquals(0, s.autos)
    }
    @Test fun `trailing orb expiry keeps the base memory ordering without path extensions`() {
        for (feeling in listOf(false)) {
            val interval = AkkhaCombat.blastInterval(feeling)
            val baseMemoryEnd = 9 + 4 * interval
            val orbExpiry = AkkhaCombat.trailDuration(feeling) + 6
            assertTrue(orbExpiry > baseMemoryEnd)
            assertEquals(29, orbExpiry) // No longer extended by path levels.
        }
    }
    @Test fun `current single style prayer blocks only Akkhas active style, enrage admits melee only`() {
        val f = ToaTestFixture(); val s = AkkhaCombat.Session(f.npc, ToaTestContext())
        val melee = Hit.Builder().addHit(10, HitType.MELEE.id).build()
        val ranged = Hit.Builder().addHit(10, HitType.RANGE.id).build()
        s.incoming(melee); s.incoming(ranged)
        assertEquals(0, melee.hitmarks.single().damage); assertEquals(10, ranged.hitmarks.single().damage)
        s.enraged = true
        val magic = Hit.Builder().addHit(10, HitType.MAGIC.id).build()
        val melee2 = Hit.Builder().addHit(10, HitType.MELEE.id).build()
        s.incoming(magic); s.incoming(melee2)
        assertEquals(0, magic.hitmarks.single().damage); assertEquals(10, melee2.hitmarks.single().damage)
    }
    @Test fun `published scaling has damage cap but no party damage multiplier`() {
        val c = ToaTestContext()
        assertEquals(400, ToaScale.hp(400, c))
        assertEquals(55, ToaScale.damage(55, c))
        assertEquals(2320, ToaScale.hp(400, c.copy(partySize = 8)))
        assertEquals(55, ToaScale.damage(55, c.copy(partySize = 8)))
        assertEquals(137, ToaScale.damage(55, c.copy(raidLevel = 600)))
        // TOA-INVOCATIONS 1b: path level 6 = x1.33 (Wiki): 400 x 850/250 x 5.8 x 1.33 = 10491; 55 x 625/250 x 1.33 = 182.
        assertEquals(10491, ToaScale.hp(400, c.copy(raidLevel = 600, partySize = 8, pathLevel = 6)))
        assertEquals(182, ToaScale.damage(55, c.copy(raidLevel = 600, pathLevel = 6)))
    }
    @Test fun `special is seventh attack, sixth with Stay Vigilant`() {
        assertEquals(6, AkkhaCombat.autosBeforeSpecial(false))
        assertEquals(5, AkkhaCombat.autosBeforeSpecial(true))
        assertEquals(4, AkkhaCombat.vigilantSwitchOdds(false)); assertEquals(5, AkkhaCombat.vigilantSwitchOdds(true))
        assertEquals(CombatClass.RANGED, AkkhaCombat.nextStyle(CombatClass.MELEE))
        assertEquals(CombatClass.MAGIC, AkkhaCombat.nextStyle(CombatClass.RANGED))
        assertEquals(CombatClass.MELEE, AkkhaCombat.nextStyle(CombatClass.MAGIC))
    }
    @Test fun `four thresholds, memory bursts per two path levels and Feeling Special memory speed`() {
        assertEquals(listOf(320, 240, 160, 80), (0..3).map { AkkhaCombat.shadowThreshold(it, 400) })
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 2), (0..6).map(AkkhaCombat::extraMemoryBursts))
        assertEquals(4, AkkhaCombat.blastInterval(false)); assertEquals(2, AkkhaCombat.blastInterval(true))
        assertEquals(AkkhaCombat.trailDuration(false), AkkhaCombat.trailDuration(true))
    }
    private fun akkhaWith(invocations: Set<String>, p: Player): AkkhaCombat.Session {
        val f = ToaTestFixture()
        every { p.isOnline } returns true; every { p.isDead() } returns false
        every { p.tile } returns Tile(3201, 3199); every { p.equipmentBonuses } returns IntArray(18)
        every { p.equipment[3] } returns null
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        return AkkhaCombat.Session(f.npc, ToaTestContext(players = listOf(p), invocations = invocations))
    }
    @Test fun `Stay Vigilant special after five autos and keeps the style when the roll fails`() {
        val p = mockk<Player>(relaxed = true); val s = akkhaWith(setOf("Stay Vigilant"), p)
        val auto = mockk<ToaAutoAttack>(relaxed = true)
        s.autoEvidence = CombatClass.values().associateWith { auto }; s.target = p
        var specials = 0; s.specialDirector = { specials++ }; s.shadowChargeDirector = {}
        s.vigilantRoll = { false }
        repeat(31) { s.cycle() }
        io.mockk.verify(exactly = 5) { auto.fire(s, p) }
        assertEquals(1, specials); assertEquals(CombatClass.MELEE, s.style)
    }
    @Test fun `Stay Vigilant switches on a roll but never before two attacks in a style`() {
        val p = mockk<Player>(relaxed = true); val s = akkhaWith(setOf("Stay Vigilant"), p)
        val auto = mockk<ToaAutoAttack>(relaxed = true)
        s.autoEvidence = CombatClass.values().associateWith { auto }; s.target = p
        s.specialDirector = {}; s.shadowChargeDirector = {}
        s.vigilantRoll = { true }
        repeat(7) { s.cycle() } // first auto at tick 0, second at tick 6
        assertEquals(CombatClass.RANGED, s.style); assertEquals(0, s.styleAttacks)
    }
    @Test fun `memory never moves diagonally and detonation stack is safe`() {
        assertTrue(AkkhaCombat.adjacent(AkkhaCombat.Quadrant.FIRE, AkkhaCombat.Quadrant.SHADOW))
        assertFalse(AkkhaCombat.adjacent(AkkhaCombat.Quadrant.FIRE, AkkhaCombat.Quadrant.LIGHTNING))
        assertFalse(AkkhaCombat.detonationHits(Tile(10, 10), Tile(10, 10), false))
        assertTrue(AkkhaCombat.detonationHits(Tile(10, 10), Tile(11, 10), false))
        assertFalse(AkkhaCombat.detonationHits(Tile(10, 10), Tile(11, 11), false))
        assertTrue(AkkhaCombat.detonationHits(Tile(10, 10), Tile(11, 11), true))
    }
    @Test fun `orb prayer reduces before cap and successful hit counter scales from three to ten`() {
        assertEquals(15, AkkhaCombat.orbDamage(20, true))
        assertEquals(25, AkkhaCombat.orbDamage(40, true))
        assertEquals(3, AkkhaCombat.enrageHits(1)); assertEquals(10, AkkhaCombat.enrageHits(8))
    }
    @Test fun `Akkha freeze immunity uses the engine freeze gate and is cleared on encounter close`() {
        val f = ToaTestFixture(); val root = Npc(1, Tile(3200, 3200), f.world)
        f.world.spawn(root)
        val s = AkkhaCombat.Session(root, ToaTestContext())
        s.configure()
        var applied = 0
        assertFalse(root.freeze(32) { applied++ })
        assertEquals(0, applied)
        assertFalse(root.timers.has(gg.rsmod.game.model.timer.FROZEN_TIMER))
        s.close(); assertFalse(root.timers.has(gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER))
    }
    @Test fun `phase cancellation and close discard pending special and minions`() {
        val f = ToaTestFixture()
        val s = AkkhaCombat.Session(f.npc, ToaTestContext())
        var hits = 0
        s.later(2) { hits++ }; s.newPhase(); repeat(4) { s.cycle() }
        assertEquals(0, hits)
        s.later(2) { hits++ }; s.close(); repeat(4) { s.cycle() }
        assertEquals(0, hits); assertTrue(s.closed)
    }
}

internal data class ToaTestContext(
    override val players: List<Player> = emptyList(), override val partySize: Int = 1, override val raidLevel: Int = 0,
    override val pathLevel: Int = 0, override val invocations: Set<String> = emptySet(),
) : ToaEncounterContext

internal class ToaTestFixture {
    val npc = mockk<Npc>(relaxed = true)
    val world = mockk<World>(relaxed = true)
    init {
        every { world.gameContext.npcStatCount } returns 5
        every { npc.world } returns world
        every { npc.attr } returns AttributeMap()
        every { npc.tile } returns Tile(3200, 3200)
        every { npc.spawnTile } returns Tile(3200, 3200)
        every { npc.getCentreTile() } returns Tile(3201, 3201)
        every { npc.getSize() } returns 3
        every { npc.isSpawned() } returns true
        every { npc.isDead() } returns false
        every { npc.getMaximumLifepoints() } returns 400
        every { npc.getCurrentLifepoints() } returns 400
        every { npc.equipmentBonuses } returns IntArray(18)
        every { world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, any()) } answers {
            gg.rsmod.game.fs.def.NpcDef(secondArg()).apply { combatLevel = 100; size = 1 }
        }
        val blocks = gg.rsmod.game.sync.block.UpdateBlockSet()
        gg.rsmod.game.sync.block.UpdateBlockType.values().forEach { blocks.updateBlocks[it] = gg.rsmod.game.sync.block.UpdateBlockStructure(1, emptyList()) }
        every { world.npcUpdateBlocks } returns blocks
        var index = 10
        every { world.spawn(any<Npc>()) } answers { firstArg<Npc>().index = ++index; true }
        every { world.remove(any<Npc>()) } answers { firstArg<Npc>().index = -1 }
    }
}
