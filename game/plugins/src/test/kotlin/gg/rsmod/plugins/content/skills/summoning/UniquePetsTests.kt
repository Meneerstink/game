package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PETS-9-2712 (owner 2026-12-27): the twelve unique pets, who may have them, what they say and what the chatbox says. */
class UniquePetsTests {
    private val access = PetAccess.parse(File(Paths.get("..", "..", "data", "cfg", "pets").toFile(), "pet_access.tsv").readLines())

    @Test
    fun `his numbers, never higher than a Barrows pet, 6 ticks`() {
        assertEquals(12, UniquePet.values().size)
        assertEquals(listOf(4, 6, 5, 4, 5, 5, 7, 6, 5, 5, 5, 5), UniquePet.values().map { it.maxHit })
        assertEquals(listOf(3, 4, 4, 3, 3, 3, 5, 4, 4, 4, 4, 3), UniquePet.values().map { it.maxHitPlayers })
        assertTrue(UniquePet.values().all { it.speed == 6 })
        val strongest = BarrowsPets.Brother.values().maxOf { it.maxHitPlayers }
        assertTrue(UniquePet.values().all { it.maxHitPlayers < strongest })
    }

    @Test
    fun `every animation is in the cache`() {
        for (pet in UniquePet.values()) {
            for (anim in (pet.attackAnimations + pet.blockAnimation + pet.deathAnimation + pet.riseAnimation + pet.fallAnimation).filter { it >= 0 }) {
                assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, anim), "${pet.petName}: animation $anim")
            }
        }
    }

    @Test
    fun `every fighting pet has an access row, the brothers Legendary, the new ones closed`() {
        assertEquals(FightingPet.ALL.map { it.petName }.toSet(), access.keys)
        BarrowsPets.Brother.values().forEach { assertEquals(PetAccess.LEGENDARY, access[it.petName], it.petName) }
        UniquePet.values().forEach { assertEquals(PetAccess.DICHT, access[it.petName], it.petName) }
    }

    @Test
    fun `Legendary gives no unique pet away, a pet without a row stays closed`() {
        val legendary = mockk<Player>(relaxed = true)
        every { legendary.attr } returns AttributeMap().also { it[CharacterCreatorRules.LEGENDARY78] = true }
        PetAccess.install(access)
        try {
            assertTrue(PetAccess.LEGENDARY.fromPerdu(legendary))
            assertEquals(BarrowsPets.Brother.values().toList<FightingPet>(), FightingPet.ALL.filter { PetAccess.of(it).fromPerdu(legendary) })
            assertFalse(PetAccess.LOS.fromPerdu(legendary), "sold pets are not free")
            assertTrue(PetAccess.LOS.mayBringOut(mockk(relaxed = true)), "sold pets need no tier")
            PetAccess.install(emptyMap())
            assertTrue(FightingPet.ALL.all { PetAccess.of(it) == PetAccess.DICHT })
        } finally {
            PetAccess.install(emptyMap())
        }
    }

    @Test
    fun `found by his row, never by the name of an npc`() {
        assertNull(FightingPet.of(gg.rsmod.plugins.api.cfg.Npcs.REVENANT_MALEDICTUS_OSRS))
        for (breach in listOf(14463, 14464, 14469, 14394, 912, 913, 914, 1919, 3375, 159, 5210)) assertNull(FightingPet.of(breach), "npc $breach")
        assertEquals(UniquePet.DURIAL321, FightingPet.find("durial321"))
        assertEquals(UniquePet.LIL_DICK, FightingPet.find("lil dick"))
        assertEquals(UniquePet.I_DSCIM_YOU, FightingPet.find("I DSCIM YOU"))
        assertEquals(BarrowsPets.Brother.AHRIM, FightingPet.find("ahrim"))
        assertNull(FightingPet.find("battlemage"), "three of those")
    }

    private fun pet(
        world: World,
        hitpoints: Int,
    ): Npc =
        mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.getMaximumLifepoints() } returns 300
            every { it.getCurrentLifepoints() } returns hitpoints
        }

    @Test
    fun `the godsword and an enraged Perdu add three at most`() {
        val world = mockk<World>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        assertEquals(9, BarrowsPets.maxHit(pet(world, 300), UniquePet.CRAZY_GNOME, monster, special = true))
        assertEquals(7, BarrowsPets.maxHit(pet(world, 300), UniquePet.CRAZY_GNOME, player, special = true))
        assertEquals(6, BarrowsPets.maxHit(pet(world, 300), UniquePet.ENRAGED_PERDU, monster, special = true))
        assertEquals(9, BarrowsPets.maxHit(pet(world, 1), UniquePet.ENRAGED_PERDU, monster, special = true))
        assertEquals(5, BarrowsPets.maxHit(pet(world, 1), UniquePet.STRANGER, monster, special = true), "two stabs, each his ordinary highest")
    }

    @Test
    fun `Durial321 throws an Ice Barrage one time in twelve`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 0
        assertEquals(CombatSpell.ICE_BARRAGE, BarrowsPets.iceSpell(world, UniquePet.DURIAL321))
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 1
        assertNull(BarrowsPets.iceSpell(world, UniquePet.DURIAL321))
        UniquePet.values().filter { it != UniquePet.DURIAL321 }.forEach { assertNull(BarrowsPets.iceSpell(world, it), it.petName) }
    }

    @Test
    fun `everybody has all his lines and nobody shares one`() {
        assertEquals(FightingPet.ALL.toSet(), BarrowsPetTalk.SCRIPTS.keys)
        for (pet in UniquePet.values()) {
            val script = BarrowsPetTalk.scriptOf(pet)
            assertTrue(script.chats.size >= 6 && script.chats.all { chat -> chat.any { it.pet } }, pet.petName)
            assertTrue(script.home.isNotEmpty() && script.worn.isNotEmpty(), pet.petName)
            assertEquals(2, pet.props.toSet().size, pet.petName)
            assertTrue(BarrowsPetTalk.examineOf(pet).isNotBlank())
            for (moment in BarrowsPetTalk.Moment.values()) {
                val lines = BarrowsPetTalk.linesOf(pet, moment)
                assertTrue(lines.isNotEmpty() && lines.all { it.length in 2..70 }, "$pet $moment: $lines")
            }
            assertTrue(BarrowsPetTalk.linesOf(pet, BarrowsPetTalk.Moment.SKILL).any { BarrowsPetMoments.fitsSkill(it, chops = false, cooks = false) }, "$pet")
        }
        val shouted = FightingPet.ALL.flatMap { BarrowsPetLines.of(it).values.flatten() }
        assertEquals(emptyList(), shouted.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "shouted twice")
        val spoken =
            BarrowsPetTalk.SCRIPTS.filterKeys { it is UniquePet }.values
                .flatMap { s -> (s.chats.flatten() + s.hurt + s.barrows + s.wearing + s.stranger + s.weapon + s.prop + s.hushed + s.loud).filter { it.pet }.map { it.text } }
        assertEquals(emptyList(), spoken.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "said twice")
    }

    @Test
    fun `the chatbox has a line for every effect and special, with the real number`() {
        val quiet = setOf(FightingPet.Effect.NONE, FightingPet.Effect.WRETCHED_STRENGTH, FightingPet.Effect.ICE)
        for (pet in FightingPet.ALL) {
            assertEquals(pet.effect !in quiet, pet in PetMessages.EFFECTS, "${pet.petName} effect")
            assertEquals(pet.special != FightingPet.Special.NONE, pet in PetMessages.SPECIALS, "${pet.petName} special")
        }
        val dick = PetMessages.EFFECTS.getValue(UniquePet.LIL_DICK)
        assertEquals("Your Lil' Dick drains 2 prayer points from Zezima.", PetMessages.fill(dick.ours, UniquePet.LIL_DICK, "Zezima", "Anudd", 2))
        assertEquals("Your Lil' Dick drains 1 prayer point from Zezima.", PetMessages.fill(dick.ours, UniquePet.LIL_DICK, "Zezima", "Anudd", 1))
        val ahrim = PetMessages.SPECIALS.getValue(BarrowsPets.Brother.AHRIM)
        assertEquals("Anudd's Lil' Ahrim curses you! Your Strength drops by 10.", PetMessages.fill(ahrim.theirs!!, BarrowsPets.Brother.AHRIM, "Zezima", "Anudd", 10))
    }
}
