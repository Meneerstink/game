package gg.rsmod.plugins.content.inter.friends

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.FriendsChatTabOsrsTool as Ui
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setComponentText

/**
 * CLAN-OF-FC-WEG: the server-written texts of the OSRS-style Friends Chat tab 1109 ([Ui], mock v5 'akkoord' 10-12): the Join button
 * says Leave while the player is in a channel, and line 2 of the status shows the player's LootShare state (empty outside a channel).
 * The list, the 'Talking in' / 'Owner' lines and the button's own menu text ('Join chat' / 'Leave chat') stay clientscript 1593.
 */
object FriendsChatTab {
    const val JOIN_LABEL = Ui.JOIN + Ui.LABEL

    /** OSRS Leave button: red text (Wiki File:Clan_Chat_Leave_Chat.png, ff0000); the label component's own colour is the Join green. */
    const val LEAVE = "<col=ff0000>Leave"


    fun lootShareText(inChannel: Boolean, loading: Boolean, active: Boolean): String =
        when {
            !inChannel -> ""
            loading -> "<col=ffff00>LootShare: ${if (active) "Stopping" else "Starting"}"
            active -> "<col=00ff00>LootShare: On"
            else -> "LootShare: Off"
        }

    /**
     * 1109 was opened again (after the CoX party tab, or a window-mode switch): the client starts it as 'not in a channel', so the
     * channel itself is sent again before the server-written texts (CLAN-OF-FC-WEG/10, testclient 10-12).
     */
    fun reopened(player: Player) {
        if (!player.isOnline) return
        player.world.friendsChat.resendChannelState(player)
        show(player)
    }

    fun show(player: Player) {
        if (!player.isOnline) return
        val inChannel = player.world.friendsChat.channelOf(player) != null
        player.setComponentText(Ui.INTERFACE_ID, JOIN_LABEL, if (inChannel) LEAVE else "Join")
        player.setComponentText(
            Ui.INTERFACE_ID,
            Ui.LOOT_TEXT,
            lootShareText(inChannel, player.getVarbit(LootShare.LOADING_VARBIT) == 1, LootShare.isActive(player)),
        )
    }
}
