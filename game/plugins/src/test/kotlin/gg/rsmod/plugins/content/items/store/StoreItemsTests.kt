package gg.rsmod.plugins.content.items.store

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.tools.importer.CacheItemProbeTool
import gg.rsmod.game.tools.importer.ItemDefCodec
import gg.rsmod.game.tools.importer.OsrsItemImportTool
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** STORE-ITEMS-2912: the ten looks of the 78 Store are in the cache under the ids, names and options the server uses. */
class StoreItemsTests {
    @Test
    fun `the import batch makes the server's ten items in this order`() {
        val batch = OsrsItemImportTool.BATCHES.getValue("store-items").map { it.own!!.name to it.own!!.options }
        assertEquals(StoreItems.ALL.values.toList(), batch)
        assertEquals((StoreItems.DEADMANS_POISON..StoreItems.DEAD_COLD_CHEST).toList(), StoreItems.ALL.keys.toList())
    }

    @Test
    fun `the cache holds them with their name`() {
        val library = CacheLibrary("../../data/cache")
        try {
            StoreItems.ALL.forEach { (item, look) -> assertEquals(look.first, CacheItemProbeTool.itemData(library, item)?.let(ItemDefCodec::readName)) }
        } finally {
            library.close()
        }
    }

    @Test
    fun `none can be traded, noted or stacked`() {
        StoreItems.ALL.forEach { (item, look) ->
            val def = BacklogBundleWorld.world.definitions.get(ItemDef::class.java, item)
            assertEquals(look.first, def.name)
            assertEquals(look.second, def.inventoryMenu.take(4).filterNotNull())
            assertEquals("Drop", def.inventoryMenu[4])
            assertFalse(def.tradeable, look.first)
            assertFalse(def.stackable, look.first)
            assertTrue(def.noteLinkId <= 0, look.first)
        }
    }
}
