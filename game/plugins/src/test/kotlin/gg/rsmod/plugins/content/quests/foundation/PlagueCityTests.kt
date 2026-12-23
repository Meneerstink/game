package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.quests.foundation.bracket.PlagueCity
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlagueCityTests {
    private val quest = PlagueCity

    private class Account(step: Int, progress: String?, tile: Tile = Tile(2566, 3331)) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers {
                // 667 cache: 1783-1785 are bits 0-2 of varp 667, 1787 is bits 4-5.
                val id = secondArg<Int>()
                VarbitDef(id).apply {
                    varp = 667
                    startBit = id - 1783
                    endBit = if (id == PlagueCity.SEWER_GRILL) 5 else startBit
                }
            }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // An account of today: older accounts have every quest on the bracket list completed.
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            set(PlagueCity.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "plague_city_progress"), progress)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory, EQUIPMENT_KEY to equipment)
            every { it.tile } returns tile
            every { it.world } returns world
        }
    }

    private fun world(account: Account): List<Int> {
        quest.syncWorld(account.player)
        val bits = account.varps.getState(667)
        // Edmond in the sewer, Elena gone, tunnel dug, grill
        return listOf(bits and 1, bits shr 1 and 1, bits shr 2 and 1, bits shr 4 and 3)
    }

    @Test
    fun `accounts from the short version continue where they were`() {
        assertEquals(Npcs.ALRENA, quest.helperStep(Account(1, null).player, 1)?.npc)
        val city = Account(2, null)
        assertNotNull(quest.extraDialogue(city.player, 2, Npcs.JETHICK))
        assertEquals(listOf(1, 0, 1, 2), world(city))
        val warrant = Account(3, null)
        assertNotNull(quest.extraDialogue(warrant.player, 3, Npcs.ELENA_3215))
        assertNotNull(quest.extraDialogue(warrant.player, 3, Npcs.BRAVEK))
        val home = Account(4, null)
        assertEquals(Npcs.EDMOND, quest.helperStep(home.player, 4)?.npc)
        assertNull(quest.extraDialogue(home.player, 4, Npcs.EDMOND))
        home.varps.setState(Varps.PLAGUE_CITY_PROGRESS, 29)
        assertTrue(quest.isFinished(home.player))
        assertEquals(listOf(0, 1, 1, 2), world(home))
        assertEquals(1, quest.pointReward)
        assertEquals(listOf(Skills.MINING to 2_425.0), quest.reward.xp)
    }

    @Test
    fun `an account that never started sees no tunnel and an unopened grill`() {
        assertEquals(listOf(0, 0, 0, 0), world(Account(0, null)))
    }

    @Test
    fun `exactly four buckets of water soften the ground`() {
        val account = Account(2, "DIG")
        account.inventory.add(Items.BUCKET_OF_WATER, 6)
        repeat(4) { assertTrue(quest.pourWater(account.player)) }
        assertFalse(quest.pourWater(account.player))
        assertEquals(2, account.inventory.getItemCount(Items.BUCKET_OF_WATER))
        assertEquals(4, account.inventory.getItemCount(Items.BUCKET))
        assertFalse(quest.pourWater(Account(2, "PLAN").player))
    }

    @Test
    fun `the spade only belongs to the quest at the mud patch while digging`() {
        val here = Account(2, "DIG")
        assertFalse(quest.dig(here.player))
        here.inventory.add(Items.SPADE)
        assertTrue(quest.dig(here.player))
        val elsewhere = Account(2, "DIG", Tile(2999, 3383))
        elsewhere.inventory.add(Items.SPADE)
        assertFalse(quest.dig(elsewhere.player))
        val later = Account(2, "CITY")
        later.inventory.add(Items.SPADE)
        assertFalse(quest.dig(later.player))
    }

    @Test
    fun `the world follows the quest`() {
        assertEquals(listOf(0, 0, 0, 0), world(Account(2, "DIG")))
        assertEquals(listOf(1, 0, 1, 0), world(Account(2, "GRILL")))
        assertEquals(listOf(1, 0, 1, 1), world(Account(2, "PULL")))
        assertEquals(listOf(1, 0, 1, 2), world(Account(2, "CITY")))
        assertEquals(listOf(1, 0, 1, 2), world(Account(3, "WARRANT")))
        assertEquals(listOf(0, 1, 1, 2), world(Account(4, "EDMOND")))
    }

    @Test
    fun `the way out is always open`() {
        assertTrue(quest.isInside(Tile(2531, 3328), Tile(2531, 3329)))
        assertFalse(quest.isInside(Tile(2531, 3328), Tile(2531, 3328)))
        for (door in listOf(Tile(2533, 3273), Tile(2540, 3273))) {
            assertTrue(quest.isInside(door, door.transform(0, -1)))
            assertFalse(quest.isInside(door, door))
        }
        assertTrue(quest.isInside(Tile(2533, 3315, 1), Tile(2533, 3315, 1)))
        assertFalse(quest.isInside(Tile(2533, 3315, 1), Tile(2532, 3315, 1)))
        assertTrue(quest.isInside(Tile(2539, 9672), Tile(2540, 9672)))
        assertFalse(quest.isInside(Tile(2539, 9672), Tile(2539, 9672)))
    }

    @Test
    fun `the barrel gives one key and only while Elena is locked up`() {
        val account = Account(3, "WARRANT")
        repeat(2) { quest.searchBarrel(account.player) }
        assertEquals(1, account.inventory.getItemCount(Items.A_SMALL_KEY))
        val early = Account(2, "HOUSE")
        quest.searchBarrel(early.player)
        assertEquals(0, early.inventory.getItemCount(Items.A_SMALL_KEY))
    }

    @Test
    fun `the wardrobe replaces a lost mask but never adds a second one`() {
        val account = Account(2, "CITY")
        repeat(2) { quest.searchWardrobe(account.player) }
        assertEquals(1, account.inventory.getItemCount(Items.GAS_MASK))
        val early = Account(1, null)
        quest.searchWardrobe(early.player)
        assertEquals(0, early.inventory.getItemCount(Items.GAS_MASK))
    }

    @Test
    fun `everybody only speaks about the quest at the right moment`() {
        assertNull(quest.extraDialogue(Account(2, "CITY").player, 2, Npcs.BRAVEK))
        assertNull(quest.extraDialogue(Account(2, "CITY").player, 2, Npcs.CLERK))
        assertNull(quest.extraDialogue(Account(2, "DOOR").player, 2, Npcs.TED_REHNISON))
        assertNotNull(quest.extraDialogue(Account(2, "FAMILY").player, 2, Npcs.MARTHA_REHNISON))
        assertNotNull(quest.extraDialogue(Account(2, "MILLI").player, 2, Npcs.MILLI_REHNISON))
        assertNotNull(quest.extraDialogue(Account(2, "HOUSE").player, 2, Npcs.MOURNER_717))
        assertNull(quest.extraDialogue(Account(2, "CURE").player, 2, Npcs.ELENA_3215))
    }
}
