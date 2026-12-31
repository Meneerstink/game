package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.game.tools.importer.PohBuildInterfaceImportTool
import gg.rsmod.game.tools.importer.PohBuildInterfaceImportTool.Furniture
import gg.rsmod.game.tools.importer.PohBuildInterfaceImportTool.Rooms
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.skills.construction.mahogany.MahoganyHomes

/**
 * BOUWKAMER-GUI (owner 2026-11-28, design v1 approved): the OSRS "Room Creation Menu" ([ROOMS], OSRS 212) and "Furniture Creation
 * Menu" ([FURNITURE], OSRS 458) replace the chat menus "Build which room?" and the hotspot piece lists. Layout:
 * [PohBuildInterfaceImportTool]. The screens only pick: every check (level, coins, materials, tools, the cell) stays in the
 * callers and runs again after the pick.
 *
 * A pick is a click on a row/entry ([pick] from `poh_build.plugin.kts`), stored as the index for the screen that is open; the
 * waiting task ends on that pick or when the screen closes (Close, walking away, another screen).
 */
object PohBuildUi {
    const val ROOMS = PohBuildInterfaceImportTool.ROOMS
    const val FURNITURE = PohBuildInterfaceImportTool.FURNITURE
    const val CLOSE = DeathsOfficeInterfaceImportTool.CLOSE
    private const val OP1 = 2
    private const val NO_COUNT = -1
    private const val RED = "ff0000"

    /** The open build screen's interface id and the index the player clicked (-1 = nothing yet). */
    private val OPEN = AttributeKey<Int>()
    private val PICKED = AttributeKey<Int>()

    /** The task waiting for the click: a STANDARD task pauses while its own menu is open (PawnQueueTaskSet.isPaused). */
    private val WAITER = AttributeKey<QueueTask>()

    /**
     * BOUWKAMER-PRIJSKLEUR: repaints the Room Creation Menu costs while it is open. A timer and not the waiting task: a STANDARD
     * queue task is paused while a menu is open (PawnQueueTaskSet.isPaused), so its wait condition never runs then.
     */
    val COST_TIMER = gg.rsmod.game.model.timer.TimerKey()
    private val COST_PAINT = AttributeKey<() -> Unit>()

    /** COST_TIMER: the open menu's cost lines again (they only change when the coin count does), then the next tick. */
    fun refreshCosts(player: Player) {
        val paint = player.attr[COST_PAINT] ?: return
        if (!player.interfaces.isVisible(ROOMS)) {
            player.attr.remove(COST_PAINT)
            return
        }
        paint()
        player.timers[COST_TIMER] = 1
    }

    /** Room rows the server builds, in screen order: the row's room types by name (the plane picks one). */
    val ROOM_ROWS: List<List<PohRooms.RoomType>> =
        PohBuildInterfaceImportTool.ROOM_ROWS.map { row -> row.types.map { PohRooms.RoomType.valueOf(it) } }

    /**
     * The rows the menu shows for a cell on [plane] and the room each one builds: only rooms that can stand there (SPELER-20261231-13 to
     * -16, owner 31-12 'moet alleen aangeven wat je kan bouwen'), so never a refusal afterwards. [only] = the rooms with stairs, above
     * or below stairs.
     */
    fun rowsFor(
        plane: Int,
        only: List<PohRooms.RoomType>? = null,
    ): List<Pair<Int, PohRooms.RoomType>> =
        ROOM_ROWS.mapIndexedNotNull { i, types ->
            types.firstOrNull { if (only == null) it.buildableOn(plane) else it in only }?.let { i to it }
        }

    /** Called by the row/entry buttons: remembers the click if that screen is the one open. */
    fun pick(
        player: Player,
        interfaceId: Int,
        index: Int,
    ) {
        if (player.attr[OPEN] != interfaceId) return
        player.attr[PICKED] = index
        // Like the resume-button packet: an answer lets the waiting task run although the menu is still open (ClanScreens 30-09).
        player.attr[WAITER]?.requestReturnValue = index
    }

    private suspend fun waitPick(
        task: QueueTask,
        interfaceId: Int,
    ): Int? {
        val player = task.player
        player.attr[OPEN] = interfaceId
        player.attr[PICKED] = -1
        player.attr[WAITER] = task
        task.wait { (player.attr[PICKED] ?: -1) >= 0 || !player.interfaces.isVisible(interfaceId) }
        val picked = player.attr[PICKED] ?: -1
        player.attr.remove(OPEN)
        player.attr.remove(PICKED)
        player.attr.remove(WAITER)
        if (player.interfaces.isVisible(interfaceId)) player.closeInterface(interfaceId)
        return picked.takeIf { it >= 0 }
    }

