package gg.rsmod.plugins.content.areas.draynor

import gg.rsmod.game.fs.def.ObjectDef

spawn_npc(npc = Npcs.CHICKEN, x = 3110, z = 9573, walkRadius = 5, direction = Direction.SOUTH)
spawn_npc(npc = Npcs.WIZARD, x = 3108, z = 9558, walkRadius = 5, direction = Direction.NORTH_WEST)
spawn_npc(npc = Npcs.SEDRIDOR, x = 3105, z = 9569, walkRadius = 5, direction = Direction.NORTH_WEST)

// Ladder 32015 is reused across the 667 map. Unlisted placements use their own table or map counterpart.
world.plugins.bindObjectOverride { player, obj, opt ->
    val id = obj.getTransform(player)
    if (id != Objs.LADDER_32015) return@bindObjectOverride false
    val def = player.world.definitions.get(ObjectDef::class.java, id)
    if (!def.options.getOrNull(opt - 1).equals("climb-up", ignoreCase = true)) return@bindObjectOverride false
    when (obj.tile) {
        Tile(3008, 9550) -> player.handleLadder(x = 3009, z = 3150) // Asgarnia Ice Dungeon
        Tile(2884, 9797) -> player.handleLadder(x = 2884, z = 3398) // Taverley
        Tile(2842, 9824) -> player.handleLadder(x = 2842, z = 3423) // Taverley Dungeon
        Tile(3017, 10249) -> player.handleLadder(x = 3069, z = 3857) // KBD west dungeon ladder
        Tile(3069, 10256) -> player.handleLadder(x = 3017, z = 3850) // KBD east dungeon ladder
        Tile(3005, 10363) -> player.handleLadder(x = 3005, z = 3962) // Wilderness Agility Course pit
        Tile(3084, 9672) -> player.handleLadder(x = player.tile.x, z = player.tile.z - 6400) // Draynor Sewer
        Tile(3103, 9576) -> player.handleLadder(x = 3104, z = 3161) // Wizards' Tower
        // 667 hidden entrance 6560 at (2547, 3421); Skretzo transports.tsv:6172-6175.
        Tile(2629, 5072) -> player.handleLadder(x = 2547, z = 3422) // Shadow Dungeon
        // 667 trapdoor 2446 at (2463, 3497); Skretzo transports.tsv:2179.
        Tile(2463, 9897) -> player.handleLadder(x = 2464, z = 3497) // Grand Tree
        else -> return@bindObjectOverride false
    }
    true
}

on_obj_option(obj = Objs.LADDER_2147, option = "climb-down") {
    player.handleLadder(x = 3104, z = 9576)
}

on_obj_option(obj = Objs.LADDER_1756, option = "climb-down") {
    player.handleLadder(height = 0, underground = true)
}

// TRAP-3005-10362-1812: the ladder down into the Wilderness Agility Course pit (Darkan WildernessAgility.kt:18-21).
on_obj_option(obj = Objs.LADDER_14758, option = "climb-down") {
    player.handleLadder(x = 3005, z = 10362)
}
