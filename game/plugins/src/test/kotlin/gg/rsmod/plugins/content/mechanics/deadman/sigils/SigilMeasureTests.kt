package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TESTPLAN-3012, part 260 "effect measured": every sigil that works with a chance, 2,000 real rolls with it and 2,000 without it, against the
 * number the owner chose per sigil on 30-12 (team/dossiers/SIGIL-NERF-3012). The numbers are written out here and not read from SigilBalance.
 */
class SigilMeasureTests {
    private val rolls = 2_000
    private val npc = mockk<Npc>(relaxed = true)

    private fun player(sigil: Sigil?): Player {
        val random = Random(3012)
        val definitions = mockk<DefinitionSet>(relaxed = true)
        every { definitions.get(ItemDef::class.java, any<Int>()) } returns mockk<ItemDef>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } answers { TimerMap() } // a fresh map every time: the six second cooldown of a save has its own test
        every { player.inventory } returns ItemContainer(definitions, 28, ContainerStackType.NORMAL)
        every { player.equipment } returns ItemContainer(definitions, 14, ContainerStackType.NORMAL)
        every { player.world.definitions } returns definitions
        every { player.skills.getCurrentLevel(any()) } returns 99
        every { player.world.randomDouble() } answers { random.nextDouble() }
        every { player.world.random(any<Int>()) } answers { random.nextInt(firstArg<Int>() + 1) }
        if (sigil != null) player.attr[Sigils.ATTUNED] = sigil.number.toString()
        return player
    }

    /** The average of [one] over the rolls: [with] the sigil (within four standard errors) and exactly [without] it. */
    private fun measure(
        sigil: Sigil,
        with: Double,
        without: Double,
        one: (Player) -> Double,
    ) {
        val plain = player(null)
        assertEquals(without, (1..200).map { one(plain) }.average(), 1e-9, "$sigil without the sigil")
        val wearer = player(sigil)
        val seen = List(rolls) { one(wearer) }
        val average = seen.average()
        val error = sqrt(seen.sumOf { (it - average) * (it - average) } / rolls / rolls)
        println("SIGIL-MEASURED $sigil without=$without with=${"%.4f".format(java.util.Locale.ROOT, average)} chosen=$with")
        assertTrue(error > 0.0, "$sigil never did anything")
        assertTrue(abs(average - with) < 4 * error, "$sigil: measured $average, chosen $with")
    }

    private fun Boolean.one() = if (this) 1.0 else 0.0

    @Test
    fun `saving and doubling chances`() {
        measure(Sigil.THE_WELL_FED, 22.0, 20.0) { SigilConsumables.wellFed(it, 20).toDouble() }
        measure(Sigil.THE_FOOD_MASTER, 0.10, 0.0) { SigilConsumables.keepsFood(it).one() }
        measure(Sigil.THE_POTION_MASTER, 0.05, 0.0) { SigilConsumables.keepsPotionDose(it).one() }
        measure(Sigil.SUSTENANCE, 0.10, 0.0) { SigilConsumables.keepsSecondary(it).one() }
        measure(Sigil.FAITH, 32.4, 30.0) { SigilConsumables.faith(it, 30).toDouble() }
        measure(Sigil.THE_METICULOUS_MAGE, 0.15, 0.0) { SigilCombat.savesRunes(it).one() }
        measure(Sigil.THE_RIGOROUS_RANGER, 0.15, 0.0) { SigilCombat.savesAmmo(it).one() }
        measure(Sigil.THE_ETERNAL_JEWELLER, 0.25, 0.0) { (SigilJeweller.keep(it, 2552, 2554) == 2552).one() }
        measure(Sigil.SLAUGHTER, 0.10, 0.0) { SigilEffects.slaughterKeepsCount(it).one() }
    }

    @Test
    fun `gathering and rewards`() {
        measure(Sigil.ENHANCED_HARVEST, 1.15, 1.0) { SigilSkilling.multiplier(it).toDouble() }
        measure(Sigil.THE_FORAGER, 1.10, 1.0) { SigilSkilling.multiplier(it).toDouble() }
        measure(Sigil.THE_ABYSS, 7.7, 7.0) { SigilSkilling.runecraftYield(it, 7).toDouble() }
        measure(Sigil.HOARDING, 3.3, 3.0) { SigilSkilling.hoardingReward(it, 3).toDouble() }
        measure(Sigil.THE_INFERNAL_CHEF, 0.10, 0.0) { converted(it, Items.RAW_SHARK, Items.SHARK) }
        measure(Sigil.THE_INFERNAL_SMITH, 0.10, 0.0) { converted(it, Items.IRON_ORE, Items.IRON_BAR) }
    }

    private fun converted(
        player: Player,
        raw: Int,
        done: Int,
    ): Double {
        for (slot in 0 until player.inventory.capacity) player.inventory[slot] = null
        SigilSkilling.give(player, raw)
        assertEquals(1, player.inventory.getItemCount(raw) + player.inventory.getItemCount(done), "one in, one out")
        return player.inventory.getItemCount(done).toDouble()
    }

    @Test
    fun `damage dealt and taken`() {
        // One in three hits +1, against monsters only.
        measure(Sigil.CONSISTENCY, 10.0 + 1.0 / 3, 10.0) { SigilCombat.modifyDamage(it, npc, 10.0, HitType.MELEE, true) }
        // Average of a 10% chance that the next hit is +4 (monster).
        measure(Sigil.THE_FORMIDABLE_FIGHTER, 10.4, 10.0) { SigilCombat.modifyDamage(it, npc, 10.0, HitType.MELEE, true) }
        measure(Sigil.TITANIUM, 9.5, 10.0) { SigilCombat.modifyDamage(npc, it, 10.0, HitType.MELEE, true) }
        measure(Sigil.RESISTANCE, 9.8, 10.0) { SigilCombat.modifyDamage(npc, it, 10.0, HitType.MELEE, true) }
        val other = player(null)
        val ranger = player(Sigil.CONSISTENCY)
        assertEquals(10.0, (1..200).map { SigilCombat.modifyDamage(ranger, other, 10.0, HitType.MELEE, true) }.average(), 1e-9, "not against players")
    }
}
