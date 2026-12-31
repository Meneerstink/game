package gg.rsmod.plugins.content.quests.tab

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropBoost
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * N108 / N104 night job 2026-10-24 (spec section E): the Drop Viewer's chances are the roll's own (same functions), the lines
 * stand in groups, the rarest first (N279), every drop table open under its line, a search finds an item inside a fold, the
 * Collection Log records only log items with the kill count, the favourites and the new attributes load from old saves (empty),
 * and a Deadman Task pays exactly once.
 */
class DropViewerTests {
    @Test
    fun `actual fire ruby is on the Infernal Mage log page and records only from that source`() {
        gg.rsmod.plugins.content.mechanics.deadman.Dmm2Boot.install(java.io.File("../../data/cfg/dmm2"))
        val ruby = assertNotNull(gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.FIRE_RUBY.local)
        assertEquals(25016, ruby)
        val mages = intArrayOf(1643, 1644, 1645, 1646, 1647)
        DropTableFactory.register(DropTableFactory.build { table("fire_ruby") { total(64); obj(ruby, slots = 1); nothing(63) } }, *mages)
        val account = Account()
        DropSources.reset()
        CollectionLogPages.reset()
        try {
            // OSRS lists it on the Slayer page; it keeps a page of its own only while no Slayer page can be built from the loaded tables.
            val page = CollectionLogPages.all(account.player).single { ruby in it.items }
            assertTrue(page.key == "slayer" || (page.key == "fire_ruby" && page.items == listOf(ruby)))
            val droppers = DropSources.all(account.player).filter { ruby in DropSources.itemChances(DropSources.view(account.player, it, 1.0)) }
            assertTrue(droppers.isNotEmpty())
            // The superior of the Infernal Mage rolls her table three times (GIDSEN-DROPS-LOG-2812).
            assertTrue(droppers.all { source -> source.npcs.any { it in mages || it == 15390 } })
            assertTrue(droppers.all { it.key in page.sources || it.key in page.logSources })
            assertEquals(emptyList(), CollectionLog.record(account.player, "chest", listOf(ruby to 1)))
            assertFalse(CollectionLog.has(account.player, ruby))
            assertEquals(listOf(ruby), CollectionLog.record(account.player, droppers.first { d -> d.npcs.any { it in mages } }.key, listOf(ruby to 1)))
            assertEquals(1, CollectionLog.entries(account.player).getValue(ruby).count)
        } finally {
            CollectionLogPages.reset()
            DropSources.reset()
        }
    }
    @Test
    fun `SNELPLAN-3112 the armed and the unarmed hobgoblin are two entries with their own loot`() {
        val unarmed = intArrayOf(2685, 2686, 2687, 13100)
        val armed = intArrayOf(2688, 4898)
        DropTableFactory.register(DropTableFactory.build { main { total(1); obj(Items.IRON_SWORD, slots = 1) } }, *unarmed)
        DropTableFactory.register(DropTableFactory.build { main { total(1); obj(Items.IRON_JAVELIN, slots = 1) } }, *armed)
        val account = Account()
        DropSources.reset()
        try {
            val entries = DropSources.all(account.player).filter { it.name == "Hobgoblin" && it.level == 28 }
            assertEquals(listOf("Hobgoblin (Armed)", "Hobgoblin (Unarmed)"), entries.map { it.title }.sorted())
            assertTrue(entries.single { it.place == "Armed" }.npcs.toList().containsAll(armed.toList()))
            assertTrue(entries.single { it.place == "Unarmed" }.npcs.toList().containsAll(unarmed.toList()))
        } finally {
            DropSources.reset()
        }
    }

    @Test
    fun `the Mage Arena II guardians are in the Drop Viewer but get no Collection Log page`() {
        // MA-NIET-GETEST 13 (besluit eigenaar 14-11 21:3x): local 15231-15233 = OSRS 7858 Justiciar Zachariah, 7859 Derwen, 7860 Porazdir.
        val guardians = intArrayOf(15231, 15232, 15233)
        DropTableFactory.register(DropTableFactory.build { guaranteed { obj(Items.BIG_BONES) }; main { total(2); obj(Items.RUNE_PLATEBODY, slots = 1); nothing(1) } }, *guardians)
        val account = Account()
        DropSources.reset()
        CollectionLogPages.reset()
        try {
            val names = guardians.map { DEFINITIONS.get(gg.rsmod.game.fs.def.NpcDef::class.java, it).name.lowercase() }
            assertEquals(CollectionLogPages.DropViewerOnly, names.toSet(), "the three ids are the three guardians")
            val viewer = DropSources.all(account.player).filter { it.name.lowercase() in names }
            assertEquals(names.toSet(), viewer.map { it.name.lowercase() }.toSet(), "all three guardians are in the Drop Viewer")
            // Shared pages (Breaches, Ruinous Powers) may list a guardian as one of their sources; a page OF the guardian may not exist.
            val logPages = CollectionLogPages.all(account.player).filter { it.name.lowercase() in names || it.key in viewer.map { v -> v.key } }
            assertEquals(emptyList(), logPages.map { it.name }, "no Collection Log page for a Mage Arena II guardian")
        } finally {
            CollectionLogPages.reset()
            DropSources.reset()
        }
    }

    private class Account {
        val attributes = AttributeMap()
        val world = mockk<World>(relaxed = true)
        val plugins = mockk<PluginRepository>(relaxed = true)
        val player = mockk<Player>(relaxed = true)

        init {
            every { world.definitions } returns DEFINITIONS
            every { world.plugins } returns plugins
            every { plugins.allNpcCombatDefs() } returns emptyMap()
            every { player.world } returns world
            every { player.attr } returns attributes
            every { player.username } returns "dropviewer_test"
            every { player.combatLevel } returns 3
        }
    }

    private val id = 999_108

