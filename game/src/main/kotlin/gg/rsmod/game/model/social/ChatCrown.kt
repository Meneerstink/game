package gg.rsmod.game.model.social

import gg.rsmod.game.model.entity.Player

/**
 * The crown in front of a player's name on every kind of chat line. 1 = player moderator (silver) and 2 = staff (gold), as in 2011.
 * TIERS-2612 (owner 2026-12-26: "ik wil originele mod kroontje maar andere kleur"): [MEMBER] = 78 Member (white), [LEGENDARY] = 78 Legendary
 * (the ice blue of the 78 Tokens); the client (RspsCrowns) draws those two. Staff keep the staff crown.
 */
object ChatCrown {
    const val NONE = 0
    const val MODERATOR = 1
    const val STAFF = 2
    const val MEMBER = 4
    const val LEGENDARY = 5

    fun of(player: Player): Int =
        if (player.privilege.id > 0) player.privilege.id.coerceAtMost(STAFF) else player.world.socialHooks.memberCrown?.invoke(player) ?: NONE

    /** The same crown inside a text line (global chat). */
    fun tag(player: Player): String =
        when (of(player)) {
            MODERATOR -> "<img=0>"
            STAFF -> "<img=1>"
            MEMBER -> "<img=5>"
            LEGENDARY -> "<img=6>"
            else -> ""
        }
}
