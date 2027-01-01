package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.SkinColours
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** INTRO-NIEUW/18: the generated window ids fit the tables the server fills them from (gen_layout.py output). */
class CharacterCreatorUiTests {
    private val ui = CharacterCreatorUi

    @Test
    fun `skin rows match the skin tiers`() {
        // Goblin became free on 1-1-2027 and stayed on its component among the six of 22-27
        val crazyFree = CharacterCreator.freeExtras.count { it !in SkinColours.UNLOCK_BITS }
        assertEquals(12 + crazyFree, ui.SKIN_FREE_ON.size)
        assertEquals(ui.SKIN_FREE_ON.size, ui.SKIN_FREE_CLICK.size)
        assertEquals(SkinColours.indicesOf(SkinColours.Tier.MEMBER).size, ui.SKIN_MEMBER_CLICK.size)
        assertEquals(SkinColours.UNLOCK_BITS.count(), ui.SKIN_UNLOCK_CLICK.size)
        assertTrue(SkinColours.indicesOf(SkinColours.Tier.UNLOCK).all { it in SkinColours.UNLOCK_BITS })
    }

    @Test
    fun `every playable extra skin has a podium spotlight`() {
        (SkinColours.indicesOf(SkinColours.Tier.MEMBER) + SkinColours.indicesOf(SkinColours.Tier.UNLOCK) +
            SkinColours.indicesOf(SkinColours.Tier.FREE).filter { it >= SkinColours.FIRST_EXTRA })
            .forEach { assertTrue(it in ui.PODIUM_SKIN, "skin $it has no podium") }
    }

    @Test
    fun `one look tile per legendary look`() {
        assertEquals(LegendaryLooks.LOOKS.size, ui.LOOK_CLICK.size)
        assertEquals(LegendaryLooks.LOOKS.size, ui.LOOK_SEL.size)
        assertEquals(LegendaryLooks.LOOKS.size, ui.LOOK_TEXT.size)
        // CHARCUST-SETS-1912: every tile has its own components
        val all = ui.LOOK_CLICK.toList() + ui.LOOK_SEL.toList() + ui.LOOK_TEXT.toList()
        assertEquals(all.size, all.distinct().size)
    }

    @Test
    fun `CHARCUST-SETS-1912 nine looks with short tile names that fit a 49 px tile`() {
        assertEquals(9, LegendaryLooks.LOOKS.size)
        assertEquals(
            listOf("Toxic", "Frost", "Void", "Gilded", "Mummy", "Pharaoh", "Ghost", "Ecto", "Shadow"),
            LegendaryLooks.LOOKS.map { it.tile },
        )
        LegendaryLooks.LOOKS.forEach { assertTrue(it.tile.length <= 7, it.name) }
    }

    @Test
    fun `style lists are complete and every part maps to a list`() {
        ui.LISTS.forEach { l ->
            assertEquals(l.names.size, l.radio.size, l.key)
            assertEquals(l.names.size, l.text.size, l.key)
            assertEquals(l.names.size, l.click.size, l.key)
        }
        for (female in listOf(false, true)) {
            for (part in CharacterCreator.PART_HAIR..CharacterCreator.PART_LEGS) {
                val key = CharacterCreator.listKey(part, female) ?: continue
                assertTrue(ui.LISTS.any { it.key == key }, key)
            }
        }
        ui.COLOURS.values.forEach { assertEquals(16, it.click.size) }
    }

    @Test
    fun `colour swatches use the design's enum keys`() {
        // INTRO-NIEUW/35: hair = hairdresser keys 0-15; top/legs = the Thessalia grid rows (keys 164-179 / 180-195), not keys 0-15
        assertEquals((0..15).toList(), (0..15).map { CharacterCreator.colourKey("hair", it) })
        assertEquals((164..179).toList(), (0..15).map { CharacterCreator.colourKey("top", it) })
        assertEquals((180..195).toList(), (0..15).map { CharacterCreator.colourKey("legs", it) })
    }

    @Test
    fun `parts and their click areas line up`() {
        assertEquals(listOf("Skin", "Hair", "Beard", "Top", "Arms", "Hands", "Legs"), ui.PARTS)
        listOf(ui.PART_ON, ui.PART_OFF, ui.PART_TEXT, ui.PART_CLICK).forEach { assertEquals(ui.PARTS.size, it.size) }
    }

    @Test
    fun `the first look only uses styles that exist in the lists`() {
        CharacterCreator.START_STYLES.forEach { (key, names) ->
            val list = CharacterCreator.styleList(key)
            names.forEach { assertTrue(it in list.names, "$key has no style '$it'") }
        }
    }
}
