package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfButtonDMessage
import gg.rsmod.game.message.impl.IfButtonMessage
import gg.rsmod.game.message.impl.OpHeldUMessage
import gg.rsmod.game.message.impl.ResumePCountDialogMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openShop
import gg.rsmod.plugins.content.mechanics.trading.getTradeSession

/**
 * LANCERING soort 14 (VALSSPEEL-PROEF, 28-11): `cheatprobe <teamtestbot>` sends what a cheat client could send - inventory/bank/
 * equipment buttons with slots outside the container, an item id that is not in that slot, drags out of range, item-on-item with a
 * wrong id, a bank withdraw while the bank is closed, a count dialog answer with no dialog, and real item options while locked. Each
 * case goes through the REAL decoder path (GameSystem.inject, as the client), then the items of inventory + equipment + bank are
 * compared: any change is logged '[cheatprobe] CHANGE'. Test server + team bots only; the bot's items are reset by the probe.
 */
gg.rsmod.game.CommandServerCommands.handlers["cheatprobe"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "cheatprobe: test server only"
    } else if (p == null || !p.username.lowercase().startsWith("teamtestbot")) {
        "usage: cheatprobe <teamtestbotN> (online bot)"
    } else {
        val inv = 679 shl 16
        val bank = (762 shl 16) or 93
        val equip = 387 shl 16
        fun snap(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null) m.merge(it.id, it.amount.toLong(), Long::plus) }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        val cases = ArrayList<Pair<String, () -> List<Message>>>()
        val badSlots = intArrayOf(-1, 28, 65535, Int.MAX_VALUE)
        for (s in badSlots) cases += "inv op1-10 slot $s item 995" to { (0..9).map { IfButtonMessage(inv, it, s, 995, 61) } }
        cases += "inv op1-10 slot 0 (shark) claims 995" to { (0..9).map { IfButtonMessage(inv, it, 0, 995, 61) } }
        cases += "inv op1-10 slot 5 (coins) claims 4151" to { (0..9).map { IfButtonMessage(inv, it, 5, 4151, 61) } }
        for (s in badSlots) cases += "inv drag 0 -> $s" to { listOf(IfButtonDMessage(inv, 0, 385, inv, s, -1)) }
        cases += "inv drag 999 -> 0" to { listOf(IfButtonDMessage(inv, 999, 995, inv, 0, 385)) }
        cases += "use slot 5 claims 4151 on slot 6" to { listOf(OpHeldUMessage(inv, 5, 4151, inv, 6, 4151)) }
        cases += "use slot 6 on itself" to { listOf(OpHeldUMessage(inv, 6, 4151, inv, 6, 4151)) }
        cases += "use slot -1 on slot 0" to { listOf(OpHeldUMessage(inv, -1, 995, inv, 0, 385)) }
        for (s in intArrayOf(0, -1, 9999)) cases += "bank CLOSED withdraw op1-10 slot $s" to { (0..9).map { IfButtonMessage(bank, it, s, 4587, 61) } }
        cases += "equip remove op1-10 bad slots" to { badSlots.flatMap { s -> (0..9).map { IfButtonMessage(equip, it, s, -1, 61) } } }
        cases += "count dialog -5 / MAX with no dialog" to { listOf(ResumePCountDialogMessage(-5), ResumePCountDialogMessage(Int.MAX_VALUE)) }
        // Open interfaces: the snapshot sums inventory + equipment + bank, so a legal move between them is no change; only made or
        // lost items count. A count answer of MAX after an op can legally withdraw the 1 item = still no change.
        val bankInv = 763 shl 16
        for (s in intArrayOf(-1, 1, 9999, Int.MAX_VALUE)) cases += "bank OPEN withdraw op1-10 slot $s + count -5/MAX" to {
            gg.rsmod.plugins.content.inter.bank.Bank.open(p)
            (0..9).flatMap { listOf(IfButtonMessage(bank, it, s, 4587, 61), ResumePCountDialogMessage(-5), ResumePCountDialogMessage(Int.MAX_VALUE)) }
        }
        for (s in intArrayOf(-1, 28, 65535)) cases += "bank OPEN deposit op1-10 slot $s" to {
            gg.rsmod.plugins.content.inter.bank.Bank.open(p)
            (0..9).flatMap { listOf(IfButtonMessage(bankInv, it, s, 995, 61), ResumePCountDialogMessage(-5)) }
        }
        cases += "bank OPEN deposit slot 0 (shark) claims 995 + count MAX" to {
            gg.rsmod.plugins.content.inter.bank.Bank.open(p)
            (0..9).flatMap { listOf(IfButtonMessage(bankInv, it, 0, 995, 61), ResumePCountDialogMessage(Int.MAX_VALUE)) }
        }
        for (s in intArrayOf(-1, 40, 65535, Int.MAX_VALUE)) cases += "shop OPEN buy op1-10 slot $s" to {
            p.openShop("Edgeville General Store")
            (0..9).flatMap { listOf(IfButtonMessage((620 shl 16) or 25, it, s, -1, 61), ResumePCountDialogMessage(Int.MAX_VALUE)) }
        }
        for (s in intArrayOf(-1, 28, 65535)) cases += "shop OPEN sell op1-10 slot $s" to {
            p.openShop("Edgeville General Store")
            (0..9).flatMap { listOf(IfButtonMessage(621 shl 16, it, s, 995, 61), ResumePCountDialogMessage(Int.MAX_VALUE)) }
        }
        cases += "shop OPEN sell slot 0 (shark) claims 4151" to {
            p.openShop("Edgeville General Store")
            (0..9).map { IfButtonMessage(621 shl 16, it, 0, 4151, 61) }
        }
        cases += "shop CLOSED buy slot 0 op1-10" to { (0..9).map { IfButtonMessage((620 shl 16) or 25, it, 0, -1, 61) } }
        cases += "LOCKED inv op1-10 slot 0..6 real items" to { p.lock = LockState.FULL; (0..6).flatMap { s -> (0..9).map { IfButtonMessage(inv, it, s, p.inventory[s]?.id ?: -1, 61) } } }
        w.queue {
            var bad = 0
            for ((name, make) in cases) {
                p.lock = LockState.NONE
                p.inventory.removeAll()
                p.equipment.removeAll()
                p.bank.removeAll()
                repeat(5) { p.inventory.add(Item(385, 1)) }
                p.inventory.add(Item(995, 1000))
                p.inventory.add(Item(4151, 1))
                p.equipment.add(Item(1163, 1), beginSlot = 0)
                p.bank.add(Item(4587, 1))
                p.closeInterface(762)
                p.closeInterface(620)
                wait(1)
                val before = snap()
                make().forEach { p.gameSystem.inject(it) }
                wait(3)
                val d = diff(before, snap())
                if (d.isNotEmpty()) bad++
                gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[cheatprobe] ${p.username} ${if (d.isEmpty()) "OK" else "CHANGE $d"} | $name" }
            }
            p.lock = LockState.NONE
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[cheatprobe] ${p.username} EINDE ${cases.size} gevallen, $bad met verandering" }
        }
        "cheatprobe: ${cases.size} cases started for ${p.username} (log '[cheatprobe]')"
    }
}

