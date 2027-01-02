package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.shops.notEnough
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.StoreInterfaceImportTool as Ui
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Entry
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Kind
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Section
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Shop
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Store
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.TradeablePolicy
import mu.KLogging
import java.io.File
import java.time.LocalDateTime

/**
 * The "78 Store" window (interface 1151, built by `StoreInterfaceImportTool`): kit grid, big preview of the ornamented result with a
 * carousel, base requirement, "cosmetic only" line, price and balance, and the Buy button. All state lives in transient attributes;
 * the currencies are persistent account attributes ([StoreCatalogue.Currency]).
 */
object StoreUi : KLogging() {
    // Component ids come straight from the tool that builds the window, so the two can never drift apart. Ids before the grid
    // are the same in every layout; the grid and everything after it come from [layout].
    const val INTERFACE_ID = Ui.INTERFACE_ID
    const val CLOSE = Ui.CLOSE
    const val TAB_FIRST = Ui.TAB_FIRST
    const val TAB_STRIDE = Ui.TAB_STRIDE
    const val BALANCE = Ui.BALANCE
    const val BALANCE_ICON = Ui.BALANCE_ICON

    @Volatile
    private var detected: Ui.Layout? = null

    /**
     * The grid layout the cache holds (owner 2026-10-03: 7x6 in a larger window, applied by `StoreInterfaceImportTool --apply`
     * while the servers are down). Read once from interface [INTERFACE_ID]'s component count, so this server build drives the
     * old 6x5 window correctly until the cache is updated, and the new one after.
     */
    fun layout(world: World): Ui.Layout =
        detected ?: run {
            val count = runCatching { world.filestore.index(INTERFACE_INDEX).archive(INTERFACE_ID)?.fileIds()?.size ?: 0 }.getOrDefault(0)
            val layout = Ui.layoutFor(count)
            if (layout !== Ui.CURRENT) {
                gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERFACE) {
                    "store interface $INTERFACE_ID has $count components, not the ${Ui.CURRENT.componentCount} of the bank-size layout: the cache " +
                        "still holds an older store window - run StoreInterfaceImportTool --apply with the servers stopped"
                }
            }
            logger.info { "Store window: interface $INTERFACE_ID has $count components -> ${layout.columns}x${layout.rows} grid" }
            detected = layout
            layout
        }

    private const val INTERFACE_INDEX = 3

    fun layout(player: Player): Ui.Layout = layout(player.world)

    /** Every component a click can arrive on, in any layout (the plugin binds them all and [click] dispatches). */
    val CLICKABLE: Set<Int> =
        listOf(Ui.CURRENT, Ui.WIDE_7X7, Ui.SECTIONS_7X6, Ui.PREVIOUS, Ui.LEGACY).flatMap { l ->
            listOf(CLOSE, l.pagePrevious, l.pageNext, l.carouselPrevious, l.carouselNext, l.buyLayer) +
                (0 until Store.values().size).map { TAB_FIRST + it * TAB_STRIDE } +
                (0 until l.slotCount).map { l.slotFirst + it } +
                (if (l.sections) (0 until Ui.SECTION_COUNT).map { l.sectionFirst + it * Ui.SECTION_STRIDE } else emptyList())
        }.toSortedSet()

    /** A click on [component] of the store window, routed by the live layout. */
    fun click(
        player: Player,
        component: Int,
        opcode: Int,
    ) {
        val l = layout(player)
        val tab = (component - TAB_FIRST) / TAB_STRIDE
        when {
            component == CLOSE -> close(player)
            component >= TAB_FIRST && (component - TAB_FIRST) % TAB_STRIDE == 0 && tab in Store.values().indices -> switchStore(player, tab)
            l.sections && component in l.sectionFirst until l.owned && (component - l.sectionFirst) % Ui.SECTION_STRIDE == 0 ->
                switchSection(player, (component - l.sectionFirst) / Ui.SECTION_STRIDE)
            component in l.slotFirst until l.slotFirst + l.slotCount -> {
                val slot = component - l.slotFirst
                if (opcode == 25) {
                    slotEntry(player, slot)?.let { player.world.sendExamine(player, it.purchaseItem, gg.rsmod.game.model.ExamineEntityType.ITEM) }
                } else {
                    select(player, slot)
                }
            }
            component == l.pagePrevious -> turnPage(player, -1)
            component == l.pageNext -> turnPage(player, 1)
            component == l.carouselPrevious -> turnCarousel(player, -1)
            component == l.carouselNext -> turnCarousel(player, 1)
            component == l.buyLayer -> buyClicked(player, opcode)
        }
    }

    /** The Deadman tab's line beside its balance; the 78 Store shows both of its balances there. */
    const val DEADMAN_TAGLINE = "Earned in Deadman combat only"

    /** The strip's second currency icon (the 78 Tokens at the left of the 78 Store's strip): the third tab's components, free since two tabs. */
    const val SECOND_ICON_LAYER = Ui.SECOND_ICON_LAYER

    /** Tier label colours (text <col> tags): Basic silver, Premium green, Elite blue, Prestige purple. */
    private val TIER_COLOURS =
        mapOf(
            StoreCatalogue.Tier.BASIC to "c0c0c0",
            StoreCatalogue.Tier.PREMIUM to "3cd33c",
            StoreCatalogue.Tier.ELITE to "3fa7ff",
            StoreCatalogue.Tier.PRESTIGE to "c77dff",
        )

    /** The store's painted art (StoreArtTool): tabs, Buy button and currency icons, per shop in tab order. */
    private val Art = gg.rsmod.game.tools.importer.StoreArtTool

    /** A store opened before 2026-10-11 as the fixed-mode full-screen top level; [close] still gives the gameframe back. */
    private val FULLSCREEN_ATTR = AttributeKey<Boolean>()

    private val SHOP_ATTR = AttributeKey<Int>()
    private val SECTION_ATTR = AttributeKey<Int>()
    private val PAGE_ATTR = AttributeKey<Int>()
    private val SELECTED_ATTR = AttributeKey<Int>()
    private val CAROUSEL_ATTR = AttributeKey<Int>()

    /** Catalogue index the player pressed Buy on once; the second press on the same entry buys (spending points is final). */
    private val CONFIRM_ATTR = AttributeKey<Int>()

    /** How many the armed purchase buys (Buy 5 / 10 / X, owner 2026-10-10). */
    private val CONFIRM_AMOUNT_ATTR = AttributeKey<Int>()

    private const val OP1 = 0x2
    private const val OP1_OP10 = 0x2 or 0x400
    private const val OP1_OP4 = 0x2 or 0x4 or 0x8 or 0x10

    fun store(player: Player): Store = Store.values().getOrElse(player.attr[SHOP_ATTR] ?: 0) { Store.SEVENTY_EIGHT }

    /** The category buttons of the open shop; a window without category buttons (older cache) always shows everything. */
    fun sections(player: Player): List<Section> = if (layout(player).sections) StoreCatalogue.sections(store(player)) else listOf(Section.ALL)

    fun section(player: Player): Section = sections(player).getOrNull(player.attr[SECTION_ATTR] ?: 0) ?: Section.ALL

    fun entries(player: Player): List<Entry> = StoreCatalogue.entries(store(player), section(player))

    fun isOpen(player: Player): Boolean = player.isInterfaceVisible(INTERFACE_ID)

    /** Closes the window: the fixed-mode full-screen store gives the gameframe back, the resizable one closes as a sub-interface. */
    fun close(player: Player) {
        if (player.attr[FULLSCREEN_ATTR] == true) {
            player.attr.remove(FULLSCREEN_ATTR)
            player.interfaces.close(0, 0)
            player.closeFullscreenInterface()
        } else {
            player.closeInterface(INTERFACE_ID)
        }
    }

    fun open(
        player: Player,
        shop: Shop,
    ) = open(player, Store.of(shop))

    fun open(
        player: Player,
        store: Store,
    ) {
        // Bug search 2026-10-02: the store is reachable without walking to it (`store`/`deadmanstore`/... commands, the
        // Deadman's skull "Shop" option) and sells real PvP gear, so it was a mid-fight restock anywhere. The shared
        // remote-service rule applies to every route (safe zone, out of combat); the store npcs stand in safe zones.
        if (gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.refuse(player, "use the store")) return
        // A16: the window may hold Pikkupstix's summoning shop; the store takes it back (tabs, its own backgrounds and icon).
        gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.leave(player)
        player.attr[SHOP_ATTR] = store.ordinal
        player.attr[SECTION_ATTR] = 0
        player.attr[PAGE_ATTR] = 0
        player.attr[SELECTED_ATTR] = 0
        player.attr[CAROUSEL_ATTR] = 0
        player.attr.remove(CONFIRM_ATTR)
        if (!isOpen(player)) {
            // Owner 2026-10-11 ("stores moeten niet overlappen zeker niet in fixed mode", answer: bank size): the window is 512x334
            // and opens in the game view's modal slot like the bank (fixed 548, resizable 746), so it never covers the chat, the
            // tabs or the minimap. Before: a 660x470 window over the whole resizable view / as the fixed-mode full-screen top level.
            player.attr.remove(FULLSCREEN_ATTR)
            player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        }
        val l = layout(player)
        player.setInterfaceEvents(INTERFACE_ID, CLOSE, -1..-1, OP1)
        for (i in 0 until Store.values().size) player.setInterfaceEvents(INTERFACE_ID, TAB_FIRST + i * TAB_STRIDE, -1..-1, OP1)
        for (slot in 0 until l.slotCount) player.setInterfaceEvents(INTERFACE_ID, l.slotFirst + slot, -1..-1, OP1_OP10)
        listOf(l.pagePrevious, l.pageNext, l.carouselPrevious, l.carouselNext).forEach { player.setInterfaceEvents(INTERFACE_ID, it, -1..-1, OP1) }
        player.setInterfaceEvents(INTERFACE_ID, l.buyLayer, -1..-1, if (l.sections) OP1_OP4 else OP1)
        if (l.sections) for (i in 0 until Ui.SECTION_COUNT) player.setInterfaceEvents(INTERFACE_ID, l.sectionFirst + i * Ui.SECTION_STRIDE, -1..-1, OP1)
        render(player)
    }

    fun switchStore(
        player: Player,
        tab: Int,
    ) {
        if (tab !in Store.values().indices) return
        open(player, Store.values()[tab])
    }

    /** A category button: the shop's list narrows to that category from page 1, its first item selected. */
    fun switchSection(
        player: Player,
        button: Int,
    ) {
        if (button !in sections(player).indices) return
        player.attr[SECTION_ATTR] = button
        player.attr[PAGE_ATTR] = 0
        player.attr[SELECTED_ATTR] = 0
        player.attr[CAROUSEL_ATTR] = 0
        player.attr.remove(CONFIRM_ATTR)
        render(player)
    }

    fun slotCount(player: Player): Int = layout(player).slotCount

    fun pages(player: Player): Int = maxOf(1, (entries(player).size + slotCount(player) - 1) / slotCount(player))

    fun turnPage(
        player: Player,
        delta: Int,
    ) {
        val page = ((player.attr[PAGE_ATTR] ?: 0) + delta).coerceIn(0, pages(player) - 1)
        player.attr[PAGE_ATTR] = page
        player.attr.remove(CONFIRM_ATTR)
        render(player)
    }

    fun select(
        player: Player,
        slot: Int,
    ) {
        if (slot !in 0 until slotCount(player)) return
        val index = (player.attr[PAGE_ATTR] ?: 0) * slotCount(player) + slot
        if (index !in entries(player).indices) return
        // N322: a second click on the selected kit shows the kit on the item (the next preview), like the carousel arrow.
        if (player.attr[SELECTED_ATTR] == index && showcase(entries(player)[index]).size > 1) {
            turnCarousel(player, 1)
            return
        }
        player.attr[SELECTED_ATTR] = index
        player.attr[CAROUSEL_ATTR] = 0
        player.attr.remove(CONFIRM_ATTR)
        renderSelection(player)
        renderPreview(player)
    }

    fun slotEntry(
        player: Player,
        slot: Int,
    ): Entry? = if (slot !in 0 until slotCount(player)) null else entries(player).getOrNull((player.attr[PAGE_ATTR] ?: 0) * slotCount(player) + slot)

    fun turnCarousel(
        player: Player,
        delta: Int,
    ) {
        val entry = selected(player) ?: return
        val size = showcase(entry).size
        if (size <= 1) return
        player.attr[CAROUSEL_ATTR] = Math.floorMod((player.attr[CAROUSEL_ATTR] ?: 0) + delta, size)
        player.attr.remove(CONFIRM_ATTR)
        renderPreview(player)
    }

    fun selected(player: Player): Entry? = entries(player).getOrNull(player.attr[SELECTED_ATTR] ?: 0)

    private fun name(
        player: Player,
        item: Int,
    ): String = player.world.definitions.getNullable(ItemDef::class.java, item)?.name ?: "item $item"

    fun render(player: Player) {
        if (gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.active(player)) return
        val l = layout(player)
        val store = store(player)
        val list = entries(player)
        val page = player.attr[PAGE_ATTR] ?: 0
        Store.values().forEachIndexed { i, s ->
            val selected = s == store
            // Theme: only the active shop's painted window is shown; its tab is the lit one.
            player.setComponentHidden(INTERFACE_ID, Ui.BACKGROUND_FIRST + i, !selected)
            // A16: Pikkupstix's shop paints its own background into the first slot and hides the tabs; always put them back.
            player.setComponentSprite(INTERFACE_ID, Ui.BACKGROUND_FIRST + i, Art.BACKGROUND_FIRST + i)
            player.setComponentHidden(INTERFACE_ID, TAB_FIRST + i * TAB_STRIDE, false)
            player.setComponentSprite(
                INTERFACE_ID,
                TAB_FIRST + i * TAB_STRIDE + Ui.TAB_GRAPHIC_OFFSET,
                if (selected) Art.TAB_SELECTED_FIRST + i else Art.TAB_NORMAL_FIRST + i,
            )
        }
        if (l.sections) {
            val buttons = sections(player)
            val current = section(player)
            for (i in 0 until Ui.SECTION_COUNT) {
                val base = l.sectionFirst + i * Ui.SECTION_STRIDE
                val button = buttons.getOrNull(i)
                player.setComponentHidden(INTERFACE_ID, base, button == null)
                if (button == null) continue
                val lit = button == current
                player.setComponentSprite(INTERFACE_ID, base + Ui.SECTION_GRAPHIC_OFFSET, if (lit) Art.SECTION_SELECTED_FIRST + store.ordinal else Art.SECTION_NORMAL)
                player.setComponentText(INTERFACE_ID, base + Ui.SECTION_TEXT_OFFSET, if (lit) "<col=ffffff>${button.label}</col>" else button.label)
            }
        }
        // The strip: the 78 Store shows 78 Tokens left and Loyalty Points right; the Deadman tab its line and Deadman Points.
        val both = store.shops.size > 1
        player.setComponentHidden(INTERFACE_ID, SECOND_ICON_LAYER, !both)
        player.setComponentPosition(INTERFACE_ID, Ui.TAGLINE, if (both) Ui.SECOND_BALANCE_X else Ui.TAGLINE_X, gg.rsmod.game.tools.importer.StoreArtTool.STRIP_Y)
        player.setComponentHidden(INTERFACE_ID, BALANCE_ICON, false)
        player.setComponentSprite(INTERFACE_ID, BALANCE_ICON, currencyIcon(store.shops.last().currency))
        for (slot in 0 until l.slotCount) {
            val entry = list.getOrNull(page * l.slotCount + slot)
            player.setComponentHidden(INTERFACE_ID, l.slotBackgroundFirst + slot, entry == null)
            player.setComponentHidden(INTERFACE_ID, l.slotFirst + slot, entry == null)
            // IF_SETOBJECT with -1 dereferences a null ObjType in the 667 client: empty slots are hidden instead.
            if (entry == null) continue
            // Owner 2026-10-10: the grid shows what the player ends up with (Amulet of fury (or)), not a row of identical kit
            // scrolls; the card still names the kit that is bought. The slot frame carries the tier colour.
            // The catalogue card shows what a purchase produces; the list itself shows the thing being bought.
            player.setComponentItem(INTERFACE_ID, l.slotFirst + slot, slotIcon(entry), 1)
            if (l.sections) player.setComponentSprite(INTERFACE_ID, l.slotBackgroundFirst + slot, slotSprite(entry))
        }
        player.setComponentText(INTERFACE_ID, l.pageText, "Page ${page + 1} / ${pages(player)}")
        if (l.pageButtons) {
            // Lit when there is a page that way, dimmed on the first / last page.
            player.setComponentSprite(INTERFACE_ID, l.pagePreviousGraphic, Art.PAGE_BUTTON_FIRST + if (page > 0) 0 else 2)
            player.setComponentSprite(INTERFACE_ID, l.pageNextGraphic, Art.PAGE_BUTTON_FIRST + if (page < pages(player) - 1) 1 else 3)
        }
        player.setComponentText(INTERFACE_ID, l.emptyText, if (list.isEmpty()) "This shop has no stock yet." else "")
        renderSelection(player)
        renderPreview(player)
    }

    private fun slotSprite(entry: Entry): Int =
        when (entry.tier) {
            StoreCatalogue.Tier.PREMIUM -> Art.SLOT_TIER_FIRST
            StoreCatalogue.Tier.ELITE -> Art.SLOT_TIER_FIRST + 1
            StoreCatalogue.Tier.PRESTIGE -> Art.SLOT_TIER_FIRST + 2
            // The Loyalty Point items wear a star, so the grid shows at a glance which currency an item takes.
            else -> if (entry.shop == Shop.LOYALTY) Art.SLOT_LOYALTY else Art.SLOT
        }

    private fun currencyIcon(currency: StoreCatalogue.Currency): Int = Art.ICON_FIRST + currency.ordinal

    private fun balanceText(
        player: Player,
        currency: StoreCatalogue.Currency,
    ): String = (player.attr[currency.attr] ?: 0).let { "<col=ffd700>${it.format()}</col> ${if (it == 1) currency.singular else currency.plural}" }

    /** N322 (owner 2026-10-24): the grid shows the kit itself, not the ornamented item. */
    fun slotIcon(entry: Entry): Int = if (entry.kind == Kind.KIT) entry.purchaseItem else entry.previewItems.first()

    /**
     * What the big preview pages through: a kit shows the kit itself first, then the kit on each item it fits (N322: "eerst de
     * kit zelf, daarna zie je de kit op het item"); everything else shows its result items.
     */
    fun showcase(entry: Entry): List<Int> = if (entry.kind == Kind.KIT) listOf(entry.purchaseItem) + entry.previewItems else entry.previewItems

    /** The result index (into previewItems / requiredBaseItems) a showcase position stands for; the kit itself counts as the first. */
    fun resultIndex(
        entry: Entry,
        position: Int,
    ): Int = if (entry.kind == Kind.KIT) (position - 1).coerceAtLeast(0) else position

    /** Gold glow + outline on the selected slot when it is on the visible page. */
    fun renderSelection(player: Player) {
        val l = layout(player)
        val onPage = (player.attr[SELECTED_ATTR] ?: 0) - (player.attr[PAGE_ATTR] ?: 0) * l.slotCount
        val valid = selected(player) != null
        for (slot in 0 until l.slotCount) {
            val show = valid && slot == onPage
            player.setComponentHidden(INTERFACE_ID, l.selectGlowFirst + slot, !show)
            player.setComponentHidden(INTERFACE_ID, l.selectOutlineFirst + slot, !show)
        }
    }

    fun renderPreview(player: Player) {
        if (gg.rsmod.plugins.content.skills.summoning.SummoningStoreUi.active(player)) return
        val l = layout(player)
        val entry = selected(player)
        val shops = store(player).shops
        player.setComponentText(INTERFACE_ID, Ui.TAGLINE, if (shops.size > 1) balanceText(player, shops.first().currency) else DEADMAN_TAGLINE)
        player.setComponentText(INTERFACE_ID, BALANCE, balanceText(player, shops.last().currency))
        player.setComponentHidden(INTERFACE_ID, l.previewModel, entry == null)
        player.setComponentHidden(INTERFACE_ID, l.priceIcon, entry == null)
        if (entry == null) {
            listOf(l.resultName, l.kitName, l.requirement, l.cosmetic, l.price).forEach { player.setComponentText(INTERFACE_ID, it, "") }
            if (l.sections) listOf(l.owned, l.tradeable).forEach { player.setComponentText(INTERFACE_ID, it, "") }
            player.setComponentHidden(INTERFACE_ID, l.buyLayer, true)
            player.setComponentHidden(INTERFACE_ID, l.carouselPrevious, true)
            player.setComponentHidden(INTERFACE_ID, l.carouselNext, true)
            return
        }
        val currency = entry.currency
        val balance = player.attr[currency.attr] ?: 0
        player.setComponentSprite(INTERFACE_ID, l.priceIcon, currencyIcon(currency))
        val shown = showcase(entry)
        val index = (player.attr[CAROUSEL_ATTR] ?: 0).coerceIn(0, shown.size - 1)
        val preview = shown[index]
        // The preview is the real ornamented/result item id; it is only drawn, never given.
        // The npc preview script ships with the current window (StoreInterfaceImportTool), so an older cache keeps item models.
        val npc = if (l === Ui.CURRENT) StorePreview.npcFor(preview) else null
        if (npc != null) {
            // A pet stands in the showcase as the npc that follows the player, in its idle animation (StorePreview).
            player.runClientScript(Ui.NPC_PREVIEW_SCRIPT, (INTERFACE_ID shl 16) or l.previewModel, npc, StorePreview.PITCH, StorePreview.YAW)
            player.setComponentAnim(INTERFACE_ID, l.previewModel, StorePreview.idleAnimation(player.world, npc))
        } else {
            player.setComponentItem(INTERFACE_ID, l.previewModel, preview, 1)
            // An item after a pet: drop the pet's idle animation, which would otherwise play on the item model.
            if (l.sections) player.setComponentAnim(INTERFACE_ID, l.previewModel, -1)
        }
        val several = shown.size > 1
        player.setComponentHidden(INTERFACE_ID, l.carouselPrevious, !several)
        player.setComponentHidden(INTERFACE_ID, l.carouselNext, !several)
        // The "n of m" counter only where it fits beside the name (a long kit name would push it out of the card; the arrows stay).
        val counter = "  ${index + 1} of ${shown.size}"
        val title = name(player, preview)
        player.setComponentText(INTERFACE_ID, l.resultName, title + if (several && title.length + counter.length <= TITLE_MAX) "<col=c0c0c0>$counter</col>" else "")
        val card = card(player, entry, resultIndex(entry, index)).let {
            // N322: on the kit itself the title already names it; the subtitle says where the kit on the item is.
            if (entry.kind == Kind.KIT && index == 0 && several) Card(tierLabel(entry) + "Next: the kit on the item", it.requirement, it.owned, it.tradeable, it.effect) else it
        }
        if (l.sections) {
            player.setComponentText(INTERFACE_ID, l.kitName, card.subtitle)
            player.setComponentText(INTERFACE_ID, l.requirement, card.requirement)
            player.setComponentText(INTERFACE_ID, l.owned, card.owned)
            player.setComponentText(INTERFACE_ID, l.tradeable, card.tradeable)
            player.setComponentText(INTERFACE_ID, l.cosmetic, card.effect)
        } else {
            // The 2026-10-03 window has no owned / tradeable lines: the old four-line card.
            player.setComponentText(INTERFACE_ID, l.kitName, card.subtitle)
            player.setComponentText(INTERFACE_ID, l.requirement, card.requirement)
            player.setComponentText(INTERFACE_ID, l.cosmetic, card.effect)
        }
        val other = StoreCatalogue.otherPrice(entry)
        val affordable = balance >= entry.price || other != null && (player.attr[other.currency.attr] ?: 0) >= other.price
        val priceColour = if (affordable) "ffd700" else "ff5050"
        val confirming = player.attr[CONFIRM_ATTR] == player.attr[SELECTED_ATTR]
        val amount = if (confirming) (player.attr[CONFIRM_AMOUNT_ATTR] ?: 1).coerceAtLeast(1) else 1
        val total = entry.price * amount
        player.setComponentText(
            INTERFACE_ID,
            l.price,
            if (other != null) {
                "<col=$priceColour>${entry.price.format()}</col> Tokens or <col=$priceColour>${other.price.format()}</col> Loyalty"
            } else if (amount > 1) {
                "<col=$priceColour>${total.format()}</col> ${currency.plural}  <col=c0c0c0>($amount x ${entry.price.format()})</col>"
            } else {
                "<col=$priceColour>${entry.price.format()}</col> ${if (entry.price == 1) currency.singular else currency.plural}"
            },
        )
        player.setComponentHidden(INTERFACE_ID, l.buyLayer, false)
        // Armed purchase: the button turns gold and asks for the second press.
        player.setComponentSprite(INTERFACE_ID, l.buyGraphic, if (confirming) Art.BUY_CONFIRM else Art.BUY)
        player.setComponentText(
            INTERFACE_ID,
            l.buyText,
            when {
                alreadyUnlocked(player, entry) -> "Unlocked"
                // Owner 2026-10-10 "onduidelijk wat je koopt": say how many points are missing instead of a Buy that only refuses.
                !affordable && other != null -> "Not enough points"
                !affordable -> "Need ${(entry.price - balance).format()} more"
                confirming && amount > 1 -> "Confirm $amount for ${total.format()}"
                confirming -> "Confirm purchase"
                entry.kind == Kind.KIT -> "Buy kit"
                entry.kind == Kind.UNLOCK -> "Unlock look"
                entry.kind == Kind.UPGRADE -> "Upgrade"
                else -> "Buy"
            },
        )
    }

    /** A look of the max cape this player bought before: nothing left to buy. */
    private fun alreadyUnlocked(
        player: Player,
        entry: Entry,
    ): Boolean = entry.kind == Kind.UNLOCK && entry.purchaseItem in gg.rsmod.plugins.content.items.osrs.MaxCapeLooks.unlocked(player)

    /** The card's text lines for [entry] at carousel position [index] (colours as text tags). */
    class Card(val subtitle: String, val requirement: String, val owned: String, val tradeable: String, val effect: String)

    private const val GREEN = "5ce05c"
    private const val RED = "ff5050"
    private const val AMBER = "ffb040"

    /** Characters of the card title (name + "  n of m") that fit the preview card (Elder chaos robes ornament kit = 30 + 8 did not). */
    private const val TITLE_MAX = 34

    private fun tierLabel(entry: Entry): String = TIER_COLOURS[entry.tier]?.let { "<col=$it>${entry.tier.label}</col> - " } ?: ""

    fun card(
        player: Player,
        entry: Entry,
        index: Int,
    ): Card {
        val tier = tierLabel(entry)
        val trinket = gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.tier(entry.purchaseItem)
        val subtitle =
            when {
                entry.kind == Kind.KIT -> tier + name(player, entry.purchaseItem)
                entry.kind == Kind.UNLOCK -> tier + "Max cape look"
                // N423: a burden trinket upgrades a pet - it does not follow you itself.
                trinket != null -> tier + "Your pet carries ${trinket.slots} items"
                StoreCatalogue.section(entry) == Section.PETS -> tier + "Pet - follows you around"
                else -> tier + entry.category
            }
        val base = entry.requiredBaseItems.getOrNull(index)
        val requirement =
            when {
                kitSetDescription(kitsPerPurchase(player.world, entry)) != null -> kitSetDescription(kitsPerPurchase(player.world, entry))!!
                trinket != null -> "Needs level ${trinket.summoningLevel} Summoning"
                base == null -> "No base item needed"
                entry.kind == Kind.UPGRADE -> "Trade in: ${name(player, base)}"
                else -> "Needs: ${name(player, base)}"
            }
        val owned =
            when {
                base == null -> ""
                entry.kind == Kind.UPGRADE && player.inventory.contains(base) -> "<col=$GREEN>In inventory</col>"
                entry.kind == Kind.UPGRADE && player.hasItem(base) -> "<col=$AMBER>In your bank</col>"
                player.hasItem(base) -> "<col=$GREEN>Owned</col>"
                else -> "<col=$RED>Not owned</col>"
            }
        val tradeable =
            when {
                entry.kind == Kind.UNLOCK -> "Account unlock - not an item"
                entry.tradeablePolicy == TradeablePolicy.UNTRADEABLE -> "<col=$AMBER>Untradeable</col>"
                player.world.definitions.getNullable(ItemDef::class.java, entry.purchaseItem)?.tradeable == true -> "<col=$GREEN>Tradeable</col> - you can sell it to others"
                else -> "<col=$AMBER>Untradeable</col>"
            }
        val effect =
            when (entry.kind) {
                // The Loyalty high-end kits are upgrades, not looks: an orb turns the Nightmare staff into another staff.
                Kind.KIT -> when {
                    kitPermanenceLines(entry) != null -> kitPermanenceLines(entry)!!.let { (a, b) -> "$a $b" }
                    entry.category == StoreCatalogue.UPGRADE_KITS -> "Upgrades your item into this one"
                    else -> "Cosmetic only - stats stay the same"
                }
                Kind.UPGRADE -> "Your item is exchanged for this one"
                // N407 point 20: a bought pet comes out at once when no follower is out (Pets.award), else the backpack/bank.
                Kind.ITEM -> if (StoreCatalogue.section(entry) == Section.PETS) "Follows you, or into your backpack" else "Goes straight to your inventory"
                Kind.UNLOCK ->
                    if (alreadyUnlocked(player, entry)) {
                        "Unlocked - Customise your max cape"
                    } else {
                        "Look only - Customise on your max cape"
                    }
            }
        return Card(subtitle, requirement, owned, tradeable, effect)
    }

    /** Right-click quantities of the Buy button (op1 = Buy, op2..op4 = Buy 5 / Buy 10 / Buy X, if-button opcodes 61/64/4/52). */
    private val BUY_OPCODES = listOf(61, 64, 4, 52)
    private val BUY_AMOUNTS = listOf(1, 5, 10)
    private const val BUY_X = 3

    /**
     * Entries several of which can be bought at once: items and kits (look unlocks and upgrades are one per purchase). N437: never a
     * pet - one of each pet per account.
     */
    fun multiple(entry: Entry): Boolean =
        (entry.kind == Kind.ITEM || entry.kind == Kind.KIT) && !gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(entry.purchaseItem)

    /** How many kits one purchase of [entry] gives (N323: one per piece of the set), from the live equipment slots. */
    fun kitsPerPurchase(
        world: World,
        entry: Entry,
    ): Int = entry.kitsPerPurchase { world.definitions.getNullable(ItemDef::class.java, it)?.equipSlot ?: -1 }

    /** Caps whole purchases by free slots so a set of [kits] is never delivered partially. */
    fun fittingPurchases(
        kits: Int,
        wanted: Int,
        freeSlots: Int,
        stackable: Boolean,
    ): Int = if (stackable) wanted.coerceAtLeast(0) else minOf(wanted.coerceAtLeast(0), freeSlots.coerceAtLeast(0) / kits.coerceAtLeast(1))

    fun itemCountForPurchases(
        kits: Int,
        purchases: Int,
    ): Int = purchases.coerceAtLeast(0) * kits.coerceAtLeast(1)

    /** N324: only kits that come back when dismantled carry the permanence promise; consumed upgrade kits must not. */
    fun kitPermanenceLines(entry: Entry): Pair<String, String>? =
        if (entry.kind == Kind.KIT && entry.dismantlePolicy == StoreCatalogue.DismantlePolicy.RETURNS_KIT) {
            // The owner's line, shortened to fit one card line ("You never lose an ornament kit - it's permanent." ran off the card).
            "You never lose the kit -" to "it's permanent."
        } else {
            null
        }

    /** N323: a set kit says how many kits one purchase gives, at the price of one. */
    fun kitSetDescription(kits: Int): String? = if (kits > 1) "$kits kits - full set" else null

    /**
     * A click on Buy. Owner 2026-10-10 ("je kunt telkens maar 1 morrigans javelin kopen ... x en dan aantal invullen"): every item
     * and kit can be bought 1 / 5 / 10 / X at a time, as in the OSRS shops; Buy X asks for the number.
     */
    fun buyClicked(
        player: Player,
        opcode: Int,
    ) {
        val op = BUY_OPCODES.indexOf(opcode).coerceAtLeast(0)
        val entry = selected(player) ?: return
        val other = StoreCatalogue.otherPrice(entry)
        when {
            // A look with two prices asks which currency pays; the answer is the confirmation.
            other != null && !alreadyUnlocked(player, entry) ->
                player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
                    val offers = listOf(entry, other)
                    val choice = options(*(offers.map { "${it.price.format()} ${it.currency.plural}" } + "Never mind.").toTypedArray(), title = "Pay with")
                    val offer = offers.getOrNull(choice - 1) ?: return@queue
                    if (isOpen(player) && selected(player) == entry) buy(player, null, offer, confirmed = true)
                }
            op == 0 || !multiple(entry) -> buy(player, null)
            op != BUY_X -> buy(player, BUY_AMOUNTS[op])
            else ->
                player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
                    val asked = inputInt("How many would you like to buy?")
                    // The window may have changed while the number was typed: only the same open entry is bought.
                    if (asked > 0 && isOpen(player) && selected(player) == entry) buy(player, asked)
                }
        }
    }

    /**
     * Buys the selected entry: [requested] of it ([multiple] entries only; null = a plain left click on Buy). The first press arms
     * the purchase (the button turns gold and shows the amount and total), the second press on the same entry and amount completes
     * it - a left click confirms whatever is armed. The amount is capped by the balance and, for unstackable items, by the free
     * inventory slots; the currency is only taken for what reached the inventory (full inventory and a missing base item leave
     * the balance untouched), and every purchase is appended to `data/logs/store_purchases.log` so a rollback can be traced.
     */
    fun buy(
        player: Player,
        requested: Int? = null,
        offer: Entry? = null,
        confirmed: Boolean = false,
    ) {
        // Re-checked at the purchase: the screen can still be open after walking out of the safe zone or into a fight.
        if (gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.refuse(player, "use the store")) return
        val entry = offer ?: selected(player) ?: return
        if (alreadyUnlocked(player, entry)) {
            player.message("You have already unlocked that look.")
            return
        }
        val currency = entry.currency
        val balance = player.attr[currency.attr] ?: 0
        if (balance < entry.price) {
            player.notEnough("You need ${entry.price.format()} ${currency.plural} to buy that; you have ${balance.format()}.") // N89: + sound
            if (currency == StoreCatalogue.Currency.DONATOR) gg.rsmod.plugins.content.inter.gameframe.AccountManagement.link(player, "Get 78 Tokens", gg.rsmod.plugins.content.inter.gameframe.AccountManagement.STORE)
            return
        }
        val index = player.attr[SELECTED_ATTR] ?: 0
        val armed = player.attr[CONFIRM_ATTR] == index
        val armedAmount = (player.attr[CONFIRM_AMOUNT_ATTR] ?: 1).coerceAtLeast(1)
        val wanted = if (!multiple(entry)) 1 else requested ?: if (armed) armedAmount else 1
        val affordableCount = balance / entry.price
        val amount = minOf(wanted, affordableCount)
        // First press arms the purchase, the second (same entry and amount, nothing changed in between) completes it.
        if (!confirmed && (!armed || amount != armedAmount)) {
            if (amount < wanted) player.message("You can afford ${affordableCount.format()} of those.")
            player.attr[CONFIRM_ATTR] = index
            player.attr[CONFIRM_AMOUNT_ATTR] = amount
            renderPreview(player)
            return
        }
        player.attr.remove(CONFIRM_ATTR)
        player.attr.remove(CONFIRM_AMOUNT_ATTR)
        val bought: Int =
            when (entry.kind) {
                Kind.UNLOCK -> {
                    val unlocked = gg.rsmod.plugins.content.items.osrs.MaxCapeLooks.unlock(player, entry.purchaseItem)
                    if (!unlocked) player.message("You have already unlocked that look.")
                    if (unlocked) 1 else 0
                }
                Kind.KIT, Kind.ITEM -> if (gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(entry.purchaseItem)) buyPets(player, entry, amount) else {
                    val stackable = player.world.definitions.getNullable(ItemDef::class.java, entry.purchaseItem)?.stackable == true
                    val kits = kitsPerPurchase(player.world, entry)
                    val fits = fittingPurchases(kits, amount, player.inventory.freeSlotCount, stackable)
                    val itemCount = itemCountForPurchases(kits, fits)
                    val added = fits > 0 && player.inventory.add(entry.purchaseItem, itemCount, assureFullInsertion = true).hasSucceeded()
                    if (!added) {
                        player.message("You don't have enough inventory space.")
                        0
                    } else {
                        if (fits < amount) player.message("You only have room for ${fits.format()}.")
                        fits
                    }
                }
                Kind.UPGRADE -> {
                    val base = entry.requiredBaseItems.first()
                    val slot = player.inventory.getItemIndex(base, skipAttrItems = false)
                    if (slot == -1) {
                        player.message("You need a ${name(player, base)} in your inventory for this upgrade.")
                        0
                    } else {
                        // N82: the item handed in becomes the result with its data (an (r)'s recoil charges and recoil setting,
                        // ROOT_CAUSES #133) - a fresh Item wiped up to 100,000 charges.
                        val handedIn = player.inventory[slot]!!
                        player.inventory[slot] = gg.rsmod.plugins.content.items.osrs.RingOfSuffering.exchanged(handedIn, entry.resultItems.first())
                        1
                    }
                }
            }
        if (bought <= 0) {
            renderPreview(player)
            return
        }
        val cost = entry.price * bought
        // N106: through the one balance helper; cost <= balance (affordableCount), so the take always succeeds here.
        if (!gg.rsmod.game.model.attr.PointBalance.take(player.attr, currency.attr, cost)) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "78 Store: ${player.username} got $bought x ${entry.purchaseItem} but ${cost} ${currency.plural} could not be taken from $balance" }
        }
        audit(player, entry, bought, cost)
        // Owner 2026-09-23: every shop (Loyalty, Deadman, Donator stores included) plays the shared purchase sound.
        player.playSound(gg.rsmod.plugins.content.mechanics.shops.ShopSounds.TRANSACTION)
        when {
            entry.kind == Kind.UNLOCK ->
                player.message("You unlock the ${name(player, entry.purchaseItem).lowercase()} look for ${cost.format()} ${currency.plural}. Use Customise on your max cape.")
            entry.kind == Kind.KIT && kitsPerPurchase(player.world, entry) > 1 ->
                player.message(
                    "You buy ${itemCountForPurchases(kitsPerPurchase(player.world, entry), bought).format()} x ${name(player, entry.purchaseItem)} " +
                        "(${if (bought == 1) "a full set" else "${bought.format()} full sets"}) for ${cost.format()} ${currency.plural}.",
                )
            bought > 1 -> player.message("You buy ${bought.format()} x ${name(player, entry.purchaseItem)} for ${cost.format()} ${currency.plural}.")
            else -> player.message("You buy ${name(player, entry.purchaseItem)} for ${cost.format()} ${currency.plural}.")
        }
        // N423 (owner: "alle 5 in de Collection Log"): a bought burden trinket fills its Collection Log slot too and is remembered
        // for Perdu (never lost).
        if (gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.isTrinket(entry.purchaseItem)) {
            gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.recordOwned(player)
            runCatching { gg.rsmod.plugins.content.quests.tab.CollectionLog.record(player, "store", listOf(entry.purchaseItem to bought)) }
        }
        renderPreview(player)
    }

    /**
     * N216/N243 (owner 2026-10-23): a bought pet comes as a pet - the follower when none is out, else the backpack, else the bank - with
     * the OSRS message and the "Getting pet" sound ([gg.rsmod.plugins.content.skills.summoning.Pets.award]); never lost, so the
     * purchase stops when neither backpack nor bank has room. Returns how many were delivered.
     *
     * N437 (owner 2026-10-30: "altijd maar 1 pet"): one of each pet per account, a bought one too - a pet the player already has
     * anywhere (any form or colour, following, bank, Death's Office, the Grand Exchange ...) is refused before anything is paid, and
     * one purchase is one pet whatever amount was asked ([multiple]).
     */
    private fun buyPets(
        player: Player,
        entry: Entry,
        @Suppress("UNUSED_PARAMETER") amount: Int,
    ): Int {
        val pets = gg.rsmod.plugins.content.skills.summoning.Pets
        val pet = pets.variantOfItem(entry.purchaseItem)?.pet ?: return 0
        pets.whereOwned(player, pet)?.let { where ->
            val place =
                when (where) {
                    "following you" -> "it's following you"
                    "the Grand Exchange" -> "it's on the Grand Exchange"
                    else -> "it's in $where"
                }
            player.message("You already have this pet - $place. You can only have one of each pet.")
            return 0
        }
        if (pets.awardOutcome(false, pets.hasFollower(player), player.inventory.hasSpace, player.bank.hasSpace) == gg.rsmod.plugins.content.skills.summoning.Pets.Award.LOST) {
            player.message("You don't have enough inventory or bank space.")
            return 0
        }
        // Paid only for a pet that really arrived (follower, backpack or bank).
        val outcome = pets.awardItem(player, entry.purchaseItem, purchased = true)
        return if (outcome == null || outcome == gg.rsmod.plugins.content.skills.summoning.Pets.Award.DUPLICATE || outcome == gg.rsmod.plugins.content.skills.summoning.Pets.Award.LOST) 0 else 1
    }

    /** One line in `data/logs/store_purchases.log` (also Perdu's imbue, which sells the same catalogue entry). */
    fun audit(
        player: Player,
        entry: Entry,
        amount: Int,
        cost: Int,
    ) {
        // Columns as before (the price column is the total paid); the amount is appended so older log readers keep working.
        val line = "${LocalDateTime.now()}\t${player.username}\t${entry.shop}\t${entry.purchaseItem}\t$cost\t${entry.currency}" +
            "\tbalance=${player.attr[entry.currency.attr] ?: 0}\tamount=$amount"
        runCatching {
            val file = gg.rsmod.util.io.SharedDataFiles.of("data/logs/store_purchases.log", createIfMissing = false)
            file.parentFile?.mkdirs()
            file.appendText(line + System.lineSeparator())
        }.onFailure { logger.error(it) { "Could not log store purchase: $line" } }
    }
}