    /** The Room Creation Menu for a cell on [plane] ([rowsFor]): the picked room type, or null when closed. */
    suspend fun chooseRoom(
        task: QueueTask,
        plane: Int,
        only: List<PohRooms.RoomType>? = null,
    ): PohRooms.RoomType? {
        val player = task.player
        val rows = rowsFor(plane, only)
        player.openInterface(ROOMS, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(ROOMS, CLOSE, -1..-1, OP1)
        val shown = rows.map { it.first }.toSet()
        ROOM_ROWS.indices.filter { it !in shown }.forEach { player.setComponentHidden(ROOMS, Rooms.row(it), true) }
        rows.forEachIndexed { place, (i, type) ->
            val row = Rooms.row(i)
            if (place != i) player.setComponentPosition(ROOMS, row, 0, Rooms.ROW_TOP + place * Rooms.ROW_STEP)
            player.setComponentText(ROOMS, row + Rooms.ROW_NAME, "${PohBuildInterfaceImportTool.ROOM_ROWS[i].label}: Lvl ${type.level}")
            player.setInterfaceEvents(ROOMS, row, -1..-1, OP1)
        }
        var shownCoins = -1
        // BOUWKAMER-PRIJSKLEUR: OSRS runs [proc,poh_add_room_costupdate] again whenever the inventory changes while the menu is
        // open (the cost turns yellow the moment the coins are there) - here every tick the coin count differs from the shown one.
        val paintCosts = {
            val coins = player.inventory.getItemCount(Items.COINS_995)
            if (coins != shownCoins) {
                shownCoins = coins
                rows.forEach { (i, type) ->
                    // [proc,poh_add_room_costupdate]: yellow with enough coins, red without.
                    player.setComponentText(ROOMS, Rooms.row(i) + Rooms.ROW_COST, costText(coins, type.cost))
                }
            }
        }
        paintCosts()
        player.runClientScript(
            DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT,
            (ROOMS shl 16) or Rooms.LIST,
            (ROOMS shl 16) or Rooms.SCROLLBAR,
            maxOf(Rooms.ROW_TOP + rows.size * Rooms.ROW_STEP, Rooms.LIST_H),
        )
        player.attr[COST_PAINT] = paintCosts
        player.timers[COST_TIMER] = 1
        val index =
            try {
                waitPick(task, ROOMS)
            } finally {
                player.attr.remove(COST_PAINT)
                player.timers.remove(COST_TIMER)
            } ?: return null
        return rows.firstOrNull { it.first == index }?.second
    }

    /** A room's cost line: "%,d coins", red when the player has fewer coins (poh_add_room_costupdate). */
    internal fun costText(
        coins: Int,
        cost: Int,
    ): String {
        val text = "%,d coins".format(java.util.Locale.US, cost)
        return if (coins < cost) "<col=$RED>$text</col>" else text
    }

    /** Plural for a material line ("Planks: 2", "Bolts of cloth: 2"). */
    internal fun plural(
        name: String,
        qty: Int,
    ): String {
        if (qty <= 1 || name.endsWith("s")) return name
        if (name.endsWith("leaf")) return name.dropLast(1) + "ves"
        val of = name.indexOf(" of ")
        return if (of > 0) name.substring(0, of) + "s" + name.substring(of) else name + "s"
    }

    internal fun materialName(
        player: Player,
        item: Int,
    ): String =
        if (item == PohBuild.ANY_NAILS) "Nails" else player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).name

    /** Whether [piece] can be built now: level (with the crystal saw boost) and every material - the cross / key of an entry. */
    internal fun canBuild(
        player: Player,
        piece: PohBuild.Piece,
    ): Boolean {
        val boost = if (piece.needsTools && !piece.plant) MahoganyHomes.crystalSawBoost(player) else 0
        if (player.skills.getCurrentLevel(Skills.CONSTRUCTION) + boost < piece.level) return false
        if (PohBuild.secondSkillRefusal(player, piece.obj) != null) return false
        return piece.materials.all { (item, qty) -> PohBuild.countOf(player, item) >= qty }
    }

    /** Item ids by lower-case name (first, unnoted), for pieces without a 2009scape item: OSRS shows an item icon for every piece. */
    @Volatile private var itemsByName: Map<String, Int>? = null

