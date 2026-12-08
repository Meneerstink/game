package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * Farming tool store ("Exchange" on every tool leprechaun).
 *
 * INTERFACES-OSRS-GROOTTE 04 (08-12): the OSRS window 'Amazing Farming Equipment Store' (OSRS 125 492x298 + side 126), ported by
 * OsrsInterfacePortTool 'osrsui' (ids in data/cfg/osrsui/interfaces.tsv; the stone buttons, texts and quantity buttons are the static
 * components of OsrsUiWindowsPort). Without that table (cache not applied) the old 667 window 125/126 is used ([legacy]).
 * Behaviour from Joshua-F/osrs-dumps: [proc,farming_tools_main_update] 1060 (name + "n/max" green 0x20df20 when stored, red 0xbb0000
 * when not; item 36x32; ops Remove / Remove-1,-5,-X,-All with the default quantity first; Examine), [proc,farming_tools_side_update]
 * 1062 (carried count; Store ...), [proc,storage_main_create_quantitybutton] 2004 (the selected quantity button red).
 * Keuze agent (kopje F INTERFACE): OSRS slot 'Bottomless bucket' holds our Scarecrow store (bottomless bucket and ultracompost do not
 * exist in this cache; ultracompost slot hidden); Plant Cure is stored like OSRS (new, persistent attribute).
 * Storage (unchanged): varbits 1435-1443/1778/1848 of the 667 cache (Void FarmingEquipmentStore.kt).
 */
object FarmingToolStore {
    /** Stored watering can: varbit 1 = empty can, 2..9 = can (1)..(8). */
    val WATERING_CANS: List<Int> = listOf(Items.WATERING_CAN, Items.WATERING_CAN_6797) + (5333..5340).toList()
    const val MAGIC_SECATEURS_VARBIT = 1848
    val PLANT_CURES = AttributeKey<Int>(persistenceKey = "farming_tools_plantcure")
    /** OSRS %farming_tools_selectedquantity: 0 = 1, 1 = 5, 2 = All, 3 = X. */
    val QUANTITY = AttributeKey<Int>(persistenceKey = "farming_tools_quantity")

    /** [osrs] = index in the OSRS window (main layer 8 + osrs, side layer 1 + osrs); [legacyStore]/[legacySide] = old 667 components. */
    class Tool(
        val osrs: Int, val mainName: String, val sideName: String, val limit: Int, val items: List<Int>,
        val varbit: Int = -1, val attr: AttributeKey<Int>? = null, val legacyStore: Int = -1, val legacySide: Int = -1,
    ) {
        fun stored(p: Player): Int = if (attr != null) p.attr[attr] ?: 0 else p.getVarbit(varbit)
        fun set(p: Player, v: Int) { if (attr != null) p.attr[attr] = v else p.setVarbit(varbit, v) }
        val multi get() = limit > 1
    }

    val TOOLS = listOf(
        Tool(0, "Farming rake", "Rake", 1, listOf(Items.RAKE), varbit = 1435, legacyStore = 21, legacySide = 4),
        Tool(1, "Seed dibber", "Dibber", 1, listOf(Items.SEED_DIBBER), varbit = 1436, legacyStore = 19, legacySide = 7),
        Tool(2, "Spade", "Spade", 1, listOf(Items.SPADE), varbit = 1437, legacyStore = 17, legacySide = 10),
        Tool(3, "Secateurs", "Secateurs", 1, listOf(Items.SECATEURS, Items.MAGIC_SECATEURS), varbit = 1438, legacyStore = 13, legacySide = 13),
        Tool(4, "Watering Can", "Watering Can", 1, WATERING_CANS, varbit = 1439, legacyStore = 11, legacySide = 16),
        Tool(5, "Gardening trowel", "Trowel", 1, listOf(Items.GARDENING_TROWEL), varbit = 1440, legacyStore = 15, legacySide = 19),
        Tool(6, "Plant Cure", "Plant Cure", 1000, listOf(Items.PLANT_CURE), attr = PLANT_CURES),
        Tool(7, "Scarecrow", "Scarecrow", 4, listOf(Items.SCARECROW), varbit = 1778, legacyStore = 9, legacySide = 25),
        Tool(8, "Empty buckets", "Buckets", 31, listOf(Items.BUCKET), varbit = 1441, legacyStore = 7, legacySide = 22),
        Tool(9, "Normal Compost", "Compost", 255, listOf(Items.COMPOST), varbit = 1442, legacyStore = 5, legacySide = 28),
        Tool(10, "Supercompost", "Supercompost", 255, listOf(Items.SUPERCOMPOST), varbit = 1443, legacyStore = 3, legacySide = 31),
    )
    /** OSRS slot 11 = Ultracompost: no such item here, hidden. */
    const val ULTRACOMPOST_SLOT = 11

