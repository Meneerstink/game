package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PETMELD-2812 (owner 2026-12-28): his texts, colours, combat levels, reach and the arrow of the bow. */
class PetMessagesTests {
    companion object {
        private val DIR = File("../../data/cfg/pets")

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    private var cycle = 1000
    private val world = mockk<World>(relaxed = true).also { every { it.currentCycle } answers { cycle } }

    private fun player(
        name: String,
        read: MutableList<String>,
    ): Player =
        mockk<Player>(relaxed = true).also {
            every { it.username } returns name
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.write(*anyVararg()) } answers {
                args.flatMap { a -> (a as? Array<*>)?.toList() ?: listOf(a) }.filterIsInstance<MessageGameMessage>().forEach { m -> read += m.message }
            }
        }

    private val mine = mutableListOf<String>()
    private val his = mutableListOf<String>()
    private val owner = player("zezima", mine)
    private val enemy = player("durial", his)
    private val monster = mockk<Npc>(relaxed = true)

    private fun his(text: String, colour: String = PetMessages.THEIRS, pet: String = "") = PetMessages.line(colour, pet, text)

    @Test
    fun `his name in brackets, then a short line`() {
        assertEquals("<col=6ec8ff><shad=000000>[Crazy Gnome]</col> <col=ffffff><shad=000000>Huge godsword hit on Goblin!", PetMessages.line(PetMessages.OURS, "Crazy Gnome", PetMessages.fill("huge godsword hit on {e}!", "Goblin")))
        val lines = PetMessages.EFFECTS.values + PetMessages.SPECIALS.values + PetMessages.PRAYERS.values + listOf(PetMessages.FREEZES, PetMessages.RISES, PetMessages.FIGHTS, PetMessages.WRATH)
        lines.flatMap { listOfNotNull(it.ours, it.theirs) }.forEach {
            assertFalse("{pet}" in it || "{b}" in it, it)
            assertTrue(it.length <= 62, "too long: $it")
        }
        PetMessages.special(owner, UniquePet.CRAZY_GNOME, monster)
        assertEquals(1, mine.size)
    }

    @Test
    fun `blue for his own pet, red for the enemy`() {
        PetMessages.special(owner, BarrowsPets.Brother.KARIL, enemy, 10)
        assertEquals(listOf(PetMessages.line(PetMessages.OURS, "Karil the Silent", "Tainted bolt in Durial: 10 Ranged drained!")), mine)
        assertEquals(listOf(his("Tainted bolt: 10 Ranged drained!", pet = "Zezima's Karil the Silent")), his)
    }

    @Test
    fun `the same effect once in thirty seconds, a special every time`() {
        repeat(3) { PetMessages.effect(owner, UniquePet.IORWERTH, enemy, 1) }
        assertEquals(listOf(PetMessages.line(PetMessages.OURS, "Iorwerth", "Blood fury: healed 1.")), mine)
        assertEquals(1, his.size)
        cycle += PetMessages.EFFECT_MEMORY
        PetMessages.effect(owner, UniquePet.IORWERTH, enemy, 5)
        assertEquals(2, mine.size)
        repeat(2) { PetMessages.special(owner, UniquePet.DEADMAN, enemy) }
        assertEquals(4, mine.size)
    }

    @Test
    fun `what a monster has not got is left out`() {
        PetMessages.special(owner, BarrowsPets.Brother.VERAC, monster)
        PetMessages.special(owner, BarrowsPets.Brother.TORAG, monster, 10)
        PetMessages.special(owner, UniquePet.DURIAL321, monster)
        PetMessages.special(owner, UniquePet.LIL_DICK, monster)
        PetMessages.special(owner, UniquePet.IORWERTH, monster, 0)
        val e = PetMessages.name(monster)
        assertEquals(
            listOf("Can't be stopped!", "Hammers $e: Defence drained!", "Whip lash on $e!", "Boo! Right in $e's face!", "Blood arrow in $e!"),
            mine.map { it.substringAfterLast('>') },
        )
    }

    @Test
    fun `defeated is red, rested green`() {
        PetMessages.lost(owner, BarrowsPets.Brother.DHAROK, inBackpack = true)
        PetMessages.lost(owner, BarrowsPets.Brother.DHAROK, inBackpack = false)
        PetMessages.recovered(owner, "1 HP Dharok")
        assertEquals(
            listOf(
                his("Defeated. Back in your backpack.", pet = "1 HP Dharok"),
                his("Defeated. Your backpack is full: Perdu at the Grand Exchange has your pet.", pet = "1 HP Dharok"),
                his("Ready to fight.", PetMessages.GOOD, "1 HP Dharok"),
            ),
            mine,
        )
    }

