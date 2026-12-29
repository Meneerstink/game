package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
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
            every { it.tile } returns Tile(3200, 3200)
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
    fun `the two starters are the weakest and as strong as each other, Scrap brings a bone or some coins`() {
        val starters = setOf<FightingPet>(UniquePet.SCRAP, UniquePet.SUSHI_CHEF)
        assertEquals(1, starters.map { listOf(it.maxHit, it.maxHitPlayers, it.hitpoints, it.combatLevel) + it.special.shots }.toSet().size)
        assertTrue(FightingPet.ALL.all { it in starters || it == UniquePet.ASCENSION || (it.maxHit > UniquePet.SCRAP.maxHit && it.maxHitPlayers > UniquePet.SCRAP.maxHitPlayers) }, "the crossbows are twice as quick (FunnyPetsTests)")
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

    private fun enemy(
        ranged: Int = 99,
        magic: Int = 99,
        prayer: Int = 40,
    ) = player().also {
        val skills = mockk<SkillSet>(relaxed = true)
        every { skills.getMaxLevel(any()) } returns 99
        every { skills.getCurrentLevel(Skills.RANGED) } returns ranged
        every { skills.getCurrentLevel(Skills.MAGIC) } returns magic
        every { it.skills } returns skills
        every { it.tile } returns Tile(3201, 3200)
        every { it.getCurrentPrayerPoints() } returns prayer
    }

    @Test
    fun `Soul Split heals one, only a hurt Cold Blooded`() {
        val hurt = pet(200)
        PetPrayers.hit(player(), hurt, UniquePet.COLD_BLOODED, enemy())
        verify { hurt.setCurrentLifepoints(201) }
        val whole = pet(300)
        PetPrayers.hit(player(), whole, UniquePet.COLD_BLOODED, enemy())
        verify(exactly = 0) { whole.setCurrentLifepoints(any()) }
        val witch = pet(200)
        PetPrayers.hit(player(), witch, UniquePet.SPOOKY_QUEEN, enemy())
        verify(exactly = 0) { witch.setCurrentLifepoints(any()) }
    }

    @Test
    fun `Purge takes one prayer point of a player and nothing of anybody without`() {
        val enemy = enemy()
        PetPrayers.hit(player(), pet(), UniquePet.SPOOKY_QUEEN, enemy)
        verify(exactly = 1) { enemy.decreasePrayerPoints(1) }
        val empty = enemy(prayer = 0)
        PetPrayers.hit(player(), pet(), UniquePet.SPOOKY_QUEEN, empty)
        verify(exactly = 0) { empty.decreasePrayerPoints(any()) }
    }

    @Test
    fun `a leech takes a level at a time and never more than three under his own`() {
        assertEquals(listOf(AncientCurse.LEECH_RANGED, AncientCurse.LEECH_MAGIC), PetPrayers.LEECHES[UniquePet.COLD_BLOODED])
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.COLD_BLOODED, enemy(ranged = 97), AncientCurse.LEECH_RANGED))
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.COLD_BLOODED, enemy(ranged = 96), AncientCurse.LEECH_RANGED))
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.COLD_BLOODED, enemy(ranged = 96), AncientCurse.LEECH_MAGIC))
    }

    @Test
    fun `Leech Energy takes three run energy of a player and nothing of a monster`() {
        assertEquals(listOf(AncientCurse.LEECH_MAGIC, AncientCurse.LEECH_ENERGY), PetPrayers.LEECHES[UniquePet.ZURIEL])
        val runner = enemy().also { every { it.runEnergy } returns 50.0 }
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, runner, AncientCurse.LEECH_ENERGY))
        verify { runner.runEnergy = 47.0 }
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, mockk<Npc>(relaxed = true), AncientCurse.LEECH_ENERGY))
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
