package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool
import gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool as T
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*

/**
 * HOUSE-VIEWER (owner 2026-11-28, design v1 approved): the OSRS House Viewer - the house as a map of rooms seen from above, one
 * floor at a time (Dungeon / Ground / Upstairs). A room on the map is selected (the tick) and then moved (Move, then a free cell),
 * turned (Rotate + the arrows) or deleted (Delete); Done carries the change out at once (one house rebuild), Cancel drops it. An
 * empty cell next to a doorway offers "Add room": the Room Creation Menu, then the room is built facing that doorway.
 *
 * Layout: [HouseViewerInterfaceImportTool] (interface [VIEWER]); logic after OSRS (`poh_viewer` clientscripts, OSRS Wiki "House
 * Viewer") and the donors Kronos / Near-Reality `HouseViewer`: room limit, house size, a room below upstairs rooms, one games room /
 * menagerie / gallery, coins and level. The rooms every house comes with (garden, PvP/PvM room, portal chamber, chapel, dining room)
 * move, turn and go like any other (owner 29-12, SPELER-20261229-20); a removed one is put back for free with "Add room". Only the
 * garden can't be deleted: it has the exit portal. Not allowed (house stays consistent): deleting the room the player stands in,
 * moving or turning a room with a staircase / trapdoor / ladder built in it, moving a room that holds up a room above it.
 *
 * Owner 24-12 ('moven lijkt niet te werken'): a built room moves to ANY free cell of the map and turns ANY way, and a room is
 * added on any free cell - as both donors (`House.canMoveRoom` / `canAddRoom` have no doorway rule). Until then a move, a turn or
 * a new room was refused unless a doorway lined up with a neighbour's, with only a chat line behind the window. A refusal now
 * also shows in the window ([refuse]); the red marks in the side panel still show which doorways connect.
 *
 * Opened from House Options ("View House", 398:35) in the player's own house, in building mode.
 */
object PohViewer {
    const val VIEWER = T.VIEWER
    private const val OP1 = 2
    private const val ENABLED = "ff981f"
    private const val DISABLED = "7f7f7f"
    private const val PRESSED = "ffffff"

    private enum class Mode { NONE, MOVE, ORIENT }

    /** What the screen shows: the floor, the raster offset (raster col/row = house cell + offset), the selection and a pending change. */
    private class State(var plane: Int) {
        /** HOUSE-VIEWER 'kamers groter': cells a side shown ([zoom]), their size in px and the raster offset; -1 = not laid out yet. */
        var n = -1
        var size = 0
        var ox = 0
        var oz = 0

        var sel: Pair<Int, Int>? = null
        var mode = Mode.NONE
        var moving = false
        var dest: Pair<Int, Int>? = null
        var rot = 0

        /** A refusal to show in the side panel instead of the hint, until the next click ([refuse]). */
        var note: String? = null

        /** Last sprite/angle/op sent per raster cell (only changes are sent). */
        val sentGfx = arrayOfNulls<String>(T.CELLS * T.CELLS)
        val sentOps = arrayOfNulls<String>(T.CELLS * T.CELLS)
        val sentTick = arrayOfNulls<Boolean>(T.CELLS * T.CELLS)
    }

    private val STATE = AttributeKey<State>()

    /** A room on the map: its name, OSRS room type (the picture), its turn, and what it is. */
    private class View(val name: String, val osrsType: Int, val rot: Int, val built: PohRooms.Built?, val fixed: PlayerHouse.Room?) {
        /** The name inside a sentence ("the PvP/PvM room", "the kitchen"). */
        val shown: String get() = fixed?.displayName ?: name.lowercase()
    }

