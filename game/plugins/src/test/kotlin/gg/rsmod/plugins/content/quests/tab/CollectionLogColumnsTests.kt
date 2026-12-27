package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.CollectionLogInterfaceTool as T
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Collection Log window (owner 23-12: equal to OSRS) and the lists on it (N297). */
class CollectionLogColumnsTests {
    @Test
    fun `N297 06 KBD, Corp and DK lists match OSRS with our local item names`() {
        assertEquals(listOf("Prince black dragon", "Kbd heads", "Dragon pickaxe", "Draconic visage"), CollectionLogPages.OSRS["king black dragon"])
        val corp = CollectionLogPages.OSRS.getValue("corporeal beast")
        assertEquals(corp.indexOf("Holy elixir") + 1, corp.indexOf("Spirit shield"), "spirit shield between elixir and jar")
        val dk = CollectionLogPages.OSRS.getValue("dagannoth kings")
        assertTrue(listOf("Archers' ring", "Seers' ring", "Dragon hatchet").all { it in dk }, "local names of 6733/6731/6739")
    }

    @Test
    fun `the barrows page uses the OSRS row order and the window the OSRS 6 columns`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/CollectionLogPages.kt").readText()
        assertTrue("Barrows.Brother.KARIL, Barrows.Brother.AHRIM, Barrows.Brother.DHAROK, Barrows.Brother.GUTHAN, Barrows.Brother.TORAG, Barrows.Brother.VERAC" in src)
        assertEquals(6, T.COLUMNS)
        assertTrue(Items.BOLT_RACK > 0)
    }

    @Test
    fun `SPELER-20261226-19 a Deadman page keeps every set together in one order and the pets follow OSRS`() {
        val spear = Items.VESTAS_SPEAR
        val mixed = listOf(5_000_001, Items.ZURIELS_STAFF, Items.VESTAS_LONGSWORD, Items.STATIUSS_PLATELEGS, Items.ZURIELS_HOOD, Items.STATIUSS_FULL_HELM,
            spear, Items.VESTAS_CHAINBODY, Items.STATIUSS_PLATEBODY, 5_000_002, Items.VESTAS_CHAINBODY)
        val sorted = CollectionLogPages.sortDeadman(mixed) { it < 5_000_000 }
        assertEquals(listOf(Items.VESTAS_CHAINBODY, Items.VESTAS_LONGSWORD, spear, Items.STATIUSS_FULL_HELM, Items.STATIUSS_PLATEBODY,
            Items.STATIUSS_PLATELEGS, Items.ZURIELS_HOOD, Items.ZURIELS_STAFF, 5_000_001, 5_000_002), sorted)
        val chest = gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestLoot.FIXED.map { it.item }
        val breach = gg.rsmod.plugins.content.mechanics.pvp.breach.BreachLoot.MEGA_RARE + gg.rsmod.plugins.content.mechanics.pvp.breach.BreachLoot.RARE.map { it.item }
        assertEquals(emptyList(), (chest + breach).filter { it !in CollectionLogPages.DEADMAN_ORDER }, "every reward of the two pages has its place")
        val names = mapOf(1 to "Zebra pet", 2 to "Hellpuppy", 3 to "Abyssal orphan", 4 to "Ant pet")
        assertEquals(listOf(3, 2, 4, 1), CollectionLogPages.sortPets(listOf(1, 2, 3, 4)) { names.getValue(it) })
    }

    private val fonts = LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4)

    @Test
    fun `the window's components are in order, its scripts have their own numbers and the server's tabs are the window's`() {
        val layout = T.layout(fonts) { 1 }
        assertEquals((5482..5487).toSet(), T.scripts(layout, fonts).keys)
        assertEquals(T.TABS.map { it.first }, CollectionLogPages.Category.values().map { it.title })
        for (name in listOf("CLOSE", "BURGER", "SEARCH", "BACK", "LIST", "ITEMS", "RESULTS", "LATEST", "BOOK", "TAB5_ON", "CARD5_FILL", "RANK_STAFF", "NEXT_BORDER", "MENU1_ON")) assertTrue(T.id(name) > 0, name)
        assertEquals(500 to 314, layout.components[T.id("WINDOW")].let { it.w to it.h }, "OpenRS2 2686 interface 621:0")
        for (art in T.ART.keys) assertTrue(File("../../data/art/collection-log/$art.png").isFile, art)
        val numbers = T.ART.values + gg.rsmod.game.tools.importer.DropViewerInterfaceTool.ART.values
        assertEquals(numbers.size, numbers.toSet().size, "no sprite number twice")
    }

    @Test
    fun `the header grows with the count lines like OSRS`() {
        assertEquals(listOf(41, 46, 58, 70, 82), (0..4).map { T.headerHeight(it) })
    }

    @Test
    fun `the ranks are OSRS' own on a log of OSRS' size and scale with ours`() {
        val osrs = CollectionLogRanks.of(1738)
        assertEquals(listOf(100, 300, 500, 700, 900, 1000, 1100, 1200, 1550), osrs.map { it.from })
        assertEquals("Bronze" to "Gilded", osrs.first().title to osrs.last().title)
        val ours = CollectionLogRanks.of(900).map { it.from }
        assertEquals(ours.sorted().distinct(), ours)
        assertEquals(800, ours.last())
        for (total in listOf(1, 20, 300)) CollectionLogRanks.of(total).map { it.from }.let { assertEquals(it.sorted().distinct(), it) }
    }

    @Test
    fun `the day of a new item is told like OSRS and old records without a day still read`() {
        assertEquals(listOf("recently", "today", "yesterday", "3 days ago"), listOf(0L, 100L, 99L, 97L).map { CollectionLogUi.ago(it, 100L) })
        val player = mockk<Player>(relaxed = true)
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        attributes[CollectionLog.RECENT] = "4151:kbd:12;11286:kbd:3:20445"
        val recent = CollectionLog.recent(player)
        assertEquals(listOf(0L, 20445L), recent.map { it.day })
        assertEquals(listOf(12, 3), recent.map { it.kc })
    }

    @Test
    fun `searching finds items by their name and whole pages by theirs, in the order of the tabs`() {
        val pages = listOf(
            CollectionLogPages.Page("chest", CollectionLogPages.Category.DEADMAN, "Deadman's Chest", emptyList(), listOf(Items.ABYSSAL_WHIP)),
            CollectionLogPages.Page("kbd", CollectionLogPages.Category.BOSSES, "King Black Dragon", emptyList(), listOf(Items.KBD_HEADS, Items.DRACONIC_VISAGE)),
        )
        CollectionLogPages.install(pages)
        val lib = com.displee.cache.CacheLibrary("../../data/cache")
        try {
            val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
            val definitions = gg.rsmod.game.fs.DefinitionSet().apply { loadAll(lib) }
            every { world.definitions } returns definitions
            val player = mockk<Player>(relaxed = true)
            every { player.world } returns world
            fun find(q: String) = CollectionLogUi.find(player, q).map { it.page.key to it.items }
            assertEquals(emptyList(), find(""))
            assertEquals(listOf("chest" to listOf(Items.ABYSSAL_WHIP)), find("Whip"))
            assertEquals(listOf("kbd" to listOf(Items.KBD_HEADS, Items.DRACONIC_VISAGE)), find("king black"))
            assertEquals(listOf("kbd" to listOf(Items.DRACONIC_VISAGE)), find("visage"))
            assertEquals(emptyList(), find("no such thing"))
        } finally {
            CollectionLogPages.reset()
            lib.close()
        }
    }

    @Test
    fun `the list stripes and the open page have the OSRS transparencies`() {
        assertEquals(listOf(235, 255, 235, 200), listOf(CollectionLogUi.stripe(0, false), CollectionLogUi.stripe(1, false), CollectionLogUi.stripe(2, false), CollectionLogUi.stripe(1, true)))
    }
}
