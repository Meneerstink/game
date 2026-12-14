package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.impl.ResumePauseButtonMessage
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR
import gg.rsmod.game.model.attr.INTERACTING_OBJ_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_ID_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import io.netty.channel.embedded.EmbeddedChannel
import java.lang.ref.WeakReference

/**
 * GE-HUIS-OPLADEN (12-12): `makeprobe <bot prefix teamtest...> items|objects|options [from]` = the break bot for MAKING things. Every bound
 * item-on-item pair, every item bound to a kind of object, or every item option is really used by a bot that carries both plus the common
 * tools; what went in is valued at the house's ask, what came out at its bid minus the fee.
 *   '[makeprobe] LEK <profit> <a> on <b> in ... out ...' = buying, making and selling pays. NVT = the house does not sell something that went in.
 *   '[makeprobe] RECEPT in=id:n,.. out=id:n,..' = everything that was made: probes/ge_recepten.py turns these into the house rules
 *   (resources/ge/make-recipes.tsv, read by GeStationRoutes).
 * All online bots with the prefix share the work (one pair per bot per 7 ticks). Test server only. Ends with 'EINDE ...'.
 * `npcs` uses registered item-on-NPC handlers. `npcoptions` uses live NPCs and their registered
 * option slots (NPC ID first, one-based option slot second). Dialogues use the probe's standard
 * replies; a result of NIETS does not prove that the NPC has no other dialogue routes.
 * Replace the offset with `only=first:second` to test one binding with exactly the supplied
 * `id:amount` inventory, for example to leave one required ingredient out of a recipe.
 */
