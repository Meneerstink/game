package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids
import gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** GEKKEPETS-2912 (owner 2026-12-29): six funny pets and his own one with the Ascension crossbows. */
class FunnyPetsTests {
    private val funny =
        listOf(UniquePet.SLIPPERY_STEVE, UniquePet.NANA, UniquePet.BANK_ROBBER, UniquePet.YOURE_FIRED, UniquePet.BROKE_BILLY, UniquePet.HEADLESS_BILLY)

    /** What he does in six cycles on average when every attack lands: 0 up to his highest hit. */
    private fun damage(
        highest: Int,
        speed: Int,
    ) = highest / 2.0 * 6 / speed

    @Test
    fun `the six are a little weaker than the others, only the penguin casts`() {
        for (pet in funny) assertEquals(listOf(2, 4, 3, 6), listOf(pet.tier, pet.maxHit, pet.maxHitPlayers, pet.speed), pet.petName)
        assertEquals(listOf(UniquePet.YOURE_FIRED), funny.filter { it.combatClass != CombatClass.MELEE })
        assertEquals(CombatClass.MAGIC, UniquePet.YOURE_FIRED.combatClass)
    }

    @Test
    fun `the crossbows stay at 3 cycles and do a little more in the same time than any other pet`() {
        val pet = UniquePet.DEATH
        assertEquals(3, pet.speed)
        assertEquals(ArchiveWeapons.baseSpeed(false), pet.speed)
        assertEquals(4 to 3, pet.maxHit to pet.maxHitPlayers)
        for (other in FightingPet.ALL.filter { it != pet }) {
            assertTrue(damage(pet.maxHit, pet.speed) > damage(other.maxHit, other.speed), other.petName)
            assertTrue(damage(pet.maxHitPlayers, pet.speed) > damage(other.maxHitPlayers, other.speed), other.petName)
        }
    }

    @Test
    fun `she shoots with the crossbows' own movements, bolt and sound`() {
        val pet = UniquePet.DEATH
        assertEquals(listOf(15114, 15116).map { Dmm2Ids.seq(it) }, pet.attackAnimations)
        assertEquals(Dmm2Ids.spot(4437), pet.projectile)
        assertEquals(Dmm2Ids.sound(12648), pet.attackSound)
    }

    @Test
    fun `she casts both ices, one in twenty-four`() {
        val pet = UniquePet.DEATH
        val chance = BarrowsPets.iceChance(pet)
        assertEquals(24, chance)
        val world = mockk<World>(relaxed = true)
        every { world.random(chance - 1) } returns 0
        every { world.random(1) } returnsMany listOf(0, 1)
        assertEquals(listOf(CombatSpell.ICE_BARRAGE, CombatSpell.ICE_BLITZ), List(2) { BarrowsPets.iceSpell(world, pet) })
        every { world.random(chance - 1) } returns 1
        assertNull(BarrowsPets.iceSpell(world, pet))
    }

    /** The client keeps a body where it is until its animation ends: Nana's blow from the sled (1464) held its last frame for 400 seconds. */
    @Test
    fun `no pet's attack holds him in his place`() {
        for (pet in UniquePet.values()) {
            for (id in pet.attackAnimations) {
                val anim = assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, id), "${pet.petName} $id")
                assertTrue(anim.cycleLength <= 12, "${pet.petName}: $id takes ${anim.cycleLength} cycles")
            }
        }
    }

    /** Audit 30-12: the cow teleport of Cow1337 (18577) ends in the ground and stayed there: nobody saw him until he walked. */
    @Test
    fun `no pet stays in the last frame of his arrival`() {
        for (pet in UniquePet.values()) {
            val rise = pet.riseAnimation.takeIf { it >= 0 } ?: continue
            val anim = assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, rise), "${pet.petName} $rise")
            val longest = PetShapes.settleTicks(SummoningTestCache.definitions, rise) ?: (anim.frameLength * 20 / 600)
            assertTrue(longest <= 8, "${pet.petName}: $rise keeps him for $longest ticks")
        }
        val cow = assertNotNull(PetShapes.settleTicks(SummoningTestCache.definitions, UniquePet.COW1337.riseAnimation), "the cow teleport is ended")
        assertTrue(cow in 1..6, "$cow ticks")
    }

    @Test
    fun `their specials are his table`() {
        assertEquals(
            listOf(Special.BANANA_SPLIT, Special.PAN_SLAM, Special.WITHDRAWAL, Special.FIRE_SURGE, Special.TEARS, Special.TEARS, Special.RAISE),
            (funny + UniquePet.DEATH).map { it.special },
        )
        // Two blows, the second as the first; tears before the only one, all before his next attack.
        for (pet in funny.filter { it.special.shots.isNotEmpty() || it.special.lead > 0 }) {
            val move = assertNotNull(BarrowsPets.move(pet), pet.petName)
            assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, move.next), pet.petName)
            assertTrue(pet.special.lead + pet.special.shots.size * pet.special.beat < pet.speed, pet.petName)
        }
        assertEquals(860, BarrowsPets.move(UniquePet.BROKE_BILLY)?.animation)
        val surge = assertNotNull(BarrowsPets.move(UniquePet.YOURE_FIRED))
        assertEquals(listOf(OsrsGfx.FIRE_SURGE_CASTING, OsrsGfx.FIRE_SURGE_TRAVEL, OsrsGfx.FIRE_SURGE_IMPACT), listOf(surge.graphic, surge.projectile, surge.impactGraphic))
        for (gfx in listOf(340, UniquePet.YOURE_FIRED.graphic, UniquePet.YOURE_FIRED.projectile, UniquePet.YOURE_FIRED.impactGraphic)) {
            assertNotNull(SummoningTestCache.definitions.getNullable(SpotAnimDef::class.java, gfx), "$gfx")
        }
    }

    @Test
    fun `everyone of them jokes in a fight`() {
        for (pet in funny + UniquePet.DEATH) assertTrue(BarrowsPetTalk.linesOf(pet, BarrowsPetTalk.Moment.FIGHT_JOKE).size >= 12, pet.petName)
    }

    /** SPELER 2026-12-29 20:25 ("acsension crossbow laat gedeelte van handen onzichtbaar"): on a woman they hung under her hands. */
    @Test
    fun `a woman holds the Ascension crossbows where her hands are`() {
        val def = SummoningTestCache.definitions.get(ItemDef::class.java, assertNotNull(Dmm2Ids.item(ArchiveWeapons.CROSSBOW_SOURCE)))
        assertEquals("Ascension crossbows", def.name)
        val bytes = assertNotNull(SummoningTestCache.library.data(19, def.id ushr 8, def.id and 0xFF))
        val at = gg.rsmod.game.tools.importer.ItemDefCodec.payloadOffsets(bytes).toMap()
        assertEquals(listOf<Byte>(0, -17, 6), bytes.copyOfRange(assertNotNull(at[126]), at.getValue(126) + 3).toList())
    }
}