    /** OSRS `poh_room.room_type` of a room built here (the dungeon pit, not in OSRS, shows as the dungeon cross). */
    private fun osrsType(t: PohRooms.RoomType): Int =
        when (t) {
            PohRooms.RoomType.PARLOUR -> 1
            PohRooms.RoomType.GARDEN -> 2
            PohRooms.RoomType.KITCHEN -> 3
            PohRooms.RoomType.DINING_ROOM -> 4
            PohRooms.RoomType.BEDROOM -> 5
            PohRooms.RoomType.GAMES_ROOM -> 6
            PohRooms.RoomType.SKILL_HALL -> 7
            PohRooms.RoomType.SKILL_HALL_UP -> 8
            PohRooms.RoomType.QUEST_HALL -> 9
            PohRooms.RoomType.QUEST_HALL_UP -> 10
            PohRooms.RoomType.CHAPEL -> 11
            PohRooms.RoomType.WORKSHOP -> 12
            PohRooms.RoomType.STUDY -> 13
            PohRooms.RoomType.PORTAL_CHAMBER -> 14
            PohRooms.RoomType.THRONE_ROOM -> 15
            PohRooms.RoomType.OUBLIETTE -> 16
            PohRooms.RoomType.DUNGEON_CORRIDOR -> 17
            PohRooms.RoomType.DUNGEON_JUNCTION, PohRooms.RoomType.DUNGEON_PIT -> 18
            PohRooms.RoomType.DUNGEON_STAIRS -> 19
            PohRooms.RoomType.TREASURE_ROOM -> 20
            PohRooms.RoomType.FORMAL_GARDEN -> 21
            PohRooms.RoomType.COMBAT_ROOM -> 22
            PohRooms.RoomType.COSTUME_ROOM -> 23
            PohRooms.RoomType.MENAGERIE -> 25
            PohRooms.RoomType.SUPERIOR_GARDEN -> 26
            PohRooms.RoomType.ACHIEVEMENT_GALLERY -> 27
            PohRooms.RoomType.PORTAL_NEXUS -> 28
        }

    private fun osrsType(r: PlayerHouse.Room): Int =
        when (r) {
            PlayerHouse.Room.GARDEN -> 2
            PlayerHouse.Room.PVM_ROOM -> 22
            PlayerHouse.Room.PORTAL_CHAMBER -> 14
            PlayerHouse.Room.CHAPEL -> 11
            PlayerHouse.Room.DINING_ROOM -> 4
        }

    /** enum_1423: OSRS room type -> frame of `poh_room_layouts` (the two hall tops share their hall's picture). */
    fun frameOf(osrsType: Int): Int =
        when {
            osrsType <= 7 -> osrsType - 1
            osrsType == 8 -> 6
            osrsType <= 10 -> 7
            else -> osrsType - 3
        }

    /** OSRS `16384 * (4 - rot) % 65536`. */
    private fun angle(rot: Int): Int = 16384 * ((4 - (rot and 3)) % 4)

    private fun fixedAt(
        player: Player,
        x: Int,
        z: Int,
        plane: Int,
    ): PlayerHouse.Room? = if (plane != PohRooms.GROUND_FLOOR) null else PlayerHouse.fixedAt(player, x, z)

    private fun fixedRot(
        player: Player,
        r: PlayerHouse.Room,
    ): Int = (r.baseRot + PlayerHouse.roomRotation(player, r)) and 3

    private fun viewAt(
        player: Player,
        x: Int,
        z: Int,
        plane: Int,
    ): View? {
        fixedAt(player, x, z, plane)?.let { r -> return View(r.displayName.replaceFirstChar { it.uppercase() }, osrsType(r), fixedRot(player, r), null, r) }
        val b = PohRooms.roomAt(player, x, z, plane) ?: return null
        return View(b.type.displayName, osrsType(b.type), b.rot, b, null)
    }

    /** Doorway sides (0 west, 1 north, 2 east, 3 south) of the room at [x],[z] on [plane], with [rot] instead of its own turn. */
    private fun doorSides(
        player: Player,
        x: Int,
        z: Int,
        plane: Int,
        rot: Int? = null,
    ): Set<Int> {
        fixedAt(player, x, z, plane)?.let { r ->
            // [PlayerHouse.doorSides] has the plan's turn in it already; [rot] is the whole turn, as [fixedRot].
            val turn = (rot ?: fixedRot(player, r)) - r.baseRot
            return PlayerHouse.doorSides(player.world, PlayerHouse.styleOf(player), r).map { (it + turn) and 3 }.toSet()
        }
        val b = PohRooms.roomAt(player, x, z, plane) ?: return emptySet()
        return PohConstruct.doorSides(player, b.type, rot ?: b.rot)
    }

    private fun step(side: Int): Pair<Int, Int> =
        when (side and 3) {
            0 -> -1 to 0
            1 -> 0 to 1
            2 -> 1 to 0
            else -> 0 to -1
        }

