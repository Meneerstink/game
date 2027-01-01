package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import io.mockk.every
import io.mockk.spyk
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20270101-9 (owner 1-1-2027): "de sigils die bonuses geven zijn niet te zien in het venster show equipment stats". */
class EquipmentBonusWindowTests {
    /** Component of window 667 to its text, with these sigils attuned and nothing worn. */
    private fun window(vararg sigils: Sigil): Map<Int, String> {
        val texts = mutableMapOf<Int, String>()
        val player = spyk<Player>(BacklogBundleWorld.player())
        every { player.write(*anyVararg()) } answers {
            args.flatMap { (it as? Array<*>)?.toList() ?: listOf(it) }.filterIsInstance<IfSetTextMessage>().filter { it.parent == 667 }.forEach { texts[it.child] = it.text }
        }
        player.attr[Sigils.ATTUNED] = sigils.joinToString(",") { it.number.toString() }
        player.refreshBonuses()
        return texts
    }

    private fun changed(vararg sigils: Sigil): List<String> {
        val before = window()
        return window(*sigils).filter { (component, text) -> before[component] != text }.toSortedMap().values.toList()
    }

    @Test
    fun `an attuned sigil stands in the numbers of the window`() {
        assertEquals(listOf("Stab: +20", "Slash: +20", "Crush: +20", "Ranged: +20"), changed(Sigil.THE_RAMPART))
        assertEquals(listOf("Stab: +10", "Slash: +10", "Crush: +10", "Ranged: +10"), changed(Sigil.FORTIFICATION))
        assertEquals(listOf("Stab: +20", "Slash: +20", "Crush: +20", "Ranged: +20"), changed(Sigil.THE_RAMPART, Sigil.FORTIFICATION), "they do not stack")
        assertEquals(listOf("Stab: +5", "Slash: +5", "Crush: +5"), changed(Sigil.THE_FORMIDABLE_FIGHTER))
        assertEquals(listOf("Magic: +5"), changed(Sigil.THE_METICULOUS_MAGE))
        assertEquals(listOf("Ranged: +5"), changed(Sigil.THE_RIGOROUS_RANGER))
        assertEquals(emptyList(), changed(Sigil.LITHENESS))
    }

    @Test
    fun `every sigil in the game can be attuned by clicking it`() {
        val without =
            Sigil.available.filter { sigil ->
                val menu = BacklogBundleWorld.world.definitions.get(ItemDef::class.java, sigil.unattunedId).inventoryMenu
                menu.none { it.equals("attune", true) || it.equals("unlock", true) }
            }
        assertEquals(emptyList(), without.map { it.label })
        val stuck =
            Sigil.available.filter { sigil ->
                BacklogBundleWorld.world.definitions.get(ItemDef::class.java, sigil.attunedId).inventoryMenu.none { it.equals("unattune", true) }
            }
        assertEquals(emptyList(), stuck.map { it.label })
    }
}
