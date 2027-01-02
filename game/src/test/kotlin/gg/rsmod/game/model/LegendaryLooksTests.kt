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
        // 9 looks x 2 x 7 parts = 652..777, then the bare bodies, then the looks of 1-1-2027
        assertEquals(777, LegendaryLooks.kitId(8, true, 6))
        assertEquals((778..783).toList(), listOf(false, true).flatMap { listOf(BareKits.top(it), BareKits.arms(it), BareKits.legs(it)) })
        assertEquals(784, LegendaryLooks.kitId(9, false, 0))
        assertEquals(867, LegendaryLooks.LAST_KIT)
        assertEquals(LegendaryLooks.LAST_KIT + 1, LegendaryLooks.RETIRED_KITS.first)
        val all = LegendaryLooks.LOOKS.flatMap { l -> listOf(false, true).flatMap { f -> LegendaryLooks.looksFor(l.index, f).toList() } }
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.all(LegendaryLooks::isLegendaryKit))
        assertFalse(LegendaryLooks.isLegendaryKit(651))
        (778..783).forEach { assertFalse(LegendaryLooks.isLegendaryKit(it)) }
        assertFalse(LegendaryLooks.isLegendaryKit(868))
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
    fun `every kit encodes its own body part, female parts are 7-13, only the men whose head is open have a jaw`() {
        LegendaryLooks.LOOKS.forEach { l ->
            listOf(false, true).forEach { female ->
                (0 until LegendaryLooks.PARTS).forEach { part ->
                    val (bodyPart, models) = AnkouLookKitTool.decodeCheck(AnkouLookKitTool.encode(l.index, female, part))
                    assertEquals(part + if (female) 7 else 0, bodyPart)
                    val jaw = !female && l.name in listOf("Ghost", "Ecto Ghost", "Shadow Ghost", "Skeleton", "Blood Skeleton", "Witch Doctor")
                    if (part == 1) assertEquals(if (jaw) 1 else 0, models, l.name) else assertTrue(models >= 1)
                    if (part == 0 && l.name == "Witch Doctor") assertEquals(2, models, "his head behind the mask")
                }
            }
        }
    }

    @Test
    fun `who still wears the Chicken gets the plain body`() {
        assertEquals(Appearance.DEFAULT.looks.toList(), LegendaryLooks.withoutRetired(IntArray(7) { 868 + it }, false).toList())
        assertEquals(Appearance.DEFAULT_FEMALE.looks.toList(), LegendaryLooks.withoutRetired(IntArray(7) { 875 + it }, true).toList())
        val reaper = LegendaryLooks.looksFor(13, false)
        assertEquals(reaper.toList(), LegendaryLooks.withoutRetired(reaper, false).toList())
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
            if (l.index < LegendaryLooks.FIRST_BLOCK) {
                val skin = SkinColours.byIndex(l.skin)!!
                val hue = Math.round(AnkouLookKitTool.LOOKS[l.index].hue * 64).toInt()
                assertTrue(kotlin.math.abs(skin.hsl.first - hue) <= 3, "${l.name}: skin ${skin.name} hue ${skin.hsl.first} vs $hue")
            } else {
                assertTrue(l.skin == LegendaryLooks.OWN_SKIN || SkinColours.byIndex(l.skin) != null, l.name)
            }
            assertEquals(l.name, AnkouLookKitTool.LOOKS[l.index].name)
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
