package gg.rsmod.game.model

/**
 * Widgets shared by the interface 662 migration (FollowerDetailsLayoutTool) and the server's live updates.
 *
 * FOLLOWER-DETAILS-TAB/08 (layout v3, owner design v4 11-12 'akkkoord zet t design vast'): the OLD 662 of 10-12 on top (SPECIAL MOVE
 * bar, the box with the head, special corner top left, attack corner top right, name bar) + the four corner buttons (Call bottom
 * left, Take BoB bottom right) + the 'looo' part below (HP, red bar, Combat lvl, blue bar, time, Dismiss/Renew stone buttons).
 * A follower that cannot use a button gets that button's DARK layer (black, 60 %) instead of losing the button.
 */
object FollowerDetailsWidgets {
    /** The familiar column 72 holds every v3 part, for pets too (script 751 never hides it, only shows it for familiars). */
    const val FAMILIAR_LAYER = 72

    const val METRICS = 88
    const val HP = 76
    const val HP_FILL = 77
    const val HP_WIDTH = 144
    const val COMBAT_LEVEL = 78

    /** Unused since v3 (the special-move points are the blue bar); kept hidden so old code writing it stays harmless. */
    const val SPECIAL_POINTS = 79
    const val TIME = 43

    /** Blue bar under Combat lvl (FOLLOWER-DETAILS-TAB/01): fill inside clip layer 85, moved like [HP_FILL]. */
    const val SPECIAL_FILL = 86
    const val SPECIAL_WIDTH = 144

    /** v3: the bottom-left (Call) and bottom-right (Take BoB) corner art layers (were the plain icons 50 / 68). */
    const val CALL_CORNER = 50
    const val BOB_CORNER = 68

    /** The dark layers (FOLLOWER-DETAILS-TAB design E): shown when the follower cannot use that button. */
    const val DARK_SPECIAL = 103
    const val DARK_ATTACK = 104
    const val DARK_CALL = 94
    const val DARK_BOB = 100
    const val DARK_DISMISS = 101
    const val DARK_RENEW = 102

    /** The highest component id of layout v3: its presence in the cache is the v3 gate. */
    const val LAST = 104

    /**
     * Layout v4 (FOLLOWER-DETAILS-TAB-2612, owner 26-12: 'dit is origineel zo wil ik t precies met alleen die 2 balkjes'): the
     * original 667 tab plus two UPRIGHT bars between the stone buttons and the hourglass. [HP_FILL] and [SPECIAL_FILL] (here: the
     * combat level) sit in 4 x [BAR_HEIGHT] clip layers and move down as they empty. The dark layers are gone.
     */
    const val V4 = 105
    const val BAR_HEIGHT = 52
    const val COMBAT_FILL = SPECIAL_FILL
}