    // ---- the ported window (OsrsUiWindowsPort numbering; data/cfg/osrsui/interfaces.tsv) ----
    val main: Int? get() = OsrsUiInterfaces.of(125)
    val side: Int? get() = OsrsUiInterfaces.of(126)
    private val setOpsScript: Int? get() = OsrsUiInterfaces.script(gg.rsmod.game.tools.importer.OsrsUiWindowsPort.SETOPS_SOURCE)
    val ported: Boolean get() = main != null && side != null && setOpsScript != null

    const val CLOSE = 34
    const val DEPOSIT_INVENTORY = 20
    /** Quantity button component -> OSRS quantity code (4 = "1" -> 0, 5 = "5" -> 1, 6 = "X" -> 3, 7 = "All" -> 2). */
    val QUANTITY_BUTTONS = mapOf(4 to 0, 5 to 1, 6 to 3, 7 to 2)
    private const val MAIN_FIRST = 35
    private const val SIDE_FIRST = 13
    private const val BUTTONS_FIRST = 181
    fun mainLayer(t: Tool) = 8 + t.osrs
    fun sideLayer(t: Tool) = 1 + t.osrs
    private fun mainChild(osrs: Int, k: Int) = MAIN_FIRST + 12 * osrs + 9 + k
    private fun sideChild(osrs: Int, k: Int) = SIDE_FIRST + 12 * osrs + 9 + k
    private fun onLayer(button: Int) = BUTTONS_FIRST + 21 * (button - 4) + 10

    /** Verbs in op order 1..4 for the selected quantity ([proc,farming_tools_main_update] switch). */
    fun order(quantity: Int): List<String> = when (quantity) {
        1 -> listOf("5", "1", "X", "All")
        3 -> listOf("X", "1", "5", "All")
        2 -> listOf("All", "1", "5", "X")
        else -> listOf("1", "5", "X", "All")
    }

    fun open(p: Player) {
        val m = main
        val s = side
        if (!ported || m == null || s == null) {
            p.openInterface(125, InterfaceDestination.MAIN_SCREEN)
            p.openInterface(126, InterfaceDestination.TAB_AREA)
            return
        }
        p.openInterface(m, InterfaceDestination.MAIN_SCREEN)
        p.openInterface(s, InterfaceDestination.TAB_AREA)
        val events = 0x2 or 0x4 or 0x8 or 0x10 or 0x400 // op 1-4 + op 10
        for (t in TOOLS) {
            p.setInterfaceEvents(m, mainLayer(t), -1..-1, events)
            p.setInterfaceEvents(s, sideLayer(t), -1..-1, events)
        }
        p.setComponentHidden(m, 8 + ULTRACOMPOST_SLOT, true)
        p.setComponentHidden(s, 1 + ULTRACOMPOST_SLOT, true)
        QUANTITY_BUTTONS.keys.forEach { p.setInterfaceEvents(m, it, -1..-1, 0x2) }
        p.setInterfaceEvents(m, DEPOSIT_INVENTORY, -1..-1, 0x2)
        p.setInterfaceEvents(m, CLOSE, -1..-1, 0x2)
        refresh(p, ops = true)
    }

    private fun itemName(p: Player, item: Int) = p.world.definitions.get(ItemDef::class.java, item).name

