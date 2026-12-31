package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*

/**
 * CONSTRUCTION-99 part 4: the workshop and every other built piece that has an option of its own.
 *
 * Workbench (2009scape `WorkbenchListeners`): "Work-at" makes flatpacks - the piece's materials go, its Construction experience is
 * given there and the flatpack item comes out; a bench makes pieces up to level 20 (wooden), 40 (oak), 60 (steel framed), 80 (with
 * vice) and 99 (with lathe). The categories are 2009scape's, without the costume room's storage (the owner took that storage out
 * on 2026-10-10). A flatpack is built on its hotspot with only a hammer ([PohConstruct.placePiece]). "Upgrade" builds the next
 * bench in its place. The clockmaker's bench makes clockwork (OSRS Wiki "Clockwork": a steel bar, Crafting 8, 15 experience).
 *
 * The rest are the pieces OSRS gives a look-only option (clocks, telescopes, charts, mounted heads, instruments) or that need other
 * players (games room, combat ring, the throne room lever): they answer with a line instead of "Nothing interesting happens".
 */
object PohWorkshop {
    private val WORKBENCHES = listOf(13704, 13705, 13706, 13707, 13708)
    private val CRAFTING_TABLES = setOf(13709, 13710, 13711, 13712)
    private const val CRAFT_ANIM = 4109
    private const val CLOCKWORK_ANIM = 3243

    /** 2009scape `WorkbenchListeners.decoCategories`, without the costume room's storage. */
    internal val CATEGORIES =
        listOf(
            "Chairs" to "CHAIRS_1",
            "Bookcases" to "BOOKCASE",
            "Barrels" to "BARRELS",
            "Kitchen tables" to "KITCHEN_TABLE",
            "Dining tables" to "DINING_TABLE",
            "Dining benches" to "DINING_BENCH_1",
            "Beds" to "BED",
            "Dressers" to "DRESSER",
            "Drawers and wardrobes" to "DRAWERS",
            "Clocks" to "CLOCK",
        )

    /**
     * The flatpack item of every piece a workbench makes (night run 26-12): the cache has a tradeable flatpack per piece, two ids apart in the
     * order of its hotspot, first the ones below. The bench gave [PohFurniture.Deco.flatpack] instead, the untradeable icon of the building
     * screen, and a flatpack bought on the Grand Exchange could not be built. OSRS Wiki "Flatpack": "tradeable items".
     */
    internal val PACKS: Map<PohFurniture.Deco, Int> =
        mapOf(
            "CHAIRS_1" to 8496, "BOOKCASE" to 8510, "BARRELS" to 8516, "KITCHEN_TABLE" to 8528, "DINING_TABLE" to 8548, "DINING_BENCH_1" to 8562,
            "BED" to 8576, "CLOCK" to 8590, "DRESSER" to 8596, "DRAWERS" to 8610,
        ).flatMap { (key, first) ->
            val decos = PohFurniture.HOTSPOTS.first { it.key == key }.decos
            decos.mapIndexedNotNull { index, deco -> deco?.takeIf { it.flatpack > 0 }?.let { it to first + 2 * index } }
        }.toMap()

    /** The flatpack of [deco] that [player] carries: the real item, or the icon an older bench gave; null = none. */
    fun carriedPack(player: Player, deco: PohFurniture.Deco): Int? =
        listOfNotNull(PACKS[deco], deco.flatpack.takeIf { it > 0 }).firstOrNull { player.inventory.contains(it) }

    private val RINGS = (13126..13145).toSet()
    private val CHESTS = setOf(13283, 13284, 13285, 13286, 13287, 13288, 13289, 13290, 13291, 13292, 13385, 13387, 13389)
    private val GAMES = setOf(13379, 13390, 13392, 13393, 13394, 13395, 13396, 13397, 13398, 13400, 13402, 13404)
    private val HEADS = (13481..13487).toSet()
    private val LOOK = (13155..13171).toSet() + (13200..13207).toSet() + (13214..13216).toSet() + (13656..13664).toSet() +
        setOf(13313, 13316, 13319, 13322, 13325, 13480, 13672, 13673, 13674, 13716, 13717, 13718, 13639)

    fun handles(id: Int): Boolean = id in WORKBENCHES || id in CRAFTING_TABLES || id in RINGS || id in CHESTS || id in GAMES || id in HEADS || id in LOOK || PohGames.handles(id)

