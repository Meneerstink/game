package gg.rsmod.plugins.content.drops

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.DamageMap
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAllocator
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChest
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Paths

class DeadmanGlobalLootTests {
    private val tile = Tile(3240, 3200)
    private val instanceAllocator = mockk<InstancedMapAllocator>()
    private val definitions = mockk<DefinitionSet>()
    private val world = mockk<World>()
    private val ground = mutableListOf<GroundItem>()

    init {
        every { world.instanceAllocator } returns instanceAllocator
        every { world.definitions } returns definitions
        every { instanceAllocator.getMap(tile) } returns null
        every { world.spawn(capture(ground)) } answers { Unit }
        val emblem = BreachIds.ARCHAIC_EMBLEM_TIER_5
        every { definitions.get(ItemDef::class.java, emblem) } returns ItemDef(emblem)
    }

    @Test
    fun `completed kill outside an instance drops at the NPC for the credited winner`() {
        val winner = player("winner")
        val lastHitter = player("last hitter")
        val creditedKiller = DamageMap().apply {
            add(winner, 60)
            add(lastHitter, 40)
        }.getMostDamage() as Player

        DeadmanGlobalLoot.onNpcCompleted(creditedKiller, npc(100)) { slots ->
            assertEquals(300, slots)
            0
        }

        val drop = ground.single()
        assertEquals(BreachIds.ARCHAIC_EMBLEM_TIER_5, drop.item)
        assertEquals(1, drop.amount)
        assertEquals(tile, drop.tile)
        assertTrue(drop.isOwnedBy(winner))
        assertFalse(drop.isOwnedBy(lastHitter))
    }

    @Test
    fun `instance death skips even a forced roll and consumes the override`() {
        val killer = player("killer")
        val npc = npc(100)
        DeadmanGlobalLoot.forceRollOnNextKill(killer)
        every { instanceAllocator.getMap(tile) } returns mockk<InstancedMap>()
        DeadmanGlobalLoot.onNpcCompleted(killer, npc) { error("Instance kill must not use randomness") }
        assertTrue(ground.isEmpty())

        every { instanceAllocator.getMap(tile) } returns null
        DeadmanGlobalLoot.onNpcCompleted(killer, npc) { it - 1 }
        assertTrue(ground.isEmpty())
    }

    @Test
    fun `chest guardian uses its own emblem reward`() {
        val guardian = npc(322)
        guardian.attr[DeadmanChest.GUARDIAN_ATTR] = true
        DeadmanGlobalLoot.onNpcCompleted(player("killer"), guardian) { error("Guardian must not roll twice") }
        assertTrue(ground.isEmpty())
    }

    @Test
    fun `rare subtable starts at level 50 when populated`() {
        val entry = DeadmanGlobalLootTable.Entry(Items.MAGES_BOOK, amount = 1)
        val rare = DeadmanGlobalLootTable.rare.copy(slots = 2, entries = listOf(entry))
        assertTrue(DeadmanGlobalLoot.roll(49, listOf(rare)) { error("Rare roll below level 50") }.isEmpty())
        assertEquals(listOf(entry), DeadmanGlobalLoot.roll(50, listOf(rare)) { 0 })
        assertTrue(DeadmanGlobalLoot.roll(50, listOf(rare)) { 1 }.isEmpty())
    }

    @Test
    fun `tier five starts at level 100 and only one of 300 slots wins`() {
        assertTrue(DeadmanGlobalLoot.roll(99) { error("Emblem roll below level 100") }.isEmpty())
        val wins = (0 until 300).flatMap { slot -> DeadmanGlobalLoot.roll(100) { slot } }
        assertEquals(listOf(DeadmanGlobalLootTable.Entry(BreachIds.ARCHAIC_EMBLEM_TIER_5, 1)), wins)
    }

    @Test
    fun `all enabled entries exist in cache`() {
        val cachePath = System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toString()
        val cacheDefinitions = DefinitionSet()
        cacheDefinitions.load(CacheLibrary(cachePath), ItemDef::class.java)
        for (entry in DeadmanGlobalLootTable.tables.flatMap { it.entries }) {
            val item = cacheDefinitions.getNullable(ItemDef::class.java, entry.itemId)
            assertNotNull("Missing item ${entry.itemId}", item)
            assertEquals("Archaic emblem (tier 5)", item!!.name)
        }
    }

    private fun player(name: String): Player = mockk<Player>().also {
        every { it.attr } returns AttributeMap()
        every { it.uid } returns PlayerUID(name)
    }

    private fun npc(combatLevel: Int): Npc = mockk<Npc>().also {
        every { it.world } returns world
        every { it.tile } returns tile
        every { it.attr } returns AttributeMap()
        every { it.def } returns NpcDef(1).apply { this.combatLevel = combatLevel }
    }
}
