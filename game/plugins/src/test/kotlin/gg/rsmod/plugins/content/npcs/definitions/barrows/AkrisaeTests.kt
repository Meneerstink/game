package gg.rsmod.plugins.content.npcs.definitions.barrows

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows.Brother
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Akrisae the Doomed (owner 2027-01-02): his prayers, his grave and his place in the chest, by the 2011/2012 wiki. */
class AkrisaeTests {
    private var cycle = 1000

    private fun akrisae(): Npc {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns AkrisaeFight.NPC
        every { npc.world } returns world
        every { npc.attr } returns AttributeMap()
        every { npc.timers } returns TimerMap()
        every { npc.combatDef.attackSpeed } returns 5
        return npc
    }

    private fun player(vararg killed: Brother): Player {
        val player = mockk<Player>(relaxed = true)
        val attrs = AttributeMap()
        every { player.attr } returns attrs
        killed.forEach { attrs[it.killedAttr] = true }
        return player
    }

    @Test
    fun `he prays against a style after 15 damage of it, shows that prayer and skips an attack`() {
        val npc = akrisae()
        assertEquals(14, AkrisaeFight.damageTaken(npc, CombatClass.MELEE, 14))
        assertEquals(10, AkrisaeFight.damageTaken(npc, CombatClass.RANGED, 10), "every style counts for itself")
        assertNull(AkrisaeFight.prayed(npc))
        npc.timers[ATTACK_DELAY] = 2
        assertEquals(1, AkrisaeFight.damageTaken(npc, CombatClass.MELEE, 1), "the hit that makes him pray still counts")
        assertEquals(CombatClass.MELEE, AkrisaeFight.prayed(npc))
        verify { npc.setTransmogId(14298) }
        assertEquals(7, npc.timers[ATTACK_DELAY])
        assertEquals(0, AkrisaeFight.damageTaken(npc, CombatClass.MELEE, 40))
        assertEquals(30, AkrisaeFight.damageTaken(npc, CombatClass.MAGIC, 30))
        assertEquals(CombatClass.MAGIC, AkrisaeFight.prayed(npc))
        verify { npc.setTransmogId(14300) }
        assertEquals(20, AkrisaeFight.damageTaken(npc, CombatClass.MELEE, 20))
    }

    @Test
    fun `in a long fight his prayer runs out`() {
        val npc = akrisae()
        AkrisaeFight.damageTaken(npc, CombatClass.RANGED, 15)
        cycle += AkrisaeFight.TICKS_PER_POINT * (AkrisaeFight.PRAYER_POINTS - 1)
        assertEquals(0, AkrisaeFight.damageTaken(npc, CombatClass.RANGED, 20))
        assertEquals(1, AkrisaeFight.points(npc))
        cycle += AkrisaeFight.TICKS_PER_POINT
        assertEquals(20, AkrisaeFight.damageTaken(npc, CombatClass.RANGED, 20))
        assertEquals(20, AkrisaeFight.damageTaken(npc, CombatClass.RANGED, 20), "no points, no new prayer")
        verify { npc.setTransmogId(-1) }
        AkrisaeFight.doom(npc, player(), 30)
        assertEquals(6, AkrisaeFight.points(npc), "his own Doom gives a fifth of the damage back")
    }

    @Test
    fun `Doom takes a third of the damage from the player and he says so`() {
        val npc = akrisae()
        val target = player()
        AkrisaeFight.doom(npc, target, 30)
        verify { target.decreasePrayerPoints(10) }
        verify { npc.forceChat("Ahh, more prayers.") }
    }

    @Test
    fun `he fights with Torag's swing in melee and hits up to 34`() {
        NpcAttacks.load(File("../../data/cfg/npcs/npc-attacks.json"))
        val attack = NpcAttacks.rowFor(AkrisaeFight.NPC)!!.attacks.single()
        assertEquals(2068, attack.anim)
        assertEquals(1, attack.range)
        assertEquals(listOf("crush" to 340), attack.hits.map { it.offense to it.max })
    }

