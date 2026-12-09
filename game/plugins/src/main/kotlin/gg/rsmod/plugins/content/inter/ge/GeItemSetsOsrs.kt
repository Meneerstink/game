package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.ext.OPBASE_SCRIPT
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE/07: the OSRS Item Sets window (itemsets 451, 400x294, OsrsUiWindowsPort 451) in place of the 667 window 645
 * when the cache has the port. Per set a graphic ([proc,itemsets_build_sets] 8020): op 1 Pack when every part is in the inventory,
 * otherwise Contents at trans 130 ([proc,itemsets_draw] 8023); the filter button shows only craftable sets ([proc,script8024]
 * lays the shown sets out 8 per row, 46 x 48). The 667 inventory side 644 stays (unpack).
 */
object GeItemSetsOsrs {
    val iface: Int? get() = OsrsUiInterfaces.of(451)
    private val setScript: Int? get() = OsrsUiInterfaces.script(OsrsUiWindowsPort.ITEMSET_SOURCE)
    val ported: Boolean get() = iface != null && setScript != null

    /** OsrsUiWindowsPort 451: 9 OSRS components + steelborder 9..20, then [OsrsUiWindowsPort.ITEMSET_SLOTS] sets, the filter frame + text. */
    const val SET_FIRST = 21
    const val NO_ITEMS = 4
    const val FILTER = 7
    /** INTERFACES-OSRS-GROOTTE/40: the steelborder close of 451:1 (9..20, close last). */
    const val CLOSE = 20
    val FILTER_TEXT = SET_FIRST + OsrsUiWindowsPort.ITEMSET_SLOTS + 9

    /** %itemsets_show_only_craftable. */
    val ONLY_CRAFTABLE = AttributeKey<Boolean>()

    val sets: List<GeItemSet> get() = GeItemSet.values().toList()

    fun component(index: Int) = SET_FIRST + index

    fun setAt(component: Int): GeItemSet? = sets.getOrNull(component - SET_FIRST)?.takeIf { component >= SET_FIRST }

    /**
     * [proc,itemsets_draw] 8023: Pack when every part is in the inventory unnoted OR every part noted (inv_total of oc_cert); OSRS
     * Wiki "Item set": "If you bring noted items, you will receive a noted set." (INTERFACES-OSRS-GROOTTE/38).
     */
    fun craftable(player: Player, set: GeItemSet): Boolean = set.items.all { player.inventory.contains(it) } || notedParts(player, set) != null

