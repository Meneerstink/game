package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.EntityType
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
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.DragonSlayer
import gg.rsmod.plugins.content.quests.foundation.bracket.DragonSlayerVoyage
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/18: Dragon Slayer in full, on the real map and with the real things (donors Darkan and 2009scape dragonslayer). */
class DragonSlayerTests {
    private val quest = DragonSlayer

    private class Account(step: Int, roll: Int = 1) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).apply { if (id == Items.COINS_995 || id == Items.STEEL_NAILS) stacks = true } }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        val bank = ItemContainer(definitions, BANK_KEY)
        private val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        private val world = mockk<World>(relaxed = true).also {
            every { it.definitions } returns definitions
            every { it.random(any<IntRange>()) } returns roll
        }
        private val attributes = AttributeMap().apply {
            set(NEW_ACCOUNT_ATTR, true)
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            if (step > 0) set(DragonSlayer.stepKey, step)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.tile } returns Tile(3200, 3200)
            every { it.inventory } returns bag
            every { it.bank } returns bank
            every { it.equipment } returns worn
            every { it.containers } returns linkedMapOf(INVENTORY_KEY to bag, BANK_KEY to bank, EQUIPMENT_KEY to worn)
            every { it.varps } returns VarpSet((0..4000).toSet())
            every { it.attr } returns attributes
            every { it.skills } returns SkillSet(25)
        }
        val stage get() = DragonSlayer.stage(player)
    }

    private fun pocket(from: Tile, limit: Int = 60_000) = Landing.pocket(RealMapWorld.world.collision, from, limit = limit)

    private fun Set<Tile>.near(tile: Tile, radius: Int = 1) = any { it.isWithinRadius(tile, radius) }

    @Test
    fun `doors, chests and the hole stand where the quest looks for them`() {
        val world = RealMapWorld.world
        val problems = ArrayList<String>()
        fun check(tile: Tile, id: Int, option: String?) {
            world.collision.isClipped(tile)
            val ids = world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).map { it.id }
            if (id !in ids) problems += "$id is not at $tile: $ids"
            if (option != null && option !in world.definitions.get(ObjectDef::class.java, id).options) problems += "$id has no $option"
        }
        check(DragonSlayer.MAZE_DOOR, 2595, "Open")
        check(DragonSlayer.MELZAR_CHEST, 2603, "Open")
        check(DragonSlayer.MAGIC_DOOR, 25115, "Open")
        check(DragonSlayer.THALZAR_CHEST, 2587, "Open")
        check(DragonSlayer.SHIP_HOLE, 25036, null)
        for ((id, option) in listOf(2589 to "Repair", 2604 to "Search", 2604 to "Close") + DragonSlayer.COLOURED_DOORS.keys.map { it to "Open" }) {
            if (option !in world.definitions.get(ObjectDef::class.java, id).options) problems += "$id has no $option"
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `the ship at sea has a deck where the captain, the boy and the player stand`() {
        val world = RealMapWorld.world
        val sea = DragonSlayerVoyage.SEA
        assertEquals(8278, sea.regionId)
        for ((x, z) in listOf(DragonSlayerVoyage.PLAYER_AT, DragonSlayerVoyage.NED_AT, DragonSlayerVoyage.JENKINS_AT)) {
            val tile = Tile(sea.x + x, sea.z + z, 1)
            // The rail may stand along the tile; something solid on it may not.
            world.collision.isClipped(tile)
            assertFalse(world.collision.isClosedOff(tile), "$tile is not free")
        }
        // The ship is in the cache with its locs (a square without its key would sail as empty water).
        val wheel = Tile(sea.x + 13, sea.z + 13, 2)
        world.collision.isClipped(wheel)
        assertTrue(world.chunks.getOrCreate(wheel).getEntities<GameObject>(wheel, EntityType.STATIC_OBJECT).any { it.id == 252 })
        val copy = DragonSlayerVoyage.chunks()
        assertEquals(1, copy.regionSize)
    }

    @Test
    fun `the beach leads to the volcano, Elvarg's lair is only over the wall and the magic door hides the chest`() {
        val problems = ArrayList<String>()
        fun ok(good: Boolean, what: String) { if (!good) problems += what }
        ok(pocket(DragonSlayer.CRANDOR_BEACH).near(Tile(2833, 3255, 0), 3), "beach -> hole")
        val dungeon = pocket(Tile(2833, 9658, 0))
        ok(dungeon.near(Tile(2845, 9636, 0), 0), "dungeon -> wall")
        ok(!dungeon.near(DragonSlayer.ELVARG_LAIR, 0), "the lair is open without the wall")
        ok(pocket(Tile(2847, 9636, 0)).near(DragonSlayer.ELVARG_LAIR, 0), "wall -> Elvarg")
        ok(pocket(DragonSlayer.MAGIC_DOOR_EAST).near(DragonSlayer.THALZAR_CHEST), "magic door -> chest")
        ok(!pocket(DragonSlayer.MAGIC_DOOR_WEST).near(DragonSlayer.THALZAR_CHEST, 0), "the chest is open without the door")
        ok(pocket(DragonSlayer.SHIP_QUAY).size > 500, "the quay is closed off")
        ok(pocket(Tile(3048, 3208, 0)).near(DragonSlayer.SHIP_HOLE), "ladder -> hole in the hold")
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `everything can be gathered in any order and the steps follow`() {
        val a = Account(DragonSlayer.MAP)
        a.bag.add(Items.COINS_995, 12_000)
        assertTrue(quest.buyShip(a.player))
        assertEquals(10_000, a.bag.getItemCount(Items.COINS_995))
        assertEquals(DragonSlayer.MAP, a.stage, "the map comes first")
        assertFalse(quest.buyShip(a.player), "one ship")
        assertTrue(quest.buyFromWormbrain(a.player))
        assertFalse(quest.misses(a.player, DragonSlayer.LOZAR_PIECE))
        assertEquals(DragonSlayer.MAP, a.stage)
        a.bag.add(DragonSlayer.MELZAR_PIECE, 1)
        a.bank.add(DragonSlayer.THALZAR_PIECE, 1)
        quest.advance(a.player)
        assertEquals(DragonSlayer.REPAIR, a.stage, "the ship was already bought")
        a.bank.remove(DragonSlayer.THALZAR_PIECE, 1)
        assertTrue(quest.misses(a.player, DragonSlayer.THALZAR_PIECE), "a lost piece can be found again")
        a.bag.add(DragonSlayer.THALZAR_PIECE, 1)
        quest.joinPieces(a.player)
        assertTrue(a.bag.contains(Items.CRANDOR_MAP))
        DragonSlayer.PIECES.forEach { assertFalse(a.bag.contains(it)); assertFalse(quest.misses(a.player, it)) }
    }

    @Test
    fun `the magic door takes each of the four things once`() {
        val a = Account(DragonSlayer.MAP)
        listOf(Items.WIZARDS_MIND_BOMB, Items.SILK, Items.LOBSTER_POT, Items.CRAYFISH_CAGE).forEach { a.bag.add(it, 1) }
        assertTrue(quest.offerToDoor(a.player, Items.WIZARDS_MIND_BOMB))
        assertTrue(quest.offerToDoor(a.player, Items.SILK))
        assertTrue(quest.offerToDoor(a.player, Items.LOBSTER_POT))
        assertFalse(quest.offerToDoor(a.player, Items.CRAYFISH_CAGE), "one cage is enough")
        assertTrue(a.bag.contains(Items.CRAYFISH_CAGE))
        assertFalse(quest.doorOpen(a.player))
        assertFalse(quest.offerToDoor(a.player, Items.BOWL_UNFIRED), "not carried")
        a.bag.add(Items.BOWL_UNFIRED, 1)
        assertTrue(quest.offerToDoor(a.player, Items.BOWL_UNFIRED))
        assertTrue(quest.doorOpen(a.player))
        assertFalse(quest.offerToDoor(Account(DragonSlayer.OZIACH).also { it.bag.add(Items.SILK, 1) }.player, Items.SILK), "not in the quest yet")
    }

    @Test
    fun `keys fall in the maze only, never twice`() {
        fun npc(id: Int, at: Tile) = mockk<Npc>(relaxed = true).also { every { it.id } returns id; every { it.tile } returns at }
        val a = Account(DragonSlayer.MAP)
        assertEquals(Items.KEY_1543, quest.keyDropped(a.player, npc(Npcs.ZOMBIE_RAT, Tile(2930, 3252))))
        assertEquals(Items.KEY_1547, quest.keyDropped(a.player, npc(Npcs.MELZAR_THE_MAD, Tile(2929, 9649))))
        assertNull(quest.keyDropped(a.player, npc(Npcs.LESSER_DEMON_4694, Tile(2840, 9605))), "the lesser demons of Karamja carry no key")
        assertNull(quest.keyDropped(Account(DragonSlayer.MAP, roll = 2).player, npc(Npcs.ZOMBIE_RAT, Tile(2930, 3252))))
        a.bag.add(Items.KEY_1543, 1)
        assertNull(quest.keyDropped(a.player, npc(Npcs.ZOMBIE_RAT, Tile(2930, 3252))))
    }

    @Test
    fun `Ned takes the map, waits on the ship and Crandor is reached only after the voyage`() {
        val a = Account(DragonSlayer.CAPTAIN)
        assertFalse(quest.nedTakesMap(a.player), "no map")
        a.bag.add(Items.CRANDOR_MAP, 1)
        assertTrue(quest.nedTakesMap(a.player))
        assertEquals(DragonSlayer.ELVARG, a.stage)
        assertFalse(a.bag.contains(Items.CRANDOR_MAP))
        assertTrue(quest.nedWaits(a.player))
        assertFalse(quest.reachedCrandor(a.player))
        assertEquals(Npcs.NED, quest.helperStep(a.player, a.stage)!!.npc)
        assertEquals(DragonSlayer.SHIP_QUAY, quest.helperStep(a.player, a.stage)!!.location)
        quest.wrecked(a.player)
        assertFalse(quest.nedWaits(a.player))
        assertTrue(quest.reachedCrandor(a.player))
        assertFalse(quest.shipMended(a.player))
        assertNotNull(quest.helperStep(a.player, a.stage)!!.fight)
    }

    @Test
    fun `a player of the old quest goes on where he was`() {
        val sailed = Account(DragonSlayer.ELVARG)
        assertTrue(quest.reachedCrandor(sailed.player))
        assertFalse(quest.nedWaits(sailed.player))
        // Step 6 of the old quest: all three pieces in the bag, no ship of his own yet.
        val old = Account(DragonSlayer.CAPTAIN)
        DragonSlayer.PIECES.forEach { old.bag.add(it, 1) }
        assertTrue(quest.ownsShip(old.player))
        assertEquals(DragonSlayer.steps[DragonSlayer.REPAIR - 1], quest.helperStep(old.player, old.stage))
        quest.joinPieces(old.player)
        assertTrue(old.bag.contains(Items.CRANDOR_MAP))
    }

    @Test
    fun `the journal has a line for everything that is still open`() {
        val a = Account(DragonSlayer.MAP)
        val text = quest.getObjective(a.player, a.stage).objectives.joinToString("\n")
        listOf("Melzar", "Oracle", "Wormbrain", "Klarense", "hole", "Ned", "Duke").forEach { assertTrue(it in text, "$it is missing in\n$text") }
    }
}
