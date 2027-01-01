package gg.rsmod.plugins.content.inter.slayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool as T
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.skills.slayer.SlayerRewards
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * N522 2e: the OSRS "Slayer Rewards" screen (interface [T.INTERFACE_ID], built by [T]) - Unlock, Extend and Buy as in OSRS
 * (RuneStar slayer_rewards_* scripts, OSRS dbtable 117); since 09-12 every Unlock/Extend of the server catalogue (SlayerRewards) is a box.
 * Since 09-12 (INTERFACES-OSRS-GROOTTE/26) the Tasks tab is OSRS slayer_rewards_tasks_draw too: Cancel, Block, Store/Unstore/Swap, View List
 * (the 667 assignment list) and the 7 block slots with Unblock, all through the confirm panel.
 *
 * Rules (slayer_rewards_unlock_confirm / script413): a locked reward shows options_radio_buttons 4 and "Unlock"; an unlocked one 6,
 * with "Disable" only when the reward can be switched off (dbtable column 5) - "Really disable it? You will not get your points
 * back."; every choice goes through the confirm panel ("Pay N points?").
 */
object SlayerRewardsUi {
    private const val EVENTS_OP1 = 0x2
    private const val EVENTS_BUY = 0x2 or 0x4 or 0x8 or 0x10 or 0x20 or (1 shl 10)

    const val TAB_UNLOCK = 0
    const val TAB_EXTEND = 1
    const val TAB_BUY = 2
    const val TAB_TASKS = 3

    private val TAB = AttributeKey<Int>()
    private val PENDING = AttributeKey<Pending>()

    /** What the confirm panel will do. */
    data class Pending(val kind: Kind, val index: Int, val cost: Int, val name: String? = null)

    enum class Kind { UNLOCK, DISABLE, EXTEND, DISABLE_EXTEND, EXTEND_ALL, CANCEL_TASK, BLOCK_TASK, STORE_TASK, UNBLOCK_TASK }

    /** OSRS slayer_get_cancel_cost (every master but Mortimer, whom this server does not have). */
    const val CANCEL_COST = 30

    /** Buy tab: [T.BUY] (the tool bakes the same list's menus). */
    private val BUY get() = T.BUY

    // ---- reward state ----
    /**
     * INTERFACES-OSRS-GROOTTE/42 (09-12): every box is one entry of the server catalogue [SlayerRewards] (the same rules as the chat menu:
     * cost, the Aviansie 60 Strength/Agility requirement, free re-toggle once paid). The tool bakes exactly that catalogue.
     */
    fun unlockOf(reward: T.Reward): SlayerRewards.Unlock =
        SlayerRewards.unlocks.first { it.name.equals(reward.name, ignoreCase = true) }

    fun extensionOf(extend: T.Extend): SlayerRewards.Extension =
        SlayerRewards.extensions.first { it.assignment.name == extend.assignment }

    fun unlocked(player: Player, reward: T.Reward): Boolean = SlayerRewards.enabled(player, unlockOf(reward))

    fun extended(player: Player, extend: T.Extend): Boolean = SlayerRewards.extended(player, extensionOf(extend))

