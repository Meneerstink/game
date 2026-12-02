package gg.rsmod.plugins.content.activity.toa.ui

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItemNamed
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setInterfaceEvents

/**
 * N462: OSRS toa_chests (771) "Tombs of Amascut" - the personal reward chest: the chest model, the items and the buttons Take-all (771:6,
 * op 1), Bank-all (771:4, op 6) and Discard-all (771:8, op 6) (OSRS cache 2686 interface 771, actions from 30-interface-componenten.tsv).
 * Component ids: OSRS 771:0..10; steelborder of 771:1 = 11..22 (close 22); item slots 23..34 (placed by [position]).
 */
object ToaRewardsUi {
    const val BANK_ALL = 4
    const val TAKE_ALL = 6
    const val DISCARD_ALL = 8
    const val CLOSE = 22
    const val ITEMS = 23
    /** OsrsInterfacePortTool 771: 12 item slots (one roll holds up to 10 lines). */
    const val SLOTS = 12
    private const val OP1 = 0x2
    private const val OP6 = 1 shl 6
    /** Item slot: 1 Take, 2 Take-5, 3 Take-All, 4 Take-X, 5 Examine (OSRS op 10; OpenRune ToaRewardScript interface_inv_init). */
    private const val ITEM_OPS = 0x2 or 0x4 or 0x8 or 0x10 or 0x20

    enum class Action { TAKE, BANK, DISCARD }

    private val HANDLER = AttributeKey<(Action) -> Unit>()
    private val ITEM_HANDLER = AttributeKey<(Int, Int) -> Unit>()

    fun open(player: Player, items: List<Pair<Int, Int>>, onItem: (slot: Int, option: Int) -> Unit = { _, _ -> }, onAction: (Action) -> Unit) {
        val iface = ToaInterfaces.of(ToaInterfaces.REWARDS) ?: return
        player.openInterface(iface, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(iface, CLOSE, -1..-1, OP1)
        player.setInterfaceEvents(iface, TAKE_ALL, -1..-1, OP1)
        player.setInterfaceEvents(iface, BANK_ALL, -1..-1, OP6)
        player.setInterfaceEvents(iface, DISCARD_ALL, -1..-1, OP6)
        for (s in 0 until SLOTS) player.setInterfaceEvents(iface, ITEMS + s, -1..-1, ITEM_OPS)
        refresh(player, items)
        player.attr[HANDLER] = onAction
        player.attr[ITEM_HANDLER] = onItem
    }

    fun refresh(player: Player, items: List<Pair<Int, Int>>) {
        val iface = ToaInterfaces.of(ToaInterfaces.REWARDS) ?: return
        for (s in 0 until SLOTS) {
            val item = items.getOrNull(s)
            if (item == null) { player.setComponentHidden(iface, ITEMS + s, true); continue }
            player.setComponentItemNamed(iface, ITEMS + s, item.first, item.second)
            val (x, y) = position(s, items.size)
            player.setComponentPosition(iface, ITEMS + s, x, y)
            player.setComponentHidden(iface, ITEMS + s, false)
        }
    }

    /**
     * RAID-REWARDS-OPTIES 07: cs2 [proc,interface_inv_update_big] with 2 columns x 3 rows (OpenRune ToaRewardScript) in toa_chests:items (92x119):
     * gap 20 and 11, so x 0/56 and y 0/43/86. A roll can hold more than 6 lines; those use 3 x 4 closer together, so every item stays visible.
     */
    internal fun position(slot: Int, count: Int): Pair<Int, Int> =
        if (count <= 6) (slot % 2) * 56 to (slot / 2) * 43 else (slot % 3) * 28 to (slot / 3) * 29

    fun click(player: Player, component: Int, option: Int = 1) {
        val iface = ToaInterfaces.of(ToaInterfaces.REWARDS) ?: return
        if (component in ITEMS until ITEMS + SLOTS) { player.attr[ITEM_HANDLER]?.invoke(component - ITEMS, option); return }
        val action = when (component) {
            CLOSE -> { player.closeInterface(iface); return }
            TAKE_ALL -> Action.TAKE
            BANK_ALL -> Action.BANK
            DISCARD_ALL -> Action.DISCARD
            else -> return
        }
        player.attr[HANDLER]?.invoke(action)
    }
}
