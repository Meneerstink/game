package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.entity.GameObject

/*
 * Night run 26-12: `reach <id,x,z,h> ...` - from how many tiles can each placed object be used (the rule of ObjectPathAction for scenery:
 * a side the access mask leaves open, no wall between, and a tile one can stand on)? Finds whatever nobody can ever click without sending
 * a bot to each of the 40,000 objects. Answer per object: `<id,x,z,h>=<sides>` (+`o` when one can stand on the object itself), `-` = not there,
 * `a` = has its own approach or line-of-sight range, `w` = a wall or decoration piece (other rule).
 */
gg.rsmod.game.CommandServerCommands.handlers["reach"] = { w, a ->
    fun stand(t: Tile) = Direction.NESW.any { w.collision.canStep(t, it) || w.collision.canStep(t.step(it), it.getOpposite()) }
    a.joinToString(" ") { q ->
        val n = q.split(",").map { it.toInt() }
        val base = Tile(n[1], n[2], n[3])
        val obj = listOf(base, Tile(n[1], n[2], maxOf(0, n[3] - 1))).firstNotNullOfOrNull { t ->
            w.chunks.get(t, createIfNeeded = true)
                ?.getEntities<GameObject>(t, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
                ?.firstOrNull { it.id == n[0] }
        }
        val answer = when {
            obj == null -> "-"
            obj.type !in listOf(10, 11, 22) -> "w"
            w.plugins.getObjApproachDistance(obj.id) != null || w.plugins.getObjInteractionDistance(obj.id) != null -> "a"
            else -> {
                val def = obj.getDef(w.definitions)
                val turned = obj.rot == 1 || obj.rot == 3
                val width = if (turned) def.length else def.width
                val length = if (turned) def.width else def.length
                val mask = def.clipMask and 0xF
                val shut = ((mask shl obj.rot) and 0xF) or (mask shr (4 - obj.rot))
                val t = obj.tile
                fun count(shut: Int): Int {
                    val sides = ArrayList<Pair<Tile, Direction>>()
                    for (x in 0 until width) {
                        if (shut and 1 == 0) sides += t.transform(x, length) to Direction.SOUTH
                        if (shut and 4 == 0) sides += t.transform(x, -1) to Direction.NORTH
                    }
                    for (z in 0 until length) {
                        if (shut and 2 == 0) sides += t.transform(width, z) to Direction.WEST
                        if (shut and 8 == 0) sides += t.transform(-1, z) to Direction.EAST
                    }
                    return sides.count { (tile, face) -> !w.collision.isBlocked(tile, face, projectile = false) }
                }
                // A mask that leaves only walled sides open does not count (ObjectPathAction.hasFreeSide).
                val open = count(shut).let { if (it == 0) count(0) else it }
                val on = (0 until width).any { x -> (0 until length).any { z -> stand(t.transform(x, z)) } }
                "$open${if (on) "o" else ""}"
            }
        }
        "$q=$answer"
    }
}

/*
 * `laddercheck <id,x,z,h> ...` - every climb option of the generic ladder rule, from every side the loc can be used from: does the climber
 * land where some ladder or staircase back can be reached on foot? Answer per bad one: `STUCK <id,x,z,h> <up|down> from <tile> to <tile>`.
 */
gg.rsmod.game.CommandServerCommands.handlers["laddercheck"] = { w, a ->
    val out = ArrayList<String>()
    a.forEach { q ->
        val n = q.split(",").map { it.toInt() }
        val t = Tile(n[1], n[2], n[3])
        fun locs(tile: Tile) = w.chunks.get(tile, createIfNeeded = true)
            ?.getEntities<GameObject>(tile, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT).orEmpty()
        val ladders = gg.rsmod.plugins.content.mechanics.ladders.GenericLadders
        val obj = locs(t).firstOrNull { it.id == n[0] } ?: return@forEach
        val def = obj.getDef(w.definitions)
        if (!ladders.isLadder(def)) return@forEach
        val around = (-1..def.getRotatedWidth(obj)).flatMap { x -> (-1..def.getRotatedLength(obj)).map { z -> t.transform(x, z) } }
        val sides = around.filter { ladders.usableFrom(w, it, obj) }
        def.options.mapNotNull { ladders.optionDirection(it) }.distinct().forEach { dir ->
            sides.forEach { from ->
                val to = ladders.destination(w, obj, from, dir) ?: return@forEach
                val room = gg.rsmod.game.model.collision.Landing.pocket(w.collision, to, limit = 300)
                val back = room.size >= 300 && to.height == 0 || (-6..6).any { x -> (-6..6).any { z ->
                    locs(to.transform(x, z)).any { o ->
                        val d = o.getDef(w.definitions)
                        ladders.isLadder(d) && d.options.any { ladders.optionDirection(it) != null || it?.lowercase() == "climb" } &&
                            room.any { ladders.usableFrom(w, it, o) }
                    }
                } }
                if (!back) out += "STUCK $q ${dir.name.lowercase()} from ${from.x},${from.z},${from.height} to ${to.x},${to.z},${to.height} room=${room.size}"
            }
        }
    }
    if (out.isEmpty()) "ok ${a.size}" else out.joinToString(" | ")
}
