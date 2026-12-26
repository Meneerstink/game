package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.game.tools.importer.AccountLogoutInterfaces as Ui
import gg.rsmod.game.tools.importer.ClanAccountPolishTool as Polish

/**
 * TAB-SUMMONING-CLANCHAT (owner 2026-12-10, design ONTWERP_v4 'akkoord'): the Account Management tab = OSRS interface 109
 * (cache [Ui.ACCOUNT]) with our own actions - the owner's choice "OSRS-look, eigen functies":
 *  - Account: Open Store = the 78 Store; Bond Pouch / View Inbox / Name Changer = "Coming soon".
 *  - Community: View Poll / View History = "Coming soon"; View Newspost / View Archive = the website's community page.
 *  - Useful Links: Website, Discord and Vote (the same toplist links as ::vote).
 * The 667 client opens no web pages for the server, so a link is a chat line.
 * The chosen sub-tab is light with an outline, the other two dark (OSRS script 2497); the choice lives only while the tab is mounted.
 */
object AccountManagement {
    private const val OP1 = 0x2
    const val WEBSITE = "https://78legacy.com"
    const val COMMUNITY = "https://78legacy.com/community"
    const val STORE = "https://78legacy.com/store"
    const val DISCORD = "https://discord.gg/geKjvmycCv"
    private val PAGE = AttributeKey<Int>()

    fun afterMount(player: Player) {
        Ui.CLICKABLE.forEach { player.setInterfaceEvents(Ui.ACCOUNT, it, -1..-1, OP1) }
        player.setComponentText(Ui.ACCOUNT, Ui.NAME_TEXT, "Name: ${player.username}")
        select(player, player.attr[PAGE] ?: 0)
    }

    fun refreshMembership(player: Player) {
        if (!player.interfaces.isVisible(Ui.ACCOUNT)) return
        val rights = CharacterCreatorRules.rights(player)
        val membership = when {
            rights.legendary -> "Legendary"
            rights.member -> "78 Member"
            else -> "None"
        }
        player.setComponentText(Ui.ACCOUNT, Ui.MEMBERSHIP_TEXT, "Membership: $membership")
    }

    /** Shows sub-tab [page] (0 Account, 1 Community, 2 Useful Links) and its page. */
    fun select(
        player: Player,
        page: Int,
    ) {
        player.attr[PAGE] = page
        if (page == 0) refreshMembership(player)
        Ui.SUBTABS.indices.forEach { i ->
            val chosen = i == page
            // OSRS [proc,script2597] / [proc,script2598] (side_transparency 0): every tab has an outline - tabs_tall,8/9 on the
            // chosen one, tabs_tall,10/11 on the others - and only the others get the dark backing (TAB-SUMMONING-CLANCHAT/25).
            Ui.TAB_FILLS[i].forEach { player.setComponentHidden(Ui.ACCOUNT, it, chosen) }
            Ui.TAB_OUTLINES[i].forEachIndexed { k, comp ->
                val left = if (chosen) Polish.CHOSEN_LEFT else Polish.OTHER_LEFT
                val middle = if (chosen) Polish.CHOSEN_MIDDLE else Polish.OTHER_MIDDLE
                player.setComponentSprite(Ui.ACCOUNT, comp, if (k == 1) middle else left)
                player.setComponentHidden(Ui.ACCOUNT, comp, false)
            }
            player.setComponentHidden(Ui.ACCOUNT, Ui.PAGES[i], !chosen)
        }
    }

    fun comingSoon(
        player: Player,
        what: String,
    ) {
        player.message("$what: coming soon.")
    }

    fun link(
        player: Player,
        label: String,
        url: String,
    ) {
        player.message("<col=ff981f>$label:</col> $url")
    }
}
