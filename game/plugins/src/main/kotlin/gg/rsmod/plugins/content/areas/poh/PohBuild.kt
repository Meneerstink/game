package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.construction.mahogany.MahoganyHomes

/**
 * Building mode (owner 2026-10-10 night run): the house stays fully furnished; building mode makes exactly two things buildable -
 * the dining room's table space (Construction training: the mahogany table) and the Superior Garden's theme space (the OSRS
 * Otherworldly theme) - and lets every room be rotated from a doorway's door hotspot.
 *
 * Mechanism ported from Darkan (`House.openBuildInterface` / `build` / `removeBuild`, rev 727) and 2009scape
 * (`ConstructionInterface` / `BuildingUtils` / `RemovalDialogue` / `BuildRoomDialogue`): a hotspot's Build lists what fits it with
 * level and materials, the level, materials and tools are checked, the materials are taken, the build animation (3683; plants
 * 2293) plays and the piece replaces the hotspot with its experience; Remove (building mode only, "Really remove it?") plays 3685,
 * gives nothing back and puts the hotspot back.
 *
 * The furniture menu is a chat menu: the rev-667 cache's furniture creation interfaces (394/396) have no clickable item slots
 * (decoded with InterfaceHookProbeTool: the item layer 11 has no children and no ops in this revision; Darkan's 1306 is not in the
 * 667 cache), so each line names the piece with its level and the materials are listed when it is chosen.
 */
object PohBuild {
    /** One buildable piece: its loc, OSRS Wiki level / experience / materials (item -> amount; [ANY_NAILS] = nails of any metal). */
    data class Piece(
        val obj: Int,
        val name: String,
        val level: Int,
        val xp: Double,
        val materials: List<Pair<Int, Int>>,
        val plant: Boolean = false,
        /** False for a piece the OSRS Wiki lists without tools (the desert, polar and volcanic habitats). */
        val needsTools: Boolean = true,
        /** The menu icon when the piece has no flatpack and no item of its own name (the Deadman rug shows its reward rug), or -1. */
        val icon: Int = -1,
    )

    /** Nails of any metal (OSRS / 2009scape `NailType`): bronze, iron, steel, black, mithril, adamantite, rune. */
    const val ANY_NAILS = -1
    private val NAILS = intArrayOf(4819, 4820, 1539, 4821, 4822, 4823, 4824)

    /** OSRS Wiki "Table space" (dining room); locs 13293-13299 (Darkan `HouseObjects` WOOD_DINING .. OPULENT_TABLE). */
    val DINING_TABLES =
        listOf(
            Piece(13293, "Wood dining table", 10, 115.0, listOf(Items.PLANK to 4, ANY_NAILS to 4)),
            Piece(13294, "Oak dining table", 22, 240.0, listOf(Items.OAK_PLANK to 4)),
            Piece(13295, "Carved oak table", 31, 360.0, listOf(Items.OAK_PLANK to 6)),
            Piece(13296, "Teak table", 38, 360.0, listOf(Items.TEAK_PLANK to 4)),
            Piece(13297, "Carved teak table", 45, 600.0, listOf(Items.TEAK_PLANK to 6, Items.BOLT_OF_CLOTH to 4)),
            Piece(13298, "Mahogany table", 52, 840.0, listOf(Items.MAHOGANY_PLANK to 6)),
            Piece(13299, "Opulent table", 72, 3100.0, listOf(Items.MAHOGANY_PLANK to 6, Items.BOLT_OF_CLOTH to 4, Items.GOLD_LEAF_8784 to 4, Items.MARBLE_BLOCK to 2)),
        )

    /**
     * OSRS Wiki "Otherworldly theme": level 75, 316 experience, 8 supercompost, a blue dye, 4 mushrooms and magic secateurs (all
     * consumed - the wiki's total cost includes the secateurs), built with a watering can holding at least one dose. The OSRS
     * menu also offers the Zen (65) and Volcanic (85) themes.
     *
     * SPELER-20261224-31 (owner 24-12: 'laat alle themes gratis zijn en importeer alle themes garden osrs'): the fixed garden's
     * theme space offers all three at their OSRS level, free - no materials, no watering can and so no experience either (a free
     * piece with its OSRS experience could be built and removed for endless experience).
     */
    val THEMES: List<Piece> =
        PlayerHouse.GardenTheme.values().map { Piece(it.theme, it.display, it.level, 0.0, emptyList(), needsTools = false) }

    val OTHERWORLDLY: Piece get() = THEMES.single { it.obj == PlayerHouse.OTHERWORLDLY_THEME }

