package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*

/**
 * CONSTRUCTION-99 (owner 2026-11-26): building rooms and furniture in the player's own house, as OSRS - in building mode a doorway
 * onto an empty cell builds a new room there (coins, Construction level, the OSRS room limit and house size), a doorway of a built
 * room rotates or removes it, every furniture hotspot of a built room builds its pieces (OSRS Wiki level, experience and materials,
 * [PohFurnitureData]) and Remove takes a piece down again.
 *
 * Mechanism after 2009scape `BuildRoomDialogue` / `ConstructionInterface` / `BuildingUtils` and Darkan `House` (rev 727): rooms
 * cost coins only and give no experience; a piece takes its materials, plays the hotspot's build animation and gives its
 * experience once (a rug or a combat ring fills every spot of its group at once). The rooms every house comes with (garden, PvP/PvM
 * room, portal chamber, chapel, dining room) turn, move and go like the others (30-12); all but the garden, which has the exit portal.
 *
 * Every click comes through [override] (an object override): only a hotspot or piece inside a room the player built himself is
 * taken, so the fixed house's own bindings keep working.
 */
object PohConstruct {
    private const val BUILD = "build"
    private const val REMOVE = "remove"

    /** Wall rotation (0 west, 1 north, 2 east, 3 south) -> cell step. */
    private fun step(side: Int): Pair<Int, Int> =
        when (side and 3) {
            0 -> -1 to 0
            1 -> 0 to 1
            2 -> 1 to 0
            else -> 0 to -1
        }

    private fun optionOf(
        player: Player,
        obj: GameObject,
        opt: Int,
    ): String? = player.world.definitions.get(ObjectDef::class.java, obj.id).options.getOrNull(opt - 1)?.lowercase()

    private fun isDoorHotspot(
        player: Player,
        id: Int,
    ): Boolean = player.world.definitions.get(ObjectDef::class.java, id).name.equals("door hotspot", true)

    /** The workshop's tool racks that have a next one. */
    private val TOOL_RACKS = 13699..13702

    /** The object override: true when the click was a Construction action of a built room (or a new room) and is handled. */
    fun override(
        player: Player,
        obj: GameObject,
        opt: Int,
    ): Boolean {
        if (PlayerHouse.houseArea(obj.tile) == null) {
            if (isDoorHotspot(player, obj.id)) gg.rsmod.plugins.content.cmd.TestLib.deny(player, "poh: door ${obj.id}@${obj.tile} not in a house area")
            return false
        }
        val option = optionOf(player, obj, opt)
        if (option == null) {
            gg.rsmod.plugins.content.cmd.TestLib.deny(player, "poh: loc ${obj.id} has no option $opt")
            return false
        }
        if (option != BUILD && option != REMOVE) {
            if (PohNexusRoom.handles(obj.id)) return PohNexusRoom.handle(player, obj, option)
            if (PohLevels.handles(obj.id)) return PohLevels.handle(player, obj, option)
            if (PohMenagerie.handles(obj.id)) return PohMenagerie.handle(player, obj, option)
            if (PohCostume.handles(obj.id)) return PohCostume.handle(player, obj, option)
            if (PohSuperiorGarden.handles(obj.id)) return PohSuperiorGarden.handle(player, obj, option)
            if (PohGallery.handles(obj.id)) return PohGallery.handle(player, obj, option)
            if (PohCapeHanger.handles(obj.id)) return PohCapeHanger.handle(player, obj, option)
            if (option == "scry" || (option == "upgrade" && obj.id in TOOL_RACKS)) {
                player.queue { if (option == "scry") PohFurnitureUse.scry(this, obj) else upgradePiece(this, obj) }
                return true
            }
            if (PohWorkshop.handles(obj.id) && (option == "upgrade" || !PohFurnitureUse.handles(obj.id))) return PohWorkshop.handle(player, obj, option)
            return PohFurnitureUse.handles(obj.id) && PohFurnitureUse.handle(player, obj, option)
        }
        if (!PlayerHouse.ownsHouseAt(player)) {
            gg.rsmod.plugins.content.cmd.TestLib.deny(player, "poh: not the owner's house")
            return false
        }
        if (option == BUILD && isDoorHotspot(player, obj.id)) {
            val target = doorTarget(player, obj)
            if (target == null) {
                gg.rsmod.plugins.content.cmd.TestLib.deny(player, "poh: door ${obj.id}@${obj.tile.x},${obj.tile.z} r${obj.rot} has no target cell")
                return false
            }
            val (cell, side) = target
            val (cellX, cellZ, plane) = cell
            val fixed = plane == PohRooms.GROUND_FLOOR && PohRooms.fixedCells(player).contains(cellX to cellZ)
            if (fixed) {
                gg.rsmod.plugins.content.cmd.TestLib.deny(player, "poh: door leads to fixed cell $cellX,$cellZ")
                return false
            }
            player.queue { doorBuild(this, cellX, cellZ, plane, side) }
            return true
        }
        if (option == BUILD && PohFurniture.hotspotOf(obj.id) != null) {
            val found = PohRooms.spotAt(player, obj, matchLoc = true) ?: return false
            player.queue { buildFurniture(this, found.first, found.second) }
            return true
        }
        if (option == REMOVE && (PohFurniture.PIECE_IDS.containsKey(obj.id) || obj.id in PohFurnitureUse.PORTALS || obj.id in PohRoomExtras.LIT_PIECES)) {
            val found = PohRooms.spotAt(player, obj, matchLoc = false) ?: return false
            if (PohRooms.furniture(player)[found.second.key(found.first)] == null) return false
            player.queue { removeFurniture(this, found.first, found.second) }
            return true
        }
        return false
    }