    /** The sides of cell [x],[z] whose neighbour has a doorway facing it ([except] = a cell to treat as empty: the room being moved). */
    private fun facingDoors(
        player: Player,
        x: Int,
        z: Int,
        plane: Int,
        except: Pair<Int, Int>? = null,
    ): Set<Int> =
        (0..3).filter { s ->
            val (dx, dz) = step(s)
            val n = (x + dx) to (z + dz)
            n != except && ((s + 2) and 3) in doorSides(player, n.first, n.second, plane)
        }.toSet()

    private fun inGrid(
        x: Int,
        z: Int,
    ): Boolean = x in 0 until PlayerHouse.HOUSE_CHUNKS && z in 0 until PlayerHouse.HOUSE_CHUNKS

    private fun standingIn(
        player: Player,
        x: Int,
        z: Int,
        plane: Int,
    ): Boolean = PohRooms.cellOf(player.tile) == Triple(x, z, plane)

    /** House size check with the room at [from] moved to [to] (OSRS Wiki maximum dimension). */
    private fun fitsAfterMove(
        player: Player,
        from: Pair<Int, Int>,
        to: Pair<Int, Int>,
    ): Boolean {
        val others = PohRooms.rooms(player).filterNot { it.x to it.z == from }.map { it.x to it.z }
        val cells = PohRooms.fixedCells(player) - from + others + to
        val dim = PohRooms.maxDimension(player.skills.getMaxLevel(Skills.CONSTRUCTION))
        return cells.maxOf { it.first } - cells.minOf { it.first } < dim && cells.maxOf { it.second } - cells.minOf { it.second } < dim
    }

    /** View House (House Options 398:35): only in the player's own house, in building mode. */
    fun open(player: Player) {
        if (!PlayerHouse.ownsHouseAt(player)) {
            player.message("You can only do that in your own house.")
            return
        }
        if (!PohBuild.requireBuildMode(player)) return
        val plane = PohRooms.cellOf(player.tile)?.third ?: PohRooms.GROUND_FLOOR
        open(player, plane, null)
    }

    private fun open(
        player: Player,
        plane: Int,
        sel: Pair<Int, Int>?,
    ) {
        val state = State(plane)
        state.sel = sel
        player.attr[STATE] = state
        player.openInterface(VIEWER, InterfaceDestination.MAIN_SCREEN)
        listOf(T.CLOSE, T.MOVE, T.ROTATE, T.DELETE, T.CANCEL, T.DONE, T.DUNGEON, T.GROUND, T.UPSTAIRS, T.CLOCKWISE_BUTTON, T.ANTICLOCKWISE_BUTTON).forEach {
            player.setInterfaceEvents(VIEWER, it, -1..-1, OP1)
        }
        for (row in 0 until T.CELLS) for (col in 0 until T.CELLS) player.setInterfaceEvents(VIEWER, T.cell(col, row), -1..-1, OP1)
        refresh(player)
    }

    private fun state(player: Player): State? = player.attr[STATE]?.takeIf { player.interfaces.isVisible(VIEWER) }

    fun close(player: Player) {
        player.attr.remove(STATE)
        player.closeInterface(VIEWER)
    }

    private fun ops(
        player: Player,
        component: Int,
        op: String?,
        opBase: String = "",
    ) = player.runClientScript(T.OPS_SCRIPT, (VIEWER shl 16) or component, if (op == null) 0 else 1, op ?: "", opBase)

    private fun button(
        player: Player,
        id: Int,
        label: String,
        enabled: Boolean,
        pressed: Boolean = false,
    ) {
        player.setComponentHidden(VIEWER, id + T.BUTTON_RED, !pressed)
        val colour = if (pressed) PRESSED else if (enabled) ENABLED else DISABLED
        player.setComponentText(VIEWER, id + T.BUTTON_LABEL, "<col=$colour>$label</col>")
        ops(player, id, if (enabled && !pressed) label else null)
    }

    private fun arrow(
        player: Player,
        id: Int,
        label: String,
        enabled: Boolean,
    ) {
        player.setComponentHidden(VIEWER, id + 2, !enabled)
        player.setComponentHidden(VIEWER, id + T.ARROW_DIM, enabled)
        ops(player, id, if (enabled) label else null)
    }

    /** HouseViewerInterfaceImportTool.LAYOUT_SCRIPT (kept here so a plugin fastpatch compiles against the released game jar). */
    private const val LAYOUT_SCRIPT = 5441

