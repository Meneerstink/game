package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItemNamed
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import kotlin.random.Random

/**
 * The Ancient chest's rewards (OSRS 539 raids_rewards; tsps 'The ancient chest opens interface 539 (Take, Take-all, Bank-all,
 * Discard-all); unclaimed loot is placed on the ground on leaving'). Loot = CoxLoot (Wiki numbers), one list per raider, kept until
 * claimed. Components: rebuilt slots 24..29 (items) + 30 (the reward book = dark journal), static buttons 6 Bank-all, 8 Take-all,
 * 10 Discard-all (OSRS 539:6/8/10 ops).
 */
object CoxRewards {
    const val FIRST_SLOT = 24
    const val SLOTS = 6
    const val BOOK = 30
    const val BANK_ALL = 6
    const val TAKE_ALL = 8
    const val DISCARD_ALL = 10
    /** The steel border's close button (539:0..11 + border 12..23). */
    const val CLOSE = 23
    private const val OP_TAKE = 1 shl 1
    /** OSRS raids_rewards.if3: Bank-all and Discard-all are op 6, Take-all op 1. */
    private const val OP6 = 1 shl 6
    private const val OP_EXAMINE = 1 shl 2

    /** Option 2 of an item slot (OSRS op 10 "Examine"; the 667 port lists it second). */
    const val EXAMINE_OP = 2

    /** Local item id + amount + noted, per raider (lower-case name). */
    class Reward(val item: Int, val amount: Int)

    private val pending = java.util.concurrent.ConcurrentHashMap<String, MutableList<Reward>>()

    /** Completed raids per account (Collection Log / Drop Viewer count, like ToaChest.COMPLETIONS). */
    val COMPLETIONS = gg.rsmod.game.model.attr.AttributeKey<Int>(persistenceKey = "cox_completions")

    /**
     * COX-TESTGATEN/18 (owner 07-12 'uitreiken zoals OSRS'): Challenge Mode completions, counted apart from the normal raid (OSRS Wiki
     * Chambers_of_Xeric/Challenge_Mode). Challenge Mode is not built yet (besluit 2a): nothing raises this until it is, so the capes and
     * the dust below stay unobtainable - exactly like OSRS without Challenge Mode.
     */
    val CM_COMPLETIONS = gg.rsmod.game.model.attr.AttributeKey<Int>(persistenceKey = "cox_cm_completions")

    /** OSRS Wiki Xeric's guard .. Xeric's champion: Captain Rimor's cape per Challenge Mode completion count (OSRS id -> needed). */
    val XERIC_CAPES = listOf(22388 to 100, 22390 to 500, 22392 to 1000, 22394 to 1500, 22396 to 2000)

    /** The capes (OSRS ids) a player with [cmCompletions] may claim. */
    fun claimableCapes(cmCompletions: Int): List<Int> = XERIC_CAPES.filter { cmCompletions >= it.second }.map { it.first }

    /** OSRS Wiki Metamorphic_dust: Challenge Mode under the time limit, 1/400 per eligible raider (also when already owned). */
    const val METAMORPHIC_DUST = 22386
    const val METAMORPHIC_DUST_CHANCE = 400

    fun rollsMetamorphicDust(challengeMode: Boolean, underTimeLimit: Boolean, roll: Int): Boolean =
        challengeMode && underTimeLimit && roll == 0

    /**
     * RAID-REWARDS-OPTIES 10: the unclaimed chest is also in the player's save ('item:amount;...'), so a server restart between the Olm and
     * the last Take cannot lose it. Written together with the inventory/bank (one save); [recover] gives it back.
     */
    val UNCLAIMED = gg.rsmod.game.model.attr.AttributeKey<String>(persistenceKey = "cox_unclaimed_reward")

    fun encode(list: List<Reward>): String = list.joinToString(";") { "${it.item}:${it.amount}" }

    fun decode(text: String): List<Reward> =
        text.split(';').filter { it.isNotEmpty() }.map { e -> e.split(':').let { Reward(it[0].toInt(), it[1].toInt()) } }

    private fun remember(player: Player, list: List<Reward>) {
        if (list.isEmpty()) player.attr.remove(UNCLAIMED) else player.attr[UNCLAIMED] = encode(list)
        player.persistNow()
    }

    /**
     * Login: whoever is not put back in the raid (server restart, or the raid closed because the last raider logged out at the chest) gets
     * the saved chest in the private storage unit, like leaving the raid.
     */
    fun recover(player: Player, rejoins: Boolean) {
        if (rejoins) return
        pending.remove(player.username.lowercase()); uniqueFinders.remove(player.username.lowercase())
        val saved = player.attr[UNCLAIMED] ?: return
        val list = decode(saved)
        player.attr.remove(UNCLAIMED)
        if (list.isEmpty()) return
        CoxStorage.addUnclaimed(player, list.map { it.item to it.amount })
        log(player, list.map { it.item to it.amount })
        player.persistNow()
    }