    private fun register() {
        DropTableFactory.register(
            DropTableFactory.build {
                guaranteed { obj(Items.DRAGON_BONES) }
                main {
                    total(128)
                    obj(Items.RUNE_PLATEBODY, slots = 4)
                    obj(Items.DRAGON_PICKAXE, slots = 1)
                    obj(Items.COINS_995, quantityRange = 100..200, slots = 59)
                    table(Rare.rareTable, slots = 2)
                    nothing(62)
                }
            },
            id,
        )
        DropSources.reset()
    }

    private fun source() = DropSources.Source("npc:$id", "Test dragon", -1, intArrayOf(id), 100, DropSources.Group.MONSTERS, DropSources.Kind.NPC, id)

    @Test
    fun `the item picture is drawn for the largest quantity so stacks show their stack picture`() {
        assertEquals(21000, DropSources.pictureAmount("20500-21000"))
        assertEquals(21000, DropSources.pictureAmount("20.5-21K"))
        assertEquals(1, DropSources.pictureAmount("1"))
        assertEquals(200, DropSources.pictureAmount("100-200 (noted)"))
        assertEquals(1, DropSources.pictureAmount(""))
    }

    @Test
    fun `chances are the roll's own - lineChances at the player's rate and at 1x, a fold rolled at 1x inside`() {
        register()
        val account = Account()
        val view = DropSources.view(account.player, source(), rate = 5.0)
        val table = DropTableFactory.tables(account.player, id)!!.first { it.name == "main" }
        val your = DropTableFactory.lineChances(table, 5.0)
        val normal = DropTableFactory.lineChances(table, 1.0)
        fun line(item: Int) = view.lines.first { it.item == item && it.tag != DropSources.Tag.TABLE }
        assertEquals(your[1], line(Items.DRAGON_PICKAXE).your, 1e-12)
        assertEquals(normal[1], line(Items.DRAGON_PICKAXE).normal, 1e-12)
        assertEquals(1.0 / 128, line(Items.DRAGON_PICKAXE).normal, 1e-12)
        assertTrue(line(Items.DRAGON_PICKAXE).your > line(Items.DRAGON_PICKAXE).normal, "the rare line gets the bracket factor")
        // DropBoost is the one boost: the same function the roll's pick reads.
        assertEquals(DropBoost.chances(DoubleArray(table.entries.size) { normal[it] }, 5.0)[1], your[1], 1e-12)
        // The Always bar: the guaranteed item.
        assertEquals(listOf(Items.DRAGON_BONES), view.always.map { it.item })
        // The rare drop table: one line, its kids rolled at 1x inside (parent chance x the inner share).
        val rdt = view.lines.single { it.tag == DropSources.Tag.TABLE }
        assertEquals("Rare drop table", rdt.name)
        assertEquals(normal[3], rdt.normal, 1e-12)
        val inner = DropTableFactory.tables(account.player, id)!!.first { it.name == "main" }.entries[3].drop as gg.rsmod.plugins.content.drops.DropEntry.TableDrop
        val innerChances = DropTableFactory.lineChances(inner.table, 1.0)
        val nature = rdt.kids.first { it.item == Items.NATURE_RUNE }
        assertEquals(rdt.normal * innerChances[0], nature.normal, 1e-12)
        assertEquals(rdt.your * innerChances[0], nature.your, 1e-12)
    }

    @Test
    fun `a guaranteed line with a quantity range drops on every kill and shows in the Always bar`() {
        val rangeId = 999_109
        DropTableFactory.register(DropTableFactory.build { guaranteed { obj(Items.BIG_BONES, quantity = 1); obj(Items.COINS_995, quantityRange = 1..6) } }, rangeId)
        val account = Account()
        repeat(20) {
            val items = DropTableFactory.getDrop(account.player, rangeId)!!
            assertTrue(items.any { it.id == Items.COINS_995 && it.amount in 1..6 }, "the ranged guaranteed line drops: $items")
            assertTrue(items.any { it.id == Items.BIG_BONES })
        }
        val view = DropSources.view(account.player, DropSources.Source("npc:$rangeId", "Range", -1, intArrayOf(rangeId), 1, DropSources.Group.MONSTERS, DropSources.Kind.NPC, rangeId), 1.0)
        assertEquals(listOf("1", "1-6"), view.always.map { it.quantity })
    }