    /**
     * The cell a doorway leads to from where the player stands, with the side of that cell the doorway is on (the side a room
     * there must have a door on). Null when the doorway leads outside the house.
     */
    private fun doorTarget(
        player: Player,
        hotspot: GameObject,
    ): Pair<Triple<Int, Int, Int>, Int>? {
        val area = PlayerHouse.houseArea(hotspot.tile) ?: return null
        val (sx, sz) = step(hotspot.rot)
        val across = hotspot.tile.transform(sx, sz)
        fun cell(t: Tile) = PohRooms.cellOf(area.bottomLeftX, area.bottomLeftZ, t)
        val own = cell(hotspot.tile) ?: return null
        val other = cell(across)
        val mine = cell(player.tile)
        val target = (if (mine == other) own else other) ?: return null
        val from = (if (target == own) other else own) ?: return null
        if (target.third != from.third) return null
        val dx = from.first - target.first
        val dz = from.second - target.second
        val side =
            when {
                dx < 0 -> 0
                dz > 0 -> 1
                dx > 0 -> 2
                else -> 3
            }
        return target to side
    }

    /** The sides of [type]'s template that have a doorway, for rotation [rot] (also the House Viewer's door marks, [PohViewer]). */
    internal fun doorSides(
        player: Player,
        type: PohRooms.RoomType,
        rot: Int,
    ): Set<Int> {
        val world = player.world
        val template = type.template(PlayerHouse.styleOf(player))
        return world.chunks.get(template.chunkCoords, createIfNeeded = true)!!
            .getEntities<gg.rsmod.game.model.entity.StaticObject>(gg.rsmod.game.model.EntityType.STATIC_OBJECT)
            .filter { it.tile.height == template.height && isDoorHotspot(player, it.id) }
            .map { (it.rot + rot) and 3 }
            .toSet()
    }

    /** The rotations of [type] that keep a doorway on [side] (the room it is entered from). */
    fun rotationsFacing(
        player: Player,
        type: PohRooms.RoomType,
        side: Int,
    ): List<Int> = (0..3).filter { side in doorSides(player, type, it) }

    /** Build on a doorway: a new room in an empty cell, or the built room behind it rotated / removed. */
    private suspend fun doorBuild(
        task: QueueTask,
        cellX: Int,
        cellZ: Int,
        plane: Int,
        side: Int,
    ) {
        val player = task.player
        if (!PohBuild.requireBuildMode(player)) return
        val existing = PohRooms.roomAt(player, cellX, cellZ, plane)
        if (existing != null) {
            manageRoom(task, existing)
            return
        }
        val level = player.skills.getCurrentLevel(Skills.CONSTRUCTION)
        if (!PohRooms.fitsDimension(player, cellX, cellZ)) {
            val dim = PohRooms.maxDimension(level)
            task.messageBox("Your house can't be any bigger: with your Construction level it may only be $dim rooms across.")
            return
        }
        if (plane == PohRooms.UPSTAIRS && !PohRooms.supportsAbove(player, cellX, cellZ)) {
            task.messageBox("There is no room below to hold up a room here.")
            return
        }
        if (PohRooms.roomCount(player) >= PohRooms.maxRooms(level)) {
            task.messageBox("You can't build any more rooms: your Construction level allows ${PohRooms.maxRooms(level)}.")
            return
        }
        // BOUWKAMER-GUI (owner 28-11): the OSRS Room Creation Menu lists every room; one that can't go on this floor is refused here.
        val type = PohBuildUi.chooseRoom(task, plane) ?: return
        if (!type.buildableOn(plane)) {
            task.messageBox("You can't build that room on this floor.")
            return
        }
        if (!PohRooms.onlyOne(player, type)) {
            task.messageBox("You can only build one ${type.displayName.lowercase()}.")
            return
        }
        if (level < type.level) {
            task.messageBox("You need to have a Construction level of ${type.level} to build that room.")
            return
        }
        if (player.inventory.getItemCount(Items.COINS_995) < type.cost) {
            player.message(CANT_AFFORD_ROOM)
            return
        }
        val rotations = rotationsFacing(player, type, side)
        if (rotations.isEmpty()) {
            task.messageBox("That room has no doorway that could face this way.")
            return
        }
        val rot = previewRoom(task, type, cellX, cellZ, plane, rotations, oneDoor = doorSides(player, type, 0).size == 1) ?: return
        // Re-check after the preview (the coins may have gone, the cell may be taken).
        if (PohRooms.roomAt(player, cellX, cellZ, plane) != null || player.inventory.getItemCount(Items.COINS_995) < type.cost) return
        player.inventory.remove(Items.COINS_995, type.cost)
        PohRooms.addRoom(player, PohRooms.Built(type, cellX, cellZ, plane, rot))
        player.playSound(Sfx.POH_BUILD_WOOD)
        PlayerHouse.rebuild(player)
    }

