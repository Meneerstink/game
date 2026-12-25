package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.quests.foundation.bracket.TempleOfIkov
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/16: Temple of Ikov on the real map and with the real things (donors 2009scape templeofikov, Darkan templeofikov). */
class TempleOfIkovTests {
    private val quest = TempleOfIkov

    private class Account(step: Int, at: Tile = TempleOfIkov.FEAR_GATE.transform(0, -1), thieving: Int = 42, roll: Int = 2) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).apply { if (id == Items.ICE_ARROWS) stacks = true } }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also {
            every { it.definitions } returns definitions
            every { it.random(any<Int>()) } returns roll
        }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            set(NEW_ACCOUNT_ATTR, true)
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            if (step > 0) set(TempleOfIkov.stepKey, step)
        }
        private val levels = SkillSet(25).apply { setBaseLevel(Skills.THIEVING, thieving) }
        var tile = at
        val player = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.tile } answers { tile }
            every { it.inventory } returns bag
            every { it.bank } returns bank
            every { it.equipment } returns worn
            every { it.containers } returns linkedMapOf(INVENTORY_KEY to bag, BANK_KEY to bank, EQUIPMENT_KEY to worn)
            every { it.varps } returns varps
            every { it.attr } returns attributes
            every { it.skills } returns levels
        }

        fun wear(item: Int) = worn.set(2, Item(item))
        val stage get() = TempleOfIkov.stageOf(player)
    }

    private fun npc(npcId: Int) = mockk<Npc>(relaxed = true).also { every { it.id } returns npcId }

    // ------------------------------------------------------------------------------------------------ the real map

    private fun pocket(from: Tile, limit: Int = 30_000) = Landing.pocket(RealMapWorld.world.collision, from, limit = limit)

    private fun Set<Tile>.near(tile: Tile, radius: Int = 1) = any { it.isWithinRadius(tile, radius) }

    @Test
    fun `gates, levers, doors and chests stand where the quest looks for them`() {
        val world = RealMapWorld.world
        val problems = ArrayList<String>()
        // Not World.getObject: the lever bracket is a type 7 wall decoration, which ObjectType does not know.
        fun ids(tile: Tile) = world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).map { it.id }
        fun check(tile: Tile, id: Int, option: String?) {
            world.collision.isClipped(tile)
            if (id !in ids(tile)) problems += "$id is not at $tile: ${ids(tile)}"
            if (option != null && option !in world.definitions.get(ObjectDef::class.java, id).options) problems += "$id has no $option"
        }
        check(TempleOfIkov.TRAPPED_LEVER, Objs.LEVER_91, "Pull")
        check(TempleOfIkov.TRAPPED_LEVER, Objs.LEVER_91, "Search for traps")
        check(TempleOfIkov.WARRIOR_DOOR, Objs.DOOR_92, "Open")
        check(TempleOfIkov.BACK_DOOR, Objs.DOOR_93, "Open")
        check(TempleOfIkov.LEVER_BRACKET, Objs.LEVER_BRACKET, null)
        TempleOfIkov.CHESTS.forEach { check(it, Objs.CLOSED_CHEST_35122, "Open") }
        for ((spot, gates) in listOf(TempleOfIkov.FEAR_GATE to setOf(Objs.GATE_94, Objs.GATE_95), TempleOfIkov.ICE_GATE to setOf(Objs.GATE_89, Objs.GATE_90))) {
            world.collision.isClipped(spot)
            if (ids(spot).none { it in gates }) problems += "no gate at $spot"
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `every part of the dungeon can be walked and the doors are the only way on`() {
        val problems = ArrayList<String>()
        fun ok(good: Boolean, what: String) { if (!good) problems += what }
        val hall = pocket(Tile(2661, 9813, 0))
        ok(hall.near(TempleOfIkov.FEAR_GATE), "hall -> fear gate")
        ok(hall.near(TempleOfIkov.ICE_GATE), "hall -> ice gate")
        ok(hall.near(TempleOfIkov.LEVER_BRACKET), "hall -> bracket")
        ok(hall.near(TempleOfIkov.DARK_STAIRS), "hall -> dark stairs")
        ok(!hall.near(TempleOfIkov.TRAPPED_LEVER), "the chamber is open without the gate")
        val fear = pocket(TempleOfIkov.TRAPPED_LEVER.transform(0, -1))
        ok(fear.near(TempleOfIkov.FEAR_GATE), "chamber -> fear gate")
        ok(fear.near(TempleOfIkov.BRIDGE_EAST, 0), "chamber -> bridge east")
        ok(!fear.near(TempleOfIkov.LOST_LEVER), "the lever room is open without the bridge")
        ok(fear.near(TempleOfIkov.WARRIOR_DOOR), "chamber -> warrior door")
        ok(fear.near(TempleOfIkov.PIT) || pocket(TempleOfIkov.PIT).size > 20, "the pit has no floor")
        val arena = pocket(TempleOfIkov.WARRIOR_FIGHT)
        ok(arena.near(TempleOfIkov.WARRIOR_DOOR) && arena.near(TempleOfIkov.BACK_DOOR), "arena between the doors")
        ok(!arena.near(TempleOfIkov.WINELDA_POST), "arena leaks to Winelda")
        val behind = pocket(TempleOfIkov.WINELDA_POST.transform(-1, 0))
        ok(behind.near(TempleOfIkov.BACK_DOOR), "Winelda -> back door")
        ok(!behind.near(TempleOfIkov.ACROSS_THE_LAVA, 0), "the lava does not stop anyone")
        // The secret wall 1586 at 2643,9892 stands between the tunnels and the temple.
        ok(pocket(TempleOfIkov.ACROSS_THE_LAVA).any { it.x == 2643 && it.z in 9891..9893 }, "over the lava -> the secret wall")
        val temple = pocket(Tile(2643, 9894, 0))
        ok(temple.near(TempleOfIkov.GUARDIAN_POST) && temple.near(TempleOfIkov.STAFF), "secret wall -> guardians and staff (${temple.size})")
        val ice = pocket(TempleOfIkov.ICE_GATE.transform(0, -1))
        TempleOfIkov.CHESTS.forEach { ok(ice.near(it), "ice room -> chest $it") }
        val west = pocket(TempleOfIkov.BRIDGE_WEST)
        ok(west.near(TempleOfIkov.LOST_LEVER) || west.near(Tile(2645, 9828, 0)), "bridge west -> lever room (${west.size})")
        ok(west.near(TempleOfIkov.SHALLOW_LAVA, 0) || pocket(TempleOfIkov.SHALLOW_LAVA).size > 1, "the shallow lava is a trap")
        ok(pocket(TempleOfIkov.LUCIENS_HOUSE, 5_000).size > 3, "Lucien's house")
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `both ends of the bridge start the walk and lead to the other side`() {
        for (z in 9828..9829) {
            assertEquals(Tile(2647, z, 0), quest.otherEnd(Tile(2650, z, 0)))
            assertEquals(Tile(2651, z, 0), quest.otherEnd(Tile(2648, z, 0)))
            assertTrue(SimplePolygonArea(arrayOf(Tile(2650, 9828), Tile(2650, 9829))).containsTile(Tile(2650, z)))
        }
        for (off in listOf(Tile(2647, 9828, 0), Tile(2651, 9829, 0), Tile(2650, 9827, 0), Tile(2650, 9828, 1))) assertNull(quest.otherEnd(off))
        assertFalse(SimplePolygonArea(arrayOf(Tile(2650, 9828), Tile(2650, 9829))).containsTile(Tile(2651, 9828)))
    }

    // ------------------------------------------------------------------------------------------------ the rules

    @Test
    fun `the gate of fear opens for the pendant only, and always from the inside`() {
        val a = Account(TempleOfIkov.GATE)
        assertFalse(quest.passFearGate(a.player))
        a.wear(Items.PENDANT_OF_LUCIEN)
        assertTrue(quest.passFearGate(a.player))
        assertEquals(TempleOfIkov.LEVER, a.stage)
        a.worn.removeAll()
        assertFalse(quest.passFearGate(a.player))
        a.tile = TempleOfIkov.FEAR_GATE.transform(0, 1)
        assertTrue(quest.passFearGate(a.player))
    }

    @Test
    fun `the lever drops who did not find the trap`() {
        val low = Account(TempleOfIkov.LEVER, thieving = 41)
        assertFalse(quest.searchForTraps(low.player))
        assertFalse(quest.pullTrappedLever(low.player))
        assertEquals(TempleOfIkov.LEVER, low.stage)
        val a = Account(TempleOfIkov.LEVER)
        assertFalse(quest.pullTrappedLever(a.player))
        assertFalse(quest.passWarriorDoor(a.player))
        assertTrue(quest.searchForTraps(a.player))
        assertTrue(quest.pullTrappedLever(a.player))
        assertEquals(TempleOfIkov.WARRIOR, a.stage)
        assertTrue(quest.passWarriorDoor(a.player))
    }

    @Test
    fun `one chest of the six holds ice arrows, and the way out of the ice room is always open`() {
        val a = Account(TempleOfIkov.WARRIOR, at = TempleOfIkov.ICE_GATE.transform(0, 1))
        assertFalse(quest.passIceGate(a.player))
        quest.openIceRoom(a.player)
        assertTrue(quest.passIceGate(a.player))
        assertTrue(quest.passIceGate(Account(TempleOfIkov.WARRIOR, at = TempleOfIkov.ICE_GATE.transform(0, -1)).player))
        val found = TempleOfIkov.CHESTS.map { quest.searchChest(a.player, it) }
        assertEquals(3, found[2], "$found")
        assertEquals(found.filter { it > 0 }.sum(), a.bag.getItemCount(Items.ICE_ARROWS))
        assertEquals(1, found.count { it > 0 }, "$found")
        assertEquals(0, quest.searchChest(a.player, Tile(3200, 3200, 0)))
    }

    @Test
    fun `the choice in the temple decides who Lucien is`() {
        val light = Account(TempleOfIkov.TEMPLE)
        assertTrue(quest.choose(light.player, TempleOfIkov.FOR_ARMADYL))
        assertFalse(quest.choose(light.player, TempleOfIkov.FOR_LUCIEN), "never twice")
        assertEquals(TempleOfIkov.Staff.AGREED, quest.reachForStaff(light.player))
        assertNotNull(quest.refusal(light.player, npc(Npcs.LUCIEN)))
        light.wear(Items.ARMADYL_PENDANT)
        assertNull(quest.refusal(light.player, npc(Npcs.LUCIEN)))
        val dark = Account(TempleOfIkov.TEMPLE)
        assertTrue(quest.choose(dark.player, TempleOfIkov.FOR_LUCIEN))
        quest.lucienKilled(dark.player, npc(Npcs.LUCIEN))
        assertEquals(TempleOfIkov.LUCIEN, dark.stage)
        assertEquals(TempleOfIkov.Staff.NO_REASON, quest.reachForStaff(Account(TempleOfIkov.WITCH).player))
    }

    @Test
    fun `without ice arrows the fire warrior cannot be attacked`() {
        val a = Account(TempleOfIkov.WARRIOR)
        assertNotNull(quest.refusal(a.player, npc(Npcs.FIRE_WARRIOR_OF_LESARKUS)))
        assertNull(quest.refusal(a.player, npc(Npcs.WINELDA)))
    }

    @Test
    fun `the helper follows the pendant, the ice and the chosen side`() {
        fun helper(a: Account) = quest.helperStep(a.player, a.stage)!!
        val a = Account(TempleOfIkov.GATE)
        assertEquals(Npcs.LUCIEN_273, helper(a).npc)
        a.bag.add(Items.PENDANT_OF_LUCIEN)
        assertEquals(-1, helper(a).npc)
        val warrior = Account(TempleOfIkov.WARRIOR)
        assertEquals(TempleOfIkov.BRIDGE_EAST, helper(warrior).location)
        warrior.bag.add(Items.LEVER)
        assertEquals(Tile(2671, 9805, 0), helper(warrior).location)
        quest.openIceRoom(warrior.player)
        assertEquals(TempleOfIkov.ICE_GATE, helper(warrior).location)
        warrior.bag.add(Items.ICE_ARROWS)
        assertEquals(TempleOfIkov.BACK_DOOR, helper(warrior).location)
        val end = Account(TempleOfIkov.TEMPLE)
        quest.choose(end.player, TempleOfIkov.FOR_LUCIEN)
        assertEquals(TempleOfIkov.STAFF, helper(end).location)
        end.bag.add(Items.STAFF_OF_ARMADYL)
        assertEquals(TempleOfIkov.LUCIENS_HOUSE, helper(end).location)
    }
}
