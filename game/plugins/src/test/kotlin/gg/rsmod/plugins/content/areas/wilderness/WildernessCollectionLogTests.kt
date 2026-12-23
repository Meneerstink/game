package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.items.osrs.CasketTeleportScrolls
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages
import gg.rsmod.plugins.content.quests.tab.DropSources
import kotlin.test.*

class WildernessCollectionLogTests {
    @Test fun `every revenant has both scroll rolls and the scroll fills the Revenants page`() {
        val f = WildernessBossTestSupport.Fixture()
        val scroll = Items.REVENANT_CAVE_TELEPORT
        try {
            for (rev in RevenantCaveRevenants.REVS) {
                val source = assertNotNull(DropSources.forNpc(f.player, rev.id))
                val view = DropSources.view(f.player, source, 1.0)
                val chances = DropSources.itemChances(view)
                assertTrue(Items.ANCIENT_CRYSTAL in chances, rev.name)
                // The independent Deadman roll still appears when the NPC qualifies.
                val tableView = DropSources.View(view.always, view.lines.filterNot { it.key == "emblem" })
                val emblems = DropSources.itemChances(tableView)
                assertTrue((1..6).all { RevenantCaveRevenants.emblem(it) in emblems }, rev.name) // owner decision N522
                val lines = view.lines.filter { it.item == scroll }
                assertEquals(2, lines.size, rev.name)
                val cb = rev.combat
                val a = RevenantCaveRevenants.a(cb)
                val b = RevenantCaveRevenants.b(cb)
                assertEquals((minOf(a, b) - 1.0) / a * 10 / 198, lines.single { "5" in it.quantity }.normal, 1e-10)
                assertEquals(5.0 / (250 - cb), lines.single { it.quantity == "1" }.normal, 1e-10)
            }
            val pages = CollectionLogPages.all(f.player)
            assertEquals(listOf("revenants"), pages.filter { scroll in it.items }.map { it.key })
            assertTrue(pages.none { Items.WILDERNESS_CRABS_TELEPORT in it.items })
            val revenant = RevenantCaveRevenants.REVS.first()
            val source = assertNotNull(DropSources.forNpc(f.player, revenant.id))
            assertEquals(listOf(scroll), CollectionLog.record(f.player, source.key, listOf(scroll to 1)))
        } finally { CollectionLogPages.reset() }
    }

    @Test fun `revenant scroll defaults to north and can target all three OSRS entrances`() {
        assertEquals(
            listOf(Tile(3128, 3832), Tile(3067, 3740), Tile(3073, 3654)),
            CasketTeleportScrolls.REVENANT_ENTRANCES,
        )
    }

    @Test fun `a boss drop cannot fill an unrelated clue or chest page but can fill its own unique page`() {
        val f = WildernessBossTestSupport.Fixture()
        val page = CollectionLogPages.Category.BOSSES
        CollectionLogPages.install(listOf(
            CollectionLogPages.Page("callisto", page, "Callisto and Artio", listOf("npc:15076", "npc:15083"), listOf(Items.VOIDWAKER_HILT)),
            CollectionLogPages.Page("scorpia", page, "Scorpia", listOf("npc:15055"), listOf(Items.ODIUM_SHARD_3)),
            CollectionLogPages.Page("elite", CollectionLogPages.Category.CLUES, "Clues", emptyList(), listOf(Items.SUPER_RESTORE_4, Items.RUNE_KITESHIELD)),
        ))
        try {
            assertEquals(emptyList(), CollectionLog.record(f.player, "npc:15076", listOf(Items.SUPER_RESTORE_4 to 4)))
            assertEquals(emptyList(), CollectionLog.record(f.player, "npc:15055", listOf(Items.RUNE_KITESHIELD to 1)))
            assertTrue(CollectionLog.entries(f.player).isEmpty())
            assertEquals(listOf(Items.VOIDWAKER_HILT), CollectionLog.record(f.player, "npc:15083", listOf(Items.VOIDWAKER_HILT to 1)))
            assertEquals(listOf(Items.ODIUM_SHARD_3), CollectionLog.record(f.player, "npc:15055", listOf(Items.ODIUM_SHARD_3 to 1)))
            assertEquals(listOf(Items.RUNE_KITESHIELD), CollectionLog.record(f.player, "elite", listOf(Items.RUNE_KITESHIELD to 1)))
        } finally { CollectionLogPages.reset() }
    }

    @Test fun `the chest guardian still logs its emblem on the Breaches page without being a breach kill-count source`() {
        val f = WildernessBossTestSupport.Fixture()
        val breach = CollectionLogPages.Page("breach", CollectionLogPages.Category.DEADMAN, "Breaches", listOf("npc:1"), listOf(Items.ODIUM_SHARD_1))
        CollectionLogPages.install(listOf(breach))
        try {
            assertEquals(listOf(Items.ODIUM_SHARD_1), CollectionLog.record(f.player, "guardian", listOf(Items.ODIUM_SHARD_1 to 1)))
            assertFalse("guardian" in breach.sources)
            assertEquals(emptyList(), CollectionLog.record(f.player, "npc:999", listOf(Items.ODIUM_SHARD_1 to 1)))
        } finally { CollectionLogPages.reset() }
    }
}
