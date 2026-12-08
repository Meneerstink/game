package gg.rsmod.plugins.content.inter.bank

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE/11: the deposit box on the OSRS window bank_depositbox 192 (425x311, OsrsUiWindowsPort 192) in place of the
 * 667 window 11 when the cache has the port. OSRS builds the parts with [clientscript,bank_depositbox_init] 144 (osrs-dumps):
 * - the inventory 4 x 7 at 42 x 36 ([proc,bank_depositbox_update] 146): here the 667 grid (script 150 / 153) on the layer
 *   [OsrsUiWindowsPort.DEPOSIT_GRID] (162x248 = the same cells), so the client redraws it on every inventory change;
 * - the item ops by %depositbox_mode ([proc,bank_depositbox_drawslot] 172): the chosen quantity first, then Deposit-1 / -5 / -10 / -X /
 *   -All without it; in X mode "Deposit-<n>" first and all five after it ([gridOps]); ops 7 / 8 = the item's own Eat / Wear (78 client,
 *   SPELER-20261205-2/07, as on 11:17);
 * - the worn items ([proc,wear_initslot] / [proc,wear_updateslot] 546, boolean false): item, or the slot icon when empty; ops Remove /
 *   Bank / Examine;
 * - Deposit inventory / Deposit worn items / the third button (OSRS "Empty containers"; 78legacy has no looting bag: our beast of
 *   burden deposit, as 11:22 - keuze agent, kaart F); quantity buttons 1 / 5 / 10 / X / All ([proc,storage_main_create_quantitybutton]
 *   2004, red = chosen; X op 2 "Set custom quantity").
 * Every deposit goes through [Bank.deposit] / [Bank.depositInventory] / [Bank.depositEquipment] / [Bank.depositWorn] (the same checks
 * as before: skull / 20k after combat, loot keys, full bank).
 */
object DepositBoxOsrs {
    val iface: Int? get() = OsrsUiInterfaces.of(192)
    val ported: Boolean get() = iface != null

    private const val INVENTORY_INV = 93

    /** OSRS %depositbox_mode: 0 = 1, 1 = 5, 4 = 10, 3 = X, 2 = All (persistent, like OSRS's varbit). */
    val MODE = AttributeKey<Int>(persistenceKey = "depositbox_mode")
    /** OSRS %depositbox_requestedquantity (the X amount). */
    val REQUESTED = AttributeKey<Int>(persistenceKey = "depositbox_requestedquantity")

    const val MODE_ONE = 0
    const val MODE_FIVE = 1
    const val MODE_ALL = 2
    const val MODE_X = 3
    const val MODE_TEN = 4

    fun mode(p: Player): Int = ((p.attr[MODE] as Number?)?.toInt() ?: MODE_ONE).takeIf { it in MODE_ONE..MODE_TEN } ?: MODE_ONE

    fun requested(p: Player): Int = (p.attr[REQUESTED] as Number?)?.toInt() ?: 0

    /** [proc,bank_depositbox_drawslot] 172 for [mode] (empty ops are not set there; here the list is packed in the same order). */
    fun gridOps(mode: Int, requested: Int): List<String> {
        val all = listOf("Deposit-1", "Deposit-5", "Deposit-10", "Deposit-X", "Deposit-All")
        return when (mode) {
            MODE_FIVE -> listOf("Deposit-5") + (all - "Deposit-5")
            MODE_TEN -> listOf("Deposit-10") + (all - "Deposit-10")
            MODE_ALL -> listOf("Deposit-All") + (all - "Deposit-All")
            MODE_X -> listOf("Deposit-${maxOf(1, requested)}") + all
            else -> all
        }
    }

    /** The amount of grid op [label] (null = ask, Deposit-X), of [carried] in the inventory. */
    fun amountOf(label: String, carried: Int): Int? = when (label) {
        "Deposit-X" -> null
        "Deposit-All" -> carried
        else -> label.removePrefix("Deposit-").toIntOrNull()?.coerceAtMost(carried) ?: 0
    }

    /** Grid op index (1..6) of [opcode] (the 667 IF_BUTTON opcodes, [BankOptions.OP1]..). */
    fun optionOf(opcode: Int): Int = when (opcode) {
        BankOptions.OP1 -> 1
        BankOptions.OP2 -> 2
        BankOptions.OP3 -> 3
        BankOptions.OP4 -> 4
        BankOptions.OP5 -> 5
        BankOptions.OP6 -> 6
        BankOptions.OP10 -> 10
        else -> 0
    }

    fun isOpen(p: Player): Boolean = iface?.let { p.interfaces.isVisible(it) } == true

    /** Called by [Bank.openDepositBox] after its checks. */
    fun open(p: Player) {
        val id = iface ?: return
        p.openInterface(id, InterfaceDestination.MAIN_SCREEN)
        p.openInterface(Bank.INV_INTERFACE_ID, InterfaceDestination.TAB_AREA)
        for (c in listOf(OsrsUiWindowsPort.DEPOSIT_CLOSE, OsrsUiWindowsPort.DEPOSIT_INV_BUTTON, OsrsUiWindowsPort.DEPOSIT_WORN_BUTTON,
                OsrsUiWindowsPort.DEPOSIT_CONTAINERS_BUTTON) + OsrsUiWindowsPort.DEPOSIT_QUANTITY.keys) {
            p.setInterfaceEvents(id, c, -1..-1, if (c == 38) 0x6 else 0x2)
        }
        for (layer in OsrsUiWindowsPort.DEPOSIT_WORN.values) p.setInterfaceEvents(id, layer, -1..-1, 0xE)
        drawGrid(p)
        drawWorn(p)
    }