    // ---- open / draw ----
    fun open(player: Player, tab: Int = TAB_UNLOCK, masterId: Int? = null) {
        if (masterId != null) player.attr[gg.rsmod.plugins.content.skills.slayer.SlayerBlocks.REWARD_MASTER] = masterId
        // INTERFACES-OSRS-GROOTTE/42 + 26 (09-12): every tab is in the window (no chat menu any more).
        player.openInterface(T.INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(T.INTERFACE_ID, gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE, -1..-1, EVENTS_OP1)
        T.TAB_NAMES.indices.forEach { player.setInterfaceEvents(T.INTERFACE_ID, T.TAB_FIRST + 2 * it, -1..-1, EVENTS_OP1) }
        (T.UNLOCKS.indices).forEach { i -> enableBox(player, T.UNLOCK_FIRST_BOX + i * T.BOX_STRIDE) }
        (T.EXTENDS.indices).forEach { i -> enableBox(player, T.EXTEND_FIRST_BOX + i * T.BOX_STRIDE) }
        player.setInterfaceEvents(T.INTERFACE_ID, T.EXTEND_BAR, -1..-1, EVENTS_OP1)
        BUY.indices.forEach { player.setInterfaceEvents(T.INTERFACE_ID, T.BUY_FIRST + it * 2, -1..-1, EVENTS_BUY) }
        player.setInterfaceEvents(T.INTERFACE_ID, T.CONFIRM_BACK, -1..-1, EVENTS_OP1)
        T.CONFIRM_OPS.indices.forEach { player.setInterfaceEvents(T.INTERFACE_ID, T.CONFIRM_OPS_FIRST + it, -1..-1, EVENTS_OP1) }
        taskOverlays().forEach { player.setInterfaceEvents(T.INTERFACE_ID, it, -1..-1, EVENTS_OP1) }
        player.attr.remove(PENDING)
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM, true)
        drawBuy(player)
        refresh(player)
        selectTab(player, tab)
    }

    private fun enableBox(player: Player, first: Int) {
        player.setInterfaceEvents(T.INTERFACE_ID, first + T.PART_UNLOCK_OP, -1..-1, EVENTS_OP1)
        player.setInterfaceEvents(T.INTERFACE_ID, first + T.PART_DISABLE_OP, -1..-1, EVENTS_OP1)
    }

    fun selectTab(player: Player, tab: Int) {
        player.attr[TAB] = tab
        T.TAB_NAMES.indices.forEach { player.setComponentSprite(T.INTERFACE_ID, T.TAB_FIRST + 2 * it, if (it == tab) T.TAB_ON else T.TAB_OFF) }
        player.setComponentHidden(T.INTERFACE_ID, T.UNLOCK_LAYER, tab != TAB_UNLOCK)
        player.setComponentHidden(T.INTERFACE_ID, T.EXTEND_LAYER, tab != TAB_EXTEND)
        player.setComponentHidden(T.INTERFACE_ID, T.BUY_LAYER, tab != TAB_BUY)
        player.setComponentHidden(T.INTERFACE_ID, T.TASKS_LAYER, tab != TAB_TASKS)
        if (tab == TAB_TASKS) drawTasks(player)
        val (scroll, scrollbar, height) =
            when (tab) {
                TAB_UNLOCK -> Triple(T.UNLOCK_SCROLL, T.UNLOCK_SCROLLBAR, unlockHeight)
                TAB_EXTEND -> Triple(T.EXTEND_SCROLL, T.EXTEND_SCROLLBAR, extendHeight)
                TAB_TASKS -> Triple(T.TASKS_FIRST + T.T_SCROLL, T.TASKS_FIRST + T.T_SCROLLBAR, T.BLOCK_LIST_HEIGHT)
                else -> Triple(T.BUY_SCROLL, T.BUY_SCROLLBAR, buyHeight)
            }
        player.runClientScript(
            gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT,
            (T.INTERFACE_ID shl 16) or scroll, (T.INTERFACE_ID shl 16) or scrollbar, height,
        )
    }

    /** Scroll heights: slayer_rewards_unlock_draw's total (0 when it fits, like if_setscrollsize(0, 0)). */
    private val unlockHeight: Int by lazy { contentHeight(T.UNLOCKS, T.CONTENT_HEIGHT) }
    private val extendHeight: Int by lazy { contentHeight(T.EXTENDS.map { it.reward }, T.EXTEND_SCROLL_HEIGHT) }
    private val buyHeight: Int get() = ((BUY.size + 4) / 5 * (32 + 35) - 35 + 15).let { if (it > T.CONTENT_HEIGHT) it else 0 }

