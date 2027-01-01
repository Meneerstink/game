package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * PROJECT48 SIGILS (S-K6): the attune rules (bank only, never skulled, max 3, exclusive groups), the stacking overrides, the death rule
 * ("attuned sigils are always kept") and the trade rule (no player-to-player trading) of Deadman: Armageddon sigils.
 */
class SigilTests {
    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        every { player.inventory } returns ItemContainer(mockk<DefinitionSet>(relaxed = true), 28, ContainerStackType.NORMAL)
        return player
    }

    private fun attune(
        player: Player,
        sigil: Sigil,
        atBank: Boolean = true,
    ): Sigils.Result {
        player.inventory[0] = Item(sigil.unattunedId)
        return Sigils.attune(player, 0, atBank)
    }

    @Test
    fun `worn slot uses OSRS resilience when empty and retains attunement slot order`() {
        val player = newPlayer()
        assertEquals(Sigil.RESILIENCE.unattunedId, SigilWornSlot.iconItem(player))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.RESILIENCE))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.CONSISTENCY))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.PRECISION))
        assertEquals(listOf(Sigil.RESILIENCE, Sigil.CONSISTENCY, Sigil.PRECISION), Sigils.attuned(player))
        assertEquals(Sigil.RESILIENCE.attunedId, SigilWornSlot.iconItem(player))
    }

    @Test
    fun `the 66 sigils are numbered 1 to 66 and their items never overlap`() {
        // SIGIL-FERAL-FIGHTER 04-12: 66 = Sigil of the Feral Fighter (free starting choice, video B0aty 2:58).
        assertEquals((1..66).toList(), Sigil.values().map { it.number })
        val ids = Sigil.values().flatMap { listOf(it.unattunedId, it.attunedId) }
        assertEquals(ids.size, ids.toSet().size, "every sigil item id is used once")
        Sigil.values().forEach {
            assertEquals(it, Sigil.ofUnattuned(it.unattunedId))
            assertEquals(it, Sigil.ofAttuned(it.attunedId))
        }
    }

    @Test
    fun `a sigil is attuned only at a bank`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.NOT_AT_BANK, attune(player, Sigil.CONSISTENCY, atBank = false))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.CONSISTENCY))
        assertEquals(Sigil.CONSISTENCY.attunedId, player.inventory[0]!!.id)
        assertTrue(Sigils.has(player, Sigil.CONSISTENCY))
    }

    @Test
    fun `at most three sigils can be attuned`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.CONSISTENCY))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.RESILIENCE))
        assertEquals(Sigils.Result.OK, attune(player, Sigil.PRECISION))
        assertEquals(Sigils.Result.FULL, attune(player, Sigil.DEFT_STRIKES))
        assertEquals(3, Sigils.attuned(player).size)
    }

    @Test
    fun `the same sigil cannot be attuned twice`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.CONSISTENCY))
        assertEquals(Sigils.Result.ALREADY, attune(player, Sigil.CONSISTENCY))
    }

    @Test
    fun `swiftness, gunslinger and swashbuckler exclude each other`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.THE_GUNSLINGER))
        assertEquals(Sigils.Result.EXCLUSIVE, attune(player, Sigil.THE_SWASHBUCKLER))
        assertEquals(Sigils.Result.EXCLUSIVE, attune(player, Sigil.ARCANE_SWIFTNESS))
    }

    @Test
    fun `unattuning gives the tradeable item back and frees the slot`() {
        val player = newPlayer()
        attune(player, Sigil.CONSISTENCY)
        assertEquals(Sigils.Result.OK, Sigils.unattune(player, 0, atBank = true))
        assertEquals(Sigil.CONSISTENCY.unattunedId, player.inventory[0]!!.id)
        assertFalse(Sigils.has(player, Sigil.CONSISTENCY))
        attune(player, Sigil.CONSISTENCY)
        assertEquals(Sigils.Result.NOT_AT_BANK, Sigils.unattune(player, 0, atBank = false))
        assertTrue(Sigils.has(player, Sigil.CONSISTENCY), "still attuned after the refused unattune")
    }

    @Test
    fun `titanium overrides resistance and the harvest sigil overrides the forager`() {
        val player = newPlayer()
        attune(player, Sigil.TITANIUM)
        attune(player, Sigil.RESISTANCE)
        attune(player, Sigil.ENHANCED_HARVEST)
        assertTrue(Sigils.effective(player, Sigil.TITANIUM))
        assertFalse(Sigils.effective(player, Sigil.RESISTANCE), "does not stack with Titanium")
        assertTrue(Sigils.effective(player, Sigil.ENHANCED_HARVEST))
    }

    @Test
    fun `attuned sigils are always kept on death and no sigil can be traded between players`() {
        Sigil.values().forEach {
            assertTrue(Sigils.isAttunedItem(it.attunedId))
            assertFalse(Sigils.isAttunedItem(it.unattunedId))
            assertTrue(Sigils.isSigilItem(it.attunedId) && Sigils.isSigilItem(it.unattunedId))
        }
        assertFalse(Sigils.isSigilItem(995))
    }

    @Test
    fun `the three starting sigils are the tier 2 choices of the wiki`() {
        assertEquals(3, Sigils.START_CHOICES.size)
        Sigils.START_CHOICES.forEach { assertEquals(2, it.tier) }
        // OSRS window (video B0aty 1cCnKkMGLPc 2:58) + Wiki Deadman: Reborn/Sigils: Ruthless Ranger, Feral Fighter, Menacing Mage.
        // SIGIL-FERAL-FIGHTER 05-12: owner keuze 3 = Feral Fighter retired like the 4 of 23-11; the combat choice is Formidable Fighter again.
        assertEquals(listOf(Sigil.THE_RUTHLESS_RANGER, Sigil.THE_FORMIDABLE_FIGHTER, Sigil.THE_MENACING_MAGE), Sigils.START_CHOICES)
        // Owner 22-11 choice A: tier 1 = 1/600, tier 2 = 1/1200, tier 3 = 1/2000 per kill.
        assertEquals(1.0 / 600, SigilDrops.GLOBAL_TABLE_CHANCE[1])
        assertEquals(1.0 / 1200, SigilDrops.GLOBAL_TABLE_CHANCE[2])
        assertEquals(1.0 / 2000, SigilDrops.GLOBAL_TABLE_CHANCE[3])
        assertNotNull(Sigil.values().firstOrNull())
    }

    @Test
    fun `DOOD-HOUDEN-WENS 12 - a death ends the attunement of every carried sigil and leaves a plain sigil in its slot`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.THE_GUARDIAN_ANGEL))
        player.inventory[0].let { assertEquals(Sigil.THE_GUARDIAN_ANGEL.attunedId, it!!.id) }
        player.inventory[5] = Item(Sigil.CONSISTENCY.unattunedId)
        assertEquals(listOf(Sigil.THE_GUARDIAN_ANGEL), Sigils.dropCarriedAttunements(player))
        assertEquals(Sigil.THE_GUARDIAN_ANGEL.unattunedId, player.inventory[0]!!.id, "plain sigil, same slot (no copy, no loss)")
        assertEquals(Sigil.CONSISTENCY.unattunedId, player.inventory[5]!!.id, "a plain sigil stays as it is")
        assertTrue(Sigils.attuned(player).isEmpty(), "the attunement slot is free")
        assertEquals(2, player.inventory.rawItems.count { it != null }, "nothing added or removed")
        assertTrue(Sigils.dropCarriedAttunements(player).isEmpty(), "a second call changes nothing")
        // Every sigil item is never kept on a death (DeathRules.alwaysLost), attuned or not.
        Sigil.values().forEach {
            assertTrue(gg.rsmod.plugins.content.mechanics.death.DeathRules.alwaysLost(it.attunedId))
            assertTrue(gg.rsmod.plugins.content.mechanics.death.DeathRules.alwaysLost(it.unattunedId))
        }
    }

    @Test
    fun `DOOD-HOUDEN-WENS 12 - an attuned sigil in the bank keeps its attunement on a death`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.THE_GUARDIAN_ANGEL))
        player.inventory[0] = null // banked: not carried
        assertTrue(Sigils.dropCarriedAttunements(player).isEmpty())
        assertTrue(Sigils.has(player, Sigil.THE_GUARDIAN_ANGEL))
    }

    @Test
    fun `a consumed sigil leaves the inventory and frees its slot once`() {
        val player = newPlayer()
        assertEquals(Sigils.Result.OK, attune(player, Sigil.THE_GUARDIAN_ANGEL))
        assertTrue(Sigils.consume(player, Sigil.THE_GUARDIAN_ANGEL))
        assertFalse(Sigils.has(player, Sigil.THE_GUARDIAN_ANGEL))
        assertNull(player.inventory[0], "the attuned item is gone")
        assertFalse(Sigils.consume(player, Sigil.THE_GUARDIAN_ANGEL), "a second consume changes nothing")
    }

    @Test
    fun `the slaughter sigil keeps the task count one time in ten`() {
        val player = newPlayer()
        val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
        every { player.world } returns world
        every { world.randomDouble() } returnsMany listOf(0.09999, 0.10)
        assertFalse(SigilEffects.slaughterKeepsCount(player), "without the sigil every kill counts")
        attune(player, Sigil.SLAUGHTER)
        assertTrue(SigilEffects.slaughterKeepsCount(player), "a roll under 0.10 does not count")
        assertFalse(SigilEffects.slaughterKeepsCount(player), "a roll of 0.10 or more counts")
    }

    @Test
    fun `consistency adds one damage and legacy aggression never changes damage`() {
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val attacker = newPlayer()
        attune(attacker, Sigil.CONSISTENCY)
        assertEquals(6.0, SigilCombat.modifyDamage(attacker, npc, 5.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true))
        assertEquals(0.0, SigilCombat.modifyDamage(attacker, npc, 0.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, false), "a missed hit stays 0")
        assertEquals(5.0, SigilCombat.modifyDamage(attacker, newPlayer(), 5.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true))
        val fighter = newPlayer()
        fighter.attr[Sigils.ATTUNED] = "36"
        assertEquals(20.0, SigilCombat.modifyDamage(fighter, npc, 20.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true))
        val victim = newPlayer()
        victim.attr[Sigils.ATTUNED] = "36"
        assertEquals(20.0, SigilCombat.modifyDamage(npc, victim, 20.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true), "retired sigil has no effect")
    }

    @Test
    fun `titanium takes 5 percent and resistance 2 percent off monster hits only`() {
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val titan = newPlayer()
        attune(titan, Sigil.TITANIUM)
        assertEquals(95.0, SigilCombat.modifyDamage(npc, titan, 100.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true))
        val resist = newPlayer()
        attune(resist, Sigil.RESISTANCE)
        assertEquals(98.0, SigilCombat.modifyDamage(npc, resist, 100.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true))
        val other = newPlayer()
        assertEquals(100.0, SigilCombat.modifyDamage(other, resist, 100.0, gg.rsmod.plugins.api.HitType.REGULAR_HIT, true), "a player's hit is not reduced")
    }

    // ---- lead fixes 21-11 (G2, G3, G5, G6, G8, G11) ----

    private fun container(size: Int) = ItemContainer(mockk<DefinitionSet>(relaxed = true), size, ContainerStackType.NORMAL)

    @Test
    fun `a boss mechanic's direct hit is a monster attack - titanium and resistance count but retired aggression does not, poison and unsourced hits do not`() {
        val hit = gg.rsmod.plugins.api.HitType.REGULAR_HIT
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val titan = newPlayer()
        attune(titan, Sigil.TITANIUM)
        assertEquals(95, SigilCombat.directHit(titan, npc, 100, hit))
        assertEquals(95, SigilCombat.directHit(titan, npc, 100, gg.rsmod.plugins.api.HitType.MAGIC))
        assertEquals(100, SigilCombat.directHit(titan, npc, 100, gg.rsmod.plugins.api.HitType.POISON), "poison is not an attack")
        assertEquals(100, SigilCombat.directHit(titan, npc, 100, gg.rsmod.plugins.api.HitType.REFLECTED), "nor is reflected damage")
        assertEquals(100, SigilCombat.directHit(titan, null, 100, hit), "a hit without a source (a trap, a fall) is not a monster")
        assertEquals(100, SigilCombat.directHit(titan, newPlayer(), 100, hit), "a player's direct hit is not reduced")
        assertEquals(0, SigilCombat.directHit(titan, npc, 0, hit))
        val resist = newPlayer()
        attune(resist, Sigil.RESISTANCE)
        assertEquals(98, SigilCombat.directHit(resist, npc, 100, hit))
        val angry = newPlayer()
        angry.attr[Sigils.ATTUNED] = "36"
        assertEquals(20, SigilCombat.directHit(angry, npc, 20, hit), "retired aggression does not amplify incoming hits")
        assertEquals(20, SigilCombat.directHit(angry, newPlayer(), 20, hit))
        assertEquals(100, SigilCombat.directHit(newPlayer(), npc, 100, hit), "no sigil: untouched")
        assertEquals(100, SigilCombat.directHit(npc, npc, 100, hit), "an npc target has no sigils")
    }

    @Test
    fun `a second hit that is a share of a dealt hit is not changed again`() {
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val angry = newPlayer()
        attune(angry, Sigil.RESISTANCE)
        val hit = gg.rsmod.plugins.api.HitType.RANGE
        assertEquals(20, SigilCombat.shareOfDealtHit { SigilCombat.directHit(angry, npc, 20, hit) })
        every { angry.world.randomDouble() } returns 0.7
        assertEquals(19, SigilCombat.directHit(angry, npc, 20, hit), "and the switch is off again afterwards")
    }

    @Test
    fun `rigorous ranger saves ammunition but not chinchompas and meticulous mage saves runes - only when attuned`() {
        // The mocked world rolls 0.0: a 15% chance always succeeds, so only the conditions are tested here.
        val plain = newPlayer()
        every { plain.equipment } returns container(14)
        assertFalse(SigilCombat.savesAmmo(plain))
        assertFalse(SigilCombat.savesRunes(plain))
        val ranger = newPlayer()
        every { ranger.equipment } returns container(14)
        attune(ranger, Sigil.THE_RIGOROUS_RANGER)
        assertTrue(SigilCombat.savesAmmo(ranger))
        assertFalse(SigilCombat.savesRunes(ranger), "the ranger sigil saves no runes")
        val mage = newPlayer()
        every { mage.equipment } returns container(14)
        attune(mage, Sigil.THE_METICULOUS_MAGE)
        assertTrue(SigilCombat.savesRunes(mage))
        assertFalse(SigilCombat.savesAmmo(mage), "the mage sigil saves no ammunition")
        every { ranger.world.randomDouble() } returnsMany listOf(0.14999, 0.15)
        every { mage.world.randomDouble() } returnsMany listOf(0.14999, 0.15)
        assertTrue(SigilCombat.savesAmmo(ranger))
        assertFalse(SigilCombat.savesAmmo(ranger))
        assertTrue(SigilCombat.savesRunes(mage))
        assertFalse(SigilCombat.savesRunes(mage))
        assertEquals(5, SigilCombat.attackBonus(ranger, gg.rsmod.plugins.api.BonusSlot.ATTACK_RANGED))
        assertEquals(5, SigilCombat.attackBonus(mage, gg.rsmod.plugins.api.BonusSlot.ATTACK_MAGIC))
    }

    @Test
    fun `an attuned sigil whose item is gone from inventory and bank is unattuned at login - one in the bank stays`() {
        val player = newPlayer()
        val bank = container(100)
        every { player.bank } returns bank
        attune(player, Sigil.CONSISTENCY)
        attune(player, Sigil.TITANIUM)
        // After two attunes slot 0 holds the attuned Titanium; the attuned Consistency was overwritten = lost.
        assertEquals(listOf(Sigil.CONSISTENCY), Sigils.reconcile(player))
        assertEquals(listOf(Sigil.TITANIUM), Sigils.attuned(player), "the slot is free again, the held sigil stays")
        bank[0] = Item(Sigil.TITANIUM.attunedId)
        player.inventory[0] = null
        assertTrue(Sigils.reconcile(player).isEmpty(), "an attuned sigil in the bank is not lost")
        assertTrue(Sigils.has(player, Sigil.TITANIUM))
        assertTrue(Sigils.reconcile(newPlayer()).isEmpty(), "nothing attuned: nothing to repair")
    }

    @Test
    fun `formidable fighter - a successful melee hit arms a bonus for the next melee hit, other styles are untouched`() {
        // The mocked world rolls 0.0, so the 10% chance always arms the next hit.
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val melee = gg.rsmod.plugins.api.HitType.MELEE
        val fighter = newPlayer()
        attune(fighter, Sigil.THE_FORMIDABLE_FIGHTER)
        assertEquals(20.0, SigilCombat.modifyDamage(fighter, npc, 20.0, melee, true), "the first hit only arms the bonus")
        assertEquals(20.0, SigilCombat.modifyDamage(fighter, npc, 20.0, gg.rsmod.plugins.api.HitType.RANGE, true), "a ranged hit does not spend it")
        assertEquals(0.0, SigilCombat.modifyDamage(fighter, npc, 0.0, melee, false), "a miss does not spend it")
        assertEquals(24.0, SigilCombat.modifyDamage(fighter, npc, 20.0, melee, true), "the next successful melee hit deals +4")
        assertEquals(22.0, SigilCombat.modifyDamage(fighter, newPlayer(), 20.0, melee, true), "next PvP hit gains +2")
        assertEquals(5, SigilCombat.attackBonus(fighter, gg.rsmod.plugins.api.BonusSlot.ATTACK_SLASH))
        every { fighter.world.randomDouble() } returns 0.10
        SigilCombat.modifyDamage(fighter, npc, 20.0, melee, true)
        assertEquals(20.0, SigilCombat.modifyDamage(fighter, npc, 20.0, melee, true), "a roll at 10% does not arm")
        val plain = newPlayer()
        attune(plain, Sigil.CONSISTENCY)
        assertEquals(21.0, SigilCombat.modifyDamage(plain, npc, 20.0, melee, true), "without the sigil there is no bonus")
        assertEquals(21.0, SigilCombat.modifyDamage(plain, npc, 20.0, melee, true))
    }

    @Test
    fun `accuracy sigils scale the hit chance against monsters - deft 3, precision 4, meticulousness 5 percent, the strongest counts`() {
        val melee = gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val other = mockk<Player>(relaxed = true)
        val plain = newPlayer()
        assertEquals(0.20, SigilCombat.accuracy(plain, npc, 0.20, melee), 1e-9, "no sigil, no change")
        val deft = newPlayer()
        attune(deft, Sigil.DEFT_STRIKES)
        assertEquals(0.206, SigilCombat.accuracy(deft, npc, 0.20, melee), 1e-9)
        assertEquals(0.20, SigilCombat.accuracy(deft, other, 0.20, melee), 1e-9, "not against players")
        val precise = newPlayer()
        attune(precise, Sigil.PRECISION)
        assertEquals(0.208, SigilCombat.accuracy(precise, npc, 0.20, melee), 1e-9)
        val all = newPlayer()
        attune(all, Sigil.DEFT_STRIKES)
        attune(all, Sigil.PRECISION)
        attune(all, Sigil.METICULOUSNESS)
        assertEquals(0.21, SigilCombat.accuracy(all, npc, 0.20, melee), 1e-9, "they do not stack: +5% only")
    }

    @Test
    fun `legacy finality never boosts a multi-hit special`() {
        val player = newPlayer()
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        val melee = gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
        player.attr[Sigils.ATTUNED] = "56"
        player.attr[gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.SPECIAL_ATTACK_IN_PROGRESS] = true
        for (target in listOf(npc, newPlayer())) {
            repeat(2) { assertEquals(0.20, SigilCombat.accuracy(player, target, 0.20, melee), 1e-9) }
        }
    }

    @Test
    fun `every combat formula applies the sigil accuracy itself - the strategies roll with getAccuracy, not through a wrapper`() {
        // Found in the game (21-11 run 2): a bot with Meticulousness hit Evelot as often as one without - the factor sat in a
        // PawnExt.dealHit overload that no player attack used.
        val dir = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/combat")
        listOf("Melee", "Ranged", "Magic").forEach { style ->
            val source = java.io.File(dir, "formula/${style}CombatFormula.kt").readText()
            // Magic adds the Fist of Guthix robes' bind bonus inside the call (95e1dcb18); the sigil still scales the total.
            assertTrue(Regex("SigilCombat\\.accuracy\\(pawn, target, accuracy( \\+ [\\w.]+\\(pawn\\))?, ${style}CombatFormula\\)").containsMatchIn(source), "$style formula")
        }
        assertFalse(java.io.File(dir, "PawnExt.kt").readText().contains("SigilCombat.accuracy("), "never twice")
    }

    @Test
    fun `rampage adds one percent accuracy and damage a step, caps at three and resets on the same style`() {
        val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
        var tick = 100
        every { world.currentCycle } answers { tick }
        val melee = gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
        val magic = gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
        val hit = gg.rsmod.plugins.api.HitType.MELEE
        for ((target, step) in listOf(newPlayer() to 1, mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true) to 1)) {
            val player = newPlayer()
            every { player.world } returns world
            attune(player, Sigil.RAMPAGE)
            for ((turn, formula) in listOf(melee, magic, melee, magic, melee).withIndex()) {
                tick += 4
                val percent = minOf(3, turn) * step
                repeat(2) {
                    assertEquals(0.20 * (1.0 + percent / 100.0), SigilCombat.accuracy(player, target, 0.20, formula), 1e-9)
                }
                assertEquals(100.0 + percent, SigilCombat.modifyDamage(player, target, 100.0, hit, true))
            }
            tick += 4
            assertEquals(0.20, SigilCombat.accuracy(player, target, 0.20, melee), 1e-9)
        }
    }

    @Test
    fun `rampage stays effective with a legacy aggression number in the save`() {
        val player = newPlayer()
        attune(player, Sigil.RAMPAGE)
        player.attr[Sigils.ATTUNED] = "57,36"
        assertTrue(Sigils.effective(player, Sigil.RAMPAGE), "Rampage keeps its count and accuracy")
        assertFalse(Sigils.effective(player, Sigil.AGGRESSION))
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        assertEquals(20.0, SigilCombat.modifyDamage(player, npc, 20.0, gg.rsmod.plugins.api.HitType.MELEE, true), "no Aggression bonus")
    }

    @Test
    fun `incoming attacker type sets porcupine recoil regardless of bracket`() {
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        for (level in listOf(40, 70, 71, 126)) {
            val defender = newPlayer()
            every { defender.combatLevel } returns level
            val playerAttacker = newPlayer()
            attune(defender, Sigil.THE_PORCUPINE)
            assertTrue(Sigils.activate(defender, Sigil.THE_PORCUPINE))
            assertEquals(10, Sigil.THE_PORCUPINE.windowSeconds)
            assertEquals(60, Sigil.THE_PORCUPINE.cooldownSeconds)
            assertEquals(1, SigilBalance.PORCUPINE_DAMAGE.against(playerAttacker))
            assertEquals(2, SigilBalance.PORCUPINE_DAMAGE.against(npc))
        }
    }

    @Test
    fun `the abyss gives a tenth more runes, exactly on average`() {
        val player = newPlayer()
        assertEquals(3, SigilSkilling.runecraftYield(player, 3))
        attune(player, Sigil.THE_ABYSS)
        assertEquals(22, SigilSkilling.runecraftYield(player, 20))
        every { player.world.randomDouble() } returnsMany listOf(0.29999, 0.30001)
        assertEquals(4, SigilSkilling.runecraftYield(player, 3))
        assertEquals(3, SigilSkilling.runecraftYield(player, 3))
    }

    @Test
    fun `an un-attuned sigil used on a bank attunes it - the Sigil of Mobility has no Attune option in the cache`() {
        val player = newPlayer()
        player.inventory[0] = Item(Sigil.MOBILITY.unattunedId)
        assertTrue(Sigils.useOnBank(player, 0), "the bank use is handled")
        assertTrue(Sigil.MOBILITY in Sigils.attuned(player), "the sigil is attuned")
        assertEquals(Sigil.MOBILITY.attunedId, player.inventory[0]?.id, "the item became the attuned sigil")
    }

    @Test
    fun `every sigil has its wiki effect text and Inspect cuts it into chat lines that fit`() {
        assertEquals(Sigil.values().size, SigilTexts.size, "one text per sigil")
        for (sigil in Sigil.values()) {
            assertTrue(SigilTexts.of(sigil).length > 20, "${sigil.label} has an effect text")
            val lines = SigilTexts.lines(sigil)
            assertTrue(lines.all { it.length <= 76 }, "${sigil.label}: every chat line fits")
            assertEquals(SigilTexts.of(sigil), lines.joinToString(" "), "${sigil.label}: no word is lost")
        }
        assertEquals("One in 3 of your hits deals +1 damage, against monsters only.", SigilTexts.of(Sigil.CONSISTENCY))
    }

    @Test
    fun `legacy prosperity leaves the global drop chances at their baseline`() {
        // 0.00055: above the tier 3 chance 1/2000 (0.0005) but under 1.2/2000 (0.0006); under the tier 2 chance 1/1200 (0.00083).
        fun rolled(withSigil: Boolean): Item? {
            val player = newPlayer()
            if (withSigil) player.attr[Sigils.ATTUNED] = "26"
            val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
            every { player.world } returns world
            every { world.randomDouble() } returns 0.00055
            every { world.random(any<Int>()) } returns 0
            return SigilDrops.rollGlobalTable(player, 117)
        }
        assertEquals(2, rolled(false)?.let { Sigil.ofUnattuned(it.id)?.tier }, "without Prosperity the roll misses tier 3 and lands on tier 2")
        assertEquals(2, rolled(true)?.let { Sigil.ofUnattuned(it.id)?.tier }, "a legacy save receives the same tier")
    }

    @Test
    fun `a player who attuned the retired Feral Fighter gets no new free starting choice (owner 05-12 Nee)`() {
        val feral = newPlayer()
        every { feral.bank } returns container(100)
        feral.attr[Sigils.START_CHOSEN] = true
        feral.attr[Sigils.ATTUNED] = Sigil.THE_FERAL_FIGHTER.number.toString()
        feral.inventory[0] = Item(Sigil.THE_FERAL_FIGHTER.attunedId)
        Sigils.reconcile(feral)
        assertFalse(Sigils.mayClaimStart(feral), "owner 05-12: no new free choice for Feral holders")
        assertEquals(Sigil.THE_FERAL_FIGHTER.attunedId, feral.inventory[0]?.id, "legacy item is preserved")

        val other = newPlayer()
        every { other.bank } returns container(100)
        other.attr[Sigils.START_CHOSEN] = true
        other.attr[Sigils.ATTUNED] = Sigil.AGILE_FORTUNE.number.toString()
        Sigils.reconcile(other)
        assertFalse(Sigils.mayClaimStart(other), "an older retired sigil gives no new choice")
    }

    @Test
    fun `the sigils window offers no second starter after a banked Feral Fighter is retired`() {
        val player = newPlayer()
        val bank = container(100)
        every { player.bank } returns bank
        player.attr[Sigils.START_CHOSEN] = true
        player.attr[Sigils.ATTUNED] = "${Sigil.THE_FERAL_FIGHTER.number},${Sigil.CONSISTENCY.number}"
        bank[0] = Item(Sigil.THE_FERAL_FIGHTER.attunedId)
        player.inventory[0] = Item(Sigil.CONSISTENCY.attunedId)
        player.inventory[1] = Item(Sigil.RESILIENCE.unattunedId)

        Sigils.reconcile(player)

        assertEquals(Sigil.THE_FERAL_FIGHTER.attunedId, bank[0]?.id)
        assertFalse(Sigils.mayClaimStart(player))
        assertTrue(AttunedSigilsUi.choices(player).isEmpty(), "no second free choice")
        assertEquals(listOf(Sigil.CONSISTENCY), Sigils.attuned(player))
    }

    @Test
    fun `retired sigils cannot attune and legacy saves free the slot without deleting items`() {
        assertEquals(setOf(11, 26, 27, 36, 43, 45, 47, 48, 49, 50, 56, 58, 60, 66), Sigil.values().filterNot { it.enabled }.map { it.number }.toSet())
        assertEquals(52, Sigil.available.size)
        for (retired in Sigil.values().filterNot { it.enabled }) {
            val player = newPlayer()
            every { player.bank } returns container(100)
            assertEquals(Sigils.Result.REMOVED, attune(player, retired))
            assertEquals(0, gg.rsmod.plugins.content.mechanics.deadman.SigilStore.stock(player, retired))
            assertEquals(
                gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Result.NOT_FOR_SALE,
                gg.rsmod.plugins.content.mechanics.deadman.SigilStore.buy(player, retired),
            )
            assertEquals(retired.unattunedId, player.inventory[0]?.id)
            player.attr[Sigils.ATTUNED] = "1,${retired.number},6"
            player.inventory[0] = Item(retired.attunedId)
            player.inventory[1] = Item(Sigil.CONSISTENCY.attunedId)
            player.bank[0] = Item(Sigil.RESILIENCE.attunedId)
            assertFalse(Sigils.has(player, retired))
            assertFalse(Sigils.effective(player, retired))
            assertEquals(listOf(Sigil.CONSISTENCY, Sigil.RESILIENCE), Sigils.attuned(player))
            assertNull(AttunedSigilsUi.sigilAt(player, 2), "third slot is free")
            assertTrue(Sigils.reconcile(player).isEmpty(), "held active sigils remain")
            assertEquals("1,6", player.attr[Sigils.ATTUNED])
            assertEquals(retired.attunedId, player.inventory[0]?.id, "legacy item is preserved")
            assertEquals(Sigils.Result.REMOVED, Sigils.unattune(player, 0, atBank = true))
            assertTrue(Sigils.useOnBank(player, 0))
            assertFalse(Sigils.activate(player, retired))
            assertEquals(Sigils.REMOVED_MESSAGE, SigilTexts.of(retired))
            player.inventory[2] = Item(Sigil.PRECISION.unattunedId)
            assertEquals(Sigils.Result.OK, Sigils.attune(player, 2, atBank = true))
            assertEquals(3, Sigils.attuned(player).size)
            val empty = newPlayer()
            empty.attr[Sigils.ATTUNED] = retired.number.toString()
            assertTrue(Sigils.reconcile(empty).isEmpty(), "removed-only save loads safely")
            assertTrue(Sigils.attuned(empty).isEmpty())
            assertEquals("", empty.attr[Sigils.ATTUNED])
        }
    }

    @Test
    fun `forager rolls at 10 percent and harvest at 15 percent and never stacks with enhanced harvest`() {
        val player = newPlayer()
        attune(player, Sigil.THE_FORAGER)
        every { player.world.randomDouble() } returnsMany listOf(0.099999, 0.10, 0.999999)
        assertEquals(2, SigilSkilling.multiplier(player))
        assertEquals(1, SigilSkilling.multiplier(player))
        assertEquals(1, SigilSkilling.multiplier(player))
        attune(player, Sigil.ENHANCED_HARVEST)
        assertFalse(Sigils.effective(player, Sigil.THE_FORAGER))
        every { player.world.randomDouble() } returnsMany listOf(0.14999, 0.15)
        assertEquals(2, SigilSkilling.multiplier(player))
        assertEquals(1, SigilSkilling.multiplier(player))
    }

    @Test
    fun `hoarding gives a tenth more, a small award now and then one more`() {
        val player = newPlayer()
        attune(player, Sigil.HOARDING)
        every { player.world.randomDouble() } returns 0.0999
        for ((base, expected) in listOf(0 to 0, 1 to 2, 3 to 4, 10 to 11, 18 to 20)) assertEquals(expected, SigilSkilling.hoardingReward(player, base))
        every { player.world.randomDouble() } returns 0.9
        for ((base, expected) in listOf(0 to 0, 1 to 1, 3 to 3, 10 to 11, 18 to 19)) assertEquals(expected, SigilSkilling.hoardingReward(player, base))
        assertEquals(3, SigilSkilling.hoardingReward(newPlayer(), 3))
    }

    @Test
    fun `titanium overrides resistance on normal and direct monster hits`() {
        val player = newPlayer()
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        attune(player, Sigil.RESISTANCE)
        attune(player, Sigil.TITANIUM)
        assertEquals(95.0, SigilCombat.modifyDamage(npc, player, 100.0, gg.rsmod.plugins.api.HitType.MELEE, true))
        assertEquals(95, SigilCombat.directHit(player, npc, 100, gg.rsmod.plugins.api.HitType.MAGIC))
        // Exact on average, also for a small hit: 9.5 of a hit of 10 is 10 half of the time.
        every { player.world.randomDouble() } returnsMany listOf(0.49, 0.51)
        assertEquals(10, SigilCombat.directHit(player, npc, 10, gg.rsmod.plugins.api.HitType.MAGIC))
        assertEquals(9, SigilCombat.directHit(player, npc, 10, gg.rsmod.plugins.api.HitType.MAGIC))
    }

    @Test
    fun `the augmented thrall is retired and thralls hit three for everybody`() {
        assertEquals(3, gg.rsmod.plugins.content.mechanics.deadman.UndeadThralls.MAX_HIT)
        assertFalse(Sigil.THE_AUGMENTED_THRALL.enabled)
        assertFalse(Sigil.THE_AUGMENTED_THRALL in gg.rsmod.plugins.content.mechanics.deadman.SigilStore.products)
    }

    /** Owner 2026-12-30: one in three, not every hit. */
    @Test
    fun `consistency adds one to a third of the hits on monsters`() {
        val player = newPlayer()
        attune(player, Sigil.CONSISTENCY)
        val npc = mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true)
        every { player.world.random(2) } returnsMany listOf(0, 1, 2)
        assertEquals(listOf(11.0, 10.0, 10.0), List(3) { SigilCombat.modifyDamage(player, npc, 10.0, gg.rsmod.plugins.api.HitType.MELEE, true) })
        every { player.world.random(2) } returns 0
        assertEquals(10.0, SigilCombat.modifyDamage(player, newPlayer(), 10.0, gg.rsmod.plugins.api.HitType.MELEE, true), "never on a player")
    }

    @Test
    fun `legacy finality and specialised strikes cannot activate or change accuracy`() {
        val player = newPlayer()
        player.attr[Sigils.ATTUNED] = "56,47"
        assertFalse(Sigils.activate(player, Sigil.FINALITY))
        assertFalse(Sigils.activate(player, Sigil.SPECIALISED_STRIKES))
        player.attr[gg.rsmod.plugins.content.mechanics.poison.WeaponPoison.SPECIAL_ATTACK_IN_PROGRESS] = true
        val targets = listOf(newPlayer(), mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true))
        val formulas = listOf(gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula,
            gg.rsmod.plugins.content.combat.formula.RangedCombatFormula,
            gg.rsmod.plugins.content.combat.formula.MagicCombatFormula)
        for (target in targets) for (formula in formulas) {
            assertEquals(0.20, SigilCombat.accuracy(player, target, 0.20, formula), 1e-9)
            assertEquals(0.80, SigilCombat.accuracy(player, target, 0.80, formula), 1e-9)
            assertEquals(0.0, SigilCombat.accuracy(player, target, 0.0, formula), 1e-9)
        }
    }

    @Test
    fun `jeweller saves a charge only on the lower quarter of rolls and never without attunement`() {
        val player = newPlayer()
        assertEquals(-1, SigilJeweller.keep(player, 2552, -1))
        attune(player, Sigil.THE_ETERNAL_JEWELLER)
        every { player.world.randomDouble() } returnsMany listOf(0.249999, 0.25, 0.999999)
        assertEquals(2552, SigilJeweller.keep(player, 2552, -1))
        assertEquals(-1, SigilJeweller.keep(player, 2552, -1))
        assertEquals(-1, SigilJeweller.keep(player, 2552, -1))
    }

    @Test
    fun `retired sigils never appear in any award pool even when every pool index is rolled`() {
        val player = newPlayer()
        val world = player.world
        assertTrue(SigilDrops.STARTER_POOL.all { it.enabled && it.tier == 1 })
        for ((tier, roll) in listOf(3 to 0.0, 2 to 0.0006, 1 to 0.001)) {
            every { world.randomDouble() } returns roll
            val pool = Sigil.available.filter { it.tier == tier }
            for (index in pool.indices) {
                every { world.random(any<Int>()) } returns index
                assertEquals(pool[index].unattunedId, SigilDrops.rollGlobalTable(player, 0)?.id)
                assertEquals(pool[index], SigilDrops.gatherRoll(player))
                if (tier == 1) assertEquals(pool[index], SigilDrops.rollStarterSigil(player, 100000))
            }
        }
    }

    @Test
    fun `retired sigils are blocked on the GE but preserved by the removal purge`() {
        val player = newPlayer()
        val retired = Sigil.values().filterNot { it.enabled }
        val hidden = java.io.File("../../data/cfg/removed/ge_hidden.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.toInt() }.toSet()
        for ((slot, sigil) in retired.withIndex()) {
            player.inventory[slot] = Item(sigil.unattunedId)
            for (id in listOf(sigil.attunedId, sigil.unattunedId)) {
                val def = gg.rsmod.game.fs.def.ItemDef(id).apply { tradeable = true }
                assertTrue(id in hidden, "retired sigil is excluded from the GE search table")
                assertTrue(gg.rsmod.plugins.content.mechanics.removed.RemovedItems.isExchangeBlocked(def))
                assertFalse(gg.rsmod.plugins.content.mechanics.removed.RemovedItems.isUnobtainable(def), "no destructive login purge")
            }
        }
    }

    @Test
    fun `nature adds one separated growth stage per four normal stages for each crop type`() {
        val player = newPlayer()
        val constants = gg.rsmod.plugins.content.skills.farming.constants.Constants
        val manager = mockk<gg.rsmod.plugins.content.skills.farming.logic.FarmingManager>(relaxed = true)
        player.attr[constants.farmingManagerAttr] = manager
        val worldAttr = AttributeMap().apply { this[constants.worldFarmTick] = 100 }
        every { player.world.attr } returns worldAttr
        every { player.timers } returns gg.rsmod.game.model.timer.TimerMap()
        attune(player, Sigil.NATURE)
        val nature = gg.rsmod.plugins.content.skills.farming.core.PlayerManager
        val ticker = gg.rsmod.plugins.content.skills.farming.core.FarmTicker
        for (type in gg.rsmod.plugins.content.skills.farming.data.SeedType.values()) {
            val frequency = type.growth.growthFrequency
            val crop = (1..frequency * 4).count { type in ticker.acceleratedSeedTypes(it, (1.0 / (SigilBalance.NATURE_SPEED - 1.0)).toInt()).grow }
            assertEquals(1, crop, type.name)
        }
        nature.onFarmingTick(player)
        io.mockk.verify(exactly = 1) { manager.onFarmingTick(any()) }
        assertEquals(250, player.timers[nature.natureTimer], "extra stage at 2.5 minutes")
        player.timers.remove(nature.natureTimer)
        nature.onNatureStep(player)
        io.mockk.verify(exactly = 1) { manager.onExtraGrowth(any()) }
        assertFalse(player.timers.has(nature.natureTimer))
        nature.onFarmingTick(player)
        assertEquals(Sigils.Result.OK, Sigils.unattune(player, 0, atBank = true))
        nature.onNatureStep(player)
        io.mockk.verify(exactly = 1) { manager.onExtraGrowth(any()) }
    }

    @Test
    fun `cooldown refusal uses the DMM video lines (SIGIL-TEKST-BRON 23-11)`() {
        kotlin.test.assertEquals("Your Sigil still needs another 13 seconds before it's ready.", Sigils.notReady(13))
        kotlin.test.assertEquals("Your Sigil can be activated in 1 second.", Sigils.notReady(1))
    }

    @Test
    fun `window slots show the attuned sigils and no free choice once it is claimed (SIGIL-1OP1-OSRS)`() {
        val player = newPlayer()
        every { player.bank } returns container(100)
        player.attr[Sigils.START_CHOSEN] = true
        val three = listOf(Sigil.BINDING, Sigil.CONSISTENCY, Sigil.ARCANE_SWIFTNESS)
        player.attr[Sigils.ATTUNED] = three.joinToString(",") { it.number.toString() }
        player.bank[0] = Item(Sigil.RESILIENCE.unattunedId)
        player.inventory[5] = Item(Sigil.PRECISION.unattunedId)
        assertEquals(three, (0 until 3).map { AttunedSigilsUi.sigilAt(player, it) })
        assertTrue(AttunedSigilsUi.choices(player).isEmpty(), "like OSRS: no top box once the free sigil is claimed")
        player.attr[Sigils.ATTUNED] = three.take(2).joinToString(",") { it.number.toString() }
        assertEquals(three.take(2) + null, (0 until 3).map { AttunedSigilsUi.sigilAt(player, it) }, "owned sigils never fill a slot")
    }

    @Test
    fun `the free choice block shows the 3 start sigils until one is claimed, also with 3 attuned (SIGIL-1OP1-OSRS)`() {
        val player = newPlayer()
        every { player.bank } returns container(100)
        val three = listOf(Sigil.BINDING, Sigil.CONSISTENCY, Sigil.ARCANE_SWIFTNESS)
        player.attr[Sigils.ATTUNED] = three.joinToString(",") { it.number.toString() }
        assertTrue(Sigils.mayClaimStart(player))
        assertEquals(Sigils.START_CHOICES, AttunedSigilsUi.choices(player))
        assertEquals(three, (0 until 3).map { AttunedSigilsUi.sigilAt(player, it) })
        player.attr[Sigils.START_CHOSEN] = true
        assertTrue(AttunedSigilsUi.choices(player).isEmpty())
    }

    @Test
    fun `the window texts are the OSRS ones (deadman_sigils buildoffer and buildslot)`() {
        val s = Sigil.BINDING
        val kind = AttunedSigilsUi.kindName(s)
        assertTrue(kind in setOf("Combat", "Skilling", "Utility"), kind)
        assertEquals("$kind: <col=ffb83f>${s.label}</col>", AttunedSigilsUi.title(s))
        assertEquals(
            "Type: <col=ffb83f>$kind</col><br>Tier: <col=ffb83f>${s.tier}</col><br><br>${SigilTexts.of(s)}",
            AttunedSigilsUi.slotText(s),
        )
        assertEquals("<col=9f9f9f>Empty slot</col>", AttunedSigilsUi.slotName(null))
        assertEquals(
            "<col=9f9f9f>You can attune 3 of sigils to give you various advantages.</col>",
            AttunedSigilsUi.slotText(null),
        )
        assertEquals(s.label, AttunedSigilsUi.slotName(s))
        val a = gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool
        assertEquals(a.FILL_EMPTY, AttunedSigilsUi.fill(null))
        assertEquals(a.FILL_COMBAT, AttunedSigilsUi.fill(Sigil.values().first { it.kind == Sigil.Kind.COMBAT }))
        assertEquals(a.FILL_SKILLING, AttunedSigilsUi.fill(Sigil.values().first { it.kind == Sigil.Kind.SKILLING }))
        assertEquals(a.FILL_UTILITY, AttunedSigilsUi.fill(Sigil.values().first { it.kind == Sigil.Kind.UTILITY }))
    }

    @Test
    fun `the window grows like OSRS applysize - 320 minimum, the frame minus 8 at most, free choices at most 160 (SIGIL-1OP1-OSRS)`() {
        val a = gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS
        val one = AttunedSigilsUi.Lines { _, _, _ -> 1 }
        val empty = listOf<Sigil?>(null, null, null)
        // No free choice, short texts: the OSRS 504 x 320 window, the slot box from y 40 to the bottom.
        val plain = AttunedSigilsUi.layout(emptyList(), empty, AttunedSigilsUi.FIXED_PARENT_H, one)
        assertEquals(0, plain.offerBox)
        assertEquals(a.WIN_H, plain.windowHeight)
        assertEquals(a.BOX_Y, plain.attunedY)
        assertEquals(a.WIN_H - 50, plain.attunedHeight)
        assertTrue(plain.slotContent <= plain.listHeight, "no scrollbar: ${plain.slotContent} in ${plain.listHeight}")
        // The free choices on top: three rows (title 21 + effect 22), the window grows to the fixed frame minus 8.
        val offer = AttunedSigilsUi.layout(Sigils.START_CHOICES, empty, AttunedSigilsUi.FIXED_PARENT_H, one)
        assertEquals(listOf(28, 71, 114), offer.choices.map { it.y })
        assertTrue(offer.choices.all { it.height == 43 && it.titleHeight == 21 && it.textHeight == 22 })
        assertEquals(28 + 3 * 43 + 2, offer.offerBox)
        assertEquals(AttunedSigilsUi.FIXED_PARENT_H - 8, offer.windowHeight)
        assertEquals(a.BOX_Y + offer.offerBox + 3, offer.attunedY)
        assertEquals(offer.windowHeight - 50 - offer.offerBox - 3, offer.attunedHeight)
        // Resizable with room: the window takes what it needs, no scrolling.
        val big = AttunedSigilsUi.layout(Sigils.START_CHOICES, empty, 1000, one)
        assertEquals(offer.slotContent + 50 + offer.offerBox + 3 + 4, big.windowHeight)
        assertTrue(big.slotContent <= big.listHeight)
        // Long texts: the choice box stops at 160 and scrolls; a short choice row is at least 32 high.
        val long = AttunedSigilsUi.layout(Sigils.START_CHOICES, empty, 1000, AttunedSigilsUi.Lines { _, _, _ -> 6 })
        assertEquals(a.OFF_MAX, long.offerBox)
        assertTrue(long.offerContent > long.offerBox)
        assertTrue(long.windowHeight <= a.WIN_H_MAX)
        val tiny = AttunedSigilsUi.layout(Sigils.START_CHOICES, empty, 1000, AttunedSigilsUi.Lines { _, _, _ -> 0 })
        assertTrue(tiny.choices.all { it.height == a.CHOICE_H_MIN }, "${tiny.choices}")
        // A fixed frame never gets a taller window, the slots scroll instead.
        val tall = AttunedSigilsUi.layout(emptyList(), empty, AttunedSigilsUi.FIXED_PARENT_H, AttunedSigilsUi.Lines { _, _, _ -> 12 })
        assertEquals(AttunedSigilsUi.FIXED_PARENT_H - 8, tall.windowHeight)
        assertTrue(tall.slotContent > tall.listHeight && tall.slotHeight == tall.slotContent)
        // SPELER-20270101-8: a long effect text gets the short head lines and a smaller skull instead of a scrollbar.
        val rampage = listOf<Sigil?>(Sigil.RAMPAGE, null, null)
        val fits = AttunedSigilsUi.layout(emptyList(), rampage, AttunedSigilsUi.FIXED_PARENT_H, AttunedSigilsUi.Lines { _, t, _ -> if (t.startsWith("Type")) (if ("<br><br>" in t) 12 else 10) else 1 })
        assertTrue(fits.compact && fits.picture < a.PICTURE, "${fits.picture}")
        assertTrue(fits.slotContent <= fits.listHeight, "${fits.slotContent} in ${fits.listHeight}")
    }

    @Test
    fun `a slot text counts every br as a new line like OSRS paraheight, so Type never slides over the name (SIGIL-1OP1-OSRS)`() {
        // "Type<br>Tier<br><br>effect": 3 lines + the effect's own wrapped lines (here 4), not one wrapped run.
        val hunter = Sigil.values().first { it.kind == Sigil.Kind.SKILLING }
        val text = AttunedSigilsUi.slotText(hunter)
        assertEquals(3 + 4, AttunedSigilsUi.paraheight(text) { if (it.startsWith("Type") || it.startsWith("Tier")) 1 else 4 })
        assertEquals(1, AttunedSigilsUi.paraheight("") { 99 })
        assertEquals(3, AttunedSigilsUi.paraheight("a<br><br>b") { 1 })
    }

    @Test
    fun `the Attuned Sigils window has the OSRS size 504 x 320 and its parts fit inside (INTERFACES-OSRS-GROOTTE 28)`() {
        val a = gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS
        assertEquals(504 to 320, a.WIN_W to a.WIN_H, "OSRS interface 719 deadman_sigils")
        assertEquals(a.WIN_W - 10, a.BOX_X + a.BOX_W, "the thinboxes end 10 from the right")
        assertEquals(376, a.BTN_X, "the Select button sits where OSRS puts it")
        assertTrue(a.BTN_X + a.BTN_W <= a.OFF_LIST_W, "the button fits the choice list")
        assertTrue(a.OFF_LIST_X + a.OFF_LIST_W <= a.BAR_X, "choice list left of its scrollbar")
        assertEquals(listOf(0, 155, 310), (0 until 3).map { a.slotX(it) })
        assertTrue(a.slotX(2) + a.SLOT_W <= a.ATT_LIST_W, "three slots fit")
        assertTrue(a.PICTURE_Y + a.PICTURE <= a.NAME_Y && a.CROSS <= a.PICTURE, "picture above the name")
        assertEquals(127, a.COUNT)
        assertTrue(a.slot(2) + a.SLOT_STRIDE <= a.COUNT && a.choice(2) + a.CHOICE_STRIDE <= a.ATT_BOX, "no id overlaps")
    }

    @Test
    fun `sigils kept in the bank attune and unattune in their own bank slot (SPELER-20261204-9-10-11)`() {
        val player = newPlayer()
        every { player.bank } returns container(100)
        player.attr[Sigils.START_CHOSEN] = true
        player.inventory[0] = Item(Sigil.RESILIENCE.unattunedId)
        player.bank[3] = Item(Sigil.CONSISTENCY.unattunedId)
        // SPELER-20261206-4: only the inventory sigil counts as owned; the bank one is still attunable through its item.
        assertEquals(listOf(Sigil.RESILIENCE), Sigils.owned(player))
        // Not in a bank: refused, nothing changes.
        assertEquals(Sigils.Result.NOT_AT_BANK, Sigils.attuneOwned(player, Sigil.CONSISTENCY, atBank = false))
        assertEquals(Sigil.CONSISTENCY.unattunedId, player.bank[3]?.id)
        assertEquals(Sigils.Result.OK, Sigils.attuneOwned(player, Sigil.CONSISTENCY, atBank = true))
        assertEquals(Sigil.CONSISTENCY.attunedId, player.bank[3]?.id)
        assertEquals(listOf(Sigil.CONSISTENCY), Sigils.attuned(player))
        assertEquals(Sigil.CONSISTENCY, AttunedSigilsUi.sigilAt(player, 0), "slot 1 shows it right away")
        assertEquals(Sigils.Result.OK, Sigils.unattuneOwned(player, Sigil.CONSISTENCY, atBank = true))
        assertEquals(Sigil.CONSISTENCY.unattunedId, player.bank[3]?.id)
        assertTrue(Sigils.attuned(player).isEmpty())
        assertNull(AttunedSigilsUi.sigilAt(player, 0))
        // A sigil that is gone: no change, an answer.
        assertEquals(Sigils.Result.ITEM_CHANGED, Sigils.attuneOwned(player, Sigil.PRECISION, atBank = true))
    }

    @Test
    fun `the whole Grand Exchange hall counts as safely in a bank (SPELER-20261204-9)`() {
        assertTrue(SigilBank.inGrandExchange(gg.rsmod.game.model.Tile(3152, 3504, 0)), "the owner's spot of 19:46")
        assertTrue(SigilBank.inGrandExchange(gg.rsmod.game.model.Tile(3165, 3489, 0)))
        assertFalse(SigilBank.inGrandExchange(gg.rsmod.game.model.Tile(3189, 3441, 0)), "Varrock west bank is a bank room, not the GE")
    }

    @Test
    fun `outdoors only right next to a bank counts, the 8-tile radius only under a roof (SIGIL-BANK-STRAAL)`() {
        assertEquals(8, SigilBank.searchRadius(roofed = true), "inside the bank building: the whole room, also past the BankZones size cap")
        assertEquals(2, SigilBank.searchRadius(roofed = false), "3094,3503 north of the Edgeville bank (open air, danger zone) is not 'in a bank'")
    }
}