    /** The grid with the ops of the current mode, and the red quantity button. */
    fun drawGrid(p: Player) {
        val id = iface ?: return
        val ops = gridOps(mode(p), requested(p))
        p.runClientScript(150, (id shl 16) or OsrsUiWindowsPort.DEPOSIT_GRID, INVENTORY_INV, 4, 7, 0, -1, *ops.toTypedArray())
        p.setEvents(interfaceId = id, component = OsrsUiWindowsPort.DEPOSIT_GRID, to = 27, setting = Bank.DEPOSIT_BOX_EVENTS)
        val m = mode(p)
        OsrsUiWindowsPort.DEPOSIT_QUANTITY.forEach { (b, code) -> p.setComponentHidden(id, OsrsUiWindowsPort.depositQuantityOn(b), code != m) }
    }

    /** The worn slots: item + Remove / Bank / Examine, or the empty-slot icon without ops. */
    fun drawWorn(p: Player) {
        val id = iface ?: return
        val setOps = OsrsUiInterfaces.script(OsrsUiWindowsPort.SETOPS_SOURCE)
        OsrsUiWindowsPort.DEPOSIT_WORN.entries.forEachIndexed { k, (slot, layer) ->
            val item = p.equipment[slot]
            val itemComp = OsrsUiWindowsPort.depositWornItem(k)
            if (item != null) p.setComponentItem(id, itemComp, item.id, item.amount)
            p.setComponentHidden(id, itemComp, item == null)
            p.setComponentHidden(id, OsrsUiWindowsPort.depositWornIcon(k), item != null)
            if (setOps != null) {
                val ops = if (item == null) listOf("", "", "", "") else listOf("Remove", "Bank", "Examine", "")
                p.runClientScript(setOps, (id shl 16) or layer, ops[0], ops[1], ops[2], ops[3])
            }
            if (item != null) {
                val name = p.world.definitions.get(ItemDef::class.java, item.id).name
                p.runClientScript(OPBASE_SCRIPT, (id shl 16) or layer, "<col=ff9040>$name</col>")
            }
        }
    }

    /** After anything that can change the worn items while the box is open (also the bank side inventory's Wear). */
    fun refreshWornIfOpen(p: Player) {
        if (isOpen(p)) drawWorn(p)
    }

    fun clickButton(p: Player, component: Int, opcode: Int) {
        val option = optionOf(opcode)
        when (component) {
            OsrsUiWindowsPort.DEPOSIT_CLOSE -> iface?.let { p.closeInterface(it) }
            OsrsUiWindowsPort.DEPOSIT_INV_BUTTON -> Bank.depositInventory(p)
            OsrsUiWindowsPort.DEPOSIT_WORN_BUTTON -> { Bank.depositEquipment(p); drawWorn(p) }
            OsrsUiWindowsPort.DEPOSIT_CONTAINERS_BUTTON -> Bank.depositBeastOfBurden(p)
            in OsrsUiWindowsPort.DEPOSIT_QUANTITY.keys -> {
                BankOptions.click(p)
                val code = OsrsUiWindowsPort.DEPOSIT_QUANTITY.getValue(component)
                if (code == MODE_X && (option == 2 || requested(p) <= 0)) {
                    askRequested(p)
                    return
                }
                p.attr[MODE] = code
                drawGrid(p)
            }
            else -> {
                val k = OsrsUiWindowsPort.DEPOSIT_WORN.values.indexOf(component).takeIf { it >= 0 } ?: return
                val slot = OsrsUiWindowsPort.DEPOSIT_WORN.keys.elementAt(k)
                val item = p.equipment[slot] ?: return
                when (option) {
                    1 -> gg.rsmod.game.action.EquipAction.unequip(p, slot)
                    2 -> Bank.depositWorn(p, slot)
                    3 -> p.world.sendExamine(p, item.id, ExamineEntityType.ITEM)
                }
                drawWorn(p)
            }
        }
    }

    /** X: "Enter amount:" sets the X amount and selects X ([proc,storage_main_create_op_quantity_button]). */
    private fun askRequested(p: Player) {
        p.queue(TaskPriority.WEAK) {
            val input = inputInt(Bank.AMOUNT_PROMPT)
            if (input > 0 && isOpen(p)) {
                p.attr[REQUESTED] = input
                p.attr[MODE] = MODE_X
                drawGrid(p)
            }
        }
    }

    /** A grid op 1..6 / 10 on inventory [slot] (ops 7 / 8 go through [BankOptions.bankItemAction] in the plugin). */
    fun clickGrid(p: Player, slot: Int, opcode: Int) {
        val item = p.inventory[slot] ?: return
        val option = optionOf(opcode)
        if (option == 10) {
            p.world.sendExamine(p, item.id, ExamineEntityType.ITEM)
            return
        }
        val label = gridOps(mode(p), requested(p)).getOrNull(option - 1) ?: return
        val amount = amountOf(label, p.inventory.getItemCount(item.id))
        if (amount == null) {
            p.queue(TaskPriority.WEAK) {
                val input = inputInt(Bank.AMOUNT_PROMPT)
                // the box may have been closed meanwhile (an attack in a dangerous bank closes it, BankSecurity): no deposit then.
                if (input > 0 && isOpen(p)) {
                    p.attr[REQUESTED] = input
                    Bank.deposit(p, p.inventory, slot, input)
                    if (mode(p) == MODE_X && isOpen(p)) drawGrid(p)
                }
            }
            return
        }
        if (amount > 0) Bank.deposit(p, p.inventory, slot, amount)
    }
}
