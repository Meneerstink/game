package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.HazeelCult
import gg.rsmod.plugins.content.quests.foundation.bracket.HazeelCult.Progress
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** QUESTS-VOLLEDIG/15: Hazeel Cult with both sides (OSRS; donor Darkan quests/hazeel_cult), old saves keep their stage. */
class HazeelCultTests {
    private val quest = HazeelCult

    private class Account(step: Int, progress: String?, cult: Boolean? = null, tile: Tile = Tile(2567, 9683)) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            set(HazeelCult.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "hazeel_cult_progress"), progress)
            if (cult != null) set(AttributeKey<String>(persistenceKey = "hazeel_cult_side"), if (cult) "CULT" else "CARNILLEAN")
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory)
            every { it.tile } returns tile
            every { it.world } returns world
        }
    }

    @Test
    fun `saves from before the full quest keep their stage and the old hand-in`() {
        val clivet = Account(1, null)
        val fight = Account(2, null)
        val handIn = Account(3, null)
        assertEquals(Progress.CLIVET, quest.progress(clivet.player))
        assertSame(quest.steps[0], quest.helperStep(clivet.player, 1))
        assertEquals(Progress.ALOMONE, quest.progress(fight.player))
        assertEquals(Npcs.ALOMONE, quest.helperStep(fight.player, 2)?.fight?.npc)
        assertEquals(Progress.LEGACY_FINISH, quest.progress(handIn.player))
        assertSame(quest.steps[2], quest.helperStep(handIn.player, 3))
        assertNull(quest.extraDialogue(handIn.player, 3, Npcs.CERIL_CARNILLEAN), "the old step talk finishes the quest")
        assertFalse(quest.isCult(handIn.player))
        assertEquals(1, quest.pointReward)
        assertEquals(listOf(Skills.THIEVING to 1_500.0), quest.reward.xp)
        assertEquals(listOf(Items.COINS_995 to 2_000), quest.reward.items)
    }

    @Test
    fun `refusing Clivet is Ceril's side - armour first, then the proof in the wardrobe`() {
        val account = Account(2, "CLIVET")
        quest.onStepDone(account.player, 1)
        assertFalse(quest.isCult(account.player))
        assertEquals(Progress.ALOMONE, quest.progress(account.player))
        assertEquals(listOf(Items.CARNILLEAN_ARMOUR to 1), quest.steps[1].gives)

        val armour = Account(3, "ALOMONE", cult = false)
        quest.onStepDone(armour.player, 2)
        assertEquals(Progress.ARMOUR, quest.progress(armour.player))
        assertNotNull(quest.extraDialogue(armour.player, 3, Npcs.CERIL_CARNILLEAN))

        val evidence = Account(3, "EVIDENCE", cult = false)
        assertEquals(quest.jonesWardrobe, quest.helperStep(evidence.player, 3)?.location)
        // The cult's errands are not open to Ceril's side.
        evidence.inventory.add(Items.POISON)
        quest.pourPoison(evidence.player)
        assertTrue(evidence.inventory.contains(Items.POISON))
        evidence.inventory.add(Items.CHEST_KEY_2404)
        quest.openChest(evidence.player, quest.scrollChest)
        assertFalse(evidence.inventory.contains(Items.HAZEEL_SCROLL))
        assertEquals(Progress.EVIDENCE, quest.progress(evidence.player))
    }

    @Test
    fun `joining the cult skips the fight - poison, mark, key, chest, scroll`() {
        val account = Account(1, "CLIVET")
        quest.joinCult(account.player)
        assertTrue(quest.isCult(account.player))
        assertEquals(3, quest.stage(account.player))
        assertEquals(Progress.POISON, quest.progress(account.player))
        assertTrue(account.inventory.contains(Items.POISON))
        assertEquals(quest.kitchenRange, quest.helperStep(account.player, 3)?.location)
        assertNotNull(quest.extraDialogue(account.player, 3, Npcs.CLIVET))

        quest.pourPoison(account.player)
        assertFalse(account.inventory.contains(Items.POISON))
        assertEquals(Progress.REPORT, quest.progress(account.player))
        assertEquals(Npcs.CLIVET, quest.helperStep(account.player, 3)?.npc)

        val scroll = Account(3, "SCROLL", cult = true)
        assertEquals(quest.keyCrate, quest.helperStep(scroll.player, 3)?.location)
        quest.searchCrate(scroll.player, Tile(2570, 9669))
        assertFalse(scroll.inventory.contains(Items.CHEST_KEY_2404), "only the one crate hides the key")
        quest.openChest(scroll.player, quest.scrollChest)
        assertFalse(scroll.inventory.contains(Items.HAZEEL_SCROLL), "the chest needs the key")
        quest.searchCrate(scroll.player, quest.keyCrate)
        quest.searchCrate(scroll.player, quest.keyCrate)
        assertEquals(1, scroll.inventory.getItemCount(Items.CHEST_KEY_2404))
        assertEquals(quest.scrollChest, quest.helperStep(scroll.player, 3)?.location)
        quest.openChest(scroll.player, quest.scrollChest)
        assertTrue(scroll.inventory.contains(Items.HAZEEL_SCROLL))
        assertFalse(scroll.inventory.contains(Items.CHEST_KEY_2404))
        assertEquals(Progress.RETURN_SCROLL, quest.progress(scroll.player))
        assertEquals(Npcs.ALOMONE, quest.helperStep(scroll.player, 3)?.npc)
        assertNotNull(quest.extraDialogue(scroll.player, 3, Npcs.ALOMONE))
        assertNotNull(quest.extraDialogue(scroll.player, 3, Npcs.BUTLER_JONES))
    }

    @Test
    fun `the five valves decide where the raft stops`() {
        val account = Account(2, "ALOMONE", cult = false)
        quest.boardRaft(account.player, quest.raftStart)
        verify(exactly = 0) { account.player.moveTo(any<Tile>()) }
        quest.valves.forEach { (valve, _) -> quest.turnValve(account.player, valve, right = true) }
        assertEquals(4, quest.valvesSet(account.player), "the third valve belongs to the left")
        quest.boardRaft(account.player, quest.raftStart)
        verify { account.player.moveTo(quest.raftStops[3]) }
        quest.turnValve(account.player, quest.valves[2].first, right = false)
        assertEquals(5, quest.valvesSet(account.player))
        quest.boardRaft(account.player, quest.raftStart)
        verify { account.player.moveTo(quest.raftStops[4]) }
        assertTrue(quest.raftStops[4].isWithinRadius(quest.hideout, 32))
        // Any raft further up the sewer flows back to Clivet's cave.
        quest.boardRaft(account.player, quest.raftStops[4])
        verify { account.player.moveTo(quest.raftStart) }
        quest.turnValve(account.player, quest.valves[0].first, right = false)
        assertEquals(4, quest.valvesSet(account.player))

        val stranger = Account(0, null)
        quest.turnValve(stranger.player, quest.valves[0].first, right = true)
        assertEquals(0, quest.valvesSet(stranger.player))
        val beforeClivet = Account(1, "CLIVET")
        quest.valves.forEach { (valve, right) -> quest.turnValve(beforeClivet.player, valve, right) }
        assertEquals(5, quest.valvesSet(beforeClivet.player))
        quest.boardRaft(beforeClivet.player, quest.raftStart)
        verify(exactly = 0) { beforeClivet.player.moveTo(any<Tile>()) }
    }

    @Test
    fun `the secret wall only opens for a cultist who seeks the scroll`() {
        val cultist = Account(3, "SCROLL", cult = true, tile = quest.secretWallSouth)
        quest.knockWall(cultist.player, quest.secretWallSouth)
        verify { cultist.player.moveTo(quest.secretWallNorth) }
        val back = Account(3, "RETURN_SCROLL", cult = true, tile = quest.secretWallNorth)
        quest.knockWall(back.player, quest.secretWallSouth)
        verify { back.player.moveTo(quest.secretWallSouth) }
        val other = Account(3, "EVIDENCE", cult = false, tile = quest.secretWallSouth)
        quest.knockWall(other.player, quest.secretWallSouth)
        verify(exactly = 0) { other.player.moveTo(any<Tile>()) }
    }
}
