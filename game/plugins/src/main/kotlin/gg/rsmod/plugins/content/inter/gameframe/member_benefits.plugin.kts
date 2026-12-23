package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.tools.importer.MemberBenefitsInterfaceTool as Ui

/* MEMBER-BENEFITS-2312: the '78 Member Benefits' window; the logic is in MemberBenefits. */
repeat(Ui.REWARDS) { row -> on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.row(row)) { MemberBenefits.view(player, row) } }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.DETAIL_CLOSE) { MemberBenefits.back(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.UPGRADE) { MemberBenefits.upgrade(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.CLOSE) { MemberBenefits.close(player) }
