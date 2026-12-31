package gg.rsmod.plugins.content.items.potion

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.timer.ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.POISON_IMMUNITY
import gg.rsmod.game.model.timer.SUPER_ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.model.timer.VENOM_IMMUNITY
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * TESTPLAN-3012 part 22: one dose of every OSRS potion really drunk by a player of level 99 and of level 50, next to the numbers of its
 * OSRS Wiki page (wikitext of 31-12-2026). Each expectation is written out, not computed by the code under test.
 */
class PotionWikiEffectTests {
    /** [hp] and [prayer] are the current points; every base level is [level]. */
    private class Drinker(val level: Int, var hp: Int = level, var prayer: Int = level) {
        val skills = SkillSet(SkillSet.DEFAULT_SKILL_COUNT).also { s -> repeat(SkillSet.DEFAULT_SKILL_COUNT) { s.setBaseLevel(it, level) } }
        val timers = TimerMap()
        var energy = 0.0
        val player = mockk<Player>(relaxed = true)

        init {
            every { player.attr } returns AttributeMap()
            every { player.skills } returns skills
            every { player.timers } returns timers
            every { player.runEnergy } answers { energy }
            every { player.runEnergy = any() } answers { energy = firstArg() }
            every { player.getCurrentLifepoints() } answers { hp }
            every { player.getMaximumLifepoints() } returns level
            every { player.setCurrentLifepoints(any()) } answers { hp = firstArg() }
            every { player.alterLifepoints(any(), any()) } answers { callOriginal() }
            every { player.getCurrentPrayerPoints() } answers { prayer }
            every { player.getMaximumPrayerPoints() } returns level
            every { player.setCurrentPrayerPoints(any()) } answers { prayer = firstArg() }
            every { player.alterPrayerPoints(any(), any()) } answers { callOriginal() }
        }

        fun drainAll(to: Int) = apply { repeat(SkillSet.DEFAULT_SKILL_COUNT) { skills.setCurrentLevel(it, to) } }

        fun drink(type: PotionType) = apply { type.apply(player) }

        operator fun get(skill: Int) = skills.getCurrentLevel(skill)
    }

