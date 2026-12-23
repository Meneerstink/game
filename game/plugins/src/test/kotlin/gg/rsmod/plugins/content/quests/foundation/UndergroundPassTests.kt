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
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPass.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassIban
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassOrbs
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UndergroundPassTests {
    private val quest = UndergroundPass

    private class Account(step: Int, progress: String?, tile: Tile = Tile(2438, 3313)) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // An account of today: older accounts have every quest on the bracket list completed.
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            set(UndergroundPass.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "underground_pass_progress"), progress)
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

    private fun npc(id: Int): Npc = mockk<Npc>(relaxed = true).also { every { it.id } returns id }

    @Test
    fun `accounts from the short version continue at the matching point`() {
        val points = listOf(Progress.KOFTIK, Progress.PALADINS, Progress.DWARVES, Progress.DOLL, Progress.TEMPLE, Progress.LATHAS)
        points.forEachIndexed { index, point -> assertEquals(point, Account(index + 1, null).progress()) }
        // Saved progress of an earlier step never holds a later step back.
        assertEquals(Progress.DOLL, Account(4, "ORBS").progress())
        assertNull(Account(0, null).progress())
    }

    @Test
    fun `progress never goes back`() {
        val account = Account(1, "ORBS")
        quest.advance(account.player, Progress.BRIDGE)
        assertEquals(Progress.ORBS, account.progress())
        quest.advance(account.player, Progress.PALADINS)
        assertEquals(Progress.PALADINS, account.progress())
        assertEquals(2, quest.stage(account.player))
        val notStarted = Account(0, null)
        quest.advance(notStarted.player, Progress.DOLL)
        assertEquals(0, quest.stage(notStarted.player))
    }

    @Test
    fun `every flag fits in one saved number`() {
        val account = Account(4, null)
        assertTrue(Flag.values().size < 31)
        for (flag in Flag.values()) {
            assertFalse(quest.has(account.player, flag), flag.name)
            quest.mark(account.player, flag)
            assertTrue(quest.has(account.player, flag), flag.name)
        }
    }

    @Test
    fun `the four orbs in the furnace open the way to the well`() {
        val account = Account(1, "ORBS")
        UndergroundPassOrbs.ORBS.forEachIndexed { index, orb ->
            assertEquals(Progress.ORBS, account.progress(), "before orb $index")
            account.add(orb.item)
            UndergroundPassOrbs.burnOrb(account.player, orb)
            assertEquals(0, account.has(orb.item))
            assertTrue(quest.has(account.player, orb.flag))
        }
        assertEquals(Progress.UNICORN, account.progress())
    }

    @Test
    fun `each paladin leaves his own badge only once`() {
        for ((paladin, badge, flag) in UndergroundPassOrbs.BADGES) {
            val account = Account(2, "PALADINS")
            UndergroundPassOrbs.offer(account.player, badge, flag)
            assertFalse(quest.has(account.player, flag), "no badge for ${paladin}, nothing to offer")
            account.add(badge)
            UndergroundPassOrbs.offer(account.player, badge, flag)
            assertTrue(quest.has(account.player, flag))
            assertEquals(0, account.has(badge))
        }
    }

    @Test
    fun `the doll is only ready with all four parts`() {
        val account = Account(4, "DOLL").add(Items.DOLL_OF_IBAN)
        UndergroundPassIban.followerKilled(account.player, npc(Npcs.KALRAG))
        assertTrue(quest.has(account.player, Flag.BLOOD))
        UndergroundPassIban.DOLL_PARTS.forEach { (part, flag) ->
            assertEquals(Progress.DOLL, account.progress(), "before $flag")
            account.add(part)
            UndergroundPassIban.bindPart(account.player, part)
            assertEquals(0, account.has(part))
            assertTrue(quest.has(account.player, flag))
        }
        assertEquals(Progress.TEMPLE, account.progress())
    }

    @Test
    fun `without the doll Kalrags blood is lost`() {
        val account = Account(4, "DOLL")
        UndergroundPassIban.followerKilled(account.player, npc(Npcs.KALRAG))
        assertFalse(quest.has(account.player, Flag.BLOOD))
    }

    @Test
    fun `the demons give one amulet each and the chest takes all three`() {
        val account = Account(4, "DOLL")
        val demons = listOf(Npcs.OTHAINIAN, Npcs.DOOMION, Npcs.HOLTHION)
        demons.take(2).forEach { demon -> repeat(2) { UndergroundPassIban.followerKilled(account.player, npc(demon)) } }
        assertEquals(1, account.has(Items.AMULET_OF_OTHANIAN))
        assertEquals(1, account.has(Items.AMULET_OF_DOOMION))
        UndergroundPassIban.openShadowChest(account.player)
        assertEquals(0, account.has(Items.IBANS_SHADOW))
        UndergroundPassIban.followerKilled(account.player, npc(demons.last()))
        UndergroundPassIban.openShadowChest(account.player)
        assertEquals(1, account.has(Items.IBANS_SHADOW))
        assertEquals(0, account.has(Items.AMULET_OF_OTHANIAN) + account.has(Items.AMULET_OF_DOOMION) + account.has(Items.AMULET_OF_HOLTHION))
    }

    @Test
    fun `Kardias chest needs the cat outside and gives the doll and the book`() {
        val account = Account(3, "DWARVES")
        UndergroundPassIban.openKardiasChest(account.player)
        assertEquals(0, account.has(Items.DOLL_OF_IBAN))
        quest.mark(account.player, Flag.CAT)
        repeat(2) { UndergroundPassIban.openKardiasChest(account.player) }
        assertEquals(1, account.has(Items.DOLL_OF_IBAN))
        assertEquals(1, account.has(Items.HISTORY_OF_IBAN))
        assertEquals(Progress.DOLL, account.progress())
    }

    @Test
    fun `every path over the grid leads from one side to the other`() {
        repeat(50) {
            val path = UndergroundPassCaves.newGridPath()
            val safe = gridTiles().filter { UndergroundPassCaves.isSafe(path, it) }.toSet()
            assertTrue(safe.isNotEmpty())
            val reached = mutableSetOf(safe.minByOrNull { it.x }!!)
            do {
                val more = safe.filter { tile -> tile !in reached && reached.any { it.isWithinRadius(tile, 1) } }
                reached += more
            } while (more.isNotEmpty())
            assertEquals(safe.minOf { it.x }, reached.minOf { it.x })
            assertEquals(safe.maxOf { it.x }, reached.maxOf { it.x }, "path $path")
        }
    }

    private fun gridTiles(): List<Tile> =
        (2467..2476).flatMap { x -> (9673..9682).map { z -> Tile(x, z) } }
}
