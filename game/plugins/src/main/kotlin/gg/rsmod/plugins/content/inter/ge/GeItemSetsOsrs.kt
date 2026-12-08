package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.ext.OPBASE_SCRIPT
import gg.rsmod.plugins.api.ext.openInterface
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
        player.setComponentText(id, FILTER_TEXT,
            if (only) "Show <col=ffffff>all <col=ff981f>sets" else "Show <col=ffffff>craftable <col=ff981f>sets")
    }

    fun toggleFilter(player: Player) {
        if (player.attr[ONLY_CRAFTABLE] == true) player.attr.remove(ONLY_CRAFTABLE) else player.attr[ONLY_CRAFTABLE] = true
        draw(player)
    }
}
