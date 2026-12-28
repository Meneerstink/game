package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.content.npcs.TranscriptDialogue
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.skills.runecrafting.Altar

// QUESTS-VOLLEDIG: The Fremennik Exiles (ExilesTalk.kt, ExilesWorld.kt).
on_login {
    FremennikExiles.convertOldStage(player)
    ExilesWorld.sync(player)
}
on_logout { ExilesWorld.leave(player) }
on_player_death { ExilesWorld.clearMarket(player) }
on_npc_killed { killer, npc -> ExilesWorld.onKilled(killer, npc) }

// Who has no Talk-to of his own elsewhere (the Rellekka Mord Gunnars: quest_foundation, as a bracket npc).
for (id in listOf(
    Npcs.REESO, Npcs.BARDUR, Npcs.JARVALD, Npcs.JARVALD_2437, Npcs.JARVALD_2438, Npcs.MARIA_GUNNARS, Npcs.MARIA_GUNNARS_5508, Npcs.MORD_GUNNARS_5482,
    Npcs.THORODIN, Npcs.SAILOR_1385,
)) {
    if (world.definitions.get(NpcDef::class.java, id).options.none { it?.lowercase() == "talk-to" }) continue
    on_npc_option(npc = id, option = "talk-to") {
        player.queue {
            if (FoundationQuests.talk(this, id)) return@queue
            if (!TranscriptDialogue.play(this, player.getInteractingNpc())) chatNpc("Hello there.", npc = id)
        }
    }
}

// Freygerd's yard, the geysers at the exile's camp and the door on the shore: no loc of this map has them.
val boxes = Tile(2661, 3700)
val rocks = Tile(2659, 3708)
val sand = Tile(2662, 3705)
val largeGeyser = Tile(2713, 3630)
val smallGeyser = Tile(2709, 3628)
val prisonDoor = Tile(2864, 3930)
spawn_obj(obj = 17144, x = boxes.x, z = boxes.z, type = 10, rot = 0)
spawn_obj(obj = 19390, x = rocks.x, z = rocks.z, type = 10, rot = 0)
spawn_obj(obj = 2977, x = sand.x, z = sand.z, type = 10, rot = 0)
spawn_obj(obj = 29741, x = largeGeyser.x, z = largeGeyser.z, type = 10, rot = 0)
spawn_obj(obj = 29741, x = smallGeyser.x, z = smallGeyser.z, type = 10, rot = 0)
spawn_obj(obj = 2218, x = prisonDoor.x, z = prisonDoor.z, type = 10, rot = 0)

fun at(player: Player, tile: Tile, run: () -> Unit) = if (player.getInteractingGameObj().tile == tile) run() else player.message("You find nothing of interest.")
on_obj_option(obj = 17144, option = "Search") { at(player, boxes) { ExilesWorld.searchBoxes(player) } }
on_obj_option(obj = 19390, option = "Inspect") { at(player, rocks) { ExilesWorld.searchRocks(player) } }
on_obj_option(obj = 2977, option = "Look") { at(player, sand) { ExilesWorld.searchSand(player) } }
on_obj_option(obj = 29741, option = "Use") { if (player.getInteractingGameObj().tile == smallGeyser) ExilesWorld.smallGeyser(player) else at(player, largeGeyser) { ExilesWorld.largeGeyser(player) } }
on_item_on_obj(obj = 29741, item = Items.PET_ROCK) { at(player, largeGeyser) { ExilesWorld.largeGeyser(player) } }
for (option in listOf("Search", "Look-at")) on_obj_option(obj = 2218, option = option) { at(player, prisonDoor) { ExilesWorld.door(player) } }

// V's shield.
on_item_on_obj(obj = Altar.ASTRAL.altar, item = ExilesTalk.MOLTEN_GLASS_I) { ExilesWorld.enchantGlass(player) }
for (sigil in listOf(ExilesTalk.V_SIGIL, ExilesTalk.V_SIGIL_E)) on_item_on_item(sigil, Items.FREMENNIK_SHIELD) { ExilesWorld.assemble(player) }
on_item_on_obj(obj = Objs.STRANGE_ALTAR, item = ExilesTalk.V_SIGIL) { ExilesWorld.summonFossegrimen(player) }

// The quest's own items come with import batch exiles; without them in the cache there is no option to bind.
if (world.definitions.getNullable(ItemDef::class.java, ExilesTalk.LETTER)?.inventoryMenu?.any { it == "Read" } == true) {
    on_item_option(ExilesTalk.LETTER, "Read") { ExilesWorld.readLetter(player) }
}
for ((item, inspected) in listOf(ExilesTalk.VENOM_GLAND to "box-inspecting-the-gland", ExilesTalk.FANG to "rockslide-inspecting-the-fang")) {
    if (world.definitions.getNullable(ItemDef::class.java, item)?.inventoryMenu?.any { it == "Investigate" } == true) {
        on_item_option(item, "Investigate") { ExilesWorld.investigate(player, inspected) }
    }
}