    fun handle(
        player: Player,
        obj: GameObject,
        option: String,
    ): Boolean {
        val id = obj.id
        when {
            option == "upgrade" -> player.queue { PohConstruct.upgradePiece(this, obj) }
            option == "work-at" && id in WORKBENCHES -> player.queue { workAt(this, (WORKBENCHES.indexOf(id) + 1) * 20) }
            option == "craft" && id in CRAFTING_TABLES -> player.queue { clockwork(this) }
            option == "direct-portal" && id == 13639 -> return PohFurnitureUse.handle(player, obj, option)
            PohRoomExtras.handles(id) && PohRoomExtras.handle(player, obj, option) -> {}
            option == "climb-over" || option == "walk-through" -> across(player, obj)
            option == "stand-on" || option == "get-down" -> player.message("There is nobody here to duel with on the balance beam.")
            PohGames.handles(id) -> return PohGames.handle(player, obj)
            id in PohDungeon.CHESTS -> PohDungeon.openChest(player, obj)
            id in CHESTS -> player.message("The chest is empty.")
            id in GAMES -> player.message("There is nobody here to play with.")
            id in HEADS -> if (option != "talk-to" || !PohTrophies.talkToHead(player, id)) player.message("The mounted head stares back at you silently.")
            option == "read" -> player.message("It's ${java.time.LocalTime.now(java.time.ZoneOffset.UTC).let { "%d:%02d".format(it.hour, it.minute) }} (game time).")
            option == "observe" && id in TELESCOPE_SPREAD -> telescope(player, TELESCOPE_SPREAD.getValue(id))
            option == "pull" || option == "challenge-mode" -> PohDungeon.lever(player, option, obj)
            option == "drink" -> player.message("The fountain is only for show.")
            option == "build-in" -> player.queue { PohDungeon.buildInCage(this, obj) }
            (option == "make-helmet" || option == "use") && id in PohHeraldry.STANDS -> player.queue { PohHeraldry.paint(this, id) }
            else -> return false
        }
        return true
    }

    /**
     * Nachtrun 27-11 (C1): the telescope, as before 2026-10-11 (2009scape TelescopePlugin): the sky view 782, the look-through
     * animation 3649, then when the next shooting star lands as a guess whose spread shrinks with the telescope (oak 24, teak 9,
     * mahogany 2 minutes either way) - this server's own star timer (ShootingStarHandler, 100 ticks a minute).
     */
    private val TELESCOPE_SPREAD = mapOf(13656 to 24, 13657 to 9, 13658 to 2)

