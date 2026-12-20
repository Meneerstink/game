package gg.rsmod.plugins.content.skills.construction.mahogany

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.nio.file.Paths

/**
 * SPELER-20261220-3: Phials (Rimmington) exchanges real banknotes for 5 coins an item, but never food or potions (Deadman: noted
 * food only at a bank, with the eat delay) - also not the OSRS-imported ones - and never a note whose link is broken.
 */
class PhialsExchangeTests {
    private fun note(id: Int): Int = DEFINITIONS.get(ItemDef::class.java, id).noteLinkId

    @Test
    fun `planks and bones are exchanged`() {
        for (id in listOf(Items.MAHOGANY_PLANK, Items.PLANK, Items.DRAGON_BONES)) {
            val noted = note(id)
            assertTrue("item $id has a banknote", noted > 0)
            assertNull("noted $id: Phials exchanges it", PhialsExchange.refusal(DEFINITIONS, noted))
            assertEquals("noted $id becomes $id", id, PhialsExchange.unnoted(DEFINITIONS, noted))
        }
    }

    @Test
    fun `noted food and potions are refused`() {
        for (id in listOf(Items.SHARK, Items.SARADOMIN_BREW_4, Items.SUPER_RESTORE_4, Items.MONKFISH)) {
            val noted = note(id)
            assertTrue("item $id has a banknote", noted > 0)
            assertEquals("noted $id", PhialsExchange.NO_FOOD, PhialsExchange.refusal(DEFINITIONS, noted))
        }
    }

    @Test
    fun `an unnoted item is refused`() {
        assertEquals(PhialsExchange.NOT_A_NOTE, PhialsExchange.refusal(DEFINITIONS, Items.MAHOGANY_PLANK))
    }

    @Test
    fun `no banknote in the whole cache turns into food, a drink or another item`() {
        // The class: every noted item of both the 667 and the OSRS-imported range. What Phials exchanges is a real note of an item
        // without an Eat or Drink option, and he gives exactly the item the note links to.
        var exchanged = 0
        for (id in 0 until DEFINITIONS.getCount(ItemDef::class.java)) {
            val def = DEFINITIONS.getNullable(ItemDef::class.java, id) ?: continue
            if (!def.noted) continue
            if (PhialsExchange.refusal(DEFINITIONS, id) != null) continue
            exchanged++
            val real = PhialsExchange.unnoted(DEFINITIONS, id)
            assertNotEquals("note $id exchanged: it has an item", null, real)
            val realDef = DEFINITIONS.get(ItemDef::class.java, real!!)
            assertTrue("note $id -> $real is not itself a note", !realDef.noted)
            assertEquals("note $id -> $real links back", id, realDef.noteLinkId)
            assertTrue(
                "note $id -> $real '${realDef.name}' is not food or a drink (${realDef.inventoryMenu.toList()})",
                realDef.inventoryMenu.none { it.equals("Eat", true) || it.equals("Drink", true) },
            )
        }
        assertTrue("Phials still exchanges thousands of notes, saw $exchanged", exchanged > 1000)
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            assertNotEquals(0, DEFINITIONS.getCount(ItemDef::class.java))
        }
    }
}
