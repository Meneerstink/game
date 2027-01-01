package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.DropViewerInterfaceTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestIds
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld

/**
 * The Drop Viewer, v7 (owner 23-12, screens/DROPVIEWER-VOORSTEL-2312/voorstel-2.png GOEDGEKEURD): the OSRS Combat Achievements window.
 *  - The list: cards of the Bosses, Monsters, Deadman or Clues ([Category], burger menu) with the Collection Log progress, and a search field.
 *  - The entry: tabs Drops / Overview, the turning model, Combat Level and Kill Count, buttons Collection Log / Show on map / Wiki.
 *
 * The window and its clientscripts: [DropViewerInterfaceTool]. What can drop and how likely: [DropSources] (the reward code's own numbers).
 * Typing happens in the window (client RspsUi): every change arrives as `::uisearch <text>` ([search]); a search finds entries by name
 * and, from three letters, items: a card for every entry that gives the item, with the player's own chance.
 */
object DropViewer {
    const val INTERFACE = DropViewerInterfaceTool.INTERFACE_ID

    val SELECTED = AttributeKey<String>(persistenceKey = "drop_viewer_selected")
    /** v6's favourite star; the approved v7 window has none. The keys stay, so a save keeps them. */
    val FAVOURITES = AttributeKey<String>(persistenceKey = "drop_viewer_favourites")
    val RECENT = AttributeKey<String>(persistenceKey = "drop_viewer_recent")

    enum class Category(val title: String, val group: DropSources.Group, val list: String) {
        BOSSES("Bosses", DropSources.Group.BOSSES, "Boss list"),
        MONSTERS("Monsters", DropSources.Group.MONSTERS, "Monster list"),
        DEADMAN("Deadman", DropSources.Group.DEADMAN, "Deadman list"),
        CLUES("Clues", DropSources.Group.CLUES, "Clue list"),
    }

    private val CATEGORY = AttributeKey<Category>()
    private val QUERY = AttributeKey<String>()
    private val PICKED_ITEM = AttributeKey<Int>()
    private val CARDS = AttributeKey<List<Card>>()
    private val OVERVIEW_TAB = AttributeKey<Boolean>()
    /** Counts the lists drawn: a long list still being sent stops when another one starts. */
    private val DRAWN = AttributeKey<Int>()

    private const val EVENTS_OP1 = 0x2

    /** The Deadman group: the chest and its guardian first, then the breach monsters by name. */
    private val DEADMAN_ORDER = listOf(DropSources.Kind.CHEST, DropSources.Kind.GUARDIAN, DropSources.Kind.BREACH)

    /** Entries only RuneScape 3 has (no OSRS Wiki page). */
    private val NOT_OSRS = setOf("glacor", "wildywyrm", "bork")

    private const val ORANGE = 0xff981f
    private const val WHITE = 0xffffff
    private const val GREEN = 0x0dc10d
    private const val YELLOW = 0xffff00
    private const val GREY = 0xa0a0a0

    private fun id(name: String): Int = DropViewerInterfaceTool.id(name)

    /**
     * N311 (owner 2026-10-24): the God Wars bodyguards stand right under their general in Bosses, a little indented, each with its
     * own drops - read from the bodyguards the server spawns with each general ([GodWarsBodyguards.BY_GENERAL]).
     */
    fun minionsOf(sources: List<DropSources.Source>, boss: DropSources.Source): List<DropSources.Source> {
        val guards = boss.npcs.flatMap { gg.rsmod.plugins.content.areas.godwars.GodWarsBodyguards.BY_GENERAL[it].orEmpty() }.map { it.id }
        return guards.mapNotNull { id -> sources.firstOrNull { it.group == DropSources.Group.MONSTERS && it.npcs.contains(id) } }.distinct()
    }

    fun isOpen(player: Player): Boolean = player.interfaces.isVisible(INTERFACE)

    fun favourites(player: Player): List<String> = (player.attr[FAVOURITES] ?: "").split(';').filter { it.isNotBlank() }

    fun recent(player: Player): List<String> = (player.attr[RECENT] ?: "").split(';').filter { it.isNotBlank() }

    fun categoryOf(source: DropSources.Source): Category = Category.values().firstOrNull { it.group == source.group } ?: Category.MONSTERS

    // ------------------------------------------------------------------ open, menu, buttons