    @Test
    fun `every pet a combat level of its own below the Steel titan`() {
        assertEquals(listOf(195, 210, 178, 162, 170, 174), BarrowsPets.Brother.values().map { it.combatLevel })
        assertEquals(
            listOf(84, 140, 115, 104, 122, 124, 154, 146, 125, 123, 121, 127, 126, 143, 135, 138, 116, 111, 117, 128, 113, 109, 119, 150, 130, 158, 136, 156, 160, 25, 92, 94, 90),
            UniquePet.values().map { it.combatLevel },
        )
        // PETWENS-2912 (owner: "maak durial321 combat pet level 115"): Durial321 has the 115 Amlodd had, so Amlodd is 116 (his "volg je advies" 29-12).
        assertEquals(emptyList<Int>(), FightingPet.ALL.groupBy { it.combatLevel }.filterValues { it.size > 1 }.keys.toList())
        assertTrue(FightingPet.ALL.all { it.combatLevel < 230 })
    }

    @Test
    fun `one tile less far than a player with that weapon`() {
        val far =
            mapOf(
                BarrowsPets.Brother.KARIL to 7, UniquePet.GHOST_QUEEN to 8, UniquePet.MORRIGAN to 6, UniquePet.COLD_BLOODED to 7,
            )
        for (pet in FightingPet.ALL) {
            val expected = if (pet.combatClass == gg.rsmod.game.model.combat.CombatClass.MELEE) 1 else far[pet] ?: 9
            assertEquals(expected, pet.range, pet.petName)
        }
        assertEquals(FightingPet.ALL.maxOf { it.range }, BarrowsPets.LEAVES_BEHIND)
    }

    @Test
    fun `the arrow on the string is as small as the pet`() {
        for (id in PetArrows.PLAIN..PetArrows.AMLODD) {
            val def = assertNotNull(SummoningTestCache.definitions.getNullable(SpotAnimDef::class.java, id), "graphic $id")
            assertEquals(BarrowsPets.PET_SCALE to BarrowsPets.PET_SCALE, def.scaleXZ to def.scaleY, "graphic $id")
            assertEquals(15390, def.sequence, "graphic $id")
        }
    }

    @Test
    fun `the item says what the pet says`() {
        val yml = File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        for (pet in FightingPet.ALL) {
            val item = assertNotNull(pet.variant, pet.petName).item
            val text = Regex("- id: $item\\n  name: [^\\n]*\\n  examine: \"([^\"]*)\"").find(yml)?.groupValues?.get(1)
            assertEquals(BarrowsPetTalk.examineOf(pet), text, "${pet.petName} ($item)")
        }
    }

    /** CHATFOTO-2812: "Chat photos" shows what the game itself would send, for every pet and both sides. */
    @Test
    fun `the chat photos hold every line of a pet, filled in`() {
        for (pet in FightingPet.ALL) {
            val all = PetMessages.examples("Zezima", pet)
            val lines = all.you + all.opponent + all.examine
            lines.forEach { line ->
                assertFalse('{' in line || '}' in line, "${pet.petName}: $line")
                assertFalse(Regex("\\b0\\b").containsMatchIn(line), "${pet.petName} shows a zero: $line")
                assertTrue(line.length < 200, "too long for one packet: $line")
            }
            assertEquals(lines.size, lines.toSet().size, pet.petName)
            assertTrue(all.opponent.first().endsWith("Attacks you!"), pet.petName)
            assertTrue(all.you.none { it.startsWith(PetMessages.THEIRS + "[Zezima") }, pet.petName)
            assertEquals(BarrowsPetTalk.examineOf(pet), all.examine)
        }
        // Every pet that can cast ice tells it: Ahrim, Cold Blooded and Holy Smoke were left out.
        val freezers = FightingPet.ALL.filter { pet -> PetMessages.examples("Zezima", pet).you.any { "is frozen!" in it } }.map { it.petName }
        assertEquals(setOf("Blighted Ahrim", "Durial321", "Haunted Queen", "Cold Blooded", "Holy Smoke"), freezers.toSet())
        val deadman = PetMessages.examples("Zezima", UniquePet.DEADMAN)
        assertTrue(PetMessages.line(PetMessages.OURS, "Deadman", "Voidwaker lightning on Iron Mike!") in deadman.you)
        assertTrue(PetMessages.line(PetMessages.THEIRS, "Zezima's Deadman", "Voidwaker lightning on you!") in deadman.opponent)
        PetMessages.special(owner, BarrowsPets.Brother.KARIL, enemy, BarrowsPets.SPECIAL_DRAIN)
        assertTrue(his.single() in PetMessages.examples("Zezima", BarrowsPets.Brother.KARIL).opponent)
    }
}
