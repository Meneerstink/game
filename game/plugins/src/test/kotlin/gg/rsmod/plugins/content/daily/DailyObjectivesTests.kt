package gg.rsmod.plugins.content.daily

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.LOYALTY_POINTS
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.wilderness.WildernessHotspot
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** TESTPLAN-3012 part 134: the three daily objectives count the right kills, pay once and start again after the daily reset. */
class DailyObjectivesTests {
    private val hotspot = WildernessHotspot.current

    @BeforeTest
    fun hotspotElsewhere() {
        WildernessHotspot.current = WildernessHotspot.Zone(1, 10, "nowhere")
    }

    @AfterTest
    fun restore() {
        WildernessHotspot.current = hotspot
    }

    @Test
    fun `fifteen monsters anywhere pay 150 once, and again only after the reset`() {
        val player = player()
        repeat(14) { DailyObjectives.onKill(player, npc(LUMBRIDGE)) }
        assertEquals("- Defeat 15 monsters: 14/15", line(player, 0))
        assertEquals(0, loyalty(player))
        DailyObjectives.onKill(player, npc(LUMBRIDGE))
        assertEquals("- [DONE] Defeat 15 monsters (+150 loyalty)", line(player, 0))
        assertEquals(150, loyalty(player))
        repeat(40) { DailyObjectives.onKill(player, npc(LUMBRIDGE)) }
        assertEquals(150, loyalty(player), "one time a day")
        assertEquals("- Defeat 5 monsters in the Wilderness: 0/5", line(player, 1), "Lumbridge is no Wilderness")

        DailyObjectives.reset(player)
        assertEquals("- Defeat 15 monsters: 0/15", line(player, 0))
        repeat(15) { DailyObjectives.onKill(player, npc(LUMBRIDGE)) }
        assertEquals(300, loyalty(player), "the next day pays again")
    }

    @Test
    fun `five Wilderness monsters pay 300 and count for the first objective too`() {
        val player = player()
        repeat(5) { DailyObjectives.onKill(player, npc(WILDERNESS)) }
        assertEquals("- [DONE] Defeat 5 monsters in the Wilderness (+300 loyalty)", line(player, 1))
        assertEquals("- Defeat 15 monsters: 5/15", line(player, 0))
        assertEquals(300, loyalty(player))
    }

    private fun line(player: Player, id: Int) = DailyObjectives.progressLine(player, DailyObjectives.OBJECTIVES[id])

    private fun loyalty(player: Player) = player.attr[LOYALTY_POINTS] ?: 0

    private fun npc(at: Tile) = mockk<Npc>(relaxed = true).also { every { it.tile } returns at }

    private fun player(): Player {
        val world = mockk<World>(relaxed = true)
        every { world.gameContext.home } returns Tile(3158, 3497)
        val p = mockk<Player>(relaxed = true)
        every { p.world } returns world
        every { p.attr } returns AttributeMap()
        every { p.addLoyalty(any()) } answers {
            val now = (p.attr[LOYALTY_POINTS] ?: 0) + firstArg<Int>()
            p.attr[LOYALTY_POINTS] = now
            now
        }
        return p
    }

    private companion object {
        val LUMBRIDGE = Tile(3222, 3218)
        val WILDERNESS = Tile(3100, 3745)
    }
}
