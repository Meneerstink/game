package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort.CostumeKind
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.plugins.content.mechanics.pvp.BankSecurity
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys

/**
 * INTERFACES-OSRS-GROOTTE/10: the costume-room storage on the OSRS window poh_costumes 675 (500 wide, OsrsUiWindowsPort 675) in
 * place of the 667 list 467 when the cache has the port. OSRS draws the sets client-side ([clientscript,poh_costumes_init] 3532,
 * [proc,poh_costumes_build] 3534, draw_big 3535 / draw_small 3536 / drawitem 3538, osrs-dumps); the server does it here on a static
 * pool of set blocks ([OsrsUiWindowsPort.COSTUME_KINDS]):
 * - the sets sorted by name ([proc,poh_costumes_quicksort] 3543); a set with more than 4 pieces - and a small set next to one or
 *   at the end - gets a full-width block (10 pieces a row), two small sets share a row (4 pieces each);
 * - a piece that is stored is drawn solid with op "Take", one that is not is faded (trans 140, no count); the name is grey when
 *   nothing of the set is stored, orange otherwise; the backing is tradebacking_light (trans 120) when every piece is stored, else
 *   tradebacking_dark, with op "Set" (take the stored pieces of the set) and the green arrow when something of it is stored;
 * - the title "<name> (complete sets / sets)", the bottom filler under a short list and the scroll height.
 * Storing goes through the side panel (878, op "Store" on an inventory item) or "Deposit inventory" (675:10); "Search" (675:9) asks
 * for a text in the chatbox and shows the sets whose name or pieces match (OSRS: a live result list - keuze agent, kaart F).
 * A set of many alternates (the 50 wilderness capes) is one piece with alternates: the stored ones, or the first one faded.
 */
object PohCostumeOsrs {
    val iface: Int? get() = OsrsUiInterfaces.of(675)
    val ported: Boolean get() = iface != null

    const val SIDE = PohMenagerie.SIDE
    const val SIDE_GRID = PohMenagerie.SIDE_GRID
    private const val INVENTORY_INV = 93
    private const val SIDE_EVENTS = 0x402

    private const val GREY = 0x9f9f9f
    private const val ORANGE = 0xff981f
    private const val ITEMS_HEIGHT = 270
    /** More ids than this = one piece with alternates (the wilderness capes). */
    private const val ALTERNATES = 20

    private val BOX = AttributeKey<PohCostume.Box>()
    private val SEARCH = AttributeKey<String>()
    private val PLACED = AttributeKey<List<Placed>>()
    private val OPEN = AttributeKey<Boolean>()
    private val TEST = AttributeKey<Boolean>()

    /** One set block on screen: which pool block shows which set, and the ids its slots show. */
    class Placed(val kind: Int, val index: Int, val set: PohStorageSets.StorageSet, val shown: List<Int>)

    /** Where [layout] puts a set: pool kind (0 small, 1 big 1 row, 2 big 2 rows), position, separator / right border shown. */
    data class Spot(val set: Int, val kind: Int, val x: Int, val y: Int, val separator: Boolean, val rightBorder: Boolean)

    /** The ids a set's slots show and whether the set is "big" (more than 4 pieces, [proc,poh_costumes_countmembers] > 4). */
    fun shown(set: PohStorageSets.StorageSet, stored: Collection<Int>): List<Int> =
        if (set.ids.size > ALTERNATES) set.ids.filter { it in stored }.take(20).ifEmpty { listOf(set.ids.first()) } else set.ids.toList()

    fun isBig(set: PohStorageSets.StorageSet): Boolean = set.ids.size > 4

    /**
     * [proc,poh_costumes_build] 3534: big sets (and a small one at the end or before a big one) full width, two small sets side by
     * side; [sizes] = (big, shown pieces) per set in order. Returns the spots and the content height (with the bottom filler,
     * [proc,poh_costumes_bottomfiller]: under 250 it grows to max(40, 250 - y) more).
     */
    fun layout(sizes: List<Pair<Boolean, Int>>): Pair<List<Spot>, Int> {
        val n = sizes.size
        val out = ArrayList<Spot>()
        var y = 0
        var i = 0
        fun big(at: Int) {
            val rows = ((sizes[at].second + 9) / 10).coerceIn(1, 2)
            val h = 20 + 37 * rows
            val last = at >= n - 1
            out += Spot(at, rows, 0, y, !last, false)
            y += h + if (last) 0 else 3
        }
        while (i < n) {
            val j = i + 1
            if (j >= n || sizes[i].first || sizes[j].first) {
                big(i)
                i = j
                continue
            }
            val h = 20 + 37
            out += Spot(i, 0, 0, y, i < n - 2, true)
            val last = j >= n - 1
            out += Spot(j, 0, OsrsUiWindowsPort.COSTUME_HALF, y, !last, false)
            y += h + if (last) 0 else 3
            i = j + 1
        }
        return out to (if (y < 250) y + maxOf(40, 250 - y) else y)
    }

