package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.tools.importer.CasinoMinimapIconTool
import gg.rsmod.game.tools.importer.NigelLookTool
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.poh.EstateAgent
import gg.rsmod.plugins.content.areas.poh.PlayerHouse
import io.mockk.*
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/** REWARD-STORE-2512: what Nigel and the Estate agent say about the rewards, and the shop hover / Nigel look bytes. */
class NigelRewardDialogueTests {
    private val f = DeadmanPlayerFixture()
    private val task = mockk<QueueTask>(relaxed = true)
    private val said = ArrayList<String>()
    private val picks = ArrayDeque<Int>()

    @BeforeTest fun setup() {
        Dmm2Ids.install(java.io.File(gg.rsmod.game.RspsPaths.data("cfg/dmm2/ids.tsv")).readLines()) // other test classes leave their own short list behind
        mockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        every { task.ctx } returns f.player
        coEvery { task.chatNpc(*anyVararg(), npc = any(), facialExpression = any(), title = any(), wrap = any(), animationOverride = any()) } coAnswers {
            said += (args.first { it is Array<*> } as Array<*>).joinToString(" ")
        }
        coEvery { task.chatPlayer(*anyVararg(), facialExpression = any(), title = any(), wrap = any()) } just Runs
        coEvery { task.options(*anyVararg(), title = any()) } coAnswers { picks.removeFirst() }
        every { f.player.skills.getMaxLevel(Skills.CONSTRUCTION) } returns 99
        listOf(24997, 25015, Items.COINS_995).forEach { f.define(it, stackable = it == Items.COINS_995) }
    }

    @AfterTest fun cleanup() {
        unmockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        unmockkObject(NigelRewardStore.Companion)
    }

    private fun store() {
        val store = NigelRewardStore(NigelRewardStore.Contract(mapOf(NigelRewardStore.Reward.BLUEPRINTS to 24997), emptyList(), 25015))
        mockkObject(NigelRewardStore.Companion)
        every { NigelRewardStore.active } returns store
    }

    @Test fun `every reward says something when it is already unlocked`() {
        listOf(NigelRewardStore.Reward.CAPE_FABRIC, NigelRewardStore.Reward.ARMAGEDDON_WEAPONS, NigelRewardStore.Reward.ANNIHILATION_WEAPONS).forEach {
            assertTrue("already unlocked" in Dmm2ScrollText.nigelAlready(it)!!)
            assertTrue(Dmm2ScrollText.locked(it)!!.startsWith("You need to give Nigel an "))
        }
        listOf(NigelRewardStore.Reward.ARMAGEDDON_TELEPORT, NigelRewardStore.Reward.ANNIHILATION_TELEPORT).forEach {
            assertTrue("already unlocked this animation." in Dmm2ScrollText.teleport(it)!!.already)
        }
        assertEquals("Nigel adds a trim to your Volatile nightmare staff.", Dmm2ScrollText.trimmed("Volatile nightmare staff", false))
    }

    @Test fun `estate agent takes the blueprints gives exit portal blueprints and unlocks the style for good`() = runBlocking {
        store()
        f.inventory[3] = Item(24997)
        picks += 1
        assertTrue(EstateAgent.applyStyle(task, PlayerHouse.Style.WILDERNESS))
        assertEquals(0L, f.count(24997)); assertEquals(1L, f.count(25015))
        assertEquals(PlayerHouse.Style.WILDERNESS, PlayerHouse.styleOf(f.player))
        assertTrue(EstateAgent.wildernessUnlocked(f.player))
        assertEquals("Your house has been redecorated.", said.last())
        // Away and back: no second set of blueprints needed.
        val other = PlayerHouse.Style.values().first { it != PlayerHouse.Style.WILDERNESS && it != PlayerHouse.styleOf(f.player) }
        f.inventory[5] = Item(Items.COINS_995, 1_000_000)
        assertTrue(EstateAgent.applyStyle(task, other))
        assertTrue(EstateAgent.applyStyle(task, PlayerHouse.Style.WILDERNESS))
        assertEquals(PlayerHouse.Style.WILDERNESS, PlayerHouse.styleOf(f.player))
    }

    @Test fun `estate agent refuses without blueprints with a No and for the style the house already has`() = runBlocking {
        store()
        assertFalse(EstateAgent.applyStyle(task, PlayerHouse.Style.WILDERNESS))
        assertEquals("I'm afraid I'd need some blueprints for that.", said.last())
        f.inventory[3] = Item(24997)
        picks += 2
        assertTrue(EstateAgent.applyStyle(task, PlayerHouse.Style.WILDERNESS))
        assertEquals(1L, f.count(24997))
        assertNotEquals(PlayerHouse.Style.WILDERNESS, PlayerHouse.styleOf(f.player))
        assertFalse(EstateAgent.applyStyle(task, PlayerHouse.styleOf(f.player)))
        assertEquals("Your house is already in that style!", said.last())
    }

    @Test fun `estate agent asks for the money when it is not there`() = runBlocking {
        store()
        val paid = PlayerHouse.Style.values().first { it.cost > 0 && it != PlayerHouse.styleOf(f.player) }
        assertFalse(EstateAgent.applyStyle(task, paid))
        assertEquals("Hmph. Come back when you have ${EstateAgent.coins(paid.cost)} coins.", said.last())
    }

    @Test fun `both home teleports have all their stages and effects imported`() {
        ((11446..11450) + (13702..13707)).forEach { assertNotNull(Dmm2Ids.seq(it), "seq $it") }
        ((2910..2914) + (3566..3571)).forEach { assertNotNull(Dmm2Ids.spot(it), "spotanim $it") }
    }

    @Test fun `Deadman god capes go in the cape rack and count as owned for Perdu`() {
        val rack = gg.rsmod.plugins.content.areas.poh.PohStorageSets.of(gg.rsmod.plugins.content.areas.poh.PohStorage.Family.CAPE_RACK)
        listOf(29613 to 22391, 29615 to 22390, 29617 to 22389).forEach { (source, base) ->
            val cape = Dmm2Ids.item(source)!!
            assertEquals(1, rack.count { cape in it.ids }, "rack row of $source")
            assertEquals(base, gg.rsmod.plugins.content.mechanics.death.PerduLostProperty.entryFor(cape)?.itemId)
        }
    }

    @Test fun `every card and button of both stores lights up and Nigel carries pose and icon`() {
        assertEquals(7 + 1 + 4, NigelLookTool.hooks(NigelLookTool.REWARDS).size)
        assertEquals(2 * 69 + 1 + 4, NigelLookTool.hooks(NigelLookTool.SIGILS).size)
        NigelLookTool.hooks(NigelLookTool.REWARDS).values.forEach { (over, leave) ->
            assertEquals(over.size, leave.size); assertEquals(over.take(2), leave.take(2)); assertNotEquals(over, leave)
        }
        val npc = byteArrayOf(127, 0x09, 0xe4.toByte(), 0)
        val out = NigelLookTool.npc(npc)
        assertEquals(NigelLookTool.BAS, (out[1].toInt() and 255 shl 8) or (out[2].toInt() and 255))
        assertEquals(NigelLookTool.MAP_ELEMENT, CasinoMinimapIconTool.appendedMapElement(out))
        assertContentEquals(out, NigelLookTool.npc(out))
    }
}