    /** The noted id of [item] (cache note link), or null when it has no noted form. */
    fun noted(player: Player, item: Int): Int? {
        val def = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item) ?: return null
        return def.noteLinkId.takeIf { def.noteTemplateId == 0 && it > 0 }
    }

    /** The noted parts of [set] when the set has a noted form and every part is in the inventory noted, else null. */
    fun notedParts(player: Player, set: GeItemSet): List<Int>? {
        if (noted(player, set.id) == null) return null
        val parts = set.items.map { noted(player, it) ?: return null }
        return parts.takeIf { p -> p.all { player.inventory.contains(it) } }
    }

    // ---- INTERFACES-OSRS-GROOTTE/39: the OSRS inventory side itemsets_side 430 (190x261) in place of the 667 side 644 ----
    val side: Int? get() = OsrsUiInterfaces.of(430)

    fun sideComponent(slot: Int) = OsrsUiWindowsPort.SIDE_SETS_FIRST + slot

    /** The set [item] is (unnoted or noted, as [proc,itemsets_side_draw] checks enum 1034 on the object and on oc_uncert). */
    fun setOf(player: Player, item: Int): GeItemSet? = sets.find { it.id == item || noted(player, it.id) == item }

    fun isSideOpen(player: Player): Boolean = side?.let { player.interfaces.isVisible(it) } == true

    /** Opens 430 in the inventory tab: op 1 Unpack + op 10 Examine on the 28 slots, then [drawSide]. */
    fun openSide(player: Player) {
        val id = side ?: return
        player.openInterface(id, gg.rsmod.plugins.api.InterfaceDestination.INVENTORY_TAB)
        for (slot in 0 until 28) player.setInterfaceEvents(id, sideComponent(slot), -1..-1, 0x2 or 0x400)
        drawSide(player)
    }

    /** [proc,itemsets_side_draw] 827: per inventory slot the object, trans 0 + Unpack for a set, else trans 130 without op 1. */
    fun drawSide(player: Player) {
        val id = side ?: return
        val script = setScript ?: return
        for (slot in 0 until 28) {
            val c = sideComponent(slot)
            val item = player.inventory[slot]
            if (item == null) {
                player.setComponentHidden(id, c, true)
                continue
            }
            player.setComponentItem(id, c, item.id, item.amount)
            player.setComponentHidden(id, c, false)
            // 09-12 (testclient 39-4): a noted set has no name of its own - take the unnoted item's (OSRS menu 'Unpack <name>').
            val def = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item.id)
            val named = if (def != null && def.name.isBlank() && def.noted) {
                player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, def.noteLinkId) ?: def
            } else def
            val name = named?.name ?: ""
            player.runClientScript(OPBASE_SCRIPT, (id shl 16) or c, "<col=ff9040>$name</col>")
            val set = setOf(player, item.id) != null
            player.runClientScript(script, (id shl 16) or c, if (set) 0 else 130, if (set) "Unpack" else "")
        }
    }

    /**
     * Unpack of a noted set (OSRS Wiki "Item set": noted sets give noted parts): the noted parts, one set per click. Room: every
     * part whose noted form is not in the inventory needs a slot, the set's own slot frees when it was the last one.
     */
    fun unpackNoted(player: Player, set: GeItemSet): Boolean {
        val notedSet = noted(player, set.id) ?: return false
        if (!player.inventory.contains(notedSet)) return false
        val parts = set.items.map { noted(player, it) ?: return false }
        val needed = parts.count { !player.inventory.contains(it) } - if (player.inventory.getItemCount(notedSet) == 1) 1 else 0
        if (player.inventory.freeSlotCount < needed || parts.any { player.inventory.getItemCount(it) == Int.MAX_VALUE }) {
            player.playSound(gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeSounds.TRADE_ERROR)
            player.message("You don't have enough inventory space for the component parts.")
            return true
        }
        if (player.inventory.remove(notedSet, 1).hasFailed()) return true
        parts.forEach { player.inventory.add(it, 1) }
        player.playSound(gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeSounds.TRADE_OK)
        player.message("You successfully traded your set for its component items!")
        return true
    }

    /** [proc,script8024]: (x, y) in the list of the k-th shown set. */
    fun position(k: Int): Pair<Int, Int> = 46 * (k % 8) to 48 * (k / 8)

    fun isOpen(player: Player): Boolean = iface?.let { player.interfaces.isVisible(it) } == true

    fun open(player: Player) {
        val id = iface ?: return
        player.openInterface(id, gg.rsmod.plugins.api.InterfaceDestination.MAIN_SCREEN)
        sets.forEachIndexed { i, set ->
            val c = component(i)
            player.setInterfaceEvents(id, c, -1..-1, 0x2 or 0x400)
            player.setComponentItem(id, c, set.id, 1)
            val name = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, set.id)?.name ?: ""
            player.runClientScript(OPBASE_SCRIPT, (id shl 16) or c, "<col=ff9040>$name</col>")
        }
        player.setInterfaceEvents(id, FILTER, -1..-1, 0x2)
        player.setInterfaceEvents(id, CLOSE, -1..-1, 0x2)
        draw(player)
    }

    /** [proc,itemsets_draw] + [proc,script8024] for every set: ops, trans, position or hidden, the empty-list text and the filter label. */
    fun draw(player: Player) {
        val id = iface ?: return
        val script = setScript ?: return
        val only = player.attr[ONLY_CRAFTABLE] == true
        var shown = 0
        sets.forEachIndexed { i, set ->
            val c = component(i)
            val can = craftable(player, set)
            if (only && !can) {
                player.setComponentHidden(id, c, true)
                return@forEachIndexed
            }
            val (x, y) = position(shown++)
            player.setComponentPosition(id, c, x, y)
            player.setComponentHidden(id, c, false)
            player.runClientScript(script, (id shl 16) or c, if (can) 0 else 130, if (can) "Pack" else "Contents")
        }
        player.setComponentHidden(id, NO_ITEMS, shown > 0)
        if (isSideOpen(player)) drawSide(player)
        player.setComponentText(id, FILTER_TEXT,
            if (only) "Show <col=ffffff>all <col=ff981f>sets" else "Show <col=ffffff>craftable <col=ff981f>sets")
    }

    fun toggleFilter(player: Player) {
        if (player.attr[ONLY_CRAFTABLE] == true) player.attr.remove(ONLY_CRAFTABLE) else player.attr[ONLY_CRAFTABLE] = true
        draw(player)
    }
}
