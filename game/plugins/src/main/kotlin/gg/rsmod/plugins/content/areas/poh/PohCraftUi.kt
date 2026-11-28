package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool.BUTTON_IN
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool.Bench
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool.Lectern
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.inputInt
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents

/**
 * WERKBANK-GUI + LESSENAAR-GUI (owner 2026-11-28, design v3 approved; 'Werkbank zonder Make-knop'): the workbench's
 * "Furniture Creation Menu" ([WORKBENCH]) and the lectern's "Spell Tablets" ([LECTERN]) instead of the chat menus. Layout:
 * [PohCraftInterfaceImportTool]. The screens only pick; the callers keep every check (level, materials, runes, clay, space).
 *
 * A click ([click] from `poh_build.plugin.kts`) is stored for the screen that is open and wakes the waiting task (a STANDARD task
 * pauses while its own screen is open - `requestReturnValue`, as [PohBuildUi]); the task handles it and waits for the next one
 * until a pick ends the screen or it closes (Close, walking away, another screen).
 */
object PohCraftUi {
    const val WORKBENCH = PohCraftInterfaceImportTool.WORKBENCH
    const val LECTERN = PohCraftInterfaceImportTool.LECTERN
    const val CLOSE = DeathsOfficeInterfaceImportTool.CLOSE
    private const val OP1 = 2
    private const val NO_COUNT = -1
    private const val RED = "ff0000"
    private const val GREY = "9f9f9f"

    private val OPEN = AttributeKey<Int>()
    private val CLICKED = AttributeKey<Int>()
    private val WAITER = AttributeKey<QueueTask>()

    /** The lectern amount the player chose last ("1", "5", "10", "X", "All"), kept like OSRS does. */
    private val AMOUNT = AttributeKey<Int>("poh_tablet_amount")

    /** Called by the buttons: remembers the clicked component if that screen is the one open. */
    fun click(
        player: Player,
        interfaceId: Int,
        component: Int,
    ) {
        if (player.attr[OPEN] != interfaceId) return
        player.attr[CLICKED] = component
        player.attr[WAITER]?.requestReturnValue = component
    }

    /** The next clicked component of [interfaceId], or null when the screen closed. */
    private suspend fun next(
        task: QueueTask,
        interfaceId: Int,
    ): Int? {
        val player = task.player
        player.attr[CLICKED] = -1
        task.requestReturnValue = null
        task.wait { (player.attr[CLICKED] ?: -1) >= 0 || !player.interfaces.isVisible(interfaceId) }
        val clicked = player.attr[CLICKED] ?: -1
        player.attr[CLICKED] = -1
        return clicked.takeIf { it >= 0 && player.interfaces.isVisible(interfaceId) }
    }

