package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool as Ui

/**
 * CONTROLS-SETTINGS (owner 2026-11-28, design v3 approved 2026-11-29): the OSRS Controls Settings side panel ([Ui], interface
 * 1258) is the Settings tab. The three settings are account settings of [ClientHudConfig] (saved with the account and pushed to
 * the client, which builds its right-click menus from the two attack options - RspsAttackOptions in the client):
 *  - [SKULL_PREVENTION]: OSRS Wiki "Settings" - PK Skull Prevention stops every attack that would skull you (Combat.canEngage);
 *  - [PLAYER_ATTACK] / [NPC_ATTACK]: Depends on combat levels / Always right-click / Left-click where available / Hidden.
 * "All Settings" shows the old 667 tab 261 (with a Back button to this panel).
 */
object ControlsSettings {
    const val SKULL_PREVENTION = "controls.skullPrevention"
    const val PLAYER_ATTACK = "controls.playerAttack"
    const val NPC_ATTACK = "controls.npcAttack"

    /** The stored values, in the order of [Ui.OPTIONS]. */
    val ATTACK_VALUES = listOf("DEPENDS", "RIGHT", "LEFT", "HIDDEN")

    /** Accept Aid (667 varp 427, the old tab's toggle). */
    const val ACCEPT_AID_VARP = 427

    private const val OP1 = 0x2
    private val OPEN_LIST = AttributeKey<Int>()
    private val SHOWN_ENERGY = AttributeKey<Int>()

    fun skullPrevention(player: Player): Boolean = ClientHudConfig.bool(player, SKULL_PREVENTION)

    /** Opens the panel in the Settings tab (also the way back from All Settings and House Options). */
    fun open(player: Player) {
        player.openInterface(Ui.INTERFACE_ID, InterfaceDestination.SETTINGS_TAB)
        afterMount(player)
    }

    /** Events + state after the panel is mounted (login, every reopen). */
    fun afterMount(player: Player) {
        val clickable =
            (0 until 3).map { Ui.tab(it) } + listOf(Ui.SKULL, Ui.PLAYER_ROW + Ui.ROW_BOX, Ui.NPC_ROW + Ui.ROW_BOX, Ui.ALL_SETTINGS) +
                (0 until 4).map { Ui.button(it) } +
                Ui.OPTIONS.indices.flatMap { listOf(Ui.option(Ui.PLAYER_LIST, it), Ui.option(Ui.NPC_LIST, it)) }
        clickable.forEach { player.setInterfaceEvents(Ui.INTERFACE_ID, it, -1..-1, OP1) }
        closeList(player)
        render(player)
    }

    fun render(player: Player) {
        // Controls tab pressed in, the two window tabs out.
        (0 until 3).forEach { player.setComponentHidden(Ui.INTERFACE_ID, Ui.tab(it) + Ui.TAB_IN, it != 0) }
        player.setComponentSprite(Ui.INTERFACE_ID, Ui.SKULL_CHECK, if (skullPrevention(player)) Ui.CHECK_ON else Ui.CHECK_OFF)
        player.setComponentText(Ui.INTERFACE_ID, Ui.PLAYER_ROW + Ui.ROW_VALUE, label(player, PLAYER_ATTACK))
        player.setComponentText(Ui.INTERFACE_ID, Ui.NPC_ROW + Ui.ROW_VALUE, label(player, NPC_ATTACK))
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.ACCEPT_AID + Ui.BUTTON_ON, player.getVarp(ACCEPT_AID_VARP) == 0)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.HOUSE + Ui.BUTTON_ON, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.KEYS + Ui.BUTTON_ON, true)
        renderRun(player)
    }

    /** Run button: red while running, the energy under the icon (OSRS 116:30). */
    fun renderRun(player: Player) {
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.RUN + Ui.BUTTON_ON, !player.isRunning())
        player.setComponentText(Ui.INTERFACE_ID, Ui.RUN + Ui.BUTTON_TEXT, "${player.runEnergy.toInt()}%")
        player.attr[SHOWN_ENERGY] = player.runEnergy.toInt() * 2 + if (player.isRunning()) 1 else 0
    }

    /** Called with every run-energy update (each tick while it changes): a packet only when the shown percent or state changed. */
    fun energyChanged(player: Player) {
        if (player.attr[SHOWN_ENERGY] != player.runEnergy.toInt() * 2 + if (player.isRunning()) 1 else 0) renderRun(player)
    }

    private fun label(
        player: Player,
        key: String,
    ): String = Ui.OPTIONS[ATTACK_VALUES.indexOf(ClientHudConfig.get(player, key)).coerceAtLeast(0)]

    fun toggleSkullPrevention(player: Player) {
        ClientHudConfig.set(player, SKULL_PREVENTION, (!skullPrevention(player)).toString())
        ClientHudConfig.push(player)
        render(player)
    }

    /** A click on a dropdown box: its list opens (the other closes); a second click closes it. */
    fun toggleList(
        player: Player,
        list: Int,
    ) {
        val open = player.attr[OPEN_LIST]
        closeList(player)
        if (open == list) return
        player.attr[OPEN_LIST] = list
        player.setComponentHidden(Ui.INTERFACE_ID, list, false)
    }

    fun closeList(player: Player) {
        player.attr.remove(OPEN_LIST)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.PLAYER_LIST, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.NPC_LIST, true)
    }

    fun choose(
        player: Player,
        list: Int,
        option: Int,
    ) {
        val value = ATTACK_VALUES.getOrNull(option) ?: return
        ClientHudConfig.set(player, if (list == Ui.PLAYER_LIST) PLAYER_ATTACK else NPC_ATTACK, value)
        ClientHudConfig.push(player)
        closeList(player)
        render(player)
    }

    fun toggleAcceptAid(player: Player) {
        player.setVarp(ACCEPT_AID_VARP, if (player.getVarp(ACCEPT_AID_VARP) == 0) 1 else 0)
        render(player)
    }
}
