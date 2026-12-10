package gg.rsmod.plugins.content.inter.friends

import gg.rsmod.game.model.social.FriendsChat
import gg.rsmod.game.model.social.FriendsChatRank

/*
 * Friends Chat Setup (owner 2026-09-24: "friendchat volledig werkend maken"). The Friends Chat tab (1109) "Open Settings" (33) opens
 * the rev-667 setup interface 1108: the channel prefix (22: Set prefix / Disable), who can enter (23), talk (24) and kick (25) and the
 * LootShare rank (26). The five TEXT components carry their menus in the cache; the server writes the current value into each. The
 * friend list inside it (layer 13, CS2 1895) sets ranks with ClientProt FRIEND_SETRANK, handled in the game module (FriendsChat).
 */
// INTERFACES-OSRS-GROOTTE/36 (besluit eigenaar 09-12: 'OSRS-venster + LootShare/CoinShare'): the OSRS chatchannel_setup 94, ported
// by OsrsInterfacePortTool 'osrsui' (OsrsUiWindowsPort 94: stone border, stone buttons, the 667 friend list in 94:28, two extra rows
// LootShare/CoinShare). Without that port in the cache (data/cfg/osrsui/interfaces.tsv) the old 667 1108 stays.
val W = gg.rsmod.game.tools.importer.OsrsUiWindowsPort
val OSRS = gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces.of(94)
val SETUP = OSRS ?: 1108
val TAB = 1109
val PREFIX = if (OSRS != null) 10 else 22
val ENTER = if (OSRS != null) 13 else 23
val TALK = if (OSRS != null) 16 else 24
val KICK = if (OSRS != null) 19 else 25
val LOOT = if (OSRS != null) W.FC_LOOT else 26
val COIN = if (OSRS != null) W.FC_COIN else 33
val CLOSE = if (OSRS != null) W.FC_CLOSE else 3

// CLAN-OF-FC-WEG/06: who may challenge for the channel in Clan Wars (only in the OSRS window; the old 1108 has no row for it).
val WAR = if (OSRS != null) W.FC_WAR else -1
val FRIEND_LIST = 28

/** IF_BUTTON1..9 opcodes (ClientProt) -> op index. */
val OP_INDEX = mapOf(61 to 1, 64 to 2, 4 to 3, 52 to 4, 81 to 5, 91 to 6, 18 to 7, 10 to 8, 20 to 9)

fun refresh(player: Player) {
    val s = world.friendsChat.settingsOf(player.username)
    player.setComponentText(SETUP, PREFIX, s?.prefix ?: "Chat disabled")
    player.setComponentText(SETUP, ENTER, FriendsChatRank.label(s?.enterRank ?: FriendsChatRank.GUEST))
    player.setComponentText(SETUP, TALK, FriendsChatRank.label(s?.talkRank ?: FriendsChatRank.GUEST))
    player.setComponentText(SETUP, KICK, FriendsChatRank.label(s?.kickRank ?: FriendsChatRank.OWNER))
    val loot = s?.lootShareRank ?: FriendsChatRank.GUEST
    val lootText = if (loot == FriendsChatRank.GUEST) "No-one" else FriendsChatRank.label(loot)
    if (OSRS != null) {
        player.setComponentText(SETUP, LOOT, "<col=ff981f>LootShare:</col> $lootText")
        player.setComponentText(SETUP, COIN, "<col=ff981f>CoinShare:</col> ${if (s?.coinShare == true) "On" else "Off"}")
        player.setComponentText(SETUP, WAR, "<col=ff981f>Clan Wars:</col> ${FriendsChatRank.label(s?.clanWarsRank ?: FriendsChatRank.OWNER)}")
    } else {
        player.setComponentText(SETUP, LOOT, lootText)
    }
    player.setVarbit(LootShare.COIN_SHARE_SETTING_VARBIT, if (s?.coinShare == true) 1 else 0)
}

