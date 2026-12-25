package gg.rsmod.plugins.content.items

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.items.EnchantedLyre.Fish
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** DIARIES-OSRS 61-65, OSRS Wiki "Enchanted lyre" / "Enchanted lyre(i)". */
class EnchantedLyreTests {
    private val noted = Fish.values().map { it.noted }

    private fun player(fremennik: Int = 0): Player {
        val defs = mockk<DefinitionSet>()
        every { defs.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).also { d -> d.stacks = d.id in noted } }
        val p = mockk<Player>(relaxed = true)
        val inv = ItemContainer(defs, 28, ContainerStackType.NORMAL)
        val eq = ItemContainer(defs, 14, ContainerStackType.NORMAL)
        val attr = AttributeMap()
        every { p.inventory } returns inv
        every { p.equipment } returns eq
        every { p.attr } returns attr
        if (fremennik > 0) Diaries.setClaimed(p, Diaries.Diary.FREMENNIK, fremennik)
        return p
    }

    @Test fun `shark ray and turtle give 2 3 and 4 charges and one more with the easy diary`() {
        for ((tier, extra) in listOf(0 to 0, 1 to 1, 4 to 1)) {
            for ((fish, charges) in listOf(Fish.SHARK to 2, Fish.MANTA_RAY to 3, Fish.SEA_TURTLE to 4)) {
                val p = player(tier)
                p.inventory.add(Items.LYRE)
                p.inventory.add(fish.raw, 2)
                assertTrue(EnchantedLyre.offerOne(p, fish).startsWith("I offer"))
                assertTrue(p.inventory.contains(EnchantedLyre.CHARGED[charges + extra - 1]), "$fish tier $tier")
                assertFalse(p.inventory.contains(Items.LYRE))
                assertEquals(1, p.inventory.getItemCount(fish.raw))
            }
        }
    }

    @Test fun `a bass needs the worn ring of charos and without a lyre no fish is taken`() {
        val p = player()
        p.inventory.add(Items.LYRE)
        p.inventory.add(Items.RAW_BASS)
        assertTrue(EnchantedLyre.offerOne(p, Fish.BASS).startsWith("A raw bass?"))
        assertEquals(1, p.inventory.getItemCount(Items.RAW_BASS))
        p.equipment[12] = Item(Items.RING_OF_CHAROS_A)
        assertTrue(EnchantedLyre.offerOne(p, Fish.BASS).startsWith("I offer"))
        assertTrue(p.inventory.contains(Items.ENCHANTED_LYRE_2))

        p.inventory.add(Items.RAW_SHARK)
        assertEquals(EnchantedLyre.NO_LYRE, EnchantedLyre.offerOne(p, Fish.SHARK), "an enchanted lyre cannot bear another enchantment")
        assertEquals(1, p.inventory.getItemCount(Items.RAW_SHARK))
    }

    @Test fun `every song costs one charge and the last one leaves a plain lyre`() {
        var lyre = Items.ENCHANTED_LYRE_5
        val seen = generateSequence { EnchantedLyre.after(lyre).also { lyre = it } }.take(5).toList()
        assertEquals(
            listOf(Items.ENCHANTED_LYRE_4, Items.ENCHANTED_LYRE_3, Items.ENCHANTED_LYRE_2, Items.ENCHANTED_LYRE_1, Items.LYRE),
            seen,
        )
        assertEquals(EnchantedLyre.PERMANENT, EnchantedLyre.after(EnchantedLyre.PERMANENT))
    }

    @Test fun `the hard diary opens Waterbirth and the elite diary the two western isles`() {
        val names = { tier: Int -> EnchantedLyre.destinations(player(tier)).map { it.name } }
        assertEquals(listOf("Rellekka"), names(0))
        assertEquals(listOf("Rellekka"), names(2))
        assertEquals(listOf("Rellekka", "Waterbirth Island"), names(3))
        assertEquals(listOf("Rellekka", "Waterbirth Island", "Jatizso", "Neitiznot"), names(4))
    }

    @Test fun `the permanent enchantment asks for 1000 of each and 200 less per diary tier`() {
        assertEquals(listOf(1000, 800, 600, 400, 200), (0..4).map(EnchantedLyre::required))
    }

    @Test fun `the offering may come in parts and never takes more than needed`() {
        val p = player(4)
        assertFalse(EnchantedLyre.offerAll(p))
        p.inventory.add(Items.RAW_SHARK_NOTED, 150)
        p.inventory.add(Items.RAW_BASS_NOTED, 500)
        assertTrue(EnchantedLyre.offerAll(p))
        assertEquals(50, EnchantedLyre.stillNeeded(p, Fish.SHARK))
        assertEquals(0, EnchantedLyre.stillNeeded(p, Fish.BASS))
        assertEquals(300, p.inventory.getItemCount(Items.RAW_BASS_NOTED))
        assertFalse(EnchantedLyre.permanent(p))
        assertFalse(EnchantedLyre.teleports(p, EnchantedLyre.PERMANENT))

        p.inventory.add(Items.RAW_SHARK_NOTED, 45)
        p.inventory.add(Items.RAW_SHARK, 5) // not noted counts too
        p.inventory.add(Items.RAW_MANTA_RAY_NOTED, 200)
        p.inventory.add(Items.RAW_SEA_TURTLE_NOTED, 201)
        p.inventory.add(Items.LYRE)
        assertTrue(EnchantedLyre.offerAll(p))
        assertEquals(1, p.inventory.getItemCount(Items.RAW_SEA_TURTLE_NOTED))
        assertEquals(0, p.inventory.getItemCount(Items.RAW_SHARK))
        assertTrue(EnchantedLyre.permanent(p))
        assertTrue(EnchantedLyre.bless(p))
        assertTrue(p.inventory.contains(EnchantedLyre.PERMANENT))
        assertTrue(EnchantedLyre.teleports(p, EnchantedLyre.PERMANENT))
        assertFalse(EnchantedLyre.bless(p), "no plain lyre left")
    }
}
