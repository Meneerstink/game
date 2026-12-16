package gg.rsmod.plugins.content.areas.lunarisle

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BabaYagaHouseTests {
    @Test
    fun `the interior door has a walkable landing on both sides of the house journey`() {
        val world = RealMapWorld.world
        assertEquals(Objs.DOOR_16774, world.getObject(BabaYagaHouse.door, ObjectType.LENGTHWISE_WALL)?.id)
        assertEquals(1, BabaYagaHouse.inside.getDistance(BabaYagaHouse.door))
        val directions = listOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
        for (landing in listOf(BabaYagaHouse.inside, BabaYagaHouse.outside)) {
            assertTrue(directions.any { world.collision.canTraverse(landing, it, projectile = false, water = false) }, "$landing has no exit")
        }
    }
}
