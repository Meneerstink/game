package gg.rsmod.game.model.interf

import gg.rsmod.game.model.entity.Player

/**
 * SPELER-20261229-9 (owner: "als je al een venster open hebt en een andere venster probeert te openen moet die chatmelding dat aangeven, hoe doet osrs dit ...
 * beveiliging tegen bugs"): a button on the game frame does not open a second window over the first.
 *
 * OSRS (donor rsmod): the settings menu and the summary tab refuse with "Please finish what you're doing first." while a window is open
 * (SettingsSideScript, SummarySideScript); Equipment Stats and the price checker close the old window and open theirs (EquipmentStats.kt:55,
 * GuidePriceScript.kt:54). The 2011 server Void says the same line for Report Abuse (ReportAbuse.kt). So [SWITCHES] keeps switching, and so does a list you
 * read down (another quest, another skill); every other panel refuses. Buttons of the open window itself, the inventory, npcs and objects are not touched.
 */
object OpenWindowRule {
    const val MESSAGE = "Please finish what you're doing first."

    /** Worn Equipment (387), the quest lists (187, 190, 274) and Stats (320). */
    val SWITCHES = setOf(387, 187, 190, 274, 320)

    /** The game frame in both sizes, the orbs and the side tabs: Combat, Prayer, Magic, Follower Details, Options, Music, Clan, Friends, Ignores, Logout, Notes, Emotes. */
    val FRAME = setOf(548, 746, 747, 748, 749, 750, 751, 884, 271, 192, 193, 430, 950, 662, 261, 589, 550, 551, 182, 34, 464)

    /** Ends the button's own work before it opened or changed anything; never leaves [click]. */
    private class Refused : RuntimeException(null, null, false, false)

    private var clicker: Player? = null

    /** Runs what the button of [panel] does; true when it wanted to open a window over another one. */
    fun click(
        player: Player,
        panel: Int,
        button: () -> Unit,
    ): Boolean {
        clicker = if (panel in FRAME) player else null
        return try {
            button()
            false
        } catch (refused: Refused) {
            true
        } finally {
            clicker = null
        }
    }

    /** Asked before the main window [interfaceId] opens for [player]. */
    fun beforeOpen(
        player: Player,
        interfaceId: Int,
    ) {
        if (clicker !== player) return
        val open = player.interfaces.getModal()
        if (open != -1 && open != interfaceId) throw Refused()
    }
}
