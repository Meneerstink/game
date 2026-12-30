package gg.rsmod.plugins.content.mechanics.clan

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Audit 30-12: the rules of a clan war could be chosen but did nothing, and clan members could kill each other. */
class ClanWarRulesTests {
    private val arena = ClanWarArena.PLATEAU

    private fun fighter() = mockk<Player>(relaxed = true).also { every { it.tile } returns arena.southWest.transform(10, 10) }

    private val a = fighter()
    private val mate = fighter()
    private val b = fighter()
    private val stranger = fighter()
    private val war = ClanWarsMatch("a", "b", arena).also {
        it.firstPlayers += listOf(a, mate)
        it.secondPlayers += b
        ClanWarsMatch.active = it
    }

    @AfterTest fun clear() { ClanWarsMatch.active = null }

    @Test fun `only the other clan can be attacked, and only once the war has begun`() {
        assertNotNull(ClanWarRules.attackRefusal(a, b, CombatClass.MELEE))
        assertFalse(ClanWarRules.areOpponents(a, b))
        war.started = true
        assertNull(ClanWarRules.attackRefusal(a, b, CombatClass.MELEE))
        assertTrue(ClanWarRules.areOpponents(a, b))
        assertNotNull(ClanWarRules.attackRefusal(a, mate, CombatClass.MELEE))
        assertNotNull(ClanWarRules.attackRefusal(stranger, b, CombatClass.MELEE))
        assertNull(ClanWarRules.attackRefusal(stranger, fighter(), CombatClass.MELEE))
    }

    @Test fun `a chosen rule is enforced and the others stay allowed`() {
        war.started = true
        war.rules += listOf(ClanWarRule.NO_FOOD, ClanWarRule.NO_RANGE)
        assertNotNull(ClanWarRules.activityRefusal(a, RestrictedAction.EAT))
        assertNull(ClanWarRules.activityRefusal(a, RestrictedAction.DRINK))
        assertNull(ClanWarRules.activityRefusal(stranger, RestrictedAction.EAT))
        assertNotNull(ClanWarRules.attackRefusal(a, b, CombatClass.RANGED))
        assertEquals(null, ClanWarRules.attackRefusal(a, b, CombatClass.MAGIC))
    }
}
