package gg.rsmod.game.message.handler

import gg.rsmod.game.tools.importer.AccountLogoutInterfaces

/**
 * PRAYER-IN-GUI-1812 (owner 18-12: "in a GUI you can turn on a prayer without the GUI closing"): the side-panel clicks that close
 * the open window first, as OSRS does. Taken from rsmod2 (OSRS-faithful), which calls ifClose before handling each of these:
 * PrayerTabScript.selectPrayer, QuickPrayerScript (orb), RunModeScript (orb), CombatTabScript.selectStance/selectAutoRetaliate,
 * LogoutTabScript.requestLogout, EmotesScript.selectEmote, HeldOpScript.opHeld/dragHeld (inventory) and WornOpScript.opWorn
 * (equipment slots). Walking already closed the window (ClickMapHandler); these clicks now do the same.
 * Not here, as in OSRS: examine, opening a tab, the special attack bar, quick-prayer setup and buttons that open their own window.
 */
object ModalCloseClicks {
    const val PRAYER_TAB = 271
    const val PRAYER_SELECT = 8
    const val QUICK_PRAYER_ORB = 749
    const val RUN_ORB = 750
    const val ATTACK_TAB = 884
    val ATTACK_STYLE_AND_RETALIATE = 11..15
    const val LOGOUT_TAB = 182
    val LOGOUT_BUTTONS = setOf(6, 13)
    const val EMOTES_TAB = 464
    const val INVENTORY = 679
    const val EQUIPMENT = 387

    /** The worn-item slots of the equipment tab (equipment.plugin.kts bind_unequip children + the Dizana quiver slot 48). */
    val WORN_SLOTS = setOf(8, 11, 14, 17, 20, 23, 26, 29, 32, 35, 38, 48)

    /** The 667 inventory ops: options 1-5 (IfButton1Handler FIRST..FIFTH_OPTION = 61, 64, 4, 18, 10); examine (25) does not close. */
    private val HELD_OPS = setOf(61, 64, 4, 18, 10)

    fun closes(
        interfaceId: Int,
        component: Int,
        opcode: Int,
    ): Boolean =
        when (interfaceId) {
            PRAYER_TAB -> component == PRAYER_SELECT
            QUICK_PRAYER_ORB, RUN_ORB -> component == 1
            ATTACK_TAB -> component in ATTACK_STYLE_AND_RETALIATE
            LOGOUT_TAB -> component in LOGOUT_BUTTONS
            AccountLogoutInterfaces.LOGOUT -> component == AccountLogoutInterfaces.LOGOUT_BUTTON
            EMOTES_TAB -> true
            INVENTORY -> opcode in HELD_OPS
            EQUIPMENT -> component in WORN_SLOTS
            else -> false
        }
}
