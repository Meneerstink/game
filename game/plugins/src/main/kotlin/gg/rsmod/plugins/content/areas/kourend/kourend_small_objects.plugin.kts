package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.skills.agility.shortcut
import java.util.Locale

/*
 * KOUREND-RESTEN-2512: the small objects and people of Great Kourend whose options answered nothing (work/run-2512/audit/options.tsv).
 * Rules and lines: OSRS Wiki pages of the object, 25-12-2026; where the Wiki has no line the text is ADAPTED and says so.
 */

fun has(id: Int): Boolean = world.definitions.getNullable(ObjectDef::class.java, id) != null

/** One free item from a spot that is part of the map (ADAPTED: the object stays, one item at a time while he has none). */
fun takes(id: Int, option: String, item: Int, already: String) =
    shortcut(id, option) {
        when {
            player.inventory.contains(item) -> player.message(already)
            !player.inventory.hasFreeSpace() -> player.message("You don't have enough inventory space.")
            else -> {
                player.animate(832)
                player.inventory.add(item, 1)
            }
        }
    }
takes(68051, "take", Items.SPADE, "You already have a spade.")
takes(65363, "take", Items.SPADE, "You already have a spade.") // AUDIT-2612
takes(70606, "take-pickaxe", Items.BRONZE_PICKAXE, "You already have a pickaxe.")

fun line(id: Int, option: String, text: String) = shortcut(id, option) { player.message(text) }
line(70529, "search", "You don't find anything.") // the Wiki's own line
line(70775, "search", "You search the altar but find nothing of interest.") // ADAPTED: its letter belongs to a quest that is not here
listOf(17668, 17669).forEach { line(it, "search", "You search the bunk bed but find nothing.") }
listOf(69081, 69082).forEach { line(it, "use", "There are no polls open at the moment.") }
line(68804, "enter", "The cave is blocked.")
// AUDIT-2612: the stone chests of the lizardman lands and Mount Karuulm (ADAPTED: their loot table is not here).
(listOf(71293, 72103) + (71277..71280) + (71815..71821)).forEach { line(it, "search", "You search the chest but find nothing.") }
listOf(71273, 71274, 71275, 71276).forEach { line(it, "enter", "This place cannot be entered.") }
line(68815, "travel", "There is nowhere to sail to from here.")
listOf(68952, 68953).forEach { line(it, "read", "The notice board is empty.") }
line(66560, "read", "The board shows no scores.")
line(67827, "read", "West: Kourend Castle. North: Arceuus. South: Hosidius.")
(69426..69430).forEach { line(it, "pick-lock", "The drawers are locked tight.") }
line(68806, "unlock", "The cage is locked.")
listOf("Serve" to 69177, "Search" to 69174, "Search" to 69175, "Take" to 69176, "Take-X" to 69176).forEach { (option, id) ->
    line(id, option.lowercase(), "The servery is run by the cooks of Hosidius.")
}

// Hollow reed: knife or machete (OSRS Wiki "Tall Reeds").
shortcut(67469, "take") {
    if (!player.inventory.contains(Items.KNIFE) && !player.inventory.contains(Items.MACHETE)) {
        player.message("You need something sharp to cut the reeds with.")
    } else if (player.inventory.add(Items.HOLLOW_REED, 1).hasSucceeded()) {
        player.message("You cut a hollow reed.")
    }
}

shortcut(67970, "take-from") {
    if (player.inventory.add(Items.ROTTEN_APPLE, 1).hasFailed()) player.message("You don't have enough inventory space.")
}

shortcut(70607, "take-from") {
    if (!player.inventory.contains(Items.EMPTY_POT)) {
        player.message("You need an empty pot to hold the flour in.")
    } else {
        fill(player, Items.EMPTY_POT, Items.POT_OF_FLOUR)
        player.message("You fill the pot with flour from the barrel.")
    }
}

fun fill(player: Player, empty: Int, full: Int) {
    if (player.inventory.remove(empty, 1, assureFullRemoval = true).hasSucceeded()) player.inventory.add(full, 1)
}

// AUDIT-2612: the sink of the Wilderness import.
shortcut(63243, "fill-bucket") {
    if (!player.inventory.contains(Items.BUCKET)) {
        player.message("You need an empty bucket to fill.")
    } else {
        player.animate(832)
        fill(player, Items.BUCKET, Items.BUCKET_OF_WATER)
        player.message("You fill the bucket from the sink.")
    }
}

fun chance(low: Int, high: Int, level: Int): Boolean = world.random(255) < low + (high - low) * (level - 1) / 98

// Dairy cow: cowbells, Thieving 15 (OSRS Wiki "Dairy cow": about 54% at 15 to 78% at 99). SNELPLAN 31-12: the 667 cows and Gillie's
// prized cow show the same option.
listOf(67942, 8689, Objs.PRIZED_DAIRY_COW).filter(::has).forEach { cow ->
    shortcut(cow, "steal-cowbell") {
        if (player.skills.getCurrentLevel(Skills.THIEVING) < 15) {
            player.message("You need a Thieving level of 15 to steal the cowbells.")
            return@shortcut
        }
        if (!player.inventory.hasFreeSpace()) {
            player.message("You don't have enough inventory space.")
            return@shortcut
        }
        player.queue {
            player.lock = LockState.FULL
            player.animate(881)
            wait(2)
            player.unlock()
            if (chance(129, 199, player.skills.getCurrentLevel(Skills.THIEVING))) {
                player.inventory.add(Items.COWBELLS, 1)
                player.message("You steal a cowbell.")
            } else {
                player.message("The cow notices you and kicks you.")
                player.hit(1)
                player.stun(4)
            }
        }
    }
}