    /**
     * BOUWKAMER-GUI (owner 28-11 'are you sure ... check hoe osrs dat doet'; OSRS Wiki "Player-owned house": "When a room is selected,
     * the player will see a ghost version of the new room and will be able to rotate the room to any desired rotation provided that
     * the doorways line up"): the picked room stands in place as a ghost of locs ([ghostLocs], unpaid, never saved) with Rotate clockwise /
     * Rotate anticlockwise / Build / Cancel. Returns the rotation on Build; on Cancel, walking away or logging out the preview goes.
     */
    private suspend fun previewRoom(
        task: QueueTask,
        type: PohRooms.RoomType,
        cellX: Int,
        cellZ: Int,
        plane: Int,
        rotations: List<Int>,
        oneDoor: Boolean = false,
    ): Int? {
        val player = task.player
        var i = 0
        // Owner 28-11 ('de rest flikkert', 'hoe doen donors dit' -> 'ja, zoals Darkan'): no house rebuild per preview or turn - the
        // room's locs are spawned on the empty cell as a ghost (Darkan House.previewRoom) and taken away again; only Build rebuilds.
        val spawned = ArrayList<GameObject>()
        val replaced = ArrayList<GameObject>()
        fun clear() {
            spawned.forEach { player.world.remove(it) }
            replaced.forEach { player.world.spawn(DynamicObject(it)) }
            spawned.clear()
            replaced.clear()
        }
        fun show() {
            clear()
            ghostLocs(player, type, cellX, cellZ, plane, rotations[i]).forEach { obj ->
                val chunk = player.world.chunks.getOrCreate(obj.tile)
                chunk.getEntities<GameObject>(obj.tile, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
                    .firstOrNull { player.world.locLayer(it.type) == player.world.locLayer(obj.type) }
                    ?.let { replaced.add(it) }
                player.world.spawn(obj)
                spawned.add(obj)
            }
        }
        // SPELER-20261231-6 to -12 (owner 31-12 'in een bedroom kan niks gebouwd worden'): the menu's own close action replaced the clean-up
        // that stood in terminateAction, so walking away left the ghost standing as if the room was there and its Build did nothing.
        task.terminateCleanup = {
            clear()
            player.message("The ${type.displayName.lowercase()} has not been built.")
        }
        show()
        while (true) {
            // CON-WERKING-OSRS-1812 punt 04 (TSPS House.Construction.js:864-888, rsprox captures poh_add_room:list): "Select an option"
            // with Rotate clockwise / Rotate anticlockwise / Build / Cancel; a one-door room only Build / Cancel.
            val choice =
                if (oneDoor) {
                    if (task.options(*ONE_DOOR_ROOM_MENU.toTypedArray(), title = ROOM_MENU_TITLE) == 1) 3 else 4
                } else {
                    task.options(*ROOM_MENU.toTypedArray(), title = ROOM_MENU_TITLE)
                }
            when (choice) {
                1, 2 -> {
                    if (rotations.size == 1) {
                        task.messageBox("The ${type.displayName.lowercase()} can only face this way: its doorway must line up.")
                        continue
                    }
                    i = (i + if (choice == 1) 1 else rotations.size - 1) % rotations.size
                    show()
                }
                3 -> {
                    task.terminateCleanup = null
                    clear() // doorBuild rebuilds the house with the room once
                    return rotations[i]
                }
                else -> {
                    task.terminateCleanup = null
                    clear()
                    return null
                }
            }
        }
    }

    /**
     * The ghost of [type] on the empty cell: the template chunk's locs turned by [rot] as the instance would copy them
     * (InstancedMapAllocator), on the cell's corner in the player's house. Upstairs only the Build hotspots, like Darkan.
     */
    private fun ghostLocs(
        player: Player,
        type: PohRooms.RoomType,
        cellX: Int,
        cellZ: Int,
        plane: Int,
        rot: Int,
    ): List<GameObject> {
        val world = player.world
        val map = world.instanceAllocator.getMap(player.tile) ?: return emptyList()
        val base = PohRooms.cornerOf(map.area.bottomLeftX, map.area.bottomLeftZ, cellX, cellZ, plane)
        val template = type.template(PlayerHouse.styleOf(player))
        val source = world.chunks.get(template.chunkCoords, createIfNeeded = true) ?: return emptyList()
        return source.getEntities<GameObject>(gg.rsmod.game.model.EntityType.STATIC_OBJECT)
            .filter { it.tile.height == template.height && it.tile.isInSameChunk(template) }
            .mapNotNull { obj ->
                val def = obj.getDef(world.definitions)
                if (plane != PohRooms.GROUND_FLOOR && def.options.none { it.equals("build", true) }) return@mapNotNull null
                val tile = base.transformAndRotate(obj.tile.x % 8, obj.tile.z % 8, rot, def.getRotatedWidth(obj), def.getRotatedLength(obj))
                if (!tile.isInSameChunk(base)) return@mapNotNull null
                DynamicObject(obj.id, obj.type, (obj.rot + rot) and 3, tile)
            }
    }

    /** CON-WERKING-OSRS-1812 punten 04/05/07: TSPS House.Construction.js:823, 873-888, 978-1000 (rsprox captures). */
    const val ROOM_MENU_TITLE = "Select an option"
    val ROOM_MENU = listOf("Rotate clockwise", "Rotate anticlockwise", "Build", "Cancel")
    val ONE_DOOR_ROOM_MENU = listOf("Build", "Cancel")
    const val CANT_AFFORD_ROOM = "You can't afford to build that room."
    const val ROOM_DELETED = "Room deleted!"

    fun removeRoomTitle(roomName: String): String = "Remove the ${roomName.lowercase()}?"

    /** Before the OSRS question, only for a room holding pieces with no Remove of their own ([stuckPieces], CON99-REMOVE). */
    val STUCK_MENU = listOf("Remove the room", "Remove furniture", "Cancel")

    /**
     * A built room's doorway (CON-WERKING-OSRS-1812 punt 07, TSPS removeRoomPrompt / Zenyte RoomRemovingD): "Remove the parlour?"
     * Yes / No, the Yes says "Room deleted!". Turning a room is the House Viewer's (PohViewer Rotate), as in OSRS. A room holding
     * pieces whose loc has no Remove ([stuckPieces]) first offers "Remove furniture", or those could never be taken down.
     */
    private suspend fun manageRoom(
        task: QueueTask,
        room: PohRooms.Built,
    ) {
        val player = task.player
        val name = room.type.displayName.lowercase()
        val stuck = stuckPieces(player, room)
        if (stuck.isNotEmpty()) {
            when (task.options(*STUCK_MENU.toTypedArray(), title = ROOM_MENU_TITLE)) {
                1 -> Unit
                2 -> {
                    val pieces = stuck.mapIndexed { i, (_, deco) -> PohBuild.Piece(i, deco.name, deco.level, 0.0, emptyList()) }
                    val picked = PohBuild.choose(task, pieces, "Remove which piece?") { it.name } ?: return
                    removeFurniture(task, room, stuck[picked.obj].first)
                    return
                }
                else -> return
            }
        }
        if (PohRooms.holdsUp(player, room)) {
            task.messageBox("You can't remove the $name: it holds up the room above it.")
            return
        }
        if (room.type == PohRooms.RoomType.COSTUME_ROOM && PohCostume.anyStored(player)) {
            task.messageBox("You'll have to empty the furniture before you can remove the $name.")
            return
        }
        if (room.type == PohRooms.RoomType.MENAGERIE && PohMenagerie.stored(player) > 0) {
            task.messageBox("You'll have to take your pets out of the pet house before you can remove the $name.")
            return
        }
        if (task.options("Yes", "No", title = removeRoomTitle(name)) != 1) return
        // Read again after the question: the room may have gone or changed meanwhile.
        if (!PohBuild.requireBuildMode(player) || PohRooms.roomAt(player, room.x, room.z, room.plane) != room) return
        PohRooms.removeRoom(player, room)
        player.message(ROOM_DELETED)
        PlayerHouse.rebuild(player)
    }

    /**
     * CON99-REMOVE: the pieces built in [room] whose loc has no "Remove" in the cache - PohObjectOptionTool took it off ~36 top pieces
     * (opulent rug, mahogany bookcase, telescope, magic tree ...) for the fixed house, which uses the same locs. Without this they
     * could never be taken down again; the room's doorway (Build in building mode) offers them instead. A linked group or a
     * recursive hotspot (a rug's 16 spots) is one entry, as one Remove takes all of it.
     */
    private fun stuckPieces(
        player: Player,
        room: PohRooms.Built,
    ): List<Pair<PohRooms.Spot, PohFurniture.Deco>> {
        val world = player.world
        val area = PlayerHouse.houseAreaOf(player) ?: return emptyList()
        val style = PlayerHouse.styleOf(player)
        val built = PohRooms.furniture(player)
        val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
        return PohRooms.spots(world, style, room, corner)
            .mapNotNull { s ->
                val value = built[s.key(room)] ?: return@mapNotNull null
                val deco = PohFurniture.DECOS[PohRooms.decoKey(value)] ?: return@mapNotNull null
                val id = PohRooms.placedObj(value, style, PohHeraldry.crestIndex(player)) ?: return@mapNotNull null
                val options = world.definitions.get(ObjectDef::class.java, id).options
                if (options.any { it.equals(REMOVE, true) }) null else s to deco
            }.distinctBy { (s, deco) -> if (s.hotspot.type == "INDIVIDUAL") s.key(room) else deco.key }
    }

    private fun pieceOf(deco: PohFurniture.Deco): PohBuild.Piece =
        PohBuild.Piece(deco.objs.first(), deco.name, deco.level, deco.xp, deco.materials, plant = deco.watering && 'H' !in deco.tools, needsTools = deco.tools.isNotEmpty(), icon = if (isDeadmanRug(deco)) Items.DMM2_ARMAGEDDON_RUG_OSRS_29619 else -1)

    /** The spots one build on [spot] fills: its linked group's spots, every spot of a recursive hotspot, or itself. */
    private fun targets(
        player: Player,
        room: PohRooms.Built,
        spot: PohRooms.Spot,
        decoIndex: Int,
    ): List<Pair<PohRooms.Spot, PohFurniture.Deco>> {
        val h = spot.hotspot
        val corner = PlayerHouse.cellCorner(spot.tile) ?: return emptyList()
        val all = PohRooms.spots(player.world, PlayerHouse.styleOf(player), room, corner)
        return when (h.type) {
            "INDIVIDUAL" -> listOfNotNull(h.decos.getOrNull(decoIndex)?.let { spot to it })
            "RECURSIVE", "HABITAT" -> all.filter { it.hotspot === h }.mapNotNull { s -> h.decos.getOrNull(decoIndex)?.let { s to it } }
            else ->
                PohFurniture.group(h).flatMap { g ->
                    val deco = g.decos.getOrNull(decoIndex) ?: return@flatMap emptyList()
                    all.filter { it.hotspot === g }.map { it to deco }
                }
        }
    }

    internal suspend fun buildFurniture(
        task: QueueTask,
        room: PohRooms.Built,
        spot: PohRooms.Spot,
    ) {
        val player = task.player
        if (!PohBuild.requireBuildMode(player)) return
        val decos = spot.hotspot.decos.filterNotNull()
        if (decos.isEmpty()) return
        val pieces = decos.map { pieceOf(it) }
        val picked = PohBuildUi.choosePiece(task, pieces) ?: return
        placePiece(task, room, spot, decos[pieces.indexOf(picked)])
    }

    /**
     * Builds [deco] on [spot] (and the rest of its group): from its flatpack when the player carries one (OSRS: a hammer and the
     * level, no materials and no experience - the workbench gave the experience), else from its materials.
     */
    internal suspend fun placePiece(
        task: QueueTask,
        room: PohRooms.Built,
        spot: PohRooms.Spot,
        deco: PohFurniture.Deco,
        cost: PohBuild.Piece? = null,
        replaces: Int? = null,
    ) {
        val player = task.player
        val world = player.world
        // [cost]: an upgrade with its own OSRS row (a pet house: the "(Upgrade)" materials and experience, [PohMenagerie.UPGRADES]).
        val picked = cost ?: pieceOf(deco)
        val pack = if (cost == null) PohWorkshop.carriedPack(player, deco) else null
        val flatpack = pack != null
        if (flatpack) {
            if (player.skills.getCurrentLevel(Skills.CONSTRUCTION) < deco.level) {
                player.message(PohBuild.levelMessage(deco.level))
                return
            }
            PohBuild.secondSkillRefusal(player, deco.objs.first())?.let {
                player.message(it)
                return
            }
            if (!player.inventory.contains(Items.HAMMER)) {
                task.messageBox("You need a hammer to assemble the flatpack.")
                return
            }
        } else if ('C' in deco.tools && !player.inventory.contains(Items.CHISEL)) {
            task.messageBox("You need a chisel to build that.")
            return
        }
        if (!flatpack && 'W' in deco.tools && 'H' in deco.tools && PohBuild.WATERING_CANS.none { player.inventory.contains(it) }) {
            task.messageBox("You need a watering can with some water in it to plant this.")
            return
        }
        // Deel 7: a crest piece shows the owner's heraldic crest (OSRS Wiki "Oak wall decoration": "requires ... a heraldic crest").
        if (deco.crestPiece && PohHeraldry.crest(player) == null) {
            task.messageBox("You need a family crest for that. Sir Renitee in Falador keeps the records of every family.")
            return
        }
        if (!flatpack && !PohSuperiorGarden.canPlant(task, deco)) return
        // Pools, pet houses and the big wardrobe cost every step at once here: more than fits in a backpack, so the way is Upgrade, as in OSRS.
        if (cost == null && !flatpack && slotsFor(player, picked) > 28 - toolSlots(deco)) {
            val before = spot.hotspot.decos.getOrNull(spot.hotspot.decos.indexOf(deco) - 1)
            task.messageBox("The materials for that don't fit in your backpack all at once. " + if (before == null) "" else "Build the ${before.name.lowercase()} first and upgrade it.")
            return
        }
        if (!flatpack && !PohBuild.canBuild(task, picked)) return
        val targets = targets(player, room, spot, spot.hotspot.decos.indexOf(deco))
        if (targets.isEmpty()) return
        val style = PlayerHouse.styleOf(player)
        player.lock = LockState.FULL
        player.animate(spot.hotspot.anim)
        player.playSound(if (picked.plant) Sfx.FARMING_WATERING else Sfx.POH_BUILD_WOOD)
        task.wait(2)
        // CON-XLOG-MATERIALEN (T4-test BOUWKAMER-GUI 01-12): pay in the tick the piece is placed (SmeltingAction: wait, then swap).
        // Paying before the wait lost the materials when the player logged out during the animation (the task is interrupted).
        val paid =
            if (pack != null) {
                player.inventory.remove(pack, 1).hasSucceeded()
            } else {
                PohBuild.hasMaterials(player, picked).also { if (it) PohBuild.takeMaterials(player, picked) }
            }
        if (!paid) {
            player.unlock()
            return
        }
        // [replaces]: the built piece an upgrade takes the place of. Only now: a refusal above (no hammer, no materials) leaves it standing.
        if (replaces != null) PohRooms.objectsAt(world, spot.pieceTile(world, replaces)).filter { it.id == replaces }.forEach { world.remove(it) }
        // Bigger pieces last: overlapping spots of one group share a tile slot (the oubliette's rocnar over its floor, turned).
        targets.sortedBy { (_, d) -> world.definitions.get(ObjectDef::class.java, d.objs.first()).let { it.width * it.length } }.forEach { (s, d) ->
            PohRooms.objectsAt(world, s.tile).filter { it.id == s.loc }.forEach { world.remove(it) }
            val habitat = s.hotspot.type == "HABITAT"
            val id = if (habitat) PohFurniture.habitatObj(s.hotspot, d, s.loc) else d.obj(style, PohHeraldry.crestIndex(player))
            if (id > 0) world.spawn(DynamicObject(id, s.type, s.houseRot, s.pieceTile(world, id)))
            PohRooms.setFurniture(player, s.key(room), if (habitat) "${d.key}#${s.hotspot.ids.indexOf(s.loc)}" else d.key)
        }
        if (!flatpack) player.addXp(Skills.CONSTRUCTION, picked.xp, checkBrawlingGloves = true)
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "poh_build:${picked.name.lowercase()}")
        // DIARIES-OSRS Ardougne hard 10 (replacement): any Yanille portal (teak, mahogany or marble).
        if (picked.name.contains("yanille", ignoreCase = true) && picked.name.contains("portal", ignoreCase = true))
            gg.rsmod.plugins.content.diaries.Diaries.event(player, "poh_build:yanille_portal")
        if (!flatpack) PohSuperiorGarden.plantXp(player, deco)
        // SPELER-20261231-23 (owner 'poh portal frame hoe teleport instellen'): an empty frame has no option of its own, as in OSRS.
        if (deco.objs.first() in PohFurnitureUse.PORTAL_FRAMES) {
            player.message("The portal doesn't lead anywhere yet: use Direct-portal on the teleport focus in the middle of the room.")
        }
        PohMenagerie.refreshPets(player)
        PohDummies.refresh(player)
        player.unlock()
    }

