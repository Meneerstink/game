package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The OSRS Wiki pages "Door (...)" with a success chart from Jagex, read on 31-12-2026. */
class PickLockTests {
    private fun door(x: Int, z: Int, height: Int = 0) = assertNotNull(PickLock.doorAt(Tile(x, z, height)))

    @Test
    fun `every door has the level, experience and chance of its wiki page`() {
        fun row(d: PickLock.Door) = listOf(d.level, d.xp, d.lock.low, d.lock.high, d.requiresLockpick)
        assertEquals(listOf(16, 15.0, 32, 250, false), row(door(2672, 3301)))
        assertEquals(listOf(13, 15.0, 2, 38, false), row(door(2610, 3316)))
        assertEquals(listOf(23, 22.5, 24, 175, true), row(door(3190, 3957)))
        assertEquals(listOf(23, 3.8, 10, 254, false), row(door(2567, 5192)))
        assertEquals(listOf(46, 37.5, 8, 75, false), row(door(2565, 3356)))
        assertEquals(listOf(61, 50.0, 4, 40, false), row(door(2579, 3286, 1)))
        assertEquals(listOf(82, 50.0, 4, 40, true), row(door(2601, 9482)))
        assertEquals(listOf(39, 35.0, 12, 87, true), row(door(3041, 3959)))
        assertEquals(18, PickLock.DOORS.map { it.tile }.distinct().size)
        assertNull(PickLock.doorAt(Tile(2579, 3286, 0)))
    }

    @Test
    fun `the jail doors get easier with every failed attempt and with a lockpick`() {
        val jail = door(3018, 3187)
        // Mod Ash, 8 November 2025: 0% at level 1 and 39% at level 99, 82% and 127% in the end; 23% and 117% with a lockpick.
        assertEquals(listOf(1, 101), listOf(jail.lock.chance(1), jail.lock.chance(99)))
        assertEquals(211, jail.lock.chance(1, failed = 3))
        assertEquals(211, jail.lock.chance(1, failed = 9))
        assertEquals(listOf(61, 301), listOf(jail.withLockpick.chance(1), jail.withLockpick.chance(99)))
        assertEquals(HARD_AT_99, door(2601, 9482).lock.chance(99, failed = 3), "other locks stay as hard as they were")
    }

    @Test
    fun `the inside of a building opens without picking`() {
        assertTrue(door(3190, 3957).inside!!(Tile(3190, 3958)))
        assertFalse(door(3190, 3957).inside!!(Tile(3190, 3957)))
        assertTrue(door(3191, 3963).inside!!(Tile(3191, 3962)))
        assertFalse(door(3191, 3963).inside!!(Tile(3191, 3963)))
        assertTrue(door(3044, 3956).inside!!(Tile(3044, 3956)))
        assertFalse(door(3044, 3956).inside!!(Tile(3045, 3956)))
        assertTrue(door(3041, 3959).inside!!(Tile(3041, 3959)))
        assertFalse(door(3041, 3959).inside!!(Tile(3041, 3960)))
        assertTrue(door(2565, 3356).inside!!(Tile(2564, 3356)))
        assertFalse(door(2565, 3356).inside!!(Tile(2565, 3356)))
        assertTrue(door(2601, 9482).inside!!(Tile(2601, 9482)))
        assertFalse(door(2601, 9482).inside!!(Tile(2601, 9481)))
        assertNull(door(3018, 3187).inside)
    }

    @Test
    fun `a trap hurts by a share of the Hitpoints`() {
        val castle = assertNotNull(door(2579, 3307, 1).trap)
        assertEquals(9, castle.damage(current = 40, maximum = 99))
        val tower = assertNotNull(door(2565, 3356).trap)
        assertEquals(2, tower.damage(current = 40, maximum = 99))
        assertTrue(tower.avoided(99, 255))
        assertFalse(tower.avoided(1, 255))
        val ross = assertNotNull(door(2610, 3316).trap)
        assertEquals(0, ross.damage(current = 9, maximum = 99))
        assertNull(door(2601, 9482).trap)
    }

    private companion object {
        const val HARD_AT_99 = 41
    }
}