    /** Map side in px (the 9 x 32 px map layer of interface 1255). */
    private const val MAP_PX = T.CELLS * T.CELL

    /**
     * HOUSE-VIEWER wens eigenaar 28-11 ('het gedeelte houseviewer was wel heel klein'): instead of OSRS' fixed 9 x 32 px the map
     * zooms to the house - the house (fixed rooms + every built room, all floors) plus one free cell round it (a room can only be
     * added or moved next to a doorway), 5 to [PlayerHouse.HOUSE_CHUNKS] cells a side over the same 288 px, centred like
     * `poh_viewer_finalise`. Re-laid out whenever the house outgrows it (a room added or moved at the edge).
     */
    private fun zoom(player: Player): Triple<Int, Int, Int> {
        val cells = PohRooms.fixedCells(player) + PohRooms.rooms(player).map { it.x to it.z }
        val w = cells.maxOf { it.first } - cells.minOf { it.first } + 1
        val h = cells.maxOf { it.second } - cells.minOf { it.second } + 1
        val n = (maxOf(w, h) + 2).coerceIn(5, PlayerHouse.HOUSE_CHUNKS)
        val ox = (n - w) / 2 - cells.minOf { it.first }
        val oz = (n - h) / 2 - cells.minOf { it.second }
        return Triple(n, ox, oz)
    }

    private fun layout(
        player: Player,
        s: State,
    ) {
        val (n, ox, oz) = zoom(player)
        if (n == s.n && ox == s.ox && oz == s.oz) return
        s.n = n
        s.ox = ox
        s.oz = oz
        s.size = MAP_PX / n
        val start = (MAP_PX - n * s.size) / 2
        for (row in 0 until T.CELLS) {
            for (col in 0 until T.CELLS) {
                val c = T.cell(col, row)
                // A cell outside the house grid (the house lies against its edge) is not drawn: nothing can stand there.
                val shown = col < n && row < n && inGrid(col - ox, row - oz)
                player.setComponentHidden(VIEWER, c, !shown)
                if (shown) {
                    player.runClientScript(
                        LAYOUT_SCRIPT, (VIEWER shl 16) or c, (VIEWER shl 16) or (c + 1), (VIEWER shl 16) or (c + T.CELL_ROOM),
                        start + col * s.size, start + (n - 1 - row) * s.size, s.size,
                    )
                }
            }
        }
        s.sentGfx.fill(null)
        s.sentOps.fill(null)
        s.sentTick.fill(null)
    }

