package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.areas.kourend.StoneChest
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.skills.slayer.BrimstoneChest
import gg.rsmod.plugins.content.skills.slayer.LarransChests
import io.mockk.every
import io.mockk.mockk
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** LIJST-2412-RESTEN: the Brimstone, Larran's and stone chests in the drop viewer carry the chances of the tables they roll. */
class UnlockChestsTests {
    private fun player(fishing: Int): Player {
        val world = mockk<World>(relaxed = true)
        val definitions = mockk<DefinitionSet>(relaxed = true)
        every { world.definitions } returns definitions
        every { definitions.getNullable(any<Class<ItemDef>>(), any()) } returns null
        val skills = mockk<SkillSet>(relaxed = true)
        every { skills.getMaxLevel(Skills.FISHING) } returns fishing
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.skills } returns skills
        return player
    }

    @Test
    fun `the fish chances are those of the roll`() {
        for (level in listOf(1, 50, 99)) {
            val chances = UnlockChests.fishChances(level)
            assertEquals(1.0, chances.values.sum(), 1e-9)
            val random = Random(7)
            val n = 200_000
            val rolled = (1..n).groupingBy { LarransChests.fish(level, { random.nextDouble() }, { random.nextInt(8) }) }.eachCount()
            for (fish in LarransChests.Fish.values().toList() + null) assertEquals(chances[fish] ?: 0.0, (rolled[fish] ?: 0) / n.toDouble(), 0.006, "$fish at $level")
        }
    }

    @Test
    fun `the Brimstone chest shows every row and unique`() {
        val lines = UnlockChests.BRIMSTONE.lines(player(99))
        assertEquals(5.0 / 1000, lines.single { it.item == BrimstoneChest.BROKEN_HASTA }.normal, 1e-12)
        BrimstoneChest.DUSK.forEach { piece -> assertEquals(1.0 / 1000, lines.single { it.item == piece }.normal, 1e-12) }
        val missing = BrimstoneChest.TABLE.filter { it.item == -1 }.sumOf { it.weight } / BrimstoneChest.TABLE.sumOf { it.weight }.toDouble()
        assertEquals(1 - missing * 0.99, lines.sumOf { it.normal }, 1e-9)
    }

    @Test
    fun `only the big chest of Larran holds the Dagon'hai robes`() {
        val big = UnlockChests.BIG.lines(player(99))
        val small = UnlockChests.SMALL.lines(player(99))
        LarransChests.DAGONHAI.forEach { piece ->
            assertEquals(1.0 / 256, big.single { it.item == piece }.normal, 1e-12)
            assertEquals(1.0 / 128, big.single { it.item == piece }.your, 1e-12)
            assertTrue(small.none { it.item == piece })
        }
    }

    @Test
    fun `the stone chest reads its own table and every chest has its own key`() {
        DropTableFactory.register(StoneChest.table, StoneChest.CHEST, type = DropTableType.CHEST)
        assertTrue(UnlockChests.STONE.lines(player(1)).isNotEmpty())
        assertEquals(UnlockChests.ALL.size, UnlockChests.ALL.map { it.key }.toSet().size)
        UnlockChests.ALL.forEach { assertNotNull(UnlockChests.byKey(it.key)) }
    }
}