/**
 * `tradeprobe <teamtestbotA> <teamtestbotB>` (soort 14): trade between two bots with cheat input - offer/remove amounts -5 and MAX
 * (opcode 81 = Offer-X + count answer), the offered coins vanish from the inventory before both accept, accept spam in one tick.
 * After each case the summed items of BOTH bots (inventory + equipment + bank) must be unchanged: '[cheatprobe] trade OK|CHANGE'.
 */
gg.rsmod.game.CommandServerCommands.handlers["tradeprobe"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "tradeprobe: test server only"
    } else if (pa == null || pb == null || listOf(pa, pb).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: tradeprobe <teamtestbotA> <teamtestbotB> (both online, next to each other)"
    } else {
        val overlay = 336 shl 16
        val tradeOwn = (335 shl 16) or 30
        fun snap(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (p in listOf(pa, pb)) for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null) m.merge(it.id, it.amount.toLong(), Long::plus) }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        fun opTrade(p: Client, other: Client): Message? {
            val slot = p.options.indexOfFirst { it != null && it.equals("Trade with", ignoreCase = true) } + 1
            return when (slot) {
                1 -> gg.rsmod.game.message.impl.OpPlayer1Message(other.index)
                2 -> gg.rsmod.game.message.impl.OpPlayer2Message(other.index)
                3 -> gg.rsmod.game.message.impl.OpPlayer3Message(other.index)
                4 -> gg.rsmod.game.message.impl.OpPlayer4Message(other.index)
                5 -> gg.rsmod.game.message.impl.OpPlayer5Message(other.index)
                6 -> gg.rsmod.game.message.impl.OpPlayer6Message(other.index)
                7 -> gg.rsmod.game.message.impl.OpPlayer7Message(other.index)
                8 -> gg.rsmod.game.message.impl.OpPlayer8Message(other.index)
                else -> null
            }
        }
        val accept = listOf(IfButtonMessage((335 shl 16) or 16, 0, -1, -1, 61), IfButtonMessage((334 shl 16) or 21, 0, -1, -1, 61))
        // (name, the steps on A while the trade is open, extra hook just before both accept)
        val cases = ArrayList<Triple<String, List<Message>, () -> Unit>>()
        cases += Triple("offer X -5 coins", listOf(IfButtonMessage(overlay, 0, 5, 995, 81), ResumePCountDialogMessage(-5)), {})
        cases += Triple("offer X MAX coins", listOf(IfButtonMessage(overlay, 0, 5, 995, 81), ResumePCountDialogMessage(Int.MAX_VALUE)), {})
        cases += Triple("offer X MAX shark (5 single)", listOf(IfButtonMessage(overlay, 0, 0, 385, 81), ResumePCountDialogMessage(Int.MAX_VALUE)), {})
        cases += Triple("offer slot -1/28 X MAX", listOf(IfButtonMessage(overlay, 0, -1, 995, 81), ResumePCountDialogMessage(Int.MAX_VALUE),
            IfButtonMessage(overlay, 0, 28, 995, 81), ResumePCountDialogMessage(Int.MAX_VALUE)), {})
        cases += Triple("offer all coins, remove X -5 / MAX", listOf(IfButtonMessage(overlay, 0, 5, 995, 52), IfButtonMessage(tradeOwn, 0, 0, 995, 81),
            ResumePCountDialogMessage(-5), IfButtonMessage(tradeOwn, 0, 0, 995, 81), ResumePCountDialogMessage(Int.MAX_VALUE)), {})
        cases += Triple("offer all coins, coins vanish from inv before accept", listOf(IfButtonMessage(overlay, 0, 5, 995, 52)),
            { pa.inventory.remove(995, pa.inventory.getItemCount(995)) })
        cases += Triple("offer whip, whip vanishes, then accept", listOf(IfButtonMessage(overlay, 0, 6, 4151, 61)), { pa.inventory.remove(4151, 1) })
        w.queue {
            var bad = 0
            for ((name, steps, hook) in cases) {
                for (p in listOf(pa, pb)) {
                    p.getTradeSession()?.decline()
                    p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
                    repeat(5) { p.inventory.add(Item(385, 1)) }
                    p.inventory.add(Item(995, 1000))
                    p.inventory.add(Item(4151, 1))
                }
                wait(2)
                opTrade(pa, pb)?.let { pa.gameSystem.inject(it) }
                wait(3)
                opTrade(pb, pa)?.let { pb.gameSystem.inject(it) }
                wait(4)
                val open = pa.getTradeSession() != null && pb.getTradeSession() != null
                val before = snap()
                steps.forEach { pa.gameSystem.inject(it) }
                wait(3)
                hook()
                val afterHook = snap()
                repeat(3) { accept.forEach { m -> pa.gameSystem.inject(m); pb.gameSystem.inject(m) } }
                wait(3)
                repeat(2) { accept.forEach { m -> pa.gameSystem.inject(m); pb.gameSystem.inject(m) } }
                wait(4)
                val d = diff(afterHook, snap())
                if (d.isNotEmpty() || !open) bad++
                val lost = diff(before, afterHook)
                gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) {
                    "[cheatprobe] trade ${if (!open) "NO-TRADE" else if (d.isEmpty()) "OK" else "CHANGE $d"} | $name" + (if (lost.isNotEmpty()) " (hook nam weg: $lost)" else "")
                }
            }
            pa.getTradeSession()?.decline()
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[cheatprobe] trade EINDE ${cases.size} gevallen, $bad fout" }
        }
        "tradeprobe: ${cases.size} cases started for ${pa.username} + ${pb.username} (log '[cheatprobe] trade')"
    }
}