    @Test
    fun `N279 N315 N304 - groups with headings in the Wiki's order, Extra rolls under Pets, the rarest first on Your chance`() {
        register()
        val account = Account()
        val world = account.world
        for (rate in listOf(1.0, 3.0, 5.0)) {
            val view = DropSources.view(account.player, source(), rate)
            val groups = DropGroups.grouped(world, view.lines, emptySet())
            assertEquals(listOf("Weapons and armour", "Coins and other", "Drop tables"), groups.map { it.first.title }, "at ${rate}x")
            // Rune platebody 4/128 is commoner than the Dragon pickaxe 1/128: the pickaxe first.
            assertEquals(listOf(Items.DRAGON_PICKAXE, Items.RUNE_PLATEBODY), groups[0].second.map { it.item })
        }
        // The pet on top of a mixed list; then rarest first; the same chance keeps the same item together.
        val pet = DropSources.Line("pet", Items.BONES, "Pet", "1", 1.0 / 3000, 1.0 / 3000, DropSources.Tag.PET)
        val common = DropSources.Line("a", Items.BONES, "Bones", "1", 0.5, 0.5)
        val rare = DropSources.Line("b", Items.DRAGON_PICKAXE, "Dragon pickaxe", "1", 1.0 / 128, 1.0 / 128)
        val sameA = DropSources.Line("c", Items.RUNE_ARROW, "Rune arrow", "10", 0.01, 0.01)
        val other = DropSources.Line("d", Items.ADAMANT_ARROW, "Adamant arrow", "5", 0.01, 0.01)
        val sameB = DropSources.Line("e", Items.RUNE_ARROW, "Rune arrow", "20", 0.01, 0.01)
        assertEquals(listOf("pet", "b", "d", "c", "e", "a"), DropSources.sorted(world, listOf(common, sameA, rare, other, sameB, pet)).map { it.key })
        // N315 (owner 2026-10-24): the order follows YOUR chance, the column the player reads - a line the bracket made common
        // goes down, even when its normal chance is rare.
        val boosted = DropSources.Line("f", Items.RUNE_ARROW, "Rune arrow", "1", 0.9, 1.0 / 5000)
        assertEquals(listOf("a", "f"), DropSources.sorted(world, listOf(boosted, common)).map { it.key })
        // A chest pet the player owns (Your chance 0) sorts on its normal chance, not on top.
        val owned = DropSources.Line("g", Items.BONES, "Owned", "1", 0.0, 1.0 / 10)
        assertEquals(listOf("b", "g"), DropSources.sorted(world, listOf(owned, rare)).map { it.key })
        // N304: Extra rolls right under Pets.
        val emblem = DropSources.Line("emblem", Items.BONES, "Deadman emblem", "1", 1.0 / 157, 1.0 / 157)
        assertEquals(listOf(DropGroups.Group.PETS, DropGroups.Group.EXTRA, DropGroups.Group.UNIQUES),
            DropGroups.grouped(world, listOf(rare, emblem, pet), setOf(Items.DRAGON_PICKAXE)).map { it.first })
        // Charms keep their fixed order (gold, green, crimson, blue), whatever the chance.
        val charms = DropGroups.CHARMS.reversed().mapIndexed { i, c -> DropSources.Line("ch$i", c, "c$i", "1", 0.1 * (i + 1), 0.1 * (i + 1)) }
        assertEquals(DropGroups.CHARMS, DropGroups.sortGroup(DropGroups.Group.CHARMS, charms).map { it.item })
    }

    @Test
    fun `N279 - an item's group is its own category from the item definition, the doubtful ones from the fixed list`() {
        val world = Account().world
        fun g(id: Int) = DropGroups.category(world, id)
        assertEquals(DropGroups.Group.GEAR, g(Items.RUNE_PLATEBODY))
        assertEquals(DropGroups.Group.GEAR, g(Items.DRAGON_MED_HELM))
        assertEquals(DropGroups.Group.RUNES, g(Items.NATURE_RUNE))
        assertEquals(DropGroups.Group.RUNES, g(Items.RUNE_ARROW))
        assertEquals(DropGroups.Group.MATERIALS, g(Items.RUNITE_ORE))
        assertEquals(DropGroups.Group.MATERIALS, g(Items.MAGIC_LOGS))
        assertEquals(DropGroups.Group.MATERIALS, g(Items.UNCUT_DIAMOND))
        assertEquals(DropGroups.Group.MATERIALS, g(Items.DRAGON_BONES))
        assertEquals(DropGroups.Group.MATERIALS, g(Items.BLACK_DRAGONHIDE))
        assertEquals(DropGroups.Group.HERBS, g(Items.GRIMY_RANARR))
        assertEquals(DropGroups.Group.HERBS, g(Items.RANARR_SEED))
        assertEquals(DropGroups.Group.FOOD, g(Items.SHARK))
        assertEquals(DropGroups.Group.FOOD, g(Items.SUPER_RESTORE_4))
        assertEquals(DropGroups.Group.OTHER, g(Items.COINS_995))
        assertEquals(DropGroups.Group.OTHER, g(Items.LOOP_HALF_OF_A_KEY))
        assertEquals(DropGroups.Group.CHARMS, g(Items.GOLD_CHARM))
        // A note counts as its item.
        val noted = (0 until 30000).firstOrNull { id -> world.definitions.getNullable(ItemDef::class.java, id)?.let { it.noted && it.noteLinkId == Items.RUNITE_ORE } == true }
        if (noted != null) assertEquals(DropGroups.Group.MATERIALS, g(noted))
        // Every fixed-list name really is an item name, so no entry is dead.
        val names = (0 until world.definitions.getCount(ItemDef::class.java)).mapNotNull { world.definitions.getNullable(ItemDef::class.java, it)?.name?.lowercase() }.toSet()
        assertEquals(emptyList(), DropGroups.OVERRIDES.keys.filter { it !in names })
    }

    @Test
    fun `N279 - every drop table is open, its lines right under it, a heading over every group`() {
        register()
        val account = Account()
        val view = DropSources.view(account.player, source(), 1.0)
        val rows = DropViewer.rowsOf(account.player, source(), view)
        assertTrue(rows.first().header != null, "a heading first")
        val at = rows.indexOfFirst { it.line?.tag == DropSources.Tag.TABLE }
        val rdt = rows[at].line!!
        assertEquals("Rare drop table", rdt.name)
        assertEquals(rdt.kids.size, rows.drop(at + 1).takeWhile { it.level > 0 && it.line != null }.count { it.level == 1 }, "every kid under the table")
        assertTrue(rows.any { it.line?.item == Items.LOOP_HALF_OF_A_KEY && it.level == 1 }, "the loop half shows without a click")
        // The kids too: rarest first (on Your chance, N315).
        val kids = rows.drop(at + 1).takeWhile { it.level > 0 }.filter { it.level == 1 }.map { 1.0 / it.line!!.your }
        assertEquals(kids.sortedDescending(), kids, "rarest first")
        // v7: what always drops stands on top of the table.
        assertEquals("Always", rows.first().header)
        assertEquals(Items.DRAGON_BONES, rows[1].line?.item)
    }

