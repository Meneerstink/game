package gg.rsmod.plugins.content.areas

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * NPC-OPTIES-TELLING/05: cache options that did nothing. Bill Teach 3157 "Travel", Brother Tranquility 5667/5668 "Transport" and
 * Razmire 7899 "Trade-General-Store" / "Trade-Builders-Store" are bound by the compiled scripts, and Razmire's two shops exist with
 * the OSRS stock.
 */
class NpcOptionsTelling05Tests {
    private fun N11Fixture.npcOptions(vararg options: String) {
        every { definitions.get(NpcDef::class.java, any()) } answers {
            NpcDef(secondArg()).apply { options.forEachIndexed { i, name -> this.options[i] = name } }
        }
    }

    @Test
    fun `Bill Teach Travel and Brother Tranquility Transport are bound on their cache slot`() {
        N11Fixture().use { f ->
            f.npcOptions("Talk-to", "", "Travel", "Transport")
            f.load("areas.mosleharmless.Mos_le_harmless_travel_plugin")
            assertTrue(3 in f.repo.boundNpcOptions(3157), "Bill Teach 3157 Travel")
            assertTrue(4 in f.repo.boundNpcOptions(5667), "Brother Tranquility 5667 Transport")
            assertTrue(4 in f.repo.boundNpcOptions(5668), "Brother Tranquility 5668 Transport")
        }
    }

    @Test
    fun `Razmire opens his general store and his builders store with the OSRS stock`() {
        N11Fixture().use { f ->
            f.npcOptions("Talk-to", "", "Trade-General-Store", "Trade-Builders-Store")
            f.load("areas.morytania.Razmire_shops_plugin")
            val shops = f.repo.javaClass.getDeclaredField("shops").apply { isAccessible = true }.get(f.repo) as Map<*, *>
            val general = assertNotNull(shops["Razmire General Store."] as Shop?, "the general store exists")
            val builders = assertNotNull(shops["Razmire Builders Merchants."] as Shop?, "the builders store exists")
            assertEquals(12, general.items.count { it != null })
            assertTrue(general.items.any { it?.item == Items.FLAMTAER_HAMMER }, "the general store sells the Flamtaer hammer")
            assertEquals(
                listOf(Items.LIMESTONE, Items.LIMESTONE_BRICK, Items.TIMBER_BEAM, Items.SWAMP_PASTE, Items.PLANK),
                builders.items.filterNotNull().map { it.item },
            )
            assertEquals(PurchasePolicy.BUY_STOCK, builders.purchasePolicy)

            every { f.world.getShop(any()) } returns null // only the lookup by name matters here
            assertTrue(f.repo.executeNpc(f.player, 7899, 3), "Trade-General-Store is bound")
            verify { f.world.getShop("Razmire General Store.") }
            assertTrue(f.repo.executeNpc(f.player, 7899, 4), "Trade-Builders-Store is bound")
            verify { f.world.getShop("Razmire Builders Merchants.") }
        }
    }
}
