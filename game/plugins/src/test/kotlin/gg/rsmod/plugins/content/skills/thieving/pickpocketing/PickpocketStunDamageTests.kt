package gg.rsmod.plugins.content.skills.thieving.pickpocketing

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONORS-HERCONTROLE-ALLES-1712 (systeemkaart SKILLS): stun damage when caught pickpocketing, OSRS Wiki "Pickpocketing"
 * table (damage column) and Zenyte PocketData (min/max damage). A hit counts whole hitpoints of 99: until 28-12 all were ten times
 * too high (seen on the test server: a failed attempt on a Man took 10 of 99).
 * Hero is left out (Project Rebalance changed it, see HERC-THIEVING-REBALANCE).
 */
class PickpocketStunDamageTests {
    private val osrs =
        mapOf(
            PickpocketTarget.ManWoman to 1..1,
            PickpocketTarget.Farmer to 1..1,
            PickpocketTarget.FemaleHamMember to 1..3,
            PickpocketTarget.MaleHamMember to 1..3,
            PickpocketTarget.Warrior to 2..2,
            PickpocketTarget.Rogue to 2..2,
            PickpocketTarget.CaveGoblin to 1..1,
            PickpocketTarget.MasterFarmer to 3..3,
            PickpocketTarget.Guard to 2..2,
            PickpocketTarget.FremennikCitizen to 2..2,
            PickpocketTarget.DesertBandit to 3..3,
            PickpocketTarget.KnightOfArdougne to 3..3,
            PickpocketTarget.YanilleWatchman to 3..3,
            PickpocketTarget.MenaphiteThug to 5..5,
            PickpocketTarget.Paladin to 3..3,
            PickpocketTarget.Gnome to 1..1,
            PickpocketTarget.Elf to 5..5,
        )

    @Test
    fun `stun damage matches the OSRS pickpocketing table in whole hitpoints`() {
        osrs.forEach { (target, hp) ->
            assertEquals(hp, target.damage, "${target.name} stun damage")
        }
    }

    /** NPC-OPTIES-TELLING/04: every form of the Pollnivneach villagers and bandits has a pickpocket target of its own, once. */
    @Test
    fun `pollnivneach villagers and bandits can be pickpocketed`() {
        val byId = PickpocketTarget.values().flatMap { target -> target.objectIds.map { it to target } }.groupBy({ it.first }, { it.second })
        val villagers = listOf(1888, 1889, 1890, 1892, 1893, 1894, 1896, 1897, 1898).associateWith { PickpocketTarget.PollnivnianVillager }
        val bandits = listOf(1880, 1881).associateWith { PickpocketTarget.PollnivnianBandit }
        val bearded = listOf(6174, 6388).associateWith { PickpocketTarget.BeardedPollnivnianBandit }
        (villagers + bandits + bearded).forEach { (id, target) -> assertEquals(listOf(target), byId[id], "npc $id") }
    }
}
