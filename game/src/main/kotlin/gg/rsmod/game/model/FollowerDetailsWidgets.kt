package gg.rsmod.game.model

/** Widgets shared by the interface 662 migration and the server's live updates. */
object FollowerDetailsWidgets {
    const val HP = 76
    const val HP_FILL = 77
    const val HP_WIDTH = 144
    const val COMBAT_LEVEL = 78
    const val SPECIAL_POINTS = 79
    const val SCROLL_ICON = 87
    const val METRICS = 88
    const val TIME = 43
    /** Blue bar under Combat lvl (FOLLOWER-DETAILS-TAB/01): fill inside clip layer 85, moved like [HP_FILL]. */
    const val SPECIAL_FILL = 9
    const val SPECIAL_WIDTH = 144
    /** Root frames behind Dismiss (5, 6) and Renew (7, 8). */
    val DISMISS_FRAME = listOf(5, 6)
    val RENEW_FRAME = listOf(7, 8)
    /** "You don't have a follower." (FOLLOWER-DETAILS-TAB/03). */
    const val NO_FOLLOWER = 10
}
