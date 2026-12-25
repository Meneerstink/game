package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.TestClock
import gg.rsmod.plugins.content.diaries.Diaries
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DIARIES-OSRS 37 (OSRS Wiki Zulrah): one free resurrection a day with the elite Western Provinces Diary. */
class ZulrahResurrectionTests {
    private class Account(tier: Int = 4, saved: Map<String, Any> = emptyMap()) {
        val attributes = AttributeMap()
        val skills = SkillSet(25)
        var hp = 0
        val player = mockk<Player>(relaxed = true)

        init {
            saved.forEach { (key, value) -> attributes[AttributeKey<Any>(persistenceKey = key)] = value }
            every { player.attr } returns attributes
            every { player.skills } returns skills
            every { player.getMaximumLifepoints() } returns 99
            every { player.setCurrentLifepoints(any()) } answers { hp = firstArg() }
            Diaries.setClaimed(player, Diaries.Diary.WESTERN, tier)
        }
    }

    @AfterTest fun reset() = TestClock.reset()

    @Test fun `it restores hitpoints and stats and drops the hits on their way`() {
        val a = Account()
        a.skills.setBaseLevel(Skills.PRAYER, 70)
        a.skills.setCurrentLevel(Skills.PRAYER, 3)
        ZulrahResurrection.loggedIn(a.player)
        assertTrue(ZulrahResurrection.use(a.player))
        assertEquals(99, a.hp)
        assertEquals(70, a.skills.getCurrentLevel(Skills.PRAYER))
        verify { a.player.clearHits() }
        assertFalse(ZulrahResurrection.use(a.player), "once a day")
    }

    @Test fun `only with the elite tier claimed`() {
        for (tier in 0..3) {
            val a = Account(tier)
            ZulrahResurrection.loggedIn(a.player)
            assertFalse(ZulrahResurrection.use(a.player), "tier $tier")
            assertEquals(0, a.hp)
        }
    }

    @Test fun `a new day needs a new login, and a relog on the same day gives nothing`() {
        val a = Account()
        ZulrahResurrection.loggedIn(a.player)
        assertTrue(ZulrahResurrection.use(a.player))
        val relog = Account(saved = a.attributes.toPersistentMap())
        ZulrahResurrection.loggedIn(relog.player)
        assertFalse(ZulrahResurrection.use(relog.player))
        TestClock.advance(86_400_000)
        assertFalse(ZulrahResurrection.use(relog.player), "still online since yesterday")
        ZulrahResurrection.loggedIn(relog.player)
        assertTrue(ZulrahResurrection.use(relog.player))
    }

    @Test fun `the hit loop asks before the death plugin runs`() {
        val loop = File("../src/main/kotlin/gg/rsmod/game/model/entity/Pawn.kt").readText().substringAfter("fun hitsCycle() {")
        val asks = loop.indexOf("preventDeath?.invoke() == true && !isDead()")
        assertTrue(asks in 0 until loop.indexOf("PlayerDeathAction.deathPlugin"))
    }
}
