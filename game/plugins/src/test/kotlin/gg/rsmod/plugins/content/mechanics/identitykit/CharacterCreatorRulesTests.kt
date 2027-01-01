package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules.Choice
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules.Rights
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** INTRO-NIEUW/19 + /29: wat een speler bij Play! houdt (Void-patroon: passen mag alles, houden alleen wat hij heeft). */
class CharacterCreatorRulesTests {
    private val plain = intArrayOf(0, 10, 18, 26, 33, 36, 42)
    private val free = Rights(member = false, legendary = false, unlockedMask = 0)
    private val member = Rights(member = true, legendary = false, unlockedMask = 0)
    private val legendary = Rights(member = false, legendary = true, unlockedMask = 0)

    private fun colours(skin: Int) = intArrayOf(0, 3, 5, 7, 1, skin, 0, 0, 0, 0, 0)

    @Test
    fun `free player trying a member skin falls back to skin 1 and keeps everything else`() {
        val r = CharacterCreatorRules.finalize(Choice(false, plain, colours(13)), free)
        assertEquals(0, r.colours[5])
        assertFalse(r.keptSkin)
        assertContentEquals(intArrayOf(3, 5, 7, 1), r.colours.copyOfRange(1, 5))
        assertContentEquals(plain, r.looks)
    }

    @Test
    fun `a tried skin he may not keep falls back to the free skin the creator passes (INTRO-NIEUW 45)`() {
        // T4 11-12: Skin 8 picked, then Electric Blue tried without member -> he got colour 0 ('Skin 4'), not his Skin 8
        val r = CharacterCreatorRules.finalize(Choice(false, plain, colours(13)), free, fallbackSkin = 7)
        assertEquals(7, r.colours[5])
        assertFalse(r.keptSkin)
        // a fallback he may not keep himself is never used
        assertEquals(0, CharacterCreatorRules.finalize(Choice(false, plain, colours(13)), free, fallbackSkin = 15).colours[5])
        assertEquals(0, CharacterCreatorRules.finalize(Choice(false, plain, colours(13)), free, fallbackSkin = 37).colours[5])
        // a kept skin ignores the fallback
        assertEquals(11, CharacterCreatorRules.finalize(Choice(false, plain, colours(11)), free, fallbackSkin = 7).colours[5])
    }

    @Test
    fun `free crazy colours and the 12 normal skins are kept by everyone`() {
        listOf(0, 7, 11, 24, 28, 29).forEach {
            val r = CharacterCreatorRules.finalize(Choice(false, plain, colours(it)), free)
            assertEquals(it, r.colours[5])
            assertTrue(r.keptSkin)
        }
    }

    @Test
    fun `member keeps member skins, legendary keeps member skins too`() {
        assertEquals(15, CharacterCreatorRules.finalize(Choice(false, plain, colours(15)), member).colours[5])
        assertEquals(15, CharacterCreatorRules.finalize(Choice(false, plain, colours(15)), legendary).colours[5])
    }

    @Test
    fun `candidate and out of range skins are never kept`() {
        val all = Rights(member = true, legendary = true, unlockedMask = 0x3F)
        listOf(30, 37, 38, 99, -1).forEach { assertEquals(0, CharacterCreatorRules.finalize(Choice(false, plain, colours(it)), all).colours[5]) }
    }

    @Test
    fun `unlock skins need their own bit`() {
        val one = Rights(member = true, legendary = true, unlockedMask = 0b10) // index 23 Revenant
        assertEquals(23, CharacterCreatorRules.finalize(Choice(false, plain, colours(23)), one).colours[5])
        assertEquals(0, CharacterCreatorRules.finalize(Choice(false, plain, colours(22)), one).colours[5])
    }

    @Test
    fun `legendary look only for legendary members, otherwise the plain kits stay`() {
        val tryOn = Choice(true, plain, colours(0), legendaryLook = 0)
        val kept = CharacterCreatorRules.finalize(tryOn, legendary)
        assertContentEquals(LegendaryLooks.looksFor(0, true), kept.looks)
        assertTrue(kept.keptLook)
        val dropped = CharacterCreatorRules.finalize(tryOn, member)
        assertContentEquals(plain, dropped.looks)
        assertFalse(dropped.keptLook)
    }

    @Test
    fun `every Ankou look can be chosen by a Legendary member (SPELER-20261211-7)`() {
        // The owner reported three times that Gilded and Void did nothing: they were still marked as candidates.
        listOf(0, 1, 2, 3).forEach { look ->
            listOf(true, false).forEach { female ->
                val r = CharacterCreatorRules.finalize(Choice(female, plain, colours(0), legendaryLook = look), legendary)
                assertTrue(r.keptLook, "look $look female $female")
                assertContentEquals(LegendaryLooks.looksFor(look, female), r.looks)
            }
            assertFalse(CharacterCreatorRules.finalize(Choice(false, plain, colours(0), legendaryLook = look), member).keptLook)
        }
    }