    @Test
    fun `his grave wakes him, he never hides the tunnel and digging at Verac leads to both`() {
        assertEquals(6, Brother.SIX.size)
        assertFalse(Brother.AKRISAE in Brother.SIX)
        assertEquals(Brother.VERAC, Brother.byHill(Tile(3557, 3297, 0)))
        assertEquals(Brother.VERAC.crypt, Brother.AKRISAE.crypt)
        assertEquals(Barrows.SearchResult.WAKE_BROTHER, Barrows.searchResult(player(), Brother.AKRISAE))
        assertEquals(Barrows.SearchResult.NOTHING, Barrows.searchResult(player(Brother.AKRISAE), Brother.AKRISAE))
        assertTrue(Barrows.underground(Brother.AKRISAE.spawn))
        assertFalse(Barrows.inTunnels(Brother.AKRISAE.spawn))
        assertTrue(Barrows.inTunnels(Tile(3551, 9690, 0)))
        assertEquals(4771, Barrows.headValue(Brother.VERAC, Brother.VERAC.spawn), "the crypt face in the new crypt")
    }

    @Test
    fun `his pieces are in the chest only after beating him, with the same chance per roll`() {
        fun reward(vararg killed: Brother): List<Int> {
            val world = mockk<World>()
            every { world.random(any<Int>()) } returns 0
            val player = player(*killed)
            every { player.world } returns world
            return Barrows.reward(player).map { it.id }
        }
        repeat(200) { assertTrue(reward(*Brother.SIX.toTypedArray()).none { it in Barrows.AKRISAE }) }
        val seen = (1..400).flatMap { reward(*Brother.values()).also { items -> assertEquals(7, items.size, "still seven rolls") } }.toSet()
        assertTrue(seen.containsAll(Barrows.AKRISAE))
        assertEquals(2, reward(Brother.AKRISAE).size, "one brother: two rolls, all from him")
        assertTrue(reward(Brother.AKRISAE).all { it in Barrows.AKRISAE })
    }

    @Test
    fun `a battle pet of a beaten brother is 1 in 2,000 with six, 1 in 1,500 with all seven and nothing below six`() {
        assertEquals(listOf(null, null, null, null, null, null, 2_000, 1_500), (0..7).map { BarrowsChestPets.oneIn(it) })
    }

    @Test
    fun `a won pet stays his without Legendary and is not won twice`() {
        gg.rsmod.plugins.content.skills.summoning.Pets.load(File("../../data/cfg/pets/pets.tsv"), File("../../data/cfg/pets/pet_tiers.tsv"), File("../../data/cfg/pets/pets_667.tsv"))
        assertEquals(Brother.SIX.toSet(), BarrowsChestPets.PETS.keys, "every brother with a pet in the table")
        val player = player()
        val dharok = BarrowsChestPets.PETS.getValue(Brother.DHAROK)
        io.mockk.mockkObject(gg.rsmod.plugins.content.skills.summoning.Pets)
        try {
            every { gg.rsmod.plugins.content.skills.summoning.Pets.owns(any(), any()) } returns false
            every { gg.rsmod.plugins.content.skills.summoning.Pets.award(any(), any(), any(), any(), any()) } returns null
            assertFalse(BarrowsChestPets.won(player, dharok.pet))
            BarrowsChestPets.give(player, dharok)
            assertTrue(BarrowsChestPets.won(player, dharok.pet))
            val left = BarrowsChestPets.candidates(player, Brother.SIX)
            assertEquals(5, left.size)
            assertFalse(dharok in left)
            assertTrue(BarrowsChestPets.candidates(player, listOf(Brother.DHAROK)).isEmpty())
            // Everything he has through Legendary counts again, so that it can become his for good.
            every { gg.rsmod.plugins.content.skills.summoning.Pets.owns(any(), any()) } returns true
            assertEquals(5, BarrowsChestPets.candidates(player, Brother.SIX).size)
        } finally {
            io.mockk.unmockkObject(gg.rsmod.plugins.content.skills.summoning.Pets)
        }
    }
}
