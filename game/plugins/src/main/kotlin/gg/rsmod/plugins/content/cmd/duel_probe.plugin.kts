package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.message.impl.IfButtonMessage
import gg.rsmod.game.message.impl.OpPlayerExtraMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.content.activity.duel_arena.DuelArenaInterfaces
import gg.rsmod.plugins.content.activity.duel_arena.DuelArenaMatch
import gg.rsmod.plugins.content.activity.duel_arena.DuelStage
import gg.rsmod.plugins.content.activity.duel_arena.getDuelMatch

/**
 * LANCERING soort 11 (MEERSPELER, 28-11): `duelprobe <teamtestbotA> <teamtestbotB>` - staked duels between two bots through the
 * native screens (lobby Challenge, 640 stake type, 631 rules accept, 626 confirm), A stakes a whip, B 5000 coins, then: a forfeit,
 * B logs out mid-fight, both bots die in the same tick, B logs out on the confirmation screen, B removes stake with -5 / MAX / a bad
 * slot. The value counter = every item of both bots (inventory + equipment + bank + what is still staked) - it must never change;
 * where the stakes end up is logged too. '[duelprobe] OK|CHANGE'. Test server + team bots only; the bots are reset each case.
 */
gg.rsmod.game.CommandServerCommands.handlers["duelprobe"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "duelprobe: test server only"
    } else if (pa == null || pb == null || listOf(pa, pb).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: duelprobe <teamtestbotA> <teamtestbotB> (both online)"
    } else {
        val whip = 4151
        val coins = 995
        val tileA = Tile(3367, 3275, 0)
        val tileB = Tile(3368, 3275, 0)
        val bots = listOf(pa, pb)
        var lastMatch: DuelArenaMatch? = null
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[duelprobe] $s" }
        fun btn(p: Client, parent: Int, comp: Int) = p.gameSystem.inject(IfButtonMessage((parent shl 16) or comp, 0, -1, -1, 61))
        fun wealth(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (p in bots) for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null) m.merge(it.id, it.amount.toLong(), Long::plus) }
            lastMatch?.let { mt -> for (c in listOf(mt.challengerStake, mt.opponentStake)) c.rawItems.forEach { if (it != null) m.merge(it.id, it.amount.toLong(), Long::plus) } }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        fun where(): String = "A whip ${pa.inventory.getItemCount(whip)} coins ${pa.inventory.getItemCount(coins)} | B whip ${pb.inventory.getItemCount(whip)} coins ${pb.inventory.getItemCount(coins)}"
        fun floor(): String {
            val g = w.getGroundItem { (it.item == whip || it.item == coins) && it.tile.isWithinRadius(tileA, 40) }
            return if (g == null) "floor -" else "floor ${g.item}x${g.amount}@${g.tile.x},${g.tile.z}"
        }
        data class Case(val name: String, val confirm: Boolean, val run: suspend gg.rsmod.game.model.queue.QueueTask.(DuelArenaMatch) -> String)
        val cases = ArrayList<Case>()
        cases += Case("forfeit by B (A should win 5000)", true) { _ ->
            repeat(10) { wait(1) }
            pb.gameSystem.inject(gg.rsmod.game.message.impl.ClientCheatMessage(0, "forfeit"))
            repeat(4) { wait(1) }
            ""
        }
        cases += Case("B logs out mid-fight (A should win)", true) { _ ->
            repeat(10) { wait(1) }
            runCatching { w.plugins.executeLogout(pb) }
            repeat(4) { wait(1) }
            ""
        }
        cases += Case("both die in the same tick", true) { _ ->
            repeat(10) { wait(1) }
            for (p in bots) p.setCurrentLifepoints(10)
            pa.hit(50, source = pb)
            pb.hit(50, source = pa)
            repeat(16) { wait(1) }
            "dead A=${pa.isDead()} B=${pb.isDead()}"
        }
        cases += Case("B logs out on the confirmation screen (stakes back)", false) { _ ->
            runCatching { w.plugins.executeLogout(pb) }
            repeat(3) { wait(1) }
            ""
        }
        cases += Case("B removes stake -5 / MAX / slot 99 on the rules screen, then declines", false) { m ->
            val r1 = runCatching { DuelArenaInterfaces.removeStake(m, pb, 0, -5) }.getOrElse { "CRASH ${it.javaClass.simpleName}" }
            val r2 = runCatching { DuelArenaInterfaces.removeStake(m, pb, 99, 5) }.getOrElse { "CRASH ${it.javaClass.simpleName}" }
            val r3 = runCatching { DuelArenaInterfaces.removeStake(m, pb, -1, 5) }.getOrElse { "CRASH ${it.javaClass.simpleName}" }
            val r4 = runCatching { DuelArenaInterfaces.removeStake(m, pb, 0, Int.MAX_VALUE) }.getOrElse { "CRASH ${it.javaClass.simpleName}" }
            val r5 = runCatching { DuelArenaInterfaces.addStake(m, pb, 0, Int.MAX_VALUE) }.getOrElse { "CRASH ${it.javaClass.simpleName}" }
            btn(pb, DuelArenaInterfaces.STAKE_RULES, DuelArenaInterfaces.STAKE_DECLINE)
            repeat(3) { wait(1) }
            "remove -5=$r1 slot99=$r2 slot-1=$r3 MAX=$r4 re-add MAX=$r5"
        }
        w.queue {
            var bad = 0
            for (c in cases) {
                for ((p, t) in listOf(pa to tileA, pb to tileB)) {
                    p.getDuelMatch()?.let { m -> m.challengerStake.removeAll(); m.opponentStake.removeAll(); m.clear() }
                    p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
                    p.timers.remove(gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER)
                    p.timers.remove(gg.rsmod.game.model.timer.TELEBLOCK_TIMER)
                    p.setCurrentLifepoints(p.getMaximumLifepoints())
                    p.moveTo(t)
                }
                lastMatch = null
                pa.inventory.add(Item(whip, 1))
                pb.inventory.add(Item(coins, 5000))
                repeat(14) { wait(1) }
                val before = wealth()
                pa.gameSystem.inject(OpPlayerExtraMessage(1, pb.index))
                repeat(3) { wait(1) }
                btn(pa, DuelArenaInterfaces.CHALLENGE_SCREEN, DuelArenaInterfaces.CHALLENGE_STAKE_BUTTONS.first())
                wait(1)
                btn(pa, DuelArenaInterfaces.CHALLENGE_SCREEN, DuelArenaInterfaces.CHALLENGE_SEND)
                wait(1)
                pb.gameSystem.inject(OpPlayerExtraMessage(1, pa.index))
                repeat(3) { wait(1) }
                val match = pa.getDuelMatch()
                if (match == null) {
                    bad++
                    log("NO-MATCH | ${c.name}")
                    continue
                }
                lastMatch = match
                DuelArenaInterfaces.addStake(match, pa, pa.inventory.getItemIndex(whip, skipAttrItems = false), 1)
                DuelArenaInterfaces.addStake(match, pb, pb.inventory.getItemIndex(coins, skipAttrItems = false), 5000)
                var info = ""
                if (c.confirm) {
                    btn(pa, DuelArenaInterfaces.STAKE_RULES, DuelArenaInterfaces.STAKE_ACCEPT)
                    btn(pb, DuelArenaInterfaces.STAKE_RULES, DuelArenaInterfaces.STAKE_ACCEPT)
                    repeat(2) { wait(1) }
                    btn(pa, DuelArenaInterfaces.STAKE_CONFIRM, DuelArenaInterfaces.STAKE_CONFIRM_ACCEPT)
                    btn(pb, DuelArenaInterfaces.STAKE_CONFIRM, DuelArenaInterfaces.STAKE_CONFIRM_ACCEPT)
                    repeat(2) { wait(1) }
                    info = "stage=${match.stage} "
                    if (match.stage != DuelStage.FIGHTING) {
                        bad++
                        log("NOT-FIGHTING ${match.stage} | ${c.name}")
                        continue
                    }
                } else {
                    btn(pa, DuelArenaInterfaces.STAKE_RULES, DuelArenaInterfaces.STAKE_ACCEPT)
                    btn(pb, DuelArenaInterfaces.STAKE_RULES, DuelArenaInterfaces.STAKE_ACCEPT)
                    repeat(2) { wait(1) }
                    if (c.name.startsWith("B removes")) {
                        // back to the rules screen without confirming: a stake change resets acceptance
                        match.resetAccepted()
                        match.confirming = false
                    }
                }
                info += c.run(this, match)
                // Respawned / moved bots: wait out a death fully before counting.
                repeat(6) { wait(1) }
                val after = wealth()
                val d = diff(before, after)
                val fl = floor()
                if (d.isNotEmpty()) bad++
                log("${if (d.isEmpty()) "OK" else "CHANGE $d"} | ${c.name} | $info | ${where()} | $fl | match open=${pa.getDuelMatch() != null || pb.getDuelMatch() != null}")
            }
            for (p in bots) { p.setCurrentLifepoints(p.getMaximumLifepoints()); p.getDuelMatch()?.clear() }
            log("EINDE ${cases.size} gevallen, $bad fout")
        }
        "duelprobe: ${cases.size} cases started for ${pa.username} + ${pb.username} (log '[duelprobe]')"
    }
}