    private fun open(
        task: QueueTask,
        interfaceId: Int,
    ) {
        val player = task.player
        player.openInterface(interfaceId, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(interfaceId, CLOSE, -1..-1, OP1)
        player.attr[OPEN] = interfaceId
        player.attr[WAITER] = task
    }

    private fun finish(
        player: Player,
        interfaceId: Int,
    ) {
        player.attr.remove(OPEN)
        player.attr.remove(CLICKED)
        player.attr.remove(WAITER)
        if (player.interfaces.isVisible(interfaceId)) player.closeInterface(interfaceId)
    }

    private fun press(
        player: Player,
        interfaceId: Int,
        button: Int,
        pressed: Boolean,
    ) = player.setComponentHidden(interfaceId, button + BUTTON_IN, !pressed)

    // ------------------------------------------------------------------------------------------------ workbench

    /** One category of the workbench: its name and the pieces it can make (every flatpack piece of that hotspot). */
    class Category(val name: String, val decos: List<PohFurniture.Deco>)

    /** The workbench screen: the piece the player clicked (its flatpack is made by the caller), or null when closed. */
    suspend fun workbench(
        task: QueueTask,
        benchLevel: Int,
        categories: List<Category>,
    ): PohFurniture.Deco? {
        val player = task.player
        val shown = categories.filter { it.decos.isNotEmpty() }.take(Bench.CATS)
        open(task, WORKBENCH)
        for (i in 0 until Bench.CATS) {
            val base = Bench.cat(i)
            val cat = shown.getOrNull(i)
            player.setComponentHidden(WORKBENCH, base, cat == null)
            if (cat == null) continue
            press(player, WORKBENCH, base, false)
            val icon = cat.decos.firstOrNull { it.flatpack > 0 }?.flatpack ?: -1
            if (icon > 0) player.setComponentItem(WORKBENCH, base + Bench.CAT_ICON, icon, NO_COUNT)
            player.setComponentHidden(WORKBENCH, base + Bench.CAT_ICON, icon <= 0)
            player.setComponentText(WORKBENCH, base + Bench.CAT_NAME, cat.name)
            player.setInterfaceEvents(WORKBENCH, base, -1..-1, OP1)
        }
        scroll(player, WORKBENCH, Bench.LEFT_LIST, Bench.LEFT_SCROLL, shown.size * Bench.ROW_STEP + 2, Bench.LIST_H)
        showPieces(player, benchLevel, emptyList())
        var selected = -1
        try {
            while (true) {
                val c = next(task, WORKBENCH) ?: return null
                val catIndex = (0 until shown.size).firstOrNull { Bench.cat(it) == c }
                if (catIndex != null) {
                    if (selected >= 0) press(player, WORKBENCH, Bench.cat(selected), false)
                    selected = if (selected == catIndex) -1 else catIndex
                    if (selected >= 0) press(player, WORKBENCH, Bench.cat(selected), true)
                    showPieces(player, benchLevel, if (selected >= 0) shown[selected].decos else emptyList())
                    continue
                }
                val pieceIndex = (0 until Bench.PIECES).firstOrNull { Bench.piece(it) == c } ?: continue
                if (selected < 0) continue
                return shown[selected].decos.getOrNull(pieceIndex) ?: continue
            }
        } finally {
            finish(player, WORKBENCH)
        }
    }

    private fun showPieces(
        player: Player,
        benchLevel: Int,
        decos: List<PohFurniture.Deco>,
    ) {
        val level = player.skills.getCurrentLevel(Skills.CONSTRUCTION)
        for (i in 0 until Bench.PIECES) {
            val base = Bench.piece(i)
            val deco = decos.getOrNull(i)
            player.setComponentHidden(WORKBENCH, base, deco == null)
            if (deco == null) continue
            if (deco.flatpack > 0) player.setComponentItem(WORKBENCH, base + Bench.PIECE_ICON, deco.flatpack, NO_COUNT)
            player.setComponentHidden(WORKBENCH, base + Bench.PIECE_ICON, deco.flatpack <= 0)
            val title = "${deco.name} (Lvl ${deco.level})"
            // grey: above this bench's level (OSRS: the bench limits the flatpacks); red: above the player's Construction level
            player.setComponentText(
                WORKBENCH, base + Bench.PIECE_NAME,
                when {
                    deco.level > benchLevel -> "<col=$GREY>$title</col>"
                    deco.level > level -> "<col=$RED>$title</col>"
                    else -> title
                },
            )
            val materials =
                deco.materials.joinToString(", ") { (item, qty) ->
                    val line = "${PohBuildUi.plural(PohBuildUi.materialName(player, item), qty)}: $qty"
                    if (PohBuild.countOf(player, item) < qty) "<col=$RED>$line</col>" else line
                }
            player.setComponentText(WORKBENCH, base + Bench.PIECE_MATERIALS, materials)
            player.setInterfaceEvents(WORKBENCH, base, -1..-1, OP1)
        }
        scroll(player, WORKBENCH, Bench.RIGHT_LIST, Bench.RIGHT_SCROLL, decos.size * Bench.ROW_STEP + 2, Bench.LIST_H)
    }

    private fun scroll(
        player: Player,
        interfaceId: Int,
        list: Int,
        scrollbar: Int,
        height: Int,
        view: Int,
    ) = player.runClientScript(
        DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT,
        (interfaceId shl 16) or list,
        (interfaceId shl 16) or scrollbar,
        maxOf(height, view),
    )

    // ------------------------------------------------------------------------------------------------ lectern

    /** A tablet as the lectern screen shows it. */
    class TabletView(val item: Int, val name: String, val level: Int, val runes: List<Pair<Int, Int>>)

    /** The pick of the lectern screen: the tablet's index in the list and how many (X asked after the screen closed). */
    class TabletPick(val index: Int, val amount: Int)

    private const val ALL = 28

    /** The lectern screen for [tablets]: the tablet and amount on "Create", or null when closed. */
    suspend fun lectern(
        task: QueueTask,
        tablets: List<TabletView>,
    ): TabletPick? {
        val player = task.player
        val shown = tablets.take(Lectern.TABS)
        val magic = player.skills.getCurrentLevel(Skills.MAGIC)
        open(task, LECTERN)
        for (i in 0 until Lectern.TABS) {
            val base = Lectern.tab(i)
            val t = shown.getOrNull(i)
            player.setComponentHidden(LECTERN, base, t == null)
            if (t == null) continue
            press(player, LECTERN, base, false)
            player.setComponentItem(LECTERN, base + Lectern.TAB_ICON, t.item, NO_COUNT)
            // [proc,teletab_button_draw]: orange with the Magic level, grey without
            val name = t.name.replaceFirst(" ", "<br>")
            player.setComponentText(LECTERN, base + Lectern.TAB_NAME, if (magic >= t.level) name else "<col=$GREY>$name</col>")
            player.setInterfaceEvents(LECTERN, base, -1..-1, OP1)
        }
        scroll(player, LECTERN, Lectern.TAB_LIST, Lectern.TAB_SCROLL, ((shown.size + 2) / 3) * 48 + 2, Lectern.TABS_H - 4)
        var amount = (player.attr[AMOUNT] ?: 0).coerceIn(0, Lectern.AMOUNTS.lastIndex)
        Lectern.AMOUNTS.indices.forEach { j ->
            press(player, LECTERN, Lectern.amount(j), j == amount)
            player.setInterfaceEvents(LECTERN, Lectern.amount(j), -1..-1, OP1)
        }
        player.setInterfaceEvents(LECTERN, Lectern.CREATE, -1..-1, OP1)
        var selected = -1
        showRecipe(player, shown, selected, amount)
        try {
            while (true) {
                val c = next(task, LECTERN) ?: return null
                val tab = (0 until shown.size).firstOrNull { Lectern.tab(it) == c }
                val amt = Lectern.AMOUNTS.indices.firstOrNull { Lectern.amount(it) == c }
                when {
                    tab != null -> {
                        if (selected >= 0) press(player, LECTERN, Lectern.tab(selected), false)
                        selected = if (selected == tab) -1 else tab
                        if (selected >= 0) press(player, LECTERN, Lectern.tab(selected), true)
                    }
                    amt != null -> {
                        press(player, LECTERN, Lectern.amount(amount), false)
                        amount = amt
                        player.attr[AMOUNT] = amount
                        press(player, LECTERN, Lectern.amount(amount), true)
                    }
                    c == Lectern.CREATE && selected >= 0 -> {
                        val label = Lectern.AMOUNTS[amount]
                        finish(player, LECTERN)
                        val n =
                            when (label) {
                                "X" -> task.inputInt("Enter amount:").takeIf { it > 0 } ?: return null
                                "All" -> ALL
                                else -> label.toInt()
                            }
                        return TabletPick(selected, n)
                    }
                }
                showRecipe(player, shown, selected, amount)
            }
        } finally {
            finish(player, LECTERN)
        }
    }

    /** The box under the tablets: soft clay + runes for the chosen amount, "<Tablet>: Level N" and "Create" (grey without a pick). */
    private fun showRecipe(
        player: Player,
        tablets: List<TabletView>,
        selected: Int,
        amount: Int,
    ) {
        val t = tablets.getOrNull(selected)
        val n = Lectern.AMOUNTS[amount].toIntOrNull() ?: 1
        val ingredients = if (t == null) emptyList() else listOf(Items.SOFT_CLAY to 1) + t.runes
        for (i in 0 until Lectern.INGREDIENTS) {
            val ing = ingredients.getOrNull(i)
            player.setComponentHidden(LECTERN, Lectern.INGREDIENT_FIRST + i, ing == null)
            if (ing != null) player.setComponentItem(LECTERN, Lectern.INGREDIENT_FIRST + i, ing.first, ing.second * n)
        }
        if (t == null) {
            player.setComponentText(LECTERN, Lectern.LEVEL, "Select a tablet")
            player.setComponentText(LECTERN, Lectern.CREATE_TEXT, "<col=$GREY>---</col>")
        } else {
            val magic = player.skills.getCurrentLevel(Skills.MAGIC)
            val line = "${t.name}: Level ${t.level}"
            player.setComponentText(LECTERN, Lectern.LEVEL, if (magic >= t.level) line else "<col=$RED>$line</col>")
            player.setComponentText(LECTERN, Lectern.CREATE_TEXT, "Create")
        }
    }
}
