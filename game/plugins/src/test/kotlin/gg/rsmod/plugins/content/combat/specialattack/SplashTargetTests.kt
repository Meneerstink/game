package gg.rsmod.plugins.content.combat.specialattack

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Combat run 2026-09-29: area attacks (Burst/Barrage, chinchompas, area specials) share [SpecialAttackSupport.canSplash], and the
 * can_attack hooks (Castle Wars / Soul Wars teams, Duel Arena, breach protection) now gate player victims as well as npcs.
 */
class SplashTargetTests {
    /** COMBATENGAGE-FLAKY: multi comes from mocked multi.yml chunks here; a class that loaded the plugins (multiway_combat) leaves the real surface map in this JVM. */
    @kotlin.test.BeforeTest
    fun unloadMultiZones() = gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones.unload()

    @Test
    fun `shield bash uses the primary zone and self based powerstab keeps its caster gate`() {
        val root = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons")
        val shield = java.io.File(root, "cox_weapon_specials.plugin.kts").readText().substringAfter("CoxLootItems.local(21015)")
        assertTrue("if (!primary.tile.isMulti(world)) return@register" in shield)
        assertFalse("if (!player.tile.isMulti(world))" in shield)
        val powerstab = java.io.File(root, "melee_specials.plugin.kts").readText()
            .substringAfter("SpecialAttacks.register(60, Items.DRAGON_2H_SWORD)").substringBefore("SpecialAttacks.register(")
        assertTrue("requireCasterMulti = true" in powerstab)
    }

    private val tile = Tile(3200, 3200)

    @Test
    fun `halberd Sweep follows the three tile shape for straight and diagonal swings`() {
        assertEquals(
            listOf(tile, tile.transform(0, -1), tile.transform(0, 1)),
            SpecialAttackSupport.sweepTiles(tile.transform(-2, 0), tile),
        )
        assertEquals(
            listOf(tile, tile.transform(1, 0), tile.transform(0, 1)),
            SpecialAttackSupport.sweepTiles(tile.transform(-1, -1), tile),
        )
    }

    @Test
    fun `halberd Sweep never adds secondary targets to a hit on a large monster`() {
        val world = world(canAttack = true)
        val attacker = victim(world)
        val giant = caster(world)
        every { giant.getSize() } returns 2
        every { giant.tile } returns tile
        assertTrue(SpecialAttackSupport.sweepTargets(attacker, giant).isEmpty())
    }

    @Test
    fun `dragon mace and scimitar specials use the sourced defence rolls`() {
        val script = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/melee_specials.plugin.kts").readText()
        val mace = script.substringAfter("SpecialAttacks.register(25, Items.DRAGON_MACE)").substringBefore("SpecialAttacks.register(")
        val scimitar = script.substringAfter("SpecialAttacks.register(55, Items.DRAGON_SCIMITAR").substringBefore("SpecialAttacks.register(")
        assertTrue("accuracy = 1.25, damage = 1.5, defenceStyle = StyleType.CRUSH" in mace)
        assertTrue("accuracy = 1.25, defenceStyle = StyleType.SLASH" in scimitar)
    }

    @Test
    fun `Shove steps around an east or west obstacle and uses the preferred free side`() {
        val collision = CollisionManager(ChunkSet(mockk<World>(relaxed = true)))
        val west = tile.transform(-1, 0)
        val east = tile.transform(1, 0)
        assertEquals(east, SpecialAttackSupport.shoveDestination(west, tile, collision))
        assertEquals(west, SpecialAttackSupport.shoveDestination(east, tile, collision))

        fun block(at: Tile) {
            val update = CollisionUpdate.Builder().apply {
                setType(CollisionUpdate.Type.ADD)
                putTile(at, false, *Direction.values().filter { it != Direction.NONE }.toTypedArray())
            }.build()
            collision.applyUpdate(update)
        }

        block(east)
        block(west)
        assertEquals(tile.transform(1, 1), SpecialAttackSupport.shoveDestination(west, tile, collision))
        assertEquals(tile.transform(-1, -1), SpecialAttackSupport.shoveDestination(east, tile, collision))

        block(tile.transform(1, 1))
        assertEquals(tile.transform(1, -1), SpecialAttackSupport.shoveDestination(west, tile, collision))
        block(tile.transform(1, -1))
        assertNull(SpecialAttackSupport.shoveDestination(west, tile, collision))
        block(tile.transform(0, 1))
        assertNull(SpecialAttackSupport.shoveDestination(tile.transform(0, -1), tile, collision))
    }

    @Test
    fun `a player victim refused by a can_attack hook is not splashed`() {
        val world = world(canAttack = false)
        assertFalse(SpecialAttackSupport.canSplash(caster(world), victim(world)))
    }

    @Test
    fun `a player victim every hook allows is splashed`() {
        val world = world(canAttack = true)
        assertTrue(SpecialAttackSupport.canSplash(caster(world), victim(world)))
    }

    @Test
    fun `dead, invisible or offline victims are never splashed`() {
        val world = world(canAttack = true)
        val dead = victim(world).also { every { it.isDead() } returns true }
        val invisible = victim(world).also { every { it.invisible } returns true }
        val offline = victim(world).also { every { it.isOnline } returns false }
        listOf(dead, invisible, offline).forEach { assertFalse(SpecialAttackSupport.canSplash(caster(world), it)) }
    }

    private fun world(canAttack: Boolean): World {
        val world = mockk<World>(relaxed = true)
        every { world.getMultiCombatRegions() } returns mutableSetOf(tile.regionId)
        every { world.plugins.canAttack(any(), any(), any()) } returns canAttack
        return world
    }

    private fun caster(world: World): Npc {
        val npc = mockk<Npc>(relaxed = true)
        every { npc.world } returns world
        return npc
    }

    private fun victim(world: World): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.world } returns world
        every { p.tile } returns tile
        every { p.isDead() } returns false
        every { p.invisible } returns false
        every { p.isOnline } returns true
        every { p.lock } returns LockState.NONE
        return p
    }
}
