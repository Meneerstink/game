package gg.rsmod.plugins.content.items.lamps

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE/20 (09-12): the OSRS skill choice of an experience lamp (xpreward 240, 508x314) instead of the 667 one
 * (1139, 480x301). Ported by OsrsInterfacePortTool 'osrsui' (component N = OSRS component N; buttons, icons and the confirm text are
 * OsrsUiWindowsPort's LAMP_* parts). Behaviour = [proc,xpreward_update] / [proc,xpreward_select] (Joshua-F/osrs-dumps), run here:
 *  - clicking a stat makes its button red (options_button_on) and the confirm text "Confirm: <stat>" in 0xff981f;
 *  - Confirm with nothing chosen = "You need to choose which skill you wish to be advanced.";
 *  - Confirm with a stat = the reward of the rubbed lamp (lamp_interface.plugin.kts, the same rules as the 667 window).
 * OSRS slot 7 (Sailing) carries Summoning here (keuze agent, kaart INTERFACE kopje F). Without the port the 667 window 1139 opens.
 */
object LampUi {
    val iface: Int? get() = OsrsUiInterfaces.of(W.LAMP_GROUP)
    val ported: Boolean get() = iface != null

    /** The chosen slot component (OSRS %if1-style selection), cleared when the window opens or closes. */
    val CHOSEN = AttributeKey<Int>()

    const val TITLE = "Choose the stat you wish to be advanced!"
    const val NOTHING_CHOSEN = "You need to choose which skill you wish to be advanced."

    /** OSRS slot component -> our skill (enum_421 / enum_681 order; slot 7 Sailing -> Summoning). */
    val SKILL_OF: Map<Int, Int> = linkedMapOf(
        2 to Skills.ATTACK, 3 to Skills.STRENGTH, 4 to Skills.RANGED, 5 to Skills.MAGIC, 6 to Skills.DEFENCE, 7 to Skills.SUMMONING,
        8 to Skills.CONSTITUTION, 9 to Skills.PRAYER, 10 to Skills.AGILITY, 11 to Skills.HERBLORE, 12 to Skills.THIEVING,
        13 to Skills.CRAFTING, 14 to Skills.RUNECRAFTING, 15 to Skills.SLAYER, 16 to Skills.FARMING, 17 to Skills.MINING,
        18 to Skills.SMITHING, 19 to Skills.FISHING, 20 to Skills.COOKING, 21 to Skills.FIREMAKING, 22 to Skills.WOODCUTTING,
        23 to Skills.FLETCHING, 24 to Skills.CONSTRUCTION, 25 to Skills.HUNTER,
    )

    /** The confirm text of [proc,xpreward_update] for the chosen stat name (null = nothing chosen). */
    fun confirmText(stat: String?): String = if (stat == null) "Confirm" else "<col=ff981f>Confirm: $stat</col>"

    fun open(p: Player) {
        val i = iface
        if (i == null) {
            p.openInterface(interfaceId = 1139, dest = InterfaceDestination.MAIN_SCREEN)
            return
        }
        p.attr.remove(CHOSEN)
        p.openInterface(i, InterfaceDestination.MAIN_SCREEN)
        p.setComponentText(i, W.LAMP_TITLE, TITLE)
        (SKILL_OF.keys + W.LAMP_CONFIRM + W.LAMP_CLOSE).forEach { p.setInterfaceEvents(i, it, -1..-1, 0x2) }
        refresh(p)
    }

    fun refresh(p: Player) {
        val i = iface ?: return
        val chosen = p.attr[CHOSEN]
        for ((k, slot) in SKILL_OF.keys.withIndex()) {
            p.setComponentHidden(i, W.lampGrey(k), slot == chosen)
            p.setComponentHidden(i, W.lampRed(k), slot != chosen)
        }
        p.setComponentText(i, W.LAMP_CONFIRM_TEXT, confirmText(chosen?.let { W.LAMP_SLOTS[it]?.first }))
    }

    /** A click on [component]: a stat slot chooses it; Confirm hands the chosen skill to [confirm] (or says nothing is chosen). */
    fun button(p: Player, component: Int, confirm: (Int) -> Unit) {
        val i = iface ?: return
        when (component) {
            W.LAMP_CLOSE -> p.closeInterface(i)
            W.LAMP_CONFIRM -> {
                val skill = p.attr[CHOSEN]?.let { SKILL_OF[it] }
                if (skill == null) p.message(NOTHING_CHOSEN) else confirm(skill)
            }
            in SKILL_OF.keys -> {
                p.attr[CHOSEN] = component
                refresh(p)
            }
        }
    }
}
