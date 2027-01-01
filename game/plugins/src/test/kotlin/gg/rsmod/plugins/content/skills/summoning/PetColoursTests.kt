package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.sync.block.UpdateBlockBuffer.NpcColour
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.skills.summoning.PetColours.Part
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Owner 29-12-2026: skin, hair and beard of a battle pet, each pet its own; premium colours only when his character has them. */
class PetColoursTests {
    private val file = listOf(File("../../data/cfg/pets/pet_colours.tsv"), File("data/cfg/pets/pet_colours.tsv")).first { it.exists() }
    private val nobody = CharacterCreatorRules.Rights(member = false, legendary = false, unlockedMask = 0)
    private val member = CharacterCreatorRules.Rights(member = true, legendary = false, unlockedMask = 0)
    private val pink = SkinColours.EXTRA.first { it.name == "Toxic Pink" }.index
    private val crimson = SkinColours.EXTRA.first { it.name == "Deadman Crimson" }.index

    private fun player(): Player = mockk<Player>(relaxed = true).also { every { it.attr } returns AttributeMap() }

    @BeforeTest
    fun load() = PetColours.load(file)

    @Test
    fun `every row is a battle pet that exists`() {
        val fighting = File(file.parentFile, "pet_access.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.substringBefore('\t') }
        val coming = setOf("Slippery Steve", "Drive-By Nana", "Bank Robber", "Broke Billy", "Headless Billy", "Death")
        assertEquals(emptyList(), PetColours.names().filter { it !in fighting && it !in coming })
        assertTrue(PetColours.names().size >= 20)
    }

    @Test
    fun `premium colours follow the rights of the character`() {
        for (part in Part.values()) {
            assertFalse(PetColours.allowed(part, pink, nobody))
            assertTrue(PetColours.allowed(part, pink, member))
            assertFalse(PetColours.allowed(part, crimson, member))
            assertTrue(PetColours.allowed(part, crimson, nobody.copy(unlockedMask = 1)))
            assertTrue(PetColours.allowed(part, PetColours.ORIGINAL, nobody))
            assertTrue(PetColours.allowed(part, 3, nobody))
            assertTrue(PetColours.allowed(part, SkinColours.GOBLIN, nobody))
        }
        assertTrue(PetColours.allowed(Part.BEARD, PetColours.HAIR_FIRST + 5, nobody))
        assertFalse(PetColours.allowed(Part.SKIN, PetColours.HAIR_FIRST + 5, nobody))
        assertFalse(PetColours.allowed(Part.HAIR, PetColours.HAIR_FIRST + 16, nobody))
        assertFalse(PetColours.allowed(Part.HAIR, SkinColours.MAX_INDEX, member.copy(legendary = true)), "a colour the owner did not choose")
    }

    @Test
    fun `a lost membership takes the colour off the pet and a new one brings it back`() {
        val player = player()
        player.attr[CharacterCreatorRules.MEMBER78] = true
        PetColours.save(player, "Cadarn", intArrayOf(pink, PetColours.ORIGINAL, PetColours.ORIGINAL))
        assertEquals(listOf(NpcColour(21438, 58320)), PetColours.worn(player, "Cadarn"))
        player.attr[CharacterCreatorRules.MEMBER78] = false
        assertEquals(emptyList(), PetColours.worn(player, "Cadarn"))
        player.attr[CharacterCreatorRules.MEMBER78] = true
        assertEquals(1, PetColours.worn(player, "Cadarn").size)
    }

    @Test
    fun `each pet keeps its own colours`() {
        val player = player()
        PetColours.save(player, "Cadarn", intArrayOf(3, 105, 102))
        PetColours.save(player, "Crwys", intArrayOf(7, -1, -1))
        PetColours.save(player, "You're Not There", intArrayOf(1, 1, 1))
        assertContentEquals(intArrayOf(3, 105, 102), PetColours.choices(player, "Cadarn"))
        assertContentEquals(intArrayOf(7, -1, -1), PetColours.choices(player, "Crwys"))
        assertContentEquals(intArrayOf(-1, -1, -1), PetColours.choices(player, "Durial321"))
        PetColours.save(player, "Cadarn", intArrayOf(-1, -1, -1))
        assertContentEquals(intArrayOf(-1, -1, -1), PetColours.choices(player, "Cadarn"))
        assertContentEquals(intArrayOf(7, -1, -1), PetColours.choices(player, "Crwys"))
    }

    @Test
    fun `hair and beard of the same word stay apart`() {
        val both = PetColours.changes("Cadarn", intArrayOf(-1, 105, pink))
        assertEquals(listOf(571, 580, 571, 580), both.map { it.source })
        assertEquals(listOf(745, 745, 0, 0), both.map { it.beardBelow }, "the beard is asked first")
        assertEquals(58320, both[0].target)
        // only the hair: the beard is told to stay as it is
        val hair = PetColours.changes("Cadarn", intArrayOf(-1, 105, -1))
        assertEquals(listOf(NpcColour(571, 571, 745), NpcColour(580, 580, 745)), hair.take(2))
        assertEquals(4, hair.size)
    }

    @Test
    fun `a darker shade stays darker and every colour is a real one`() {
        val sara = PetColours.changes("Battlemage Sara", intArrayOf(pink, -1, -1))
        assertEquals(listOf(4550 to 58320, 4540 to 58310), sara.map { it.source to it.target })
        for (name in PetColours.names()) {
            for (choice in SkinColours.indicesOf(SkinColours.Tier.MEMBER) + SkinColours.indicesOf(SkinColours.Tier.UNLOCK) + (0..11) + (100..115)) {
                PetColours.changes(name, intArrayOf(choice.coerceAtMost(29), choice, choice)).forEach { assertTrue((it.target and 127) in 2..126 && it.target in 0..65535, "$name $choice") }
            }
        }
    }
}