    @Test
    fun `colour slots are 1-5 and colors 0 is always cleared (INTRO-NIEUW 31 client crash)`() {
        assertEquals(listOf(1, 2, 3, 4, 5), listOf(
            CharacterCreatorRules.HAIR_COLOUR, CharacterCreatorRules.TOP_COLOUR, CharacterCreatorRules.LEGS_COLOUR,
            CharacterCreatorRules.FEET_COLOUR, CharacterCreatorRules.SKIN_COLOUR,
        ))
        assertEquals(CharacterCreatorRules.HAIR_COLOUR, CharacterCreator.colourSlot("hair"))
        assertEquals(CharacterCreatorRules.TOP_COLOUR, CharacterCreator.colourSlot("top"))
        assertEquals(CharacterCreatorRules.LEGS_COLOUR, CharacterCreator.colourSlot("legs"))
        val bad = colours(0).also { it[0] = 22 }
        assertEquals(0, CharacterCreatorRules.finalize(Choice(false, plain, bad), free).colours[0])
    }

    @Test
    fun `creator later only in a safe zone (INTRO-NIEUW 32)`() {
        assertTrue(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(3205, 3416))) // Thessalia, Varrock
        assertTrue(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(3222, 3218))) // Lumbridge castle
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(2914, 3322))) // Makeover Mage
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(2922, 3323))) // House doorway
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(2923, 3323))) // Outside the doorway
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(2914, 3322, 1))) // Ground floor only
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(3100, 3600))) // Wilderness
        // INTRO-NIEUW/44 (T4 11-12): only places where nothing fights you; raid tiles / Pest Control games are 'safe' for PvP only
        assertTrue(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(3212, 3424))) // Varrock square
        assertTrue(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(2661, 2640))) // Pest Control novice lander deck
        assertFalse(CharacterCreator.laterAllowedAt(gg.rsmod.game.model.Tile(3082, 3420))) // Barbarian Village
    }

    @Test
    fun `candidate looks are coming soon also for a Legendary player`() {
        // INTRO-NIEUW/36 (rb 11-12 12:04): a Legendary player who tried Void Ankou was told 'is for 78 Legendary Members'
        gg.rsmod.game.model.LegendaryLooks.LOOKS.forEach { look ->
            if (look.candidate) {
                assertEquals("coming soon", CharacterCreatorRules.lookBlockReason(look.index, legendary))
                assertEquals("coming soon", CharacterCreatorRules.lookBlockReason(look.index, free))
            } else {
                assertEquals(null, CharacterCreatorRules.lookBlockReason(look.index, legendary))
                assertEquals("for 78 Legendary Members", CharacterCreatorRules.lookBlockReason(look.index, member))
            }
        }
    }

    @Test
    fun `randomise only picks skins and looks the player may keep`() {
        val free = (0 until 12).toList() + CharacterCreator.freeExtras
        assertEquals(listOf(28, 29, 24), CharacterCreator.freeExtras)
        val none = CharacterCreatorRules.Rights(member = false, legendary = false, unlockedMask = 0)
        assertEquals(free, CharacterCreatorRules.randomSkins(free, none))
        assertEquals(emptyList<Int>(), CharacterCreatorRules.randomLooks(none))
        val some = CharacterCreatorRules.Rights(member = true, legendary = false, unlockedMask = 0b010010)
        assertEquals(free + (12..21) + (31..36) + listOf(23, 26), CharacterCreatorRules.randomSkins(free, some))
        assertEquals(emptyList<Int>(), CharacterCreatorRules.randomLooks(some))
        val legendary = CharacterCreatorRules.Rights(member = false, legendary = true, unlockedMask = 0)
        assertEquals(free + (12..21) + (31..36), CharacterCreatorRules.randomSkins(free, legendary))
        assertTrue(CharacterCreatorRules.randomLooks(legendary).isNotEmpty())
    }

    @Test
    fun `only a new player reads Enter 78 Deadman`() {
        assertEquals("Enter 78 Deadman", CharacterCreatorRules.playText(firstLogin = true))
        assertEquals("Save", CharacterCreatorRules.playText(firstLogin = false))
    }

    @Test
    fun `the Deadman unlocks counter follows the real unlocks`() {
        fun progress(mask: Int) = CharacterCreatorRules.unlockProgress(CharacterCreatorRules.Rights(member = true, legendary = true, unlockedMask = mask))
        assertEquals("0/5", progress(0))
        assertEquals("2/5", progress(0b010010))
        assertEquals("0/5", progress(0b000100), "the bit of Goblin counts no more: it is free")
        assertEquals("5/5", progress(0b111111))
    }
}
