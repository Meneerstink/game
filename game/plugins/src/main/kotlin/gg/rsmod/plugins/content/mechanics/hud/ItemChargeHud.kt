package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.RING_OF_FORGING_CHARGES
import gg.rsmod.game.model.entity.Player

/**
 * RUNELITE-PLUGINS-12/24 (nachtrun 06-12): RuneLite Item Charges reads the charges of the ring of forging, binding necklace, bracelet
 * of clay and explorer's ring from chat messages (ItemChargePlugin, ItemWithConfig) because it cannot see the server. Here the server
 * owns those counters (all per player, as OSRS), so it sends them: `chg|<forging>|<binding>|<clay>|<explorer alchs left>|<active blood essence, -1 = none>|<chronicle>`, only when
 * one changed. CHRONICLE-CHARGES (owner 31-12): the client knew the book's charges only after a chat line about them, so nothing showed
 * until the first teleport or check, and a book charged elsewhere kept the old number. The client draws them on the item like the other charges (RspsItemCharges; settings showRingOfForgingCount,
 * showBindingNecklaceCharges, showBraceletOfClayCharges, showExplorerRingCharges). Maxima as RuneLite: 140 / 16 / 28 / 30.
 */
object ItemChargeHud {
    private val SENT = AttributeKey<String>()

    fun payload(player: Player): String =
        "chg|" + listOf(
            player.attr[RING_OF_FORGING_CHARGES] ?: 140,
            gg.rsmod.plugins.content.skills.runecrafting.BindingNecklace.usesLeft(player),
            gg.rsmod.plugins.content.skills.mining.BraceletOfClay.charges(player),
            gg.rsmod.plugins.content.diaries.DiaryItems.explorerAlchLeft(player),
            gg.rsmod.plugins.content.skills.runecrafting.BloodEssence.activeCharges(player),
            gg.rsmod.plugins.content.starter.StarterPackInteractions.charges(player),
        ).joinToString("|")

    fun sync(player: Player) {
        val now = payload(player)
        if (player.attr[SENT] == now) return
        player.attr[SENT] = now
        gg.rsmod.game.model.hud.ClientHud.send(player, now)
    }

    /** A login: the client learns the counters again. */
    fun reset(player: Player) {
        player.attr.remove(SENT)
    }
}