    @Test
    fun `v7 - a row shows name, amount and your chance side by side, a long one smaller, the normal chance in the mouse-over, no tick`() {
        val account = Account()
        val world = account.world
        val lib = CacheLibrary(CACHE_PATH)
        every { world.filestore } returns lib
        // The owner's examples (bug 15:1x / dv6): the numbers that ran into Your chance.
        assertEquals("9K-11K", DropViewer.qtyText(world, "9000-11000"))
        assertEquals("15K-20K", DropViewer.qtyText(world, "15000-20000"))
        assertEquals("20.5-21K", DropViewer.qtyText(world, "20500-21000"))
        assertEquals("150-250", DropViewer.qtyText(world, "150-250"), "a quantity that fits stays whole")
        assertEquals("1", DropViewer.qtyText(world, "1"))
        // The approved picture (23-12): amounts written out where they fit, the name never in the amount, notes stay named.
        fun row(name: String, q: String, sub: String? = null) = DropSources.Line("t", Items.BONES, name, q, 1.0 / 76, 1.0 / 381, sub = sub)
        val chest = DropViewer.rowText(world, row("Bandos chestplate", "1"), 0)
        assertEquals(listOf("Bandos chestplate", "p12_full", "1"), listOf(chest.text, chest.font, chest.amount))
        assertEquals("20,000-20,500", DropViewer.rowText(world, row("Coins", "20000-20500"), 0).amount)
        for ((name, q) in listOf("Super restore (4) (noted)" to "3", "Thermonuclear smoke devil essence" to "20500-21000", "Grimy dwarf weed (noted)" to "9000-11000")) {
            for (level in 0..2) {
                val t = DropViewer.rowText(world, row(name, q), level)
                val room = DropViewer.nameRoom(level, N108Ui.textWidth(world, "p12_full", t.amount))
                t.text.split("<br>").forEach { assertTrue(N108Ui.textWidth(world, t.font, it) <= room, "$name $q level $level: '$it' in $room px") }
            }
        }
        // SPELER-20261230-9: an explanation that does not fit is in the mouse-over text, never cut off behind the name.
        val clue = DropSources.Line("t", Items.BONES, "Scroll box (hard)", "1", 1.0 / 76, 1.0 / 381, note = "OSRS clue rate; subject to scroll box capacity")
        val clueText = DropViewer.rowText(world, clue, 0)
        assertEquals(listOf("Scroll box (hard)", false), listOf(clueText.text, clueText.cut))
        assertEquals(listOf("OSRS clue rate; subject to scroll box capacity", "Normal chance: 1/381"), DropViewer.tipOf(clue, clueText))
        val short = DropSources.Line("t", Items.BONES, "Fire cape", "1", 1.0, 1.0, note = "Fight Caves")
        assertEquals("Fire cape (Fight Caves)", DropViewer.rowText(world, short, 0).text)
        assertEquals(listOf("Normal chance: 1/381"), DropViewer.tipOf(row("Bones", "1"), DropViewer.rowText(world, row("Bones", "1"), 0)))
        assertEquals(listOf(0x0dc10d, 0xffff00, 0xffff00, 0xffffff), listOf(1.0, 1.0 / 381, 1.0 / 100, 1.0 / 16).map { DropViewer.chanceColour(it) })
        assertEquals(listOf("b12_full", "p11_full"), listOf("Bork", "Thermonuclear smoke devil").map { DropViewer.cardName(world, it).second })
        // N317: the Drop Viewer has no "already got it" tick (only the Collection Log shows what the player has).
        val viewer = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/DropViewer.kt").readText()
        assertFalse("\"ok\"" in viewer || "logItems" in viewer, "no tick in the rows")
        lib.close()
    }

    @Test
    fun `N307 N312 N311 - the breach emblem says once per breach, Chest reward explains itself, a general knows its bodyguards, every photo is a boss`() {
        val account = Account()
        val lib = CacheLibrary(CACHE_PATH)
        every { account.world.filestore } returns lib
        DropSources.reset()
        try {
            val breach = DropSources.all(account.player).first { it.kind == DropSources.Kind.BREACH }
            val view = DropSources.view(account.player, breach, 5.0)
            val archaic = view.always.single()
            assertEquals("250+ dmg, 1x per breach", archaic.note)
            val chest = view.lines.single { it.key == "chest" }
            assertEquals("Chest reward", chest.name)
            assertEquals("1 item from the Deadman's Chest", chest.sub)
            assertTrue("1 item from the Deadman's Chest" in DropViewer.tipOf(chest, DropViewer.rowText(account.world, chest, 0)))
            // N311: each God Wars general's three bodyguards (the ones the server spawns with him), with their own entries.
            val all = DropSources.all(account.player)
            val used = all.mapNotNull { DropViewer.photoOf(it) }.toSet()
            // Maledictus only has an entry once the revenants' own plugin has registered the table (not in this test).
            val later = setOf("revenant maledictus")
            assertEquals(emptyList(), gg.rsmod.game.tools.importer.DropViewerInterfaceTool.PHOTOS.filter { it.value !in used && it.key !in later }.keys.toList(), "a photo without an entry")
            for (general in listOf("General Graardor", "Commander Zilyana", "Kree'arra", "K'ril Tsutsaroth")) {
                val boss = all.firstOrNull { it.name == general && it.group == DropSources.Group.BOSSES } ?: continue
                val minions = DropViewer.minionsOf(all, boss)
                assertEquals(3, minions.size, "$general: ${minions.map { it.name }}")
            }
        } finally {
            DropSources.reset()
            lib.close()
        }
    }

