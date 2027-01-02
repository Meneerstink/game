package gg.rsmod.plugins.content.inter.bank

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*
import java.lang.ref.WeakReference
import mu.KLogging

/**
 * @author Tom <rspsmods@gmail.com>
 *
 * E7 (owner 2026-10-03, "onze bank moet precies functioneren als osrs bank"): every component used below was read
 * from the revision-667 cache with `runInterfaceHookProbeTool layout|interface 762 / 763 / 11 / 667` and the CS2
 * scripts behind them (`disasm 1449 1465 1471 1472 2318 2319 150`), never assumed.
 */
class Bank {
    companion object : KLogging() {
        const val DEPOSIT_BOX_INTERFACE_ID = 11
        const val BANK_INTERFACE_ID = 762
        const val BANK_HELP_INTERFACE_ID = 767
        const val BANK_MAINTAB_COMPONENT = 93
        const val INV_INTERFACE_ID = 763
        const val INV_INTERFACE_CHILD = 0

        const val REARRANGE_MODE_VARP = 304
        const val WITHDRAW_AS_VARB = 115
        const val LAST_X_INPUT = 1249

        /** 762:17 op1 'Search'. */
        const val SEARCH_COMPONENT = 17

        /** 762:45 the title ('Bank of RuneScape'; CS2 1479 writes the search term into it). */
        const val TITLE_COMPONENT = 45

        /**
         * Varc 190 arms the search button: CS2 1449 binds 762:17's onVarcTransmit to script 1472 on varc 190, and 1472
         * only puts 'Search' + onOp 1471 back when varc 190 is true. 1471 (the click) clears it to 0, so the server has
         * to set it back to 1 after every click (void `armBankSearch`), otherwise the button goes dead after one use.
         */
        const val SEARCH_ARM_VARC = 190
        const val SEARCH_ARM_SCRIPT = 1472

        /**
         * CS2 1465 (bound by 1449 on varcs 192/1038 to the 762:21 layer) prints the bank space counters 762:29-32:
         * varc 1038 = slots used by free-to-play items, varc 192 = all slots used (members = 192 - 1038).
         */
        const val SPACE_USED_FREE_VARC = 1038
        const val SPACE_USED_TOTAL_VARC = 192

        /** 762:37 / 11:22 op1 'Deposit beast of burden inventory'. */
        const val DEPOSIT_BOB_COMPONENT = 37
        const val DEPOSIT_BOX_BOB_COMPONENT = 22

        /** 11:17 events: ops 1-6 + op10 (1150, Novite) + ops 7 / 8 (eat/drink, wear/wield - SPELER-20261205-2/07). */
        const val DEPOSIT_BOX_EVENTS = 1150 or 0x80 or 0x100
        const val SIDE_INVENTORY_EVENTS = 0x25047E or 0x80 or 0x100
        const val CONSUME_OPCODE = 18
        const val EQUIP_OPCODE = 10

        fun useInventoryItem(
            player: Player,
            slot: Int,
            opcode: Int,
        ): Boolean {
            if (opcode != CONSUME_OPCODE && opcode != EQUIP_OPCODE) return false
            val item = player.inventory[slot] ?: return true
            val menu = item.getDef(player.world.definitions).inventoryMenu
            val option = menu.getOrNull(if (opcode == CONSUME_OPCODE) 0 else 1)
            val allowed = when (opcode) {
                CONSUME_OPCODE -> option.equals("Eat", ignoreCase = true) || option.equals("Drink", ignoreCase = true)
                else -> option.equals("Wear", ignoreCase = true) || option.equals("Wield", ignoreCase = true)
            }
            if (!allowed) return true
            player.attr[INTERACTING_ITEM] = WeakReference(item)
            player.attr[INTERACTING_ITEM_ID] = item.id
            player.attr[INTERACTING_ITEM_SLOT] = slot
            if (opcode == CONSUME_OPCODE) player.world.plugins.executeItem(player, item.id, 1)
            else EquipAction.equip(player, item, slot)
            return true
        }

        /** 762:117 op1 'Show Equipment Stats' (icon 762:118). */
        const val EQUIPMENT_STATS_COMPONENT = 117
        const val EQUIPMENT_STATS_ICON_COMPONENT = 118

        /**
         * Varbit 8348 (varp 638): CS2 2318 (onOp of 762:117 and of 667:49) toggles it client-side and CS2 2319 then hides
         * the bank (762:0, 763:0) and shows the equipment screen (667:0, 763:1) - or the reverse. The server keeps it in
         * step: 1 while the equipment stats replace the bank, 0 whenever the bank is shown.
         */
        const val EQUIPMENT_VIEW_VARBIT = 8348
        const val EQUIPMENT_BONUS_INTERFACE_ID = 667
        const val EQUIPMENT_SIDE_INTERFACE_ID = 670

        /** 667:49 op1 'Show bank' ("Return to the bank"). */
        const val SHOW_BANK_COMPONENT = 49

        /** Same masks the equipment stats screen itself sends (ops 1, 9, 10). */
        private const val EQUIPMENT_SCREEN_EVENTS = 1538

        /** Source: OSRS Wiki, Bank (Withdraw-All but one). */
        const val ALL_BUT_ONE_MESSAGE = "You only have one of this item, so withdrawing all but one does nothing."

        /** Source: OSRS Wiki, Bank (stack limit). */
        const val FULL_STACK_MESSAGE = "You already have a full stack of that item in the bank."

        /** Source: Donors/void BankWithdraw.kt. */
        const val CANNOT_NOTE_MESSAGE = "This item cannot be withdrawn as a note."

        /** Source: Donors/void BankDeposit.kt. */
        const val EMPTY_INVENTORY_MESSAGE = "You have no items in your inventory to deposit."
        const val EMPTY_EQUIPMENT_MESSAGE = "You have no equipped items to deposit."
        const val EMPTY_FAMILIAR_MESSAGE = "Your familiar has no items to deposit."

        /** Same text the server's own familiar inventory window uses when no carrier is out. */
        const val NO_FAMILIAR_MESSAGE = "You don't have a familiar that can carry items."

        const val BANK_FULL_MESSAGE = "Bank full."

        /** Prompt of Withdraw-X / Deposit-X. OSRS: "Enter amount:". */
        const val AMOUNT_PROMPT = "Enter amount:"

        /**
         * Clean any empty slots in the bank. Shift tabs as needed.
         */
        fun cleanEmptySlots(player: Player) {
            var hasSeenItem = false
            for (index in player.bank.capacity - 1 downTo 0) {
                if (player.bank[index] == null) {
                    if (hasSeenItem) {
                        val tab = BankTabs.getCurrentTab(player, index)
                        if (tab != 0) {
                            BankTabs.updateTabSize(player, tab, delta = -1)
                        }
                    }
                } else {
                    hasSeenItem = true
                    player.bank[index]!!.removeAttr(ItemAttribute.BANK_TAB)
                }
            }

            player.bank.shift()
            BankTabs.shiftTabs(player)
        }

        fun depositInventory(player: Player) {
            depositAll(player, player.inventory, EMPTY_INVENTORY_MESSAGE)
        }

        fun depositEquipment(player: Player) {
            val equipment = player.equipment
            if (equipment.occupiedSlotCount == 0) {
                player.filterableMessage(EMPTY_EQUIPMENT_MESSAGE)
                return
            }
            for (index in 0 until equipment.capacity) {
                val item = equipment[index] ?: continue
                val result = depositInternal(player, equipment, index, item.amount)
                if (result.deposited > 0) {
                    EquipAction.onItemUnequip(player, item.id, index)
                }
                if (result.bankFull) {
                    break
                }
            }
        }

        /**
         * 762:37 / 11:22 'Deposit beast of burden inventory': everything the summoned beast of burden carries goes
         * straight to the bank.
         */
        fun depositBeastOfBurden(player: Player) {
            val container = gg.rsmod.plugins.content.skills.summoning.BeastOfBurden.activeContainer(player)
            if (container == null) {
                player.filterableMessage(NO_FAMILIAR_MESSAGE)
                return
            }
            depositAll(player, container, EMPTY_FAMILIAR_MESSAGE)
        }

        /**
         * Deposits every item of [from]. One "bank full" stops the whole run, so the message is shown once instead of
         * once per remaining item.
         */
        fun depositAll(
            player: Player,
            from: ItemContainer,
            emptyMessage: String,
        ) {
            if (from.occupiedSlotCount == 0) {
                player.filterableMessage(emptyMessage)
                return
            }
            for (index in 0 until from.capacity) {
                val item = from[index] ?: continue
                if (depositInternal(player, from, index, item.amount).bankFull) {
                    break
                }
            }
        }

        fun deposit(
            player: Player,
            from: ItemContainer,
            fromSlot: Int,
            amt: Int,
        ): Boolean = depositInternal(player, from, fromSlot, amt).success

        internal data class DepositResult(
            val deposited: Int,
            val success: Boolean,
            val bankFull: Boolean,
        )

        private fun depositInternal(
            player: Player,
            from: ItemContainer,
            fromSlot: Int,
            amt: Int,
        ): DepositResult {
            val to = player.bank
            val item = from[fromSlot] ?: return DepositResult(0, success = false, bankFull = false)
            if (amt <= 0) return DepositResult(0, success = false, bankFull = false)
            // OSRS Wiki Puzzle_box: bankable7=No (Gnome child, source20282).
            // Bank#Storage_limits supplies the standard non-bankable-item refusal.
            if (item.id == gg.rsmod.plugins.content.scrolls.ClueItems.local(20282)) {
                player.filterableMessage("A magical force prevents you from banking this item!")
                return DepositResult(0, success = false, bankFull = false)
            }
            // OSRS Wiki Mimic: this casket cannot be banked, including deposit-all/equipment.
            if (item.id == gg.rsmod.plugins.content.scrolls.ClueItems.local(23184)) {
                player.filterableMessage("A magical force prevents you from banking this item!")
                return DepositResult(0, success = false, bankFull = false)
            }
            // OSRS Wiki "Arceuus Library": "you cannot bank the books"; Book of Arcane Knowledge: bankable = No.
            if (gg.rsmod.plugins.content.areas.wilderness.MageArenaII.isRemains(item.id) ||
                gg.rsmod.plugins.content.areas.kourend.KourendItems.isLibraryItem(item.id)
            ) {
                player.filterableMessage("You can't bank this item.")
                return DepositResult(0, success = false, bankFull = false)
            }
            // Audit D-01: a loot key's loot lives with the key, so the key itself can't be banked.
            if (gg.rsmod.plugins.content.mechanics.pvp.LootKeys.isKey(item.id)) {
                player.filterableMessage("You can't bank a loot key. Open it at Skully instead.")
                return DepositResult(0, success = false, bankFull = false)
            }
            val amount = from.getItemCount(item.id).coerceAtMost(amt)
            val value = gg.rsmod.plugins.content.mechanics.pvp.LootKeys.value(player.world, listOf(Item(item.id, amount)))
            if (gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.blocksDeposit(player, value)) {
                player.filterableMessage("You can't deposit items worth 20,000 coins or more so soon after combat.")
                return DepositResult(0, success = false, bankFull = false)
            }
            // The bank always holds the unnoted form; a full stack of it takes nothing more (OSRS stack limit).
            val bankId = item.toUnnoted(player.world.definitions).id
            if (to.getItemCount(bankId) == Int.MAX_VALUE) {
                player.filterableMessage(FULL_STACK_MESSAGE)
                return DepositResult(0, success = false, bankFull = false)
            }
            val currentTab = BankTabs.selectedTab(player)

            var deposited = 0
            var transferFailed = false
            var bankFull = false
            while (deposited < amount && !transferFailed && !bankFull) {
                // One source slot at a time, the clicked one first: every item keeps its own charges (see [transfer]).
                val source =
                    ((fromSlot until from.capacity) + (0 until fromSlot)).firstOrNull { index ->
                        from[index]?.let { it.id == item.id && it.amount > 0 } == true
                    } ?: break
                val held = from[source]!!
                val slot = determineDepositSlot(player, held)
                if (slot == -1) {
                    bankFull = true
                } else {
                    val isEmptySlot = to[slot] == null
                    val copy = Item(held, amount - deposited)
                    val transfer =
                        from.transfer(
                            to,
                            item = copy,
                            fromSlot = source,
                            toSlot = slot,
                            note = false,
                            unnote = true,
                        )
                    if (transfer == null) {
                        transferFailed = true
                    } else {
                        deposited += transfer.completed
                        // Only a new stack that really landed in the free slot moves into the viewed tab.
                        if (currentTab > 0 && isEmptySlot && to[slot] != null) {
                            BankTabs.dropToTab(player, currentTab, slot)
                        }
                    }
                }
            }

            if (bankFull) {
                player.filterableMessage(BANK_FULL_MESSAGE)
            } else if (transferFailed && deposited > 0 && to.getItemCount(bankId) == Int.MAX_VALUE) {
                player.filterableMessage(FULL_STACK_MESSAGE)
            }
            if (deposited > 0) {
                refreshSpaceCounts(player)
                gg.rsmod.plugins.content.mechanics.ItemMoveSounds.bankDeposit(player)
            }

            return DepositResult(deposited, success = !transferFailed && !bankFull, bankFull = bankFull)
        }

        /**
         * Figures out the slot an item should be deposited to. The bank stacks the unnoted id, so a noted item looks
         * for its unnoted stack - it used to look for the noted id, miss the existing stack and treat the deposit as a
         * new slot, which with a tab selected moved an empty slot into that tab. An item with its own charges never joins a
         * stack: it takes a free slot.
         */
        internal fun determineDepositSlot(
            player: Player,
            item: Item,
        ): Int {
            // TIERS-2612: a full bank is full at the player's own bank size, also when the container behind it is larger.
            val free = if (player.bank.hasSpace) player.bank.nextFreeSlot else -1
            if (item.hasAnyAttr()) return free
            val bankId = item.toUnnoted(player.world.definitions).id
            return player.bank
                .indexOfFirst {
                    it != null && it.id == bankId && !it.hasAnyAttr() && it.amount < Int.MAX_VALUE
                }.takeUnless { it == -1 } ?: free
        }

        /** Discard only empty stacks from older saves, preserving the order and membership of real bank items. */
        fun migratePlaceholders(player: Player) {
            val bank = player.bank
            if ((0 until bank.capacity).none { bank[it]?.amount == 0 }) return
            // Work from the end so changing a tab's size cannot move an earlier slot to the wrong tab.
            for (slot in (0 until bank.capacity).reversed()) {
                val item = bank[slot]
                if (item != null && item.amount != 0) continue
                BankTabs.updateTabSize(player, BankTabs.getCurrentTab(player, slot), -1)
                if (item != null) bank[slot] = null
            }
            bank.shift()
            BankTabs.shiftTabs(player)
            BankTabs.viewTab(player, 0)
        }

        /** A bank slot just became empty: close the gap, shrink its tab (a tab that empties disappears) and recount the space. */
        private fun onSlotEmptied(
            player: Player,
            tab: Int,
        ) {
            player.bank.shift()
            if (tab != 0) {
                BankTabs.updateTabSize(player, tab, -1)
                if (BankTabs.getTabSize(player, tab) == 0) {
                    BankTabs.shiftTabs(player)
                    BankTabs.afterTabRemoved(player, tab)
                }
            }
            refreshSpaceCounts(player)
        }

        fun withdraw(
            player: Player,
            id: Int,
            amt: Int,
            fromSlot: Int,
            forceUnnoted: Boolean = false,
        ): Int {
            val from = player.bank
            val to = player.inventory

            /*
             * Withdraw-X resumes after an input dialog, by which time the bank may have shifted
             * (another withdrawal, tab move, deposit). Only act if the slot still holds the exact
             * item the click was made on; otherwise this withdrew a different item, or threw on an
             * empty slot.
             */
            if (fromSlot !in 0 until from.capacity) {
                player.bank.dirty = true
                return 0
            }
            val slotItem = from[fromSlot]
            if (slotItem == null || slotItem.id != id || amt <= 0 || slotItem.amount <= 0) {
                player.bank.dirty = true
                return 0
            }
            val tab = BankTabs.getCurrentTab(player, fromSlot)

            // Only the clicked slot: items with their own charges lie in a slot each, and one click used to mix them up.
            val amount = slotItem.amount.coerceAtMost(amt)
            // The POH demon butler always brings the item itself (forceUnnoted), whatever the bank's note setting.
            val note = !forceUnnoted && player.getVarp(WITHDRAW_AS_VARB) == 1
            // Stackable items need no note; only an unstackable item without a noted form is refused (and withdrawn as itself).
            if (note && !slotItem.getDef(player.world.definitions).stackable && slotItem.toNoted(player.world.definitions).id == slotItem.id) {
                player.filterableMessage(CANNOT_NOTE_MESSAGE)
            }

            val copy = Item(slotItem, amount)
            val withdrawn =
                from.transfer(to, item = copy, fromSlot = fromSlot, note = note, unnote = !note)?.completed ?: 0
            if (withdrawn > 0) {
                gg.rsmod.plugins.content.mechanics.ItemMoveSounds.takeOut(player)
                if (from[fromSlot] == null) {
                    onSlotEmptied(player, tab)
                }
            }

            if (withdrawn == 0) {
                player.filterableMessage("You don't have enough inventory space.")
            } else if (withdrawn != amount) {
                player.filterableMessage("You don't have enough inventory space to withdraw that many.")
            }
            return withdrawn
        }

        /** The withdraw amount of a bank item menu option (762:93), or null for an option that withdraws nothing. */
        fun withdrawAmount(
            player: Player,
            opcode: Int,
            stackAmount: Int,
        ): Int? =
            when (opcode) {
                61 -> 1 // op1 Withdraw-1
                64 -> 5 // op2 Withdraw-5
                4 -> 10 // op3 Withdraw-10
                52 -> player.getVarp(LAST_X_INPUT) // op4 Withdraw-<last X>
                81 -> -1 // op5 Withdraw-X
                91 -> stackAmount // op6 Withdraw-All
                18 -> stackAmount - 1 // op7 Withdraw-All but one
                else -> null
            }

        /** Bank spaces: 800 for a 78 Member and 78 Legendary, 516 (the 2011 bank) for everyone else (owner 2026-12-26). */
        const val MEMBER_SIZE = 800
        const val NORMAL_SIZE = 516

        /**
         * TIERS-2612: gives [player] the bank size of his tier and tells the client (CS2 1465 and 1665 count with it, BankSizeCacheTool).
         * Someone who holds more keeps every item; only a new stack has to wait for room.
         */
        fun applySize(player: Player) {
            val size = if (gg.rsmod.plugins.content.mechanics.membership.Membership.member(player)) MEMBER_SIZE else NORMAL_SIZE
            player.bank.slotLimit = size
            player.setVarc(gg.rsmod.game.tools.importer.BankSizeCacheTool.SIZE_VARC, size)
        }

        /**
         * Sends the bank space counters (varc 1038 free-to-play slots used, varc 192 all slots used) that CS2 1465 prints
         * on 762:29-32. They were never sent, so the bank always read 0 used.
         */
        fun refreshSpaceCounts(
            player: Player,
            force: Boolean = false,
        ) {
            val (free, total) = spaceCounts(player)
            if (force || player.getVarc(SPACE_USED_FREE_VARC) != free) {
                player.setVarc(SPACE_USED_FREE_VARC, free)
            }
            if (force || player.getVarc(SPACE_USED_TOTAL_VARC) != total) {
                player.setVarc(SPACE_USED_TOTAL_VARC, total)
            }
        }

        /** (free-to-play slots used, all slots used). */
        fun spaceCounts(player: Player): Pair<Int, Int> {
            val definitions = player.world.definitions
            var total = 0
            var free = 0
            for (index in 0 until player.bank.capacity) {
                val item = player.bank[index] ?: continue
                total++
                if (!item.getDef(definitions).members) {
                    free++
                }
            }
            return free to total
        }

        /** Re-arms the search button after a click (see [SEARCH_ARM_VARC]). */
        fun armSearch(player: Player) {
            player.setVarc(SEARCH_ARM_VARC, 1)
            player.runClientScript(SEARCH_ARM_SCRIPT)
        }

        fun open(player: Player) {
            if (gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.denyBank(player)) return
            if (gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.isHoldingTempGear(player)) {
                player.message("You can't access your bank while in a Practice PvP match.")
                return
            }
            /*
             * The PIN is asked for here rather than at each booth, chest and banker, so that every
             * way into the bank is behind it - including the ones added later.
             */
            if (BankPin.required(player)) {
                BankPin.request(player) { open(it) }
                return
            }
            applySize(player)
            // The bank is the visible screen again (CS2 2319 hides 762:0 while varbit 8348 is 1).
            player.setVarbit(EQUIPMENT_VIEW_VARBIT, 0)
            player.openInterface(BANK_INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
            player.openInterface(INV_INTERFACE_ID, InterfaceDestination.TAB_AREA)
            player.inventory.dirty = true
            player.bank.dirty = true
            player.setEvents(interfaceId = BANK_INTERFACE_ID, component = BANK_MAINTAB_COMPONENT, to = player.bank.capacity - 1, setting = 0x2804FE)
            player.setEvents(interfaceId = INV_INTERFACE_ID, to = 27, setting = SIDE_INVENTORY_EVENTS)

            /*
             * E7: 'Withdraw as: Note' and the rearrange mode are kept between visits (OSRS; void persists varp 115 and
             * 304). The note toggle used to be reset to Item on every open. 762:117/118 'Show Equipment Stats' is no
             * longer hidden - it now opens the equipment screen (see [showEquipmentStats]).
             */
            /*
             * BANK-ZOEK-NULL (05-12): ALWAYS send the viewed tab (varbit 4893 = tab + 1, 1 = main tab; donor Darkan
             * Bank.refreshViewingTab on every open). The search button's CS2 1471 sets 4893 to 0 on the CLIENT only (search
             * view); the server still held 1, so the old 'only when 0' check never resent it and the next open showed the
             * search view: '(no search entered)' / "(search: 'null')" over an empty bank. CS2 1479 also writes the search into
             * the title 762:45, so the plain title is put back too.
             */
            player.setVarbit(Varbits.RESET_BANK_TAB_VIEW_INDEX, 1)
            player.setComponentText(BANK_INTERFACE_ID, TITLE_COMPONENT, "Bank of RuneScape")
            armSearch(player)
            refreshSpaceCounts(player, force = true)
        }

        /**
         * 762:117 'Show Equipment Stats' (OSRS "Show worn items"): the equipment stats screen 667 with its own inventory
         * 670 replaces the bank, with 667:49 'Show bank' to come back ([showBank]). Varbit 4894 tells 667 it was opened
         * from the bank. Same mount as the equipment tab's own route (equipment_stats_interface.plugin.kts).
         */
        fun showEquipmentStats(player: Player) {
            if (!player.interfaces.isVisible(BANK_INTERFACE_ID)) return
            player.setVarbit(EQUIPMENT_VIEW_VARBIT, 1)
            player.openInterface(EQUIPMENT_BONUS_INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
            player.setVarbit(Varbits.IS_BANK_EQUIPMENT_INTERFACE, 1)
            player.openInterface(EQUIPMENT_SIDE_INTERFACE_ID, InterfaceDestination.TAB_AREA)
            player.setInterfaceEvents(EQUIPMENT_SIDE_INTERFACE_ID, 0, 0 until player.inventory.capacity, EQUIPMENT_SCREEN_EVENTS)
            player.setInterfaceEvents(EQUIPMENT_BONUS_INTERFACE_ID, 7, 0 until player.equipment.capacity, EQUIPMENT_SCREEN_EVENTS)
            player.refreshBonuses()
            player.equipment.dirty = true
            player.inventory.dirty = true
        }

        /** 667:49 'Show bank': only when the equipment screen was opened from the bank. */
        fun showBank(player: Player) {
            if (player.getVarbit(Varbits.IS_BANK_EQUIPMENT_INTERFACE) != 1) {
                // The client already toggled varbit 8348 locally; 1 keeps 667:0 shown (CS2 2319), and [open] resets it.
                player.setVarbit(EQUIPMENT_VIEW_VARBIT, 1)
                return
            }
            player.setVarbit(Varbits.IS_BANK_EQUIPMENT_INTERFACE, 0)
            open(player)
        }

        /** Whether [player] may use a deposit box here and now; he is told why not. */
        fun mayDeposit(player: Player): Boolean {
            if (gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.denyBank(player)) return false
            if (gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.denyRemoteBanking(player, gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.DEPOSIT_BOX_MESSAGE)) return false
            if (gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.isHoldingTempGear(player)) {
                player.message("You can't access your bank while in a Practice PvP match.")
                return false
            }
            return true
        }

        fun openDepositBox(player: Player) {
            if (!mayDeposit(player)) return
            player.openInterface(DEPOSIT_BOX_INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
            player.openInterface(INV_INTERFACE_ID, InterfaceDestination.TAB_AREA)
            /*
             * CS2 150 takes six ints (`disasm 150`: intArgCount=6) - component, inv, columns, rows, 0, -1 - then the
             * ops. The -1 was missing, so the client ran it with a 0 there. Options op1..op5 (Novite ButtonHandler 11:17).
             */
            player.runClientScript(
                150,
                DEPOSIT_BOX_INTERFACE_ID shl 16 or 17,
                93,
                6,
                5,
                0,
                -1,
                "Deposit-1",
                "Deposit-5",
                "Deposit-10",
                "Deposit-All",
                "Deposit-X",
            )
            // SPELER-20261205-2/07 (OSRS Update:Eating in the Bank: also "while the ... Deposit Box interfaces are open"): ops 7 / 8 =
            // the item's own Eat/Drink and Wear/Wield, added by the client to the native deposit grid.
            player.setEvents(interfaceId = DEPOSIT_BOX_INTERFACE_ID, component = 17, to = 27, setting = DEPOSIT_BOX_EVENTS)
        }

        /**
         * The deposit amount of a deposit-box item op (11:17, ops from [openDepositBox]): op4 is Deposit-All and op5
         * Deposit-X there. op4 used to deposit the last-X amount while the menu said "Deposit-All".
         */
        fun depositBoxAmount(
            opcode: Int,
            inventoryCount: Int,
        ): Int? =
            when (opcode) {
                61 -> 1
                64 -> 5
                4 -> 10
                52 -> inventoryCount // op4 Deposit-All
                81 -> -1 // op5 Deposit-X
                91 -> inventoryCount
                else -> null
            }

        /** The deposit amount of a bank side inventory op (763:0): op4 is Deposit-<last X>. */
        fun bankInventoryDepositAmount(
            player: Player,
            opcode: Int,
            inventoryCount: Int,
        ): Int? =
            when (opcode) {
                61 -> 1
                64 -> 5
                4 -> 10
                52 -> player.getVarp(LAST_X_INPUT)
                81 -> -1
                91 -> inventoryCount
                else -> null
            }

        fun swap(
            player: Player,
            from: Int,
            to: Int,
        ) {
            player.bank.swap(from, to)
        }

        /**
         * Inserts an item from one slot in the bank to another slot, adjusting tab sizes when necessary
         */
        fun tabSafeInsert(
            player: Player,
            from: Int,
            to: Int,
        ) {
            val targetTab = BankTabs.getCurrentTab(player, to)
            val sourceTab = BankTabs.getCurrentTab(player, from)
            player.bank.insert(from, to)
            if (targetTab != 0) {
                BankTabs.updateTabSize(player, targetTab, 1)
            }

            if (sourceTab != 0) {
                BankTabs.updateTabSize(player, sourceTab, -1)
                if (BankTabs.getTabSize(player, sourceTab) == 0) {
                    BankTabs.shiftTabs(player)
                }
            }
        }

        fun ItemContainer.insert(
            from: Int,
            to: Int,
        ) {
            // Never empty [from] before the target is known to exist: a full bank passed slot -2 here and the item was gone.
            if (to !in 0 until capacity) {
                logger.error("Bank insert from slot $from to slot $to refused: outside the bank of $capacity slots.")
                dirty = true
                return
            }
            val fromItem = this[from]!! // Shouldn't be null

            this[from] = null

            if (from < to) {
                for (i in from until to) {
                    this[i] = this[i + 1]
                }
            } else {
                for (i in from downTo to + 1) {
                    this[i] = this[i - 1]
                }
            }
            this[to] = fromItem
        }
    }
}