gg.rsmod.game.CommandServerCommands.handlers["makeprobe"] = makeProbe@{ w, a ->
    val prefix = a.getOrNull(0)?.lowercase() ?: ""
    val bots = ArrayList<Client>()
    w.players.forEach { if (it is Client && it.channel is EmbeddedChannel && it.username.lowercase().startsWith(prefix)) bots += it }
    val mode = a.getOrNull(1) ?: "items"
    val objects = mode == "objects"
    val options = mode == "options"
    val npcs = mode == "npcs"
    val npcOptions = mode == "npcoptions"
    val selection = a.getOrNull(2) ?: "0"
    val exact = selection.startsWith("only=")
    val selected = if (exact) {
        val pair = selection.removePrefix("only=").split(':', limit = 2)
        val first = pair.first().toIntOrNull()
        val second = pair.getOrNull(1)?.toIntOrNull()
        if (first != null && first > 0 && second != null && second > 0) first to second else null
    } else {
        null
    }
    val offset = if (exact) 0 else selection.toIntOrNull()
    val supplies = a.drop(3).map { entry ->
        val (id, amount) = entry.split(':', limit = 2).let { it.first().toIntOrNull() to it.getOrNull(1)?.toIntOrNull() }
        if (id != null && id > 0 && amount != null && amount > 0) id to amount else null
    }
    val ge = w.getService(GrandExchangeService::class.java)
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "makeprobe: test server only"
    } else if (!prefix.startsWith("teamtest") || bots.isEmpty() || ge == null || offset == null || offset < 0 ||
        (exact && selected == null) ||
        mode !in setOf("items", "objects", "options", "npcs", "npcoptions") || supplies.any { it == null }
    ) {
        "usage: makeprobe <teamtest bot prefix> items|objects|options|npcs|npcoptions [from|only=first:second] [item:amount ...]"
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

        // NPC options use NPC ID and slot; all other bindings put the item used first.
        val jobs = ArrayList<Pair<Int, Int>>()
        val npcTargets = HashMap<Int, Npc>()
        if (npcs || npcOptions) {
            w.npcs.forEach { npc -> if (!npc.isDead()) npcTargets.putIfAbsent(npc.id, npc) }
        }
        if (npcOptions) {
            for (npc in npcTargets.keys) {
                for (option in w.plugins.boundNpcOptions(npc)) jobs += npc to option
            }
        } else if (npcs) {
            for (hash in bindings("itemOnNpcPlugins").keys) {
                val item = hash ushr 16
                val npc = hash and 0xFFFF
                if ((exact || dealt(item)) && def(item)?.noted == false) jobs += item to npc
            }
        } else if (objects) {
            for ((item, byObject) in bindings("itemOnObjectPlugins")) {
                if (!exact && !dealt(item)) continue
                @Suppress("UNCHECKED_CAST")
                val objectBindings = (byObject as Map<Int, Any>).entries
                val variants = if (exact) objectBindings else objectBindings.distinctBy { it.value.javaClass }
                variants.forEach { jobs += item to it.key }
            }
        } else if (options) {
            for (id in defs.getAllKeys(ItemDef::class.java)) {
                val d = def(id) ?: continue
                if (d.noted || (!exact && !dealt(id))) continue
                d.inventoryMenu.forEachIndexed { i, o -> if (o != null && skip.none { o.startsWith(it, true) } && w.plugins.hasItemOption(id, i + 1)) jobs += id to i + 1 }
            }
        } else {
            for (hash in bindings("itemOnItemPlugins").keys) {
                val pair = (hash ushr 16) to (hash and 0xFFFF)
                if (def(pair.first) != null && def(pair.second) != null && (exact || dealt(pair.first) || dealt(pair.second))) jobs += pair
            }
        }
        jobs.sortWith(compareBy({ it.first }, { it.second }))
        val todo = if (selected == null) {
            jobs.drop(offset)
        } else {
            val binding = if (mode == "items" && selected.first < selected.second) selected.second to selected.first else selected
            if (binding !in jobs) return@makeProbe "makeprobe: no $mode binding for ${selected.first}:${selected.second}"
            listOf(selected)
        }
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
            if (npcOptions || exact) p.interruptQueues()
            p.interfaces.closeModal()
            if (!p.tile.isWithinRadius(home.getValue(p), 5)) p.moveTo(home.getValue(p))
            p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
            if (!exact) {
                if (!npcOptions) {
                    for (id in setOfNotNull(job.first, job.second.takeIf { mode == "items" })) {
                        if (def(id)!!.stackable) p.inventory.add(Item(id, 2000)) else repeat(7) { p.inventory.add(Item(id, 1)) }
                    }
                }
                for (id in tools) if (npcOptions || (id != job.first && id != job.second)) p.inventory.add(Item(id, 1))
                for (id in stacks) if (npcOptions || (id != job.first && id != job.second)) p.inventory.add(Item(id, 100_000))
            }
            for ((id, amount) in supplies.filterNotNull()) {
                check(def(id) != null && p.inventory.add(Item(id, amount)).hasSucceeded()) { "cannot supply $id x$amount" }
            }
        }

        fun approachNpc(p: Client, target: Npc) {
            val cardinal = listOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
            val directions = Direction.values().filter { it != Direction.NONE }
            val nearby = (1..3).asSequence().flatMap { distance ->
                directions.asSequence().map { direction ->
                    target.tile.transform(direction.getDeltaX() * distance, direction.getDeltaZ() * distance)
                }
            }
            val tile = nearby.firstOrNull { candidate -> cardinal.any { w.collision.canStep(candidate, it) } }
            p.moveTo(checkNotNull(tile) { "no walkable tile near NPC ${target.id}" })
        }

        fun use(p: Client, job: Pair<Int, Int>) {
            if (npcOptions) {
                val target = npcTargets.getValue(job.first)
                approachNpc(p, target)
                p.attr[INTERACTING_NPC_ATTR] = WeakReference(target)
                check(w.plugins.executeNpc(p, target.id, job.second)) { "NPC ${target.id} has no option ${job.second}" }
                return
            }
            val slot = p.inventory.rawItems.indexOfFirst { it?.id == job.first }
            check(slot >= 0) { "missing trigger item ${job.first}" }
            p.attr[INTERACTING_ITEM] = WeakReference(p.inventory[slot])
            p.attr[INTERACTING_ITEM_ID] = job.first
            p.attr[INTERACTING_ITEM_SLOT] = slot
            if (options) {
                w.plugins.executeItem(p, job.first, job.second)
            } else if (npcs) {
                val target = checkNotNull(npcTargets[job.second]) { "NPC ${job.second} has no active spawn" }
                if (exact) approachNpc(p, target)
                p.attr[INTERACTING_NPC_ATTR] = WeakReference(target)
                w.plugins.executeItemOnNpc(p, target.id, job.first)
            } else if (objects) {
                p.attr[INTERACTING_OBJ_ATTR] = WeakReference(DynamicObject(job.second, 10, 0, Tile(p.tile.x, p.tile.z + 1, p.tile.height)))
                w.plugins.executeItemOnObject(p, job.second, job.first)
            } else {
                val other = p.inventory.rawItems.withIndex().firstOrNull { (i, it) -> it?.id == job.second && i != slot }?.index
                if (exact) checkNotNull(other) { "missing second trigger item ${job.second}" }
                if (other == null) return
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
            log("START ${todo.size} $mode met ${bots.size} bots")
            for ((round, batch) in todo.chunked(bots.size).withIndex()) {
                val before = HashMap<Client, Map<Int, Long>>()
                val work = bots.zip(batch)
                for ((p, job) in work) {
                    runCatching {
                        prepare(p, job)
                        before[p] = held(p)
                        use(p, job)
                    }.onFailure {
                        before.remove(p)
                        counts.merge("FOUT", 1, Int::plus)
                        log("FOUT ${job.first} on ${job.second}: $it")
                    }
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
                    if (npcs) log("NPC ${job.first} on ${job.second} $verdict in=${into.mapValues { -it.value }} out=$out")
                    if (npcOptions || exact) {
                        log("RESULT $mode ${job.first}:${job.second} $verdict in=${into.mapValues { -it.value }} out=$out")
                    }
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
            val usedBots = if (exact || npcOptions) bots.take(todo.size) else bots
            usedBots.forEach { p ->
                if (exact || npcOptions) {
                    p.interruptQueues()
                    p.interfaces.closeModal()
                    if (npcOptions || npcs) {
                        p.attr.remove(INTERACTING_NPC_ATTR)
                        p.moveTo(home.getValue(p))
                    }
                }
                p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
            }
            log("EINDE ${todo.size}: $counts")
        }
        "makeprobe: ${todo.size} paren met ${bots.size} bots, zie [makeprobe] in de serverlog"
    }
}
