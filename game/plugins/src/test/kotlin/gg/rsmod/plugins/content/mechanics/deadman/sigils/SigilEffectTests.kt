package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.World
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.queue.impl.WorldQueueTaskSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.timer.POISON_IMMUNITY
import gg.rsmod.game.model.timer.VENOM_IMMUNITY
import gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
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
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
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
    fun `binding and serpent start the new windows and cooldowns`() {
        val player = with(Sigil.BINDING, Sigil.THE_SERPENT)
        assertTrue(Sigils.activate(player, Sigil.BINDING))
        assertTrue(Sigils.windowLeft(player, Sigil.BINDING) in 11..12)
        assertTrue(Sigils.cooldownLeft(player, Sigil.BINDING) in 59..60)
        assertFalse(Sigils.activate(player, Sigil.BINDING))

        assertTrue(Sigils.activate(player, Sigil.THE_SERPENT))
        SigilEffects.activated(player, Sigil.THE_SERPENT)
        assertTrue(Sigils.windowLeft(player, Sigil.THE_SERPENT) in 119..120)
        assertTrue(Sigils.cooldownLeft(player, Sigil.THE_SERPENT) in 599..600)
        assertEquals(200, player.timers[POISON_IMMUNITY])
        assertEquals(200, player.timers[VENOM_IMMUNITY])
        assertFalse(Sigils.activate(player, Sigil.THE_SERPENT))
    }

    @Test
    fun `binding multiplies the spell accuracy roll by 1_25 against either target once`() {
        for (target in listOf<Pawn>(newPlayer(), mockk<Npc>(relaxed = true))) {
            val player = with(Sigil.BINDING)
            player.attr[Combat.CASTING_SPELL] = CombatSpell.ENTANGLE
            assertTrue(Sigils.activate(player, Sigil.BINDING))
            close(0.22, SigilCombat.accuracy(player, target, 0.20, MagicCombatFormula), "binding roll")
            close(0.20, SigilCombat.accuracy(player, target, 0.20, MagicCombatFormula), "spent")
            assertFalse(Sigils.activate(player, Sigil.BINDING))
        }
    }

    @Test
    fun `examine uses the Inspect values on both item forms including retired ones`() {
        val definitions = mockk<DefinitionSet>()
        for (sigil in Sigil.values()) {
            for (id in listOf(sigil.unattunedId, sigil.attunedId)) {
                val definition = ItemDef(id).apply { examine = "Old season description." }
                every { definitions.getNullable(ItemDef::class.java, id) } returns definition
            }
        }
        SigilTexts.applyExamines(definitions)
        for (sigil in Sigil.values()) {
            assertEquals(SigilTexts.of(sigil), definitions.getNullable(ItemDef::class.java, sigil.unattunedId)?.examine)
            assertEquals(SigilTexts.of(sigil), definitions.getNullable(ItemDef::class.java, sigil.attunedId)?.examine)
        }
    }

    @Test
    fun `porcupine retaliates for one against a player and two against a monster`() {
        val wearer = with(Sigil.THE_PORCUPINE)
        val player = newPlayer()
        val monster = mockk<Npc>(relaxed = true)
        every { player.isAlive() } returns true
        every { monster.isAlive() } returns true
        val landed = Hit.Builder().addHit(10, HitType.MELEE.id).build()
        assertTrue(Sigils.activate(wearer, Sigil.THE_PORCUPINE))

        SigilCombat.afterHit(player, wearer, landed, HitType.MELEE, true)
        SigilCombat.afterHit(monster, wearer, landed, HitType.MELEE, true)
        verify(exactly = 1) { player.addHit(match { it.hitmarks.single().damage == 1 }) }
        verify(exactly = 1) { monster.addHit(match { it.hitmarks.single().damage == 2 }) }
    }

    @Test
    fun `onslaught limits player and monster targets for both splash caps`() {
        val player = with(Sigil.ONSLAUGHT)
        val targets = listOf<Pawn>(newPlayer(), mockk<Npc>(relaxed = true))
        // Ancient Magicks, chinchompas on players, chinchompas on monsters, black chinchompas on players and on monsters.
        for ((normalCap, monsters) in listOf(9 to 11, 11 to 11, 10 to 11, 12 to 12)) {
            assertEquals(listOf(normalCap, monsters), targets.map { SigilCombat.onslaughtCap(player, it, normalCap) })
            assertEquals(listOf(normalCap, normalCap), targets.map { SigilCombat.onslaughtCap(newPlayer(), it, normalCap) })
        }
    }

    @Test
    fun `resilience gives threefold regeneration and sustenance saves at 10 percent`() {
        val player = with(Sigil.RESILIENCE, Sigil.SUSTENANCE)
        every { player.world.definitions.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers { gg.rsmod.game.fs.def.VarbitDef(secondArg()) }
        assertEquals(33, RestorationRates.lifeCycle(player))
        val plain = newPlayer()
        every { plain.world.definitions.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers { gg.rsmod.game.fs.def.VarbitDef(secondArg()) }
        assertEquals(100, RestorationRates.lifeCycle(plain))
        every { player.world.randomDouble() } returnsMany listOf(0.0999, 0.10)
        assertTrue(SigilConsumables.keepsSecondary(player))
        assertFalse(SigilConsumables.keepsSecondary(player))
        assertFalse(SigilConsumables.keepsSecondary(newPlayer()))
    }

    @Test
    fun `S20 barrows - matchup accuracy only with a barrows weapon, against monsters and players`() {
        val p = with(Sigil.BARROWS)
        val def = mockk<ItemDef>(relaxed = true)
        every { def.name } returns "Dharok's greataxe 100"
        every { p.world.definitions.get(ItemDef::class.java, any<Int>()) } returns def
        val npc = mockk<Npc>(relaxed = true)
        close(0.4, SigilCombat.accuracy(p, npc, 0.4, formula), "no weapon: no bonus")
        p.equipment[3] = Item(4718)
        close(SigilCombat.scaleRoll(0.4, 1.06), SigilCombat.accuracy(p, npc, 0.4, formula), "barrows weapon vs npc")
        close(SigilCombat.scaleRoll(0.4, 1.03), SigilCombat.accuracy(p, newPlayer(), 0.4, formula), "barrows weapon vs player")
        every { def.name } returns "Abyssal whip"
        close(0.4, SigilCombat.accuracy(p, npc, 0.4, formula), "another weapon: no bonus")
    }

    @Test
    fun `S29 adroit - plus 1 percent per missing Hitpoint with separate matchup caps`() {
        val p = with(Sigil.THE_ADROIT)
        every { p.getMaximumLifepoints() } returns 99
        every { p.getCurrentLifepoints() } returns 50
        close(SigilCombat.scaleRoll(0.3, 1.10), SigilCombat.accuracy(p, mockk<Npc>(relaxed = true), 0.3, formula), "PvM cap")
        close(SigilCombat.scaleRoll(0.3, 1.05), SigilCombat.accuracy(p, newPlayer(), 0.3, formula), "PvP cap")
        every { p.getCurrentLifepoints() } returns 97
        close(SigilCombat.scaleRoll(0.3, 1.02), SigilCombat.accuracy(p, newPlayer(), 0.3, formula), "uncapped at two missing")
        every { p.getCurrentLifepoints() } returns 99
        close(0.3, SigilCombat.accuracy(p, newPlayer(), 0.3, formula), "full hitpoints: no bonus")
    }

    @Test
    fun `S23 fortification plus 15 and S40 rampart plus 50 on stab slash crush ranged, never magic, no stacking`() {
        val fort = with(Sigil.FORTIFICATION)
        val ramp = with(Sigil.THE_RAMPART, Sigil.FORTIFICATION)
        for (slot in listOf(BonusSlot.DEFENCE_STAB, BonusSlot.DEFENCE_SLASH, BonusSlot.DEFENCE_CRUSH, BonusSlot.DEFENCE_RANGED)) {
            assertEquals(10, SigilCombat.defenceBonus(fort, slot), "$slot fortification")
            assertEquals(20, SigilCombat.defenceBonus(ramp, slot), "$slot rampart wins")
        }
        assertEquals(0, SigilCombat.defenceBonus(fort, BonusSlot.DEFENCE_MAGIC))
        assertEquals(0, SigilCombat.defenceBonus(ramp, BonusSlot.DEFENCE_MAGIC))
        assertEquals(0, SigilCombat.defenceBonus(newPlayer(), BonusSlot.DEFENCE_STAB))
    }

    @Test
    fun `S38 pious protection - uses attacker type with the right protection prayer and adds 10 percent for the wrong one`() {
        val target = with(Sigil.PIOUS_PROTECTION)
        val attacker = newPlayer()
        every { target.prayerIcon } returns 0 // protect from melee
        assertEquals(97.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true))
        val npc = mockk<Npc>(relaxed = true)
        assertEquals(94.0, SigilCombat.modifyDamage(npc, target, 100.0, HitType.MELEE, true))
        assertEquals(94, SigilCombat.directHit(target, npc, 100, HitType.MELEE))
        every { target.prayerIcon } returns 2 // protect from magic, hit is melee
        assertEquals(110.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true))
        assertEquals(110.0, SigilCombat.modifyDamage(npc, target, 100.0, HitType.MELEE, true))
        every { target.prayerIcon } returns -1
        assertEquals(100.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.MELEE, true), "no prayer: untouched")
        every { target.prayerIcon } returns 1 // missiles
        assertEquals(97.0, SigilCombat.modifyDamage(attacker, target, 100.0, HitType.RANGE, true))
        assertEquals(100.0, SigilCombat.modifyDamage(attacker, newPlayer(), 100.0, HitType.RANGE, true), "without the sigil: untouched")
    }

    @Test
    fun `S34 lightbearer grants 10 energy per 20 seconds and the ring takes precedence`() {
        val regen = gg.rsmod.plugins.content.inter.attack.SpecialEnergyRegen
        val player = with(Sigil.THE_LIGHTBEARER)
        val cycles = List(3) { regen.nextInterval(player, false) }
        assertEquals(listOf(45, 45, 45), cycles)
        assertEquals(135, cycles.sum())
        assertEquals(50, regen.nextInterval(newPlayer(), false))
        for (person in listOf(player, newPlayer())) {
            repeat(3) {
                val ticks = regen.nextInterval(person, true)
                assertEquals(25, ticks)
                assertEquals(25, regen.displayInterval(person, true))
                assertEquals(70, regen.onTimer(person.timers, 60, true, ticks))
            }
        }
    }

    @Test
    fun `S09 well fed doubles healing at 15 percent`() {
        val p = with(Sigil.THE_WELL_FED)
        every { p.world.randomDouble() } returnsMany listOf(0.0999, 0.10)
        assertEquals(40, SigilConsumables.wellFed(p, 20))
        assertEquals(20, SigilConsumables.wellFed(p, 20))
        assertEquals(20, SigilConsumables.wellFed(newPlayer(), 20))
    }

    @Test
    fun `S13 food master keeps food at 10 percent with a 6 second cooldown`() {
        val p = with(Sigil.THE_FOOD_MASTER)
        every { p.world.randomDouble() } returns 0.0999
        assertTrue(SigilConsumables.keepsFood(p))
        assertFalse(SigilConsumables.keepsFood(p), "cooldown after a save")
        val q = with(Sigil.THE_FOOD_MASTER)
        every { q.world.randomDouble() } returns 0.101
        assertFalse(SigilConsumables.keepsFood(q))
        assertFalse(SigilConsumables.keepsFood(newPlayer()))
    }

    @Test
    fun `well fed and food master use the existing outgoing and incoming PvP combat windows`() {
        val player = with(Sigil.THE_WELL_FED, Sigil.THE_FOOD_MASTER)
        val gate = gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
        val autocast = gg.rsmod.plugins.content.combat.magic.Autocast
        every { player.world.randomDouble() } returns 0.0
        every { player.world.currentCycle } returns 100
        player.attr[autocast.LAST_PLAYER_ATTACK_CYCLE] = 100
        assertEquals(20, SigilConsumables.wellFed(player, 20))
        assertFalse(SigilConsumables.keepsFood(player))
        player.attr.remove(autocast.LAST_PLAYER_ATTACK_CYCLE)
        val timer = gg.rsmod.game.model.timer.TELEPORT_COMBAT_TIMER
        val lastHit = gg.rsmod.game.model.attr.LAST_HIT_BY_ATTR
        player.timers[timer] = 10
        val attacker = newPlayer()
        player.attr[lastHit] = java.lang.ref.WeakReference(attacker)
        assertTrue(gate.recentlyHitByPlayer(player))
        assertEquals(20, SigilConsumables.wellFed(player, 20))
        assertFalse(SigilConsumables.keepsFood(player))
        val monster = mockk<Npc>(relaxed = true)
        player.attr[lastHit] = java.lang.ref.WeakReference(monster)
        assertEquals(40, SigilConsumables.wellFed(player, 20))
        assertTrue(SigilConsumables.keepsFood(player))
    }

    @Test
    fun `S16 potion master keeps a dose at 5 percent with a 6 second cooldown`() {
        val p = with(Sigil.THE_POTION_MASTER)
        every { p.world.randomDouble() } returns 0.0499
        assertTrue(SigilConsumables.keepsPotionDose(p))
        assertFalse(SigilConsumables.keepsPotionDose(p), "cooldown after a save")
        val q = with(Sigil.THE_POTION_MASTER)
        every { q.world.randomDouble() } returns 0.05
        assertFalse(SigilConsumables.keepsPotionDose(q))
    }

    @Test
    fun `S22 faith doubles prayer restoration at 15 percent`() {
        val p = with(Sigil.FAITH)
        every { p.world.randomDouble() } returnsMany listOf(0.0799, 0.08)
        assertEquals(62, SigilConsumables.faith(p, 31))
        assertEquals(31, SigilConsumables.faith(p, 31))
        assertEquals(31, SigilConsumables.faith(newPlayer(), 31))
    }

    @Test
    fun `S43 storage and S58 remote storage never take effect from a legacy save`() {
        val player = withBank(Sigil.STORAGE, Sigil.REMOTE_STORAGE)
        assertFalse(Sigils.effective(player, Sigil.STORAGE))
        assertFalse(Sigils.effective(player, Sigil.REMOTE_STORAGE))
        val logs = gg.rsmod.plugins.api.cfg.Items.LOGS
        SigilSkilling.give(player, logs)
        assertEquals(1, player.inventory.getItemCount(logs))
        assertEquals(0, player.bank.getItemCount(logs))
    }

    @Test
    fun `S18 treasure hunter - clues 1_25x as often`() {
        assertEquals(1.1, SigilDrops.clueFactor(with(Sigil.THE_TREASURE_HUNTER)))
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
    fun `S32 infernal chef cooks a caught fish at 10 percent with the level for it, S33 infernal smith smelts a single-ore bar at 10 percent`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val chef = withBank(Sigil.THE_INFERNAL_CHEF)
        val cooking = gg.rsmod.plugins.api.Skills.COOKING
        every { chef.world.randomDouble() } returns 0.0
        every { chef.skills.getCurrentLevel(cooking) } returns 79
        SigilSkilling.give(chef, items.RAW_SHARK)
        assertEquals(1, chef.inventory.getItemCount(items.RAW_SHARK), "Cooking 80 for a shark (owner 2026-12-30)")
        every { chef.world.randomDouble() } returnsMany listOf(0.09, 0.10)
        SigilSkilling.give(chef, items.RAW_SHRIMPS)
        SigilSkilling.give(chef, items.RAW_SHRIMPS)
        assertEquals(1, chef.inventory.getItemCount(items.SHRIMPS), "one cooked at once")
        assertEquals(1, chef.inventory.getItemCount(items.RAW_SHRIMPS), "one stays raw")
        val smith = withBank(Sigil.THE_INFERNAL_SMITH)
        val smithing = gg.rsmod.plugins.api.Skills.SMITHING
        every { smith.world.randomDouble() } returns 0.09999
        every { smith.skills.getCurrentLevel(smithing) } returns 14
        SigilSkilling.give(smith, items.IRON_ORE)
        assertEquals(0, smith.inventory.getItemCount(items.IRON_BAR))
        every { smith.skills.getCurrentLevel(smithing) } returns 15
        SigilSkilling.give(smith, items.IRON_ORE)
        SigilSkilling.give(smith, items.COPPER_ORE)
        assertEquals(1, smith.inventory.getItemCount(items.IRON_BAR), "iron needs no second ore: smelted")
        assertEquals(1, smith.inventory.getItemCount(items.COPPER_ORE), "copper needs tin: stays ore")
        every { smith.world.randomDouble() } returns 0.10
        SigilSkilling.give(smith, items.IRON_ORE)
        assertEquals(1, smith.inventory.getItemCount(items.IRON_BAR))
        assertEquals(2, smith.inventory.getItemCount(items.IRON_ORE))
    }

    @Test
    fun `S03 enhanced harvest rolls once per resource and delivers extras to the inventory`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val p = withBank(Sigil.REMOTE_STORAGE, Sigil.ENHANCED_HARVEST)
        every { p.world.randomDouble() } returnsMany listOf(0.14999, 0.15)
        SigilSkilling.give(p, items.LOGS)
        SigilSkilling.give(p, items.LOGS)
        assertEquals(0, p.bank.getItemCount(items.LOGS))
        assertEquals(3, p.inventory.getItemCount(items.LOGS))
    }

    @Test
    fun `S04 exaggeration - non-combat skills from Cooking to Construction get plus 2`() {
        // 667 skill ids: 7 cooking .. 22 construction = the OSRS non-combat skills; prayer (5) and summoning (23) stay out.
        assertEquals(7..22, Sigils.EXAGGERATED_SKILLS)
        assertEquals(2, SigilBalance.EXAGGERATION_BOOST)
        val p = newPlayer()
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>(relaxed = true)
        every { p.skills } returns skills
        p.inventory[0] = Item(Sigil.EXAGGERATION.unattunedId)
        assertEquals(Sigils.Result.OK, Sigils.attune(p, 0, true))
        for (skill in 7..22) verify { skills.alterCurrentLevel(skill, 2, 2) }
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
        assertEquals(45.0, target.runEnergy, "crippled: 5 run energy drained")
        SigilDots.onLanded(ranger, target, HitType.RANGE)
        assertEquals(45.0, target.runEnergy, "a target suffers one crippling effect at a time")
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

        val npc = mockk<Npc>(relaxed = true)
        val emptyRunner = runner(0.0)
        every { mage.combatLevel } returns 40
        assertEquals(2, SigilBalance.MENACING_DAMAGE.against(target))
        assertEquals(4, SigilBalance.MENACING_DAMAGE.against(npc))
        assertEquals(2, SigilBalance.RUTHLESS_DAMAGE.against(emptyRunner))
        assertEquals(4, SigilBalance.RUTHLESS_DAMAGE.against(npc))
    }

    @Test
    fun `damage over time queues the new totals even against a player with no run energy`() {
        for ((sigil, style) in listOf(Sigil.THE_MENACING_MAGE to HitType.MAGIC, Sigil.THE_RUTHLESS_RANGER to HitType.RANGE)) {
            for ((target, expected) in listOf(runner(0.0) to 2, mockk<Npc>(relaxed = true) to 4)) {
                val attacker = with(sigil)
                val world = mockk<World>(relaxed = true)
                val queues = WorldQueueTaskSet()
                val hits = mutableListOf<Hit>()
                every { attacker.world } returns world
                every { world.randomDouble() } returns 0.0
                every { target.attr } returns AttributeMap()
                if (target is Player) every { target.isOnline } returns true
                every { target.addHit(capture(hits)) } returns Unit
                every { world.queue(any()) } answers {
                    queues.queue(world, Dispatchers.Unconfined, TaskPriority.STANDARD, firstArg<suspend QueueTask.(CoroutineScope) -> Unit>())
                }

                SigilDots.onLanded(attacker, target, style)
                SigilDots.onLanded(attacker, target, style)
                repeat(9) { queues.cycle() }
                assertTrue(hits.sumOf { it.hitmarks.single().damage } < expected)
                repeat(2) { queues.cycle() }
                assertEquals(expected, hits.sumOf { it.hitmarks.single().damage }, "$sigil vs ${target.javaClass.simpleName}")
            }
        }
    }

    @Test
    fun `S59 woodcraft - an oak log becomes an oak plank for 250 coins in a dangerous area, never guarded or without coins`() {
        val items = gg.rsmod.plugins.api.cfg.Items
        val p = withBank(Sigil.WOODCRAFT)
        val coinDef = mockk<ItemDef>(relaxed = true).also { every { it.stackable } returns true }
        val d = p.world.definitions
        every { d.get(ItemDef::class.java, items.COINS_995) } returns coinDef
        io.mockk.mockkObject(gg.rsmod.plugins.content.mechanics.pvp.AreaState)
        try {
            var dangerous = true
            every { gg.rsmod.plugins.content.mechanics.pvp.AreaState.isDangerous(any()) } answers { dangerous }
            p.inventory.add(items.COINS_995, 325)
            assertEquals(325, p.inventory.getItemCount(items.COINS_995), "setup: 325 coins")
            assertTrue(gg.rsmod.plugins.content.mechanics.pvp.AreaState.isDangerous(gg.rsmod.game.model.Tile(3200, 3600)), "setup: dangerous")
            SigilSkilling.give(p, items.OAK_LOGS)
            assertEquals(1, p.inventory.getItemCount(items.OAK_PLANK), "oak log -> oak plank")
            assertEquals(75, p.inventory.getItemCount(items.COINS_995), "250 gp paid")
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
            verify(exactly = 1) { p.addXp(agility, 30.0) }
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
        verify { p.addXp(gg.rsmod.plugins.api.Skills.PRAYER, 5.625, modifiers = true, disableBonusExperience = false) }
        assertFalse(SigilDrops.devotion(p, Item(gg.rsmod.plugins.api.cfg.Items.COINS_995, 10)))
        assertFalse(SigilDrops.devotion(newPlayer(), Item(gg.rsmod.plugins.api.cfg.Items.BONES)))
    }

    @Test
    fun `S25 preservation - combat and other skill boosts drop a level per 150 ticks`() {
        val boosted = gg.rsmod.plugins.content.mechanics.restoration.BoostedCombatStats
        val kept = with(Sigil.PRESERVATION).also {
            every { it.skills.getCurrentLevel(any()) } returns 99
            every { it.skills.getMaxLevel(any()) } returns 90
        }

        // The skill set itself: a chained verify would count every read of `player.skills` too.
        val keptSkills = kept.skills
        repeat(149) { boosted.tick(kept) }
        verify(exactly = 0) { keptSkills.alterCurrentLevel(any(), any()) }
        boosted.tick(kept)
        verify(exactly = 1) { keptSkills.alterCurrentLevel(gg.rsmod.plugins.api.Skills.ATTACK, -1) }
        val rates = gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
        repeat(14) { assertEquals(0, rates.boostedDue(kept)) }
        assertEquals(1, rates.boostedDue(kept))
        val plain = newPlayer().also {
            every { it.skills.getCurrentLevel(any()) } returns 99
            every { it.skills.getMaxLevel(any()) } returns 90
        }
        repeat(100) { boosted.tick(plain) }
        verify(atLeast = 1) { plain.skills.alterCurrentLevel(gg.rsmod.plugins.api.Skills.ATTACK, -1) }
    }

    @Test
    fun `S28 revoked limitation gives charged revenant weapons 5 percent outside and 50 percent inside against monsters`() {
        val weapons = gg.rsmod.plugins.content.items.osrs.RevenantWeapons
        val npc = mockk<Npc>(relaxed = true)
        val weaponSlot = gg.rsmod.plugins.api.EquipmentType.WEAPON.id
        val player = with(Sigil.REVOKED_LIMITATION)
        var tile = gg.rsmod.game.model.Tile(3222, 3218, 0)
        every { player.tile } answers { tile }
        player.equipment[weaponSlot] = Item(gg.rsmod.plugins.api.cfg.Items.VIGGORAS_CHAINMACE)
        assertEquals(1.0, weapons.damageAndAccuracyFactor(player, npc), "requires charges")
        player.equipment[weaponSlot] = weapons.withEther(player.equipment[weaponSlot]!!, 100)
        assertEquals(1.05, weapons.damageAndAccuracyFactor(player, npc))
        assertEquals(1.0, weapons.damageAndAccuracyFactor(player, newPlayer()))
        tile = gg.rsmod.game.model.Tile(3200, 3600, 0)
        assertEquals(1.5, weapons.damageAndAccuracyFactor(player, npc))
        assertEquals(1.0, weapons.damageAndAccuracyFactor(player, newPlayer()))
        player.attr.remove(Sigils.ATTUNED)
        assertEquals(1.5, weapons.damageAndAccuracyFactor(player, npc))
        tile = gg.rsmod.game.model.Tile(3222, 3218, 0)
        assertEquals(1.0, weapons.damageAndAccuracyFactor(player, npc))

        // The revenant bows go by the same rule, through their own object.
        val bows = gg.rsmod.plugins.content.items.osrs.RevenantBows
        val archer = with(Sigil.REVOKED_LIMITATION)
        every { archer.tile } answers { tile }
        archer.equipment[weaponSlot] = Item(gg.rsmod.plugins.api.cfg.Items.CRAWS_BOW)
        assertEquals(1.0, bows.damageAndAccuracyFactor(archer, npc), "requires charges")
        archer.equipment[weaponSlot] = weapons.withEther(archer.equipment[weaponSlot]!!, 100)
        assertEquals(1.05, bows.damageAndAccuracyFactor(archer, npc))
        tile = gg.rsmod.game.model.Tile(3200, 3600, 0)
        assertEquals(1.5, bows.damageAndAccuracyFactor(archer, npc))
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
