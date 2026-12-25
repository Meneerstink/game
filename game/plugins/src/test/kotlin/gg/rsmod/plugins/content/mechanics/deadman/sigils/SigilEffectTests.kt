package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.api.HitType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * SIGILS-VOLLEDIG (nachtrun 04-12): one test per sigil effect that SigilTests did not reach yet, each against the OSRS Wiki sentence
 * (Deadman: Armageddon/Sigils, register/naslag/wiki-sigils) or the owner's nerf (commit d00270c72, owner 23-11).
 */
class SigilEffectTests {
    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.inventory } returns ItemContainer(mockk<DefinitionSet>(relaxed = true), 28, ContainerStackType.NORMAL)
        every { player.equipment } returns ItemContainer(mockk<DefinitionSet>(relaxed = true), 14, ContainerStackType.NORMAL)
        return player
    }

    private fun with(vararg sigils: Sigil): Player = newPlayer().also { p -> p.attr[Sigils.ATTUNED] = sigils.joinToString(",") { it.number.toString() } }

    private val formula = mockk<CombatFormula>(relaxed = true)

    private fun close(expected: Double, actual: Double, what: String) = assertEquals(expected, actual, 1e-9, what)

    @Test
    fun `S20 barrows - 40 percent more accuracy only with a barrows weapon, against monsters and players`() {
        val p = with(Sigil.BARROWS)
        val def = mockk<ItemDef>(relaxed = true)
        every { def.name } returns "Dharok's greataxe 100"
        every { p.world.definitions.get(ItemDef::class.java, any<Int>()) } returns def
        val npc = mockk<Npc>(relaxed = true)
        close(0.4, SigilCombat.accuracy(p, npc, 0.4, formula), "no weapon: no bonus")
        p.equipment[3] = Item(4718)
        close(SigilCombat.scaleRoll(0.4, 1.40), SigilCombat.accuracy(p, npc, 0.4, formula), "barrows weapon vs npc")
        close(SigilCombat.scaleRoll(0.4, 1.40), SigilCombat.accuracy(p, newPlayer(), 0.4, formula), "barrows weapon vs player")
        every { def.name } returns "Abyssal whip"
        close(0.4, SigilCombat.accuracy(p, npc, 0.4, formula), "another weapon: no bonus")
    }

    @Test
    fun `S29 adroit - plus 1 percent accuracy per missing hitpoint`() {
        val p = with(Sigil.THE_ADROIT)
        every { p.getMaximumLifepoints() } returns 99
        every { p.getCurrentLifepoints() } returns 50
        close(SigilCombat.scaleRoll(0.3, 1.49), SigilCombat.accuracy(p, mockk<Npc>(relaxed = true), 0.3, formula), "49 missing = +49%")
        every { p.getCurrentLifepoints() } returns 99
        close(0.3, SigilCombat.accuracy(p, newPlayer(), 0.3, formula), "full hitpoints: no bonus")
    }

    @Test
    fun `S23 fortification plus 50 and S40 rampart plus 100 on stab slash crush ranged, never magic, no stacking`() {
        val fort = with(Sigil.FORTIFICATION)
        val ramp = with(Sigil.THE_RAMPART, Sigil.FORTIFICATION)
        for (slot in listOf(BonusSlot.DEFENCE_STAB, BonusSlot.DEFENCE_SLASH, BonusSlot.DEFENCE_CRUSH, BonusSlot.DEFENCE_RANGED)) {
            assertEquals(50, SigilCombat.defenceBonus(fort, slot), "$slot fortification")
            assertEquals(100, SigilCombat.defenceBonus(ramp, slot), "$slot rampart wins, not 150")
        }
        assertEquals(0, SigilCombat.defenceBonus(fort, BonusSlot.DEFENCE_MAGIC))
        assertEquals(0, SigilCombat.defenceBonus(ramp, BonusSlot.DEFENCE_MAGIC))
        assertEquals(0, SigilCombat.defenceBonus(newPlayer(), BonusSlot.DEFENCE_STAB))
    }

    @Test
    fun `S38 pious protection - 35 percent less with the right protection prayer, 5 percent more with a wrong one`() {
        val target = with(Sigil.PIOUS_PROTECTION)
        val attacker = newPlayer()
        every { target.prayerIcon } returns 0 // protect from melee
        assertEquals(65.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true))
        every { target.prayerIcon } returns 2 // protect from magic, hit is melee
        assertEquals(105.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true))
        every { target.prayerIcon } returns -1
        assertEquals(100.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true), "no prayer: untouched")
        every { target.prayerIcon } returns 1 // missiles
        assertEquals(65.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.RANGE, true))
        assertEquals(100.0, SigilCombat.modifyDamage(attacker, newPlayer(), 100.0, HitType.RANGE, true), "without the sigil: untouched")
    }

    @Test
    fun `S34 lightbearer - special energy every 15 seconds, 10 with the ring`() {
        assertEquals(25, SigilCombat.specRegenTicks(with(Sigil.THE_LIGHTBEARER), false), "25 ticks = 15 s")
        assertEquals(17, SigilCombat.specRegenTicks(with(Sigil.THE_LIGHTBEARER), true), "17 ticks = ~10 s")
        assertNull(SigilCombat.specRegenTicks(newPlayer(), true))
    }

    @Test
    fun `S09 well fed doubles healing at 30 percent`() {
        val p = with(Sigil.THE_WELL_FED)
        every { p.world.randomDouble() } returnsMany listOf(0.2999, 0.30)
        assertEquals(40, SigilConsumables.wellFed(p, 20))
        assertEquals(20, SigilConsumables.wellFed(p, 20))
        assertEquals(20, SigilConsumables.wellFed(newPlayer(), 20))
    }

    @Test
    fun `S13 food master keeps food at 40 percent with a 6 second cooldown`() {
        val p = with(Sigil.THE_FOOD_MASTER)
        every { p.world.randomDouble() } returns 0.39
        assertTrue(SigilConsumables.keepsFood(p))
        assertFalse(SigilConsumables.keepsFood(p), "cooldown after a save")
        val q = with(Sigil.THE_FOOD_MASTER)
        every { q.world.randomDouble() } returns 0.40
        assertFalse(SigilConsumables.keepsFood(q))
        assertFalse(SigilConsumables.keepsFood(newPlayer()))
    }

    @Test
    fun `S16 potion master keeps a dose at 20 percent with a 6 second cooldown`() {
        val p = with(Sigil.THE_POTION_MASTER)
        every { p.world.randomDouble() } returns 0.19
        assertTrue(SigilConsumables.keepsPotionDose(p))
        assertFalse(SigilConsumables.keepsPotionDose(p), "cooldown after a save")
        val q = with(Sigil.THE_POTION_MASTER)
        every { q.world.randomDouble() } returns 0.20
        assertFalse(SigilConsumables.keepsPotionDose(q))
    }

    @Test
    fun `S22 faith doubles prayer restoration at 40 percent`() {
        val p = with(Sigil.FAITH)
        every { p.world.randomDouble() } returnsMany listOf(0.39, 0.40)
        assertEquals(62, SigilConsumables.faith(p, 31))
        assertEquals(31, SigilConsumables.faith(p, 31))
        assertEquals(31, SigilConsumables.faith(newPlayer(), 31))
    }

    @Test
    fun `S43 storage sends to the bank at 90 percent and S58 remote storage always`() {
        val s = with(Sigil.STORAGE)
        every { s.world.randomDouble() } returnsMany listOf(0.8999, 0.90)
        assertTrue(SigilSkilling.toBank(s))
        assertFalse(SigilSkilling.toBank(s))
        val r = with(Sigil.REMOTE_STORAGE)
        every { r.world.randomDouble() } returns 0.999
        assertTrue(SigilSkilling.toBank(r))
        assertFalse(SigilSkilling.toBank(newPlayer()))
    }

    @Test
    fun `S18 treasure hunter - clues 1_5x as often (owner nerf from 3x)`() {
        assertEquals(1.5, SigilDrops.clueFactor(with(Sigil.THE_TREASURE_HUNTER)))
        assertEquals(1.0, SigilDrops.clueFactor(newPlayer()))
    }

    private fun defs(): DefinitionSet {
        val d = mockk<DefinitionSet>(relaxed = true)
        every { d.get(ItemDef::class.java, any<Int>()) } returns mockk<ItemDef>(relaxed = true)
        return d
    }

    private fun withBank(vararg sigils: Sigil): Player =
        with(*sigils).also { p ->
            val d = defs()
            every { p.world.definitions } returns d
            every { p.inventory } returns ItemContainer(d, 28, ContainerStackType.NORMAL)
            every { p.bank } returns ItemContainer(d, 800, ContainerStackType.STACK)
        }

    @Test
    fun `S32 infernal chef cooks a caught fish at 20 percent, S33 infernal smith smelts a single-ore bar at 20 percent`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val chef = withBank(Sigil.THE_INFERNAL_CHEF)
        every { chef.world.randomDouble() } returnsMany listOf(0.19, 0.20)
        SigilSkilling.give(chef, items.RAW_SHRIMPS)
        SigilSkilling.give(chef, items.RAW_SHRIMPS)
        assertEquals(1, chef.inventory.getItemCount(items.SHRIMPS), "one cooked at once")
        assertEquals(1, chef.inventory.getItemCount(items.RAW_SHRIMPS), "one stays raw")
        val smith = withBank(Sigil.THE_INFERNAL_SMITH)
        every { smith.world.randomDouble() } returns 0.10
        SigilSkilling.give(smith, items.IRON_ORE)
        SigilSkilling.give(smith, items.COPPER_ORE)
        assertEquals(1, smith.inventory.getItemCount(items.IRON_BAR), "iron needs no second ore: smelted")
        assertEquals(1, smith.inventory.getItemCount(items.COPPER_ORE), "copper needs tin: stays ore")
    }

    @Test
    fun `S58 remote storage sends the gathered resource to the bank, S03 harvest doubles it`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val p = withBank(Sigil.REMOTE_STORAGE, Sigil.ENHANCED_HARVEST)
        SigilSkilling.give(p, items.LOGS)
        assertEquals(2, p.bank.getItemCount(items.LOGS), "2x into the bank")
        assertEquals(0, p.inventory.getItemCount(items.LOGS))
    }

    @Test
    fun `S04 exaggeration - every non-combat skill is the OSRS cooking to construction range and gets plus 5`() {
        // 667 skill ids: 7 cooking .. 22 construction = the OSRS non-combat skills; prayer (5) and summoning (23) stay out.
        assertEquals(7..22, Sigils.EXAGGERATED_SKILLS)
        assertEquals(5, Sigils.EXAGGERATION_BOOST)
        val p = newPlayer()
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>(relaxed = true)
        every { p.skills } returns skills
        p.inventory[0] = Item(Sigil.EXAGGERATION.unattunedId)
        assertEquals(Sigils.Result.OK, Sigils.attune(p, 0, true))
        for (skill in 7..22) verify { skills.alterCurrentLevel(skill, 5, 5) }
        verify(exactly = 0) { skills.alterCurrentLevel(5, any(), any()) }
    }

    @Test
    fun `S64 fortune farmer - two more scroll boxes of every tier while attuned (owner choice A)`() {
        assertEquals(2, gg.rsmod.plugins.content.scrolls.ClueContainers.fortuneFarmer(with(Sigil.THE_FORTUNE_FARMER)))
        assertEquals(0, gg.rsmod.plugins.content.scrolls.ClueContainers.fortuneFarmer(newPlayer()))
    }

    private fun runner(energy: Double): Player = newPlayer().also { t ->
        var run = energy
        every { t.runEnergy } answers { run }
        every { t.runEnergy = any() } answers { run = firstArg() }
    }

    @Test
    fun `S54 ruthless ranger - a 10 percent ranged proc drains 15 run energy once, never on magic or a failed roll`() {
        val ranger = with(Sigil.THE_RUTHLESS_RANGER)
        every { ranger.world.randomDouble() } returns 0.05
        val target = runner(50.0)
        SigilDots.onLanded(ranger, target, HitType.RANGE)
        assertEquals(35.0, target.runEnergy, "crippled: 15 run energy drained")
        SigilDots.onLanded(ranger, target, HitType.RANGE)
        assertEquals(35.0, target.runEnergy, "a target suffers one crippling effect at a time")
        val other = runner(50.0)
        SigilDots.onLanded(ranger, other, HitType.MAGIC)
        assertEquals(50.0, other.runEnergy, "magic never cripples")
        every { ranger.world.randomDouble() } returns 0.10
        SigilDots.onLanded(ranger, other, HitType.RANGE)
        assertEquals(50.0, other.runEnergy, "the roll must be below 10 percent")
        SigilDots.onLanded(newPlayer().also { every { it.world.randomDouble() } returns 0.0 }, other, HitType.RANGE)
        assertEquals(50.0, other.runEnergy, "not attuned: nothing")
    }

    @Test
    fun `S52 menacing mage - a 10 percent magic proc curses once at a time, never on ranged`() {
        val mage = with(Sigil.THE_MENACING_MAGE)
        val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
        every { mage.world } returns world
        every { world.randomDouble() } returns 0.0
        val target = newPlayer()
        SigilDots.onLanded(mage, target, HitType.MAGIC)
        SigilDots.onLanded(mage, target, HitType.MAGIC)
        verify(exactly = 1) { world.queue(any()) }
        SigilDots.onLanded(mage, newPlayer(), HitType.RANGE)
        verify(exactly = 1) { world.queue(any()) }
        every { mage.combatLevel } returns 40
        assertEquals(12, SigilCombat.curseDamage(mage), "12 in the 3-50 bracket")
        assertEquals(10, SigilCombat.crippleDamage(mage), "10 in the 3-50 bracket")
        every { mage.combatLevel } returns 100
        assertEquals(18, SigilCombat.curseDamage(mage), "18 over 6 seconds outside the 3-50 bracket")
        assertEquals(15, SigilCombat.crippleDamage(mage), "15 over 6 seconds outside the 3-50 bracket")
    }

    @Test
    fun `S59 woodcraft - an oak log becomes an oak plank for 125 coins in a dangerous area, never guarded or without coins`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val p = withBank(Sigil.WOODCRAFT)
        val coinDef = mockk<ItemDef>(relaxed = true).also { every { it.stackable } returns true }
        val d = p.world.definitions
        every { d.get(ItemDef::class.java, items.COINS_995) } returns coinDef
        io.mockk.mockkObject(gg.rsmod.plugins.content.mechanics.pvp.AreaState)
        try {
            var dangerous = true
            every { gg.rsmod.plugins.content.mechanics.pvp.AreaState.isDangerous(any()) } answers { dangerous }
            p.inventory.add(items.COINS_995, 200)
            assertEquals(200, p.inventory.getItemCount(items.COINS_995), "setup: 200 coins")
            assertTrue(gg.rsmod.plugins.content.mechanics.pvp.AreaState.isDangerous(gg.rsmod.game.model.Tile(3200, 3600)), "setup: dangerous")
            SigilSkilling.give(p, items.OAK_LOGS)
            assertEquals(1, p.inventory.getItemCount(items.OAK_PLANK), "oak log -> oak plank")
            assertEquals(75, p.inventory.getItemCount(items.COINS_995), "125 gp paid")
            SigilSkilling.give(p, items.OAK_LOGS)
            assertEquals(1, p.inventory.getItemCount(items.OAK_LOGS), "75 gp is not enough: the log stays")
            dangerous = false
            p.inventory.add(items.COINS_995, 1000)
            SigilSkilling.give(p, items.LOGS)
            assertEquals(1, p.inventory.getItemCount(items.LOGS), "guarded area: no plank")
        } finally {
            io.mockk.unmockkObject(gg.rsmod.plugins.content.mechanics.pvp.AreaState)
        }
    }

    @Test
    fun `S42 litheness - 2x the agility level as xp per 10 running ticks, never standing still, walking or in a safe zone`() {
        val agility = gg.rsmod.plugins.api.Skills.AGILITY
        val p = with(Sigil.LITHENESS)
        val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
        every { p.world } returns world
        every { world.currentCycle } returns 1000
        every { p.skills.getMaxLevel(agility) } returns 60
        var running = true
        var last = 999
        var safe = false
        every { p.isRunning() } answers { running }
        every { p.lastStepCycle } answers { last }
        val sd = gg.rsmod.plugins.content.mechanics.death.SafeDeath
        io.mockk.mockkObject(sd)
        try {
            every { sd.isSafe(any()) } answers { safe }
            SigilSkilling.lithenessTick(p)
            verify(exactly = 1) { p.addXp(agility, 120.0) }
            assertEquals(SigilSkilling.LITHENESS_TICKS, p.timers[SigilSkilling.LITHENESS_TIMER], "timer re-armed")
            running = false
            SigilSkilling.lithenessTick(p)
            running = true
            last = 900
            SigilSkilling.lithenessTick(p)
            last = 999
            safe = true
            SigilSkilling.lithenessTick(p)
            verify(exactly = 1) { p.addXp(agility, any()) }
        } finally {
            io.mockk.unmockkObject(sd)
        }
        val none = newPlayer()
        every { none.world.currentCycle } returns 1000
        every { none.lastStepCycle } returns 999
        every { none.isRunning() } returns true
        SigilSkilling.lithenessTick(none)
        verify(exactly = 0) { none.addXp(any(), any()) }
    }

    @Test
    fun `S21 devotion - dropped bones are used up by the sigil, other items and players without it are not`() {
        val p = with(Sigil.DEVOTION)
        every { p.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.PRAYER) } returns 1 // plain bones: level 1
        assertTrue(SigilDrops.devotion(p, Item(gg.rsmod.plugins.api.cfg.Items.BONES)))
        assertFalse(SigilDrops.devotion(p, Item(gg.rsmod.plugins.api.cfg.Items.COINS_995, 10)))
        assertFalse(SigilDrops.devotion(newPlayer(), Item(gg.rsmod.plugins.api.cfg.Items.BONES)))
    }

    @Test
    fun `S25 preservation - boosted combat stats never drain while attuned, without it they drop one level per 100 ticks`() {
        val boosted = gg.rsmod.plugins.content.mechanics.restoration.BoostedCombatStats
        val kept = with(Sigil.PRESERVATION).also {
            every { it.skills.getCurrentLevel(any()) } returns 99
            every { it.skills.getMaxLevel(any()) } returns 90
        }
        repeat(250) { boosted.tick(kept) }
        verify(exactly = 0) { kept.skills.alterCurrentLevel(any(), any()) }
        val plain = newPlayer().also {
            every { it.skills.getCurrentLevel(any()) } returns 99
            every { it.skills.getMaxLevel(any()) } returns 90
        }
        repeat(100) { boosted.tick(plain) }
        verify(atLeast = 1) { plain.skills.alterCurrentLevel(gg.rsmod.plugins.api.Skills.ATTACK, -1) }
    }

    @Test
    fun `S28 revoked limitation - a charged revenant bow keeps its wilderness buff against NPCs outside the wilderness, never against players`() {
        val bows = gg.rsmod.plugins.content.items.osrs.RevenantBows
        fun armed(p: Player) = p.also {
            it.equipment[gg.rsmod.plugins.api.EquipmentType.WEAPON.id] = Item(gg.rsmod.plugins.api.cfg.Items.CRAWS_BOW)
            every { it.tile } returns gg.rsmod.game.model.Tile(3222, 3218, 0)
        }
        val npc = mockk<Npc>(relaxed = true)
        assertTrue(bows.wildernessBuff(armed(with(Sigil.REVOKED_LIMITATION)), npc), "sigil: buff outside the wilderness")
        assertFalse(bows.wildernessBuff(armed(newPlayer()), npc), "no sigil: no buff in Lumbridge")
        assertFalse(bows.wildernessBuff(armed(with(Sigil.REVOKED_LIMITATION)), mockk<Player>(relaxed = true)), "never against players")
    }

    @Test
    fun `S66 feral fighter - the waiting swing comes after 1,2 seconds, one charge against a player, two against monsters, 12 seconds`() {
        val delay = gg.rsmod.game.model.timer.ATTACK_DELAY
        val lastAttack = gg.rsmod.plugins.content.items.osrs.GraniteMaul.LAST_ATTACK_CYCLE
        assertEquals(0.20, SigilCombat.FERAL_CHANCE)
        assertEquals(2, SigilCombat.FERAL_SPEED, "1.2 seconds")

        val vsNpc = with(Sigil.THE_FERAL_FIGHTER)
        every { vsNpc.world.currentCycle } returns 100
        vsNpc.attr[lastAttack] = 100
        vsNpc.timers[delay] = 4
        SigilCombat.feralArm(vsNpc, againstPlayer = false)
        assertEquals(2, vsNpc.timers[delay], "the swing that is already waiting (4 ticks) comes after 2 ticks")
        assertEquals(1, SigilCombat.feralCharges(vsNpc), "against monsters one more fast swing after that")

        val late = with(Sigil.THE_FERAL_FIGHTER)
        every { late.world.currentCycle } returns 101
        late.attr[lastAttack] = 100
        late.timers[delay] = 5
        SigilCombat.feralArm(late, againstPlayer = true)
        assertEquals(1, late.timers[delay], "hit landed a tick after the swing: the next swing 2 ticks after that swing")
        assertEquals(0, SigilCombat.feralCharges(late), "against a player only the next attack")

        val idle = with(Sigil.THE_FERAL_FIGHTER)
        every { idle.world.currentCycle } returns 100
        SigilCombat.feralArm(idle, againstPlayer = false)
        assertEquals(2, SigilCombat.feralCharges(idle), "no swing waiting: both charges stay for the next two")
        every { idle.world.currentCycle } returns 100 + SigilCombat.FERAL_WINDOW_TICKS + 1
        assertEquals(0, SigilCombat.feralCharges(idle), "after 12 seconds the charges are gone")
        // Retired 05-12 (owner keuze 3): the effect code stays for the record, the sigil itself only says it was removed.
        assertEquals(Sigils.REMOVED_MESSAGE, SigilTexts.of(Sigil.THE_FERAL_FIGHTER))
    }
}