    /** Redraws the map (only the cells that changed) and the side panel from the player's house and the pending change. */
    private fun refresh(player: Player) {
        val s = player.attr[STATE] ?: return
        layout(player, s)
        val sel = s.sel
        val selView = sel?.let { viewAt(player, it.first, it.second, s.plane) }
        if (selView == null) {
            s.sel = null
            s.mode = Mode.NONE
        }
        val orient = s.mode == Mode.ORIENT
        // Where the selected room is drawn: its destination while moving, with the pending turn while orienting.
        val shownAt = if (orient && s.moving) s.dest else s.sel
        for (row in 0 until T.CELLS) {
            for (col in 0 until T.CELLS) {
                val i = col + row * T.CELLS
                if (col >= s.n || row >= s.n) continue
                val x = col - s.ox
                val z = row - s.oz
                val valid = inGrid(x, z)
                val here = x to z
                var view = if (valid) viewAt(player, x, z, s.plane) else null
                var rot = view?.rot ?: 0
                if (orient && s.moving && here == s.sel) view = null
                if (orient && here == shownAt && selView != null) {
                    view = selView
                    rot = s.rot
                }
                val gfx = if (view == null) "-1,0" else "${HouseViewerInterfaceImportTool.roomSprite(frameOf(view.osrsType))},${angle(rot)}"
                if (s.sentGfx[i] != gfx) {
                    s.sentGfx[i] = gfx
                    val (sprite, a) = gfx.split(',').map { it.toInt() }
                    player.runClientScript(T.GFX_SCRIPT, (VIEWER shl 16) or (T.cell(col, row) + T.CELL_ROOM), sprite, a)
                }
                val tick = view != null && here == shownAt
                if (s.sentTick[i] != tick) {
                    s.sentTick[i] = tick
                    player.setComponentHidden(VIEWER, T.cell(col, row) + T.CELL_TICK, !tick)
                }
                val op =
                    when {
                        !valid -> ""
                        s.mode == Mode.NONE && view != null -> "Select|<col=ff9040>${view.name}</col>"
                        s.mode == Mode.NONE -> "Add room|"
                        s.mode == Mode.MOVE && view == null -> "Select|"
                        else -> ""
                    }
                if (s.sentOps[i] != op) {
                    s.sentOps[i] = op
                    ops(player, T.cell(col, row), op.substringBefore('|').ifEmpty { null }, op.substringAfter('|', ""))
                }
            }
        }
        // Side panel (`poh_viewer_sideupdate`).
        val shownRot = if (orient) s.rot else selView?.rot ?: 0
        player.setComponentText(VIEWER, T.NAME, selView?.name ?: "---")
        player.runClientScript(
            T.GFX_SCRIPT, (VIEWER shl 16) or T.GFX,
            selView?.let { HouseViewerInterfaceImportTool.roomSprite(frameOf(it.osrsType)) } ?: -1, angle(shownRot),
        )
        val at = shownAt ?: sel
        val doors = if (selView != null && at != null) doorSidesShown(player, s, selView, shownRot) else emptySet()
        val facing = if (selView != null && at != null) facingDoors(player, at.first, at.second, s.plane, except = if (s.moving) sel else null) else emptySet()
        mapOf(1 to T.NEIGHBOUR_N, 3 to T.NEIGHBOUR_S, 2 to T.NEIGHBOUR_E, 0 to T.NEIGHBOUR_W).forEach { (side, comp) ->
            player.setComponentHidden(VIEWER, comp, !(side in doors && side in facing))
        }
        when {
            selView == null -> {
                player.setComponentText(VIEWER, T.HINT, "Select a room on the map.")
                button(player, T.MOVE, "Move", false)
                button(player, T.ROTATE, "Rotate", false)
                button(player, T.DELETE, "Delete", false)
                button(player, T.CANCEL, "Cancel", false)
                button(player, T.DONE, "Done", false)
                arrow(player, T.CLOCKWISE_BUTTON, "Clockwise", false)
                arrow(player, T.ANTICLOCKWISE_BUTTON, "Counter-clockwise", false)
            }
            s.mode == Mode.MOVE -> {
                player.setComponentText(VIEWER, T.HINT, "Use the map to select a position for the room.")
                button(player, T.MOVE, "Move", false, pressed = true)
                button(player, T.ROTATE, "Rotate", false)
                button(player, T.DELETE, "Delete", false)
                button(player, T.CANCEL, "Cancel", true)
                button(player, T.DONE, "Done", false)
                arrow(player, T.CLOCKWISE_BUTTON, "Clockwise", false)
                arrow(player, T.ANTICLOCKWISE_BUTTON, "Counter-clockwise", false)
            }
            orient -> {
                player.setComponentText(VIEWER, T.HINT, "Choose an orientation for the room, then select 'Done'.")
                button(player, T.MOVE, "Move", false, pressed = s.moving)
                button(player, T.ROTATE, "Rotate", false, pressed = !s.moving)
                button(player, T.DELETE, "Delete", false)
                button(player, T.CANCEL, "Cancel", true)
                button(player, T.DONE, "Done", true)
                arrow(player, T.CLOCKWISE_BUTTON, "Clockwise", true)
                arrow(player, T.ANTICLOCKWISE_BUTTON, "Counter-clockwise", true)
            }
            else -> {
                player.setComponentText(VIEWER, T.HINT, "Use the options to edit the room.")
                button(player, T.MOVE, "Move", true)
                button(player, T.ROTATE, "Rotate", true)
                button(player, T.DELETE, "Delete", selView.fixed != PlayerHouse.Room.GARDEN)
                button(player, T.CANCEL, "Cancel", false)
                button(player, T.DONE, "Done", false)
                arrow(player, T.CLOCKWISE_BUTTON, "Clockwise", false)
                arrow(player, T.ANTICLOCKWISE_BUTTON, "Counter-clockwise", false)
            }
        }
        s.note?.let { player.setComponentText(VIEWER, T.HINT, "<col=ff3030>$it</col>") }
        s.note = null
        val rooms = PohRooms.rooms(player)
        val idle = s.mode == Mode.NONE
        button(player, T.DUNGEON, "Dungeon", idle && s.plane != PohRooms.DUNGEON && rooms.any { it.plane == PohRooms.DUNGEON }, pressed = s.plane == PohRooms.DUNGEON)
        button(player, T.GROUND, "Ground", idle && s.plane != PohRooms.GROUND_FLOOR, pressed = s.plane == PohRooms.GROUND_FLOOR)
        button(player, T.UPSTAIRS, "Upstairs", idle && s.plane != PohRooms.UPSTAIRS && rooms.any { it.plane == PohRooms.UPSTAIRS }, pressed = s.plane == PohRooms.UPSTAIRS)
    }

