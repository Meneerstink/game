package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.model.entity.Player
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

class RuneAmountTests {
    @Test
    fun `rune yield is fixed below and at the double rune threshold`() {
        val player = mockk<Player>()

        repeat(100) {
            assertEquals(10, Rune.NATURE.getAmount(level = 44, player = player, essUsed = 10))
            assertEquals(20, Rune.NATURE.getAmount(level = 91, player = player, essUsed = 10))
            assertEquals(10, Rune.AIR.getAmount(level = 10, player = player, essUsed = 10))
            assertEquals(20, Rune.AIR.getAmount(level = 11, player = player, essUsed = 10))
        }
    }
}
