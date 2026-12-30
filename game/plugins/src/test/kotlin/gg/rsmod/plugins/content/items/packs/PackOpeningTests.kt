package gg.rsmod.plugins.content.items.packs

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** AUDIT-3012: a pack opened from a stack with a full inventory was taken, and its contents were lost. */
class PackOpeningTests {
    private val definitions =
        mockk<DefinitionSet>(relaxed = true).also { defs ->
            every { defs.get(ItemDef::class.java, any()) } answers {
                val id = secondArg<Int>()
                ItemDef(id).apply { name = "item $id"; stacks = id == PACK.pack || id == PACK.content }
            }
        }

    private fun player(packs: Int, junk: Int, shards: Int = 0): Pair<Player, ItemContainer> {
        val inventory = ItemContainer(definitions, 28, ContainerStackType.NORMAL)
        inventory.add(PACK.pack, packs)
        if (shards > 0) inventory.add(PACK.content, shards)
        repeat(junk) { inventory.add(JUNK, 1) }
        return mockk<Player>(relaxed = true).also { every { it.inventory } returns inventory } to inventory
    }

    @Test
    fun `one pack gives its contents`() {
        val (player, inventory) = player(packs = 3, junk = 0)
        assertEquals(1, PackOpening.open(player, PACK, 1))
        assertEquals(2, inventory.getItemCount(PACK.pack))
        assertEquals(PACK.amount, inventory.getItemCount(PACK.content))
    }

    @Test
    fun `a full inventory keeps the pack`() {
        val (player, inventory) = player(packs = 3, junk = 27)
        assertEquals(0, PackOpening.open(player, PACK, 1))
        assertEquals(3, inventory.getItemCount(PACK.pack))
        assertEquals(0, inventory.getItemCount(PACK.content))
    }

    @Test
    fun `the last pack makes its own room, and all of them at once do too`() {
        for (packs in listOf(1, 3)) {
            val (player, inventory) = player(packs, junk = 27)
            assertEquals(packs, PackOpening.open(player, PACK, packs))
            assertEquals(0, inventory.getItemCount(PACK.pack))
            assertEquals(PACK.amount * packs, inventory.getItemCount(PACK.content))
        }
    }

    @Test
    fun `no more is opened than the largest stack can hold`() {
        val (player, inventory) = player(packs = 500_000, junk = 0, shards = 1)
        val opened = PackOpening.open(player, PACK, 500_000)
        assertEquals((Int.MAX_VALUE - 1) / PACK.amount, opened)
        assertEquals(500_000 - opened, inventory.getItemCount(PACK.pack))
        assertEquals(1 + opened * PACK.amount, inventory.getItemCount(PACK.content))
        assertEquals(0, PackOpening.open(player, PACK, 1), "the stack is full")
    }

    private companion object {
        val PACK = PackData.SpiritShard
        const val JUNK = 1
    }
}
