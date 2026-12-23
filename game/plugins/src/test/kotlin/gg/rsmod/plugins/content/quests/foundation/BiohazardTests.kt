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
import gg.rsmod.plugins.content.quests.foundation.bracket.Biohazard
import gg.rsmod.plugins.content.quests.foundation.bracket.PlagueCity
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BiohazardTests {
    private val quest = Biohazard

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
            set(Biohazard.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "biohazard_progress"), progress)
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

    private fun Account.has(item: Int): Int = inventory.getItemCount(item)

    private fun Account.add(vararg items: Int) = apply { items.forEach { inventory.add(it) } }

    private val fence = Tile(2562, 3302)

    @Test
    fun `accounts from the short version continue where they were`() {
        assertNotNull(quest.extraDialogue(Account(1, null).player, 1, Npcs.JERICO))
        assertNotNull(quest.extraDialogue(Account(2, null).player, 2, Npcs.OMART))
        assertEquals(Npcs.ELENA, quest.helperStep(Account(3, null).player, 3)?.npc)
        assertNull(quest.extraDialogue(Account(3, null).player, 3, Npcs.ELENA))
        assertNotNull(quest.extraDialogue(Account(4, null).player, 4, Npcs.CHEMIST))
        assertEquals(Npcs.KING_LATHAS, quest.helperStep(Account(5, null).player, 5)?.npc)
        // Saved progress of an earlier step never holds a later step back.
        assertEquals(Npcs.KING_LATHAS, quest.helperStep(Account(5, "VIALS").player, 5)?.npc)
        assertEquals(3, quest.pointReward)
        assertEquals(listOf(Skills.THIEVING to 1_250.0), quest.reward.xp)
    }

    @Test
    fun `the pigeons only fly to the watchtower after the feed`() {
        val account = Account(1, "PIGEONS", fence).add(Items.PIGEON_CAGE)
        assertFalse(quest.openCage(account.player))
        quest.searchJericosCupboard(account.player)
        quest.searchJericosCupboard(account.player)
        assertEquals(1, account.has(Items.BIRD_FEED))
        assertTrue(quest.throwFeed(account.player))
        assertFalse(quest.throwFeed(account.player))
        assertTrue(quest.openCage(account.player))
        assertEquals(1, account.has(Items.PIGEON_CAGE_425))
        assertEquals(Npcs.OMART, quest.helperStep(account.player, 1)?.npc)
        val early = Account(1, "JERICO", fence).add(Items.BIRD_FEED, Items.PIGEON_CAGE)
        assertFalse(quest.throwFeed(early.player))
        assertFalse(quest.openCage(early.player))
    }

    @Test
    fun `the headquarters give one key and one distillator`() {
        val account = Account(2, "HQ").add(Items.ROTTEN_APPLE)
        quest.mournerKilled(account.player)
        assertEquals(0, account.has(Items.KEY))
        assertTrue(quest.spoilStew(account.player))
        repeat(2) { quest.searchSarahsBox(account.player) }
        assertEquals(1, account.has(Items.DOCTORS_GOWN))
        repeat(2) { quest.mournerKilled(account.player) }
        assertEquals(1, account.has(Items.KEY))
        repeat(2) { quest.searchHqCrate(account.player) }
        assertEquals(1, account.has(Items.DISTILLATOR))
        assertEquals(3, quest.stage(account.player))
        quest.mournerKilled(account.player)
        assertEquals(0, account.has(Items.KEY))
    }

    @Test
    fun `each errand boy only brings back his own safe vial`() {
        val boys =
            listOf(
                Triple(Npcs.HOPS, Npcs.HOPS_341, Items.SULPHURIC_BROLINE),
                Triple(Npcs.CHANCY, Npcs.CHANCY_339, Items.LIQUID_HONEY),
                Triple(Npcs.DA_VINCI, Npcs.DA_VINCI_337, Items.ETHENEA),
            )
        for ((outside, inTown, safe) in boys) {
            for (vial in Biohazard.VIALS) {
                val account = Account(4, "VIALS").add(vial)
                assertTrue(quest.handOver(account.player, outside, vial))
                assertEquals(0, account.has(vial))
                assertEquals(vial.takeIf { it == safe }, quest.takeBack(account.player, inTown))
                assertEquals(if (vial == safe) 1 else 0, account.has(vial))
                assertNull(quest.takeBack(account.player, inTown))
            }
        }
    }

    @Test
    fun `a boy carries one vial and Elena only replaces what is really gone`() {
        val account = Account(4, "VIALS").add(Items.LIQUID_HONEY, Items.ETHENEA)
        assertTrue(quest.handOver(account.player, Npcs.CHANCY, Items.LIQUID_HONEY))
        assertFalse(quest.handOver(account.player, Npcs.CHANCY, Items.ETHENEA))
        repeat(2) { quest.restock(account.player) }
        assertEquals(0, account.has(Items.LIQUID_HONEY))
        assertEquals(1, account.has(Items.ETHENEA))
        assertEquals(1, account.has(Items.SULPHURIC_BROLINE))
        assertEquals(1, account.has(Items.PLAGUE_SAMPLE))
    }

    @Test
    fun `the guard takes the vials but not the sample or the paper`() {
        val account = Account(4, "VIALS").add(*Biohazard.VIALS.toIntArray(), Items.PLAGUE_SAMPLE, Items.TOUCH_PAPER)
        assertEquals(3, quest.takeVials(account.player))
        assertEquals(1, account.has(Items.PLAGUE_SAMPLE))
        assertEquals(1, account.has(Items.TOUCH_PAPER))
        assertEquals(0, quest.takeVials(Account(5, "KING").add(Items.ETHENEA).player))
    }

    @Test
    fun `teleport magic breaks the sample and the ethenea only`() {
        val account = Account(4, "VIALS").add(*Biohazard.VIALS.toIntArray(), Items.PLAGUE_SAMPLE)
        quest.onTeleport(account.player)
        assertEquals(listOf(1, 0, 1, 0), listOf(Items.LIQUID_HONEY, Items.ETHENEA, Items.SULPHURIC_BROLINE, Items.PLAGUE_SAMPLE).map { account.has(it) })
    }

    @Test
    fun `Guidor needs all five things`() {
        val account = Account(4, "VIALS").add(*Biohazard.VIALS.toIntArray(), Items.PLAGUE_SAMPLE)
        assertFalse(quest.testSample(account.player))
        assertEquals(1, account.has(Items.PLAGUE_SAMPLE))
        account.add(Items.TOUCH_PAPER)
        assertTrue(quest.testSample(account.player))
        assertEquals(0, account.has(Items.TOUCH_PAPER))
        assertEquals(Npcs.ELENA, quest.helperStep(account.player, 4)?.npc)
    }

    @Test
    fun `the way out is always open`() {
        assertTrue(quest.isInside(Tile(2551, 3320), Tile(2551, 3321)))
        assertFalse(quest.isInside(Tile(2551, 3320), Tile(2551, 3320)))
        assertTrue(quest.isInside(Tile(2551, 3328), Tile(2551, 3327)))
        assertFalse(quest.isInside(Tile(2551, 3328), Tile(2551, 3328)))
        assertTrue(quest.isInside(Tile(2552, 3325, 1), Tile(2552, 3325, 1)))
        assertFalse(quest.isInside(Tile(2552, 3325, 1), Tile(2551, 3325, 1)))
        assertTrue(quest.isInside(Tile(3282, 3382), Tile(3283, 3382)))
        assertFalse(quest.isInside(Tile(3282, 3382), Tile(3282, 3382)))
    }

    @Test
    fun `the city gate only stops who walks in before the end of the quest`() {
        val gate = Tile(2558, 3300)
        assertFalse(quest.mayPassCityGate(Account(0, null, Tile(2559, 3300)).player, gate))
        assertTrue(quest.mayPassCityGate(Account(0, null, Tile(2557, 3300)).player, gate))
        val done = Account(0, null, Tile(2559, 3300))
        done.varps.setState(Varps.BIOHAZARD_PROGRESS, 16)
        assertTrue(quest.mayPassCityGate(done.player, gate))
    }

    @Test
    fun `the tunnel of Plague City is closed once Biohazard has started`() {
        val account = Account(1, null)
        account.varps.setState(Varps.PLAGUE_CITY_PROGRESS, 29)
        PlagueCity.syncWorld(account.player)
        assertEquals(0, account.varps.getState(667) shr 2 and 1)
    }
}