    fun has(player: Player): Boolean = pending[player.username.lowercase()]?.isNotEmpty() == true

    /** Raiders whose chest holds a unique (the purple light, CoxChest). */
    private val uniqueFinders = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun hadUnique(player: Player): Boolean = player.username.lowercase() in uniqueFinders

    /**
     * The raid is complete: the team's uniques (by team points) go to raiders weighted by personal points; everybody else rolls commons.
     * [owned] answers whether a raider already owns an OSRS item (ancient tablet, dark journal).
     */
    fun generate(raid: CoxRaid, raiders: List<Player>, random: Random = Random.Default, owned: (Player, Int) -> Boolean = { _, _ -> false }) {
        val byName = raiders.associateBy { it.username.lowercase() }
        val points = byName.keys.associateWith { raid.points[it] ?: 0 }
        val uniques = HashMap<String, CoxLoot.Unique>()
        val petRolls = HashSet<String>()
        CoxLoot.uniqueRolls(raid.totalPoints(), random).forEach { petRoll ->
            val who = CoxLoot.pickReceiver(points.filterKeys { it !in uniques }, random) ?: return@forEach
            uniques[who] = CoxLoot.pickUnique(random)
            if (petRoll) petRolls += who
        }
        uniqueFinders.removeAll(byName.keys)
        uniqueFinders.addAll(uniques.keys)
        announce(raiders, uniques)
        byName.forEach { (name, player) ->
            player.attr[COMPLETIONS] = (player.attr[COMPLETIONS] ?: 0) + 1
            // DMM-ARMAGEDDON D4: Deadman Points per completion (first 10x, half after 100).
            val dp = gg.rsmod.plugins.content.mechanics.deadman.BossDeadmanPoints
            dp.award(player, "Chambers of Xeric", dp.COX, player.attr[COMPLETIONS] ?: 0)
            val drops = CoxLoot.chest(uniques[name], points[name] ?: 0, owned(player, CoxLoot.ANCIENT_TABLET), owned(player, CoxLoot.DARK_JOURNAL), random, name in petRolls)
            pending[name] = drops.mapNotNull { d ->
                val local = CoxLootItems.local(d.osrs) ?: return@mapNotNull null
                val id = if (d.noted) player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, local).noteLinkId.takeIf { it > 0 } ?: local else local
                Reward(id, d.amount)
            }.toMutableList()
            remember(player, pending.getValue(name))
        }
    }

    /** OSRS Wiki Ancient chest: a unique is announced in the game chat. Text and colours: Zenyte RaidRewards + Kronos XericRewards. */
    private fun announce(raiders: List<Player>, uniques: Map<String, CoxLoot.Unique>) {
        if (uniques.isEmpty()) return
        val type = gg.rsmod.plugins.api.ChatMessageType.FRIENDS_CHAT_NOTIFICATION
        val names = raiders.associate { it.username.lowercase() to it.username }
        val lines = specialLoot(uniques.map { (who, unique) -> (names[who] ?: who) to unique.name })
        raiders.forEach { p -> lines.forEach { p.message(it, type) } }
    }

    fun specialLoot(found: List<Pair<String, String>>): List<String> =
        if (found.isEmpty()) emptyList()
        else listOf("<col=ef20ff>Special loot:</col>") + found.map { (who, item) -> "<col=ef20ff>$who - </col><col=ff0000>$item</col>" }

    fun open(player: Player) {
        val iface = CoxInterfaces.of(CoxInterfaces.REWARDS) ?: return
        player.openInterface(iface, InterfaceDestination.MAIN_SCREEN)
        gg.rsmod.plugins.content.mechanics.hud.LootTracker.raid(player, "Chambers of Xeric", "cox:${player.attr[COMPLETIONS] ?: 0}",
            pending[player.username.lowercase()].orEmpty().map { gg.rsmod.game.model.item.Item(it.item, it.amount) })
        // RAID-REWARDS-OPTIES: without IF_SETEVENTS the client shows no Take / Examine on the items (OSRS raids_rewards_drawitem 1582).
        (FIRST_SLOT until FIRST_SLOT + SLOTS).plus(BOOK).forEach { player.setInterfaceEvents(iface, it, -1..-1, OP_TAKE or OP_EXAMINE) }
        listOf(CLOSE, TAKE_ALL).forEach { player.setInterfaceEvents(iface, it, -1..-1, OP_TAKE) }
        listOf(BANK_ALL, DISCARD_ALL).forEach { player.setInterfaceEvents(iface, it, -1..-1, OP6) }
        draw(player, iface)
    }

    private fun draw(player: Player, iface: Int) {
        val list = pending[player.username.lowercase()].orEmpty()
        val journal = CoxLootItems.local(CoxLoot.DARK_JOURNAL)
        val book = list.firstOrNull { it.item == journal }
        val items = list.filter { it !== book }
        for (s in 0 until SLOTS) {
            val r = items.getOrNull(s)
            if (r == null) player.setComponentHidden(iface, FIRST_SLOT + s, true)
            else { player.setComponentItemNamed(iface, FIRST_SLOT + s, r.item, r.amount); player.setComponentHidden(iface, FIRST_SLOT + s, false) }
        }
        if (book == null) player.setComponentHidden(iface, BOOK, true)
        else { player.setComponentItemNamed(iface, BOOK, book.item, 1); player.setComponentHidden(iface, BOOK, false) }
    }

    /** A click in the window: an item slot (option 1 Take, 2 Examine) or one of the three buttons. */
    fun click(player: Player, component: Int, option: Int = 1) {
        val iface = CoxInterfaces.of(CoxInterfaces.REWARDS) ?: return
        if (component == CLOSE) { player.closeInterface(iface); return }
        val key = player.username.lowercase()
        val list = pending[key] ?: return
        val journal = CoxLootItems.local(CoxLoot.DARK_JOURNAL)
        val book = list.firstOrNull { it.item == journal }
        val items = list.filter { it !== book }
        if (option == EXAMINE_OP && (component == BOOK || component in FIRST_SLOT until FIRST_SLOT + SLOTS)) {
            val r = if (component == BOOK) book else items.getOrNull(component - FIRST_SLOT)
            if (r != null) player.world.sendExamine(player, r.item, gg.rsmod.game.model.ExamineEntityType.ITEM)
            return
        }
        when (component) {
            // HERCONTROLE-COX/21: one 'not enough space' line for the whole click, not one per stack left in the chest.
            TAKE_ALL -> if (list.toList().map { take(player, list, it, warn = false) }.any { !it }) player.message(NO_SPACE)
            BANK_ALL -> bankAll(player, list)
            DISCARD_ALL -> {
                // A unique is one click away from gone: ask first (OSRS asks for the ToA chest: OpenRune ToaRewardScript.discardAll).
                player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
                    val sure = options("Yes, discard them all.", "No, keep them.", title = "Are you sure you wish to discard all the items?") == 1
                    if (sure && pending[key] === list) { list.clear(); changed(player, key, list, iface) }
                }
                return
            }
            BOOK -> book?.let { take(player, list, it) }
            in FIRST_SLOT until FIRST_SLOT + SLOTS -> items.getOrNull(component - FIRST_SLOT)?.let { take(player, list, it) }
        }
        changed(player, key, list, iface)
    }

    private fun changed(player: Player, key: String, list: MutableList<Reward>, iface: Int) {
        if (list.isEmpty()) { pending.remove(key); uniqueFinders.remove(key) }
        remember(player, list)
        draw(player, iface)
        CoxChest.refresh(player)
    }

    /** Same rules as the ToA chest: the Deadman bank PIN, banknotes go in as the item itself, and the Collection Log counts them. */
    private fun bankAll(player: Player, list: MutableList<Reward>) {
        if (gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.denyBank(player)) return
        list.toList().forEach { r ->
            val def = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, r.item)
            val id = if (def != null && def.noted && def.noteLinkId > 0) def.noteLinkId else r.item
            if (player.bank.add(id, r.amount).hasSucceeded()) { list.remove(r); log(player, listOf(r.item to r.amount)) }
        }
    }

    const val NO_SPACE = "You don't have enough inventory space."

    /** True when [r] went into the inventory; [warn] = say so when it did not (single-item takes). */
    internal fun take(player: Player, list: MutableList<Reward>, r: Reward, warn: Boolean = true): Boolean {
        if (player.inventory.add(r.item, r.amount).hasSucceeded()) { list.remove(r); log(player, listOf(r.item to r.amount)); return true }
        if (warn) player.message(NO_SPACE)
        return false
    }

    /**
     * COX-TESTGATEN 17 (02-12): the Collection Log page 'Chambers of Xeric' (CollectionLogPages.COX, 23 OSRS slots) is filled as the
     * items leave the Ancient chest - taken into the inventory, or moved into the private storage unit on leaving - like ToaChest.
     * CollectionLog.record keeps only the page's log items (no runes/herbs) and unnotes noted commons.
     */
    private fun log(player: Player, items: List<Pair<Int, Int>>) {
        runCatching { gg.rsmod.plugins.content.quests.tab.CollectionLog.record(player, gg.rsmod.plugins.content.quests.tab.CollectionLogPages.COX, items) }
    }

    /** Leaving with unclaimed loot: it is placed on the ground (tsps rsprox) where the raider leaves. */
    fun dropUnclaimed(player: Player, world: World) {
        uniqueFinders.remove(player.username.lowercase())
        val list = pending.remove(player.username.lowercase()) ?: return
        player.attr.remove(UNCLAIMED)
        // OSRS Wiki 'Storage unit' (30107, by the mountain's bank chest): it holds 'any rewards the player did not retrieve from the ancient
        // chest at the end of the raid' - into the account's private storage, not on the ground.
        CoxStorage.addUnclaimed(player, list.map { it.item to it.amount })
        log(player, list.map { it.item to it.amount })
    }
}
