package gg.rsmod.plugins.content.inter.friends

import gg.rsmod.game.message.impl.FriendListLoadedMessage
import gg.rsmod.game.message.impl.SetPrivateChatFilterMessage
import gg.rsmod.game.message.impl.SetPublicTradeChatFilterMessage
import gg.rsmod.game.tools.importer.BottomTabRowTool
import gg.rsmod.plugins.api.ext.getAddedFriend
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.setVarc
import gg.rsmod.util.Misc

/**
 * Initialize friend list and chat filter settings on login
 */
/** Friends List name/world divider x (clientscript 125 stores it, permanent varc; -1 = the divider's CURRENT x, not the cache's). */
val FRIENDS_DIVIDER_VARC = 1036

on_login {
    // Owner 2026-09-18 (picture "friendchat": one name, two rows "World 1" / "Offline", 2 / 200, Message did nothing): saves held a
    // blank "" friend - world.characterExists("") matched the saves directory itself - which the client listed as an extra
    // offline row, shifting the row -> friend mapping. Blank entries and case-insensitive duplicates are removed on login.
    val seen = HashSet<String>()
    player.friends.removeAll { name -> name.isBlank() || !seen.add(Misc.formatForDisplay(name).lowercase()) }
    // TAB-SUMMONING-CLANCHAT (10-12): script 125 keeps the name/world divider position in varc 1036 once the list was drawn, so a
    // client that saw the old list kept x 74 (in its varc file AND on the in-memory component) and cut 'DMM 345' to '...'. -1 did
    // not help (125 then reads the component's moved x, rb test 10-12 21:02); sending the new x (60) fixed it at once (21:03).
    player.setVarc(FRIENDS_DIVIDER_VARC, BottomTabRowTool.FRIENDS_DIVIDER.second.second)
    // TAB-SUMMONING-CLANCHAT/22: the Clan Chat member list divider (script 1593, varc 1505) moved left for 'W345 Deadman' - same
    // story as 1036: a client that saw the old list keeps x 74 unless the server sends the new x.
    player.setVarc(gg.rsmod.game.tools.importer.ClanAccountPolishTool.DIVIDER_VARC, gg.rsmod.game.tools.importer.ClanAccountPolishTool.DIVIDER_X)
    player.write(FriendListLoadedMessage())
    player.updateFriendList()
    player.write(
        SetPrivateChatFilterMessage(
            player.privateFilterSetting.settingId,
        ),
    )
    player.write(
        SetPublicTradeChatFilterMessage(
            player.publicFilterSetting.settingId,
            player.tradeFilterSetting.settingId,
        ),
    )
}

/**
 * When adding a friend, add them to the player's friend list array if they exist and are not already on
 * the list and then update the player's friendlist in the client.
 */
on_add_friend {
    val newFriend = Misc.formatForDisplay(player.getAddedFriend())
    // A blank name resolved to the saves directory itself in characterExists and was added as an empty friend.
    // N206 (2026-10-22): an online player counts too - a new account has no save file until his first save, and "unknown player"
    // blocked adding (and so messaging) him.
    val playerExists = newFriend.isNotBlank() && (world.getPlayerForName(newFriend) != null || world.characterExists(newFriend))

    if (!playerExists) {
        player.message("Unable to add friend - unknown player.")
        return@on_add_friend
    }

    SocialListPolicy.addRefusal(SocialListPolicy.ListType.FRIENDS, newFriend, player.friends)?.let {
        player.message(it)
        return@on_add_friend
    }
    player.friends.add(newFriend)
    player.updateFriendList()
    player.updateOthersFriendLists()
}

/**
 * When deleting a friend, remove them from the player's friend list array, if they exist on the list.
 */
on_delete_friend {
    val deletedFriend = Misc.formatForDisplay(player.getDeletedFriend())

    player.friends.remove(deletedFriend)
    player.updateFriendList()
    player.updateOthersFriendLists()
}

/**
 * Update friend lists of other players who have this player as a friend when this player logs in
 */
on_login {
    player.updateOthersFriendLists()
}

/**
 * Update friend lists of other players who have this player as a friend when this player logs out
 */
on_logout {
    // Still registered while on_logout runs: shown offline explicitly (Void FriendsList playerDespawn, online = false).
    player.updateOthersFriendLists(online = false)
}