    private fun telescope(
        player: Player,
        spread: Int,
    ) {
        // WEAK: a STANDARD task pauses while a main-screen interface is open (ROOT_CAUSES #92), and 782 is one.
        player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) {
            player.animate(3649)
            player.openInterface(782, gg.rsmod.plugins.api.InterfaceDestination.MAIN_SCREEN)
            wait(2)
            val world = player.world
            val timer = gg.rsmod.plugins.content.activity.shooting_star.ShootingStarEventTimer
            val minutes = (if (world.timers.has(timer)) world.timers[timer] else 0) / 100
            val guess = (minutes + world.random(-spread..spread)).coerceAtLeast(1)
            messageBox("You see a shooting star! The star looks like it will land", if (guess == 1) "in about a minute!" else "in about $guess minutes!")
        }
    }

    /** Workbench "Work-at": a category, then a piece up to the bench's level; materials -> flatpack, with the experience. */
    private suspend fun workAt(
        task: QueueTask,
        benchLevel: Int,
    ) {
        val player = task.player
        // WERKBANK-GUI (owner 28-11, design v3): the OSRS "Furniture Creation Menu" - a category, then a click on a piece = its flatpack.
        val categories =
            CATEGORIES.map { (name, key) ->
                val hotspot = PohFurniture.HOTSPOTS.firstOrNull { it.key == key }
                PohCraftUi.Category(name, hotspot?.decos?.filterNotNull()?.filter { it.flatpack > 0 }.orEmpty())
            }
        val deco = PohCraftUi.workbench(task, benchLevel, categories) ?: return
        if (deco.level > benchLevel) {
            task.messageBox("Your workbench is not high enough level to make that.")
            return
        }
        val choice = PohBuild.Piece(deco.objs.first(), deco.name, deco.level, deco.xp, deco.materials)
        if (!PohBuild.canBuild(task, choice)) return
        if (player.inventory.freeSlotCount == 0 && choice.materials.none { (item, qty) -> PohBuild.countOf(player, item) == qty }) {
            task.messageBox("You don't have enough inventory space.")
            return
        }
        player.animate(CRAFT_ANIM)
        player.playSound(Sfx.POH_BUILD_WOOD)
        task.wait(3)
        // CON-XLOG-MATERIALEN (01-12): pay in the tick the flatpack is made (SmeltingAction) - walking away or logging out during
        // the animation interrupts this task and used to keep the materials without a flatpack.
        if (!PohBuild.hasMaterials(player, choice)) return
        PohBuild.takeMaterials(player, choice)
        player.inventory.add(PACKS[deco] ?: deco.flatpack, 1)
        player.addXp(Skills.CONSTRUCTION, deco.xp, checkBrawlingGloves = true)
        player.message("You make a flatpack of the ${deco.name.lowercase()}.")
    }

    /** Clockmaker's bench "Craft": clockwork from a steel bar (OSRS Wiki: Crafting 8, 15 experience). */
    private suspend fun clockwork(task: QueueTask) {
        val player = task.player
        if (player.skills.getCurrentLevel(Skills.CRAFTING) < 8) {
            task.messageBox("You need a Crafting level of 8 to make clockwork.")
            return
        }
        if (!player.inventory.contains(Items.STEEL_BAR)) {
            task.messageBox("You need a steel bar to make clockwork.")
            return
        }
        player.animate(CLOCKWORK_ANIM)
        task.wait(3)
        // CON-XLOG-MATERIALEN (01-12): the bar goes in the tick the clockwork is made.
        if (!player.inventory.remove(Items.STEEL_BAR, 1).hasSucceeded()) return
        player.inventory.add(Items.CLOCKWORK, 1)
        player.addXp(Skills.CRAFTING, 15.0, checkBrawlingGloves = true)
        player.message("You make some clockwork.")
    }

    /** Over a combat ring's rope or through a magic barrier: to the tile on the far side of [obj] from the player. */
    /** The ropes (and the ranging pedestals' barrier) of each ring, and the mats inside it. */
    private class Ring(val ropes: Set<Int>, val mats: Set<Int>, val rule: String = "")

    private val COMBAT_RINGS =
        listOf(
            Ring((13129..13132).toSet(), setOf(13126, 13127, 13128), "boxing"),
            Ring(setOf(13133), setOf(13134, 13135, 13136), "fencing"),
            Ring(setOf(13137), setOf(13138, 13139, 13140)),
            Ring(setOf(13145), setOf(13147)),
        )
    private const val RED_GLOVES = 7671
    private const val BLUE_GLOVES = 7673
    private val STEPS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)

    /**
     * Over the ropes of a combat room ring, or through the pedestals' barrier (TSPS-241 `CombatRings.Construction.js`): from a mat to the
     * rope's own tile, from outside onto the mat behind the rope. It looked for the far side of the rope before, and as a rope is a wall on
     * its own tile that was two tiles away or "blocked".
     */
    private fun across(
        player: Player,
        obj: GameObject,
    ) {
        val world = player.world
        val ring = COMBAT_RINGS.firstOrNull { obj.id in it.ropes } ?: return

        fun mat(tile: gg.rsmod.game.model.Tile) = PohRooms.objectsAt(world, tile).any { it.id in ring.mats }
        val inside = mat(player.tile)
        val ringSide =
            if (inside && !mat(obj.tile)) {
                obj.tile
            } else {
                STEPS.map { (dx, dz) -> obj.tile.transform(dx, dz) }.firstOrNull { mat(it) != inside && it.isWithinRadius(obj.tile, 1) && (!inside || !world.collision.isClipped(it)) }
            }
        // A piece of the pedestals' barrier with no mat beside it: straight through, as a door on its own tile's edge.
        val (dx, dz) = listOf(-1 to 0, 0 to 1, 1 to 0, 0 to -1)[obj.rot and 3]
        val to = ringSide ?: if (player.tile == obj.tile) obj.tile.transform(dx, dz) else obj.tile
        if (!inside) {
            val worn = gg.rsmod.plugins.api.EquipmentType.values().filter { player.getEquipment(it) != null }
            if (ring.rule == "boxing" && worn.any { player.getEquipment(it)!!.id !in setOf(RED_GLOVES, BLUE_GLOVES) }) {
                player.message("You can't wear weapons or armour in the boxing ring (except boxing gloves).")
                return
            }
            if (ring.rule == "fencing" && worn.any { it != gg.rsmod.plugins.api.EquipmentType.WEAPON && it != gg.rsmod.plugins.api.EquipmentType.AMMO }) {
                player.message("You can't wear any armour in the fencing ring.")
                return
            }
        }
        if (obj.id != 13145) {
            player.animate(
                when (player.getEquipment(gg.rsmod.plugins.api.EquipmentType.GLOVES)?.id) {
                    RED_GLOVES -> 3689
                    BLUE_GLOVES -> 3690
                    else -> 3688
                },
            )
        }
        player.moveTo(to)
    }
}
