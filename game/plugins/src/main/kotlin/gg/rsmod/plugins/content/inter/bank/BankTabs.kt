package gg.rsmod.plugins.content.inter.bank

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.inter.bank.Bank.Companion.insert
import gg.rsmod.plugins.content.inter.bank.Bank.Companion.swap
import gg.rsmod.plugins.content.inter.bank.Bank.Companion.tabSafeInsert
import mu.KLogging

/**
 * @author bmyte <bmytescape@gmail.com>
 */
class BankTabs {
    companion object : KLogging() {
        const val SELECTED_TAB_VARBIT = 4893
        const val BANK_TAB_ROOT_VARBIT = 4884
        const val MAX_BANK_TABS = 8

        private fun isTabUnlocked(
            player: Player,
            tab: Int,
        ) = tab <= numTabsUnlocked(player)

        fun viewTab(
            player: Player,
            tab: Int,
        ) {
            if (isTabUnlocked(player, tab)) {
                player.setVarbit(SELECTED_TAB_VARBIT, tab + 1)
            }
        }

        /**
         * Tab 'Collapse' (762:46-60 op2): the tab's items move, in order, to the end of the bank - the main tab - and the
         * tab disappears. This used to insert each item before the last occupied slot, which with an empty main tab is a
         * slot of the last tab itself: the items went round in circles (collapsing the last tab did nothing) or landed
         * in another tab.
         */
        fun collapseTab(
            player: Player,
            tab: Int,
        ) {
            if (tab <= 0 || tab > MAX_BANK_TABS || getTabSize(player, tab) == 0) {
                return
            }
            val bank = player.bank
            val range = tabIndices(player, tab)
            val count = range.count()
            val lastOccupied = bank.nextFreeSlot.let { if (it == -1) bank.capacity else it } - 1
            val moved = range.map { bank[it] }
            // Close the gap the tab leaves, then put its items after everything else.
            for (i in range.first..lastOccupied - count) {
                bank[i] = bank[i + count]
            }
            moved.forEachIndexed { index, item -> bank[lastOccupied - count + 1 + index] = item }
            setTabSize(player, tab, 0)
            shiftTabs(player)
            viewTab(player, 0)
        }

        /**
         * After [removedTab] emptied and [shiftTabs] closed the gap: the viewed tab follows (viewing the removed tab
         * shows the whole bank, a later tab moved one place left).
         */
        fun afterTabRemoved(
            player: Player,
            removedTab: Int,
        ) {
            val selected = selectedTab(player)
            if (selected == removedTab) {
                viewTab(player, 0)
            } else if (selected > removedTab) {
                viewTab(player, selected - 1)
            }
        }

        /**
         * Returns the range of slots that fall within this tab
         */
        fun tabIndices(
            player: Player,
            tab: Int,
        ): IntRange {
            return if (tab == 0) {
                (1..MAX_BANK_TABS).sumOf { getTabSize(player, it) } until player.bank.capacity
            } else {
                val start = (1 until tab).sumOf { getTabSize(player, it) }
                val end = start + getTabSize(player, tab)
                start until end
            }
        }

        /**
         * Handles the dropping of items into the specified tab of the player's [Bank] from a source slot.
         */
        fun dropToTab(
            player: Player,
            dstTab: Int,
            srcSlot: Int,
        ) {
            val bank = player.bank
            if (srcSlot !in 0 until bank.capacity || bank[srcSlot] == null) {
                bank.dirty = true
                return
            }
            val curTab = getCurrentTab(player, srcSlot)
            // Only an existing tab or the first free one ('+'): a higher tab number would leave empty tabs in between.
            val newTab = numTabsUnlocked(player) + 1
            if (dstTab < 0 || dstTab > MAX_BANK_TABS || (dstTab > 0 && getTabSize(player, dstTab) == 0 && dstTab != newTab)) {
                bank.dirty = true
                return
            }

            if (dstTab != curTab) {
                if (dstTab == 0) { // add to main tab
                    val to = bank.nextFreeSlot.let { if (it == -1) bank.capacity else it } - 1 // the last item; a full bank has no free slot
                    bank.insert(srcSlot, to)
                    updateTabSize(player, curTab, -1)
                    if (getTabSize(player, curTab) == 0) {
                        shiftTabs(player)
                        viewTab(player, 0)
                    }
                } else if (getTabSize(player, dstTab) == 0) { // create a new tab
                    val to = tabIndices(player, 0).first
                    // The new tab is the slot just before the main tab: the main tab itself stays where it is.
                    bank.insert(srcSlot, if (curTab == 0) to else to - 1)
                    updateTabSize(player, curTab, -1)
                    updateTabSize(player, dstTab, 1)
                    if (curTab != 0 && getTabSize(player, curTab) == 0) {
                        shiftTabs(player)
                    }
                } else { // add to existing tab
                    val to = tabIndices(player, dstTab).last
                    tabSafeInsert(player, srcSlot, to)
                    if (to < srcSlot) {
                        swap(player, to, to + 1) // inserting put it in the second-to-last slot of the target tab
                    }
                }
            }
        }

        /**
         * Determines the tab a given slot falls into based on
         * associative varbit analysis.
         *
         * @param player
         * The acting [Player] whose [Bank] tabs are to be checked
         *
         * @param slot
         * The associated slot for a given [Item] within the player's [Bank]
         *
         * @return -> Int
         * The tab which the specified [slot] resides
         */
        fun getCurrentTab(
            player: Player,
            slot: Int,
        ): Int {
            var current = 0
            for (tab in 1..MAX_BANK_TABS) {
                current += player.getVarbit(BANK_TAB_ROOT_VARBIT + tab)
                if (slot < current) {
                    return tab
                }
            }
            return 0
        }

        fun getTabSize(
            player: Player,
            tab: Int,
        ) = player.getVarbit(BANK_TAB_ROOT_VARBIT + tab)

        /**
         * Tabulates the number of tabs the [player] is currently using
         * based off associative varbit analysis.
         *
         * @param player
         * The acting [Player] to get the number of in-use tabs for
         *
         * @return -> Int
         * The number of tabs the player has in-use/unlocked
         */
        fun numTabsUnlocked(player: Player): Int {
            var tabsUnlocked = 0
            for (tab in 1..MAX_BANK_TABS) {
                if (player.getVarbit(BANK_TAB_ROOT_VARBIT + tab) > 0) {
                    tabsUnlocked++
                }
            }
            return tabsUnlocked
        }

        /**
         * Removes any empty tabs
         */
        fun shiftTabs(player: Player) {
            val tabSizes =
                (1..MAX_BANK_TABS)
                    .map { getTabSize(player, it) }
                    .dropLastWhile { it == 0 }

            for (tabIndex in tabSizes.indices.reversed()) {
                val tabSize = tabSizes[tabIndex]
                if (tabSize == 0) {
                    for (tab in (tabIndex until tabSizes.size - 1).map { it + 1 }) {
                        setTabSize(player, tab, getTabSize(player, tab + 1))
                    }
                    setTabSize(player, tabSizes.size, 0)
                }
            }
        }

        /**
         * Updates the size of a tab, by adding the passed delta argument
         */
        fun updateTabSize(
            player: Player,
            tab: Int,
            delta: Int,
        ): Boolean {
            if (tab == 0) {
                return true
            }
            val newValue = player.getVarbit(BANK_TAB_ROOT_VARBIT + tab) + delta
            if (newValue < 0) {
                Bank.logger.error("Illegal new tab size of $newValue for tab [$tab] of player [${player.username}]")
                return false
            }
            player.setVarbit(BANK_TAB_ROOT_VARBIT + tab, newValue)
            return true
        }

        /**
         * Directly sets the size of a tab with the passed newValue argument
         */
        fun setTabSize(
            player: Player,
            tab: Int,
            newValue: Int,
        ) {
            player.setVarbit(BANK_TAB_ROOT_VARBIT + tab, newValue)
        }

        /** `::emptybank confirm`: every item gone, no tabs left, the main tab in view. */
        fun empty(player: Player) {
            player.bank.removeAll()
            for (tab in 1..MAX_BANK_TABS) player.setVarbit(BANK_TAB_ROOT_VARBIT + tab, 0)
            player.setVarbit(SELECTED_TAB_VARBIT, 1)
        }

        fun selectedTab(player: Player) = player.getVarbit(SELECTED_TAB_VARBIT) - 1
    }
}