    private fun itemNamed(
        player: Player,
        name: String,
    ): Int {
        val map =
            itemsByName ?: run {
                val defs = player.world.definitions
                val m = HashMap<String, Int>()
                for (id in 0 until defs.getCount(gg.rsmod.game.fs.def.ItemDef::class.java)) {
                    val def = defs.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id) ?: continue
                    if (def.noted || def.name.isBlank()) continue
                    m.putIfAbsent(def.name.lowercase(), id)
                }
                m.also { itemsByName = it }
            }
        return map[name.lowercase()] ?: -1
    }

    /** The piece's icon: the furniture's interface/flatpack item (2009scape `Decoration` item), else the item of that name, or none. */
    private fun iconOf(
        player: Player,
        piece: PohBuild.Piece,
    ): Int = piece.icon.takeIf { it >= 0 } ?: PohFurniture.PIECE_IDS[piece.obj]?.flatpack?.takeIf { it >= 0 } ?: itemNamed(player, piece.name)

    /** The material lines one entry has room for, and what each following block of them adds to its height. */
    private const val MATERIAL_LINES = 4
    private const val BLOCK_H = MATERIAL_LINES * 12

    /** A place in the list: [column] 0 or 1, [y] from the top of the list, and how high the entry is with all its material lines. */
    internal data class Place(val column: Int, val y: Int, val height: Int)

    /**
     * Where the entries go, given how many materials each asks. [clientscript,poh_furniture_creation_finalise]: <= 3 pieces = header +
     * one column (gap 18); <= 8 = four on the left; else half. 30-12: an entry of more than four materials (the rejuvenation pools,
     * the undead dummies, the rune cases ...) is higher, or the player never sees what he is short of.
     */
    internal fun places(materials: List<Int>): List<Place> {
        val n = materials.size
        val top = if (n <= 3) 36 else 0
        val gap = if (n <= 3) 18 else 4
        val perColumn = if (n <= 3) n else if (n <= 8) 4 else n / 2 + n % 2
        val next = intArrayOf(top, top)
        return materials.mapIndexed { i, count ->
            val column = if (i < perColumn) 0 else 1
            val height = Furniture.ENTRY_H + (maxOf(count, 1) - 1) / MATERIAL_LINES * BLOCK_H
            Place(column, next[column], height).also { next[column] += height + gap }
        }
    }

    /** The Furniture Creation Menu with [pieces] (at most [Furniture.ENTRIES]): the picked piece, or null when closed. */
    suspend fun choosePiece(
        task: QueueTask,
        pieces: List<PohBuild.Piece>,
    ): PohBuild.Piece? {
        val player = task.player
        val shown = pieces.take(Furniture.ENTRIES)
        player.openInterface(FURNITURE, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(FURNITURE, CLOSE, -1..-1, OP1)
        val level = player.skills.getCurrentLevel(Skills.CONSTRUCTION)
        val places = places(shown.map { it.materials.size })
        player.setComponentHidden(FURNITURE, Furniture.HEADER, shown.size > 3)
        // Entries without a piece carry on the material lines of a piece that has more than fit in its own entry.
        var spare = shown.size
        for (i in shown.size until Furniture.ENTRIES) player.setComponentHidden(FURNITURE, Furniture.entry(i), true)
        for (i in shown.indices) {
            val base = Furniture.entry(i)
            val piece = shown[i]
            val x = if (places[i].column == 0) 0 else Furniture.LIST_W - Furniture.ENTRY_W
            player.setComponentHidden(FURNITURE, base, false)
            player.setComponentPosition(FURNITURE, base, x, places[i].y)
            val icon = iconOf(player, piece)
            if (icon >= 0) player.setComponentItem(FURNITURE, base + Furniture.ENTRY_ICON, icon, NO_COUNT)
            player.setComponentHidden(FURNITURE, base + Furniture.ENTRY_ICON, icon < 0)
            val levelText = "Level ${piece.level}"
            player.setComponentText(FURNITURE, base + Furniture.ENTRY_LEVEL, if (level < piece.level) "<col=$RED>$levelText</col>" else levelText)
            player.setComponentText(FURNITURE, base + Furniture.ENTRY_NAME, piece.name)
            val materials =
                piece.materials.map { (item, qty) ->
                    val line = "${plural(materialName(player, item), qty)}: $qty"
                    if (PohBuild.countOf(player, item) < qty) "<col=$RED>$line</col>" else line
                }.chunked(MATERIAL_LINES)
            player.setComponentText(FURNITURE, base + Furniture.ENTRY_MATERIALS, materials.firstOrNull().orEmpty().joinToString("<br>"))
            materials.drop(1).forEachIndexed { block, lines ->
                if (spare >= Furniture.ENTRIES) return@forEachIndexed
                val more = Furniture.entry(spare++)
                player.setComponentPosition(FURNITURE, more, x, places[i].y + (block + 1) * BLOCK_H)
                listOf(Furniture.ENTRY_ICON, Furniture.ENTRY_CROSS).forEach { player.setComponentHidden(FURNITURE, more + it, true) }
                listOf(Furniture.ENTRY_LEVEL, Furniture.ENTRY_NAME, Furniture.ENTRY_KEY).forEach { player.setComponentText(FURNITURE, more + it, "") }
                player.setComponentText(FURNITURE, more + Furniture.ENTRY_MATERIALS, lines.joinToString("<br>"))
                player.setComponentHidden(FURNITURE, more, false)
            }
            val can = canBuild(player, piece)
            player.setComponentHidden(FURNITURE, base + Furniture.ENTRY_CROSS, can)
            player.setComponentText(FURNITURE, base + Furniture.ENTRY_KEY, if (can && i < 9) "${i + 1}:" else "")
            player.setInterfaceEvents(FURNITURE, base, -1..-1, OP1)
        }
        player.runClientScript(
            DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT,
            (FURNITURE shl 16) or Furniture.LIST,
            (FURNITURE shl 16) or Furniture.SCROLLBAR,
            maxOf(places.maxOfOrNull { it.y + it.height } ?: 0, Furniture.CONTENTS_H),
        )
        val index = waitPick(task, FURNITURE) ?: return null
        return shown.getOrNull(index)
    }
}