    /** The item a slot shows: the stored one (a full can, magic secateurs), else the first of the tool. */
    fun storedItem(p: Player, t: Tool): Int = when (t.varbit) {
        1439 -> canItem(t.stored(p).coerceAtLeast(1))
        1438 -> if (p.getVarbit(MAGIC_SECATEURS_VARBIT) == 1) Items.MAGIC_SECATEURS else Items.SECATEURS
        else -> t.items.first()
    }

    fun carried(p: Player, t: Tool): Int = t.items.sumOf { p.inventory.getItemCount(it) }

    fun carriedItem(p: Player, t: Tool): Int = t.items.firstOrNull { p.inventory.contains(it) } ?: t.items.first()

    fun refresh(p: Player, ops: Boolean = false) {
        val m = main ?: return
        val s = side ?: return
        val q = p.attr[QUANTITY] ?: 0
        for (t in TOOLS) {
            val stored = t.stored(p)
            val col = if (stored > 0) "20df20" else "bb0000"
            val item = storedItem(p, t)
            val name = if (t.varbit == 1439) itemName(p, item) else t.mainName
            p.setComponentText(m, mainChild(t.osrs, 0), "<col=$col>$name</col>")
            p.setComponentText(m, mainChild(t.osrs, 1), "<col=$col>$stored/${t.limit}</col>")
            p.setComponentItem(m, mainChild(t.osrs, 2), item, 1)
            val carried = carried(p, t)
            val sCol = if (carried > 0) "20df20" else "bb0000"
            val sItem = carriedItem(p, t)
            val sName = if (t.varbit == 1439) itemName(p, sItem) else t.sideName
            p.setComponentText(s, sideChild(t.osrs, 0), "<col=$sCol>$sName</col>")
            p.setComponentText(s, sideChild(t.osrs, 1), "<col=$sCol>$carried</col>")
            p.setComponentItem(s, sideChild(t.osrs, 2), sItem, 1)
            if (ops) {
                p.runClientScript(OPBASE_SCRIPT, (m shl 16) or mainLayer(t), "<col=ff9040>${itemName(p, item)}</col>")
                p.runClientScript(OPBASE_SCRIPT, (s shl 16) or sideLayer(t), "<col=ff9040>${itemName(p, sItem)}</col>")
                val script = setOpsScript ?: continue
                val mainOps = if (t.multi) order(q).map { "Remove-$it" } else listOf("Remove", "", "", "")
                val sideOps = if (t.multi) order(q).map { "Store-$it" } else listOf("Store", "", "", "")
                p.runClientScript(script, (m shl 16) or mainLayer(t), mainOps[0], mainOps[1], mainOps[2], mainOps[3])
                p.runClientScript(script, (s shl 16) or sideLayer(t), sideOps[0], sideOps[1], sideOps[2], sideOps[3])
            }
        }
        QUANTITY_BUTTONS.forEach { (button, code) -> p.setComponentHidden(m, onLayer(button), code != q) }
    }

    /** A click on the ported window; [option] = op 1..10 (SlayerRewardsUi.opOf). */
    fun clickMain(p: Player, component: Int, option: Int) {
        when (component) {
            CLOSE -> { p.closeInterface(main ?: return); return }
            DEPOSIT_INVENTORY -> { TOOLS.forEach { t -> store(p, t, Int.MAX_VALUE, quiet = true) }; refresh(p); return }
            in QUANTITY_BUTTONS.keys -> { p.attr[QUANTITY] = QUANTITY_BUTTONS.getValue(component); refresh(p, ops = true); return }
        }
        val t = TOOLS.firstOrNull { mainLayer(it) == component } ?: return
        if (option == 10) { examine(p, storedItem(p, t)); return }
        amount(p, t, option) { withdraw(p, t, it) }
    }

    fun clickSide(p: Player, component: Int, option: Int) {
        val t = TOOLS.firstOrNull { sideLayer(it) == component } ?: return
        if (option == 10) { examine(p, carriedItem(p, t)); return }
        amount(p, t, option) { store(p, t, it) }
    }

