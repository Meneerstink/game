package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.plugins.content.skills.cooking.CookingAction
import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.skills.mining.Mining
import gg.rsmod.plugins.content.skills.smithing.Smelting
import gg.rsmod.plugins.content.skills.woodcutting.TreeType
import gg.rsmod.plugins.content.skills.woodcutting.Woodcutting

/*
 * Every loc an OSRS map import brought in that is an ordinary skilling object ([ImportedMapObjects], recognised by its cache name):
 * trees, ore rocks, crops, sinks, ranges, anvils, looms and plain furniture. The normal skill runs with the matching type, so levels,
 * xp, products and respawn are the existing ones. Trees and rocks get their empty form through ObjectDef.depleted, which
 * Woodcutting.kt / Mining.kt read (the same route as skills/mining/osrs_imported_rocks.plugin.kts); the empty rocks are the imported
 * OSRS ROCKS1 / ROCKS2, which that script already answers with "no ore available".
 *
 * Late: it only fills what no other script claimed.
 */
val RAW_FOOD: Set<Int> = CookingData.values.map { it.raw }.toSet()

fun depletesInto(def: ObjectDef, empty: Int) {
    if (world.definitions.getNullable(ObjectDef::class.java, empty) != null) def.depleted = empty
}

/** "Cook" on a range: with one kind of raw food the same box as using it on the range, with more the choice between them. */
fun cook(player: Player, range: Int) {
    val raw = player.inventory.filterNotNull().map { it.id }.filter { it in RAW_FOOD }.distinct()
    when (raw.size) {
        0 -> player.message("You have nothing to cook.")
        1 -> world.plugins.executeItemOnObject(player, range, raw[0])
        else ->
            player.queue {
                produceItemBox(
                    *raw.take(10).toIntArray(),
                    option = SkillDialogueOption.COOK,
                    title = "Choose what to cook,<br>then click on the item to begin.",
                    logic = { chosen, amount ->
                        CookingData.cookingDefinitions[chosen]?.let { food -> player.queue { CookingAction.cook(this, food, amount, false) } }
                    },
                )
            }
    }
}

fun search(player: Player, message: String) {
    player.lockingQueue(lockState = LockState.FULL) {
        player.animate(Anims.REACH_FORWARD)
        wait(2)
        player.filterableMessage(message)
    }
}

/** A shelf of the Arceuus Library with a book on it: a copy, the shelf keeps its own (ArceuusLibrary). */
fun takeBook(player: Player, book: Int) {
    if (!player.inventory.hasFreeSpace()) {
        player.message("You don't have enough inventory space.")
        return
    }
    player.queue {
        player.lock = LockState.FULL
        player.animate(Anims.REACH_FORWARD)
        wait(2)
        player.unlock()
        val item = KourendItems.libraryBook(book)
        if (player.inventory.add(item, 1).hasSucceeded()) {
            itemMessageBox("You find:<br><col=00007f>${ArceuusLibrary.books.getValue(book).description}</col><br>You take a copy.", item)
        }
    }
}

fun bindImported(id: Int, def: ObjectDef) {
    val name = def.name.lowercase()
    ImportedMapObjects.ITEM_TWINS[name]?.let { world.plugins.shareItemOnObject(id, it) }
    val bound = world.plugins.boundObjectOptions(id)
    def.options.forEachIndexed { index, text ->
        val slot = index + 1
        val option = text?.lowercase() ?: return@forEachIndexed
        if (slot in bound) return@forEachIndexed
        when (option) {
            "chop down" -> {
                val (type, stump) = ImportedMapObjects.TREES[name] ?: return@forEachIndexed
                depletesInto(def, stump)
                on_obj_option(obj = id, option = slot) {
                    val obj = player.getInteractingGameObj()
                    player.queue { Woodcutting.chopDownTree(this, obj, type) }
                }
            }
            "mine" -> {
                val type = ImportedMapObjects.ROCKS[name] ?: return@forEachIndexed
                depletesInto(def, ImportedMapObjects.emptyRock(id))
                on_obj_option(obj = id, option = slot) {
                    val obj = player.getInteractingGameObj()
                    player.queue { Mining.mineRock(this, obj, type) }
                }
            }
            "cook" -> if (name in ImportedMapObjects.ITEM_TWINS) on_obj_option(obj = id, option = slot) { cook(player, id) }
            "search" -> {
                val message = ImportedMapObjects.searchMessage(name) ?: return@forEachIndexed
                on_obj_option(obj = id, option = slot) {
                    val shelf = player.getInteractingGameObj().tile
                    val book = if (name == "bookshelf" && ArceuusLibrary.inside(shelf)) ArceuusLibrary.bookAt(shelf) else null
                    if (book == null) search(player, message) else takeBook(player, book)
                }
            }
            "open" ->
                when (name) {
                    // The import has no open form of these; OSRS finds nothing in them either.
                    "drawers", "closed chest" -> on_obj_option(obj = id, option = slot) { search(player, ImportedMapObjects.searchMessage(name)!!) }
                    "locked door" -> on_obj_option(obj = id, option = slot) { player.message("The door is locked.") }
                }
            else -> {
                val twin = ImportedMapObjects.TWINS.firstOrNull { it.option == option && name in it.names } ?: return@forEachIndexed
                val twinSlot =
                    world.definitions.getNullable(ObjectDef::class.java, twin.twin)?.options?.indexOfFirst { it.equals(option, ignoreCase = true) } ?: -1
                if (twinSlot < 0) return@forEachIndexed
                val distance = world.plugins.getObjInteractionDistance(twin.twin)?: -1
                on_obj_option(obj = id, option = slot, lineOfSightDistance = distance) { world.plugins.executeObject(player, twin.twin, twinSlot + 1) }
                world.plugins.shareItemOnObject(id, twin.twin)
            }
        }
    }
}

