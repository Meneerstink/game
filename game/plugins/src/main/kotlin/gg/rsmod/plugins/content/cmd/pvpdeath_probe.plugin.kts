package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.DEATH_LOOT_RESOLVED_ATTR
import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import java.lang.ref.WeakReference

/**
 * Night run 26-12 (owner: "ja" on check B, PvP deaths): `pvpdeathprobe <teamtestbotV> <teamtestbotK> <wildLevel> [first] [last] [npc]` - for every
 * unnoted item: V carries exactly one, K kills V (the real pre-death hook), and one line says where it went: V = victim (inventory, worn, bank),
 * G = gravestone, R = Death's Office, K = killer (inventory, bank), L = the killer's loot key, F = the floor. With `npc` it is a monster death of a skulled player.
 * `[pvpdeath] <item> | V.. G.. R.. K.. L.. F..`; probes/pvpdood.py reads them. Test server + team bots only; both bots are emptied.
 */
gg.rsmod.game.CommandServerCommands.handlers["pvpdeathprobe"] = { w, a ->
    val v = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val k = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    val level = a.getOrNull(2)?.toIntOrNull()
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "pvpdeathprobe: test server only"
    } else if (v == null || k == null || level == null || listOf(v, k).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: pvpdeathprobe <teamtestbotV> <teamtestbotK> <wildLevel> [first] [last] [npc]"
    } else {
        val tile = Tile(3100, 3520 + (level - 1) * 8 + 4, 0)
        val first = a.getOrNull(3)?.toIntOrNull() ?: 0
        val last = a.getOrNull(4)?.toIntOrNull() ?: Int.MAX_VALUE
        val npc = a.getOrNull(5) == "npc"
        val ids =
            (first..minOf(last, w.definitions.getCount(ItemDef::class.java) - 1)).filter { id ->
                val def = w.definitions.getNullable(ItemDef::class.java, id) ?: return@filter false
                !def.noted && !def.isPlaceholder && def.lendTemplateId <= 0 && def.recolourTemplateId <= 0 && def.name.isNotBlank() && def.name != "null"
            }
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[pvpdeath] $s" }
        fun clear() {
            for (p in listOf(v, k)) {
                listOf(p.inventory, p.equipment, p.bank, p.gravestone, p.deathRecovery).forEach { it.removeAll() }
                p.attr.remove(LootKeys.SLOTS)
            }
            while (true) w.remove(w.getGroundItem { it.tile.isWithinRadius(tile, 6) } ?: break)
        }
        fun show(items: List<Item?>): String = items.filterNotNull().joinToString(",") { "${it.id}x${it.amount}" }
        fun one(id: Int) {
            clear()
            v.inventory[0] = Item(id)
            v.attr.remove(DEATH_LOOT_RESOLVED_ATTR)
            v.attr[gg.rsmod.plugins.content.starter.PvpRespawnChest.LAST_GRANTED] = gg.rsmod.plugins.api.TestClock.millis()
            // A skulled monster death loses everything (unskulled keeps three items).
            if (npc) v.timers[gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER] = 500
            if (npc) v.attr.remove(KILLER_ATTR) else v.attr[KILLER_ATTR] = WeakReference(k)
            w.plugins.executePlayerPreDeath(v)
            val floor = ArrayList<Item>()
            while (true) {
                val g = w.getGroundItem { it.tile.isWithinRadius(tile, 6) } ?: break
                floor += Item(g.item, g.amount)
                w.remove(g)
            }
            val keys = LootKeys.KEY_IDS.indices.flatMap { LootKeys.slotItems(k, it) }
            log(
                "$id | V ${show(v.inventory.toList() + v.equipment.toList() + v.bank.toList())} | G ${show(v.gravestone.toList())} | R ${show(v.deathRecovery.toList())}" +
                    " | K ${show(k.inventory.toList() + k.bank.toList())} | L ${show(keys)} | F ${show(floor)}",
            )
        }
        w.queue {
            v.moveTo(tile)
            k.moveTo(tile.transform(1, 0))
            wait(2)
            var bad = 0
            for (chunk in ids.chunked(25)) {
                for (id in chunk) runCatching { one(id) }.onFailure { log("$id | FOUT $it"); bad++ }
                wait(1)
            }
            clear()
            v.attr.remove(DEATH_LOOT_RESOLVED_ATTR)
            v.attr.remove(KILLER_ATTR)
            log("EINDE ${ids.size} items, $bad fout")
        }
        "pvpdeathprobe: ${ids.size} items at level $level (log '[pvpdeath]')"
    }
}