    private val melee = listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE)

    private fun boosts(type: PotionType, skills: List<Int>, at99: Int, at50: Int) {
        for ((level, expected) in listOf(99 to at99, 50 to at50)) {
            val d = Drinker(level)
            d.drink(type)
            for (skill in 0 until SkillSet.DEFAULT_SKILL_COUNT) {
                assertEquals(if (skill in skills) level + expected else level, d[skill], "$type at $level, skill $skill")
            }
            d.drink(type)
            skills.forEach { assertEquals(level + expected, d[it], "$type: a second dose never goes above the first") }
        }
    }

    @Test
    fun `combat potions give the wiki boost at 99 and 50 and a second dose adds nothing`() {
        // 10% + 3
        boosts(PotionType.ATTACK, listOf(Skills.ATTACK), 12, 8)
        boosts(PotionType.STRENGTH, listOf(Skills.STRENGTH), 12, 8)
        boosts(PotionType.DEFENCE, listOf(Skills.DEFENCE), 12, 8)
        boosts(PotionType.COMBAT, listOf(Skills.ATTACK, Skills.STRENGTH), 12, 8)
        // 15% + 5
        boosts(PotionType.SUPER_ATTACK, listOf(Skills.ATTACK), 19, 12)
        boosts(PotionType.SUPER_STRENGTH, listOf(Skills.STRENGTH), 19, 12)
        boosts(PotionType.SUPER_DEFENCE, listOf(Skills.DEFENCE), 19, 12)
        boosts(PotionType.SUPER_COMBAT, melee, 19, 12)
    }

    @Test
    fun `ranging gives ten percent plus 4 and magic gives 4`() {
        boosts(PotionType.RANGING, listOf(Skills.RANGED), 13, 9)
        boosts(PotionType.MAGIC, listOf(Skills.MAGIC), 4, 4)
    }

    @Test
    fun `bastion and battlemage boost their style and Defence`() {
        for ((level, ranged, defence) in listOf(Triple(99, 13, 19), Triple(50, 9, 12))) {
            val b = Drinker(level).drink(PotionType.BASTION)
            assertEquals(listOf(level + ranged, level + defence, level, level), listOf(b[Skills.RANGED], b[Skills.DEFENCE], b[Skills.ATTACK], b[Skills.MAGIC]))
            val m = Drinker(level).drink(PotionType.BATTLEMAGE)
            assertEquals(listOf(level + 4, level + defence, level, level), listOf(m[Skills.MAGIC], m[Skills.DEFENCE], m[Skills.ATTACK], m[Skills.RANGED]))
        }
    }

    @Test
    fun `agility fishing and hunter potions give 3 levels`() {
        boosts(PotionType.AGILITY, listOf(Skills.AGILITY), 3, 3)
        boosts(PotionType.FISHING, listOf(Skills.FISHING), 3, 3)
        boosts(PotionType.HUNTER, listOf(Skills.HUNTER), 3, 3)
    }

    /** What a dose gives back from level 1 in [skills]; the rest, Hitpoints among them, stays drained. */
    private fun restores(type: PotionType, skills: List<Int>, at99: Int, at50: Int) {
        for ((level, expected) in listOf(99 to at99, 50 to at50)) {
            val d = Drinker(level, hp = 10, prayer = 0).drainAll(1).drink(type)
            for (skill in 0 until SkillSet.DEFAULT_SKILL_COUNT) {
                if (skill == Skills.PRAYER) continue // points, checked by the callers
                assertEquals(if (skill in skills) 1 + expected else 1, d[skill], "$type at $level, skill $skill")
            }
            assertEquals(10, d.hp, "$type never restores Hitpoints")
        }
    }

    @Test
    fun `restore gives ten plus 30 percent in the five combat skills and no prayer`() {
        restores(PotionType.RESTORE, melee + Skills.RANGED + Skills.MAGIC, 39, 25)
        assertEquals(0, Drinker(99, prayer = 0).drink(PotionType.RESTORE).prayer)
        assertEquals(99, Drinker(99).drink(PotionType.RESTORE)[Skills.ATTACK], "never above the base level")
    }

    @Test
    fun `super restore and sanfew restore every skill but Hitpoints, and prayer points`() {
        val all = (0 until SkillSet.DEFAULT_SKILL_COUNT).filter { it != Skills.CONSTITUTION && it != Skills.PRAYER }
        restores(PotionType.SUPER_RESTORE, all, 32, 20) // 8 + 25%
        restores(PotionType.SANFEW_SERUM, all, 33, 19) // 4 + 30%
        assertEquals(listOf(32, 20), listOf(99, 50).map { Drinker(it, prayer = 0).drink(PotionType.SUPER_RESTORE).prayer })
        assertEquals(listOf(33, 19), listOf(99, 50).map { Drinker(it, prayer = 0).drink(PotionType.SANFEW_SERUM).prayer })
        assertEquals(600, Drinker(99).drink(PotionType.SANFEW_SERUM).timers[POISON_IMMUNITY], "sanfew: 6 minutes without poison")
        // The wiki examples: 84 Thieving gives 29, 63 Smithing gives 23.
        assertEquals(1 + 29, Drinker(84).drainAll(1).drink(PotionType.SUPER_RESTORE)[Skills.THIEVING])
        assertEquals(1 + 23, Drinker(63).drainAll(1).drink(PotionType.SUPER_RESTORE)[Skills.SMITHING])
    }

    @Test
    fun `prayer potion gives seven plus 25 percent, and the prayer cape two percent more`() {
        assertEquals(listOf(31, 19), listOf(99, 50).map { Drinker(it, prayer = 0).drink(PotionType.PRAYER).prayer })
        assertEquals(99, Drinker(99, prayer = 90).drink(PotionType.PRAYER).prayer, "stops at the prayer level")
        fun caped(type: PotionType) =
            Drinker(99, prayer = 0).also { d -> every { d.player.inventory.contains(any<Int>()) } returns true }.drink(type).prayer
        assertEquals(33, caped(PotionType.PRAYER), "7 + 27%")
        assertEquals(34, caped(PotionType.SUPER_RESTORE), "8 + 27%")
        assertEquals(35, caped(PotionType.SANFEW_SERUM), "4 + 32%")
    }

    @Test
    fun `saradomin brew heals above the maximum, raises Defence and drains the rest from the current level`() {
        for ((level, heal, defence, drain) in listOf(listOf(99, 16, 21, 11), listOf(50, 9, 12, 7))) {
            val d = Drinker(level).drink(PotionType.SARADOMIN_BREW)
            assertEquals(level + heal, d.hp)
            assertEquals(level + defence, d[Skills.DEFENCE])
            listOf(Skills.ATTACK, Skills.STRENGTH, Skills.RANGED, Skills.MAGIC).forEach { assertEquals(level - drain, d[it]) }
            assertEquals(level, d.prayer)
            assertEquals(level + heal, d.drink(PotionType.SARADOMIN_BREW).hp, "a second sip stays at the same maximum")
        }
    }

    @Test
    fun `ancient and forgotten brew raise Magic, restore prayer to five percent over and drain melee`() {
        for ((level, ancient, forgotten, prayer) in listOf(listOf(99, 6, 10, 11), listOf(50, 4, 7, 7))) {
            for ((type, magic) in listOf(PotionType.ANCIENT_BREW to ancient, PotionType.FORGOTTEN_BREW to forgotten)) {
                val d = Drinker(level, prayer = 0).drink(type)
                assertEquals(level + magic, d[Skills.MAGIC], "$type Magic at $level")
                assertEquals(prayer, d.prayer, "$type prayer at $level")
                melee.forEach { assertEquals(level - (level / 10 + 2), d[it], "$type drain at $level") }
            }
        }
        assertEquals(103, Drinker(99).drink(PotionType.ANCIENT_BREW).prayer, "99 + 4 (5% rounded down)")
    }

    @Test
    fun `energy drinks give 15, 20, 20 and 40 percent and stamina lasts two or four minutes`() {
        assertEquals(15.0, Drinker(99).drink(PotionType.ENERGY).energy)
        assertEquals(20.0, Drinker(99).drink(PotionType.SUPER_ENERGY).energy)
        val stamina = Drinker(99).drink(PotionType.STAMINA)
        assertEquals(20.0 to 200, stamina.energy to stamina.timers[StaminaPotions.STAMINA_TIMER])
        assertEquals(200, stamina.drink(PotionType.STAMINA).timers[StaminaPotions.STAMINA_TIMER], "a second dose resets to two minutes")
        val extended = Drinker(99).drink(PotionType.EXTENDED_STAMINA)
        assertEquals(40.0 to 400, extended.energy to extended.timers[StaminaPotions.STAMINA_TIMER])
        assertEquals(0.3, StaminaPotions.DEPLETION_MULTIPLIER, "70% less energy used")
        assertEquals(100.0, Drinker(99).also { it.energy = 95.0 }.drink(PotionType.SUPER_ENERGY).energy, "never above 100%")
    }

    @Test
    fun `antipoisons give 90 seconds, 6, 9 and 12 minutes and the anti-venoms their own times`() {
        fun immunity(type: PotionType) = Drinker(99).drink(type).timers.let { t -> t[POISON_IMMUNITY] to (if (t.has(VENOM_IMMUNITY)) t[VENOM_IMMUNITY] else 0) }
        assertEquals(150 to 0, immunity(PotionType.ANTIPOISON))
        assertEquals(600 to 0, immunity(PotionType.SUPER_ANTIPOISON))
        assertEquals(900 to 0, immunity(PotionType.ANTIPOISON_PLUS))
        assertEquals(1200 to 60, immunity(PotionType.ANTIPOISON_PLUS_PLUS)) // venom 18-36 seconds
        assertEquals(1230 to 90, immunity(PotionType.ANTI_VENOM)) // venom 36-54 seconds
        assertEquals(1500 to 360, immunity(PotionType.ANTI_VENOM_PLUS)) // 15 minutes, venom 3.6 minutes
        assertEquals(1770 to 630, immunity(PotionType.EXTENDED_ANTI_VENOM_PLUS)) // 17.7 minutes, venom 6.3 minutes
    }

    @Test
    fun `antifires last 6, 12, 3 and 6 minutes`() {
        assertEquals(600, Drinker(99).drink(PotionType.ANTIFIRE).timers[ANTIFIRE_TIMER])
        assertEquals(1200, Drinker(99).drink(PotionType.EXTENDED_ANTIFIRE).timers[ANTIFIRE_TIMER])
        assertEquals(300, Drinker(99).drink(PotionType.SUPER_ANTIFIRE).timers[SUPER_ANTIFIRE_TIMER])
        assertEquals(600, Drinker(99).drink(PotionType.EXTENDED_SUPER_ANTIFIRE).timers[SUPER_ANTIFIRE_TIMER])
    }

    /** Found on 31-12: the cap also pulled a player down who was already above his maximum. */
    @Test
    fun `healing or a small drain never takes away points above the maximum`() {
        val brewed = Drinker(99, hp = 115, prayer = 103)
        brewed.player.alterLifepoints(20)
        assertEquals(115, brewed.hp, "a shark at 115/99 Hitpoints")
        brewed.player.alterLifepoints(11, 11)
        assertEquals(115, brewed.hp, "a smaller overheal after a brew")
        brewed.player.alterLifepoints(-1)
        assertEquals(114, brewed.hp)
        brewed.drink(PotionType.PRAYER)
        assertEquals(103, brewed.prayer, "a prayer potion at 103/99")
        brewed.player.alterPrayerPoints(-1)
        assertEquals(102, brewed.prayer)
        brewed.player.alterPrayerPoints(-500)
        assertEquals(0, brewed.prayer)
        val low = Drinker(99, hp = 90, prayer = 90)
        low.player.alterLifepoints(20)
        low.player.alterPrayerPoints(20)
        assertEquals(99 to 99, low.hp to low.prayer, "a normal heal still stops at the maximum")
    }

    @Test
    fun `boosted Hitpoints go down one per minute and stop at the maximum`() {
        val d = Drinker(99, hp = 101)
        RestorationRates.regenerateLife(d.player, life = 2, decay = 0)
        assertEquals(101, d.hp, "natural regeneration does nothing above the maximum")
        RestorationRates.regenerateLife(d.player, life = 2, decay = 1)
        assertEquals(100, d.hp)
        repeat(3) { RestorationRates.regenerateLife(d.player, life = 0, decay = 1) }
        assertEquals(99, d.hp)
        d.hp = 90
        RestorationRates.regenerateLife(d.player, life = 2, decay = 1)
        assertEquals(92, d.hp, "2 with the regen bracelet")
        d.hp = 98
        RestorationRates.regenerateLife(d.player, life = 2, decay = 1)
        assertEquals(99, d.hp)
    }
}
