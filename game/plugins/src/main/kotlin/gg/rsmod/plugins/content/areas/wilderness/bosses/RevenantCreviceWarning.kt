package gg.rsmod.plugins.content.areas.wilderness.bosses

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player

/**
 * DMM-OSRS-GELIJK 02: the warning before the one-way level 26 Crevice into the Revenant Caves ([RevenantCaves.CREVICE], OSRS loc
 * 40386 wild_cave_entrance_mid, op "Jump-Down").
 *
 * OSRS: interface 720 wilderness_cave_mid_warning (Joshua-F/osrs-dumps interface/wilderness_cave_mid_warning.if3, openrs2 2686),
 * ported 1:1 by OsrsInterfacePortTool 'osrsui' (data/cfg/osrsui/interfaces.tsv "interface 720"). OSRS update 'Revenant Caves &
 * Deadman Changes' (April 2022): "The entrance at level 26 Wilderness has been made one-way; players will be warned when attempting
 * to enter from here." The window's own texts say what its two choices do:
 *  - 720:17 "Let me jump, and don't warn me again!" (op "Jump!") -> jump, and the warning is not shown again ([NO_WARNING]);
 *  - 720:18 "I don't want to jump down anymore." (op "Don't jump!") and the close cross 720:12 -> stay on top.
 * The "Don't ask me this again" layer 720:21 is hidden in the OSRS cache and stays hidden. The warning comes before the entrance
 * fee ([RevenantCaveFee]): first the choice to jump, then the payment.
 */
object RevenantCreviceWarning {
    const val OSRS_GROUP = 720
    const val CLOSE = 12
    const val JUMP = 17
    const val DONT_JUMP = 18

    /** Saved: the player chose "Let me jump, and don't warn me again!". */
    val NO_WARNING = AttributeKey<Boolean>(persistenceKey = "revenant_crevice_no_warning")

    /** The 667 interface of the port; null when the cache has no port (then the crevice simply asks nothing, as before). */
    val ui: Int? get() = gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces.of(OSRS_GROUP)

    fun needsWarning(player: Player): Boolean = player.attr[NO_WARNING] != true

    /** The answer [component] of window 720: true = jump (and never warn again), false = stay. */
    fun answer(player: Player, component: Int): Boolean {
        if (component != JUMP) return false
        player.attr[NO_WARNING] = true
        return true
    }
}
