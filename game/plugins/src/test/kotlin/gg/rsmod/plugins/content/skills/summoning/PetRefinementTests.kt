package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.region.ChunkSet
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.skills.summoning.PetCompanions.Way
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.lang.ref.WeakReference
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PETFIJN-2712 (owner 2026-12-27): what he saw wrong with the fighting pets, checked for all of them at once. */
class PetRefinementTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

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

    private fun reach(anim: Int) = assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, anim), "animation $anim").widestFrameSound

    @Test
    fun `a pet on a guard turns to the boss when his owner attacks it and keeps to an order after that`() {
        val guard = mockk<Npc>()
        val boss = mockk<Npc>()
        assertTrue(BarrowsPets.turnsTo(before = null, chosen = boss, current = guard))
        assertTrue(BarrowsPets.turnsTo(before = guard, chosen = boss, current = guard))
        assertFalse(BarrowsPets.turnsTo(before = boss, chosen = boss, current = guard), "ordered onto the guard while his owner stays on the boss")
        assertFalse(BarrowsPets.turnsTo(before = guard, chosen = boss, current = boss))
        assertFalse(BarrowsPets.turnsTo(before = boss, chosen = null, current = guard))
        assertFalse(BarrowsPets.turnsTo(before = null, chosen = boss, current = null), "a pet without an enemy joins as before")
    }

    @Test
    fun `every attack and every special of every fighting pet is heard`() {
        for (pet in FightingPet.ALL) {
            for (anim in pet.attackAnimations) {
                assertTrue(reach(anim) >= NpcCombatAudio.PET_HEARING_TILES || pet.attackSound >= 0 || pet.impactSound >= 0, "${pet.petName}: attack $anim is silent")
            }
            val move = BarrowsPets.move(pet) ?: continue
            // Or in the animation itself, far enough to be heard of a pet (the bang of the Hand cannon).
            assertTrue(move.sound >= 0 || move.animation?.let { reach(it) >= NpcCombatAudio.PET_HEARING_TILES } == true, "${pet.petName}: his special is silent")
        }
        // The swings that were silent: their own sound reaches one or two tiles.
        for (pet in listOf(UniquePet.CRAZY_GNOME, UniquePet.I_DSCIM_YOU, UniquePet.COW1337, BarrowsPets.Brother.DHAROK)) {
            assertTrue(pet.attackAnimations.all { reach(it) in 1 until NpcCombatAudio.PET_HEARING_TILES }, pet.petName)
        }
    }

    @Test
    fun `the gnome's godsword special has the blade and the blow`() {
        val move = assertNotNull(BarrowsPets.move(UniquePet.CRAZY_GNOME))
        assertEquals(3865 to 6980, move.sound to move.impactSound)
    }

    @Test
    fun `the messages keep their colour behind a name with a colour of its own`() {
        assertEquals("the ornate combat dummy", PetMessages.monster("<col=00ffff>Ornate combat dummy</col>"))
        assertEquals(3, setOf(PetMessages.OURS, PetMessages.THEIRS, PetMessages.GOOD).size)
    }

    @Test
    fun `the Ghost Queen has an Ice Blitz every three minutes, the others have none`() {
        assertEquals(listOf<FightingPet>(UniquePet.GHOST_QUEEN), FightingPet.ALL.filter { it.iceCycles > 0 })
        assertEquals(300, UniquePet.GHOST_QUEEN.iceCycles)
        assertEquals(3000, BarrowsPets.ICE_FREEZE_TICKS * 600, "every pet freezes for three seconds")
        var cycle = 1000
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        val owner = mockk<Player>(relaxed = true)
        val attr = AttributeMap()
        every { owner.world } returns world
        every { owner.attr } returns attr
        assertFalse(BarrowsPets.iceDue(owner, UniquePet.GHOST_QUEEN), "she never came out")
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns UniquePet.GHOST_QUEEN.variant!!.npc
        every { npc.attr } returns AttributeMap()
        BarrowsPets.onSpawn(owner, npc)
        assertFalse(BarrowsPets.iceDue(owner, UniquePet.GHOST_QUEEN))
        cycle += 150
        assertTrue(BarrowsPets.iceDue(owner, UniquePet.GHOST_QUEEN), "halfway between two specials")
        assertFalse(BarrowsPets.iceDue(owner, UniquePet.FEAR_REAPER))
    }

    @Test
    fun `a renamed pet keeps its trinket and every new name is a pet`() {
        val trinket = BurdenTrinkets.Tier.values().first().item
        for ((old, new) in Pets.RENAMED) {
            assertEquals(mapOf(new to trinket), BurdenTrinkets.decode("$old=$trinket"), old)
            assertNotNull(Pets.variants.firstOrNull { it.name == new }, new)
            assertTrue(Pets.variants.none { it.name == old }, old)
            assertNotNull(FightingPet.ALL.firstOrNull { it.petName == new }?.variant, new)
        }
        assertEquals(FightingPet.ALL.size, FightingPet.ALL.map { it.petName }.toSet().size)
    }

    // ---- dying, logging out, being left behind ----

    @Test
    fun `logging out heals no wounds and ends no rest, the time away counts`() {
        val text = assertNotNull(BarrowsPets.encode(1_000_000, 50 to "Haunted Queen", mapOf("Tank Torag" to 100)))
        val atOnce = BarrowsPets.decode(text, 1_000_000, 600)
        assertEquals(50 to "Haunted Queen", atOnce.rest)
        assertEquals(mapOf("Tank Torag" to 100), atOnce.wounds)
        val later = BarrowsPets.decode(text, 1_030_000, 600)
        assertEquals(20 to "Haunted Queen", later.rest)
        assertEquals(mapOf("Tank Torag" to 100 + BarrowsPets.Brother.TORAG.hitpoints / 2), later.wounds)
        val rested = BarrowsPets.decode(text, 1_000_000 + 86_400_000L * 365, 600)
        assertEquals(null, rested.rest)
        assertEquals(emptyMap(), rested.wounds)
        assertEquals(50 to "Haunted Queen", BarrowsPets.decode(text, 0, 600).rest, "a clock set back is no harm")
        assertEquals(null, BarrowsPets.encode(1, null, emptyMap()), "nothing to keep")
        assertEquals(null, BarrowsPets.decode("nonsense|r:x:y", 5, 600).rest)
    }

    private fun out(
        pet: FightingPet,
        cycle: () -> Int = { 1000 },
    ): Pair<Player, Npc> {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle() }
        every { world.gameContext.cycleTime } returns 600
        every { world.npcs.contains(any()) } returns true
        val attr = AttributeMap()
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world
        every { owner.attr } returns attr
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns pet.variant!!.npc
        every { npc.world } returns world
        every { npc.attr } returns AttributeMap()
        every { npc.owner } returns owner
        attr[Pets.PET_ATTR] = WeakReference(npc)
        attr[Pets.PET_ITEM_ATTR] = pet.variant!!.item
        return owner to npc
    }

    @Test
    fun `every pet that falls while his owner logs out still has to rest`() {
        for (pet in FightingPet.ALL) {
            val (owner, npc) = out(pet)
            every { npc.isDead() } returns true
            BarrowsPets.onLogout(owner)
            BarrowsPets.endRest(owner) // what is only in memory is gone
            assertEquals(0, BarrowsPets.restSeconds(owner), pet.petName)
            BarrowsPets.onLogin(owner)
            assertTrue(BarrowsPets.restSeconds(owner) in 50..60, "${pet.petName}: ${BarrowsPets.restSeconds(owner)}")
            assertEquals(pet.petName, BarrowsPets.restingPet(owner))
        }
    }

    @Test
    fun `no pet can be put away between his last hitpoint and his fall`() {
        for (pet in FightingPet.ALL) {
            val (owner, npc) = out(pet)
            every { npc.isDead() } returns true
            assertTrue(BarrowsPets.refusePutAway(owner, npc), pet.petName)
        }
    }

    @Test
    fun `a pet brought back beside his owner forgets an enemy that was left behind`() {
        for (distance in listOf(3, BarrowsPets.LEAVES_BEHIND, BarrowsPets.LEAVES_BEHIND + 1, 40)) {
            val (owner, npc) = out(UniquePet.GHOST_QUEEN)
            every { owner.tile } returns Tile(3200, 3200)
            val enemy = mockk<Npc>(relaxed = true)
            every { enemy.tile } returns Tile(3200 + distance, 3200)
            npc.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR] = WeakReference(enemy)
            BarrowsPets.cameBack(owner, npc)
            verify(exactly = if (distance > BarrowsPets.LEAVES_BEHIND) 1 else 0) { npc.resetFacePawn() }
            assertEquals(distance <= Familiar.FOLLOW_RECOVERY_DISTANCE, BarrowsPets.nearOwner(owner, enemy), "helps his owner at $distance tiles")
        }
    }

    /** PET-AUDIT-3012: Zebak (nine tiles) stood with his corner fifteen tiles from an owner who fought him from the edge of the water. */
    @Test
    fun `a pet helps against a large monster as far as his body reaches`() {
        val (owner, _) = out(UniquePet.GHOST_QUEEN)
        val zebak = mockk<Npc>(relaxed = true)
        every { zebak.tile } returns Tile(3200, 3200)
        every { zebak.getSize() } returns 9
        val far = Familiar.FOLLOW_RECOVERY_DISTANCE
        for ((tile, near) in listOf(
            Tile(3208 + far, 3204) to true, Tile(3209 + far, 3204) to false, Tile(3200 - far, 3204) to true, Tile(3199 - far, 3204) to false,
            Tile(3204, 3208 + far) to true, Tile(3204, 3209 + far) to false, Tile(3204, 3204) to true, Tile(3204, 3204, 1) to false,
        )) {
            every { owner.tile } returns tile
            assertEquals(near, BarrowsPets.nearOwner(owner, zebak), "owner at $tile")
        }
    }

    // ---- the little one behind a pet ----

    /** SPELER-20261228-3: fetched back beside his owner, he does not run back to the enemy he was fetched away from. */
    @Test
    fun `a follower fetched back leaves the enemy alone until his owner is near him or fights him`() {
        val focus = gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
        val enemy = mockk<Npc>(relaxed = true)
        every { enemy.tile } returns Tile(3200, 3200)
        val (owner, pet) = out(UniquePet.GHOST_QUEEN)
        var tile = Tile(3209, 3200)
        var walking = true
        every { owner.tile } answers { tile }
        every { owner.hasMoveDestination() } answers { walking }
        pet.attr[focus] = WeakReference(enemy)
        assertFalse(FamiliarCombat.leftBehind(owner, pet, enemy), "never fetched back")

        FamiliarCombat.cameBack(owner, pet)
        assertTrue(FamiliarCombat.leftBehind(owner, pet, enemy), "his owner walks on")
        assertEquals(null, pet.attr[focus], "he lets go of him")
        assertFalse(FamiliarCombat.leftBehind(owner, pet, mockk<Npc>(relaxed = true)), "another enemy")

        owner.attr[focus] = WeakReference(enemy)
        assertFalse(FamiliarCombat.leftBehind(owner, pet, enemy), "his owner fights him")
        owner.attr.remove(focus)
        assertFalse(FamiliarCombat.leftBehind(owner, pet, enemy), "forgiven once is forgiven")

        pet.attr[focus] = WeakReference(enemy)
        FamiliarCombat.cameBack(owner, pet)
        assertTrue(FamiliarCombat.leftBehind(owner, pet, enemy))
        walking = false
        assertFalse(FamiliarCombat.leftBehind(owner, pet, enemy), "his owner stands still in reach of him")
    }

    /** Audit 30-12: in the ticks between two blows he went on running towards an enemy who had teleported to the other end of the world. */
    @Test
    fun `a follower waiting for its next blow stops at once when the enemy is gone`() {
        val (_, pet) = out(UniquePet.GHOST_QUEEN)
        every { pet.tile } returns Tile(3200, 3200)
        val enemy = mockk<Npc>(relaxed = true)
        every { enemy.tile } returns Tile(3200, 3300)
        pet.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR] = WeakReference(enemy)
        val tasks = gg.rsmod.game.model.queue.impl.PawnQueueTaskSet()
        var kept: Any? = null
        var ended = false
        tasks.queue(pet, kotlinx.coroutines.Dispatchers.Unconfined, gg.rsmod.game.model.queue.TaskPriority.STRONG, {
            kept = FamiliarCombat.keepUp(this, pet, ticks = 6, range = 1, shoots = false)
            ended = true
        })
        tasks.cycle()
        assertTrue(ended, "no waiting out the attack delay")
        assertEquals(enemy, kept, "the fight itself decides to let go of him")
        verify(exactly = 1) { pet.stopMovement() }
        verify(exactly = 0) { pet.walkPath(any(), any(), any()) }
    }

    private fun field(vararg blocked: Tile): CollisionManager {
        val collision = CollisionManager(ChunkSet(mockk(relaxed = true)))
        collision.applyUpdate(
            CollisionUpdate.Builder().apply {
                setType(CollisionUpdate.Type.ADD)
                blocked.forEach { putTile(it, true, *Direction.NESW) }
            }.build(),
        )
        return collision
    }

    private fun apart(
        a: Tile,
        b: Tile,
    ) = maxOf(Math.abs(a.x - b.x), Math.abs(a.z - b.z))

    @Test
    fun `it comes out behind its pet, never inside it`() {
        val pet = Tile(3200, 3200)
        for (owner in Direction.RS_ORDER.map { pet.step(it) }) {
            val spot = PetCompanions.behind(field(), pet, owner)
            assertEquals(1, apart(spot, pet), "$owner")
            assertEquals(2, apart(spot, owner), "on the other side of $owner")
        }
        val wall = PetCompanions.behind(field(Tile(3201, 3199), Tile(3201, 3200), Tile(3201, 3201)), pet, Tile(3199, 3200))
        assertTrue(wall.x <= 3200 && apart(wall, pet) == 1, "not in the wall: $wall")
    }

    @Test
    fun `a called pet has its little one with it at once`() {
        val trail = ArrayDeque(listOf(Tile(3200, 3200), Tile(3201, 3200)))
        val walked = PetCompanions.walked(trail, Tile(3206, 3204))
        assertFalse(walked)
        assertEquals(Way.JUMP, PetCompanions.way(Tile(3200, 3200), trail, walked))
        assertEquals(listOf(Tile(3206, 3204)), trail.toList())
        assertEquals(Way.STAY, PetCompanions.way(Tile(3205, 3204), trail, true))
    }

    @Test
    fun `it walks his way, also when he runs, and is never left standing`() {
        val start = Tile(3200, 3200)
        val trail = ArrayDeque(listOf(start))
        assertEquals(Way.WALK, PetCompanions.way(start, trail, true), "on the same tile with nowhere to go back to: a step aside")
        assertTrue(PetCompanions.walked(trail, Tile(3202, 3200)), "he ran")
        assertEquals(listOf(start, Tile(3201, 3200), Tile(3202, 3200)), trail.toList())
        assertEquals(Way.ALONG, PetCompanions.way(start, trail, true))
        assertEquals(Way.STAY, PetCompanions.way(Tile(3201, 3200), trail, true))
        assertEquals(Way.BACK, PetCompanions.way(Tile(3202, 3200), trail, true), "he turned round onto its tile")
        // After a jump on an enemy five tiles away, his pet standing still: it used to stay there.
        assertEquals(Way.WALK, PetCompanions.way(Tile(3207, 3200), ArrayDeque(listOf(Tile(3202, 3200))), true))
        assertEquals(Way.JUMP, PetCompanions.way(Tile(3202, 3200 + PetCompanions.LOST + 1), trail, true))
        repeat(50) { PetCompanions.walked(trail, Tile(3203 + it, 3200)) }
        assertTrue(trail.size <= PetCompanions.LOST + 2)
    }
}
