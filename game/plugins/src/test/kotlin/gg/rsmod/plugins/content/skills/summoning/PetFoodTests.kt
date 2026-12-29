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
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.BeforeClass
import java.io.File
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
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
    private val world = mockk<World>(relaxed = true)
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
            every { world.npcs.contains(pet) } returns true
        }

    private fun hold(item: Int) {
        every { pack[3] } returns Item(item)
        every { pack.remove(item = item, amount = any(), assureFullRemoval = any(), beginSlot = 3) } returns ItemTransaction(1, 1, emptyList())
    }

    private fun feed(item: Int) = PetFood.feed(owner, pet, item, 3)

    @Test
    fun `a shark heals the pet by what it heals a player and is eaten`() {
        hold(Items.SHARK)
        assertEquals(PetFood.Result.FED, feed(Items.SHARK))
        assertEquals(100 + assertNotNull(PetFood.meal(Items.SHARK, 99)).heals, hitpoints)
        verify(exactly = 1) { pack.remove(item = Items.SHARK, amount = any(), assureFullRemoval = any(), beginSlot = 3) }
        assertTrue(timers.has(FOOD_DELAY), "a bite takes its time")
        assertEquals(PetFood.Result.WAIT, feed(Items.SHARK))
    }

    @Test
    fun `never above his maximum, and with all his hitpoints he takes nothing`() {
        hold(Items.SHARK)
        hitpoints = 210
        assertEquals(PetFood.Result.FED, feed(Items.SHARK))
        assertEquals(211, hitpoints)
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

    @Test
    fun `every kind of food is food, also what a pet likes to see, and a sword is not`() {
        assertTrue(PetFood.ITEMS.size > 100, "${PetFood.ITEMS.size}")
        for (item in PetFood.ITEMS) assertTrue(assertNotNull(PetFood.meal(item, 99), "$item").heals >= 1, "$item")
        assertTrue(Items.COOKED_MEAT in PetFood.ITEMS)
        assertNull(PetFood.meal(Items.DRAGON_SCIMITAR, 99))
    }
}