    private fun doorSidesShown(
        player: Player,
        s: State,
        view: View,
        rot: Int,
    ): Set<Int> {
        val sel = s.sel ?: return emptySet()
        return doorSides(player, sel.first, sel.second, s.plane, rot)
    }

    /** The turns of the selected room that put one of its doorways on a neighbour's doorway at [at] (the default after a move). */
    private fun liningUp(
        player: Player,
        s: State,
        at: Pair<Int, Int>,
    ): List<Int> {
        val sel = s.sel ?: return emptyList()
        val facing = facingDoors(player, at.first, at.second, s.plane, except = sel)
        return (0..3).filter { r -> doorSides(player, sel.first, sel.second, s.plane, r).any { it in facing } }
    }

    /** A refused click: the reason as a game message and, in red, in the window itself (the chat is easily missed behind it). */
    private fun refuse(
        player: Player,
        s: State,
        reason: String,
    ) {
        player.message(reason)
        s.note = reason
        refresh(player)
    }

    // ---- clicks ----

    fun clickCell(
        player: Player,
        col: Int,
        row: Int,
    ) {
        val s = state(player) ?: return
        if (col >= s.n || row >= s.n) return
        val x = col - s.ox
        val z = row - s.oz
        if (!inGrid(x, z)) return
        val view = viewAt(player, x, z, s.plane)
        when (s.mode) {
            Mode.NONE -> {
                if (view != null) {
                    s.sel = x to z
                    refresh(player)
                } else {
                    addRoom(player, s, x, z)
                }
            }
            Mode.MOVE -> {
                val sel = s.sel ?: return
                val room = viewAt(player, sel.first, sel.second, s.plane) ?: return
                if (view != null) return
                if (!fitsAfterMove(player, sel, x to z)) {
                    val dim = PohRooms.maxDimension(player.skills.getMaxLevel(Skills.CONSTRUCTION))
                    refuse(player, s, "Your house can't be any bigger: with your Construction level it may only be $dim rooms across.")
                    return
                }
                if (s.plane == PohRooms.UPSTAIRS && !PohRooms.supportsAbove(player, x, z)) {
                    refuse(player, s, "There is no room below to hold up a room there.")
                    return
                }
                // Any free cell will do (Kronos `HouseViewer.moveRoom`); the room arrives turned so a doorway connects when one can.
                val lining = liningUp(player, s, x to z)
                s.dest = x to z
                s.moving = true
                s.mode = Mode.ORIENT
                s.rot = if (room.rot in lining || lining.isEmpty()) room.rot else lining.first()
                refresh(player)
            }
            Mode.ORIENT -> Unit
        }
    }

    fun clickMove(player: Player) {
        val s = state(player) ?: return
        if (s.mode != Mode.NONE) return
        val sel = s.sel ?: return
        val room = viewAt(player, sel.first, sel.second, s.plane) ?: return
        val name = room.shown
        when {
            s.plane == PohRooms.GROUND_FLOOR && PohRooms.holdsUp(player, sel.first, sel.second) ->
                refuse(player, s, "You can't move the $name: it holds up the room above it.")
            room.built != null && PohRooms.hasJoin(player, room.built) -> refuse(player, s, "You'll have to remove the stairs from the $name before you can move it.")
            else -> {
                s.mode = Mode.MOVE
                s.moving = true
                refresh(player)
            }
        }
    }

    fun clickRotate(player: Player) {
        val s = state(player) ?: return
        if (s.mode != Mode.NONE) return
        val sel = s.sel ?: return
        val view = viewAt(player, sel.first, sel.second, s.plane) ?: return
        val name = view.shown
        // A room may turn with the player in it (the rebuild puts them on the nearest free tile).
        if (view.built != null && PohRooms.hasJoin(player, view.built)) {
            refuse(player, s, "You'll have to remove the stairs from the $name before you can turn it.")
            return
        }
        s.mode = Mode.ORIENT
        s.moving = false
        s.dest = null
        s.rot = view.rot
        refresh(player)
    }

