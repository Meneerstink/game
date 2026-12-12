package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.impl.ResumePauseButtonMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.INTERACTING_OBJ_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_ID_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import java.lang.ref.WeakReference

/**
 * GE-HUIS-OPLADEN (12-12): `makeprobe <bot prefix teamtest...> items|objects|options [from]` = the break bot for MAKING things. Every bound
 * item-on-item pair, every item bound to a kind of object, or every item option is really used by a bot that carries both plus the common
 * tools; what went in is valued at the house's ask, what came out at its bid minus the fee.
 *   '[makeprobe] LEK <profit> <a> on <b> in ... out ...' = buying, making and selling pays. NVT = the house does not sell something that went in.
 *   '[makeprobe] RECEPT in=id:n,.. out=id:n,..' = everything that was made: probes/ge_recepten.py turns these into the house rules
 *   (resources/ge/make-recipes.tsv, read by GeStationRoutes).
 * All online bots with the prefix share the work (one pair per bot per 7 ticks). Test server only. Ends with 'EINDE ...'.
 * Not seen: recipes that need a third ingredient the bot does not carry, and npc's.
 */
gg.rsmod.game.CommandServerCommands.handlers["makeprobe"] = { w, a ->
    val prefix = a.getOrNull(0)?.lowercase() ?: ""
    val bots = ArrayList<Client>()
    w.players.forEach { if (it is Client && it.username.lowercase().startsWith(prefix)) bots += it }
    val objects = a.getOrNull(1) == "objects"
    val options = a.getOrNull(1) == "options"
    val ge = w.getService(GrandExchangeService::class.java)
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "makeprobe: test server only"
    } else if (!prefix.startsWith("teamtest") || bots.isEmpty() || ge == null) {
        "usage: makeprobe <teamtest bot prefix> items|objects|options [from]"
    } else {
        val defs = w.definitions
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[makeprobe] $s" }
        fun def(id: Int) = defs.getNullable(ItemDef::class.java, id)
        fun bindings(field: String): Map<Int, Any> =
            PluginRepository::class.java.getDeclaredField(field).apply { isAccessible = true }.get(w.plugins).let {
                @Suppress("UNCHECKED_CAST")
                it as Map<Int, Any>
            }
        fun dealt(id: Int) = ge.houseQuote(id) != null

        val skip = listOf("drop", "destroy", "wear", "wield", "equip", "hold", "examine")
        val home = bots.associateWith { it.tile }

        // first = the item used, second = the other item, the object or the option
        val jobs = ArrayList<Pair<Int, Int>>()
        if (objects) {
            for ((item, byObject) in bindings("itemOnObjectPlugins")) {
                if (!dealt(item)) continue
                @Suppress("UNCHECKED_CAST")
                (byObject as Map<Int, Any>).entries.distinctBy { it.value.javaClass }.forEach { jobs += item to it.key }
            }
        } else if (options) {
            for (id in defs.getAllKeys(ItemDef::class.java)) {
                val d = def(id) ?: continue
                if (d.noted || !dealt(id)) continue
                d.inventoryMenu.forEachIndexed { i, o -> if (o != null && skip.none { o.startsWith(it, true) } && w.plugins.hasItemOption(id, i + 1)) jobs += id to i + 1 }
            }
        } else {
            for (hash in bindings("itemOnItemPlugins").keys) {
                val pair = (hash ushr 16) to (hash and 0xFFFF)
                if (def(pair.first) != null && def(pair.second) != null && (dealt(pair.first) || dealt(pair.second))) jobs += pair
            }
        }
        jobs.sortWith(compareBy({ it.first }, { it.second }))
        val todo = jobs.drop(a.getOrNull(2)?.toIntOrNull() ?: 0)
        val tools = listOf(Items.HAMMER, Items.KNIFE, Items.CHISEL, Items.NEEDLE, Items.PESTLE_AND_MORTAR)
        val stacks = listOf(Items.THREAD, Items.COINS_995, Items.NATURE_RUNE, Items.BLOOD_RUNE)

        fun held(p: Client): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (c in listOf(p.inventory, p.equipment, p.bank)) {
                c.rawItems.forEach { if (it != null && it.amount > 0) m.merge(it.toUnnoted(defs).id, it.amount.toLong(), Long::plus) }
            }
            return m
        }

        fun prepare(p: Client, job: Pair<Int, Int>) {
            p.interfaces.closeModal()
            if (!p.tile.isWithinRadius(home.getValue(p), 5)) p.moveTo(home.getValue(p))
            p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
            for (id in setOfNotNull(job.first, job.second.takeUnless { objects || options })) {
                if (def(id)!!.stackable) p.inventory.add(Item(id, 2000)) else repeat(7) { p.inventory.add(Item(id, 1)) }
            }
            for (id in tools) if (id != job.first && id != job.second) p.inventory.add(Item(id, 1))
            for (id in stacks) if (id != job.first && id != job.second) p.inventory.add(Item(id, 100_000))
        }

        fun use(p: Client, job: Pair<Int, Int>) {
            val slot = p.inventory.rawItems.indexOfFirst { it?.id == job.first }
            p.attr[INTERACTING_ITEM] = WeakReference(p.inventory[slot])
            p.attr[INTERACTING_ITEM_ID] = job.first
            p.attr[INTERACTING_ITEM_SLOT] = slot
            if (options) {
                w.plugins.executeItem(p, job.first, job.second)
            } else if (objects) {
                p.attr[INTERACTING_OBJ_ATTR] = WeakReference(DynamicObject(job.second, 10, 0, Tile(p.tile.x, p.tile.z + 1, p.tile.height)))
                w.plugins.executeItemOnObject(p, job.second, job.first)
            } else {
                val other = p.inventory.rawItems.withIndex().firstOrNull { (i, it) -> it?.id == job.second && i != slot }?.index ?: return
                p.attr[OTHER_ITEM_ATTR] = WeakReference(p.inventory[other])
                p.attr[OTHER_ITEM_ID_ATTR] = job.second
                p.attr[OTHER_ITEM_SLOT_ATTR] = other
                w.plugins.executeItemOnItem(p, job.first, job.second)
            }
        }

        fun answer(p: Client) {
            p.gameSystem.inject(
                when {
                    p.interfaces.isVisible(905) -> ResumePauseButtonMessage(905, 14, 1)
                    p.interfaces.isVisible(94) -> ResumePauseButtonMessage(0, 0, 3)
                    else -> ResumePauseButtonMessage(0, 0, 2)
                },
            )
        }

        w.queue {
            val counts = sortedMapOf<String, Int>()
            log("START ${todo.size} ${a.getOrNull(1) ?: "items"} met ${bots.size} bots")
            for ((round, batch) in todo.chunked(bots.size).withIndex()) {
                val before = HashMap<Client, Map<Int, Long>>()
                val work = bots.zip(batch)
                for ((p, job) in work) {
                    runCatching {
                        prepare(p, job)
                        before[p] = held(p)
                        use(p, job)
                    }.onFailure { log("FOUT ${job.first} on ${job.second}: $it") }
                }
                repeat(6) {
                    wait(1)
                    if (it in 1..3) work.forEach { (p, _) -> answer(p) }
                }
                for ((p, job) in work) {
                    val was = before[p] ?: continue
                    val now = held(p)
                    val change = (was.keys + now.keys).associateWith { (now[it] ?: 0L) - (was[it] ?: 0L) }.filterValues { it != 0L }
                    val into = change.filterValues { it < 0 }
                    val out = change.filterValues { it > 0 }
                    val cost = into.entries.map { (id, n) -> if (id == Items.COINS_995) -n else ge.houseQuote(id)?.ask?.let { ask -> -n * ask } }
                    val back = out.entries.sumOf { (id, n) ->
                        if (id == Items.COINS_995) n else (ge.houseQuote(id)?.bid ?: 0).let { bid -> (bid - ge.taxPerItem(id, bid)) * n }
                    }
                    val verdict = when {
                        out.isEmpty() -> "NIETS"
                        back == 0L -> "WAARDELOOS"
                        cost.any { it == null } -> "NVT"
                        back > cost.sumOf { it!! } -> "LEK"
                        else -> "GOED"
                    }
                    counts.merge(verdict, 1, Int::plus)
                    if (back > 0) {
                        log("RECEPT in=" + into.entries.joinToString(",") { "${it.key}:${-it.value}" } + " out=" + out.entries.joinToString(",") { "${it.key}:${it.value}" })
                    }
                    if (verdict == "LEK" || verdict == "NVT") {
                        log("$verdict ${back - cost.sumOf { it ?: 0L }} ${job.first} '${def(job.first)?.name}' on ${job.second} in ${into.mapValues { -it.value }} out " +
                            out.map { "${it.key} '${def(it.key)?.name}' x${it.value}" })
                    }
                }
                if (round % 20 == 19) log("VOORTGANG ${(round + 1) * bots.size}/${todo.size} $counts")
            }
            bots.forEach { p -> p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll() }
            log("EINDE ${todo.size}: $counts")
        }
        "makeprobe: ${todo.size} paren met ${bots.size} bots, zie [makeprobe] in de serverlog"
    }
}
