package gg.rsmod.plugins.content.activity.evil_tree

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvilTreeTests {
    private val world get() = BacklogBundleWorld.world
    private val at = Tile(3220, 3511)

    @AfterTest
    fun clean() = EvilTree.clear(world)

    private fun spawn(type: EvilTreeType = EvilTreeType.NORMAL) = EvilTree.spawn(world, type, EvilTreePlace.VARROCK, at)

    private fun ticks(n: Int) = repeat(n / EvilTree.TICK) { EvilTree.tick(world) }

    @Test
    fun `every loc of the event carries the options the plugin binds`() {
        fun options(id: Int) = world.definitions.get(ObjectDef::class.java, id).options.filterNotNull()
        EvilTree.SAPLINGS.forEach { assertTrue(options(it).containsAll(listOf("Nurture", "Inspect")), "loc $it") }
        EvilTreeType.values().forEach { t ->
            listOf(t.full, t.half, t.weak).forEach { assertTrue(options(it).containsAll(listOf("Chop", "Light fire", "Inspect")), "loc $it") }
            val stump = world.definitions.get(ObjectDef::class.java, t.stump)
            assertEquals(EvilTree.REWARD_VARBIT, stump.varbit)
            assertEquals(t.rewardStump, stump.transforms!![1])
            assertTrue("Take-rewards" in options(t.rewardStump))
            t.logs.forEach { (log, _) -> assertTrue(world.definitions.get(ItemDef::class.java, log + 1).noted, "log $log") }
        }
        EvilRoot.values().forEach { assertTrue("Chop" in options(it.loc)) }
        EvilFire.values().forEach { assertEquals(it.varbit, world.definitions.get(ObjectDef::class.java, it.loc).varbit) }
    }

    @Test
    fun `a neglected sapling grows up by itself and turns evil`() {
        spawn()
        assertTrue(EvilTree.sapling)
        assertEquals(EvilTree.SAPLINGS[0], EvilTree.obj!!.id)
        assertEquals(at.transform(1, 1), EvilTree.obj!!.tile)
        // Normal tree: 2 growths a stage, 5 stages, one growth per 100 ticks.
        ticks(600)
        assertEquals(EvilTree.SAPLINGS[3], EvilTree.obj!!.id)
        assertEquals(at, EvilTree.obj!!.tile)
        ticks(400)
        assertTrue(EvilTree.alive)
        assertEquals(EvilTreeType.NORMAL.full, EvilTree.obj!!.id)
        assertEquals(150, EvilTree.health)
    }

    @Test
    fun `the tree changes with its health and leaves a stump when it falls`() {
        spawn(EvilTreeType.OAK)
        EvilTree.mature(world)
        EvilTree.damage(world, 100)
        assertEquals(EvilTreeType.OAK.half, EvilTree.obj!!.id)
        EvilTree.damage(world, 100)
        assertEquals(EvilTreeType.OAK.weak, EvilTree.obj!!.id)
        EvilTree.damage(world, 500)
        assertTrue(EvilTree.dead)
        assertFalse(EvilTree.alive)
        assertEquals(EvilTreeType.OAK.dying, EvilTree.obj!!.id)
        ticks(20)
        assertEquals(EvilTreeType.OAK.stump, EvilTree.obj!!.id)
    }

    @Test
    fun `lightning halves the tree twice and fells it after thirty minutes`() {
        spawn(EvilTreeType.ELDER)
        EvilTree.mature(world)
        ticks(1000)
        assertEquals(450, EvilTree.health)
        ticks(1000)
        assertEquals(225, EvilTree.health)
        ticks(1000)
        assertTrue(EvilTree.dead)
    }

    @Test
    fun `each side and corner of the trunk has its own fire`() {
        assertNull(EvilTree.fireSpot(at))
        spawn()
        assertEquals(EvilFire.WEST, EvilTree.fireSpot(at.transform(-1, 1)))
        assertEquals(EvilFire.NORTH, EvilTree.fireSpot(at.transform(1, 3)))
        assertEquals(EvilFire.EAST, EvilTree.fireSpot(at.transform(3, 1)))
        assertEquals(EvilFire.SOUTH, EvilTree.fireSpot(at.transform(1, -1)))
        assertEquals(EvilFire.SOUTH_WEST, EvilTree.fireSpot(at.transform(-1, 0)))
        assertEquals(EvilFire.NORTH_EAST, EvilTree.fireSpot(at.transform(2, 3)))
    }

    @Test
    fun `two trees and two hundred kindling a day`() {
        val player = BacklogBundleWorld.player()
        repeat(2) {
            spawn()
            assertTrue(EvilTreeDaily.interact(player))
            assertTrue(EvilTreeDaily.interact(player), "the same tree counts once")
        }
        spawn()
        assertFalse(EvilTreeDaily.interact(player))
        assertEquals(200, EvilTreeDaily.kindlingLeft(player))
        EvilTreeDaily.handIn(player, 150)
        assertEquals(50, EvilTreeDaily.kindlingLeft(player))
    }

    @Test
    fun `the reward scales with the kindling handed in`() {
        assertEquals(listOf(Items.COINS_995 to 2254, Items.WILLOW_LOGS + 1 to 452), EvilTreeRewards.reward(EvilTreeType.WILLOW, 200))
        assertEquals(listOf(Items.COINS_995 to 8694, Items.TEAK_LOGS + 1 to 375), EvilTreeRewards.reward(EvilTreeType.ELDER, 100, 2))
        assertEquals(listOf(Items.COINS_995 to 1), EvilTreeRewards.reward(EvilTreeType.NORMAL, 1))
    }

    @Test
    fun `whoever tended the sapling is pushed out of the trunk, never onto a root`() {
        val sw = Tile(3220, 3511)
        for (x in 0..2) for (z in 0..2) {
            val from = sw.transform(x, z)
            assertTrue(EvilTree.inTrunk(from, sw))
            val out = EvilTree.outside(from, sw) { false }!!
            assertFalse(EvilTree.inTrunk(out, sw))
            assertTrue(EvilRoot.values().none { out.sameAs(sw.transform(it.dx, it.dz)) })
        }
        assertEquals(null, EvilTree.outside(sw, sw) { true })
    }
}
