package gg.rsmod.game.model

import gg.rsmod.game.tools.importer.AnkouLookKitTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** INTRO-NIEUW/17 + CHARCUST-SETS-1912: Legendary Looks = eigen kits 652-777; een kit per lichaamsdeel (punt 28: uitrusting bedekt alleen zijn deel). */
class LegendaryLooksTests {
    @Test
    fun `kit ids start after the 652 cache kits and do not overlap`() {
        assertEquals(652, LegendaryLooks.kitId(0, false, 0))
        assertEquals(659, LegendaryLooks.kitId(0, true, 0))
        assertEquals(777, LegendaryLooks.LAST_KIT)  // CHARCUST-SETS-1912: 9 looks x 2 x 7 parts = 652..777
        val all = LegendaryLooks.LOOKS.flatMap { l -> listOf(false, true).flatMap { f -> LegendaryLooks.looksFor(l.index, f).toList() } }
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.all(LegendaryLooks::isLegendaryKit))
        assertFalse(LegendaryLooks.isLegendaryKit(651))
        assertFalse(LegendaryLooks.isLegendaryKit(778))
    }

    @Test
    fun `whole look is recognised, a mix is not`() {
        val toxic = LegendaryLooks.looksFor(0, false)
        assertEquals("Toxic Ankou", LegendaryLooks.lookOf(toxic, false)!!.name)
        assertNull(LegendaryLooks.lookOf(toxic, true))
        val mixed = toxic.copyOf().also { it[2] = 18 }
        assertNull(LegendaryLooks.lookOf(mixed, false))
    }

    @Test
    fun `every kit encodes its own body part, female parts are 7-13, jaw has no model`() {
        LegendaryLooks.LOOKS.forEach { l ->
            listOf(false, true).forEach { female ->
                (0 until LegendaryLooks.PARTS).forEach { part ->
                    val (bodyPart, models) = AnkouLookKitTool.decodeCheck(AnkouLookKitTool.encode(l.index, female, part))
                    assertEquals(part + if (female) 7 else 0, bodyPart)
                    if (part == 1) assertEquals(0, models) else assertTrue(models >= 1)
                }
            }
        }
    }

    @Test
    fun `recolour keeps a valid hsl16 and changes the hue to the look`() {
        val toxic = AnkouLookKitTool.LOOKS[0]
        AnkouLookKitTool.SOURCE_COLOURS.forEach { src ->
            val c = AnkouLookKitTool.recolour(src, toxic)
            assertTrue(c in 0..0xFFFF)
            assertEquals(19, c shr 10)
            assertTrue((c and 127) <= 120)
        }
    }

    @Test
    fun `every look has a skin colour of its own hue and every kit maps back to its look`() {
        LegendaryLooks.LOOKS.forEach { l ->
            val skin = SkinColours.byIndex(l.skin)!!
            val hue = Math.round(AnkouLookKitTool.LOOKS[l.index].hue * 64).toInt()
            assertTrue(kotlin.math.abs(skin.hsl.first - hue) <= 3, "${l.name}: skin ${skin.name} hue ${skin.hsl.first} vs $hue")
            listOf(false, true).forEach { female ->
                (0 until LegendaryLooks.PARTS).forEach { part ->
                    assertEquals(l, LegendaryLooks.lookOfKit(LegendaryLooks.kitId(l.index, female, part)))
                }
            }
        }
        assertEquals(null, LegendaryLooks.lookOfKit(LegendaryLooks.FIRST_KIT - 1))
        assertEquals(null, LegendaryLooks.lookOfKit(LegendaryLooks.LAST_KIT + 1))
    }
}
