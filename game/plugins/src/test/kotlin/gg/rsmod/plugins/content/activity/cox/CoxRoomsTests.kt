package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.plugins.content.activity.cox.rooms.CoxDuration
import gg.rsmod.plugins.content.activity.cox.rooms.CoxMonsters
import gg.rsmod.plugins.content.activity.cox.rooms.CoxScaling
import gg.rsmod.plugins.content.activity.cox.rooms.CoxSupplies
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CoX rooms: the Wiki scaling (OSRS Wiki DPS calculator CoX scaling, via tsps CoxMonsters.js) and the 35-minute share (besluit 3a). */
class CoxRoomsTests {
    private val solo = CoxScaling(size = 1, maxCombat = 126, maxHitpoints = 99, averageMining = 99)

    /** RAID-REWARDS-OPTIES/15: Zenyte RaidNPC.java:102 / SmallMuttadile.java:169 / LargeMuttadile.java:283, colour Raid.java:329 RS_PINK FC02E7. */
    @Test
    fun `RAID-REWARDS-OPTIES 15 - mini-boss supplies line is the Zenyte text in RS pink`() {
        assertEquals(
            "<col=fc02e7>As the Tekton is slain, supplies are dropped for Bob.</col>",
            gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms.suppliesMessage("Tekton", "Bob"),
        )
        assertEquals(
            "<col=fc02e7>As the Muttadile is slain, supplies are dropped for a b.</col>",
            gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms.suppliesMessage("Muttadile", "a b"),
        )
    }

    @Test
    fun `solo max Tekton keeps his Wiki hitpoints before the 35-minute share`() {
        // 300 x 126/126 = 300, +0 for one raider (RAIDTIJD-OSRS 29-11: 100%), levels 390 x 99/99.
        val t = CoxMonsters.scale(7540, solo)!!
        assertEquals(300, t.hp)
        assertEquals(390, t.stats[CoxMonsters.ATT])
        assertEquals(52, t.maxHit)
    }

    @Test
    fun `party size raises hitpoints by half per raider and offence by the isqrt formula`() {
        val five = CoxMonsters.scale(7540, solo.copy(size = 5))!!
        // hp: 300 + 300 x (5 x 50 / 100 = 2) = 900; offence 390 x (100 + 7 x 2 + 4)% = 460
        assertEquals(900, five.hp) // RAIDTIJD-OSRS: 100%
        assertEquals(460, five.stats[CoxMonsters.ATT])
    }

    @Test
    fun `scavengers are trash - no 35-minute share - and scale as solo monsters`() {
        val s = CoxMonsters.scale(7548, solo.copy(size = 8))!!
        assertEquals(30, s.hp)
    }

    @Test
    fun `guardian hitpoints start at 151 plus the average Mining`() {
        val g = CoxMonsters.scale(7569, solo)!!
        // (151 + 99) x 126/126 = 250
        assertEquals(250, g.hp) // RAIDTIJD-OSRS: 100%
    }

    @Test
    fun `the Olm's head and claws follow their own formula`() {
        assertEquals(CoxDuration.hp(800, true), CoxMonsters.scale(7554, solo)!!.hp)
        assertEquals(CoxDuration.hp(600, true), CoxMonsters.scale(7553, solo)!!.hp)
        // 9 raiders: k = 8 - 3 x 1 = 5 -> head 800 + 2000
        assertEquals(CoxDuration.hp(2800, true), CoxMonsters.scale(7554, solo.copy(size = 9))!!.hp)
    }

    @Test
    fun `a shortened boss pays the full OSRS points for the whole fight`() {
        val hp = CoxMonsters.scale(7540, solo)!!.hp
        val points = CoxDuration.pointsFor(hp, true)
        assertTrue(points in 1495..1505, "165 hp x 5 x 100/55 -> $points (OSRS 300 x 5 = 1500)")
        assertEquals(50, CoxDuration.pointsFor(10, false))
    }

    @Test
    fun `raid food heals 5 to 23 by tier and every raw has a cooked id`() {
        assertEquals(listOf(5, 8, 11, 14, 17, 20, 23), CoxSupplies.FISH.map { it.heal })
        assertEquals(CoxSupplies.FISH.map { it.heal }, CoxSupplies.BATS.map { it.heal })
        assertEquals(14, CoxSupplies.FOOD.size)
        assertEquals(20856, CoxSupplies.FISH[0].raw + 1)
    }

    @Test
    fun `potions cover 8 kinds x 3 strengths x 4 doses`() {
        // 7 kinds x 3 strengths x 4 doses + the antipoisons (Wiki Antipoison (-) / potion / (+), 16-11): 8 x 3 x 4.
        assertEquals(96, CoxPotions.DOSES.size)
        assertEquals(CoxPotions.Kind.OVERLOAD, CoxPotions.DOSES.getValue(20996).kind)
        assertEquals(2, CoxPotions.DOSES.getValue(20996).tier)
        assertEquals(4, CoxPotions.DOSES.getValue(20996).doses)
    }
}
