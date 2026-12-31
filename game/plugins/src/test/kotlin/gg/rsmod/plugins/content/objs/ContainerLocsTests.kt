package gg.rsmod.plugins.content.objs

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Night run 26-12: the cache rows below are copied from object_inventory.csv. */
class ContainerLocsTests {
    private val rows =
        listOf(
            loc(367, "Cupboard", 1, 2, "Open"), loc(368, "Cupboard", 1, 2, "Open"), loc(369, "Large cupboard", 2, 3, "Open"),
            loc(370, "Open Cupboard", 1, 2, "", "Search", "Shut"), loc(371, "Cupboard", 1, 2, "", "Search", "Shut"),
            loc(372, "Large open cupboard", 2, 3, "", "Search", "Close"),
            loc(375, "Closed chest", 1, 1, "Open"), loc(376, "Closed chest", 1, 1, "Open"), loc(377, "Closed chest", 1, 1, "Open"),
            loc(378, "Open chest", 1, 1, "", "Search", "Shut"), loc(379, "Open chest", 1, 1, "", "Search", "Shut"), loc(380, "Bookcase", 1, 2, "Search"),
            loc(2191, "Chest", 1, 1, "Open"), loc(2194, "Chest", 1, 1, "Search", "Close"),
            loc(2566, "Chest", 1, 1, "Open", "Search for traps"), loc(2567, "Chest", 1, 1, "Search", "Close"),
            loc(4111, "Bronze Chest", 1, 1, "Open"),
            loc(32009, "Open chest", 1, 1, "Search", "Close"), loc(32010, "Closed chest", 1, 1, "Open"), loc(2995, "Closed chest", 1, 1, "Open"),
        ).associateBy { it.id }

    private val definitions = mockk<DefinitionSet> { every { getNullable(ObjectDef::class.java, any()) } answers { rows[secondArg()] } }

    private fun loc(id: Int, name: String, width: Int, length: Int, vararg options: String) =
        ObjectDef(id).also {
            it.name = name
            it.width = width
            it.length = length
            options.forEachIndexed { i, option -> it.options[i] = option }
        }

    @Test
    fun `a closed form finds its open one and back`() {
        assertEquals(listOf(370, 371, 372), listOf(367, 368, 369).map { ContainerLocs.openForm(definitions, it) })
        assertEquals(listOf(378, 379), listOf(375, 376).map { ContainerLocs.openForm(definitions, it) })
        assertEquals(378, ContainerLocs.openForm(definitions, 377), "380 is a bookcase: the nearest open chest")
        assertEquals(2194, ContainerLocs.openForm(definitions, 2191))
        assertEquals(368, ContainerLocs.closedForm(definitions, 371))
        assertEquals(375, ContainerLocs.closedForm(definitions, 378), "377 opens as 378 too, but 375 is its own form")
        assertEquals(2191, ContainerLocs.closedForm(definitions, 2194))
    }

    @Test
    fun `a closed form whose open one stands elsewhere in the cache opens too`() {
        assertEquals(listOf(32009, 378), listOf(32010, 2995).map { ContainerLocs.openForm(definitions, it) })
    }

    @Test
    fun `trapped chests and chests without an open form are left alone`() {
        assertNull(ContainerLocs.openForm(definitions, 2566))
        assertNull(ContainerLocs.openForm(definitions, 4111))
        assertNull(ContainerLocs.openForm(definitions, 378))
    }

    @Test
    fun `only containers are searched`() {
        assertEquals("crate", ContainerLocs.searchNoun("Crate"))
        assertEquals("chest", ContainerLocs.searchNoun("Open chest"))
        assertEquals("large cupboard", ContainerLocs.searchNoun("Large cupboard"))
        assertNull(ContainerLocs.searchNoun("Wall"))
        assertNull(ContainerLocs.searchNoun("Dead tree"))
    }
}
