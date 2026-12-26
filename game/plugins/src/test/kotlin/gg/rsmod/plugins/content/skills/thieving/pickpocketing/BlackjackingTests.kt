package gg.rsmod.plugins.content.skills.thieving.pickpocketing

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** AUDIT-2612: the knock-out in Pollnivneach (hard Desert diary), figures of the OSRS Wiki "Blackjack". */
class BlackjackingTests {
    private fun player(weapon: Int?, thieving: Int) =
        mockk<Player>(relaxed = true).also { p ->
            val worn = ItemContainer(mockk<DefinitionSet>(relaxed = true), EQUIPMENT_KEY)
            if (weapon != null) worn[EquipmentType.WEAPON.id] = Item(weapon)
            every { p.equipment } returns worn
            every { p.skills.getCurrentLevel(Skills.THIEVING) } returns thieving
        }

    @Test
    fun `the knock-out succeeds 31 percent at level 1 and 94 percent at level 99, in a line`() {
        assertEquals(0.31, Blackjacking.chance(1), 1e-9)
        assertEquals(0.94, Blackjacking.chance(99), 1e-9)
        assertEquals(0.94, Blackjacking.chance(120), 1e-9)
        assertEquals(0.625, Blackjacking.chance(50), 1e-9)
    }

    @Test
    fun `it takes a blackjack in the hand and the level of the victim`() {
        assertNotNull(Blackjacking.refusal(player(null, 99), PickpocketTarget.MenaphiteThug))
        assertNotNull(Blackjacking.refusal(player(Items.ABYSSAL_WHIP, 99), PickpocketTarget.MenaphiteThug))
        assertNotNull(Blackjacking.refusal(player(Items.WILLOWBLACKJACK, 64), PickpocketTarget.MenaphiteThug))
        Blackjacking.WEAPONS.forEach { assertNull(Blackjacking.refusal(player(it, 65), PickpocketTarget.MenaphiteThug)) }
        assertNull(Blackjacking.refusal(player(Items.MAPLE_BLACKJACK, 45), PickpocketTarget.BeardedPollnivnianBandit))
    }
}
