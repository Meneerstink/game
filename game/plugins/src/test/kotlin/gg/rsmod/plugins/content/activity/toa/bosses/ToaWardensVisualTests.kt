package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.activity.toa.ToaIds
import io.mockk.*
import kotlin.test.*

class ToaWardensVisualTests {
    @Test fun `phase one UFOs alternate colours on a single three tile grid around the obelisk`() {
        mockkObject(ToaIds)
        try {
            every { ToaIds.loc(any()) } answers { firstArg<Int>() + 20000 }
            val f = ToaTestFixture()
            val spawned = mutableListOf<GameObject>()
            every { f.world.getObject(any<Tile>(), ObjectType.INTERACTABLE) } returns null
            every { f.world.spawn(any<GameObject>()) } answers { spawned += firstArg<GameObject>(); Unit }
            val s = WardensCombat.Session(f.npc, ToaTestContext())

            s.ufos(WardensCombat.Warden.ELIDINIS)
            s.ufos(WardensCombat.Warden.TUMEKEN)

            val red = spawned.filter { it.id == 65748 }.map { it.tile }.toSet()
            val yellow = spawned.filter { it.id == 65749 }.map { it.tile }.toSet()
            val centre = s.centre
            val expected = buildSet {
                for (dx in -10..8 step 3) for (dz in -13..11 step 3) {
                    if (dx != -1 || dz != -1) add(centre.transform(dx, dz))
                }
            }
            assertEquals(expected, red + yellow)
            assertTrue(red.intersect(yellow).isEmpty())
            assertTrue(centre.transform(-4, -4) in red)
            assertTrue(centre.transform(-4, -1) in yellow)
            assertTrue(centre.transform(-1, -4) in yellow)
        } finally { unmockkObject(ToaIds) }
    }

    @Test fun `phase one UFO hits the northeast corner of its footprint and leaves the adjacent colour safe`() {
        val f = ToaTestFixture()
        val corner = mockk<Player>(relaxed = true) {
            every { isOnline } returns true
            every { tile } returns Tile(3199, 3199)
        }
        val neighbour = mockk<Player>(relaxed = true) {
            every { isOnline } returns true
            every { tile } returns Tile(3200, 3199)
        }
        val s = spyk(WardensCombat.Session(f.npc, ToaTestContext(players = listOf(corner, neighbour))))
        s.p1Director = {}
        every { s.placeObject(any(), any(), any()) } returns {}
        every { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } just runs

        s.ufos(WardensCombat.Warden.ELIDINIS)
        repeat(9) { s.cycle() }

        verify(exactly = 1) { s.attack(corner, any(), null, any(), any(), any(), false, any(), any(), any(), any()) }
        verify(exactly = 0) { s.attack(neighbour, any(), null, any(), any(), any(), false, any(), any(), any(), any()) }
    }

    @Test fun `scripted floor removes only overlapping source floor decor and restores it exactly once on close`() {
        mockkObject(ToaIds)
        try {
            every { ToaIds.loc(any()) } answers { firstArg<Int>() + 20000 }
            val f = ToaTestFixture()
            val centre = Tile(3300, 3300, 1)
            val saved = (45646..45648).mapIndexed { i, id -> DynamicObject(id + 20000, 22, i, centre.transform(i, 0)) }
            val unrelated = DynamicObject(999, 22, 3, centre.transform(3, 0))
            val decor = (saved + unrelated).associateBy { it.tile }.toMutableMap()
            val spawned = mutableListOf<GameObject>()
            val removed = mutableListOf<GameObject>()
            every { f.world.getObject(any<Tile>(), ObjectType.FLOOR_DECORATION) } answers { decor[firstArg<Tile>()] }
            every { f.world.getObject(any<Tile>(), ObjectType.INTERACTABLE) } returns null
            every { f.world.remove(any<GameObject>()) } answers { firstArg<GameObject>().let { removed += it; decor.remove(it.tile) }; Unit }
            every { f.world.spawn(any<GameObject>()) } answers { spawned += firstArg<GameObject>(); Unit }
            val s = WardensCombat.Session(f.npc, ToaTestContext())
            s.phase = WardensCombat.Phase.CORE
            s.phaseChanged = { s.centre = centre }
            s.startPhaseThree()
            assertEquals(saved.toSet(), removed.toSet())
            assertEquals(unrelated, decor[unrelated.tile])
            assertEquals(336, spawned.count { it.type == 10 })
            assertTrue(spawned.none { it.type == 22 })
            s.close(); s.close()
            val restored = spawned.filter { it.type == 22 }
            assertEquals(3, restored.size)
            assertEquals(saved.map { Triple(it.id, it.settings, it.tile) }.toSet(), restored.map { Triple(it.id, it.settings, it.tile) }.toSet())
        } finally { unmockkObject(ToaIds) }
    }
}
