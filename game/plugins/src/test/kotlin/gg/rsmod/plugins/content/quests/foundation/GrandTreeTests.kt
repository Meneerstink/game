package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.TheGrandTree
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/13: The Grand Tree on the real map and with the real things (OSRS Wiki; donor 2009scape grandtree). */
class GrandTreeTests {
    private val quest = TheGrandTree

    private class Account(step: Int, rock: Int? = null, at: Tile = Tile(2466, 3497, 0)) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        private val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // A new account: an old one has every quest completed.
            set(NEW_ACCOUNT_ATTR, true)
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            if (step > 0) set(TheGrandTree.stepKey, step)
            rock?.let { set(AttributeKey<Int>(persistenceKey = "grand_tree_rock"), it) }
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.tile } returns at
            every { it.inventory } returns bag
            every { it.bank } returns bank
            every { it.equipment } returns worn
            every { it.containers } returns linkedMapOf(INVENTORY_KEY to bag, BANK_KEY to bank, EQUIPMENT_KEY to worn)
            every { it.varps } returns varps
            every { it.attr } returns attributes
            every { it.skills } returns SkillSet(25)
        }
    }

    // ------------------------------------------------------------------------------------------------ the real map

    @Test
    fun `every root that can hide the rock is a root and can be reached from the king`() {
        val world = RealMapWorld.world
        val walk = Landing.pocket(world.collision, TheGrandTree.TUNNEL_LADDER, limit = 20_000)
        val problems = ArrayList<String>()
        for (root in TheGrandTree.ROOTS) {
            world.collision.isClipped(root) // loads the square
            val loc = world.getObject(root, ObjectType.INTERACTABLE) ?: world.getObject(root, ObjectType.DIAGONAL_INTERACTABLE)
            if (loc == null) { problems += "$root: no root here"; continue }
            val def = world.definitions.get(ObjectDef::class.java, loc.id)
            if ("Search" !in def.options) problems += "$root: ${loc.id} ${def.name} has no Search"
            val turned = loc.rot and 1 == 1
            val w = if (turned) def.length else def.width
            val l = if (turned) def.width else def.length
            val beside = (0 until w).flatMap { listOf(root.transform(it, -1), root.transform(it, l)) } + (0 until l).flatMap { listOf(root.transform(-1, it), root.transform(w, it)) }
            if (beside.none { it in walk }) problems += "$root: cannot be walked to"
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n") + "\nwalkable: ${walk.size}")
    }

    @Test
    fun `the tunnel leads from Glough's trapdoor past the demon to the king`() {
        val walk = Landing.pocket(RealMapWorld.world.collision, TheGrandTree.BELOW_TRAPDOOR, limit = 20_000)
        assertTrue(TheGrandTree.DEMON_FIGHT in walk, "the demon")
        assertTrue(walk.any { it.isWithinRadius(TheGrandTree.TUNNEL_KING, 1) }, "the king")
        assertTrue(TheGrandTree.TUNNEL_LADDER in walk, "the ladder")
    }

    @Test
    fun `the places the quest puts the player on are open floor`() {
        val collision = RealMapWorld.world.collision
        for (tile in listOf(TheGrandTree.TREE_FOOT, TheGrandTree.PLATFORM, TheGrandTree.CELL_DOOR, TheGrandTree.CRASH, TheGrandTree.OFFICE, TheGrandTree.TREE_FLOOR, TheGrandTree.STRONGHOLD_GATE)) {
            assertTrue(Landing.pocket(collision, tile).size > 1, "$tile")
        }
        // Locked up means locked up: one tile between walls and the door.
        assertEquals(1, Landing.pocket(collision, TheGrandTree.PLAYERS_CELL).size, "the cell is closed")
    }

    // ------------------------------------------------------------------------------------------------ the evidence

    @Test
    fun `the journal and the plans turn up on their own step, again when lost, and never twice`() {
        assertFalse(quest.searchCupboard(Account(TheGrandTree.PRISONER).player))
        val a = Account(TheGrandTree.ACCUSE)
        assertTrue(quest.searchCupboard(a.player))
        assertFalse(quest.searchCupboard(a.player))
        a.bag.remove(Items.GLOUGHS_JOURNAL)
        assertTrue(quest.searchCupboard(a.player))

        assertFalse(quest.openChest(Account(TheGrandTree.CHEST_TALK).player))
        val b = Account(TheGrandTree.PLANS)
        assertTrue(quest.openChest(b.player))
        assertFalse(quest.openChest(b.player))
        b.bag.remove(Items.INVASION_PLANS)
        assertTrue(quest.openChest(b.player))
    }

    @Test
    fun `only the twigs T U Z O from the west open the trapdoor`() {
        val tuzo = listOf<Int?>(Items.TWIGS, Items.TWIGS_790, Items.TWIGS_791, Items.TWIGS_792)
        assertTrue(quest.spellsOpen(tuzo))
        assertFalse(quest.spellsOpen(tuzo.reversed()))
        assertFalse(quest.spellsOpen(tuzo.take(3) + null))
    }

    @Test
    fun `the rock lies under one root for each account and is found once`() {
        for (index in TheGrandTree.ROOTS.indices) {
            val a = Account(TheGrandTree.ROCK, rock = index)
            val found = TheGrandTree.ROOTS.filter { quest.searchRoot(a.player, it) }
            assertEquals(listOf(TheGrandTree.ROOTS[index]), found)
            assertEquals(1, a.bag.getItemCount(Items.DACONIA_ROCK))
        }
        val early = Account(TheGrandTree.TUNNEL, rock = 0)
        assertFalse(quest.searchRoot(early.player, TheGrandTree.ROOTS[0]))
    }

    // ------------------------------------------------------------------------------------------------ the way there

    @Test
    fun `the trip to the demon step ends at Glough's tree, not in the tunnel`() {
        val step = quest.steps[TheGrandTree.DEMON - 1]
        assertEquals(TheGrandTree.DEMON_FIGHT, step.location)
        assertEquals(TheGrandTree.TREE_FOOT, step.travel)
        assertEquals(TheGrandTree.TREE_FOOT, quest.helperStep(Account(TheGrandTree.DEMON).player, TheGrandTree.DEMON)!!.location)
    }

    @Test
    fun `the helper walks through the two part steps`() {
        val a = Account(TheGrandTree.CHEST)
        assertEquals(Npcs.ANITA, quest.helperStep(a.player, TheGrandTree.CHEST)!!.npc)
        a.bag.add(Items.GLOUGHS_KEY)
        assertEquals(-1, quest.helperStep(a.player, TheGrandTree.CHEST)!!.npc)
        assertEquals(Npcs.CAPTAIN_ERRDO, quest.helperStep(Account(TheGrandTree.SHIPYARD).player, TheGrandTree.SHIPYARD)!!.npc)
        assertEquals(Npcs.FOREMAN, quest.helperStep(Account(TheGrandTree.SHIPYARD, at = Tile(2960, 3041, 0)).player, TheGrandTree.SHIPYARD)!!.npc)
    }

    @Test
    fun `the gate guard stops the wanted player only during the quest`() {
        assertNull(quest.gateGuard(Account(TheGrandTree.CELL).player, entering = true))
        for (stage in TheGrandTree.SHIPYARD..TheGrandTree.DEMON) assertNotNull(quest.gateGuard(Account(stage).player, entering = true), "stage $stage")
        assertNotNull(quest.gateGuard(Account(TheGrandTree.SHIPYARD).player, entering = false))
        assertNull(quest.gateGuard(Account(TheGrandTree.CHEST).player, entering = false))
        assertNull(quest.gateGuard(Account(TheGrandTree.TUNNEL).player, entering = true))
    }
}
