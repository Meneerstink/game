package gg.rsmod.plugins.content.areas.guilds

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuildDoorsTests {
    private fun check(
        guild: GuildDoors,
        door: Tile,
        outside: List<Tile>,
        inside: List<Tile>,
    ) {
        assertTrue(door in guild.doors, "$guild $door")
        outside.forEach {
            assertTrue(guild.refuses(it, door, guild.level - 1), "$guild must refuse from $it")
            assertFalse(guild.refuses(it, door, guild.level), "$guild must let in from $it")
        }
        inside.forEach { assertFalse(guild.refuses(it, door, 1), "$guild must let out from $it") }
    }

    @Test
    fun `only the way in asks for the level, from every tile next to the door`() {
        check(GuildDoors.RANGING, Tile(2658, 3438), listOf(Tile(2657, 3438), Tile(2658, 3439), Tile(2657, 3439)), listOf(Tile(2659, 3438), Tile(2658, 3437), Tile(2659, 3437)))
        check(GuildDoors.FARMING, Tile(1248, 3723), listOf(Tile(1248, 3722), Tile(1249, 3722)), listOf(Tile(1248, 3723), Tile(1249, 3724)))
        check(GuildDoors.FARMING, Tile(1249, 3723), listOf(Tile(1248, 3722), Tile(1249, 3722)), listOf(Tile(1248, 3723), Tile(1249, 3723)))
        check(GuildDoors.WOODCUTTING, Tile(1562, 3487), listOf(Tile(1562, 3487), Tile(1562, 3488), Tile(1561, 3487)), listOf(Tile(1563, 3487), Tile(1563, 3488)))
        check(GuildDoors.WOODCUTTING, Tile(1657, 3504), listOf(Tile(1658, 3504), Tile(1658, 3505)), listOf(Tile(1657, 3504), Tile(1656, 3505)))
    }

    @Test
    fun `the Warriors' Guild asks 130 together or 99 in one`() {
        assertTrue(GuildDoors.warriors(70, 60))
        assertTrue(GuildDoors.warriors(99, 1))
        assertTrue(GuildDoors.warriors(1, 99))
        assertFalse(GuildDoors.warriors(70, 59))
        assertEquals("You need a Ranged level of 40 to enter the Ranging Guild.", GuildDoors.RANGING.refusal)
    }
}
