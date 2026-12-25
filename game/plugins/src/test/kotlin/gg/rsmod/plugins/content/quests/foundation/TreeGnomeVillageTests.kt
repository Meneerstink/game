package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.quests.foundation.bracket.TreeGnomeVillage
import gg.rsmod.plugins.content.quests.foundation.bracket.TreeGnomeVillage.Tracker
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/14: Tree Gnome Village on the real map and with the real things (donors 2009scape tree, Darkan treegnomevillage). */
class TreeGnomeVillageTests {
    private val quest = TreeGnomeVillage

    private class Account(step: Int, at: Tile = Tile(2509, 3209, 0)) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        private val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also {
            every { it.definitions } returns definitions
            every { it.random(any<Int>()) } returns 2
        }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            set(NEW_ACCOUNT_ATTR, true)
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            if (step > 0) set(TreeGnomeVillage.stepKey, step)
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

        fun learnAll() = Tracker.values().forEach { TreeGnomeVillage.learn(player, it) }
    }

    private fun warlord() = mockk<Npc>(relaxed = true).also { every { it.id } returns Npcs.KHAZARD_WARLORD }

    // ------------------------------------------------------------------------------------------------ the real map

    private fun loc(tile: Tile, type: ObjectType) = RealMapWorld.world.let { world ->
        world.collision.isClipped(tile)
        world.getObject(tile, type)
    }

    @Test
    fun `ballista, wall, door and chest stand where the quest looks for them`() {
        val defs = RealMapWorld.world.definitions
        fun check(tile: Tile, type: ObjectType, id: Int, option: String) {
            val loc = assertNotNull(loc(tile, type), "$tile")
            assertEquals(id, loc.id, "$tile")
            assertTrue(option in defs.get(ObjectDef::class.java, id).options, "$id $option")
        }
        check(TreeGnomeVillage.BALLISTA, ObjectType.INTERACTABLE, Objs.BALLISTA, "Fire")
        check(TreeGnomeVillage.WALL, ObjectType.INTERACTABLE, Objs.CRUMBLED_WALL, "Climb-over")
        check(TreeGnomeVillage.CHEST, ObjectType.INTERACTABLE, Objs.CLOSED_CHEST_2183, "Open")
        check(Tile(2502, 3250, 0), ObjectType.LENGTHWISE_WALL, Objs.DOOR_2184, "Open")
    }

    @Test
    fun `the stronghold is closed until the player climbs the wall, and leads to the ladder and the chest`() {
        val collision = RealMapWorld.world.collision
        val outside = Landing.pocket(collision, TreeGnomeVillage.WALL_SOUTH, limit = 20_000)
        assertFalse(TreeGnomeVillage.WALL_NORTH in outside, "no way in without the wall")
        val inside = Landing.pocket(collision, TreeGnomeVillage.WALL_NORTH, limit = 5_000)
        assertTrue(inside.size in 20..100, "the ground floor: ${inside.size}")
        assertTrue(inside.any { it.isWithinRadius(TreeGnomeVillage.TOWER_LADDER, 1) }, "the ladder")
        assertTrue(inside.all { TreeGnomeVillage.inStronghold(it) }, "inStronghold covers the floor: ${inside.filterNot { TreeGnomeVillage.inStronghold(it) }}")
        assertTrue(outside.none { TreeGnomeVillage.inStronghold(it) }, "inStronghold outside: ${outside.filter { TreeGnomeVillage.inStronghold(it) }}")
        val upstairs = Landing.pocket(collision, Tile(2503, 3254, 1), limit = 5_000)
        assertTrue(TreeGnomeVillage.CHEST_FRONT in upstairs, "the chest")
    }

    @Test
    fun `montai, the ballista and the trackers can be walked to from the maze entrance`() {
        val walk = Landing.pocket(RealMapWorld.world.collision, TreeGnomeVillage.MAZE_ENTRANCE, limit = 60_000)
        val problems = ArrayList<String>()
        if (walk.none { it.isWithinRadius(Tile(2523, 3211, 0), 1) }) problems += "Montai"
        if (walk.none { it.isWithinRadius(Tile(2509, 3209, 0), 1) }) problems += "the ballista"
        if (TreeGnomeVillage.WALL_SOUTH !in walk) problems += "the crumbled wall"
        for (tracker in listOf(Tracker.HEIGHT, Tracker.X)) if (walk.none { it.isWithinRadius(tracker.post, 1) }) problems += "$tracker"
        assertTrue(problems.isEmpty(), "$problems cannot be reached, walkable: ${walk.size}")
        assertTrue(Landing.pocket(RealMapWorld.world.collision, TreeGnomeVillage.MAZE_VILLAGE).size > 1, "the village")
    }

    @Test
    fun `the second tracker is locked up and stands within speaking distance of the bars`() {
        val collision = RealMapWorld.world.collision
        val cell = Landing.pocket(collision, Tracker.Y.post, limit = 500)
        assertFalse(Tracker.Y.talkFrom in cell)
        assertTrue(cell.size <= 8, "the cell: $cell")
        assertTrue(cell.any { it.isWithinRadius(Tracker.Y.talkFrom, 2) })
    }

    // ------------------------------------------------------------------------------------------------ the rules

    @Test
    fun `only all three coordinates and the right x break the wall`() {
        val a = Account(TreeGnomeVillage.TRACKERS)
        assertEquals(3, quest.xCoordinate(a.player))
        assertFalse(quest.shoot(a.player, 3), "no coordinates")
        quest.learn(a.player, Tracker.HEIGHT)
        quest.learn(a.player, Tracker.X)
        assertFalse(quest.shoot(a.player, 3), "two coordinates")
        a.learnAll()
        for (wrong in listOf(1, 2, 4)) assertFalse(quest.shoot(a.player, wrong))
        assertEquals(TreeGnomeVillage.TRACKERS, quest.stageOf(a.player))
        assertFalse(quest.breached(a.player))
        assertTrue(quest.shoot(a.player, 3))
        assertEquals(TreeGnomeVillage.ORB, quest.stageOf(a.player))
        assertTrue(quest.breached(a.player))
    }

    @Test
    fun `the trackers only tell the coordinates on their own step`() {
        val a = Account(TreeGnomeVillage.PLAN)
        a.learnAll()
        assertFalse(Tracker.values().any { quest.knows(a.player, it) })
        assertEquals(4, TreeGnomeVillage.RIDDLES.size)
    }

    @Test
    fun `the chest gives one orb, again when it is lost`() {
        assertFalse(quest.searchChest(Account(TreeGnomeVillage.TRACKERS).player))
        val a = Account(TreeGnomeVillage.ORB)
        assertTrue(quest.searchChest(a.player))
        assertFalse(quest.searchChest(a.player))
        a.bag.remove(Items.ORB_OF_PROTECTION)
        assertTrue(quest.searchChest(a.player))
        assertFalse(quest.searchChest(Account(TreeGnomeVillage.WARLORD).player))
    }

    @Test
    fun `a warlord killed without the conversation carries the orbs, and gives lost ones again`() {
        val a = Account(TreeGnomeVillage.WARLORD)
        quest.warlordKilled(a.player, warlord())
        assertEquals(TreeGnomeVillage.RETURN, quest.stageOf(a.player))
        assertEquals(1, a.bag.getItemCount(Items.ORBS_OF_PROTECTION))
        quest.warlordKilled(a.player, warlord())
        assertEquals(1, a.bag.getItemCount(Items.ORBS_OF_PROTECTION), "never a second set")
        a.bag.remove(Items.ORBS_OF_PROTECTION)
        quest.warlordKilled(a.player, warlord())
        assertEquals(1, a.bag.getItemCount(Items.ORBS_OF_PROTECTION))
        val early = Account(TreeGnomeVillage.ORB)
        quest.warlordKilled(early.player, warlord())
        assertEquals(0, early.bag.getItemCount(Items.ORBS_OF_PROTECTION))
        assertEquals(TreeGnomeVillage.ORB, quest.stageOf(early.player))
    }

    @Test
    fun `the helper walks past the trackers to the ballista and through the stronghold`() {
        val a = Account(TreeGnomeVillage.TRACKERS)
        for (tracker in Tracker.values()) {
            assertEquals(tracker.npc, quest.helperStep(a.player, TreeGnomeVillage.TRACKERS)!!.npc)
            quest.learn(a.player, tracker)
        }
        assertTrue("0003" in quest.helperStep(a.player, TreeGnomeVillage.TRACKERS)!!.journal.first())
        assertEquals(TreeGnomeVillage.WALL_SOUTH, quest.helperStep(Account(TreeGnomeVillage.ORB).player, TreeGnomeVillage.ORB)!!.location)
        assertEquals(TreeGnomeVillage.TOWER_LADDER, quest.helperStep(Account(TreeGnomeVillage.ORB, TreeGnomeVillage.WALL_NORTH).player, TreeGnomeVillage.ORB)!!.location)
        val up = Account(TreeGnomeVillage.ORB, Tile(2503, 3254, 1))
        assertEquals(TreeGnomeVillage.CHEST_FRONT, quest.helperStep(up.player, TreeGnomeVillage.ORB)!!.location)
        up.bag.add(Items.ORB_OF_PROTECTION)
        assertEquals(Npcs.KING_BOLREN, quest.helperStep(up.player, TreeGnomeVillage.ORB)!!.npc)
    }
}