    private fun contentHeight(rewards: List<T.Reward>, visible: Int): Int {
        // The tool baked the boxes with the cache's p11 metrics; the last box's bottom is the content height.
        val first = if (rewards === T.UNLOCKS) T.UNLOCK_FIRST_BOX else T.EXTEND_FIRST_BOX
        val heights = boxBottoms.getValue(first)
        return if (heights > visible) heights else 0
    }

    /** Bottom of the last box per list, filled by [bake] from the same arithmetic the tool used. */
    private val boxBottoms = HashMap<Int, Int>()

    /** Called once at plugin load with the cache's p11 metrics (so the server's scroll heights equal the baked layout). */
    fun bake(p11Lines: (String, Int) -> Int) {
        boxBottoms[T.UNLOCK_FIRST_BOX] = T.place(T.UNLOCKS, T.UNLOCK_FIRST_BOX, p11Lines).second
        boxBottoms[T.EXTEND_FIRST_BOX] = T.place(T.EXTENDS.map { it.reward }, T.EXTEND_FIRST_BOX, p11Lines).second
    }

    fun refresh(player: Player) {
        player.setComponentText(T.INTERFACE_ID, T.POINTS, "Reward points: ${"%,d".format(java.util.Locale.ENGLISH, player.getSlayerPointsCount())}")
        T.UNLOCKS.forEachIndexed { i, r -> drawBox(player, T.UNLOCK_FIRST_BOX + i * T.BOX_STRIDE, r, unlocked(player, r)) }
        T.EXTENDS.forEachIndexed { i, e -> drawBox(player, T.EXTEND_FIRST_BOX + i * T.BOX_STRIDE, e.reward, extended(player, e)) }
        drawExtendAll(player)
    }

    private fun drawBox(player: Player, first: Int, reward: T.Reward, unlocked: Boolean) {
        player.setComponentItem(T.INTERFACE_ID, first + T.PART_ICON, reward.icon, 1)
        player.setComponentSprite(T.INTERFACE_ID, first + T.PART_STATUS, if (unlocked) T.STATUS_UNLOCKED else T.STATUS_LOCKED)
        player.setComponentHidden(T.INTERFACE_ID, first + T.PART_UNLOCK_OP, unlocked)
        player.setComponentHidden(T.INTERFACE_ID, first + T.PART_DISABLE_OP, !(unlocked && reward.canDisable))
    }

    /** slayer_rewards_etcetera_draw: the remaining extensions, 5% off when more than one. */
    private fun remainingExtends(player: Player): Pair<Int, Int> {
        // INTERFACES-OSRS-GROOTTE/42: the same count and price as SlayerRewards.extendAll charges.
        val left = SlayerRewards.extensions.count { !SlayerRewards.extended(player, it) }
        return left to SlayerRewards.remainingCost(player)
    }

    private fun drawExtendAll(player: Player) {
        val (count, cost) = remainingExtends(player)
        val text =
            when {
                count > 1 && cost > 0 -> "Extend remaining $count tasks: ${"%,d".format(java.util.Locale.ENGLISH, cost)} points"
                count == 1 && cost > 0 -> "Extend remaining task: ${"%,d".format(java.util.Locale.ENGLISH, cost)} points"
                else -> "Nothing more to extend"
            }
        player.setComponentText(T.INTERFACE_ID, T.EXTEND_BAR_TEXT, if (count > 0 && cost > 0) "<col=ff981f>$text</col>" else "<col=7f4c0f>$text</col>")
    }

    // ---- Tasks tab (OSRS slayer_rewards_tasks_draw / _blocked_draw_all, INTERFACES-OSRS-GROOTTE/26) ----
    private fun c(part: Int) = T.TASKS_FIRST + part

    private fun rowFirst(row: Int) = c(T.T_ROW_FIRST) + row * 5

