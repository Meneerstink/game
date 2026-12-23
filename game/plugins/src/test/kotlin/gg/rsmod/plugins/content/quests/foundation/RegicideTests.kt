package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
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
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.RegicideBomb
import gg.rsmod.plugins.content.quests.foundation.bracket.RegicideWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RegicideTests {
    private val quest = Regicide

    private class Account(step: Int, progress: String?, tile: Tile = Tile(2240, 3148)) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // An account of today: older accounts have every quest on the bracket list completed.
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            set(Regicide.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "regicide_progress"), progress)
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

    private fun Account.progress(): Progress? = quest.progress(player)

    @Test
    fun `accounts from the short version continue at the matching point`() {
        val points = listOf(Progress.ENTER_ISAFDAR, Progress.REPORT_TRACKS, Progress.FOLLOW_TRACKS, Progress.FIND_CAMP, Progress.REPORT_DEATH, Progress.RETURN_TO_LATHAS)
        points.forEachIndexed { index, point -> assertEquals(point, Account(index + 1, null).progress()) }
        assertEquals(Progress.FOLLOW_TRACKS, Account(3, "FIND_TRACKS").progress())
        assertNull(Account(0, null).progress())
    }

    @Test
    fun `progress never goes back`() {
        val account = Account(1, "FIND_TRACKS")
        quest.advance(account.player, Progress.MEET_IORWERTH)
        assertEquals(Progress.FIND_TRACKS, account.progress())
        RegicideWorld.followTracks(account.player)
        assertEquals(Progress.REPORT_TRACKS, account.progress())
        assertEquals(2, quest.stage(account.player))
    }

    @Test
    fun `the tracks mean nothing before the tracker asked for them`() {
        val account = Account(1, "MEET_TRACKER")
        RegicideWorld.followTracks(account.player)
        assertEquals(Progress.MEET_TRACKER, account.progress())
    }

    @Test
    fun `the forest is shut towards the camp until the tracker explained it and never on the way back`() {
        val eastForest = Tile(2235, 3148)
        val northForest = Tile(2187, 3166)
        for ((progress, blocked) in listOf(1 to true, 2 to true, 3 to false, 4 to false)) {
            assertEquals(blocked, RegicideWorld.blocksForest(Account(progress, null, Tile(2239, 3148)).player, eastForest), "east, step $progress")
            assertEquals(blocked, RegicideWorld.blocksForest(Account(progress, null, Tile(2187, 3170)).player, northForest), "north, step $progress")
            assertFalse(RegicideWorld.blocksForest(Account(progress, null, Tile(2231, 3148)).player, eastForest))
            assertFalse(RegicideWorld.blocksForest(Account(progress, null, Tile(2187, 3162)).player, northForest))
        }
        assertFalse(RegicideWorld.blocksForest(Account(1, null, Tile(2300, 3200)).player, Tile(2295, 3200)), "other forests stay open")
    }

    @Test
    fun `the camp is only found after the guard`() {
        val early = Account(3, null)
        RegicideWorld.findCamp(early.player)
        assertEquals(Progress.FOLLOW_TRACKS, early.progress())
        val account = Account(4, null)
        RegicideWorld.findCamp(account.player)
        assertEquals(Progress.REPORT_CAMP, account.progress())
    }

    @Test
    fun `both mixing orders end in the same bomb and give the pot back`() {
        val sulphurFirst = Account(4, "DESTROY_TENT").add(Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR, Items.POT_OF_QUICKLIME, Items.STRIP_OF_CLOTH)
        RegicideBomb.mix(sulphurFirst.player, Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR, Items.NAPHTHA_MIX)
        RegicideBomb.mix(sulphurFirst.player, Items.NAPHTHA_MIX, Items.POT_OF_QUICKLIME, RegicideBomb.UNFUSED)
        val limeFirst = Account(4, "DESTROY_TENT").add(Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR, Items.POT_OF_QUICKLIME, Items.STRIP_OF_CLOTH)
        RegicideBomb.mix(limeFirst.player, Items.BARREL_OF_NAPHTHA, Items.POT_OF_QUICKLIME, Items.NAPHTHA_MIX_3223)
        RegicideBomb.mix(limeFirst.player, Items.NAPHTHA_MIX_3223, Items.GROUND_SULPHUR, RegicideBomb.UNFUSED)
        for (account in listOf(sulphurFirst, limeFirst)) {
            assertEquals(1, account.has(RegicideBomb.UNFUSED))
            assertEquals(1, account.has(1931))
            RegicideBomb.addFuse(account.player)
            assertEquals(1, account.has(RegicideBomb.BOMB))
            assertEquals(2, account.inventory.occupiedSlotCount)
        }
    }

    @Test
    fun `a missing ingredient costs nothing`() {
        val account = Account(4, "DESTROY_TENT").add(Items.BARREL_OF_NAPHTHA)
        RegicideBomb.mix(account.player, Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR, Items.NAPHTHA_MIX)
        assertEquals(1, account.has(Items.BARREL_OF_NAPHTHA))
        assertEquals(0, account.has(Items.NAPHTHA_MIX))
    }

    @Test
    fun `the still takes one barrel of tar and returns the barrel`() {
        val early = Account(4, "PREPARE_BOMB").add(Items.BARREL_OF_COALTAR)
        RegicideBomb.fillStill(early.player)
        assertEquals(1, early.has(Items.BARREL_OF_COALTAR))
        val account = Account(4, "DESTROY_TENT").add(Items.BARREL_OF_COALTAR, Items.BARREL_OF_COALTAR)
        repeat(2) { RegicideBomb.fillStill(account.player) }
        assertTrue(quest.has(account.player, Flag.STILL_LOADED))
        assertEquals(1, account.has(Items.BARREL_OF_COALTAR))
        assertEquals(1, account.has(Items.BARREL_3216))
        quest.mark(account.player, Flag.STILL_LOADED, on = false)
        assertFalse(quest.has(account.player, Flag.STILL_LOADED))
    }

    @Test
    fun `the still can be won with the valves and coal and blows when ignored`() {
        val ignored = RegicideBomb.Still(Tile(0, 0)).apply { tarValve = 2 }
        assertTrue((1..20).any { !ignored.step() }, "an open tar valve without the pressure valve must blow")
        val still = RegicideBomb.Still(Tile(0, 0))
        var steps = 0
        while (still.total < RegicideBomb.FULL && steps++ < 400) {
            if (still.heat < 7) still.addCoal()
            still.tarValve = if (still.pressure < 8) 1 else 2
            still.pressureValve = if (still.pressure < 8) 0 else 1
            assertTrue(still.step(), "step $steps: heat ${still.heat}, pressure ${still.pressure}")
        }
        assertEquals(RegicideBomb.FULL, still.total)
    }

    @Test
    fun `each gauge and valve has its own bits`() {
        val still = RegicideBomb.Still(Tile(0, 0)).apply { heat = 8; pressure = 7; pressureValve = 1; tarValve = 2 }
        assertEquals((1 shl 7) or (1 shl 21) or (1 shl 27) or (1 shl 31), still.gauges())
        val empty = RegicideBomb.Still(Tile(0, 0))
        assertEquals(1 or (1 shl 13) or (1 shl 26) or (1 shl 29), empty.gauges())
    }

    @Test
    fun `King Lathas only finishes the quest after Arianwyn and every other point has its own conversation`() {
        val lathas = { step: Int, progress: String -> quest.extraDialogue(Account(step, progress).add(Items.IORWERTHS_MESSAGE).player, step, Npcs.KING_LATHAS) }
        assertNull(lathas(6, "DELIVER_MESSAGE"))
        assertNotNull(lathas(6, "RETURN_TO_LATHAS"))
        assertNotNull(lathas(4, "FIND_CAMP"))
        assertNull(quest.extraDialogue(Account(2, null).player, 2, Npcs.ELF_TRACKER))
        assertNull(quest.extraDialogue(Account(5, null).player, 5, Npcs.LORD_IORWERTH))
        for (point in Progress.values()) assertNotNull(quest.helperStep(Account(point.step, point.name).player, point.step), point.name)
    }
}
