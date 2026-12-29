package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PETSPEC-2912 (owner 2026-12-29: "volg je advies voor alles ook de voorstelle"): a special for every pet, on a click, and the three that pray. */
class PetSpecialsTests {
    private var cycle = 1000
    private val world = mockk<World>(relaxed = true).also { every { it.currentCycle } answers { cycle } }

    private fun pet(hitpoints: Int = 300) =
        mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.owner } returns null
            every { it.getMaximumLifepoints() } returns 300
            every { it.getCurrentLifepoints() } returns hitpoints
        }

    private fun player() =
        mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.username } returns "zezima"
        }

    @Test
    fun `every fighting pet has a special and says something with it`() {
        assertEquals(emptyList(), FightingPet.ALL.filter { it.special == Special.NONE }.map { it.petName })
        assertEquals(emptyList(), FightingPet.ALL.filter { it !in PetMessages.SPECIALS }.map { it.petName })
    }

    @Test
    fun `more shots never hurt more than one hit and a half on top`() {
        for (pet in FightingPet.ALL) {
            val normal = pet.maxHit
            val together = BarrowsPets.maxHit(pet(300), pet, mockk<Npc>(relaxed = true), special = true) + pet.special.shots.sumOf { (normal / it).coerceAtLeast(1) }
            assertTrue(together <= normal + 3 || pet.special == Special.DOUBLE_STAB, "${pet.petName}: $together of $normal")
        }
    }

    @Test
    fun `the mad cow is only mad with half his hitpoints gone`() {
        val cow = UniquePet.COW1337
        assertEquals(cow.maxHit + 1, BarrowsPets.maxHit(pet(300), cow, mockk<Npc>(relaxed = true), special = true))
        assertEquals(cow.maxHit + BarrowsPets.SPECIAL_EXTRA, BarrowsPets.maxHit(pet(150), cow, mockk<Npc>(relaxed = true), special = true))
    }

    @Test
    fun `crystal skin halves for ten seconds`() {
        val npc = pet()
        val owner = player()
        assertEquals(9, BarrowsPets.onSkin(npc, 9))
        BarrowsPets.applySpecial(owner, npc, mockk<Npc>(relaxed = true), UniquePet.TRAHAEARN)
        assertEquals(5, BarrowsPets.onSkin(npc, 9))
        cycle += BarrowsPets.CRYSTAL_TICKS
        assertEquals(9, BarrowsPets.onSkin(npc, 9))
    }

    @Test
    fun `whoever is not hurt keeps his first aid`() {
        val owner = player()
        owner.attr[BarrowsPets.AUTO_SPECIAL] = true
        val npc = pet().also { every { it.id } returns UniquePet.MEILYR.source }
        BarrowsPets.onSpawn(owner, npc)
        assertFalse(BarrowsPets.specialDue(owner, npc, UniquePet.MEILYR), "never without the bar")
    }

    @Test
    fun `the looks of the new specials are in the cache`() {
        val defs = SummoningTestCache.definitions
        for (pet in UniquePet.values()) {
            val move = BarrowsPets.move(pet) ?: continue
            move.animation?.let { assertNotNull(defs.getNullable(AnimDef::class.java, it), "${pet.petName} animation $it") }
            for (gfx in listOf(move.graphic, move.projectile, move.impactGraphic)) if (gfx >= 0) assertNotNull(defs.getNullable(SpotAnimDef::class.java, gfx), "${pet.petName} graphic $gfx")
        }
        for (gfx in listOf(2226, 2259, 2264, 738)) assertNotNull(defs.getNullable(SpotAnimDef::class.java, gfx))
    }

    @Test
    fun `Scrap is the weakest and brings a bone or some coins`() {
        assertTrue(FightingPet.ALL.all { it == UniquePet.SCRAP || (it.maxHit > UniquePet.SCRAP.maxHit && it.maxHitPlayers > UniquePet.SCRAP.maxHitPlayers) })
        val inventory = mockk<gg.rsmod.game.model.container.ItemContainer>(relaxed = true)
        val owner = player().also { every { it.inventory } returns inventory }
        every { world.random(1) } returns 0
        BarrowsPetMoments.fetch(owner)
        verify { inventory.add(gg.rsmod.plugins.api.cfg.Items.BONES, 1) }
        every { world.random(1) } returns 1
        every { world.random(BarrowsPetMoments.FETCH_COINS) } returns 7
        BarrowsPetMoments.fetch(owner)
        verify { inventory.add(gg.rsmod.plugins.api.cfg.Items.COINS_995, 7) }
    }

    @Test
    fun `who prays has the icon of it over his head`() {
        val defs = SummoningTestCache.definitions
        java.io.File("../../data/cfg/pets").let { Pets.load(java.io.File(it, "pets.tsv"), java.io.File(it, "pet_tiers.tsv"), java.io.File(it, "pets_667.tsv")) }
        for (pet in UniquePet.values()) {
            val npc = defs.get(gg.rsmod.game.fs.def.NpcDef::class.java, assertNotNull(pet.variant, pet.petName).npc)
            assertEquals(PetPrayers.ICONS[pet]?.id ?: -1, npc.headIcon, pet.petName)
        }
    }

    @Test
    fun `Soul Split heals one, only a hurt Witch`() {
        val owner = player()
        val hurt = pet(200)
        PetPrayers.hit(owner, hurt, UniquePet.SPOOKY_QUEEN, mockk<Npc>(relaxed = true))
        verify { hurt.setCurrentLifepoints(201) }
        val whole = pet(300)
        PetPrayers.hit(owner, whole, UniquePet.SPOOKY_QUEEN, mockk<Npc>(relaxed = true))
        verify(exactly = 0) { whole.setCurrentLifepoints(any()) }
    }

    @Test
    fun `Purge takes one prayer point of a player and nothing of anybody without`() {
        val owner = player()
        val enemy = player().also { every { it.getCurrentPrayerPoints() } returns 40 }
        PetPrayers.hit(owner, pet(), UniquePet.COLD_BLOODED, enemy)
        verify(exactly = 1) { enemy.decreasePrayerPoints(1) }
        val empty = player().also { every { it.getCurrentPrayerPoints() } returns 0 }
        PetPrayers.hit(owner, pet(), UniquePet.COLD_BLOODED, empty)
        verify(exactly = 0) { empty.decreasePrayerPoints(any()) }
    }

    @Test
    fun `Turmoil lasts the first thirty seconds of a fight`() {
        val owner = player()
        val npc = pet()
        val monster = mockk<Npc>(relaxed = true)
        assertEquals(1, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster))
        repeat(PetPrayers.TURMOIL_CYCLES / 6 + 1) {
            cycle += 6
            PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster)
        }
        assertEquals(0, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster))
        cycle += PetMessages.FIGHT_MEMORY + 1
        assertEquals(1, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster), "a new fight")
        assertEquals(0, PetPrayers.turmoil(owner, npc, UniquePet.JACK, monster))
    }
}