on_button(interfaceId = TAB, component = 33) {
    player.openInterface(SETUP, InterfaceDestination.MAIN_SCREEN)
    if (OSRS != null) {
        // The port has no baked ops: right-click menus on the white texts, the close button and the two extra rows.
        player.setInterfaceEvents(SETUP, CLOSE, -1..-1, 0x2)
        player.setInterfaceEvents(SETUP, PREFIX, -1..-1, 0x6)
        player.setInterfaceEvents(SETUP, ENTER, -1..-1, 0x3fe)
        player.setInterfaceEvents(SETUP, TALK, -1..-1, 0x3fe)
        player.setInterfaceEvents(SETUP, KICK, -1..-1, 0x3f0)
        player.setInterfaceEvents(SETUP, LOOT, -1..-1, 0x1fe)
        player.setInterfaceEvents(SETUP, COIN, -1..-1, 0x2)
        player.setInterfaceEvents(SETUP, WAR, -1..-1, 0x1fe)
        // The friend rows are dynamic children of the list 94:28 (copied 1895: cc_setop 1..7 = Not in Friends Chat, Recruit..General);
        // their ops only show with events on those slots. The rank itself goes out as ClientProt FRIEND_SETRANK (no button here).
        player.setInterfaceEvents(SETUP, FRIEND_LIST, 0..799, 0xfe)
    }
    val p = player
    // The setup interface's onLoad scripts run when the IfOpenSub arrives; the values are written a cycle later.
    world.queue {
        wait(1)
        if (p.isOnline) refresh(p)
    }
}

on_button(interfaceId = SETUP, component = CLOSE) {
    player.closeInterface(SETUP)
}

on_button(interfaceId = SETUP, component = PREFIX) {
    when (OP_INDEX[player.getInteractingOpcode()]) {
        // Owner check 2026-09-30: a STANDARD task pauses while a menu is open (PawnQueueTaskSet.isPaused) - with 1108 open "Set
        // prefix" never asked for the name. WEAK tasks are not paused by an open menu.
        1 -> player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
            val typed = inputString("Enter chat prefix:")
            val prefix = FriendsChat.validPrefix(typed)
            if (prefix == null) {
                player.message("A channel name is 1 to 12 letters, numbers or spaces.")
                return@queue
            }
            world.friendsChat.setPrefix(player, prefix)
            refresh(player)
        }
        2 -> {
            world.friendsChat.setPrefix(player, null)
            refresh(player)
        }
    }
}

// Enter / talk: op1 Anyone (-1), op2 Any friends (0), op3..op8 Recruit+..General+ (1..6), op9 Only me (7).
on_button(interfaceId = SETUP, component = ENTER) {
    val op = OP_INDEX[player.getInteractingOpcode()] ?: return@on_button
    world.friendsChat.setEnterRank(player, op - 2)
    refresh(player)
}

on_button(interfaceId = SETUP, component = TALK) {
    val op = OP_INDEX[player.getInteractingOpcode()] ?: return@on_button
    world.friendsChat.setTalkRank(player, op - 2)
    refresh(player)
}

// Kick: only op4 Corporal+ (2) .. op9 Only me (7) exist in the cache menu.
on_button(interfaceId = SETUP, component = KICK) {
    val op = OP_INDEX[player.getInteractingOpcode()] ?: return@on_button
    if (op < 4) return@on_button
    world.friendsChat.setKickRank(player, op - 2)
    refresh(player)
}

// LootShare: op1 No-one (-1), op2 Any friends (0), op3..op8 Recruit+..General+.
on_button(interfaceId = SETUP, component = LOOT) {
    val op = OP_INDEX[player.getInteractingOpcode()] ?: return@on_button
    world.friendsChat.setLootShareRank(player, op - 2)
    refresh(player)
}

// Clan Wars (CLAN-OF-FC-WEG/06): op1 Any friends (0) .. op7 General+ (6), op8 Only me (7).
if (WAR >= 0) {
    on_button(interfaceId = SETUP, component = WAR) {
        val op = OP_INDEX[player.getInteractingOpcode()] ?: return@on_button
        if (op !in 1..8) return@on_button
        world.friendsChat.setClanWarsRank(player, op - 1)
        refresh(player)
    }
}

// CoinShare toggle (the owner's own setup screen); reaches the channel 30 seconds later (LootShare).
on_button(interfaceId = SETUP, component = COIN) {
    LootShare.toggleCoinShare(player)
    if (OSRS != null) refresh(player)
}

on_button(interfaceId = TAB, component = 19) {
    LootShare.toggle(player)
}

// The channel settings keep a snapshot of the owner's friends, so ranks and "Any friends" work while the owner is offline.
world.socialHooks.friendsChatLeft = { p -> LootShare.disable(p) }

// CLAN-OF-FC-WEG: Join / Leave on the tab's stone button, LootShare state on the status line (FriendsChatTab).
world.socialHooks.friendsChatJoined = { p -> FriendsChatTab.show(p) }

on_login {
    // LootShare never survives a logout; it is switched on again from the tab (2 minutes).
    LootShare.disable(player, quiet = true)
    LootShare.decayPoints(player)
    world.friendsChat.syncFriends(player)
    world.friendsChat.rejoinOnLogin(player)
    FriendsChatTab.show(player)
}

on_add_friend {
    world.friendsChat.syncFriends(player)
}

on_delete_friend {
    world.friendsChat.syncFriends(player)
}
