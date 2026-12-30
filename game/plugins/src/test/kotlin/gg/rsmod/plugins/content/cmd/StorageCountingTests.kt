package gg.rsmod.plugins.content.cmd

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.cox.CoxStorage
import gg.rsmod.plugins.content.areas.poh.PohCostume
import gg.rsmod.plugins.content.areas.poh.PohCostumeOsrs
import gg.rsmod.plugins.content.areas.poh.PohStorage
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** TESTPLAN-3012, part 229: the costume room and the Chambers of Xeric storage never lose, make or refresh an item, whatever is clicked. */
class StorageCountingTests {
    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        val bank = ItemContainer(DEFINITIONS, BANK_KEY)
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        val varps = VarpSet((0 until 4000).toSet())
        val attr = AttributeMap()
        every { world.definitions } returns DEFINITIONS
        every { player.world } returns world
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { player.equipment } returns equipment
        every { player.varps } returns varps
        every { player.varcs } returns MutableList(4000) { 0 }
        every { player.attr } returns attr
        return player
    }

    private fun Item.line() = "$id" + attr.filterKeys { it != ItemAttribute.BANK_TAB }.toSortedMap()

    /** item id with its attributes -> amount, over the bag and [extra] */
    private fun count(bag: ItemContainer, extra: List<Item>): Map<String, Long> =
        (bag.rawItems.filterNotNull() + extra).groupBy { it.line() }.mapValues { (_, l) -> l.sumOf { it.amount.toLong() } }.toSortedMap()

    private fun stackable(id: Int) = DEFINITIONS.get(ItemDef::class.java, id).let { it.stackable || it.noted }

    @Test
    fun `random clicks in the raid storage keep every item with its charges, runes and broken state`() {
        for (seed in 1L..40L) {
            val random = Random(seed)
            val bag = ItemContainer(DEFINITIONS, INVENTORY_KEY)
            val size = listOf(5, 25, 120)[random.nextInt(3)]
            bag[0] = Item(Items.ABYSSAL_WHIP).putAttr(ItemAttribute.CHARGES, 77)
            bag[1] = Item(Items.ABYSSAL_WHIP).putAttr(ItemAttribute.BROKEN, 1)
            bag[2] = Item(Items.ABYSSAL_WHIP)
            bag[3] = Item(12791).putAttr(ItemAttribute.RUNE_POUCH_ID_1, 560).putAttr(ItemAttribute.RUNE_POUCH_AMOUNT_1, 1600)
            bag[4] = Item(560, 5000)
            bag[5] = Item(Items.COINS_995, Int.MAX_VALUE - 10)
            bag[6] = Item(Items.SHARK).toNoted(DEFINITIONS).let { Item(it.id, 30) }
            for (i in 7..14) bag[i] = Item(Items.SHARK)
            var stored = mutableListOf<Item>()
            if (seed % 2 == 0L) stored.add(Item(Items.COINS_995, 500))
            val before = count(bag, stored)
            repeat(400) { n ->
                val amount = listOf(1, 5, 10, 3, Int.MAX_VALUE)[random.nextInt(5)]
                val step = "seed $seed click $n"
                val had = count(bag, emptyList())
                val moved =
                    if (random.nextBoolean()) {
                        val slot = random.nextInt(28)
                        val item = bag[slot]
                        if (item == null) 0 else CoxStorage.store(bag, slot, minOf(amount, bag.getItemCount(item.id)), stored, size, stackable(item.id))
                    } else if (stored.isNotEmpty()) {
                        val slot = random.nextInt(stored.size)
                        CoxStorage.take(stored, slot, amount, bag, stackable(stored[slot].id))
                    } else {
                        0
                    }
                assertTrue(moved in 0..amount, step)
                assertEquals(moved == 0, had == count(bag, emptyList()), step)
                assertTrue(stored.size <= size && stored.all { it.amount > 0 }, step)
                // through the save every time, exactly as the private storage is kept
                stored = LootKeys.decode(LootKeys.encode(stored)).toMutableList()
                assertEquals(before, count(bag, stored), step)
            }
        }
    }

    @Test
    fun `the clicked item goes first and an old save still reads`() {
        val bag = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        bag[0] = Item(Items.ABYSSAL_WHIP)
        bag[9] = Item(Items.ABYSSAL_WHIP).putAttr(ItemAttribute.CHARGES, 5)
        val stored = LootKeys.decode("385:1,560:200").toMutableList()
        assertEquals(1, CoxStorage.store(bag, 9, 1, stored, 25, false))
        assertEquals(5, stored.last().getAttr(ItemAttribute.CHARGES))
        assertEquals(null, bag[9])
        assertEquals(1, CoxStorage.store(bag, 0, 1, stored, 25, false))
        assertEquals(1, CoxStorage.take(stored, 2, 1, bag, false))
        assertEquals(5, bag[0]?.getAttr(ItemAttribute.CHARGES))
        assertEquals(listOf(385 to 1, 560 to 200, Items.ABYSSAL_WHIP to 1), stored.map { it.id to it.amount })
    }

    @Test
    fun `random clicks in every costume-room piece never lose or make an item, and a broken cape stays broken`() {
        assertTrue(PohCostumeOsrs.ported, "the costume window is not in this cache")
        for ((n, entry) in PohCostume.BOXES.entries.withIndex()) {
            val (piece, box) = entry
            val random = Random(n.toLong())
            val player = newPlayer()
            PohCostumeOsrs.openForTest(player, piece, 0)
            val ids = PohCostume.sets(box).flatMap { it.ids.toList() }.distinct()
            if (ids.isEmpty()) continue
            repeat(20) { player.inventory[it] = Item(ids[random.nextInt(ids.size)]) }
            player.inventory[20] = Item(ids[0]).putAttr(ItemAttribute.BROKEN, 1)
            player.inventory[21] = Item(Items.ABYSSAL_WHIP).putAttr(ItemAttribute.CHARGES, 9)
            fun stored() = PohStorage.stored(player, box.family).map { Item(it) }
            val before = count(player.inventory, stored())
            var most = 0
            repeat(150) { k ->
                if (k % 10 == 0) clearMocks(player, player.world, answers = false, childMocks = false, exclusionRules = false)
                when (random.nextInt(6)) {
                    0, 1 -> PohCostumeOsrs.storeSlot(player, random.nextInt(28))
                    2 -> PohCostumeOsrs.depositAll(player)
                    else -> {
                        val kind = OsrsUiWindowsPort.COSTUME_KINDS[random.nextInt(OsrsUiWindowsPort.COSTUME_KINDS.size)]
                        PohCostumeOsrs.click(player, kind.block(random.nextInt(kind.count)) + listOf(1, 2, 8, 9, 10, 11)[random.nextInt(6)], false)
                    }
                }
                most = maxOf(most, stored().size)
                assertEquals(before, count(player.inventory, stored()), "piece $piece click $k")
            }
            assertTrue(most > 0 || box.limit == 0, "piece $piece: nothing was ever stored, so nothing was tested")
        }
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
