package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.BeforeClass
import java.io.File
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PETHD-2912 (owner 2026-12-29: "elke soort food kunnen gebruiken op de battlepet als die minder HP heeft"). */
class PetFoodTests {
    companion object {
        private val DIR = File("../../data/cfg/pets")

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
        }
    }

    private var hitpoints = 100
    private var cycle = 1000
    private val said = mutableListOf<String>()
    private val world = mockk<World>(relaxed = true).also { every { it.currentCycle } answers { cycle }; every { it.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, any()) } returns null }
    private val pack = mockk<ItemContainer>(relaxed = true)
    private val timers = TimerMap()
    private val pet =
        mockk<Npc>(relaxed = true).also {
            every { it.id } returns assertNotNull(UniquePet.SCRAP.variant).npc
            every { it.isDead() } returns false
            every { it.getMaximumLifepoints() } returns UniquePet.SCRAP.hitpoints
            every { it.getCurrentLifepoints() } answers { hitpoints }
            every { it.setCurrentLifepoints(any()) } answers { hitpoints = firstArg() }
        }
    private val owner =
        mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap().also { a -> a[Pets.PET_ATTR] = WeakReference(pet) }
            every { it.timers } returns timers
            every { it.inventory } returns pack
            every { it.write(*anyVararg()) } answers {
                args.flatMap { a -> (a as? Array<*>)?.toList() ?: listOf(a) }.filterIsInstance<gg.rsmod.game.message.impl.MessageGameMessage>().forEach { m -> said += m.message }
            }
            every { world.npcs.contains(pet) } returns true
        }

    private fun hold(item: Int) {
        every { pack[3] } returns Item(item)
        every { pack.remove(item = item, amount = any(), assureFullRemoval = any(), beginSlot = 3) } returns ItemTransaction(1, 1, emptyList())
    }

    private val monster = mockk<Npc>(relaxed = true).also { every { it.owner } returns null }

    private fun fightsMonster() = PetFood.fought(owner, monster)

    /** Another player, his familiar or battle pet. */
    private fun enemy() = mockk<Player>(relaxed = true).also { every { it.world } returns world; every { it.attr } returns AttributeMap() }

    private fun follower(of: Player) = mockk<Npc>(relaxed = true).also { every { it.owner } returns of; every { it.publicOwner } returns true }

    /** Whether a shark goes in now; the same shark, the same hunger every time. */
    private fun eats(safe: Boolean = false): Boolean {
        hold(Items.SHARK)
        hitpoints = 100
        timers.remove(FOOD_DELAY)
        said.clear()
        mockkObject(AreaState)
        try {
            every { AreaState.isSafe(any(), any()) } returns safe
            return feed(Items.SHARK) == PetFood.Result.FED
        } finally {
            unmockkObject(AreaState)
        }
    }

    private fun feed(item: Int) = PetFood.feed(owner, pet, item, 3)

    @Test
    fun `a shark heals the pet by what it heals a player and is eaten`() {
        hold(Items.SHARK)
        fightsMonster()
        assertEquals(PetFood.Result.FED, feed(Items.SHARK))
        assertEquals(100 + assertNotNull(PetFood.meal(Items.SHARK, 99)).heals, hitpoints)
        verify(exactly = 1) { pack.remove(item = Items.SHARK, amount = any(), assureFullRemoval = any(), beginSlot = 3) }
        assertTrue(timers.has(FOOD_DELAY), "a bite takes its time")
        assertEquals(PetFood.Result.WAIT, feed(Items.SHARK))
    }

    @Test
    fun `never above his maximum, and with all his hitpoints he takes nothing`() {
        hold(Items.SHARK)
        fightsMonster()
        hitpoints = 219
        assertEquals(PetFood.Result.FED, feed(Items.SHARK))
        assertEquals(220, hitpoints)
        timers.remove(FOOD_DELAY)
        assertEquals(PetFood.Result.NOT_HUNGRY, feed(Items.SHARK))
        verify(exactly = 1) { pack.remove(item = any(), amount = any(), assureFullRemoval = any(), beginSlot = any()) }
    }

    @Test
    fun `a dead pet and somebody else's pet eat nothing`() {
        hold(Items.SHARK)
        hitpoints = 0
        assertEquals(PetFood.Result.WAIT, feed(Items.SHARK))
        hitpoints = 100
        val other = mockk<Npc>(relaxed = true).also { every { it.id } returns assertNotNull(UniquePet.SCRAP.variant).npc }
        assertEquals(PetFood.Result.NOT_YOURS, PetFood.feed(owner, other, Items.SHARK, 3))
        assertEquals(100, hitpoints)
    }

    /** PETS-TIERS-3012 (owner 2026-12-30: "je mag ze alleen te eten geven in pvm of in safezone"), his table. */
    @Test
    fun `he eats in a safe zone or in a fight with a monster, never in a fight with players`() {
        assertFalse(eats(), "standing about in dangerous land")
        assertEquals(listOf("You can only feed Scrap in a safe zone or while fighting monsters."), said)
        verify(exactly = 0) { pack.remove(item = any(), amount = any(), assureFullRemoval = any(), beginSlot = any()) }
        assertTrue(eats(safe = true))
        every { pet.owner } returns owner
        every { pet.publicOwner } returns true
        val other = enemy()
        val fights =
            mapOf(
                "a player" to { PetFood.fought(owner, other) },
                "hit by a player" to { PetFood.fought(other, owner) },
                "his pet hit by a player" to { PetFood.fought(other, pet) },
                "a familiar or battle pet" to { PetFood.fought(pet, follower(other)) },
                "hit by a familiar or battle pet" to { PetFood.fought(follower(other), owner) },
            )
        for ((what, fight) in fights) {
            cycle += 100
            fight()
            PetFood.fought(pet, monster)
            assertFalse(eats(), what)
            assertFalse(eats(safe = true), "$what, in a safe zone")
            assertEquals(listOf("Scrap can't eat during a PvP fight."), said)
            cycle += PetFood.FIGHT_TICKS
            assertTrue(eats(safe = true), "$what, ten seconds ago")
            assertFalse(eats())
        }
        for (fight in listOf({ PetFood.fought(owner, monster) }, { PetFood.fought(pet, monster) }, { PetFood.fought(monster, pet) }, { PetFood.fought(monster, owner) })) {
            cycle += 100
            assertFalse(eats())
            fight()
            assertTrue(eats())
        }
        // A quest monster of his own is a monster, his own pet no enemy.
        cycle += 100
        PetFood.fought(owner, pet)
        assertFalse(eats())
        PetFood.fought(mockk<Npc>(relaxed = true).also { every { it.owner } returns owner; every { it.publicOwner } returns false }, owner)
        assertTrue(eats())
    }

    @Test
    fun `one of seven lines when he eats, with what he ate and what it gave`() {
        assertEquals(7, PetMessages.EATS.size)
        for (line in PetMessages.EATS) {
            assertTrue(PetMessages.fed(line, "Shark", 20).endsWith(": +20 hitpoints!"), line)
            assertTrue(PetMessages.fed(line, "Shark", 1).endsWith(": +1 hitpoint!"), line)
            assertFalse(Regex("[{}]").containsMatchIn(PetMessages.fed(line, "Shark", 20).replace("{p}", "Scrap")), line)
        }
        assertEquals("One shark GONE. {p} didn't even chew: +20 hitpoints!", PetMessages.fed(PetMessages.EATS[0], "Shark", 20))
        assertEquals(listOf("cake", "meat pie", "cooked karambwan"), listOf("2/3 cake", "Half a meat pie", "Cooked karambwan").map(PetMessages::dish))
    }

    @Test
    fun `every kind of food is food, also what a pet likes to see, and a sword is not`() {
        assertTrue(PetFood.ITEMS.size > 100, "${PetFood.ITEMS.size}")
        for (item in PetFood.ITEMS) assertTrue(assertNotNull(PetFood.meal(item, 99), "$item").heals >= 1, "$item")
        assertTrue(Items.COOKED_MEAT in PetFood.ITEMS)
        assertNull(PetFood.meal(Items.DRAGON_SCIMITAR, 99))
    }
}
