package gg.rsmod.plugins.content.combat.attack

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** Owner bug 2026-12-30: Commander Zilyana from the Item Tool killed every shopkeeper, butterfly and pet around her. */
class NpcAttacksAroundTests {
    @kotlin.test.BeforeTest
    fun unloadMultiZones() = gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones.unload()

    private val tile = Tile(3200, 3200)
    private lateinit var boss: Npc
    private lateinit var target: Player
    private lateinit var near: Player
    private lateinit var far: Player
    private lateinit var dead: Player

    private fun scene(multi: Boolean) {
        val world = mockk<World>(relaxed = true)
        every { world.getMultiCombatRegions() } returns if (multi) mutableSetOf(tile.regionId) else mutableSetOf()
        every { world.instanceAllocator.getMap(any()) } returns null
        fun player(at: Tile, isDead: Boolean = false) = mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.tile } returns at
            every { it.isDead() } returns isDead
        }
        boss = mockk(relaxed = true)
        every { boss.world } returns world
        every { boss.tile } returns tile
        every { boss.getSize() } returns 2
        target = player(tile.transform(2, 0))
        near = player(tile.transform(9, 0)) // 8 tiles from her east side
        far = player(tile.transform(10, 0))
        dead = player(tile.transform(0, 2), isDead = true)
        val bystander = mockk<Npc>(relaxed = true)
        every { bystander.tile } returns tile.transform(3, 3)
        every { world.players.forEach(any()) } answers { listOf(target, near, far, dead).forEach(firstArg<(Player) -> Unit>()) }
        every { world.npcs.forEach(any()) } answers { listOf(boss, bystander).forEach(firstArg<(Npc) -> Unit>()) }
    }

    @Test
    fun `an attack on everyone nearby hits players only, up to its radius`() {
        scene(multi = true)
        assertEquals(setOf(target, near), NpcAttacks.around(boss, target, boss.tile, 2, 8))
    }

    @Test
    fun `in single-way combat it hits its target only`() {
        scene(multi = false)
        assertEquals(setOf(target), NpcAttacks.around(boss, target, boss.tile, 2, 8))
    }
}