    fun clickTurn(
        player: Player,
        clockwise: Boolean,
    ) {
        val s = state(player) ?: return
        if (s.mode != Mode.ORIENT) return
        // A room turns any way (OSRS and the donors): a doorway onto a wall is simply closed off.
        s.rot = (s.rot + if (clockwise) 1 else 3) and 3
        refresh(player)
    }

    fun clickCancel(player: Player) {
        val s = state(player) ?: return
        if (s.mode == Mode.NONE) return
        s.mode = Mode.NONE
        s.moving = false
        s.dest = null
        refresh(player)
    }

    fun clickDone(player: Player) {
        val s = state(player) ?: return
        if (s.mode != Mode.ORIENT) return
        val sel = s.sel ?: return
        val view = viewAt(player, sel.first, sel.second, s.plane) ?: return
        val at = (if (s.moving) s.dest else sel) ?: return
        val fixed = view.fixed
        val built = view.built
        if (s.moving) {
            // Re-check what may have changed since Move: the cell is still free and in the house limits.
            if (viewAt(player, at.first, at.second, s.plane) != null || !fitsAfterMove(player, sel, at)) return
            // Standing in the room that moves: the player goes with it (the rebuild keeps their place in the house).
            if (standingIn(player, sel.first, sel.second, s.plane)) {
                player.moveTo(player.tile.transform((at.first - sel.first) * 8, (at.second - sel.second) * 8))
            }
        }
        if (fixed != null) {
            PlayerHouse.setRoomRotation(player, fixed, (s.rot - fixed.baseRot) and 3)
            if (s.moving) PlayerHouse.placeFixed(player, fixed, at.first, at.second)
        } else if (built != null) {
            if (s.moving) PohRooms.moveRoom(player, built, at.first, at.second, s.rot) else PohRooms.addRoom(player, built.copy(rot = s.rot))
        }
        player.playSound(Sfx.POH_BUILD_WOOD)
        reload(player, s.plane, at)
    }

    /** Rebuilds the house around the player (one rebuild per change) and shows the viewer again on the same floor. */
    private fun reload(
        player: Player,
        plane: Int,
        sel: Pair<Int, Int>?,
    ) {
        PlayerHouse.rebuild(player)
        open(player, plane, sel)
    }

    fun clickDelete(player: Player) {
        val s = state(player) ?: return
        if (s.mode != Mode.NONE) return
        val sel = s.sel ?: return
        fixedAt(player, sel.first, sel.second, s.plane)?.let {
            deleteFixed(player, s, it)
            return
        }
        val room = PohRooms.roomAt(player, sel.first, sel.second, s.plane) ?: return
        val name = room.type.displayName.lowercase()
        when {
            standingIn(player, room.x, room.z, room.plane) -> refuse(player, s, "You can't delete the room you are standing in.")
            PohRooms.holdsUp(player, room) -> refuse(player, s, "You can't remove the $name: it holds up the room above it.")
            room.type == PohRooms.RoomType.COSTUME_ROOM && PohCostume.anyStored(player) ->
                refuse(player, s, "You'll have to empty the furniture before you can remove the $name.")
            room.type == PohRooms.RoomType.MENAGERIE && PohMenagerie.stored(player) > 0 ->
                refuse(player, s, "You'll have to take your pets out of the pet house before you can remove the $name.")
            else -> {
                val plane = s.plane
                // A dialogue can't run while a main-screen window is open (PawnQueueTaskSet.isPaused): close, ask, show again.
                close(player)
                player.queue {
                    if (options("Yes", "No", title = "Really remove the $name and everything in it?") == 1 && PohRooms.roomAt(player, room.x, room.z, room.plane) == room) {
                        PohRooms.removeRoom(player, room)
                        reload(player, plane, null)
                    } else {
                        open(player, plane, room.x to room.z)
                    }
                }
            }
        }
    }