    private fun examine(p: Player, item: Int) {
        p.world.definitions.get(ItemDef::class.java, item).examine?.takeIf { it.isNotBlank() }?.let { p.message(it) }
    }

    /** op 1..4 -> the verb of that slot for the selected quantity; X asks (ROOT_CAUSES 92: a WEAK task with the window open). */
    private fun amount(p: Player, t: Tool, option: Int, act: (Int) -> Unit) {
        if (option !in 1..4) return
        if (!t.multi) { if (option == 1) act(1); return }
        when (order(p.attr[QUANTITY] ?: 0)[option - 1]) {
            "1" -> act(1)
            "5" -> act(5)
            "All" -> act(Int.MAX_VALUE)
            "X" -> p.queue(TaskPriority.WEAK) { val n = inputInt("Enter amount:"); if (n > 0) { act(n); refresh(p) } }
        }
        refresh(p)
    }

    fun canValue(itemId: Int): Int = if (itemId in 5333..5340) itemId - 5333 + 2 else 1

    fun canItem(value: Int): Int = if (value >= 2) 5333 + value - 2 else Items.WATERING_CAN

    fun withdraw(p: Player, t: Tool, requested: Int) {
        val stored = t.stored(p)
        if (stored == 0 || requested <= 0) return
        if (p.inventory.isFull) {
            p.message("You don't have room to hold that.")
            return
        }
        when (t.varbit) {
            1439 -> if (p.inventory.add(canItem(stored)).hasSucceeded()) t.set(p, 0)
            1438 -> {
                val item = if (p.getVarbit(MAGIC_SECATEURS_VARBIT) == 1) Items.MAGIC_SECATEURS else Items.SECATEURS
                if (p.inventory.add(item).hasSucceeded()) {
                    t.set(p, 0)
                    p.setVarbit(MAGIC_SECATEURS_VARBIT, 0)
                }
            }
            else -> {
                val amount = minOf(requested, stored, p.inventory.freeSlotCount)
                val added = p.inventory.add(t.items.first(), amount).completed
                t.set(p, stored - added)
            }
        }
    }

    fun store(p: Player, t: Tool, requested: Int, quiet: Boolean = false) {
        val stored = t.stored(p)
        if (requested <= 0) return
        val item = t.items.firstOrNull { p.inventory.contains(it) }
        if (item == null) {
            if (!quiet) p.message("You haven't got a ${itemName(p, t.items.first()).lowercase()} to store.")
            return
        }
        if (stored >= t.limit) {
            if (!quiet) p.message(
                when (t.varbit) {
                    1441 -> "You cannot store more than ${t.limit} buckets in here."
                    1778 -> "You cannot store more than ${t.limit} scarecrows in here."
                    1442 -> "You cannot store that much compost in here."
                    1443 -> "You cannot store that much supercompost in here."
                    1438 -> "You cannot store more than one pair of secateurs in here."
                    -1 -> "You cannot store any more ${itemName(p, t.items.first()).lowercase()}s in here."
                    else -> "You cannot store more than one ${itemName(p, t.items.first()).lowercase()} in here."
                },
            )
            return
        }
        when (t.varbit) {
            1439 -> {
                // The fullest can goes in first.
                val can = t.items.filter { p.inventory.contains(it) }.maxByOrNull(::canValue)!!
                if (p.inventory.remove(can).hasSucceeded()) t.set(p, canValue(can))
            }
            1438 -> {
                val pair = if (p.inventory.contains(Items.MAGIC_SECATEURS)) Items.MAGIC_SECATEURS else Items.SECATEURS
                if (p.inventory.remove(pair).hasSucceeded()) {
                    t.set(p, 1)
                    p.setVarbit(MAGIC_SECATEURS_VARBIT, if (pair == Items.MAGIC_SECATEURS) 1 else 0)
                }
            }
            else -> {
                val amount = minOf(requested, t.limit - stored, p.inventory.getItemCount(item))
                val removed = p.inventory.remove(item, amount).completed
                t.set(p, stored + removed)
            }
        }
    }
}
