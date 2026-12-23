package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.INTERACTING_ITEM
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.OTHER_ITEM_ATTR
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import java.lang.ref.WeakReference

/** OSRS Wiki Cocktail shaker, seven cocktail/ingredient pages; the OSRS window 49 (ported), else the native 667 interface 436. */
object CocktailMaking {
    data class Recipe(val input: Int, val output: Int, val level: Int, val xp: Double,
        val ingredients: Map<Int, Int>, val returnsShaker: Boolean = false)
    data class Selection(val slot: Int, val held: WeakReference<Item>)
    val SELECTION = AttributeKey<Selection>()

    /** OpHeldU carries both actual clicked items. Never substitute the first equal inventory id. */
    fun clickedInput(player: Player, id: Int): Pair<Int, Item>? {
        for ((reference, slotKey) in listOf(INTERACTING_ITEM to INTERACTING_ITEM_SLOT, OTHER_ITEM_ATTR to OTHER_ITEM_SLOT_ATTR)) {
            val item = player.attr[reference]?.get() ?: continue
            val slot = player.attr[slotKey] ?: continue
            if (item.id == id && player.inventory.rawItems.getOrNull(slot) === item) return slot to item
        }
        return null
    }

    // Keys = the buttons of the native 667 interface 436 (the fallback without the port); order and ingredient order = OSRS enum_2323
    // (struct_594..600, params 1063-1072), which is the order of the ported OSRS window 49 (INTERFACES-OSRS-GROOTTE/63).
    val MIXES = linkedMapOf(
        23 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_BLAST, 6, 30.0,
            linkedMapOf(Items.PINEAPPLE to 1, Items.LEMON to 1, Items.ORANGE to 1)),
        32 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_PUNCH, 8, 30.0,
            linkedMapOf(Items.PINEAPPLE to 2, Items.LEMON to 1, Items.ORANGE to 1)),
        3 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_BLIZZARD, 18, 30.0,
            linkedMapOf(Items.VODKA to 2, Items.GIN to 1, Items.LIME to 1, Items.LEMON to 1, Items.ORANGE to 1)),
        16 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_SGG, 20, 30.0,
            linkedMapOf(Items.VODKA to 1, Items.LIME to 3)),
        41 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_DRAGON, 32, 30.0,
            linkedMapOf(Items.VODKA to 1, Items.GIN to 1, Items.DWELLBERRIES to 1)),
        50 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_SATURDAY, 33, 30.0,
            linkedMapOf(Items.WHISKY to 1, Items.CHOCOLATE_BAR to 1, Items.EQUA_LEAVES to 1, Items.BUCKET_OF_MILK to 1)),
        61 to Recipe(Items.COCKTAIL_SHAKER, Items.MIXED_BLURBERRY_SPECIAL, 37, 30.0,
            linkedMapOf(Items.VODKA to 1, Items.BRANDY to 1, Items.GIN to 1, Items.LEMON to 2, Items.ORANGE to 1)),
    )

    // ---- INTERFACES-OSRS-GROOTTE/63: the OSRS window aluft_cooking 49 (490x320) instead of the 667 one (436, 512x334) ----
    // Ported by OsrsInterfacePortTool 'osrsui' (OsrsUiWindowsPort GNOME_*). The 667 client cannot run the OSRS clientscripts
    // (Joshua-F/osrs-dumps gnome_cuisine_init 3779, gnome_show_cuisine 3785, gnome_show_ingredients 3787, gnome_create_ingredient
    // 3788, cuisine_check_inv 3790, gnome_return_dummy 3789), so the server sets what they draw.
    val iface: Int? get() = OsrsUiInterfaces.of(W.GNOME_GROUP)
    /** The chosen cocktail (index in [MIXES]) of the open window - OSRS %gnome_chosen_cuisine. */
    val CHOSEN = AttributeKey<Int>()
    /** enum_2323 param 1057: the finished cocktail shown in the grid. */
    val ICONS = listOf(Items.FRUIT_BLAST, Items.PINEAPPLE_PUNCH, Items.WIZARD_BLIZZARD, Items.SHORT_GREEN_GUY, Items.DRUNK_DRAGON,
        Items.CHOC_SATURDAY, Items.BLURBERRY_SPECIAL)
    /** param 1061 default aluft_coctail_glass_empty_dummy: the grey glass of a cocktail you cannot make now. */
    const val GLASS_DUMMY = 9489
    /** [proc,gnome_return_dummy]: the grey ingredient shown while you have too few (default = aluft_bottle_dummy). */
    val DUMMIES = mapOf(Items.ORANGE to 9493, Items.LIME to 9555, Items.PINEAPPLE to 9497, Items.LEMON to 9492, Items.DWELLBERRIES to 9496,
        Items.EQUA_LEAVES to 9494, Items.BUCKET_OF_MILK to 9495, Items.CHOCOLATE_BAR to 9507, Items.BRANDY to 9556, Items.VODKA to 9557)
    const val BOTTLE_DUMMY = 9491
    const val GREEN = "00ff00"
    const val GREY = "9f9f9f"

    /** [proc,cuisine_check_inv]: the Cooking level and every ingredient. */
    fun canMake(level: Int, recipe: Recipe, have: (Int) -> Int) =
        level >= recipe.level && recipe.ingredients.all { (id, count) -> have(id) >= count }

    data class Slot(val x: Int, val item: Int, val count: String, val name: String)
    /** The ingredient row of [recipe] as gnome_create_ingredient draws it: centred slots, grey dummy + grey count when short. */
    fun slots(recipe: Recipe, have: (Int) -> Int, name: (Int) -> String): List<Slot> {
        val n = recipe.ingredients.size
        return recipe.ingredients.entries.mapIndexed { i, (id, need) ->
            val enough = have(id) >= need
            Slot(W.gnomeSlotX(i, n), if (enough) id else DUMMIES[id] ?: BOTTLE_DUMMY,
                "<col=${if (enough) GREEN else GREY}>${have(id)}/$need", name(id))
        }
    }

    fun refresh(player: Player) {
        val i = iface ?: return
        val level = player.skills.getCurrentLevel(Skills.COOKING)
        val have = { id: Int -> player.inventory.getItemCount(id) }
        MIXES.values.forEachIndexed { k, recipe ->
            val can = canMake(level, recipe, have)
            player.setComponentItem(i, W.gnomeItem(k), if (can) ICONS[k] else GLASS_DUMMY, 1)
            player.setComponentText(i, W.gnomeName(k), "<col=${if (can) GREEN else GREY}>${W.GNOME_COCKTAILS[k]}")
        }
        val chosen = player.attr[CHOSEN]?.let { MIXES.values.elementAtOrNull(it) }
        val row = if (chosen == null) emptyList() else
            slots(chosen, have) { id -> player.world.definitions.get(ItemDef::class.java, id).name }
        player.setComponentText(i, W.GNOME_CHOSEN_NAME, if (chosen == null) "" else W.GNOME_COCKTAILS[player.attr[CHOSEN]!!])
        player.setComponentText(i, W.GNOME_CHOSEN_LEVEL,
            if (chosen == null) "" else "<col=${if (level < chosen.level) GREY else GREEN}>Level ${chosen.level}")
        for (s in 0 until 5) {
            val slot = row.getOrNull(s)
            player.setComponentHidden(i, W.gnomeSlot(s), slot == null)
            if (slot == null) continue
            player.setComponentPosition(i, W.gnomeSlot(s), slot.x, 0)
            player.setComponentItem(i, W.gnomeSlotItem(s), slot.item, 1)
            player.setComponentText(i, W.gnomeSlotCount(s), slot.count)
            player.setComponentText(i, W.gnomeSlotName(s), slot.name)
        }
    }

    /** A click in the ported window: a cell selects (its ingredients appear), Create mixes the chosen cocktail, the cross closes. */
    fun button(player: Player, component: Int) {
        val i = iface ?: return
        if (!player.interfaces.isVisible(i)) return
        val cell = (0 until MIXES.size).firstOrNull { W.gnomeClick(it) == component }
        if (cell != null) {
            player.attr[CHOSEN] = cell
            refresh(player)
            return
        }
        if (component == W.GNOME_CREATE) {
            val recipe = player.attr[CHOSEN]?.let { MIXES.values.elementAtOrNull(it) }
            if (recipe == null) {
                player.message("Select a cocktail first.")
                return
            }
            val selection = player.attr[SELECTION] ?: return
            val held = selection.held.get() ?: return
            player.attr.remove(SELECTION)
            player.attr.remove(CHOSEN)
            player.closeInterface(i)
            player.queue {
                wait(1) // Wiki mixed-cocktail recipes: one tick.
                make(player, recipe, selection.slot, held)
            }
            return
        }
        if (component == W.GNOME_CLOSE) {
            player.closeInterface(i)
            player.attr.remove(SELECTION)
            player.attr.remove(CHOSEN)
        }
    }

    val POURS = listOf(
        Recipe(Items.MIXED_BLIZZARD, Items.WIZARD_BLIZZARD, 18, 80.0,
            mapOf(Items.COCKTAIL_GLASS to 1, Items.PINEAPPLE_CHUNKS to 1, Items.LIME_SLICES to 1), true),
        Recipe(Items.MIXED_SGG, Items.SHORT_GREEN_GUY, 20, 90.0,
            mapOf(Items.COCKTAIL_GLASS to 1, Items.LIME_SLICES to 1, Items.EQUA_LEAVES to 1), true),
        Recipe(Items.MIXED_BLAST, Items.FRUIT_BLAST, 6, 20.0,
            mapOf(Items.COCKTAIL_GLASS to 1, Items.LEMON_SLICES to 1), true),
        Recipe(Items.MIXED_PUNCH, Items.PINEAPPLE_PUNCH, 8, 40.0,
            mapOf(Items.COCKTAIL_GLASS to 1, Items.PINEAPPLE_CHUNKS to 1, Items.LIME_CHUNKS to 1, Items.ORANGE_SLICES to 1), true),
        Recipe(Items.MIXED_BLURBERRY_SPECIAL, Items.BLURBERRY_SPECIAL, 37, 150.0,
            mapOf(Items.COCKTAIL_GLASS to 1, Items.ORANGE_CHUNKS to 1, Items.LEMON_CHUNKS to 1,
                Items.LIME_SLICES to 1, Items.EQUA_LEAVES to 1), true),
        Recipe(Items.MIXED_SATURDAY, Items.MIXED_SATURDAY_9572, 33, 0.0,
            mapOf(Items.COCKTAIL_GLASS to 1), true),
        Recipe(Items.MIXED_DRAGON, Items.MIXED_DRAGON_9575, 32, 0.0,
            mapOf(Items.COCKTAIL_GLASS to 1), true),
    )
    val GARNISHES = listOf(
        Recipe(Items.MIXED_SATURDAY_9573, Items.CHOC_SATURDAY, 33, 140.0,
            mapOf(Items.CHOCOLATE_DUST to 1, Items.POT_OF_CREAM to 1)),
        Recipe(Items.MIXED_DRAGON_9575, Items.MIXED_DRAGON_9576, 32, 0.0,
            mapOf(Items.PINEAPPLE_CHUNKS to 1, Items.POT_OF_CREAM to 1)),
    )

    data class Cut(val fruit: Int, val chunks: Int, val slices: Int, val slicesAmount: Int = 1)
    val CUTS = listOf(
        Cut(Items.LEMON, Items.LEMON_CHUNKS, Items.LEMON_SLICES),
        Cut(Items.ORANGE, Items.ORANGE_CHUNKS, Items.ORANGE_SLICES),
        Cut(Items.PINEAPPLE, Items.PINEAPPLE_CHUNKS, Items.PINEAPPLE_RING, 4),
        Cut(Items.TENTI_PINEAPPLE, Items.PINEAPPLE_CHUNKS, Items.PINEAPPLE_RING, 4),
        Cut(Items.LIME, Items.LIME_CHUNKS, Items.LIME_SLICES),
    )

    fun open(player: Player, slot: Int, held: Item) {
        if (held.id != Items.COCKTAIL_SHAKER || player.inventory.rawItems.getOrNull(slot) !== held) return
        player.attr[SELECTION] = Selection(slot, WeakReference(held))
        val i = iface
        if (i == null) {
            player.openInterface(436, InterfaceDestination.MAIN_SCREEN)
            return
        }
        player.attr.remove(CHOSEN)
        player.openInterface(i, InterfaceDestination.MAIN_SCREEN)
        ((0 until MIXES.size).map { W.gnomeClick(it) } + W.GNOME_CREATE + W.GNOME_CLOSE).forEach {
            player.setInterfaceEvents(i, it, -1..-1, 0x2)
        }
        refresh(player)
    }

    /** Preflight the complete transaction, then commit without yielding; stale items and duplicate buttons cannot pay twice. */
    fun make(player: Player, recipe: Recipe, slot: Int, held: Item): Boolean {
        if (held.id != recipe.input || player.inventory.rawItems.getOrNull(slot) !== held ||
            player.skills.getCurrentLevel(Skills.COOKING) < recipe.level) return false
        val inventory = player.inventory
        val check = ItemContainer(inventory)
        if (!check.remove(held.id, 1, beginSlot = slot).hasSucceeded()) return false
        for ((id, count) in recipe.ingredients) if (!check.remove(id, count).hasSucceeded()) return false
        if (!check.add(recipe.output).hasSucceeded()) return false
        if (recipe.returnsShaker && !check.add(Items.COCKTAIL_SHAKER).hasSucceeded()) return false
        inventory.remove(held.id, 1, beginSlot = slot)
        recipe.ingredients.forEach { (id, count) -> inventory.remove(id, count) }
        inventory.add(recipe.output)
        if (recipe.returnsShaker) inventory.add(Items.COCKTAIL_SHAKER)
        if (recipe.xp > 0.0) player.addXp(Skills.COOKING, recipe.xp)
        return true
    }

    fun cut(player: Player, definition: Cut, output: Int, slot: Int, held: Item): Boolean {
        if (held.id != definition.fruit || player.inventory.rawItems.getOrNull(slot) !== held || !player.inventory.contains(Items.KNIFE) ||
            output !in listOf(definition.chunks, definition.slices)) return false
        val amount = if (output == definition.slices) definition.slicesAmount else 1
        val check = ItemContainer(player.inventory)
        if (!check.remove(held.id, 1, beginSlot = slot).hasSucceeded() || !check.add(output, amount).hasSucceeded()) return false
        player.inventory.remove(held.id, 1, beginSlot = slot)
        player.inventory.add(output, amount)
        return true
    }
}