    @Test
    fun `v7 - the cards of a list, a click on any piece of a card is that card, a search finds names and who drops an item`() {
        val account = Account()
        val lib = CacheLibrary(CACHE_PATH)
        every { account.world.filestore } returns lib
        DropSources.reset()
        try {
            val player = account.player
            val bosses = DropViewer.buildCards(player, DropViewer.Category.BOSSES, "")
            assertEquals(bosses.map { it.source.name.lowercase() }.sorted(), bosses.map { it.source.name.lowercase() })
            val graardor = bosses.first { it.source.name == "General Graardor" }
            assertEquals("0/${graardor.total}", graardor.count)
            assertTrue(graardor.total > 0 && graardor.level.startsWith("Level: "))
            assertEquals("Deadman's Chest", DropViewer.buildCards(player, DropViewer.Category.DEADMAN, "").first().source.name)
            val found = DropViewer.buildCards(player, DropViewer.Category.CLUES, "graardor")
            assertTrue(found.isNotEmpty() && found.all { "graardor" in it.source.name.lowercase() })
            val item = DropSources.itemChances(DropSources.view(player, graardor.source, 1.0)).keys.first { DropSources.itemName(account.world, it).length >= 6 }
            val word = DropSources.itemName(account.world, item)
            // SPELER-20261229-6: what players call it, with or without the apostrophe, whatever list is open.
            for ((said, name) in listOf("toa" to "Tombs of Amascut", "cox" to "Chambers of Xeric", "kbd" to "King Black Dragon", "zily" to "Commander Zilyana",
                "kril" to "K'ril Tsutsaroth", "jad" to "TzTok-Jad", "barrows" to "Barrows chest")) {
                assertEquals(name.lowercase(), DropViewer.buildCards(player, DropViewer.Category.CLUES, said).first().source.name.lowercase(), said)
            }
            val droppers = DropViewer.buildCards(player, DropViewer.Category.BOSSES, word)
            assertTrue(droppers.any { it.item == item && it.count.isNotBlank() }, "$word: ${droppers.map { it.source.name }}")
            assertEquals(3 * 93, DropViewer.contentHeight(7))
        } finally {
            DropSources.reset()
            lib.close()
        }
    }

