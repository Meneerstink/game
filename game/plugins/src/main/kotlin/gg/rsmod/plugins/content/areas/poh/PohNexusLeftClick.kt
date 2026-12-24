package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

/**
 * RUNELITE-GELIJK-1212/19-20 (owner 17-12 "Ja, zoals OSRS"): the Portal Nexus's left-click teleport.
 *
 * OSRS (dump.loc poh_nexus_portal_3, 33410): op1 "Teleport", op2 "Teleport Menu", op3 "Configuration". Configuration sets
 * one left-click teleport (varbit poh_nexus_left_click, clientscript telenexus_left_click: "None set" or "Set to: <name>",
 * the tick toggles it off again); "Teleport" then goes straight there, and with none set it opens the Teleport Menu (OSRS
 * poll blog "Portal Nexus and More!": "if left-click is left unconfigured, it opens the menu"). "Teleport Menu" always opens
 * the menu - RuneLite's Menu Entry Swapper "Portal nexus" swaps exactly these two.
 *
 * Our nexus holds every teleport in the game (owner 2026-09-19), not OSRS's unlocked slots, so OSRS's slot half of the
 * Configuration window has nothing to arrange: Configuration opens the same Teleport Menu in a choosing mode instead, where
 * a row sets the left-click teleport and the row already set clears it. The choice is stored by name, never by row number.
 */
object PohNexusLeftClick {
    val LEFT = AttributeKey<String>(persistenceKey = "poh_nexus_left_click")

    /** True while the open nexus screen chooses the left-click teleport instead of teleporting. Not saved. */
    val CHOOSING = AttributeKey<Boolean>()

    const val OPTION = "Configuration"
    const val CHOOSE_TITLE = "Portal Nexus - choose the left-click teleport"

    fun current(
        player: Player,
        available: List<PohTeleports.Leaf> = PohTeleportUi.NEXUS_ROWS,
    ): PohTeleports.Leaf? = player.attr[LEFT]?.let { name -> available.firstOrNull { it.name == name } }

    /** The nexus's "Teleport": the left-click teleport, or the Teleport Menu when none is set (or it no longer exists). */
    fun teleport(player: Player) {
        val leaf = current(player)
        if (leaf == null) {
            PohTeleportUi.openNexus(player)
        } else {
            PohTeleportUi.go(player, PohTeleportUi.NEXUS, leaf)
        }
    }

    /**
     * The nexus's "Configuration". SPELER-20261224-18 (owner 24-12: 'configuration werkt niet'): the live log shows it opened the
     * choosing screen and he closed it again - it looks like the Teleport Menu but for its title, so the chat now says what a
     * click does here and what is set.
     */
    fun configure(player: Player) {
        PohTeleportUi.openNexus(player, choosing = true)
        player.message(configureHint(current(player)?.name))
    }

    fun configureHint(current: String?): String =
        if (current == null) {
            "Configuration: click a teleport to make it your Portal Nexus left-click teleport. None is set."
        } else {
            "Configuration: click a teleport to make it your Portal Nexus left-click teleport. Set to: $current (click it again to clear it)."
        }

    fun isChoosing(player: Player): Boolean = player.attr[CHOOSING] == true

    /** A row clicked while choosing: set it as the left-click teleport, or clear it when it already was. */
    fun choose(
        player: Player,
        leaf: PohTeleports.Leaf,
    ) {
        player.attr.remove(CHOOSING)
        player.closeInterfaceIfOpen()
        if (player.attr[LEFT] == leaf.name) {
            player.attr.remove(LEFT)
            player.message("Your Portal Nexus left-click teleport has been cleared; left-click now opens the Teleport Menu.")
        } else {
            player.attr[LEFT] = leaf.name
            player.message("Your Portal Nexus left-click teleport is now set to: ${leaf.name}.")
        }
    }

    private fun Player.closeInterfaceIfOpen() {
        if (interfaces.isVisible(PohTeleportUi.NEXUS)) PohTeleportUi.close(this)
    }
}
