package gg.rsmod.plugins.content.quests.foundation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.quests.foundation.bracket.ErnestManor
import gg.rsmod.plugins.content.quests.foundation.bracket.ErnestTheChicken
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** QUESTS-VOLLEDIG/03: the lever cellar, the three parts and an old save of the short version. */
class ErnestManorTests {
    private val attributes = AttributeMap()
    private val player = mockk<Player>(relaxed = true)

    init {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { player.world } returns world
        every { player.attr } returns attributes
        every { player.varps } returns VarpSet((0..8000).toSet())
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.bank } returns ItemContainer(DEFINITIONS, BANK_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
    }

    private fun mask(up: String) = up.sumOf { 1 shl (it - 'A') }

    private fun open(up: String) = (1..9).filter { ErnestManor.doorMask(mask(up)) and (1 shl (it - 1)) != 0 }

    // The rooms of the cellar: start, east (levers C and D), middle, west, north-west (levers E and F), north, oil.
    private val doors = mapOf(1 to ("north" to "east"), 2 to ("northwest" to "north"), 3 to ("middle" to "east"), 4 to ("west" to "middle"),
        5 to ("oil" to "start"), 6 to ("middle" to "north"), 7 to ("west" to "northwest"), 8 to ("start" to "east"), 9 to ("start" to "middle"))
    private val leverRooms = mapOf('A' to "start", 'B' to "start", 'C' to "east", 'D' to "east", 'E' to "northwest", 'F' to "northwest")

    private fun next(state: Pair<String, Int>): List<Pair<String, Int>> {
        val (room, levers) = state
        val unlocked = ErnestManor.doorMask(levers)
        return doors.filter { unlocked and (1 shl (it.key - 1)) != 0 && (it.value.first == room || it.value.second == room) }
            .map { (if (it.value.first == room) it.value.second else it.value.first) to levers } +
            leverRooms.filter { it.value == room }.map { room to (levers xor (1 shl (it.key - 'A'))) }
    }

    private fun reachable(from: Pair<String, Int>): Set<Pair<String, Int>> {
        val seen = linkedSetOf(from)
        val todo = ArrayDeque(listOf(from))
        while (todo.isNotEmpty()) next(todo.removeFirst()).forEach { if (seen.add(it)) todo += it }
        return seen
    }

    @Test
    fun `the doors follow the levers`() {
        assertEquals(emptyList(), open(""))
        assertEquals(listOf(8), open("AB"))
        assertEquals(listOf(5, 2, 4, 6, 9).sorted(), open("CDF"))
    }

    @Test
    fun `from the ladder every state can reach the oil can, and the oil room can always be left`() {
        val all = reachable("start" to 0)
        assertTrue(all.any { it.first == "oil" })
        all.forEach { state -> assertTrue(reachable(state).any { it.first == "oil" }, "stuck at $state") }
        all.filter { it.first == "oil" }.forEach { assertTrue(next(it).any { n -> n.first == "start" }, "shut in at $it") }
    }

    @Test
    fun `pulled levers and unlocked doors are kept in this player's varbits`() {
        ErnestManor.setLevers(player, mask("AB"))
        assertEquals(mask("AB"), ErnestManor.levers(player))
        ErnestManor.setLevers(player, 0)
        assertEquals(0, ErnestManor.levers(player))
    }

    @Test
    fun `handing in takes exactly the three parts from a full inventory, and nothing when one is missing`() {
        player.inventory.add(Items.RUBBER_TUBE, 1)
        player.inventory.add(Items.PRESSURE_GAUGE, 1)
        assertEquals(listOf(Items.OIL_CAN), ErnestTheChicken.missing(player))
        assertFalse(ErnestTheChicken.takeParts(player))
        assertTrue(player.inventory.contains(Items.RUBBER_TUBE))
        player.inventory.add(Items.OIL_CAN, 1)
        player.inventory.add(Items.SPADE, 25)
        assertEquals(0, player.inventory.freeSlotCount)
        assertTrue(ErnestTheChicken.takeParts(player))
        assertEquals(25, player.inventory.getItemCount(Items.SPADE))
        assertEquals(3, player.inventory.freeSlotCount)
        assertFalse(ErnestTheChicken.takeParts(player))
    }

    @Test
    fun `an old save at the third step of the short version continues at the parts`() {
        attributes[AttributeKey<Int>(persistenceKey = "sq_step_5")] = 3
        assertEquals(2, ErnestTheChicken.stage(player))
    }

    @Test
    fun `poisoning mixes one food with one poison, and only poisoned food makes the fountain safe`() {
        player.inventory.add(Items.FISH_FOOD, 1)
        ErnestManor.mixFood(player)
        assertTrue(player.inventory.contains(Items.FISH_FOOD))
        player.inventory.add(Items.POISON, 1)
        ErnestManor.mixFood(player)
        assertEquals(listOf(Items.POISONED_FISH_FOOD), player.inventory.rawItems.filterNotNull().map { it.id })
        ErnestManor.useOnFountain(player, Items.FISH_FOOD)
        assertNull(attributes[ErnestManor.FOUNTAIN_POISONED])
        ErnestManor.useOnFountain(player, Items.POISONED_FISH_FOOD)
        assertEquals(true, attributes[ErnestManor.FOUNTAIN_POISONED])
        assertEquals(28, player.inventory.freeSlotCount)
    }

    @Test
    fun `every puzzle door loses the one invisible wall that shut off its south or west side`() {
        val doorTiles = listOf(3105 to 9765, 3100 to 9765, 3105 to 9760, 3100 to 9760, 3100 to 9755, 3102 to 9763, 3097 to 9763, 3108 to 9758, 3102 to 9758)
        assertEquals(doorTiles.mapIndexed { i, (x, z) -> if (i < 5) x - 1 to z else x to z - 1 }, ErnestManor.DOOR_BLOCKERS.map { it.x to it.z })
    }

    @Test
    fun `from every floor tile beside a puzzle door the player first goes to the front of it on his own side`() {
        val eastWest = Tile(3105, 9760, 0)
        assertEquals(listOf(3106, 3106, 3106, 3104), listOf(eastWest.transform(0, 1), eastWest.transform(0, -1), eastWest.transform(1, 0), eastWest.transform(-1, 0)).map { ErnestManor.doorFront(2, it, eastWest).x })
        val northSouth = Tile(3102, 9758, 0)
        assertEquals(listOf(9759, 9759, 9759, 9757), listOf(northSouth.transform(1, 0), northSouth.transform(-1, 0), northSouth.transform(0, 1), northSouth.transform(0, -1)).map { ErnestManor.doorFront(8, it, northSouth).z })
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