    /** Darkan `House.build`: furniture 3683, plants 2293; `removeBuild` 3685. */
    const val BUILD_ANIM = 3683
    const val REMOVE_ANIM = 3685

    internal val WATERING_CANS = (Items.WATERING_CAN_1..Items.WATERING_CAN_8).toList()

    fun requireBuildMode(player: Player): Boolean {
        if (PlayerHouse.isBuildMode(player)) return true
        player.message("You can only do that in building mode.")
        return false
    }

    /** The table space's Build: the OSRS dining table list, five lines a page. */
    suspend fun buildTable(
        task: QueueTask,
        space: GameObject,
    ) {
        val player = task.player
        if (!requireBuildMode(player)) return
        val piece = PohBuildUi.choosePiece(task, DINING_TABLES) ?: return
        if (!canBuild(task, piece)) return
        build(player, piece) {
            player.attr[PlayerHouse.DINING_TABLE_ATTR] = piece.obj
            player.world.spawn(DynamicObject(piece.obj, space.type, space.rot, space.tile))
        }
    }

    /** The theme space's Build. */
    suspend fun buildTheme(task: QueueTask) {
        val player = task.player
        if (!requireBuildMode(player)) return
        val piece = PohBuildUi.choosePiece(task, THEMES) ?: return
        if (!canBuild(task, piece)) return
        val garden = PlayerHouse.gardenFrame(player) ?: return
        val theme = PlayerHouse.GardenTheme.values().single { it.theme == piece.obj }
        build(player, piece) {
            player.attr[PlayerHouse.GARDEN_THEME_ATTR] = true
            player.attr[PlayerHouse.GARDEN_THEME_KIND_ATTR] = theme.name
            PlayerHouse.spawnTheme(player, garden)
        }
    }

    /** Remove on a built table: building mode only, confirmed, nothing comes back (OSRS / 2009scape `RemovalDialogue`). */
    suspend fun removeTable(
        task: QueueTask,
        table: GameObject,
    ) {
        val player = task.player
        if (!requireBuildMode(player) || !confirmRemove(task)) return
        remove(player) {
            player.attr.remove(PlayerHouse.DINING_TABLE_ATTR)
            player.world.spawn(DynamicObject(PlayerHouse.TABLE_SPACE, table.type, table.rot, table.tile))
        }
    }

    suspend fun removeTheme(task: QueueTask) {
        val player = task.player
        if (!requireBuildMode(player) || !confirmRemove(task)) return
        val garden = PlayerHouse.gardenFrame(player) ?: return
        remove(player) {
            // A23: the theme is there by default, so a removal is remembered as false.
            player.attr[PlayerHouse.GARDEN_THEME_ATTR] = false
            PlayerHouse.spawnTheme(player, garden)
        }
    }

    internal suspend fun confirmRemove(task: QueueTask): Boolean = task.options("Yes", "No", title = "Really remove it?") == 1

    internal suspend fun choose(
        task: QueueTask,
        pieces: List<Piece>,
        title: String,
        label: (Piece) -> String = { "${it.name} (level ${it.level})" },
    ): Piece? {
        var start = 0
        while (true) {
            val rest = pieces.drop(start)
            val page = if (rest.size <= 5) rest else rest.take(4)
            val labels = page.map(label) + if (rest.size > 5) listOf("More...") else emptyList()
            val picked = task.options(*labels.toTypedArray(), title = title)
            if (rest.size > 5 && picked == 5) {
                start += 4
                if (start >= pieces.size) start = 0
                continue
            }
            return page.getOrNull(picked - 1)
        }
    }

    internal fun countOf(
        player: Player,
        item: Int,
    ): Int =
        if (item == ANY_NAILS) {
            NAILS.sumOf { player.inventory.getItemCount(it) }
        } else if (item in MahoganyHomes.PLANKS) {
            // Nachtrun 27-11 (C7): planks are used straight from the plank sack (OSRS Wiki "Plank sack").
            MahoganyHomes.planks(player, item)
        } else {
            player.inventory.getItemCount(item)
        }

