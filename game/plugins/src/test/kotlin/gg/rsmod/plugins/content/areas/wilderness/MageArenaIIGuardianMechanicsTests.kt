package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.queue.impl.WorldQueueTaskSet
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import gg.rsmod.plugins.api.ext.message
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * MA-NIET-GETEST 05 (kaart MA, nachtrun 02-12). Mage Arena II guardians (OSRS Wiki Mage Arena II + the recorded advice in
 * MageArenaIIEncounter): Derwen (Guthix) summons his healing energy balls on his 2nd attack and every 6th after; Justiciar Zachariah
 * (Saradomin), while his shock wave binds the player beside him, swings his sword every 3 ticks instead of 6; a bound or unbound
 * guardian far from the player casts its god spell. The specials themselves (barrage, tele block, wave, ball) are 1 in 5 and stubbed here.
 */
class MageArenaIIGuardianMechanicsTests {
    private val world = mockk<World>(relaxed = true)

    @BeforeTest fun stubs() {
        mockkObject(MageArenaIIEncounter, recordPrivateCalls = true)
        every { MageArenaIIEncounter["summonHealer"](any<Npc>(), any<Pawn>(), any<MageArenaIIEncounter.State>()) } returns Unit
        every { MageArenaIIEncounter["godSpell"](any<Npc>(), any<Pawn>(), any<MageArenaIIEncounter.Follower>()) } returns Unit
        every { MageArenaIIEncounter["hit"](any<Npc>(), any<Pawn>(), any<CombatClass>(), any<Int>(), any<Int>(), any<Boolean>()) } returns 0
        every { world.random(MageArenaIIEncounter.SPECIAL_ONE_IN - 1) } returns 1 // no special this attack
        every { world.random(2) } returns 1 // Porazdir/Justiciar 1 in 3: no special this attack
        every { world.random(1) } returns 0 // beside: choose melee
        every { world.currentCycle } returns 100
        val definitions = mockk<DefinitionSet>()
        every { definitions.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()).apply { name = "MA2 guardian" } }
        every { world.definitions } returns definitions
        every { world.npcUpdateBlocks } returns SummoningTestCache.npcUpdateBlocks
    }

    @AfterTest fun clean() = unmockkObject(MageArenaIIEncounter)

    private fun guardian(god: MageArenaII.God, owner: Player): Pair<Npc, MageArenaIIEncounter.State> {
        val npc = Npc(1, Tile(3200, 3900), world).apply { stats = Npc.Stats(5) }
        val state = MageArenaIIEncounter.State(MageArenaIIEncounter.FOLLOWERS.first { it.god == god }, WeakReference(owner), 0)
        @Suppress("UNCHECKED_CAST")
        val key = MageArenaIIEncounter::class.java.getDeclaredField("STATE").apply { isAccessible = true }.get(MageArenaIIEncounter) as AttributeKey<MageArenaIIEncounter.State>
        npc.attr[key] = state
        return npc to state
    }

    private fun player(at: Tile): Player = mockk(relaxed = true) { every { tile } returns at }

    @Test fun `derwen summons healing balls on his 2nd attack and every 6th after`() {
        val p = player(Tile(3210, 3900))
        val (npc, _) = guardian(MageArenaII.God.GUTHIX, p)
        MageArenaIIEncounter.attack(npc, p)
        verify(exactly = 0) { MageArenaIIEncounter["summonHealer"](npc, p, any<MageArenaIIEncounter.State>()) }
        MageArenaIIEncounter.attack(npc, p) // 2nd
        verify(exactly = 1) { MageArenaIIEncounter["summonHealer"](npc, p, any<MageArenaIIEncounter.State>()) }
        repeat(5) { MageArenaIIEncounter.attack(npc, p) } // 3rd..7th
        verify(exactly = 1) { MageArenaIIEncounter["summonHealer"](npc, p, any<MageArenaIIEncounter.State>()) }
        MageArenaIIEncounter.attack(npc, p) // 8th
        verify(exactly = 2) { MageArenaIIEncounter["summonHealer"](npc, p, any<MageArenaIIEncounter.State>()) }
        repeat(12) { MageArenaIIEncounter.attack(npc, p) } // 9th..20th: 14 and 20
        verify(exactly = 4) { MageArenaIIEncounter["summonHealer"](npc, p, any<MageArenaIIEncounter.State>()) }
    }

    @Test fun `derwens healer waits outside his combat queue`() {
        val p = player(Tile(3210, 3900))
        val (npc, _) = guardian(MageArenaII.God.GUTHIX, p)
        every { MageArenaIIEncounter["summonHealer"](any<Npc>(), any<Pawn>(), any<MageArenaIIEncounter.State>()) } answers { callOriginal() }
        every { world.random(2..4) } returns 2
        mockkObject(MageArenaAssets)
        try {
            every { MageArenaAssets.spotanim(MageArenaIIEncounter.HEALER_PROJ) } returns null
            every { MageArenaAssets.npc(MageArenaIIEncounter.HEALER) } returns 15234
            MageArenaIIEncounter.attack(npc, p)
            MageArenaIIEncounter.attack(npc, p)
            verify(exactly = 1) { world.queue(any()) }
        } finally {
            unmockkObject(MageArenaAssets)
        }
    }

    @Test fun `a bound player beside justiciar is struck by the sword every 3 ticks`() {
        val p = player(Tile(3201, 3900))
        val (npc, state) = guardian(MageArenaII.God.SARADOMIN, p)
        state.boundUntil = 100 + MageArenaIIEncounter.BIND_TICKS
        assertEquals(MageArenaIIEncounter.BOUND_SWORD_TICKS, MageArenaIIEncounter.attack(npc, p))
        assertEquals(3, MageArenaIIEncounter.BOUND_SWORD_TICKS)
        verify(exactly = 1) { MageArenaIIEncounter["hit"](npc, p, CombatClass.MELEE, any<Int>(), 1, any<Boolean>()) }
        state.boundUntil = 99 // bind over: back to the normal 6-tick swing
        assertEquals(MageArenaIIEncounter.ATTACK_TICKS, MageArenaIIEncounter.attack(npc, p))
    }

    @Test fun `porazdir's energy ball hits up to 30 beside him and nothing from 12 tiles`() {
        assertEquals(30, MageArenaIIEncounter.energyBallCap(0)) // under him: never above the 30 cap
        assertEquals(30, MageArenaIIEncounter.energyBallCap(1))
        assertEquals(16, MageArenaIIEncounter.energyBallCap(6))
        assertEquals(2, MageArenaIIEncounter.energyBallCap(11))
        assertEquals(0, MageArenaIIEncounter.energyBallCap(12))
        assertEquals(0, MageArenaIIEncounter.energyBallCap(20))
    }

    /** MA-NIET-GETEST 12: the shock wave lands 2 ticks after the cast, drags the player beside Justiciar and binds him for 8 ticks. */
    @Test fun `justiciar's shock wave drags the player beside him and binds him for 6 ticks`() {
        val timers = gg.rsmod.game.model.timer.TimerMap()
        var at = Tile(3206, 3900)
        val p = mockk<Player>(relaxed = true)
        every { p.tile } answers { at }
        every { p.isOnline } returns true
        every { p.timers } returns timers
        every { p.moveTo(any<Tile>()) } answers { at = firstArg() }
        val (npc, state) = guardian(MageArenaII.God.SARADOMIN, p)
        npc.index = 7
        npc.setCurrentLifepoints(100)
        MageArenaIIEncounter::class.java.getDeclaredMethod("shockWave", Npc::class.java, Player::class.java, MageArenaIIEncounter.State::class.java)
            .apply { isAccessible = true }.invoke(MageArenaIIEncounter, npc, p, state)
        assertEquals(Tile(3206, 3900), at, "nothing before the wave lands")
        val q = Npc::class.java.methods.first { it.name.startsWith("getQueues") }.invoke(npc) as gg.rsmod.game.model.queue.QueueTaskSet
        repeat(MageArenaIIEncounter.SPECIAL_LAND_TICKS + 1) { q.cycle() }
        val size = npc.getSize()
        val beside = (0 until size).flatMap { i -> listOf(npc.tile.transform(i, -1), npc.tile.transform(i, size), npc.tile.transform(-1, i), npc.tile.transform(size, i)) }
        kotlin.test.assertTrue(at in beside, "dragged beside Justiciar, was at $at")
        assertEquals(6, MageArenaIIEncounter.BIND_TICKS, "Kronos: lock 2 + root 4")
        assertEquals(100 + MageArenaIIEncounter.BIND_TICKS, state.boundUntil)
        assertEquals(MageArenaIIEncounter.BIND_TICKS, timers[gg.rsmod.game.model.timer.FROZEN_TIMER])
        verify { p.message("You have been bound.") }
    }

    /** MA-NIET-GETEST 12 rest (nachtrun 02-12). Wiki Derwen: his energy balls heal him 5 'every few seconds' (rsprox: every 10 ticks). */
    @Test fun `derwen's healing ball appears 3 ticks after the cast and heals him 5 every 10 ticks`() {
        every { MageArenaIIEncounter["summonHealer"](any<Npc>(), any<Pawn>(), any<MageArenaIIEncounter.State>()) } answers { callOriginal() }
        val worldTasks = WorldQueueTaskSet()
        every { world.queue(any()) } answers {
            worldTasks.queue(world, kotlinx.coroutines.Dispatchers.Unconfined, TaskPriority.STANDARD, firstArg())
        }
        val spawned = mutableListOf<Npc>()
        every { world.spawn(any<Npc>()) } answers { firstArg<Npc>().also { it.index = 50 + spawned.size; spawned += it }; true }
        val p = player(Tile(3206, 3900))
        val (npc, state) = guardian(MageArenaII.God.GUTHIX, p)
        npc.index = 8
        val max = npc.getMaximumLifepoints()
        kotlin.test.assertTrue(max >= 20, "test needs a max of at least 20, was $max")
        npc.setCurrentLifepoints(max - 12)
        MageArenaIIEncounter::class.java.getDeclaredMethod("summonHealer", Npc::class.java, Pawn::class.java, MageArenaIIEncounter.State::class.java)
            .apply { isAccessible = true }.invoke(MageArenaIIEncounter, npc, p, state)
        var cycles = 0
        fun until(cond: () -> Boolean): Int { val start = cycles; while (!cond() && cycles < 60) { worldTasks.cycle(); cycles++ }; return cycles - start }
        val toBall = until { spawned.isNotEmpty() }
        kotlin.test.assertTrue(toBall in 3..4, "the ball lands about 3 ticks after the cast (was $toBall)")
        assertEquals(1, state.healers.size)
        val toFirst = until { npc.getCurrentLifepoints() != max - 12 }
        assertEquals(max - 7, npc.getCurrentLifepoints(), "+5")
        val toSecond = until { npc.getCurrentLifepoints() != max - 7 }
        assertEquals(max - 2, npc.getCurrentLifepoints(), "+5 again")
        assertEquals(MageArenaIIEncounter.HEAL_EVERY_TICKS, toSecond, "heals every 10 ticks")
        kotlin.test.assertTrue(toFirst in MageArenaIIEncounter.HEAL_EVERY_TICKS - 1..MageArenaIIEncounter.HEAL_EVERY_TICKS, "first heal ~10 ticks after it appears (was $toFirst)")
        until { npc.getCurrentLifepoints() != max - 2 }
        assertEquals(max, npc.getCurrentLifepoints(), "never above his maximum")
    }

    /** MA-OSRS-1512/05: Kronos Derwen/Porazdir/JusticiarZachariah special chance + cooldown, heal 5 per 3 ticks, drain 1/5 to 95%. */
    @Test fun `donor numbers from Kronos`() {
        val by = MageArenaIIEncounter.FOLLOWERS.associateBy { it.god }
        assertEquals(5, by.getValue(MageArenaII.God.GUTHIX).specialOneIn)
        assertEquals(3, by.getValue(MageArenaII.God.ZAMORAK).specialOneIn)
        assertEquals(3, by.getValue(MageArenaII.God.SARADOMIN).specialOneIn)
        assertEquals(50, by.getValue(MageArenaII.God.GUTHIX).specialCooldown)
        assertEquals(50, by.getValue(MageArenaII.God.ZAMORAK).specialCooldown)
        assertEquals(20, by.getValue(MageArenaII.God.SARADOMIN).specialCooldown)
        assertEquals(3, MageArenaIIEncounter.HEAL_EVERY_TICKS)
        assertEquals(5, MageArenaIIEncounter.HEAL_AMOUNT)
        assertEquals(5, MageArenaIIEncounter.DRAIN_ONE_IN)
        assertEquals(95, MageArenaIIEncounter.DRAIN_FLOOR_PERCENT)
    }

    @Test fun `after a special the guardian waits its cooldown before the next`() {
        val p = player(Tile(3210, 3900))
        val (npc, state) = guardian(MageArenaII.God.ZAMORAK, p)
        every { world.random(2) } returns 0 // would special every attack
        every { world.random(any<IntRange>()) } returns 0
        every { MageArenaIIEncounter["barrage"](any<Npc>(), any<Player>()) } returns Unit
        every { MageArenaIIEncounter["teleBlock"](any<Npc>(), any<Player>(), any<MageArenaIIEncounter.State>()) } returns Unit
        MageArenaIIEncounter.attack(npc, p)
        assertEquals(150, state.specialReadyAt, "Porazdir cools down 50 ticks")
        MageArenaIIEncounter.attack(npc, p) // still cooling down: god spell
        verify(exactly = 1) { MageArenaIIEncounter["godSpell"](npc, p, any<MageArenaIIEncounter.Follower>()) }
    }

    @Test fun `the god spell drain goes down to 95 percent of the base level and no further`() {
        val skills = gg.rsmod.game.model.skill.SkillSet(25)
        skills.setBaseLevel(gg.rsmod.plugins.api.Skills.MAGIC, 99)
        val p = mockk<Player>(relaxed = true) { every { this@mockk.skills } returns skills }
        assertEquals(5, MageArenaIIEncounter.drainTo95(p, gg.rsmod.plugins.api.Skills.MAGIC, "x"))
        assertEquals(94, skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.MAGIC))
        assertEquals(0, MageArenaIIEncounter.drainTo95(p, gg.rsmod.plugins.api.Skills.MAGIC, "x"))
        assertEquals(94, skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.MAGIC))
    }

    @Test fun `out of melee reach the guardian casts its god spell`() {
        val p = player(Tile(3210, 3900))
        val (npc, _) = guardian(MageArenaII.God.ZAMORAK, p)
        assertEquals(MageArenaIIEncounter.ATTACK_TICKS, MageArenaIIEncounter.attack(npc, p))
        verify(exactly = 1) { MageArenaIIEncounter["godSpell"](npc, p, any<MageArenaIIEncounter.Follower>()) }
        verify(exactly = 0) { MageArenaIIEncounter["hit"](npc, p, CombatClass.MELEE, any<Int>(), any<Int>(), any<Boolean>()) }
    }
}