    /** The op overlays the client may click (all baked hidden; [drawTasks] shows the ones that apply). */
    fun taskOverlays(): List<Int> =
        listOf(c(T.T_CANCEL) + 2, c(T.T_BLOCK) + 2) + T.STORE_OPS.indices.map { c(T.T_STORE) + 2 + it } +
            (0 until T.BLOCK_ROWS).map { rowFirst(it) + 4 }

    private fun active(player: Player): Pair<String, Int>? {
        val task = player.getSlayerAssignment() ?: return null
        val amount = player.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] ?: 0
        return if (amount > 0) task.identifier to amount else null
    }

    /** Which row (0-6) shows block [k]: the quest point slots first, then the diary slot (7), then any row left (old saves). */
    fun blockRows(questSlots: Int, diary: Boolean, blocks: Int): List<Int> {
        val order = (0 until questSlots).toList() + (if (diary) listOf(6) else emptyList())
        val rest = (0 until T.BLOCK_ROWS).filter { it !in order }
        return (order + rest).take(blocks.coerceAtMost(T.BLOCK_ROWS))
    }

    private fun blockable(player: Player): Boolean {
        val task = player.getSlayerAssignment() ?: return false
        return active(player) != null && gg.rsmod.plugins.content.skills.slayer.SlayerBossTasks.current(player) == null &&
            task.identifier !in gg.rsmod.plugins.content.skills.slayer.SlayerBlocks.tasks(player, gg.rsmod.plugins.content.skills.slayer.SlayerBlocks.master(player))
    }

    private fun cost(points: Int) = if (points == 0) "<col=00ff00>(Free)</col>" else "<col=ff0000>($points points)</col>"

    private fun taskButton(player: Player, first: Int, label: String, op: Int) {
        player.setComponentText(T.INTERFACE_ID, first + 1, if (op >= 0) "<col=ff981f>$label</col>" else label)
        val overlays = if (first == c(T.T_STORE)) T.STORE_OPS.size else 1
        for (i in 0 until overlays) player.setComponentHidden(T.INTERFACE_ID, first + 2 + i, i != op)
    }

    fun drawTasks(player: Player) {
        val blocks = gg.rsmod.plugins.content.skills.slayer.SlayerBlocks
        val master = blocks.master(player)
        val storage = gg.rsmod.plugins.content.skills.slayer.SlayerStorage.unlocked(player)
        val last = if (storage) "You may also <col=ffffff>store</col> your current task for later."
        else "<col=ffffff>Neither</col> option will reset your current tally of completed Slayer tasks."
        player.setComponentText(
            T.INTERFACE_ID, T.TASKS_TEXT,
            "You may spend points to <col=ffffff>Cancel</col> or <col=ffffff>Block</col> your current task.<br>If you <col=ffffff>cancel</col> it, " +
                "you may be assigned that target again in future. ${cost(CANCEL_COST)}<br>If you <col=ffffff>block</col> it, you will not get that " +
                "assignment again. ${cost(blocks.cost(master))}<br>$last",
        )
        val current = active(player)
        val stored = gg.rsmod.plugins.content.skills.slayer.SlayerStorage.stored(player)
        player.setComponentText(T.INTERFACE_ID, c(T.T_CURRENT_TEXT), current?.let { "${it.second} x ${it.first}" } ?: "None")
        player.setComponentText(T.INTERFACE_ID, c(T.T_STORED_TEXT), stored?.let { "<col=ffffff>${it.second} x ${it.first}</col>" } ?: "No stored task")
        taskButton(player, c(T.T_CANCEL), "Cancel task", if (current != null) 0 else -1)
        taskButton(player, c(T.T_BLOCK), "Block task", if (blockable(player)) 0 else -1)
        val storeLabel = if (stored != null && current != null) "Swap task" else if (stored != null) "Unstore task" else "Store task"
        val storeOp = if (!storage) -1 else if (current != null && stored != null) 2 else if (current != null) 0 else if (stored != null) 1 else -1
        taskButton(player, c(T.T_STORE), storeLabel, storeOp)
        val list = blocks.tasks(player, master)
        val qp = gg.rsmod.plugins.content.quests.QuestStatus.points(player)
        val diary = blocks.diarySlot(player)
        val rows = blockRows(blocks.questSlots(player), diary, list.size)
        for (row in 0 until T.BLOCK_ROWS) {
            val k = rows.indexOf(row)
            val text = when {
                k >= 0 -> "<col=ffffff>${list[k]}</col>"
                row == 6 && !diary -> "<col=ff0000>You must complete the Lumbridge & Draynor<br>elite diary to use this slot.</col>"
                row < 6 && qp < 50 * (row + 1) -> "<col=ff0000>You need ${50 * (row + 1)} QP to use this slot.</col>"
                else -> "Empty"
            }
            player.setComponentText(T.INTERFACE_ID, rowFirst(row) + 1, text)
            player.setComponentText(T.INTERFACE_ID, rowFirst(row) + 3, if (k >= 0) "<col=ff981f>Unblock task</col>" else "Unblock task")
            player.setComponentHidden(T.INTERFACE_ID, rowFirst(row) + 4, k < 0)
        }
    }

    /** slayer_rewards_tasks_canceltask (1 cancel, 2 block, 10 store/swap, 11 unstore) and _unblocktask: the confirm panel. */
    private fun taskClick(player: Player, component: Int) {
        val current = active(player)
        val name = current?.first ?: ""
        val blocks = gg.rsmod.plugins.content.skills.slayer.SlayerBlocks
        when {
            component == c(T.T_CANCEL) + 2 && current != null -> showConfirm(
                player,
                "<u=ff981f>$name</u><br><br>Your current task will be cancelled. The Slayer Masters may assign this category to you again in future.<br><br>" +
                    "<col=ff0000>Cost: $CANCEL_COST points</col>",
                Pending(Kind.CANCEL_TASK, -1, CANCEL_COST, name), "Confirm",
            )
            component == c(T.T_BLOCK) + 2 && blockable(player) -> {
                val price = blocks.cost(blocks.master(player))
                showConfirm(
                    player,
                    "<u=ff981f>$name</u><br><br>Your current task will be cancelled, and the Slayer Masters will be blocked from assigning this category to you again." +
                        "<br><br><col=ff0000>Cost: $price points</col><br><br>If you unblock this creature in future, you will not get your points back.",
                    Pending(Kind.BLOCK_TASK, -1, price, name), "Confirm",
                )
            }
            component in c(T.T_STORE) + 2 until c(T.T_STORE) + 2 + T.STORE_OPS.size -> {
                val stored = gg.rsmod.plugins.content.skills.slayer.SlayerStorage.stored(player)
                val text = if (current == null && stored != null) {
                    "<u=ff981f>${stored.first}</u><br><br>Your stored task will become your active task. <br><br><col=ff0000>Cost: 0 points</col>"
                } else if (current != null) {
                    "<u=ff981f>$name</u><br><br>Your current task will be stored. You may unstore it if you do not have an active task, or swap it with any other " +
                        "active task you have currently. The Slayer Masters may assign this category to you again in future."
                } else return
                showConfirm(player, text, Pending(Kind.STORE_TASK, -1, 0, name), "Confirm")
            }
            else -> {
                val row = (0 until T.BLOCK_ROWS).firstOrNull { component == rowFirst(it) + 4 } ?: return
                val list = blocks.tasks(player, blocks.master(player))
                val k = blockRows(blocks.questSlots(player), blocks.diarySlot(player), list.size).indexOf(row)
                val task = list.getOrNull(k) ?: return
                showConfirm(
                    player,
                    "<u=ff981f>$task</u><br><br>Slayer Masters will once again be able to assign you this creature.<br><br>You will not get your points back.",
                    Pending(Kind.UNBLOCK_TASK, k, 0, task), "Confirm",
                )
            }
        }
    }

    /** The confirm of a Tasks-tab action; every check is made again here (a stale panel never pays twice or hits another task). */
    private fun confirmTask(player: Player, pending: Pending): Boolean {
        val current = active(player)?.first
        return when (pending.kind) {
            Kind.CANCEL_TASK -> current == pending.name && gg.rsmod.plugins.content.skills.slayer.SlayerTasks.cancel(player).also {
                if (!it) player.message("You need $CANCEL_COST points to cancel your current task.")
            }
            Kind.BLOCK_TASK -> current == pending.name && blockable(player) && gg.rsmod.plugins.content.skills.slayer.SlayerBlocks.blockCurrent(player).also {
                if (!it) player.message("You need a free block slot and ${pending.cost} points to block this task.")
            }
            Kind.STORE_TASK -> {
                val storage = gg.rsmod.plugins.content.skills.slayer.SlayerStorage
                if (!storage.unlocked(player)) false
                else if (current != null && storage.stored(player) == null) storage.store(player) else storage.retrieve(player)
            }
            Kind.UNBLOCK_TASK -> gg.rsmod.plugins.content.skills.slayer.SlayerBlocks.unblock(player, pending.index, pending.name ?: return false)
            else -> false
        }
    }

    private fun drawBuy(player: Player) {
        for (slot in 0 until T.BUY_SLOTS) {
            val item = BUY.getOrNull(slot)
            player.setComponentHidden(T.INTERFACE_ID, T.BUY_FIRST + slot * 2, item == null)
            player.setComponentHidden(T.INTERFACE_ID, T.BUY_FIRST + slot * 2 + 1, item == null)
            if (item == null) continue
            player.setComponentItem(T.INTERFACE_ID, T.BUY_FIRST + slot * 2, item.item, item.amount)
            player.setComponentText(T.INTERFACE_ID, T.BUY_FIRST + slot * 2 + 1, "%,d".format(java.util.Locale.ENGLISH, item.points))
        }
    }

    // ---- clicks ----
    /**
     * The menu entry (op1..op10) a 667 IF_BUTTON packet carries, by its opcode (data/packets.yml IfButtonMessage opcodes
     * 10,64,61,4,52,81,18,25,91,20; measured in the testclient 2026-11-05: op1 61, op2 64, op3 4, op4 52, op5 81, op10 25 - the
     * packet's option index is not the op number).
     */
    fun opOf(opcode: Int): Int =
        when (opcode) {
            61 -> 1
            64 -> 2
            4 -> 3
            52 -> 4
            81 -> 5
            25 -> 10
            else -> 0
        }

    fun button(player: Player, component: Int, option: Int) {
        when {
            component == gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE -> player.closeInterface(T.INTERFACE_ID)
            component in T.TAB_FIRST until T.TAB_FIRST + 2 * T.TAB_NAMES.size -> selectTab(player, (component - T.TAB_FIRST) / 2)
            component == T.EXTEND_BAR -> askExtendAll(player)
            component in T.BUY_FIRST until T.BUY_FIRST + 2 * T.BUY_SLOTS -> buy(player, (component - T.BUY_FIRST) / 2, option)
            component == T.CONFIRM_BACK -> back(player)
            component in T.CONFIRM_OPS_FIRST until T.CONFIRM_OPS_FIRST + T.CONFIRM_OPS.size -> confirm(player)
            component >= T.UNLOCK_FIRST_BOX && component < T.EXTEND_FIRST_BOX -> boxClick(player, (component - T.UNLOCK_FIRST_BOX) / T.BOX_STRIDE, extend = false)
            component >= T.EXTEND_FIRST_BOX && component < T.BOXES_END -> boxClick(player, (component - T.EXTEND_FIRST_BOX) / T.BOX_STRIDE, extend = true)
            component in taskOverlays() -> taskClick(player, component)
        }
    }

    private fun boxClick(player: Player, index: Int, extend: Boolean) {
        val reward = if (extend) T.EXTENDS[index].reward else T.UNLOCKS[index]
        val have = if (extend) extended(player, T.EXTENDS[index]) else unlocked(player, reward)
        val text: String
        val pending: Pending
        if (!have) {
            text = "<u=ff981f>${reward.name}</u><br><br>${reward.description}<br><br><col=ff0000>Pay ${"%,d".format(java.util.Locale.ENGLISH, reward.points)} points?</col>"
            pending = Pending(if (extend) Kind.EXTEND else Kind.UNLOCK, index, reward.points)
        } else if (reward.canDisable) {
            text = "<u=ff981f>${reward.name}</u><br><br>Really disable it?<br><br><col=ff0000>You will not get your points back.</col>"
            pending = Pending(if (extend) Kind.DISABLE_EXTEND else Kind.DISABLE, index, 0)
        } else {
            return
        }
        showConfirm(player, text, pending, if (pending.kind == Kind.DISABLE || pending.kind == Kind.DISABLE_EXTEND) "Disable" else "Unlock")
    }

    private fun askExtendAll(player: Player) {
        val (count, cost) = remainingExtends(player)
        if (count == 0 || cost == 0) return
        val text = "<u=ff981f>Extend everything</u><br><br>All task extensions will be unlocked. You can re-lock them individually later, but will not receive a refund.<br><br><col=ff0000>Pay $cost points?</col>"
        showConfirm(player, text, Pending(Kind.EXTEND_ALL, -1, cost), "Confirm")
    }

    /** slayer_rewards_buy_op Info: name, the OSRS description and the cost; only Back, moved to the middle (92, 165). */
    private fun showInfo(player: Player, item: T.BuyItem) {
        player.attr.remove(PENDING)
        val cost = if (item.amount > 1) "Cost: ${item.points} points for ${item.amount}" else "Cost: ${item.points} points each"
        player.setComponentText(T.INTERFACE_ID, T.CONFIRM_TEXT, "<u=ff981f>${item.name}</u><br><br>${item.info}<br><br>$cost")
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM_OK, true)
        player.setComponentPosition(T.INTERFACE_ID, T.CONFIRM_BACK, 92, 165)
        player.setComponentHidden(T.INTERFACE_ID, T.PANEL, true)
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM, false)
    }

    private fun showConfirm(player: Player, text: String, pending: Pending, op: String) {
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM_OK, false)
        player.setComponentPosition(T.INTERFACE_ID, T.CONFIRM_BACK, 33, 165)
        player.attr[PENDING] = pending
        player.setComponentText(T.INTERFACE_ID, T.CONFIRM_TEXT, text)
        T.CONFIRM_OPS.forEachIndexed { i, name -> player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM_OPS_FIRST + i, name != op) }
        player.setComponentHidden(T.INTERFACE_ID, T.PANEL, true)
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM, false)
    }

    private fun back(player: Player) {
        player.attr.remove(PENDING)
        player.setComponentHidden(T.INTERFACE_ID, T.CONFIRM, true)
        player.setComponentHidden(T.INTERFACE_ID, T.PANEL, false)
    }

    private fun confirm(player: Player) {
        val pending = player.attr[PENDING] ?: return back(player)
        player.attr.remove(PENDING)
        val alreadyApplied = when (pending.kind) {
            Kind.UNLOCK -> unlocked(player, T.UNLOCKS[pending.index])
            Kind.EXTEND -> extended(player, T.EXTENDS[pending.index])
            else -> false
        }
        if (alreadyApplied) return back(player)
        // INTERFACES-OSRS-GROOTTE/42: SlayerRewards pays and switches (rechecked here, so a stale or double confirm never charges twice).
        val done =
            when (pending.kind) {
                Kind.UNLOCK -> SlayerRewards.unlock(player, unlockOf(T.UNLOCKS[pending.index]))
                Kind.DISABLE -> SlayerRewards.disable(player, unlockOf(T.UNLOCKS[pending.index]))
                Kind.EXTEND -> SlayerRewards.extend(player, extensionOf(T.EXTENDS[pending.index]))
                Kind.DISABLE_EXTEND -> SlayerRewards.disableExtension(player, extensionOf(T.EXTENDS[pending.index]))
                Kind.EXTEND_ALL -> SlayerRewards.extendAll(player)
                Kind.CANCEL_TASK, Kind.BLOCK_TASK, Kind.STORE_TASK, Kind.UNBLOCK_TASK -> confirmTask(player, pending)
            }
        if (!done && (pending.kind == Kind.UNLOCK || pending.kind == Kind.EXTEND || pending.kind == Kind.EXTEND_ALL)) {
            player.message(
                if (player.getSlayerPointsCount() < pending.cost) "You need ${"%,d".format(java.util.Locale.ENGLISH, pending.cost)} points to unlock this."
                else "You do not meet the requirements for this reward.",
            )
        }
        back(player)
        refresh(player)
        if (player.attr[TAB] == TAB_TASKS) drawTasks(player)
    }

    /** Buy: op 1 Info, 2-5 Buy 1 / 5 / 10 / 50 (sets for the bolts and arrows), 10 Examine. */
    private fun buy(player: Player, slot: Int, option: Int) {
        val item = BUY.getOrNull(slot) ?: return
        val name = player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item.item).name
        when (option) {
            1 -> showInfo(player, item)
            10 -> player.message(player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item.item).examine ?: name)
            in 2..5 -> {
                if (item.item == gg.rsmod.plugins.api.cfg.Items.RUNE_POUCH && gg.rsmod.plugins.content.magic.RunePouch.ownsPouch(player)) {
                    player.message("You already own a rune pouch.")
                    return
                }
                if (item.singleOnly && option != 2) return
                // HANDIG-0101: one of each; what is in the sack is kept on the player.
                val sacks = gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
                val sanctifier = gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems.ASH_SANCTIFIER
                val same = when (item.item) {
                    sacks.HERB_SACK -> setOf(sacks.HERB_SACK, sacks.HERB_SACK_OPEN)
                    sanctifier -> setOf(sanctifier)
                    else -> emptySet()
                }
                gg.rsmod.plugins.content.mechanics.ownership.Possessions.whereOwned(player, same)?.let {
                    player.message("You already have one in $it.")
                    return
                }
                val herblore = gg.rsmod.plugins.content.mechanics.store.UsefulItems.HERB_SACK_HERBLORE
                if (item.item == sacks.HERB_SACK && player.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.HERBLORE) < herblore) {
                    player.message("You need a Herblore level of $herblore to buy a herb sack.")
                    return
                }
                val wanted = intArrayOf(1, 5, 10, 50)[option - 2]
                var bought = 0
                for (i in 0 until wanted) {
                    if (player.getSlayerPointsCount() < item.points) break
                    // The item first (all or nothing), then the points; a failed payment takes the item back.
                    if (player.inventory.add(item.item, item.amount, assureFullInsertion = true).hasFailed()) break
                    if (!player.subtractSlayerPoints(item.points)) {
                        player.inventory.remove(item.item, item.amount, assureFullRemoval = true)
                        break
                    }
                    bought++
                }
                if (bought == 0) {
                    player.message(if (player.getSlayerPointsCount() < item.points) "You need ${item.points} points to buy this." else "You don't have enough inventory space.")
                }
                refresh(player)
            }
        }
    }
}

/** The 667 assignment screen lives in slayer_rewards.plugin.kts; the script registers its opener here. */
object SlayerRewardsBridge {
    var openAssignment: ((Player) -> Unit)? = null
}
