package gg.rsmod.game.model.social

import gg.rsmod.game.model.entity.Player

/**
 * Entry points the net layer calls for the clan system, which lives in the plugins module (content/mechanics/clan). Null until the
 * clan plugin installs them.
 */
class SocialHooks {
    /** The [ChatCrown] of a player without a staff rank: 78 Member, 78 Legendary or none (content/mechanics/membership). */
    var memberCrown: ((Player) -> Int)? = null

    /** A "//" chat line; true when it was handled (the sender is in a clan channel or was told why not). */
    var clanTalk: ((Player, String) -> Boolean)? = null

    /** A "///" chat line into the clan channel the player listens to as a guest. */
    var clanGuestTalk: ((Player, String) -> Boolean)? = null

    /** A quick-chat phrase into the clan channel (payload exactly as the client sent it). */
    var clanQuickChat: ((Player, ByteArray) -> Boolean)? = null

    /** A quick-chat phrase into the clan channel the player listens to as a guest (quick-chat channel 3). */
    var clanGuestQuickChat: ((Player, ByteArray) -> Boolean)? = null

    /** A player left their friends chat channel (leave, kick, channel disabled; not logout): LootShare switches off. */
    var friendsChatLeft: ((Player) -> Unit)? = null

    /** A player is now in a friends chat channel (join, rejoin at login): the tab's Join button says Leave (CLAN-OF-FC-WEG). */
    var friendsChatJoined: ((Player) -> Unit)? = null

    /** OPPLAYER9: a clan-invite chat line from (player, inviter) was clicked. */
    var clanInviteClicked: ((Player, Player) -> Unit)? = null

    /** RESUME_P_HSLDIALOG: the colour the player accepted in the HSL picker (1106). */
    var hslColourChosen: ((Player, Int) -> Unit)? = null

    /** ClientProt CLANCHANNEL_KICKUSER. */
    var clanKick: ((Player, Boolean, String) -> Unit)? = null

    /** (observer, other): whether other is in observer's clan - the player-update CLANMATE block (minimap clan dot). */
    var isClanmate: ((Player, Player) -> Boolean)? = null

    /**
     * RUNELITE-PLUGINS-12/54: a public chat line may be shown as a RuneLite chat-command answer (e.g. "!task" -> "Slayer Task: ...").
     * Returns the text to show instead (sent as is, not re-capitalised), or null to keep the line.
     */
    var publicChatRewrite: ((Player, String) -> String?)? = null

    /** ClientProt AFFINEDCLANSETTINGS_ADDBANNED_FROMCHANNEL: permanently ban a guest (by display name) of the own clan channel. */
    var clanBanFromChannel: ((Player, String) -> Unit)? = null
}