    /** The backpack slots the materials of [piece] take (planks may also be in the plank sack). */
    private fun slotsFor(
        player: Player,
        piece: PohBuild.Piece,
    ): Int =
        piece.materials.sumOf { (item, qty) ->
            if (item <= 0 || player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).stackable) 1 else qty
        }

    private fun toolSlots(deco: PohFurniture.Deco): Int = deco.tools.count { it in "HSCW" }.coerceAtMost(3)

    /** "Upgrade" on a workbench or clockmaker's bench: the next piece of its hotspot built in its place (its full materials). */
    internal suspend fun upgradePiece(
        task: QueueTask,
        obj: GameObject,
    ) {
        val player = task.player
        if (!PlayerHouse.ownsHouseAt(player) || !PohBuild.requireBuildMode(player)) return
        val (room, spot) = PohRooms.spotAt(player, obj, matchLoc = false) ?: return
        upgradeAt(task, room, spot)
    }

    /** Builds the next piece of [spot]'s hotspot in place of the built one (the OSRS upgrade row when there is one). */
    internal suspend fun upgradeAt(
        task: QueueTask,
        room: PohRooms.Built,
        spot: PohRooms.Spot,
        target: PohFurniture.Deco? = null,
    ) {
        val player = task.player
        if (!PlayerHouse.ownsHouseAt(player) || !PohBuild.requireBuildMode(player)) return
        val key = PohRooms.furniture(player)[spot.key(room)]?.let { PohRooms.decoKey(it) } ?: return
        val index = spot.hotspot.decos.indexOfFirst { it?.key == key }
        // [target]: an upgrade that is not simply the next piece (an Ancient or Lunar altar to the occult altar, PohGallery).
        val next = target?.takeIf { it.key != key } ?: spot.hotspot.decos.getOrNull(index + 1)
        if (index < 0 || next == null) {
            task.messageBox("This can't be upgraded any further.")
            return
        }
        val style = PlayerHouse.styleOf(player)
        val old = PohRooms.placedObj(PohRooms.furniture(player).getValue(spot.key(room)), style, PohHeraldry.crestIndex(player))
        val cost = PohMenagerie.UPGRADES[next.key] ?: PohDummies.UPGRADES[next.key] ?: PohNexusRoom.UPGRADES[next.key] ?: PohSuperiorGarden.UPGRADES[next.key] ?: PohGallery.upgradeCost(spot.hotspot.decos[index]!!, next) ?: spot.hotspot.decos[index]?.let { PohCostume.upgradeCost(it, next) }
        // SPELER-20270101-1 (owner 'geen interface als je de eerste hebt gebouwd'): an upgrade is picked in the Furniture Creation Menu too.
        PohBuildUi.choosePiece(task, listOf(cost ?: pieceOf(next))) ?: return
        // Read again after the menu: the piece may have changed meanwhile.
        if (!PlayerHouse.ownsHouseAt(player) || !PohBuild.requireBuildMode(player)) return
        if (PohRooms.furniture(player)[spot.key(room)]?.let { PohRooms.decoKey(it) } != key) return
        placePiece(task, room, spot, next, cost, replaces = old)
    }

    internal suspend fun removeFurniture(
        task: QueueTask,
        room: PohRooms.Built,
        spot: PohRooms.Spot,
    ) {
        val player = task.player
        if (!PohBuild.requireBuildMode(player)) return
        val world = player.world
        if (PohRooms.furniture(player)[spot.key(room)]?.let { PohRooms.decoKey(it) } in PohMenagerie.PET_HOUSES && PohMenagerie.stored(player) > 0) {
            task.messageBox("You'll have to take your pets out of the pet house before you can remove it.")
            return
        }
        val costumeKey = PohRooms.furniture(player)[spot.key(room)]?.let { PohRooms.decoKey(it) }
        if (costumeKey != null && PohCostume.holdsItems(player, costumeKey)) {
            // OSRS: a piece that stores items can't be removed while it holds them; it can be upgraded, the contents stay.
            val i = spot.hotspot.decos.indexOfFirst { it?.key == costumeKey }
            val next = spot.hotspot.decos.getOrNull(i + 1)
            if (next == null) {
                task.messageBox("You'll need to empty it before you can remove it.")
                return
            }
            if (PohCostume.upgradeCost(spot.hotspot.decos[i]!!, next) == null) return
            if (task.options("Upgrade to ${next.name.lowercase()} (contents stay)", "Cancel", title = "It isn't empty - you can't remove it.") != 1) return
            upgradeAt(task, room, spot)
            return
        }
        // A costume room piece has no Upgrade of its own in the cache, so an empty one offers it here (the marble and magic ones only fit in a
        // backpack step by step).
        val built0 = costumeKey?.let { key -> spot.hotspot.decos.indexOfFirst { it?.key == key } } ?: -1
        val bigger = spot.hotspot.decos.getOrNull(built0 + 1)?.takeIf { built0 >= 0 && PohCostume.upgradeCost(spot.hotspot.decos[built0]!!, it) != null }
        if (bigger != null) {
            when (task.options("Upgrade to ${bigger.name.lowercase()}", "Remove it", "Cancel")) {
                1 -> return upgradeAt(task, room, spot)
                2 -> {}
                else -> return
            }
        }
        if (!PohBuild.confirmRemove(task)) return
        // Read again after the dialogue: the piece may have changed meanwhile.
        val built = PohRooms.furniture(player)
        val deco = built[spot.key(room)]?.let { PohFurniture.DECOS[PohRooms.decoKey(it)] } ?: return
        val style = PlayerHouse.styleOf(player)
        // A clipped topiary is still the topiary hotspot's piece (PohSuperiorGarden.baseDeco).
        val targets = targets(player, room, spot, spot.hotspot.decos.indexOf(PohGallery.baseDeco(PohSuperiorGarden.baseDeco(deco)))).filter { (s, _) -> built[s.key(room)] != null }
        player.lock = LockState.FULL
        player.animate(PohBuild.REMOVE_ANIM)
        player.playSound(Sfx.POH_BUILD_WOOD) // SPELER-20261231-3 (owner 31-12): taking a piece down is heard, as putting it up is
        task.wait(2)
        targets.forEach { (s, _) ->
            val id = built[s.key(room)]?.let { PohRooms.placedObj(it, style, PohHeraldry.crestIndex(player)) }
            if (id != null) {
                PohRooms.objectsAt(world, s.pieceTile(world, id)).filter { it.id == id || PohRoomExtras.LIT_PIECES[it.id] == id }.forEach { world.remove(it) }
            }
            world.spawn(DynamicObject(s.loc, s.type, s.houseRot, s.tile))
            PohRooms.setFurniture(player, s.key(room), null)
        }
        returnedItems(spot.hotspot.key, deco).forEach { (item, amount) -> giveBack(player, item, amount) }
        if (deco.objs.any { it in PohGames.PRIZE_CHESTS }) PohGames.emptyPrize(player).takeIf { it > 0 }?.let { giveBack(player, Items.COINS_995, it) }
        if (deco.objs.any { it in PohDungeon.CHESTS }) PohDungeon.emptyChest(player).takeIf { it > 0 }?.let { giveBack(player, Items.COINS_995, it) }
        player.unlock()
        PohMenagerie.refreshPets(player)
        PohDummies.refresh(player)
    }

    /**
     * Hotspots whose pieces show something the player put in: OSRS Wiki gives it back when the piece is removed ("the armour pieces
     * used to build it are returned to the player", "when the mounted amulet object is destroyed, the amulet of glory is returned";
     * mounted trophies "are not lost when the display is removed"; the talisman, not its fangs). Deleting the whole room gives nothing back, as in OSRS.
     */
    private val RETURNING = setOf("ARMOUR_SPACE", "ARMOUR_SPACE1", "ARMOUR_SPACE2", "HEAD_TROPHY", "FISHING_TROPHY", "GUILD_TROPHY", "SWORD", "NEXUS_AMULET")

    /** What such a piece is made of besides that (planks, gold leaf, the talisman's lizardman fangs): used up. */
    private val FRAME = setOf(24919, Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK, Items.GOLD_LEAF_8784, PohBuild.ANY_NAILS)

    internal fun returnedItems(
        hotspot: String,
        deco: PohFurniture.Deco,
    ): List<Pair<Int, Int>> =
        when {
            isDeadmanRug(deco) -> listOf(Items.DMM2_ARMAGEDDON_RUG_OSRS_29619 to 1)
            hotspot in RETURNING -> deco.materials.filter { it.first !in FRAME }
            else -> emptyList()
        }

    /** OSRS Wiki "Deadman rug": the Armageddon rug comes back when it is removed, the cloth does not ([DeadmanPohAdapter] for the older houses). */
    private fun isDeadmanRug(deco: PohFurniture.Deco): Boolean = deco.key.startsWith("DEADMAN_RUG_")

    /** Into the inventory, or on the floor under the player when it is full. */
    internal fun giveBack(
        player: Player,
        item: Int,
        amount: Int,
    ) {
        val left = amount - player.inventory.add(item, amount).completed
        if (left > 0) player.world.spawn(gg.rsmod.game.model.entity.GroundItem(item, left, player.tile, player))
    }
}