    private fun nameOf(
        player: Player,
        item: Int,
    ): String = if (item == ANY_NAILS) "Nails" else player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).name

    /**
     * CON-WERKING-OSRS-1812 punt 02/03 (TSPS-241 House.Construction.js getBuildMaterials, rsprox captures rev 226-236): level, then
     * tools, then materials. Level and tools are game messages; missing materials a message box listing every material with the
     * missing ones in red ("You don't have the right materials:<br>2 x Plank, <col=ef1020>2 x Nails</col>").
     */
    internal suspend fun canBuild(
        task: QueueTask,
        piece: Piece,
    ): Boolean {
        val player = task.player
        // OSRS Wiki "Crystal saw": in the inventory, +3 for furniture that needs a hammer and saw (nachtrun 27-11, C7).
        val boost = if (piece.needsTools && !piece.plant) MahoganyHomes.crystalSawBoost(player) else 0
        if (player.skills.getCurrentLevel(Skills.CONSTRUCTION) + boost < piece.level) {
            player.message(levelMessage(piece.level))
            return false
        }
        secondSkillRefusal(player, piece.obj)?.let {
            player.message(it)
            return false
        }
        if (piece.plant) {
            if (WATERING_CANS.none { player.inventory.contains(it) }) {
                task.messageBox("You need a watering can with some water in it to plant this.")
                return false
            }
        } else if (piece.needsTools && (!player.inventory.contains(Items.HAMMER) || !MahoganyHomes.hasSaw(player))) {
            player.message(TOOLS_MESSAGE)
            return false
        }
        if (piece.materials.any { (item, qty) -> countOf(player, item) < qty }) {
            task.messageBox(materialsMessage(piece.materials.map { (item, qty) -> Triple(qty, nameOf(player, item), countOf(player, item) < qty) }))
            return false
        }
        return true
    }

    /** TSPS House.Construction.js:1438 (rsprox captures). */
    fun levelMessage(level: Int): String = "You need Construction level $level to build that."

    /**
     * CON-TWEEDE-SKILL-1812: the second skill a piece needs, from the OSRS cache (dbtable furniture, column level_requirement;
     * import-source/donors/github-2811/Joshua-F_osrs-dumps/config/dump.dbrow, rows poh_barrel_1-6, poh_trophy_armour_*,
     * poh_trophy_runecrafting_*). Keyed by our PohFurnitureData key. The spirit tree pieces' Farming 83 is in PohSuperiorGarden.
     */
    val SECOND_SKILL: Map<String, Pair<Int, Int>> =
        mapOf(
            "BASIC_BEER_BARREL" to (Skills.COOKING to 5),
            "CIDER_BARREL" to (Skills.COOKING to 14),
            "ASGARNIAN_ALE_BARREL" to (Skills.COOKING to 24),
            "GREENMANS_ALE_BARREL" to (Skills.COOKING to 29),
            "DRAGON_BITTER_BARREL" to (Skills.COOKING to 39),
            "CHEFS_DELIGHT_BARREL" to (Skills.COOKING to 44),
            "MITHRIL_ARMOUR" to (Skills.SMITHING to 68),
            "ADAMANT_ARMOUR" to (Skills.SMITHING to 88),
            "RUNE_ARMOUR" to (Skills.SMITHING to 99),
            "RUNE_CASE1" to (Skills.RUNECRAFTING to 14),
            "RUNE_CASE2" to (Skills.RUNECRAFTING to 44),
            "RUNE_CASE3" to (Skills.RUNECRAFTING to 90),
        )

    /** [SECOND_SKILL] by the piece's loc ([Piece.obj] = the deco's first loc). */
    private val SECOND_SKILL_BY_OBJ: Map<Int, Pair<Int, Int>> by lazy {
        SECOND_SKILL.mapNotNull { (key, req) -> PohFurniture.DECOS[key]?.let { it.objs.first() to req } }.toMap()
    }

    fun secondSkillOf(obj: Int): Pair<Int, Int>? = SECOND_SKILL_BY_OBJ[obj]

    /**
     * TSPS-241 House.Construction.js:1436-1443: boostable (the current level counts), "You need <skill> level N to build that."
     * with the game's name Runecraft. Null when the piece has no second skill or the player has it.
     */
    fun secondSkillRefusal(
        player: Player,
        obj: Int,
    ): String? {
        val (skill, level) = secondSkillOf(obj) ?: return null
        if (player.skills.getCurrentLevel(skill) >= level) return null
        val name =
            when (skill) {
                Skills.COOKING -> "Cooking"
                Skills.SMITHING -> "Smithing"
                Skills.RUNECRAFTING -> "Runecraft"
                else -> "Farming"
            }
        return "You need $name level $level to build that."
    }

    /** TSPS House.Construction.js:1450 (rsprox captures). */
    const val TOOLS_MESSAGE = "You need a saw and a hammer in order to make furniture."

    /** TSPS House.Construction.js:1476-1481: (amount, name, missing) per material, the missing ones in red. */
    fun materialsMessage(materials: List<Triple<Int, String, Boolean>>): String =
        "You don't have the right materials:<br>" +
            materials.joinToString(", ") { (qty, name, missing) -> "$qty x $name".let { if (missing) "<col=ef1020>$it</col>" else it } }

    /** Every material of [piece] still carried (and a watering can for a plant) - checked again right before [takeMaterials]. */
    internal fun hasMaterials(
        player: Player,
        piece: Piece,
    ): Boolean =
        piece.materials.all { (item, qty) -> countOf(player, item) >= qty } &&
            (!piece.plant || WATERING_CANS.any { player.inventory.contains(it) })

    internal fun takeMaterials(
        player: Player,
        piece: Piece,
    ) {
        piece.materials.forEach { (item, qty) ->
            if (item == ANY_NAILS) {
                var left = qty
                for (nail in NAILS) {
                    if (left == 0) break
                    val take = minOf(left, player.inventory.getItemCount(nail))
                    if (take > 0) {
                        player.inventory.remove(nail, take)
                        left -= take
                    }
                }
            } else if (item in MahoganyHomes.PLANKS) {
                MahoganyHomes.takePlanks(player, item, qty)
            } else {
                player.inventory.remove(item, qty)
            }
        }
        if (piece.plant) {
            // One dose of the watering can (OSRS: planting in the house waters the plant).
            val can = WATERING_CANS.last { player.inventory.contains(it) }
            val slot = player.inventory.getItemIndex(can, skipAttrItems = false)
            if (slot >= 0) player.inventory[slot] = gg.rsmod.game.model.item.Item(if (can == Items.WATERING_CAN_1) Items.WATERING_CAN else can - 1)
        }
    }

    private fun build(
        player: Player,
        piece: Piece,
        place: () -> Unit,
    ) {
        player.lock = gg.rsmod.game.model.LockState.FULL
        player.animate(if (piece.plant) Anims.WATER_PATCH else BUILD_ANIM)
        player.playSound(if (piece.plant) Sfx.FARMING_WATERING else Sfx.POH_BUILD_WOOD)
        player.queue {
            wait(2)
            // CON-XLOG-MATERIALEN (01-12): take the materials in the tick the piece appears (SmeltingAction: wait, then swap) -
            // a logout during the animation interrupts this task and used to keep the materials without the piece.
            if (!hasMaterials(player, piece)) {
                player.unlock()
                return@queue
            }
            takeMaterials(player, piece)
            place()
            player.addXp(Skills.CONSTRUCTION, piece.xp, checkBrawlingGloves = true)
            if (piece.plant) player.addXp(Skills.FARMING, piece.xp, checkBrawlingGloves = true)
            player.unlock()
        }
    }

    private fun remove(
        player: Player,
        restore: () -> Unit,
    ) {
        player.lock = gg.rsmod.game.model.LockState.FULL
        player.animate(REMOVE_ANIM)
        player.queue {
            wait(2)
            restore()
            player.unlock()
        }
    }

    /**
     * Door hotspot Build in building mode: rotate or remove the room on the other side of the doorway (from where the player stands) -
     * 2009scape `BuildRoomDialogue` "Rotate clockwise / Rotate anticlockwise", over the rotations that keep a doorway on this side
     * ([PlayerHouse.allowedRotations]); every turn reloads the house around the player, as building mode does. The garden has the exit
     * portal and can't be removed.
     */
    suspend fun rotateRoom(
        task: QueueTask,
        hotspot: GameObject,
    ) {
        val player = task.player
        if (!requireBuildMode(player)) return
        val across =
            when (hotspot.rot) {
                0 -> hotspot.tile.transform(-1, 0)
                1 -> hotspot.tile.transform(0, 1)
                2 -> hotspot.tile.transform(1, 0)
                else -> hotspot.tile.transform(0, -1)
            }
        val mine = PlayerHouse.roomAt(player.tile)
        val sides = listOfNotNull(PlayerHouse.roomAt(hotspot.tile), PlayerHouse.roomAt(across)).distinct()
        val room = sides.firstOrNull { it != mine } ?: sides.firstOrNull() ?: return
        val side = if (PlayerHouse.roomAt(hotspot.tile) == room) hotspot.rot else (hotspot.rot + 2) and 3
        while (true) {
            val garden = room == PlayerHouse.Room.GARDEN
            val lines = listOfNotNull("Rotate clockwise", "Rotate anticlockwise", if (garden) null else "Remove the room", "Done")
            val choice = task.options(*lines.toTypedArray(), title = room.displayName.replaceFirstChar { it.uppercase() })
            if (choice == 3 && !garden) {
                removeRoom(task, room)
                return
            }
            if (choice != 1 && choice != 2) return
            val style = PlayerHouse.styleOf(player)
            val allowed = PlayerHouse.allowedRotations(player.world, style, room, side)
            val current = PlayerHouse.roomRotation(player, room)
            val step = if (choice == 1) 1 else 3
            var next = (current + step) and 3
            while (next != current && next !in allowed) next = (next + step) and 3
            if (next == current) {
                task.messageBox("The ${room.displayName} can only face this way: its doorway must line up.")
                return
            }
            PlayerHouse.setRoomRotation(player, room, next)
            player.playSound(Sfx.POH_BUILD_WOOD)
            if (!PlayerHouse.rebuild(player)) return
        }
    }

    /** Why a room the house came with can't go now, or null when it can. */
    fun removeRefusal(
        player: Player,
        room: PlayerHouse.Room,
    ): String? {
        val (x, z) = PlayerHouse.fixedCells(player)[room] ?: return "That room isn't there any more."
        return when {
            room == PlayerHouse.Room.GARDEN -> "Your house must have at least one exit portal."
            PohRooms.holdsUp(player, x, z) -> "You can't remove the ${room.displayName}: it holds up the room above it."
            else -> null
        }
    }

    /** "Remove the chapel?" for a room the house came with; it can be put back for free ([PohConstruct.askOwnRoom]). */
    suspend fun removeRoom(
        task: QueueTask,
        room: PlayerHouse.Room,
    ) {
        val player = task.player
        removeRefusal(player, room)?.let {
            task.messageBox(it)
            return
        }
        if (task.options("Yes", "No", title = "Remove the ${room.displayName}?") != 1) return
        if (!requireBuildMode(player) || removeRefusal(player, room) != null) return
        PlayerHouse.removeFixed(player, room)
        player.message(PohConstruct.ROOM_DELETED)
        player.message(PUT_BACK)
        PlayerHouse.rebuild(player)
    }

    const val PUT_BACK = "You can put it back for free: build on a doorway, or use Add room in the House Viewer."

    /** CON-WERKING-OSRS-1812 punt 10: TSPS House.Construction.js:313, 1109, 1142 (rsprox captures). */
    const val BUILD_MODE_ON = "Building mode is now on."
    const val BUILD_MODE_OFF = "Building mode is now off."
    const val BUILD_MODE_SITTING = "You cannot enter or leave building mode while sitting down."
    const val BUILD_MODE_NO_HOUSE = "Building mode really only helps if you're in a house."
    const val BUILD_MODE_NOT_OWN = "You must be inside your own house to do that."

    /**
     * The House Options building mode buttons (TSPS handleHouseOptions / toggleBuildingMode): outside a house only the message and
     * the setting stays; sitting refuses; a change says "Building mode is now on/off." The panel's varbit is put back on a refusal.
     */
    fun toggleFromOptions(
        player: Player,
        on: Boolean,
    ) {
        val current = PlayerHouse.isBuildMode(player)
        val refusal =
            when {
                !PlayerHouse.isSafeTile(player.tile) -> BUILD_MODE_NO_HOUSE
                !PlayerHouse.ownsHouseAt(player) -> BUILD_MODE_NOT_OWN
                current == on -> ""
                PohFurnitureUse.isSitting(player) -> BUILD_MODE_SITTING
                else -> null
            }
        if (refusal != null) {
            if (refusal.isNotEmpty()) player.message(refusal)
            player.setVarbit(PlayerHouse.BUILD_MODE_VARBIT, if (current) 1 else 0)
            return
        }
        if (setBuildMode(player, on)) player.message(if (on) BUILD_MODE_ON else BUILD_MODE_OFF)
    }

    /**
     * Building mode on or off (House Options, the house portal): saved, shown on the House Options panel, and the house reloads.
     * A following pet stays out (owner 25-12: pets may come everywhere).
     */
    fun setBuildMode(
        player: Player,
        on: Boolean,
    ): Boolean {
        val changed = PlayerHouse.isBuildMode(player) != on
        player.attr[PlayerHouse.BUILD_MODE_ATTR] = on
        player.setVarbit(PlayerHouse.BUILD_MODE_VARBIT, if (on) 1 else 0)
        if (changed && PlayerHouse.ownsHouseAt(player)) {
            PlayerHouse.rebuild(player)
        }
        return true
    }

}
