package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.message.impl.IfSetHideMessage
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.MemberBenefitsInterfaceTool as Ui
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MemberBenefitsTests {
    private val parts = Ui.components(LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4), Ui.spriteMap())

    @Test
    fun `the window is a closed tree and every button has its op`() {
        assertEquals((0 until Ui.COMPONENT_COUNT).toList(), parts.map { it.id })
        parts.drop(1).forEach { assertTrue(it.parent < it.id && parts[it.parent].type == 0, "component ${it.id} hangs in ${it.parent}") }
        parts.forEach { OsrsInterfacePortTool.encode(it, Ui.INTERFACE_ID) }
        repeat(Ui.REWARDS) { assertEquals(listOf("View"), parts[Ui.row(it)].ops) }
        assertEquals(listOf("Close"), parts[Ui.CLOSE].ops)
        assertEquals(listOf("Close"), parts[Ui.DETAIL_CLOSE].ops)
        assertEquals(listOf("Upgrade Now"), parts[Ui.UPGRADE].ops)
        assertTrue(parts[Ui.DETAIL].hidden && !parts[Ui.LIST].hidden)
        // The hover script only shows and hides layers of this window.
        parts.flatMap { listOf(it.mouseOver, it.mouseLeave) }.filter { it.isNotEmpty() }.forEach { hook ->
            hook.drop(1).forEach { assertTrue(it shr 16 == Ui.INTERFACE_ID && (it and 0xffff) in parts.indices) }
        }
    }

    @Test
    fun `a row opens its own page and the minus goes back`() {
        val player = mockk<Player>(relaxed = true)
        MemberBenefits.view(player, 3)
        verify { player.write(IfSetTextMessage(Ui.INTERFACE_ID, Ui.DETAIL_TITLE, MemberBenefits.REWARDS[3].title)) }
        verify { player.write(IfSetHideMessage(Ui.INTERFACE_ID shl 16 or Ui.LIST, true)) }
        verify { player.write(IfSetHideMessage(Ui.INTERFACE_ID shl 16 or Ui.DETAIL, false)) }
        MemberBenefits.back(player)
        verify { player.write(IfSetHideMessage(Ui.INTERFACE_ID shl 16 or Ui.LIST, false)) }
    }
}
