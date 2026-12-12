package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.AccountLogoutInterfaces as Ui
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test

class AccountManagementTests {
    @Test
    fun `account shows current membership on mount and after status changes`() {
        val player = mockk<Player>(relaxed = true)
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        every { player.interfaces.isVisible(Ui.ACCOUNT) } returns true

        AccountManagement.afterMount(player)
        verify { player.write(IfSetTextMessage(Ui.ACCOUNT, Ui.MEMBERSHIP_TEXT, "Membership: None")) }

        attributes[CharacterCreatorRules.MEMBER78] = true
        AccountManagement.select(player, 0)
        verify { player.write(IfSetTextMessage(Ui.ACCOUNT, Ui.MEMBERSHIP_TEXT, "Membership: 78 Member")) }

        attributes[CharacterCreatorRules.LEGENDARY78] = true
        AccountManagement.refreshMembership(player)
        verify { player.write(IfSetTextMessage(Ui.ACCOUNT, Ui.MEMBERSHIP_TEXT, "Membership: Legendary")) }
    }
}
