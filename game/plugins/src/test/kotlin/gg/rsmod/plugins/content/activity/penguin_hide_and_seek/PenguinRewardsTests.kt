package gg.rsmod.plugins.content.activity.penguin_hide_and_seek

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Audit 30-12: Penguin Points could be earned but nobody took them. */
class PenguinRewardsTests {
    private val bag = mockk<ItemContainer>(relaxed = true)
    private val attributes = AttributeMap().also { it[PenguinPoints] = 3 }
    private val player = mockk<Player>(relaxed = true).also {
        every { it.attr } returns attributes
        every { it.inventory } returns bag
    }

    private fun room(added: Int) = every { bag.add(any<Int>(), any(), any(), any(), any(), any()) } returns ItemTransaction(19_500, added, emptyList())

    @Test fun `the points stay when there is no room for the coins`() {
        room(0)
        assertEquals(0, PenguinRewards.coins(player, 3))
        assertEquals(3, attributes[PenguinPoints])
    }

    @Test fun `coins cost all the points and are paid once`() {
        room(19_500)
        assertEquals(19_500, PenguinRewards.coins(player, 3))
        assertEquals(0, PenguinRewards.coins(player, 3))
        assertEquals(0, attributes[PenguinPoints])
    }

    @Test fun `every place has a hint and a found penguin is not hinted again`() {
        assertTrue((PenguinEasySpots + PenguinHardSpots).all { !it.hint.isNullOrBlank() })
        val spots = PenguinEasySpots.take(2)
        assertEquals(spots[1].hint, PenguinRewards.hint(0b01, spots))
        assertNull(PenguinRewards.hint(0b11, spots))
    }
}