// Sandworm castings: spade and bucket, Hunter 15, 10 xp; sand when there are no worms in it.
shortcut(69232, "dig") {
    if (player.skills.getMaxLevel(Skills.HUNTER) < 15) {
        player.message("You need a Hunter level of 15 to dig here.")
        return@shortcut
    }
    if (!player.inventory.contains(Items.SPADE) || !player.inventory.contains(Items.BUCKET)) {
        player.message("You need a spade and an empty bucket to dig up the castings.")
        return@shortcut
    }
    player.queue {
        while (player.inventory.contains(Items.BUCKET) && player.inventory.contains(Items.SPADE)) {
            player.animate(830)
            wait(3)
            if (!player.inventory.remove(Items.BUCKET, 1, assureFullRemoval = true).hasSucceeded()) break
            if (chance(148, 178, player.skills.getCurrentLevel(Skills.HUNTER))) {
                // ADAPTED: the bucket of sandworms (13432) is not in this cache, so the worms come loose and the bucket stays.
                player.inventory.add(Items.BUCKET, 1)
                player.inventory.add(gg.rsmod.plugins.content.skills.fishing.FishingItems.SANDWORMS, 1)
                player.addXp(Skills.HUNTER, 10.0)
                player.message("You dig up some sandworms.")
            } else {
                player.inventory.add(Items.BUCKET_OF_SAND, 1)
                player.message("You only find sand.")
            }
            if (!player.inventory.hasFreeSpace()) break
        }
    }
}

// Fishing crane: hammer, three planks of one kind and nine nails; Crafting and Construction 30, four times both levels as xp.
val CRANE_BROKEN = 69231
val CRANE_FIXED = 69230
val NAILS = listOf(Items.BRONZE_NAILS, 4820, Items.STEEL_NAILS, 4821, 4822, 4823, 4824)
val PLANKS = listOf(Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK)

fun crane(player: Player): String? =
    when {
        player.skills.getCurrentLevel(Skills.CRAFTING) < 30 || player.skills.getCurrentLevel(Skills.CONSTRUCTION) < 30 ->
            "You need level 30 Crafting and level 30 Construction to repair the crane."
        !player.inventory.contains(Items.HAMMER) -> "You need a hammer to repair the crane."
        PLANKS.none { player.inventory.getItemCount(it) >= 3 } -> "You need three planks of the same kind to repair the crane."
        NAILS.sumOf { player.inventory.getItemCount(it) } < 9 -> "You need nine nails to repair the crane."
        else -> null
    }

fun useNails(player: Player, amount: Int) {
    var left = amount
    NAILS.forEach { nail ->
        val take = minOf(left, player.inventory.getItemCount(nail))
        if (take > 0) player.inventory.remove(nail, take)
        left -= take
    }
}

shortcut(CRANE_BROKEN, "repair") {
    val crane = player.getInteractingGameObj()
    player.queue {
        while (true) {
            val refusal = crane(player)
            if (refusal != null) {
                player.message(refusal)
                break
            }
            if (!world.isSpawned(crane)) break
            player.animate(3683)
            val level = maxOf(player.skills.getCurrentLevel(Skills.CRAFTING), player.skills.getCurrentLevel(Skills.CONSTRUCTION))
            if (chance(41, 76, level)) {
                useNails(player, 9)
                player.inventory.remove(PLANKS.first { player.inventory.getItemCount(it) >= 3 }, 3)
                listOf(Skills.CRAFTING, Skills.CONSTRUCTION).forEach { player.addXp(it, 4.0 * player.skills.getMaxLevel(it)) }
                player.message("You successfully repair the fishing crane.")
                val fixed = DynamicObject(crane, CRANE_FIXED)
                world.queue {
                    world.remove(crane)
                    world.spawn(fixed)
                    wait(50 + world.random(50))
                    world.remove(fixed)
                    world.spawn(DynamicObject(crane))
                }
                break
            }
            useNails(player, 1)
            player.message("You bend a nail.")
            wait(10)
        }
        player.animate(-1)
    }
}

// The soldiers of Shayzien who keep the count (ADAPTED: the lizardmen of the canyon are not counted here).
listOf("kill-count", "canyon-count (east)", "canyon-count (west)").forEach { option ->
    if (if_npc_has_option(15665, option)) on_npc_option(npc = 15665, option = option) { player.message("The soldier has no count to report.") }
}
if (if_npc_has_option(15929, "statistics")) {
    on_npc_option(npc = 15929, option = "statistics") {
        fun laps(event: String) = "%,d".format(Locale.US, gg.rsmod.plugins.content.skills.agility.LapCounter.laps(player, event))
        player.message("Shayzien Agility Course laps: basic ${laps("lap:shayzien")}, advanced ${laps("lap:shayzien_advanced")}.")
    }
}
fun npcLine(npc: Int, option: String, text: String) {
    if (if_npc_has_option(npc, option)) on_npc_option(npc = npc, option = option) { player.queue { chatNpc(text, npc = npc) } }
}
npcLine(15838, "teleport", "The Historical Archive is closed to visitors for now.")
npcLine(15905, "pet", "Woof!")
npcLine(15844, "murder", "You wouldn't dare.")
listOf(15999, 16000).forEach { npc -> listOf("buy-boat", "customise-boat", "recover-boat").forEach { npcLine(npc, it, "I have no boats for sale at the moment.") } }