    /** The Bosses list; with [key] that entry's own page. */
    fun open(player: Player, key: String? = null) {
        val chosen = DropSources.byKey(player, key)
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INTERFACE)
        val buttons = listOf("CLOSE", "BURGER", "LOG", "MAP", "WIKI", "TAB0", "TAB1", "BACK", "SEARCH_HIT", "SEARCH_CLEAR", "OVERLAY") + (0 until DropViewerInterfaceTool.MENU).map { "MENU$it" }
        buttons.forEach { player.setInterfaceEvents(INTERFACE, id(it), -1..-1, EVENTS_OP1) }
        player.attr.remove(PICKED_ITEM)
        player.attr.remove(CARDS)
        player.attr.remove(QUERY)
        toggleMenu(player, false)
        if (chosen != null) show(player, chosen.key) else showList(player, Category.BOSSES)
    }

    fun toggleMenu(player: Player, open: Boolean) {
        N108Ui.hidden(player, INTERFACE, id("OVERLAY"), !open)
        N108Ui.hidden(player, INTERFACE, id("MENU"), !open)
    }

    fun menuOpen(player: Player) = toggleMenu(player, true)

    fun menu(player: Player, index: Int) {
        toggleMenu(player, false)
        showList(player, Category.values().getOrNull(index) ?: return)
    }

    /** The button under the model: back to the list this entry stands in (a search stays). */
    fun back(player: Player) {
        val source = DropSources.byKey(player, player.attr[SELECTED])
        val category = player.attr[CATEGORY] ?: source?.let { categoryOf(it) } ?: Category.BOSSES
        if (player.attr[CARDS] != null) page(player, list = true, category) else showList(player, category)
    }

    private fun page(player: Player, list: Boolean, category: Category) {
        N108Ui.hidden(player, INTERFACE, id("PAGE"), list)
        N108Ui.hidden(player, INTERFACE, id("LIST"), !list)
        for (c in Category.values()) N108Ui.hidden(player, INTERFACE, id("MENU${c.ordinal}_ON"), c != category)
        if (list) {
            N108Ui.text(player, INTERFACE, id("TITLE"), "Drop Viewer - ${category.title}")
            val cards = player.attr[CARDS].orEmpty()
            player.runClientScript(DropViewerInterfaceTool.CARDS_HEIGHT, contentHeight(cards.size))
        } else {
            player.runClientScript(DropViewerInterfaceTool.PAGE_START)
        }
    }

    // ------------------------------------------------------------------ the list

    /** One card. [level] / [count] its two lines; [have] of [total] the Collection Log progress (total 0: no bar). */
    class Card(val source: DropSources.Source, val level: String, val count: String, val countColour: Int, val have: Int, val total: Int, val item: Int = -1)

    /** The Collection Log progress of [source]: every item of its page(s) once. */
    fun progress(player: Player, source: DropSources.Source): Pair<Int, Int> {
        val items = runCatching { CollectionLogPages.pagesFor(player, source.key).flatMap { it.items }.toSet() }.getOrDefault(emptySet())
        return items.count { CollectionLog.has(player, it) } to items.size
    }

    /** [found] = by a search over all the lists: there a boss and the same boss in a breach stand side by side, so the second one says so. */
    private fun card(player: Player, s: DropSources.Source, found: Boolean = false): Card {
        val (have, total) = progress(player, s)
        val level = when {
            found && s.kind == DropSources.Kind.BREACH -> "In a breach"
            s.level > 0 -> "Level: <col=ffffff>${s.level}</col>"
            s.kind == DropSources.Kind.TOA || s.kind == DropSources.Kind.COX -> "Raid"
            else -> ""
        }
        return Card(s, level, if (total > 0) "$have/$total" else "", if (have > 0) GREEN else GREY, have, total)
    }

    fun members(player: Player, category: Category): List<DropSources.Source> {
        val all = DropSources.all(player).filter { it.group == category.group }
        return when (category) {
            Category.BOSSES -> all.sortedBy { it.name.lowercase() }
            Category.MONSTERS -> all.sortedWith(compareBy({ it.name.lowercase() }, { it.level }))
            Category.DEADMAN -> all.sortedWith(compareBy({ DEADMAN_ORDER.indexOf(it.kind) }, { it.name.lowercase() }))
            Category.CLUES -> all
        }
    }

    /** The cards a search shows: names in the open list first, then the other lists, then (three letters) who drops the item. */
    fun buildCards(player: Player, category: Category, query: String): List<Card> {
        val q = query.trim().lowercase()
        if (q.length < 2) return members(player, category).map { card(player, it) }
        val out = ArrayList<Card>()
        for (c in listOf(category) + (Category.values().toList() - category)) {
            members(player, c).filter { DropViewerNames.matches(it.title, it.name, q) }.forEach { out += card(player, it, found = true) }
        }
        // What is meant first ("toa" is the raid, not a tortoise with toad crunchies); the order of the lists stays inside that.
        out.sortBy { if (DropViewerNames.meant(it.source.title, it.source.name, q)) 0 else 1 }
        if (q.length >= 3) {
            val index = DropSources.itemIndex(player)
            val items = index.names.filter { DropViewerNames.plain(it.value).contains(DropViewerNames.plain(q)) }.entries.sortedWith(compareBy({ !DropViewerNames.plain(it.value).startsWith(DropViewerNames.plain(q)) }, { it.value.lowercase() }))
            for ((item, name) in items) {
                for ((s, your, _) in index.sources[item].orEmpty().sortedByDescending { it.second }) {
                    if (out.size >= MAX_FOUND) return out
                    out += Card(s, wrapTwo(player.world, "p12_full", name, 74).first, N108Ui.chance(your), chanceColour(your), 0, 0, item)
                }
            }
        }
        return out
    }

    /** A search shows at most this many cards. */
    private const val MAX_FOUND = 150
    /** Cards sent per tick: the first screens at once, the rest of the Monsters in the ticks after it. */
    private const val CARDS_PER_TICK = 75

    fun contentHeight(cards: Int): Int = (cards + 2) / 3 * (DropViewerInterfaceTool.CARD_H + DropViewerInterfaceTool.CARD_GAP)

    fun showList(player: Player, category: Category) {
        player.attr.remove(QUERY)
        player.attr.remove(PICKED_ITEM)
        N108Ui.field(player, INTERFACE, id("SEARCH_TEXT"), id("SEARCH_HIT"), id("SEARCH_ON"), id("SEARCH_CLEAR"), "Name or item", "")
        drawCards(player, category)
    }

    private fun drawCards(player: Player, category: Category) {
        val cards = buildCards(player, category, player.attr[QUERY].orEmpty())
        player.attr[CATEGORY] = category
        player.attr[CARDS] = cards
        val drawn = (player.attr[DRAWN] ?: 0) + 1
        player.attr[DRAWN] = drawn
        page(player, list = true, category)
        player.runClientScript(DropViewerInterfaceTool.CARDS_START, contentHeight(cards.size))
        N108Ui.hidden(player, INTERFACE, id("NONE"), cards.isNotEmpty())
        if (cards.isEmpty()) {
            N108Ui.text(player, INTERFACE, id("NONE"), "There is nothing<br>that matches your search.")
            return
        }
        player.setInterfaceEvents(INTERFACE, id("CARDS"), 0..cards.size * DropViewerInterfaceTool.CARD_STRIDE, EVENTS_OP1)
        cards.take(CARDS_PER_TICK).forEachIndexed { i, c -> send(player, i, c) }
        if (cards.size <= CARDS_PER_TICK) return
        player.world.queue {
            var at = CARDS_PER_TICK
            while (at < cards.size) {
                wait(1)
                if (player.attr[DRAWN] != drawn || !isOpen(player)) return@queue
                for (i in at until minOf(at + CARDS_PER_TICK, cards.size)) send(player, i, cards[i])
                at += CARDS_PER_TICK
            }
        }
    }

    /** A card's name: bold, smaller when it is long, cut only when even that does not fit. */
    fun cardName(world: World, name: String): Pair<String, String> {
        val room = DropViewerInterfaceTool.CARD_W - 8
        if (N108Ui.b12(world, name) <= room) return name to "b12_full"
        return N108Ui.fit(world, "p11_full", name, room) to "p11_full"
    }

    private fun send(player: Player, index: Int, card: Card) {
        val world = player.world
        val s = card.source
        val T = DropViewerInterfaceTool
        val x = 4 + index % 3 * (T.CARD_W + T.CARD_GAP)
        val y = index / 3 * (T.CARD_H + T.CARD_GAP)
        val (name, font) = cardName(world, s.title)
        val bar = card.total > 0
        val complete = bar && card.have >= card.total
        val picture = picture(player, s, card.item)
        player.runClientScript(
            T.CARD, index * T.CARD_STRIDE, x, y,
            T.ART.getValue(if (bar) "card.png" else "card_plain.png"), T.ART.getValue(if (bar) "card_over.png" else "card_over_plain.png"),
            picture[0], picture[1], picture[2], picture[3], picture[4], picture[5],
            card.countColour, if (bar) T.CARD_BAR_W * card.have / card.total else 0, N108Ui.fontId(world, font),
            if (complete) "<col=0dc10d>$name</col>" else name, card.level, card.count, s.title,
        )
    }

    /** The boss photo of [s]; "The Mimic (elite)" and "The Mimic (78)" share the Mimic's, the Big Evil Chicken has the Evil Chicken's. */
    fun photoOf(s: DropSources.Source): Int? = DropViewerInterfaceTool.PHOTOS[s.name.lowercase().substringBefore(" (").removePrefix("big ")]

    /** kind (0 photo, 1 npc, 2 item, 3 model), id, zoom, x angle, y angle, animation. */
    private fun picture(player: Player, s: DropSources.Source, item: Int): IntArray {
        val world = player.world
        if (item >= 0) return intArrayOf(2, DropSources.picture(world, item), 0, 0, 0, -1)
        if (s.kind == DropSources.Kind.CHEST) {
            val model = chestModel(player)
            if (model >= 0) return intArrayOf(3, model, CHEST_ZOOM, CHEST_XAN, CHEST_YAN, -1)
        }
        if (s.modelItem >= 0) return intArrayOf(2, s.modelItem, 0, 0, 0, -1)
        photoOf(s)?.let { return intArrayOf(0, it, 0, 0, 0, -1) }
        return intArrayOf(1, maxOf(s.modelNpc, 0), headZoom(player, s.modelNpc), MODEL_XAN, MODEL_YAN, N108Ui.standAnim(world, s.modelNpc))
    }

    /** A click on a card ([child] = the clicked piece of it). */
    fun cardClick(player: Player, child: Int) {
        val card = player.attr[CARDS]?.getOrNull(child / DropViewerInterfaceTool.CARD_STRIDE) ?: return
        if (child < 0) return
        if (card.item >= 0) player.attr[PICKED_ITEM] = card.item else player.attr.remove(PICKED_ITEM)
        show(player, card.source.key)
    }

    /**
     * The chest's picture: the OPEN chest's model (loc 62947 -> 4970). The closed chest's (4969) carries the tall light beam over
     * it - fitted to the box, the chest itself came out a few pixels small at the bottom.
     */
    fun chestModel(player: Player): Int = N108Ui.locModel(player.world, DeadmanChestIds.openLoc)

    /** The chest's camera: a 4 x 4 loc seen from a little above (the client fits it to the box). */
    private const val CHEST_ZOOM = 2600
    private const val CHEST_XAN = 160

    /**
     * N283 (owner 2026-10-24: the model must not turn; "the preview can be better"): every model stands still, seen a little from
     * above and turned to a 3/4 view like the OSRS Wiki's pictures (client zoom2d units: 2048 = a full turn). `::dvangle` tunes it.
     */
    @Volatile var MODEL_XAN = 64
    @Volatile var MODEL_YAN = 1850
    /**
     * N319 (owner 2026-10-24: "de dmm chest wijst een andere richting op"): the chest model faces the camera at ~1338 (its lock
     * towards the viewer, checked with ::dvangle), the npc models at 0; turned the same 198 units as the npcs (1850 = -198): 1140.
     */
    @Volatile var CHEST_YAN = 1140

    /**
     * CoX (16-11): the Great Olm npc (OSRS 7554) is an invisible 8-vertex box (model 27997, alpha 254) - the head players see is the loc
     * OLM_HEAD 29881 (gameval ObjectID; its first model = the head). So the CoX entry shows that loc's model. `::dvzoom` with 7 numbers
     * tunes zoom / xan / yan live. 17-11 (testclient next to wiki File:Great_Olm.png, screens/GRAFISCH/dvolm/crops*.png): 4200/0 = head
     * straight on, larger zooms clip the model away; 5000/160/512 = three-quarter view like the wiki picture's head.
     */
    @Volatile var COX_ZOOM = 5000
    @Volatile var COX_XAN = 160
    @Volatile var COX_YAN = 512

    /** Model camera distance (client zoom2d: bigger = further away): base + per extra tile of npc size; the client fits it to its box. */
    @Volatile var HEAD_BASE = 1500
    @Volatile var HEAD_PER = 1100

    private fun size(player: Player, npc: Int) = player.world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npc)?.size ?: 1

    /** VORKATH-DROPFOTO (owner 1-1): from further away the client draws nothing (its far plane), and a 7 x 7 npc came out at 8100. */
    private const val HEAD_MAX = 5000

    fun headZoom(player: Player, npc: Int): Int = minOf(HEAD_MAX, HEAD_BASE + HEAD_PER * (size(player, npc) - 1))

    // ------------------------------------------------------------------ the entry page

    fun show(player: Player, key: String) {
        val source = DropSources.byKey(player, key) ?: return
        player.attr[SELECTED] = key
        if (player.attr[CARDS] == null) player.attr[CATEGORY] = categoryOf(source)
        page(player, list = false, player.attr[CATEGORY] ?: categoryOf(source))
        drawHead(player, source)
        drawRows(player, source)
        tab(player, 0)
        QuestTab.refreshDropsPanel(player)
    }

    fun tab(player: Player, index: Int) {
        val i = INTERFACE
        for (t in 0..1) N108Ui.hidden(player, i, id("TAB${t}_ON"), t != index)
        N108Ui.hidden(player, i, id("ROWS"), index != 0)
        N108Ui.hidden(player, i, id("ROWS_SCROLLBAR"), index != 0)
        N108Ui.hidden(player, i, id("OVERVIEW"), index != 1)
        N108Ui.hidden(player, i, id("EMPTY"), index != 0 || player.attr[NO_DROPS] != true)
    }

    private val NO_DROPS = AttributeKey<Boolean>()

    /** The page's three buttons stand against the right edge; one that does not apply is not there. */
    private val BUTTONS_RIGHT = 470
    private const val BUTTON_STEP = 55
    private const val NAME_X = 10

    fun hasWiki(source: DropSources.Source): Boolean = source.kind != DropSources.Kind.CHEST && source.name.lowercase() !in NOT_OSRS

    private fun drawHead(player: Player, source: DropSources.Source) {
        val world = player.world
        val i = INTERFACE
        N108Ui.text(player, i, id("TITLE"), "Drop Viewer - ${source.title}")
        val (have, total) = progress(player, source)
        N108Ui.text(player, i, id("BAR_TEXT"), if (total > 0) "Collection Log: $have/$total" else "Not in the Collection Log")
        N108Ui.size(player, i, id("BAR_FILL"), if (total > 0) 458 * have / total else 0, 27)
        val place = DropViewerPlaces.of(world, source)
        var x = BUTTONS_RIGHT
        for ((name, there) in listOf("WIKI" to hasWiki(source), "MAP" to (place != null), "LOG" to (total > 0))) {
            N108Ui.hidden(player, i, id(name), !there)
            if (!there) continue
            x -= if (x == BUTTONS_RIGHT) BUTTON_STEP - 5 else BUTTON_STEP
            N108Ui.pos(player, i, id(name), x, 75)
        }
        N108Ui.text(player, i, id("NAME"), N108Ui.fit(world, "b12_full", source.title, x - 5 - NAME_X))
        // Model: the npc; the Deadman's Chest its own loc model (N277, owner 2026-10-24 - it showed Zemouregal before).
        val chestModel = if (source.kind == DropSources.Kind.CHEST) chestModel(player) else -1
        val modelNpc = if (source.kind == DropSources.Kind.CHEST && chestModel < 0) DeadmanChestIds.guardianNpc else source.modelNpc
        val coxModel = if (source.kind == DropSources.Kind.COX) {
            gg.rsmod.plugins.content.activity.cox.CoxIds.loc(29881)?.let { N108Ui.locModel(world, it) } ?: -1
        } else -1
        val model = id("MODEL")
        val hash = N108Ui.hash(i, model)
        N108Ui.hidden(player, i, model, source.modelItem < 0 && coxModel < 0 && chestModel < 0 && modelNpc <= 0)
        // Owner 23-12: the model turns, slowly and evenly (client RspsUi: about 21 s a turn).
        if (source.modelItem >= 0) {
            N108Ui.item(player, i, model, source.modelItem, N108Ui.NO_COUNT)
            N108Ui.anim(player, i, model, -1)
        } else if (coxModel >= 0) {
            N108Ui.plainModel(player, hash, coxModel, COX_ZOOM, COX_XAN, true, COX_YAN)
            N108Ui.anim(player, i, model, -1)
        } else if (chestModel >= 0) {
            N108Ui.plainModel(player, hash, chestModel, CHEST_ZOOM, CHEST_XAN, true, CHEST_YAN)
            N108Ui.anim(player, i, model, -1)
        } else if (modelNpc > 0) {
            N108Ui.models(player, listOf(N108Ui.Model(hash, modelNpc, headZoom(player, modelNpc), MODEL_XAN, true, MODEL_YAN)))
            N108Ui.anim(player, i, model, N108Ui.standAnim(world, modelNpc))
        }
        val stats = stats(player, source)
        N108Ui.text(player, i, id("STAT1"), stats.getOrElse(0) { "" })
        N108Ui.text(player, i, id("STAT2"), stats.getOrElse(1) { "" })
        N108Ui.text(player, i, id("BACK_TEXT"), (player.attr[CATEGORY] ?: categoryOf(source)).list)
        N108Ui.text(player, i, id("OVERVIEW"), overview(player, source, place).joinToString("<br>"))
    }

    /** The lines under the model: the combat level (when it has one) and how often. */
    fun stats(player: Player, source: DropSources.Source): List<String> {
        val kc = N108Ui.number(KillCounts.get(player, source.key))
        fun line(label: String, value: String) = "$label: <col=ffffff>$value</col>"
        val count = when (source.kind) {
            DropSources.Kind.CHEST -> line("Opened", kc)
            DropSources.Kind.BARROWS -> line("Chests", kc)
            DropSources.Kind.GRUBBY, DropSources.Kind.KEY_CHEST -> line("Opened", kc)
            DropSources.Kind.CLUE -> line("Caskets opened", kc)
            DropSources.Kind.TEMPOROSS -> line("Subdued", kc)
            DropSources.Kind.IMPLING_JAR -> null
            DropSources.Kind.TOA -> line("Raids", N108Ui.number(player.attr[gg.rsmod.plugins.content.activity.toa.ToaChest.COMPLETIONS] ?: 0))
            DropSources.Kind.COX -> line("Raids", N108Ui.number(player.attr[gg.rsmod.plugins.content.activity.cox.CoxRewards.COMPLETIONS] ?: 0))
            else -> line("Kill Count", kc)
        }
        return listOfNotNull(if (source.level > 0) line("Combat Level", "${source.level}") else null, count)
    }

    /** The Overview tab: where it is, what the drop rate is here and what the chances stand for. */
    fun overview(player: Player, source: DropSources.Source, place: DropViewerPlaces.Place?): List<String> {
        fun line(label: String, value: String) = "$label: <col=ffffff>$value</col>"
        val out = ArrayList<String>()
        when (source.kind) {
            DropSources.Kind.CHEST -> {
                val active = DeadmanChestWorld.activeTimed()
                out += if (active != null) line("Now at", QuestTab.placeLabel(player.world, active.name, 200))
                else if (DeadmanChestWorld.ticksUntilTimed >= 0) line("Next in", DeadmanTabValues.duration((DeadmanChestWorld.ticksUntilTimed * 6L + 9) / 10))
                else line("Appears", "every 30 min, random spot")
            }
            DropSources.Kind.BREACH -> out += line("Appears", if (place != null) "in the breach open now" else "in a Deadman breach")
            DropSources.Kind.IMPLING_JAR -> out += line("Chances", "for the loot of one jar")
            DropSources.Kind.TOA -> out += line("Chances", "solo Normal, ${N108Ui.number(DropSources.TOA_REFERENCE_POINTS)} points")
            DropSources.Kind.COX -> out += line("Chances", "solo, ${N108Ui.number(DropSources.COX_REFERENCE_POINTS)} points")
            DropSources.Kind.BARROWS -> out += line("Chances", "with all six brothers killed")
            DropSources.Kind.CLUE -> out += line("Chances", "for one casket, the amount is per roll")
            else -> {}
        }
        if (place != null && place.entrance) out += line("Map", "shows the entrance")
        else if (place != null) {
            out += line("Wilderness", if (place.wilderness > 0) "level ${place.wilderness}" else "no")
            out += line("Combat", if (place.multi) "multi-way" else "single-way")
            out += line("Area", if (place.safe) "<col=0dc10d>safe</col>" else "<col=ff5a3c>dangerous</col>")
        }
        val guards = minionsOf(DropSources.all(player), source)
        if (guards.isNotEmpty()) out += line("Bodyguards", guards.joinToString(", ") { it.name })
        out += ""
        val (a, b, c) = rateLine(player, source)
        out += "$a: <col=ffffff>$b</col>"
        out += "<col=ffffff>$c</col>"
        return out
    }

    /**
     * "Drop rate", the factor ("2x for everyone") and where it counts - the same for every player since XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29);
     * only the Trinket of fortuity adds to it, at bosses. A source without a boost says so.
     */
    fun rateLine(player: Player, source: DropSources.Source): Triple<String, String, String> {
        fun x(rate: Double) = "${AnnihilationTier.format(rate)}x"
        return when (source.kind) {
            DropSources.Kind.NPC, DropSources.Kind.BREACH, DropSources.Kind.BARROWS, DropSources.Kind.JAD -> {
                val rate = sourceRate(player, source)
                val cyclops = source.npcs.any { it in gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildDefenders.CYCLOPES }
                val rest = when {
                    cyclops -> "Defenders ${x(gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildDefenders.RATE)}, clue scrolls 1x"
                    source.kind == DropSources.Kind.NPC -> "Charms ${x(rate + AnnihilationTier.CHARM_RATE - AnnihilationTier.DROP_RATE)}, clue scrolls 1x"
                    else -> "On rare drops"
                }
                Triple("Drop rate", x(rate) + if (rate > AnnihilationTier.DROP_RATE) " with your trinket" else " for everyone", rest)
            }
            DropSources.Kind.COX -> Triple("Drop rate", x(gg.rsmod.plugins.content.activity.cox.CoxLoot.UNIQUE_RATE) + " for everyone", "On the unique items")
            DropSources.Kind.TOA -> Triple("Drop rate", x(gg.rsmod.plugins.content.activity.toa.core.ToaLoot.PURPLE_RATE) + " for everyone", "On the unique items")
            DropSources.Kind.CLUE, DropSources.Kind.MIMIC -> Triple("Drop rate", x(gg.rsmod.plugins.content.scrolls.ClueRewardCatalogue.UNIQUE_RATE) + " for everyone", "On the unique items")
            DropSources.Kind.TEMPOROSS -> Triple("Drop rate", x(gg.rsmod.plugins.content.activity.tempoross.TemporossRewards.UNIQUE_RATE) + " for everyone", "On the unique items")
            else ->
                if (source.key == UnlockChests.BIG.key) Triple("Drop rate", "${gg.rsmod.plugins.content.skills.slayer.LarransChests.DAGONHAI_RATE}x for everyone", "On the Dagon'hai robes")
                else Triple("Drop rate", "1x", "No boost here")
        }
    }

    /** A quantity written out: "5000-25000" -> "5,000-25,000". */
    fun qtyLabel(quantity: String): String =
        quantity.replace(",", "").split('-').joinToString("-") { p -> p.trim().toIntOrNull()?.let { String.format(java.util.Locale.US, "%,d", it) } ?: p }

    // ------------------------------------------------------------------ the lines

    /** One row of the table: a group heading ([header]) or a line at [level] (1 = inside a drop table, 2 = a table in a table). */
    class Row(val line: DropSources.Line?, val level: Int, val header: String? = null)

    /** The source's uniques: the items of its Collection Log page(s) (a boss's OSRS log list; none for the chest and breaches). */
    fun uniques(player: Player, source: DropSources.Source): Set<Int> {
        if (source.kind == DropSources.Kind.CHEST || source.kind == DropSources.Kind.BREACH || source.kind == DropSources.Kind.GUARDIAN) return emptySet()
        return runCatching { CollectionLogPages.pagesFor(player, source.key).flatMap { it.items }.toSet() }.getOrDefault(emptySet())
    }

    /**
     * N279 (owner 2026-10-24, design B5): the lines in their groups ([DropGroups]), each under its heading, the rarest first; every
     * drop table is open, its lines indented right under it. What always drops stands on top.
     */
    fun rowsOf(player: Player, source: DropSources.Source, view: DropSources.View): List<Row> {
        val out = ArrayList<Row>()
        fun add(line: DropSources.Line, level: Int) {
            out += Row(line, level)
            if (line.tag == DropSources.Tag.TABLE) line.kids.sortedWith(DropGroups.RAREST_FIRST).forEach { add(it, level + 1) }
        }
        if (view.always.isNotEmpty()) {
            out += Row(null, 0, DropGroups.Group.ALWAYS.title)
            view.always.forEach { add(it, 0) }
        }
        for ((group, lines) in DropGroups.grouped(player.world, view.lines, uniques(player, source))) {
            out += Row(null, 0, group.title)
            lines.forEach { add(it, 0) }
        }
        return out
    }

    /** Green what always drops, yellow 1/100 and rarer, grey no chance (a chest pet the player owns), else white. */
    fun chanceColour(p: Double): Int = when {
        p >= 0.9999 -> GREEN
        p <= 0.0 -> GREY
        p <= 0.0100001 -> YELLOW
        else -> WHITE
    }

    /** Where a row's name starts (one table deeper = 10 px more) and how much room it has before the amount. */
    const val ROW_NAME_X = 33
    const val INDENT = 10

    fun nameRoom(level: Int, amountWidth: Int = 0): Int =
        DropViewerInterfaceTool.AMOUNT_RIGHT - (if (amountWidth > 0) amountWidth + 6 else 0) - ROW_NAME_X - level * INDENT

    /**
     * [text] in [font] on one line, else two lines broken between words - at the break that makes the two lines most even
     * ("Deadman emblem" over "(tier 1)", not "Deadman emblem (tier" over "1)"); the flag says whether it had to be cut.
     */
    fun wrapTwo(world: gg.rsmod.game.model.World, font: String, text: String, room: Int): Pair<String, Boolean> {
        if (N108Ui.textWidth(world, font, text) <= room) return text to false
        val words = text.split(' ')
        val even = (1 until words.size).mapNotNull { k ->
            val a = words.take(k).joinToString(" ")
            val b = words.drop(k).joinToString(" ")
            val wa = N108Ui.textWidth(world, font, a)
            val wb = N108Ui.textWidth(world, font, b)
            if (wa <= room && wb <= room) Triple(a, b, maxOf(wa, wb)) else null
        }.minByOrNull { it.third }
        if (even != null) return "${even.first}<br>${even.second}" to false
        var first = ""
        var at = 0
        while (at < words.size) {
            val next = if (first.isEmpty()) words[at] else "$first ${words[at]}"
            if (N108Ui.textWidth(world, font, next) > room) break
            first = next
            at++
        }
        if (first.isEmpty()) return N108Ui.fit(world, font, text, room) to true
        val rest = words.drop(at).joinToString(" ")
        val second = N108Ui.fit(world, font, rest, room)
        return "$first<br>$second" to (second != rest)
    }

    /** A row's name as drawn: its text (lines joined with <br>), font and amount. */
    class RowText(val text: String, val font: String, val cut: Boolean, val amount: String, val note: String? = null)

    /** The name in p12 on one line with the amount written out; else the amount in thousands; else the name smaller, then on two lines. */
    fun rowText(world: World, l: DropSources.Line, level: Int): RowText {
        // SPELER-20261230-9: an explanation that does not fit behind the name stood there cut off, twice as high; it goes to the mouse-over text.
        val full = l.name + (l.note?.let { " ($it)" } ?: "")
        val amounts = if (l.tag == DropSources.Tag.TABLE) listOf("") else listOf(qtyLabel(l.quantity), qtyText(world, l.quantity)).distinct()
        fun room(amount: String) = nameRoom(level, if (amount.isEmpty()) 0 else N108Ui.textWidth(world, "p12_full", amount))
        for ((name, note) in listOf(full to null, l.name to l.note).distinct()) for (font in listOf("p12_full", "p11_full")) {
            for (amount in amounts) if (N108Ui.textWidth(world, font, name) <= room(amount)) return RowText(name, font, false, amount, note)
        }
        for (amount in amounts) {
            val (text, cut) = wrapTwo(world, "p11_full", l.name, room(amount))
            if (!cut || amount == amounts.last()) return RowText(text, "p11_full", cut, amount, l.note)
        }
        error("a row has an amount")
    }

    /**
     * N309 (owner 2026-10-24, A): the short quantity - whole while it is narrow, else every number of 1,000 and more in thousands
     * ("9000-11000" -> "9K-11K"); a range that is still wide carries the K once ("20500-21000" -> "20.5-21K").
     */
    fun qtyText(world: gg.rsmod.game.model.World, quantity: String): String {
        val q = quantity.replace(",", "")
        if (N108Ui.p11(world, q) <= QTY_ROOM) return q
        val parts = q.split('-').map { it.trim() }
        val numbers = parts.map { it.toIntOrNull() }
        fun k(n: Int) = if (n % 1000 == 0) "${n / 1000}" else String.format(java.util.Locale.ROOT, "%.1f", n / 1000.0).removeSuffix(".0")
        val ks = parts.indices.map { i -> numbers[i]?.let { n -> if (n < 1000) "$n" else k(n) + "K" } ?: parts[i] }
        val each = ks.joinToString("-")
        if (N108Ui.p11(world, each) <= QTY_ROOM) return each
        if (numbers.none { it == null || it < 1000 }) {
            val shared = numbers.joinToString("-") { k(it!!) } + "K"
            if (N108Ui.p11(world, shared) <= QTY_ROOM) return shared
        }
        return each
    }

    const val QTY_ROOM = 46

    /** The mouse-over text of a row: a cut name in full, a drop table's explanation, the normal chance. */
    fun tipOf(l: DropSources.Line, text: RowText): List<String> =
        listOfNotNull(
            if (text.cut) l.name else null,
            text.note,
            l.sub,
            "Normal chance: ${N108Ui.chance(l.normal)}",
        )

    private fun drawRows(player: Player, source: DropSources.Source) {
        val world = player.world
        val T = DropViewerInterfaceTool
        val rows = rowsOf(player, source, DropSources.view(player, source, sourceRate(player, source)))
        val picked = player.attr[PICKED_ITEM]
        player.runClientScript(T.ROWS_START)
        val p11 = N108Ui.fontId(world, "p11_full")
        val p12 = N108Ui.fontId(world, "p12_full")
        var child = 0
        var y = 0
        var stripe = 0
        for (row in rows) {
            val l = row.line
            if (l == null) {
                player.runClientScript(T.HEADING, child, y, row.header.orEmpty())
                child += T.HEADING_STRIDE
                y += T.HEADING_H
                stripe = 0
                continue
            }
            val text = rowText(world, l, row.level)
            val tip = tipOf(l, text)
            val found = picked != null && l.item == picked && l.tag != DropSources.Tag.TABLE
            // Transparency of the white stripe: 242 = 5 %; the item the player searched for stands out.
            val shade = if (found) 200 else if (stripe % 2 == 1) 242 else 255
            player.runClientScript(
                T.ROW, child, y, shade, DropSources.picture(world, l.item), row.level * INDENT,
                if (text.font == "p11_full") p11 else p12, 11, chanceColour(l.your),
                tip.maxOf { N108Ui.textWidth(world, "p12_full", it) } + 12, tip.size * 14 + 6, maxOf(DropSources.pictureAmount(l.quantity), 1),
                text.text, text.amount, N108Ui.chance(l.your), tip.joinToString("<br>"),
            )
            child += T.ROW_STRIDE
            y += T.ROW_H
            stripe++
        }
        player.runClientScript(T.ROWS_END, y)
        player.attr[NO_DROPS] = rows.isEmpty()
        if (rows.isEmpty()) N108Ui.text(player, INTERFACE, id("EMPTY"), "${source.title} drops nothing.")
    }

    // ------------------------------------------------------------------ search, map, log

    /** `::uisearch <text>` from the window's text field (client RspsUi). */
    fun search(player: Player, text: String) {
        if (!isOpen(player)) return
        val q = text.take(30)
        if (q == (player.attr[QUERY] ?: "")) return
        player.attr[QUERY] = q
        val start = System.nanoTime()
        drawCards(player, player.attr[CATEGORY] ?: Category.BOSSES)
        val ms = (System.nanoTime() - start) / 1_000_000
        if (ms > 50) gg.rsmod.game.Server.logger.info("Drop Viewer search '{}' took {} ms.", q, ms)
    }

    fun showOnMap(player: Player) {
        val source = DropSources.byKey(player, player.attr[SELECTED]) ?: return
        val place = DropViewerPlaces.of(player.world, source) ?: return
        val tile = WorldMapAreas.visible(player.world, DropViewerPlaces.mapTile(player.world, source, place))
        if (tile == null) {
            player.message("The world map doesn't show the place of ${source.title}.")
            return
        }
        WorldMapPoint.open(player, tile, zoom = true)
    }

    fun openLog(player: Player) {
        val key = player.attr[SELECTED] ?: return
        val page = CollectionLogPages.pagesFor(player, key).firstOrNull() ?: return
        CollectionLogUi.open(player, page.key)
    }

    /** The OSRS Wiki page in the player's own browser (client RspsUi `wiki`). */
    fun openWiki(player: Player) {
        val source = DropSources.byKey(player, player.attr[SELECTED]) ?: return
        if (hasWiki(source)) N108Ui.wiki(player, source.name)
    }

    fun itemName(player: Player, id: Int): String = player.world.definitions.getNullable(ItemDef::class.java, id)?.name ?: ""

    /** The kill rate the viewer's "Your chance" uses (the roll's own). */
    fun rate(player: Player): Double = DropTableFactory.killRate(player)

    /** The selected source has a known target; ordinary monsters must not borrow Fortuity's boss bonus. */
    fun sourceRate(player: Player, source: DropSources.Source): Double = when (source.kind) {
        DropSources.Kind.NPC -> DropTableFactory.killRate(player, npcId = source.tableNpc)
        DropSources.Kind.BREACH, DropSources.Kind.GUARDIAN, DropSources.Kind.JAD -> DropTableFactory.killRate(player, npcId = source.modelNpc)
        else -> rate(player)
    }
}