    /** Bottom of the content without the filler (where the filler goes). */
    private fun contentBottom(spots: List<Spot>): Int =
        spots.maxOfOrNull { it.y + OsrsUiWindowsPort.COSTUME_KINDS[it.kind].height } ?: 0

    fun isOpen(player: Player): Boolean = player.attr[OPEN] == true && iface?.let { player.interfaces.isVisible(it) } == true

    fun open(player: Player, box: PohCostume.Box) {
        val id = iface ?: return
        player.attr[BOX] = box
        player.attr.remove(SEARCH)
        player.attr.remove(TEST)
        player.attr.remove(PLACED)
        player.attr[OPEN] = true
        player.openInterface(id, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(SIDE, InterfaceDestination.TAB_AREA)
        player.runClientScript(150, (SIDE shl 16) or SIDE_GRID, INVENTORY_INV, 4, 7, 0, "Store")
        player.setEvents(SIDE, SIDE_GRID, to = player.inventory.capacity, setting = SIDE_EVENTS)
        for (c in listOf(OsrsUiWindowsPort.COSTUME_SEARCH, OsrsUiWindowsPort.COSTUME_DEPOSITALL, OsrsUiWindowsPort.COSTUME_CLOSE)) {
            player.setInterfaceEvents(id, c, -1..-1, 0x2)
        }
        draw(player)
    }

    /**
     * Test command ::osrsui costumes [piece] [n] (testclient scenario): the window of costume piece [obj] (default the mahogany
     * treasure chest) without standing in an own house, after storing the first [fill] pieces of its sets. Store / Take work
     * without the house until the window closes (test only, ADMIN).
     */
    fun openForTest(player: Player, obj: Int, fill: Int) {
        val box = PohCostume.BOXES[obj] ?: return player.message("Not a costume-room piece: $obj")
        val stored = PohStorage.stored(player, box.family)
        PohCostume.sets(box).sortedBy { it.name.lowercase() }.flatMap { it.ids.take(ALTERNATES) }.filter { it !in stored }.take(fill)
            .forEach { PohStorage.put(player, box.family, it) }
        open(player, box)
        player.attr[TEST] = true
    }

    private fun mayUse(player: Player): Boolean = player.attr[TEST] == true || PlayerHouse.ownsHouseAt(player)

    fun close(player: Player) {
        val id = iface ?: return
        player.closeInterface(id)
        onClosed(player)
    }

    /** The side panel goes back to the backpack however the window closed. */
    fun onClosed(player: Player) {
        if (player.attr[OPEN] != true) return
        player.attr.remove(OPEN)
        player.attr.remove(TEST)
        player.attr.remove(PLACED)
        player.closeInterface(InterfaceDestination.TAB_AREA)
        player.openInterface(InterfaceDestination.INVENTORY_TAB)
        player.inventory.dirty = true
    }

    private fun col(colour: Int, text: String) = "<col=${"%06x".format(colour)}>$text</col>"

    private fun name(player: Player, item: Int): String = player.world.definitions.getNullable(ItemDef::class.java, item)?.name.orEmpty()

    /** The sets the window shows: the box's sets by name, the search applied. */
    fun visibleSets(player: Player, box: PohCostume.Box): List<PohStorageSets.StorageSet> {
        val search = player.attr[SEARCH]?.lowercase()
        return PohCostume.sets(box).sortedBy { it.name.lowercase() }.filter { set ->
            search.isNullOrBlank() || search in set.name.lowercase() || set.ids.any { search in name(player, it).lowercase() }
        }
    }

    fun draw(player: Player) {
        val id = iface ?: return
        val box = player.attr[BOX] ?: return
        val stored = PohStorage.stored(player, box.family).toSet()
        val sets = visibleSets(player, box)
        val shownIds = sets.map { shown(it, stored) }
        val (spots, height) = layout(sets.mapIndexed { i, s -> isBig(s) to shownIds[i].size })
        val noNum = OsrsUiInterfaces.script(OsrsUiWindowsPort.NONUM_SOURCE)
        val setOp = OsrsUiInterfaces.script(OsrsUiWindowsPort.ITEMSET_SOURCE)
        // [clientscript,poh_costumes_init]: p12, or p11 for the whole list when a name does not fit (parawidth > column - 20).
        val small = sets.any { it.name.length > 30 }
        val used = IntArray(OsrsUiWindowsPort.COSTUME_KINDS.size)
        val placed = ArrayList<Placed>()
        for (spot in spots) {
            val kind = OsrsUiWindowsPort.COSTUME_KINDS[spot.kind]
            val index = used[spot.kind]++
            if (index >= kind.count) continue
            val set = sets[spot.set]
            val ids = shownIds[spot.set].take(kind.cols * kind.rows)
            placed += Placed(spot.kind, index, set, ids)
            val b = kind.block(index)
            player.setComponentPosition(id, b, spot.x, spot.y)
            player.setComponentHidden(id, b, false)
            val have = ids.map { it in stored }
            val any = have.any { it }
            val all = have.all { it }
            // backing: light when every piece is stored, dark otherwise; "Set" + arrow when something can be taken.
            player.setComponentHidden(id, b + 1, all)
            player.setComponentHidden(id, b + 2, !all)
            if (setOp != null) player.runClientScript(setOp, (id shl 16) or (b + if (all) 2 else 1), if (all) 120 else 0, if (any) "Set" else "")
            player.setInterfaceEvents(id, b + if (all) 2 else 1, -1..-1, 0x2)
            player.setComponentHidden(id, b + 3, !any)
            player.setComponentHidden(id, b + 4, !spot.separator)
            player.setComponentHidden(id, b + 5, !spot.rightBorder)
            player.setComponentHidden(id, b + 6, small)
            player.setComponentHidden(id, b + 7, !small)
            val label = col(if (any) ORANGE else GREY, set.name)
            player.setComponentText(id, b + if (small) 7 else 6, label)
            for (s in 0 until kind.cols * kind.rows) {
                val c = b + 8 + s
                val item = ids.getOrNull(s)
                player.setComponentHidden(id, c, item == null)
                if (item == null) continue
                val inBox = have[s]
                if (inBox || noNum == null) player.setComponentItem(id, c, item, 1) else player.runClientScript(noNum, (id shl 16) or c, item)
                if (setOp != null) player.runClientScript(setOp, (id shl 16) or c, if (inBox) 0 else 140, if (inBox) "Take" else "")
                player.runClientScript(OPBASE_SCRIPT, (id shl 16) or c, "<col=ff9040>${name(player, item)}")
                player.setInterfaceEvents(id, c, -1..-1, 0x402)
            }
        }
        // the blocks this draw did not use
        val before = player.attr[PLACED].orEmpty()
        val now = placed.map { it.kind to it.index }.toSet()
        for (p in before) if ((p.kind to p.index) !in now) player.setComponentHidden(id, OsrsUiWindowsPort.COSTUME_KINDS[p.kind].block(p.index), true)
        if (player.attr[PLACED] == null) {
            OsrsUiWindowsPort.COSTUME_KINDS.forEachIndexed { k, kind ->
                for (i in used[k] until kind.count) player.setComponentHidden(id, kind.block(i), true)
            }
        }
        player.attr[PLACED] = placed
        val bottom = contentBottom(spots)
        player.setComponentHidden(id, OsrsUiWindowsPort.COSTUME_FILLER, bottom >= 250)
        if (bottom < 250) player.setComponentPosition(id, OsrsUiWindowsPort.COSTUME_FILLER, 0, bottom + 3 - 20)
        player.runClientScript(
            DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT,
            (id shl 16) or OsrsUiWindowsPort.COSTUME_ITEMS,
            (id shl 16) or OsrsUiWindowsPort.COSTUME_SCROLLBAR,
            if (height > ITEMS_HEIGHT) height else 0,
        )
        // the title counts every set of the piece (the search only filters the list): complete sets / sets.
        val every = PohCostume.sets(box)
        val complete = every.count { s -> shown(s, stored).all { it in stored } }
        player.setComponentText(id, OsrsUiWindowsPort.COSTUME_TITLE, "${box.family.displayName} ($complete / ${every.size})")
    }

    /** Component -> (placed block, child offset). */
    private fun hit(player: Player, component: Int): Pair<Placed, Int>? {
        OsrsUiWindowsPort.COSTUME_KINDS.forEachIndexed { k, kind: CostumeKind ->
            if (component in kind.base until kind.end) {
                val index = (component - kind.base) / kind.size
                val offset = (component - kind.base) % kind.size
                val p = player.attr[PLACED]?.firstOrNull { it.kind == k && it.index == index } ?: return null
                return p to offset
            }
        }
        return null
    }

    fun isBlock(component: Int): Boolean = OsrsUiWindowsPort.COSTUME_KINDS.any { component in it.base until it.end }

    /** A click on a set's backing ("Set") or on a piece ("Take" op 1, "Examine" op 10 = [examine] true). */
    fun click(player: Player, component: Int, examine: Boolean) {
        val (placed, offset) = hit(player, component) ?: return
        val box = player.attr[BOX] ?: return
        if (offset >= 8) {
            val item = placed.shown.getOrNull(offset - 8) ?: return
            if (examine) {
                player.world.sendExamine(player, item, ExamineEntityType.ITEM)
                return
            }
            if (item in PohStorage.stored(player, box.family)) take(player, box, listOf(item))
        } else if (offset == 1 || offset == 2) {
            val stored = PohStorage.stored(player, box.family)
            take(player, box, placed.set.ids.filter { it in stored })
        }
    }

    private fun take(player: Player, box: PohCostume.Box, ids: List<Int>) {
        if (ids.isEmpty() || !mayUse(player)) return
        if (player.inventory.freeSlotCount < ids.size) {
            player.message("You don't have enough inventory space.")
            return
        }
        for (item in ids) if (PohStorage.take(player, box.family, item)) player.inventory.add(item)
        // [clientscript,poh_costumes_opgraphic] 3542: interface_select1 on op 1.
        player.playSound(Sfx.INTERFACE_SELECT1)
        draw(player)
    }

    /** "Store" on inventory slot [slot] of the side panel. */
    fun storeSlot(player: Player, slot: Int) {
        val item = player.inventory[slot] ?: return
        store(player, listOf(item.id), single = true)
    }

    /** "Deposit inventory": every carried piece of the box's sets. */
    fun depositAll(player: Player) {
        store(player, player.inventory.rawItems.filterNotNull().map { it.id }.distinct(), single = false)
    }

    private fun store(player: Player, items: List<Int>, single: Boolean) {
        val box = player.attr[BOX] ?: return
        if (player.attr[TEST] != true && (!PlayerHouse.ownsHouseAt(player) || box.family !in PohCostume.builtFamilies(player))) {
            player.message("You can only store items in your own costume room.")
            return
        }
        val sets = PohCostume.sets(box)
        val wanted = items.mapNotNull { id -> sets.firstOrNull { id in it.ids }?.let { id to it } }
        if (wanted.isEmpty()) {
            player.message(if (single) "You can't store that item here." else "You don't have any items that can be stored here.")
            return
        }
        // BUTLER-DMM-CHECK/08: bank-like safe store - no skulled player, nothing worth 20,000+ within 24 seconds of combat.
        if (BankSecurity.denyBank(player)) return
        val value = LootKeys.value(player.world, wanted.map { Item(it.first) })
        if (BankSecurity.blocksDeposit(player, value)) {
            player.message("You can't store items worth 20,000 coins or more so soon after combat.")
            return
        }
        var stored = 0
        var refusal: String? = null
        for ((id, set) in wanted) {
            if (id in PohStorage.stored(player, box.family)) continue
            val why = PohCostume.refusal(player, box, set)
            if (why != null) {
                refusal = why
                continue
            }
            if (PohStorage.storeFrom(player, box.family, id)) {
                stored++
            } else {
                refusal = "You can't store that item here."
            }
        }
        if (stored == 0) player.message(refusal ?: "You already have that item stored here.")
        else refusal?.let { player.message(it) }
        if (stored > 0) player.playSound(Sfx.INTERFACE_SELECT1)
        draw(player)
    }

    /** "Search": a text in the chatbox; an empty one shows every set again. */
    fun search(player: Player) {
        player.queue(TaskPriority.WEAK) {
            val typed = inputString("Search for an item:").trim()
            if (typed.isEmpty()) player.attr.remove(SEARCH) else player.attr[SEARCH] = typed
            if (isOpen(player)) draw(player)
        }
    }
}
