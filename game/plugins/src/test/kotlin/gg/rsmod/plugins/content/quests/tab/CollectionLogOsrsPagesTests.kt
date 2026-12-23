package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildDefenders
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The OSRS 'Other' pages filled by ordinary monsters (nachtrun 23-12). */
class CollectionLogOsrsPagesTests {
    @Test
    fun `a page lists the OSRS order, only what drops, and the item that drops most when two share a name`() {
        val names = mapOf(1 to "Whip", 2 to "Whip", 3 to "Maul")
        val found = CollectionLogOsrsPages.match(listOf("Maul", "Boots", "whip"), mapOf(1 to setOf("a"), 2 to setOf("a", "b"), 3 to setOf("c"))) { names.getValue(it) }
        assertEquals(listOf(3, 2), found.items)
        assertEquals(setOf("a", "b", "c"), found.sources.toSet())
    }

    @Test
    fun `the pages come from the real drop tables and a monster's drop is logged on them`() {
        // The fixture only loads the Wilderness bosses; the abyssal demon gets its whip here.
        DropTableFactory.register(DropTableFactory.build { table("whip") { total(512); obj(Items.ABYSSAL_WHIP, slots = 1); nothing(511) } }, ABYSSAL_DEMON)
        val f = WildernessBossTestSupport.Fixture()
        DropSources.reset()
        CollectionLogPages.reset()
        try {
            val pages = CollectionLogPages.all(f.player)
            fun name(id: Int) = f.player.world.definitions.getNullable(ItemDef::class.java, id)?.name
            val other = pages.filter { it.category == CollectionLogPages.Category.OTHER }
            other.forEach { println("LOGPAGE ${it.key} | ${it.name} | ${it.items.size} | ${it.logSources.size} | ${it.items.map(::name)}") }
            pages.filter { it.category == CollectionLogPages.Category.BOSSES }.forEach { println("BOSSPAGE ${it.name} | ${it.items.map(::name)}") }
            assertEquals(pages.size, pages.map { it.key }.distinct().size, "every key once")
            assertEquals(WarriorsGuildDefenders.ORDER, other.single { it.key == CollectionLogOsrsPages.CYCLOPES }.items)
            assertEquals("All Pets", other.first().name)
            assertEquals("Miscellaneous", other.last().name)
            val slayer = other.single { it.key == "slayer" }
            assertTrue(Items.ABYSSAL_WHIP in slayer.items)
            val demon = assertNotNull(slayer.logSources.firstOrNull { key ->
                DropSources.byKey(f.player, key)?.let { Items.ABYSSAL_WHIP in DropSources.itemChances(DropSources.view(f.player, it, 1.0)) } == true
            })
            assertTrue(demon !in slayer.sources, "no kill-count source")
            assertEquals(listOf(Items.ABYSSAL_WHIP), CollectionLog.record(f.player, demon, listOf(Items.ABYSSAL_WHIP to 1)))
            assertEquals(
                listOf(Items.BRONZE_DEFENDER),
                CollectionLog.record(f.player, CollectionLogOsrsPages.CYCLOPES, listOf(Items.BRONZE_DEFENDER to 1)),
            )
        } finally {
            CollectionLogPages.reset()
            DropSources.reset()
        }
    }

    private companion object {
        const val ABYSSAL_DEMON = 1615
    }
}
