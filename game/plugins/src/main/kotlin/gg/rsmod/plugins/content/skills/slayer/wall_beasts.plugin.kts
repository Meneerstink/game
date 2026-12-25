package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.SimplePolygonArea

WallBeasts.HOLES.forEach { hole ->
    val front = WallBeasts.trigger(hole)
    on_enter_simple_polygon_area(SimplePolygonArea(arrayOf(front, Tile(front.x, front.z)))) { WallBeasts.passed(player, hole) }
}