    /** Delete on a room the house came with: asked first, and it can be put back for free. */
    private fun deleteFixed(
        player: Player,
        s: State,
        room: PlayerHouse.Room,
    ) {
        val refusal =
            if (PlayerHouse.roomAt(player.tile) == room) "You can't delete the room you are standing in." else PohBuild.removeRefusal(player, room)
        if (refusal != null) {
            refuse(player, s, refusal)
            return
        }
        val plane = s.plane
        val sel = s.sel
        close(player)
        player.queue {
            if (options("Yes", "No", title = "Remove the ${room.displayName}?") == 1 && PohBuild.removeRefusal(player, room) == null) {
                PlayerHouse.removeFixed(player, room)
                player.message(PohConstruct.ROOM_DELETED)
                player.message(PohBuild.PUT_BACK)
                reload(player, plane, null)
            } else {
                open(player, plane, sel)
            }
        }
    }

    fun clickLevel(
        player: Player,
        plane: Int,
    ) {
        val s = state(player) ?: return
        if (s.mode != Mode.NONE || s.plane == plane) return
        if (plane != PohRooms.GROUND_FLOOR && PohRooms.rooms(player).none { it.plane == plane }) return
        s.plane = plane
        s.sel = null
        refresh(player)
    }

    /** "Add room" on an empty cell: the limits, the Room Creation Menu, then built with a doorway on a neighbour's when one can. */
    private fun addRoom(
        player: Player,
        s: State,
        x: Int,
        z: Int,
    ) {
        val plane = s.plane
        if (viewAt(player, x, z, plane) != null) return
        val level = player.skills.getCurrentLevel(Skills.CONSTRUCTION)
        val facing = facingDoors(player, x, z, plane)
        when {
            PohRooms.roomCount(player) >= PohRooms.maxRooms(level) && (plane != PohRooms.GROUND_FLOOR || PohRooms.restorable(player).isEmpty()) -> {
                refuse(player, s, "You can't build any more rooms: your Construction level allows ${PohRooms.maxRooms(level)}.")
                return
            }
            !PohRooms.fitsDimension(player, x, z) -> {
                refuse(player, s, "Your house can't be any bigger: with your Construction level it may only be ${PohRooms.maxDimension(level)} rooms across.")
                return
            }
            plane == PohRooms.UPSTAIRS && !PohRooms.supportsAbove(player, x, z) -> {
                refuse(player, s, "There is no room below to hold up a room here.")
                return
            }
        }
        close(player)
        player.queue {
            when (val answer = PohConstruct.askOwnRoom(this, plane)) {
                is PohConstruct.OwnRoom.Put -> {
                    if (answer.room in PohRooms.restorable(player) && PohRooms.roomAt(player, x, z, plane) == null) PohConstruct.putBack(player, answer.room, x, z, facing)
                    reload(player, plane, x to z)
                    return@queue
                }
                PohConstruct.OwnRoom.Cancel -> {
                    open(player, plane, null)
                    return@queue
                }
                PohConstruct.OwnRoom.New -> Unit
            }
            val type = PohBuildUi.chooseRoom(this, plane)
            val reason =
                when {
                    type == null -> ""
                    PohRooms.roomCount(player) >= PohRooms.maxRooms(level) -> "You can't build any more rooms: your Construction level allows ${PohRooms.maxRooms(level)}."
                    !type.buildableOn(plane) -> "You can't build that room on this floor."
                    !PohRooms.onlyOne(player, type) -> "You can only build one ${type.displayName.lowercase()}."
                    level < type.level -> "You need to have a Construction level of ${type.level} to build that room."
                    player.inventory.getItemCount(Items.COINS_995) < type.cost -> PohConstruct.CANT_AFFORD_ROOM
                    else -> null
                }
            if (type == null || reason != null) {
                if (!reason.isNullOrEmpty()) player.message(reason)
                open(player, plane, null)
                return@queue
            }
            // Any free cell (Kronos `HouseViewer.addRoom`); turned so a doorway connects when one can, Rotate does the rest.
            val rot = (0..3).firstOrNull { r -> PohConstruct.doorSides(player, type, r).any { it in facing } } ?: 0
            // Re-check after the menu (the coins may have gone, the cell may be taken).
            if (PohRooms.roomAt(player, x, z, plane) != null || player.inventory.getItemCount(Items.COINS_995) < type.cost) {
                open(player, plane, null)
                return@queue
            }
            player.inventory.remove(Items.COINS_995, type.cost)
            PohRooms.addRoom(player, PohRooms.Built(type, x, z, plane, rot))
            player.playSound(Sfx.POH_BUILD_WOOD)
            reload(player, plane, x to z)
        }
    }
}