ImportedMapObjects.REDWOODS.forEach { (redwood, cut) ->
    val def = world.definitions.getNullable(ObjectDef::class.java, redwood) ?: return@forEach
    depletesInto(def, cut)
    on_obj_option(obj = redwood, option = "Cut") {
        val obj = player.getInteractingGameObj()
        player.queue { Woodcutting.chopDownTree(this, obj, TreeType.REDWOOD) }
    }
}

ImportedMapObjects.CARVED_REDWOODS.forEach { (carved, up) ->
    if (world.definitions.getNullable(ObjectDef::class.java, carved) == null) return@forEach
    on_obj_option(obj = carved, option = "Enter") {
        player.lockingQueue(lockState = LockState.FULL) {
            wait(1)
            player.moveTo(player.tile.transform(0, 0, if (up) 1 else -1))
        }
    }
}

fun smeltLovakite(player: Player) {
    if (!player.inventory.contains(KourendItems.LOVAKITE_ORE)) {
        player.message("You need lovakite ore and two pieces of coal to make a lovakite bar here.")
        return
    }
    player.queue {
        produceItemBox(
            KourendItems.LOVAKITE_BAR,
            option = SkillDialogueOption.MAKE,
            title = "How many bars would you like to smelt?<br>Choose a number, then click the bar to begin.",
            logic = Smelting::smeltItem,
        )
    }
}

if (world.definitions.getNullable(ObjectDef::class.java, ImportedMapObjects.LOVAKITE_FURNACE) != null) {
    on_obj_option(obj = ImportedMapObjects.LOVAKITE_FURNACE, option = "Smelt") { smeltLovakite(player) }
    listOf(KourendItems.LOVAKITE_ORE, Items.COAL).forEach { item ->
        on_item_on_obj(obj = ImportedMapObjects.LOVAKITE_FURNACE, item = item) { smeltLovakite(player) }
    }
}

/** AUDIT 25-12: 29 rev-667 anvils (West Ardougne, Rellekka, Keldagrim, Dwarven Mine ...) are the same anvil under another id. */
fun bindAnvil(id: Int, def: ObjectDef) {
    if (!def.name.equals("anvil", ignoreCase = true)) return
    val slot = def.options.indexOfFirst { it.equals("smith", ignoreCase = true) } + 1
    if (slot == 0 || slot in world.plugins.boundObjectOptions(id)) return
    val twinSlot = world.definitions.get(ObjectDef::class.java, Objs.ANVIL_2783).options.indexOfFirst { it.equals("smith", ignoreCase = true) } + 1
    on_obj_option(obj = id, option = slot) { world.plugins.executeObject(player, Objs.ANVIL_2783, twinSlot) }
    world.plugins.shareItemOnObject(id, Objs.ANVIL_2783)
}

on_world_init_late {
    (0 until ImportedMapObjects.FIRST).forEach { id -> world.definitions.getNullable(ObjectDef::class.java, id)?.let { bindAnvil(id, it) } }
    (ImportedMapObjects.FIRST until world.definitions.getCount(ObjectDef::class.java)).forEach { id ->
        world.definitions.getNullable(ObjectDef::class.java, id)?.let { bindImported(id, it) }
    }
}
