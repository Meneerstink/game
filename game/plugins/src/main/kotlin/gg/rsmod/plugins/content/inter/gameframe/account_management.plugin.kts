package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.mechanics.store.StoreUi
import gg.rsmod.plugins.content.mechanics.vote.VoteLinks
import gg.rsmod.game.tools.importer.AccountLogoutInterfaces as Ui

/* TAB-SUMMONING-CLANCHAT (owner 2026-12-10): the Account Management tab; the logic is in AccountManagement. */
gg.rsmod.plugins.api.ext.PaneMountHooks.register(Ui.ACCOUNT) { p -> AccountManagement.afterMount(p) }

Ui.SUBTABS.forEachIndexed { page, tab -> on_button(interfaceId = Ui.ACCOUNT, component = tab) { AccountManagement.select(player, page) } }

on_button(interfaceId = Ui.ACCOUNT, component = Ui.OPEN_STORE) { StoreUi.open(player, StoreCatalogue.Shop.DONATOR) }
// MEMBER-BENEFITS-2312: OSRS shows 'View Benefits' here instead of the Bond Pouch for an account without membership.
on_button(interfaceId = Ui.ACCOUNT, component = Ui.BOND_POUCH) { MemberBenefits.open(player) }
// INTRO-NIEUW/26 (owner 11-12 klik): 'Character customization' replaces 'View Inbox' and opens the Character Creator.
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VIEW_INBOX) {
    gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreator.openLater(player)
}
on_button(interfaceId = Ui.ACCOUNT, component = Ui.NAME_CHANGER) { AccountManagement.comingSoon(player, "Name Changer") }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VOTE_NOW) { AccountManagement.comingSoon(player, "Polls") }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VIEW_POLL) { AccountManagement.comingSoon(player, "Polls") }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VIEW_HISTORY) { AccountManagement.comingSoon(player, "Poll history") }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VIEW_NEWSPOST) { AccountManagement.link(player, "Latest news", AccountManagement.COMMUNITY) }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.VIEW_ARCHIVE) { AccountManagement.link(player, "News archive", AccountManagement.COMMUNITY) }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.link(0)) { AccountManagement.link(player, "Website", AccountManagement.WEBSITE) }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.link(1)) { AccountManagement.link(player, "Discord", AccountManagement.DISCORD) }
on_button(interfaceId = Ui.ACCOUNT, component = Ui.link(2)) { VoteLinks.show(player) }
