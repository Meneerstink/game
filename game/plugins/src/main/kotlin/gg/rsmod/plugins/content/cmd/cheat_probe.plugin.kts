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
