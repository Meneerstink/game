package gg.rsmod.plugins.content.inter.gameframe

/**
 * VarBits
 */
val GAME_FILTER_VARBIT = 6161

/**
 * Interface ids
 */
val RESIZABLE_GAME_FRAME = 746
val FIXED_GAME_FRAME = 548
val CHAT_OPTIONS_INTERFACE = 751

// RESET-TOTAL-XP-1812: "Reset XP Total" is op 8 of the XP counter orb (XpCounterOrb).
on_button(interfaceId = XpCounterOrb.FIXED_FRAME, component = XpCounterOrb.FIXED_COMPONENT) {
    XpCounterOrb.click(player, player.getInteractingOpcode())
}

on_button(interfaceId = XpCounterOrb.RESIZABLE_FRAME, component = XpCounterOrb.RESIZABLE_COMPONENT) {
    XpCounterOrb.click(player, player.getInteractingOpcode())
}

// 751:31 Game "All" / "Filter" (varbit 6161): chat_tabs.plugin.kts.