    @Test
    fun `v7 - the window's components are in order and every script it names exists`() {
        val tool = gg.rsmod.game.tools.importer.DropViewerInterfaceTool
        val layout = tool.layout(gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4)) { 1 }
        val scripts = tool.scripts(layout, gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4))
        assertEquals((5471..5481).toSet(), scripts.keys)
        for (name in listOf("CLOSE", "BURGER", "LOG", "MAP", "WIKI", "TAB0", "TAB1", "BACK", "SEARCH_HIT", "SEARCH_CLEAR", "OVERLAY", "CARDS", "MENU0", "MENU3")) assertTrue(tool.id(name) > 0, name)
        assertEquals(45, tool.ART.size)
    }

    @Test
    fun `the Deadman's Chest shows its own loc model - the closed chest's first model from the loc config`() {
        val account = Account()
        val lib = CacheLibrary(CACHE_PATH)
        try {
            every { account.world.filestore } returns lib
            // tools/cache667/locs.py 62946: one shape (10) with model 4969; the open chest 62947 has 4970.
            assertEquals(4969, N108Ui.locModel(account.world, 62946))
            assertEquals(4970, N108Ui.locModel(account.world, 62947))
        } finally {
            lib.close()
        }
        val viewer = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/DropViewer.kt").readText()
        assertTrue("N108Ui.locModel(player.world, DeadmanChestIds.openLoc)" in viewer && "N108Ui.plainModel(" in viewer)
    }

    @Test
    fun `the server reads the same sprite list the cache import wrote - same names, same sizes, so every id matches`() {
        // N274: data/cfg/n108_sprites.json (what N108Ui reads) fell behind data/art/n108/manifest.json (what the import wrote): new
        // sprites came out blank in the game.
        val art = java.io.File("../../data/art/n108/manifest.json").readText()
        val server = java.io.File("../../data/cfg/n108_sprites.json").readText()
        val entry = Regex("\"([a-z0-9_]+)\":\\s*\\[\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\]")
        fun parse(t: String) = entry.findAll(t).associate { it.groupValues[1] to (it.groupValues[2] + "x" + it.groupValues[3]) }
        assertEquals(parse(art), parse(server))
        assertTrue(parse(server).containsKey("zi_big_chest"))
    }

    @Test
    fun `N282 - no picture in the log, the viewer or the tab gets a count from the client - only the real counter shows`() {
        // The 667 client draws "1" on a stackable item given amount 1 (Morrigan's javelin looked obtained); -1 = no count.
        assertEquals(-1, N108Ui.NO_COUNT)
        val dir = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab")
        val call = Regex("""N108Ui\.item\(([^\n]*)\)""")
        val calls = dir.listFiles()!!.filter { it.name.endsWith(".kt") }.flatMap { f -> call.findAll(f.readText()).map { f.name + ": " + it.value }.toList() }
        assertTrue(calls.isNotEmpty())
        assertEquals(emptyList(), calls.filter { it.trimEnd(')').endsWith(", 1") }, "a picture with amount 1")
    }

    @Test
    fun `chance notation and rarity colours follow the design`() {
        assertEquals("Always", N108Ui.chance(1.0))
        assertEquals("1/1,000", N108Ui.chance(1.0 / 1000))
        assertEquals("1/5,000", N108Ui.chance(1.0 / 5000))
        assertEquals("1/12.8", N108Ui.chance(1.0 / 12.8))
        assertEquals("1/25.6", N108Ui.chance(1.0 / 25.6))
        assertEquals("1/600", N108Ui.chance(1.0 / 600))
        assertEquals("1/12.3K", N108Ui.chance(1.0 / 12_300))
        assertEquals("1/146K", N108Ui.chance(1.0 / 145_728))
        assertEquals("afeeee", N108Ui.rarityColour(1.0))
        assertEquals("56e156", N108Ui.rarityColour(1.0 / 25))
        assertEquals("ffed4c", N108Ui.rarityColour(1.0 / 33.4))
        assertEquals("ff863c", N108Ui.rarityColour(1.0 / 200))
        assertEquals("ff6262", N108Ui.rarityColour(1.0 / 1000))
    }

    @Test
    fun `the collection log records only log items, with the kill count, and says so once`() {
        val account = Account()
        CollectionLogPages.install(listOf(CollectionLogPages.Page("kbd", CollectionLogPages.Category.BOSSES, "King Black Dragon", emptyList(), listOf(Items.KBD_HEADS, Items.DRACONIC_VISAGE))))
        try {
            val fresh = CollectionLog.record(account.player, null, listOf(Items.KBD_HEADS to 1, Items.DRAGON_BONES to 1))
            assertEquals(listOf(Items.KBD_HEADS), fresh)
            assertTrue(CollectionLog.has(account.player, Items.KBD_HEADS))
            assertFalse(CollectionLog.has(account.player, Items.DRAGON_BONES))
            assertEquals(emptyList(), CollectionLog.record(account.player, null, listOf(Items.KBD_HEADS to 1)), "the second one is not new")
            assertEquals(2, CollectionLog.entries(account.player).getValue(Items.KBD_HEADS).count)
            assertEquals(Items.KBD_HEADS, CollectionLog.recent(account.player).first().item)
            // Saved as plain text: a new session reads the same log.
            val saved = account.attributes[CollectionLog.ATTR]!!
            assertEquals(2, CollectionLog.parse(saved).getValue(Items.KBD_HEADS).count)
        } finally {
            CollectionLogPages.reset()
        }
    }

    @Test
    fun `N268 N316 N306 N293 - chest and breach pages weapons and armour first and the pets at the bottom, no boss pet in the chest, breach only its bosses' pets, no Zaryte bow, Pest Control on Minigames`() {
        val account = Account()
        gg.rsmod.plugins.content.skills.summoning.Pets.load(java.io.File("../../data/cfg/pets/pets.tsv"), java.io.File("../../data/cfg/pets/pet_tiers.tsv"))
        CollectionLogPages.reset()
        DropSources.reset()
        try {
            val petsApi = gg.rsmod.plugins.content.skills.summoning.Pets
            val chestPets = gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestLoot.pets().map { it.second }.distinct()
            assertTrue(chestPets.isNotEmpty(), "the chest gives pets")
            val pages = CollectionLogPages.all(account.player)
            val bossPets = petsApi.infos.values.filter { it.dropOnly }.mapNotNull { petsApi.baseItem(it.pet) }.toSet()
            val breachPets = DropSources.all(account.player).filter { it.kind == DropSources.Kind.BREACH }
                .flatMap { it.npcs.toList() }.mapNotNull { petsApi.dropFor(it)?.pet }.mapNotNull { petsApi.baseItem(it) }.toSet()
            assertTrue(breachPets.isNotEmpty() && breachPets.all { it in bossPets }, "breach bosses give their own pets")
            for (key in listOf("chest", "breach")) {
                val page = pages.single { it.key == key }
                val pets = page.items.filter { petsApi.isPetItem(it) }
                assertEquals(pets, page.items.takeLast(pets.size), "$key: the pets at the bottom")
                if (key == "chest") {
                    assertEquals(chestPets.toSet(), pets.toSet(), "chest: exactly the chest's pets")
                    assertTrue(pets.none { it in bossPets }, "chest: no pet whose boss exists here")
                } else {
                    assertEquals(breachPets, pets.toSet(), "breach: only the breach bosses' own pets, no chest pet")
                }
                val gear = page.items.map { DropGroups.category(account.world, it) == DropGroups.Group.GEAR }
                assertTrue(gear.first(), "$key: weapons and armour first")
                assertEquals(gear.take(gear.indexOfFirst { !it }).size, gear.count { it }, "$key: every weapon and armour piece before the rest")
            }
            assertTrue("Zaryte bow" !in CollectionLogPages.OSRS.getValue("nex"), "N293: no Zaryte bow")
            val pc = pages.single { it.key == CollectionLogPages.PEST_CONTROL }
            assertEquals(CollectionLogPages.Category.MINIGAMES, pc.category)
            assertEquals(CollectionLogPages.PEST_CONTROL_ITEMS, pc.items)
            assertTrue(Items.ELITE_VOID_KNIGHT_TOP in pc.items && Items.VOID_SEAL_8 in pc.items)
            assertTrue("Zaryte crossbow" in CollectionLogPages.OSRS.getValue("nex"))
            // A reward the Void Knight hands over is logged, once.
            assertEquals(listOf(Items.VOID_KNIGHT_TOP), CollectionLog.record(account.player, CollectionLogPages.PEST_CONTROL, listOf(Items.VOID_KNIGHT_TOP to 1)))
            assertTrue(CollectionLog.has(account.player, Items.VOID_KNIGHT_TOP))
        } finally {
            CollectionLogPages.reset()
            DropSources.reset()
        }
    }

    @Test
    fun `N313 N306 - a boss pet shows the OSRS chance as Normal and the bracket-boosted chance as Your chance, a breach boss its own pet, no chest pet in a breach`() {
        val account = Account()
        val pets = gg.rsmod.plugins.content.skills.summoning.Pets
        pets.load(java.io.File("../../data/cfg/pets/pets.tsv"), java.io.File("../../data/cfg/pets/pet_tiers.tsv"))
        DropSources.reset()
        try {
            // Pet Zilyana (6247): 1/5,000 in OSRS, 1/1,000 at the 96+ bracket (5x) - the roll and the viewer read the same function.
            assertEquals(1.0 / 5000, pets.dropChance(6247), 1e-12)
            assertEquals(1.0 / 1000, pets.dropChance(6247, 5.0), 1e-12)
            assertEquals(1.0, pets.dropChance(6247, 1e9), "never above 1")
            assertEquals(0.0, pets.dropChance(1, 5.0), "an npc without a pet")
            val zilyana = DropSources.Source("npc:6247", "Commander Zilyana", 6247, intArrayOf(6247), 596, DropSources.Group.BOSSES, DropSources.Kind.NPC, 6247)
            val pet = DropSources.view(account.player, zilyana, 5.0).lines.single { it.tag == DropSources.Tag.PET }
            assertEquals(pets.baseItem("Pet Zilyana"), pet.item)
            assertEquals(1.0 / 1000, pet.your, 1e-12)
            assertEquals(1.0 / 5000, pet.normal, 1e-12)
            // Every breach monster: its own pet only (with the boost), and the chest roll inside shows no pet.
            val breaches = DropSources.all(account.player).filter { it.kind == DropSources.Kind.BREACH }
            assertTrue(breaches.isNotEmpty())
            for (b in breaches) {
                val view = DropSources.view(account.player, b, 5.0)
                val own = pets.dropFor(b.modelNpc)
                val petLines = view.lines.filter { it.tag == DropSources.Tag.PET }
                assertEquals(listOfNotNull(own?.let { pets.baseItem(it.pet) }), petLines.map { it.item }, "${b.name}: only its own pet")
                petLines.forEach { assertEquals(pets.dropChance(b.modelNpc, 5.0), it.your, 1e-12, b.name) }
                val chest = view.lines.single { it.key == "chest" }
                assertTrue(chest.kids.none { pets.isPetItem(it.item) }, "${b.name}: no chest pet in the breach")
            }
        } finally {
            DropSources.reset()
        }
    }

    @Test
    fun `an old save without the new attributes loads as empty - no kills of its own, empty log, no favourites, no tasks`() {
        val account = Account()
        assertEquals(0, KillCounts.get(account.player, "chest"))
        assertTrue(CollectionLog.entries(account.player).isEmpty())
        assertTrue(CollectionLog.recent(account.player).isEmpty())
        assertTrue(DropViewer.favourites(account.player).isEmpty())
        assertTrue(DropViewer.recent(account.player).isEmpty())
        assertTrue(DeadmanTasks.done(account.player).isEmpty())
        assertEquals(0, DeadmanTasks.earned(account.player))
        // The Barrows chest's own log (real records from before) counts as obtained.
        account.attributes[gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows.COLLECTION_LOG] = "${Items.AHRIMS_HOOD}"
        assertTrue(CollectionLog.has(account.player, Items.AHRIMS_HOOD))
    }

    @Test
    fun `favourites and recently viewed are kept on the account`() {
        val account = Account()
        assertEquals("drop_viewer_favourites", DropViewer.FAVOURITES.persistenceKey)
        assertEquals("drop_viewer_recent", DropViewer.RECENT.persistenceKey)
        account.attributes[DropViewer.FAVOURITES] = "npc:50;breach:14439"
        assertEquals(listOf("npc:50", "breach:14439"), DropViewer.favourites(account.player))
        account.attributes[DropViewer.RECENT] = "npc:50;npc:6260;npc:2883"
        assertEquals(3, DropViewer.recent(account.player).size)
    }

    @Test
    fun `a Deadman Task pays once, only the valid PvP judge counts a kill, the points stop at the maximum`() {
        val account = Account()
        val dp = StoreCatalogue.Currency.DEADMAN.attr
        DeadmanTasks.onPvpKill(account.player, victimSkulled = true, multi = false)
        assertTrue("e_pk1" in DeadmanTasks.done(account.player))
        val afterFirst = account.attributes[dp] ?: 0
        assertEquals(DeadmanTasks.DP.getValue(DeadmanTasks.Tier.EASY), afterFirst)
        // Another kill: First blood is done and pays nothing again; Player hunter counts on.
        DeadmanTasks.onPvpKill(account.player, victimSkulled = false, multi = false)
        assertEquals(afterFirst, account.attributes[dp] ?: 0)
        assertEquals(2, DeadmanTasks.progress(account.player, DeadmanTasks.TASKS.first { it.id == "m_pk5" }))
        // Saturating: at the maximum it stays there.
        account.attributes[dp] = Int.MAX_VALUE - 1
        repeat(3) { DeadmanTasks.onPvpKill(account.player, victimSkulled = false, multi = false) }
        assertEquals(Int.MAX_VALUE, account.attributes[dp])
        // Every task id is unique and every tier has tasks.
        assertEquals(DeadmanTasks.TASKS.size, DeadmanTasks.TASKS.map { it.id }.toSet().size)
        DeadmanTasks.Tier.values().forEach { assertTrue(DeadmanTasks.tierTasks(it).isNotEmpty()) }
        assertNotEquals(0, DeadmanTasks.TASKS.size)
    }

    @Test
    fun `a reached level task is never listed as closest to done (DMM-TASKS-OVERLAP)`() {
        val account = Account()
        every { account.player.combatLevel } returns 45
        val closest = DeadmanTasks.closest(account.player, n = DeadmanTasks.TASKS.size)
        assertFalse(closest.any { it.id == "e_cb40" }, "combat 40 is reached: not an open task")
        assertTrue(closest.all { DeadmanTasks.progress(account.player, it) < it.target })
        DeadmanTasks.check(account.player)
        assertTrue("e_cb40" in DeadmanTasks.done(account.player))
    }

    @Test
    fun `a skulled minute counts only while the skull counts down in a dangerous area - never standing still or in a guarded city`() {
        val account = Account()
        val timers = TimerMap()
        every { account.player.timers } returns timers
        every { account.player.tile } returns Tile(3100, 3600, 0)
        assertFalse(DeadmanTasks.skulledMinuteCounts(account.player), "no skull")
        timers[SKULL_ICON_DURATION_TIMER] = PvpSkull.SKULL_DURATION_CYCLES
        assertTrue(DeadmanTasks.skulledMinuteCounts(account.player), "skulled and moving in the Wilderness")
        // PvpSkull pauses the countdown after a minute on one tile: an AFK skull earns nothing.
        timers.pause(SKULL_ICON_DURATION_TIMER)
        assertFalse(DeadmanTasks.skulledMinuteCounts(account.player), "AFK")
        timers.resume(SKULL_ICON_DURATION_TIMER)
        every { account.player.tile } returns Tile(3212, 3428, 0)
        assertFalse(DeadmanTasks.skulledMinuteCounts(account.player), "inside Varrock")
    }

    /** GIDSEN-DROPS-LOG-2812: a monster this game never spawns is no entry; the list holds only monsters that exist in the cache. */
    @Test
    fun `a monster that never stands in the world is not in the Drop Viewer`() {
        val defs = DEFINITIONS.getAllKeys(gg.rsmod.game.fs.def.NpcDef::class.java).mapNotNull { DEFINITIONS.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, it) }
        val known = defs.mapTo(HashSet()) { "${it.name}|${it.combatLevel}" }
        assertEquals(emptyList(), DropSources.NEVER_SPAWNED.filter { it !in known }, "names or levels that no npc has")
        val hidden = defs.first { it.name == "A Doubt" && it.combatLevel == 78 }.id
        DropTableFactory.register(DropTableFactory.build { main { total(2); obj(Items.RUNE_PLATEBODY, slots = 1); nothing(1) } }, hidden)
        DropSources.reset()
        try {
            assertTrue(DropSources.all(Account().player).none { hidden in it.npcs })
        } finally {
            DropSources.reset()
        }
    }

    /** GIDSEN-DROPS-LOG-2812: a superior rolls the table of its normal kind three times (SlayerSuperiors.drop); the viewer shows that too. */
    @Test
    fun `a superior Slayer monster shows the three rolls of its normal kind`() {
        val superiors = gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors
        superiors.registerDrops()
        DropTableFactory.register(DropTableFactory.build {
            guaranteed { obj(Items.BIG_BONES) }
            main { total(4); obj(Items.RUNE_PLATEBODY, slots = 1); nothing(3) }
        }, 1615)
        val account = Account()
        DropSources.reset()
        try {
            val source = DropSources.all(account.player).single { 15401 in it.npcs }
            val view = DropSources.view(account.player, source, 1.0)
            assertTrue(view.always.any { it.item == Items.BIG_BONES })
            val fold = view.lines.single { it.tag == DropSources.Tag.TABLE }
            assertEquals("3 rolls", fold.sub)
            assertEquals(1 - 0.75 * 0.75 * 0.75, fold.kids.single { it.item == Items.RUNE_PLATEBODY }.normal, 1e-9)
            assertTrue(view.lines.any { it.item == superiors.UNIQUES.first() }, "the uniques stay")
        } finally {
            DropSources.reset()
        }
    }

    /** GIDSEN-DROPS-LOG-2812: the Kalphite Queen's first form never dies, so her longer row in drop-tables.json is not her loot. */
    @Test
    fun `a boss shows the hand-written table of the form that dies`() {
        val bulk = gg.rsmod.plugins.content.npcs.bulk.BulkNpcDropTables.registered
        DropTableFactory.register(DropTableFactory.build { main { total(3); obj(Items.RUNE_PLATEBODY, slots = 1); obj(Items.BIG_BONES, slots = 1); nothing(1) } }, 1158)
        DropTableFactory.register(DropTableFactory.build { main { total(2); obj(Items.JAR_OF_SAND, slots = 1); nothing(1) } }, 1160)
        val had = 1158 in bulk
        bulk += 1158
        DropSources.reset()
        try {
            assertEquals(1160, DropSources.all(Account().player).single { 1160 in it.npcs }.tableNpc)
        } finally {
            if (!had) bulk -= 1158
            DropSources.reset()
        }
    }

    @Test
    fun `drops beside the table are in the Drop Viewer - defenders of the cyclopes and the keys of a Slayer task`() {
        DropTableFactory.register(DropTableFactory.build { guaranteed { obj(Items.BIG_BONES) } }, 4292)
        val account = Account()
        DropSources.reset()
        try {
            val cyclops = DropSources.all(account.player).single { 4292 in it.npcs }
            val lines = DropSourcesExtra.lines(account.player.world, cyclops)
            assertEquals(1.0 / 50, lines.single { it.item == Items.RUNE_DEFENDER }.normal, 1e-9)
            assertEquals(1.0 / 100, lines.single { it.item == Items.DRAGON_DEFENDER }.normal, 1e-9)
            val demon = DropSources.Source("npc:x", "Hill Giant", 117, intArrayOf(117), 28, DropSources.Group.MONSTERS, DropSources.Kind.NPC, 117)
            val larran = DropSourcesExtra.lines(account.player.world, demon).single { it.item == gg.rsmod.plugins.content.skills.slayer.LarransChests.KEY }
            assertEquals(DropSourcesExtra.KRYSTILIA, larran.sub)
            assertEquals(gg.rsmod.plugins.content.skills.slayer.LarransChests.keyChance(28, false), larran.normal, 1e-9)
        } finally {
            DropSources.reset()
        }
    }

    /** The live server only has the folders a release carries (Build-Release.ps1: cfg, xteas, rsa); the window crashed on 23-12 because its photo list was elsewhere. */
    @Test
    fun `the boss photo list is in the folder that goes to the live server`() {
        assertTrue(gg.rsmod.game.tools.importer.DropViewerInterfaceTool.PHOTO_LIST.startsWith("cfg/"))
        assertTrue(gg.rsmod.game.tools.importer.DropViewerInterfaceTool.PHOTOS.isNotEmpty())
    }

    companion object {
        private val CACHE_PATH = System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString()
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(CACHE_PATH))
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
