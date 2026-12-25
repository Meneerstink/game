package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderMystery
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderMystery.Suspect
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderTalk
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/21: Murder Mystery with the real evidence (OSRS Wiki; donor Darkan quests/murdermystery). */
class MurderMysteryTests {
    private val quest = MurderMystery

    private class Account(step: Int, culprit: Suspect? = null) {
        private val definitions = mockk<DefinitionSet>(relaxed = true).also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val bag = ItemContainer(definitions, INVENTORY_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            if (step > 0) set(MurderMystery.stepKey, step)
            culprit?.let { set(AttributeKey<Int>(persistenceKey = "murder_mystery_culprit"), it.ordinal) }
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.inventory } returns bag
            every { it.containers } returns linkedMapOf(INVENTORY_KEY to bag)
            every { it.varps } returns varps
            every { it.attr } returns attributes
        }
    }

    private fun Account.count(item: Int) = bag.getItemCount(item)

    @Test
    fun everyMurdererIsCaughtWithTheThreeProofs() {
        for (killer in Suspect.values()) {
            val a = Account(1, killer)
            val p = a.player
            assertEquals("You take the thread.", quest.window(p))
            assertEquals(1, a.count(killer.thread))
            assertFalse(quest.solved(p))

            // The dagger's print.
            a.bag.add(MurderMystery.DAGGER)
            a.bag.add(Items.FLYPAPER, 7)
            a.bag.add(Items.EMPTY_POT)
            quest.takeFlour(p)
            quest.dust(p, MurderMystery.DAGGER)
            quest.lift(p, MurderMystery.DUSTED_DAGGER)
            assertEquals(1, a.count(Items.UNKNOWN_PRINT))
            assertEquals(1, a.count(MurderMystery.DAGGER))
            // All six silver items.
            for (suspect in Suspect.values()) {
                assertTrue(quest.searchBarrel(p, suspect).startsWith("There's something shiny"))
                assertEquals("I already have ${suspect.label}'s ${suspect.thing}.", quest.searchBarrel(p, suspect))
                quest.takeFlour(p)
                quest.dust(p, suspect.silver)
                assertEquals(1, a.count(suspect.dusted))
                quest.lift(p, suspect.dusted)
                val cleared = quest.compare(p, suspect)
                if (suspect == killer) {
                    assertNull(cleared)
                    assertEquals(1, a.count(Items.KILLERS_PRINT))
                    a.bag.add(Items.UNKNOWN_PRINT) // the others can still be compared for the test
                } else {
                    assertTrue(cleared!!.contains("clears ${suspect.label}"))
                    assertEquals(0, a.count(suspect.print))
                }
            }
            assertEquals(0, a.count(Items.FLYPAPER))
            assertEquals(1, a.count(Items.EMPTY_POT))

            // The poison: nothing to see until the suspect has told his story.
            assertEquals(killer.quiet to false, quest.investigate(p, killer))
            quest.heardBuyers(p)
            assertTrue(quest.knowsBuyers(p))
            for (suspect in Suspect.values()) {
                quest.heardClaim(p, suspect)
                assertTrue(quest.knowsClaim(p, suspect))
                assertEquals((if (suspect == killer) suspect.lie else suspect.used) to true, quest.investigate(p, suspect))
                assertEquals(suspect.ordinal >= killer.ordinal, quest.foundPoisonLie(p))
            }

            assertTrue(quest.solved(p))
            assertEquals(1, a.bag.occupiedSlotCount, "only the player's own pot is left: ${a.bag}")
        }
    }

    @Test
    fun withoutTheCaseNothingIsTouched() {
        val a = Account(0)
        assertEquals("You need the guards' permission to do that.", quest.window(a.player))
        Suspect.values().forEach {
            assertEquals("I need the guards' permission to do that.", quest.searchBarrel(a.player, it))
            assertEquals(it.quiet to false, quest.investigate(a.player, it))
        }
        assertEquals("I need the guards' permission to do that.", quest.gate(a.player))
        assertNull(quest.pickedUp(a.player, MurderMystery.DAGGER))
        assertEquals(0, a.bag.occupiedSlotCount)
        assertNull(quest.extraDialogue(a.player, 0, Npcs.HOBBES))
    }

    @Test
    fun theThreadComesBackWhenItIsLost() {
        val a = Account(1, Suspect.FRANK)
        assertEquals("You take the thread.", quest.window(a.player))
        assertEquals("You have already taken the thread.", quest.window(a.player))
        a.bag.remove(Items.CRIMINALS_THREAD_1810)
        assertTrue(quest.window(a.player).startsWith("Lucky for you"))
        assertEquals(1, a.count(Items.CRIMINALS_THREAD_1810))
    }

    @Test
    fun oldSavesAreBackOnTheCaseAndTheMurdererStaysTheSame() {
        for (old in 1..3) assertEquals(1, quest.stage(Account(old).player), "old stage $old")
        val a = Account(1)
        val first = quest.culprit(a.player)
        repeat(20) { assertEquals(first, quest.culprit(a.player)) }
    }

    @Test
    fun theHelperWalksThroughEveryProof() {
        val a = Account(1, Suspect.BOB)
        val p = a.player
        val at = { quest.helperStep(p, 1)!!.location }
        assertEquals(MurderMystery.WINDOW_TILE, at())
        quest.window(p)
        assertEquals(MurderMystery.DAGGER_TILE, at())
        a.bag.add(MurderMystery.DAGGER)
        assertEquals(MurderMystery.SACKS_TILE, at())
        a.bag.add(Items.KILLERS_PRINT)
        assertEquals(Npcs.POISON_SALESMAN, quest.helperStep(p, 1)!!.npc)
        quest.heardBuyers(p)
        assertEquals(Suspect.BOB.npc, quest.helperStep(p, 1)!!.npc)
        quest.heardClaim(p, Suspect.BOB)
        assertEquals(Suspect.BOB.spotTile, at())
        quest.investigate(p, Suspect.BOB)
        assertEquals(Npcs.GUARD_812, quest.helperStep(p, 1)!!.npc)
        assertTrue(quest.getObjective(p, 1).objectives.none { it.contains("- whose") })
    }

    @Test
    fun everybodyInTheHouseCanBeQuestioned() {
        assertEquals(12, MurderTalk.INHABITANTS.size)
        val p = Account(1, Suspect.ANNA).player
        (MurderTalk.INHABITANTS + Npcs.GOSSIP + Npcs.POISON_SALESMAN).forEach { assertNotNull(quest.extraDialogue(p, 1, it), "npc $it") }
        assertNull(quest.extraDialogue(p, 1, Npcs.KING_ARTHUR))
    }
}
