package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.QueueTaskSet
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import java.lang.ref.WeakReference

/**
 * N11/07 + DUPE-ECONOMIE-GEREEDSCHAP (nachtrun 05-12): `optprobe <teamtestbot> [woorden] [vanaf-id]` = the break bot for item options
 * that turn an item into other items (default: Dismantle, Revert, Uncharge, Swap, Split, Disassemble).
 * For every item definition whose inventory menu has such
 * an option: the bot is emptied, gets ONE of the item in slot 0, the option runs through the same entry the OpHeld handlers use
 * (PluginRepository.executeItem with the interacting-item attributes), up to 3 dialogues are answered with option 1 ("Yes"/continue),
 * and after 8 ticks every item of the bot (inventory + equipment + bank) is valued at the house/GE price (cache value as fallback).
 *   '[optprobe] NOOP|OK|DUPE|MEER|MINDER|FOUT <id> <name> <option> waarde a->b items ...' per item, 'EINDE n items: ...' at the end.
 * DUPE = a tradeable item gives more than it is worth (red in the night run, nacht_breekbots.sh); MEER = the same for an untradeable
 * item (valued at its cache price: a note, 05-12 all 77 were ornament kits / charges, checked against the Wiki); MINDER = the
 * item is worth clearly more than what came back (item loss, or lost charges by design). Test server + team bots only.
 */
gg.rsmod.game.CommandServerCommands.handlers["optprobe"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "optprobe: test server only"
    } else if (p == null || !p.username.lowercase().startsWith("teamtest")) {
        "usage: optprobe <teamtest bot> (online) [dismantle,revert,uncharge,swap,split,disassemble] [from-id]"
    } else {
        val defs = w.definitions
        val words = (a.getOrNull(1) ?: "dismantle,revert,uncharge,swap,split,disassemble").lowercase().split(',').filter { it.isNotBlank() }
        val from = a.getOrNull(2)?.toIntOrNull() ?: 0
        val ge = w.getService(GrandExchangeService::class.java)
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[optprobe] $s" }
        // Pawn.queues is internal to the game module; the probe answers dialogues through it like a client's resume packet.
        val queues = gg.rsmod.game.model.entity.Pawn::class.java.methods.first { it.name.startsWith("getQueues") }.invoke(p) as QueueTaskSet
        val queueField = QueueTaskSet::class.java.getDeclaredField("queue").apply { isAccessible = true }
        fun awaiting(): Boolean = (queueField.get(queues) as Collection<*>).any { (it as QueueTask).awaitingReturnValue }

        val targets = ArrayList<Pair<Int, Int>>() // item id to option (1-based)
        for (id in from until 70000) {
            val d = runCatching { Item(id, 1).getDef(defs) }.getOrNull() ?: continue
            if (d.noted || d.name.isBlank() || d.name.equals("null", true)) continue
            d.inventoryMenu.forEachIndexed { index, option ->
                if (option != null && words.any { option.lowercase().startsWith(it) }) targets += id to index + 1
            }
        }
        fun unnoted(id: Int): Int = runCatching { Item(id, 1).toUnnoted(defs).id }.getOrDefault(id)
        fun price(id: Int): Long =
            if (id == 995) 1L else (ge?.housePrice(id)?.toLong() ?: runCatching { Item(id, 1).getDef(defs).cost.toLong() }.getOrDefault(0L)).coerceAtLeast(0L)
        fun wealth(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null && it.amount > 0) m.merge(unnoted(it.id), it.amount.toLong(), Long::plus) }
            return m
        }
        fun value(m: Map<Int, Long>): Long = m.entries.sumOf { price(it.key) * it.value }
        fun items(m: Map<Int, Long>): String = m.entries.joinToString(",") { "${it.key}x${it.value}" }.ifEmpty { "-" }

        w.queue {
            val counts = LinkedHashMap<String, Int>()
            log("START ${targets.size} items met ${words.joinToString("/")} vanaf id $from")
            for ((id, opt) in targets) {
                val name = runCatching { Item(id, 1).getDef(defs).name }.getOrDefault("?")
                val option = runCatching { Item(id, 1).getDef(defs).inventoryMenu[opt - 1] }.getOrNull() ?: "?"
                var verdict: String
                var detail: String
                try {
                    queues.terminateTasks(keepPersistent = false)
                    p.interfaces.closeModal()
                    p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
                    if (p.tile.regionId != 12854) p.moveTo(Tile(3212, 3428, 0))
                    p.inventory.add(Item(id, 1), beginSlot = 0)
                    val before = wealth()
                    val item = p.inventory[0]
                    p.attr[INTERACTING_ITEM] = WeakReference(item)
                    p.attr[INTERACTING_ITEM_ID] = id
                    p.attr[INTERACTING_ITEM_SLOT] = 0
                    val handled = w.plugins.executeItem(p, id, opt)
                    var answers = 0
                    repeat(8) {
                        wait(1)
                        if (answers < 3 && awaiting()) {
                            // The item confirmation GUI (94, confirmItemAction) answers 'Yes' as button 3; option lists and message
                            // boxes take button 2 (= option 1 / continue).
                            val button = if (p.interfaces.isVisible(94)) 3 else 2
                            queues.submitReturnValue(gg.rsmod.game.message.impl.ResumePauseButtonMessage(0, 0, button))
                            answers++
                        }
                    }
                    val after = wealth()
                    val vb = value(before)
                    val va = value(after)
                    val tradeableInput = runCatching { Item(id, 1).getDef(defs).tradeable }.getOrDefault(false)
                    val houseAsk = ge?.housePrice(id)
                    val proceeds = if (ge != null && houseAsk != null) {
                        after.entries.sumOf { (itemId, amount) ->
                            if (itemId == 995) return@sumOf amount
                            val bid = ge.houseQuote(itemId)?.bid ?: 0
                            (bid - ge.taxPerItem(itemId, bid)).toLong() * amount
                        }
                    } else 0L
                    val profit = houseAsk?.let { proceeds - it } ?: 0L
                    val missingRule = handled && before != after && proceeds > 0 &&
                        !OptionProbeVerdict.hasHouseBreakRule(id, after)
                    verdict = OptionProbeVerdict.classify(handled, before, after, option, tradeableInput, vb, va, profit)
                    if (missingRule && verdict != "DUPE") verdict = "FOUT"
                    detail = "waarde $vb->$va items ${items(before)} -> ${items(after)} dialogen=$answers" +
                        if (missingRule) " huisregel ontbreekt (saldo $profit)" else ""
                } catch (e: Throwable) {
                    verdict = "FOUT"
                    detail = "${e.javaClass.simpleName}: ${e.message}".take(160)
                }
                counts.merge(verdict, 1, Int::plus)
                log("$verdict $id $name '$option' $detail")
            }
            queues.terminateTasks(keepPersistent = false)
            p.interfaces.closeModal()
            p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
            log("EINDE ${targets.size} items: ${counts.entries.joinToString(" ") { "${it.key}=${it.value}" }}")
        }
        "optprobe: ${targets.size} items (${words.joinToString("/")}), zie [optprobe] in de serverlog"
    }
}
