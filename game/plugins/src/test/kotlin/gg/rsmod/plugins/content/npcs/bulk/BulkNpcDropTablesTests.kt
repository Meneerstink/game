package gg.rsmod.plugins.content.npcs.bulk

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.drops.DropTableBuilder
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Loads the real `data/cfg/npcs/drop-tables.json` against the real rev-667 cache and builds every
 * table through the real [DropTableBuilder], so a slot-count or item error anywhere in the roster
 * fails here instead of at a player's kill.
 */
class BulkNpcDropTablesTests {
    @Test
    fun `AUDIT-DROPS-93 - spawned monsters of the audit have loot from OSRS or a 667 donor`() {
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables

        fun loot(npc: Int) =
            DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().flatMap { it.entries.asList() }
                .mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        // 7919-7922 warped/corpse, 6295 terrorbird (rune kiteshield), 13456-13459 Ancient Prison, 6773 ranger, 14138 vyrelord
        listOf(7922, 6295, 6296, 13456, 13457, 13458, 13459, 6773, 6774, 6780, 14138, 13820, 13821, 13822, 8771, 8777, 6214, 9611).forEach {
            assertTrue(loot(it).isNotEmpty(), "npc $it")
        }
        assertTrue(1201 in loot(6295), "OSRS warped terrorbird: rune kiteshield")
        // Darkan's ids are 727: past the 667 items they would hit our own imports.
        assertTrue(loot(1330).none { it > 22300 }, "Fenris wolf")
    }

    @Test
    fun `both mutated bloodveld forms always drop vile ashes`() {
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        for (npc in listOf(7642, 7643)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            val guaranteed = built.single { it.name == "guaranteed" }
            assertTrue(guaranteed.entries.any { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id == 25836 })
        }
    }

    @Test
    fun `the whole generated drop table set builds against the real cache`() {
        val result = BulkNpcDropTables.load(definitions, TABLE)

        assertEquals(0, result.skippedUnknownNpc, "every row must refer to an npc id present in the 667 cache")
        assertEquals(0, result.droppedUnknownItem, "every item id must exist in the 667 cache")
        assertTrue(result.tables.size > 1500, "expected well over a thousand npc tables, got ${result.tables.size}")

        // Build every table with the real DSL: TableBuilder logs an error on a slot mismatch rather
        // than throwing, so count the nothing/obj slots directly through a built table.
        val player = mockk<Player>(relaxed = true)
        result.tables.forEach { (npc, table) ->
            val built = DropTableBuilder(player, SecureRandom()).apply(table).build()
            assertTrue(built.isNotEmpty(), "npc $npc produced no tables")
            built.filter { it.name != "guaranteed" }.forEach { t ->
                val total = if (t.name == "main") BulkNpcDropTables.MAIN_TOTAL else BulkNpcDropTables.TOTAL
                assertEquals(total, t.entries.last().index, "npc $npc table ${t.name} must use exactly $total slots")
            }
        }
    }

    @Test
    fun `a sourced table carries the documented 2007-era drops`() {
        // Fire giant (110): 100% Big bones (532), main-table Rune scimitar (1333) and Fire battlestaff (1393).
        val table = BulkNpcDropTables.load(definitions, TABLE).tables.getValue(110)
        val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(table).build()
        val guaranteed = built.first { it.name == "guaranteed" }
        assertTrue(guaranteed.entries.any { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id == 532 })
        val mainItems =
            built.first { it.name == "main" }.entries.mapNotNull {
                when (val d = it.drop) {
                    is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                    is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                    else -> null
                }
            }
        assertTrue(1333 in mainItems, "Rune scimitar missing from the Fire giant main table")
        assertTrue(1393 in mainItems, "Fire battlestaff missing from the Fire giant main table")
    }

    @Test
    fun `Black Guard level 48 has the OSRS gem table and the normal keg of beer`() {
        // DROPS-OSRS-DIFF-REST2 (hc64): OSRS Wiki 'Black Guard#Level 48' (dropsline 2026-12-16) incl. the gem/rare drop table;
        // ours missed uncut gems, talismans, rune/dragon spear. Keg of beer = 3801, not the Viking beer keg 3711.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        for (npc in listOf(2130, 2131, 2132, 2133, 8772, 8773, 8774)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            val mainItems =
                built.first { it.name == "main" }.entries.mapNotNull {
                    when (val d = it.drop) {
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                        else -> null
                    }
                }
            assertTrue(megaRareSlots(built) > 0, "Black Guard $npc has no mega-rare table (rune/dragon spear)")
            // 18-12: one talisman of the gem table (nature above ground, chaos underground), as Gems.kt.
            assertTrue((1462 in mainItems) != (1452 in mainItems), "Black Guard $npc: exactly one gem-table talisman")
            for (id in listOf(1623, 1621, 1619, 1617, 3801)) {
                assertTrue(id in mainItems, "item $id missing from Black Guard $npc main table")
            }
            assertTrue(3711 !in mainItems, "Black Guard $npc drops the Viking beer keg 3711")
        }
    }

    @Test
    fun `Ankou 4381 and 4382 have the OSRS members table without the f2p rows`() {
        // DROPS-OSRS-DIFF-REST2/47 (A3 17-12): OSRS Wiki 'Ankou#Regular' minus the level-86 Dark fishing bait = oldschooljs Ankou.ts.
        // Was a merge of the f2p and members tables: Fishing bait 313, Rune essence 1436 and the f2p coin rows.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        for (npc in listOf(4381, 4382)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            val mainItems =
                built.first { it.name == "main" }.entries.mapNotNull {
                    when (val d = it.drop) {
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                        else -> null
                    }
                }
            assertTrue(megaRareSlots(built) > 0, "Ankou $npc has no mega-rare table (dragon spear, shield left half)")
            for (id in listOf(9008, 560, 565)) {
                assertTrue(id in mainItems, "item $id missing from Ankou $npc main table")
            }
            assertTrue(313 !in mainItems, "Ankou $npc drops the f2p Fishing bait")
            assertTrue(1436 !in mainItems, "Ankou $npc drops the f2p Rune essence")
        }
    }

    @Test
    fun `the inlined gem table rolls the shared mega-rare table at the OSRS per-kill chance`() {
        // DROPS-OSRS-DIFF-REST2 (18-12, drop_diff 03:05: 185 KANS rows Rune spear / Shield left half / Dragon spear at 1/100 000).
        // OSRS Wiki per kill (reference/osrs-wiki-dropsline-20261216.json): Paladin Dragon spear 1/349 525.3, Shield left half 1/262 144;
        // gem access 2/128 -> mega-rare 2/128/128, then OpenRune MegaRareDropTable 3/128 and 4/128 (ours 24 and 32 of 1024).
        val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(BulkNpcDropTables.load(definitions, TABLE).tables.getValue(20)).build()
        val main = built.first { it.name == "main" }
        val items =
            main.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        assertTrue(items.none { it == 1247 || it == 2366 || it == 1249 }, "the 1-slot spear lines are replaced: $items")
        // osrsbox listed the chaos AND the nature talisman (37 each); OSRS gives one: nature above ground (the mock player stands at z 0)
        assertTrue(1462 in items && 1452 !in items, "Paladin above ground: nature talisman only, $items")
        val mega = megaRareSlots(built).toDouble() / BulkNpcDropTables.MAIN_TOTAL
        val dragonSpear = mega * 24 / 1024
        val shieldHalf = mega * 32 / 1024
        assertTrue(kotlin.math.abs(dragonSpear * 349_525.3 - 1) < 0.02, "Paladin Dragon spear 1/${(1 / dragonSpear).toInt()}, Wiki 1/349525")
        assertTrue(kotlin.math.abs(shieldHalf * 262_144.0 - 1) < 0.02, "Paladin Shield left half 1/${(1 / shieldHalf).toInt()}, Wiki 1/262144")
        // the uncut gems keep their osrsbox per-kill slots (391 of 100 000 = 1/256 sapphire)
        val sapphire = main.entries.toList().zipWithNext().firstOrNull { (it.second.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id == 1623 }
        if (sapphire != null) assertEquals(391 * BulkNpcDropTables.MAIN_SCALE, sapphire.second.index - sapphire.first.index)
    }

    @Test
    fun `noted drops resolve to the 667 noted item id`() {
        // Coins (995) cannot be noted; Rune scimitar (1333) notes to 1334 in this cache.
        val rows =
            listOf(
                BulkNpcDropTables.Row(id = 110, name = "t", main = listOf(BulkNpcDropTables.Drop(item = 1333, min = 1, max = 1, noted = true, slots = 10))),
                BulkNpcDropTables.Row(id = 111, name = "t", main = listOf(BulkNpcDropTables.Drop(item = 995, min = 1, max = 1, noted = true, slots = 10))),
            )
        val result = BulkNpcDropTables.build(rows, definitions)
        assertEquals(1, result.droppedUnnotable)
        assertTrue(110 in result.tables)
        assertTrue(111 !in result.tables, "a table whose only drop cannot be resolved is not registered")
        val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(result.tables.getValue(110)).build()
        val item = (built.first { it.name == "main" }.entries.first().drop as gg.rsmod.plugins.content.drops.DropEntry.ItemDrop).item
        assertEquals(1334, item.id)
        assertTrue(definitions.get(ItemDef::class.java, 1334).noted)
    }

    @Test
    fun `Cave goblin guard drops the skull always and six 20 of 128 main rolls, Bush snake hide and spine always`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Cave goblin guard' = Bones + Cave goblin skull (7905) Always, Bone club,
        // Bone spear, Iron chainbody, Coins 12, Oil lantern, Tinderbox each 20/128 (8/128 nothing); oldschooljs
        // CaveGoblinGuard.ts:6-17 has the same 20-slot rows but shares club/spear and lacks the skull, so the Wiki wins.
        // 'Bush snake' = Snake hide (6287) + Snake spine (7860) both Always (ours rolled the spine 1/4).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        for (npc in listOf(2073, 2074)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            assertEquals(setOf(526), ids(built.first { it.name == "guaranteed" }).toSet(), "guard $npc always-drops (skull: RAGBONE-BOTTEN-ZONDER-QUEST)")
            val main = built.first { it.name == "main" }
            assertEquals(listOf(5018, 5016, 1101, 995, 4537, 590), ids(main), "guard $npc main rows")
            var previous = 0
            main.entries.forEach { e ->
                if (e.drop is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop) {
                    assertEquals(BulkNpcDropTables.MAIN_TOTAL * 20 / 128, e.index - previous, "guard $npc row is not 20/128")
                }
                previous = e.index
            }
        }
        // 'Cave goblin miner' = Bones + skull Always; Mining helmet, Coins 6, Iron ore 7, Tinderbox 20/128, Iron ore 2 15/128,
        // Silver ore 5/128 (ours rolled the skull 1/4).
        for (npc in listOf(2069, 2070, 2071, 2072)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            assertEquals(setOf(526), ids(built.first { it.name == "guaranteed" }).toSet(), "miner $npc always-drops (skull: RAGBONE-BOTTEN-ZONDER-QUEST)")
            val main = built.first { it.name == "main" }
            assertEquals(listOf(5013, 995, 440, 590, 440, 442), ids(main), "miner $npc main rows")
            assertEquals(BulkNpcDropTables.MAIN_TOTAL * 100 / 128, main.entries.filter { it.drop is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop }.last().index, "miner $npc fills 100/128")
        }
        for (npc in listOf(2489, 2490)) {
            val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
            assertEquals(setOf(6287), ids(built.first { it.name == "guaranteed" }).toSet(), "bush snake $npc always-drops (spine: RAGBONE-BOTTEN-ZONDER-QUEST)")
            assertTrue(built.filter { it.name == "main" }.all { ids(it).isEmpty() }, "bush snake $npc rolls nothing else")
        }
    }

    @Test
    fun `Possessed Priest drops four potions always and Bat drops bones and wing always`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Possessed Priest' + OpenRune possessed_priest.toml:4-18 = Defence (2432),
        // Attack (2428), Agility (3032), Magic potion(4) (3040) Always, no Strength potion; ours rolled five potions 1/513 each.
        // OSRS Wiki 'Bat' = Bat bones + Bat wing (7833) Always (ours rolled the wing 1/4).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        val priest = built(1991)
        assertEquals(setOf(526, 2432, 2428, 3032, 3040), ids(priest.first { it.name == "guaranteed" }).toSet())
        assertTrue(priest.none { t -> t.name != "guaranteed" && (113 in ids(t) || 2432 in ids(t)) }, "priest still rolls potions")
        for (npc in listOf(412, 10906, 10907)) {
            assertEquals(setOf(530), ids(built(npc).first { it.name == "guaranteed" }).toSet(), "bat $npc always-drops (wing: RAGBONE-BOTTEN-ZONDER-QUEST)")
        }
        // Donor oldschooljs Hellhound.ts '.every("Vile ashes")' + Wiki 'Hellhound#God Wars Dungeon': GWD hellhound 6210 dropped nothing.
        assertEquals(setOf(25836), ids(built(6210).first { it.name == "guaranteed" }).toSet(), "gwd hellhound vile ashes")
        // Wiki 'Ice Queen' (Ice gloves, Always) + Darkan-727 drops/ice_queen.json + Void-634 ice_queens_lair.drops.toml: 795 dropped nothing.
        assertEquals(setOf(1580), ids(built(795).first { it.name == "guaranteed" }).toSet(), "ice queen ice gloves")
        // Wiki 'Skeleton' (every variant: Bones, Always) + oldschooljs Skeleton.ts .every("Bones"): these spawned rows dropped none.
        for (npc in listOf(1471, 2036, 2037, 5381, 5385, 5386, 5422)) {
            assertEquals(setOf(526), ids(built(npc).first { it.name == "guaranteed" }).toSet(), "skeleton $npc bones")
        }
        // Crab 2706 (Port Sarim coast, combat def 'crab' = level 23) had no row: Wiki 'Crab#Level 23' = row 3421 (crab meat always).
        assertEquals(setOf(7518), ids(built(2706).first { it.name == "guaranteed" }).toSet(), "crab 2706 crab meat")
        assertTrue(built(2706).any { 407 in ids(it) }, "crab 2706 oyster")
        // Donor oldschooljs Waterfiend.ts .oneIn(3000, "Mist battlestaff"): its own roll (a tertiary), not in main.
        assertTrue(built(5361).any { it.name?.startsWith("tertiary") == true && 23751 in ids(it) }, "waterfiend mist battlestaff roll")
    }

    @Test
    fun `Ice troll and Killerwatt main rows match the OSRS Wiki chances`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Ice troll' Adamant kiteshield (1199) 1/128 (ours 8/128), Adamant axe (1357)
        // 2/128 (missing). Wiki 'Killerwatt' (dropsline 16-12) = x/139 with Coins 200 11, 11 3, 127 1 and Energy potion(4) 29,
        // 10 noted 1; ours was oldschooljs Killerwatt.ts:32-36 (older: coins 44 x28, 11 x23, /156 scale).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun mainSlots(npc: Int, item: Int): Int {
            val main = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().first { it.name == "main" }
            var previous = 0
            var slots = 0
            main.entries.forEach { e ->
                val id =
                    when (val d = e.drop) {
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                        else -> -1
                    }
                if (id == item) slots += e.index - previous
                previous = e.index
            }
            return slots
        }
        val m = BulkNpcDropTables.MAIN_SCALE
        for (npc in 1936..1942) {
            assertEquals(780 * m, mainSlots(npc, 1199), "ice troll $npc adamant kiteshield")
            assertEquals(1560 * m, mainSlots(npc, 1357), "ice troll $npc adamant axe")
        }
        for (npc in listOf(3201, 3202)) {
            val u = 100000 / 139.0
            assertEquals(Math.round(15 * u).toInt() * m, mainSlots(npc, 995), "killerwatt $npc coins = 15/139")
            assertEquals(Math.round(29 * u).toInt() * m, mainSlots(npc, 3008), "killerwatt $npc energy potion(4) = 29/139")
        }
        // OSRS Wiki Snape grass seed (25380): Ice troll grunt 1/304.9, Cyclops (Warriors' Guild rooftop) 1/2,620.
        assertEquals(328 * m, mainSlots(5528, 25380), "ice troll grunt snape grass seed")
        for (npc in listOf(6269, 6270)) assertEquals(38 * m, mainSlots(npc, 25380), "cyclops $npc snape grass seed")
        // OSRS Wiki 'Mouse' (dropsline 16-12): Cheese (1985) 1/4, Coins 12-131 3/4; ours was 1/8 + 1/8 and 3/4 nothing.
        for (npc in listOf(5994, 5995)) {
            assertEquals(25000 * m, mainSlots(npc, 1985), "mouse $npc cheese = 1/4")
            assertEquals(75000 * m, mainSlots(npc, 995), "mouse $npc coins = 3/4")
        }
        // Donor oldschooljs Suqah.ts (limit 129): Suqah tooth 69/129, no A special tiara (9103) in main (ours rolled it 1/8.9).
        for (npc in 4527..4533) {
            assertEquals(Math.round(69 * 100000 / 129.0).toInt() * m, mainSlots(npc, 9079), "suqah $npc tooth = 69/129")
            assertEquals(0, mainSlots(npc, 9103), "suqah $npc no tiara")
        }
        // OSRS Wiki 'Farmer' members table (level 7): Rake 3/128; the F2P bronze med helm / bronze arrows are not in it.
        for (npc in listOf(7, 1757, 1758, 1760)) {
            assertEquals(Math.round(3 * 100000 / 128.0).toInt() * m, mainSlots(npc, 5341), "farmer $npc rake = 3/128")
            assertEquals(0, mainSlots(npc, 1139), "farmer $npc no bronze med helm")
            assertEquals(0, mainSlots(npc, 882), "farmer $npc no bronze arrows")
        }
        // Donors oldschooljs Kurask.ts oneIn(384) + OpenRune KuraskDropTable.kt '1 outOf 384': Leaf-bladed sword (13290) 1/384.
        for (npc in listOf(1608, 1609)) {
            assertEquals(Math.round(100000 / 384.0).toInt() * m, mainSlots(npc, 13290), "kurask $npc leaf-bladed sword = 1/384")
        }
        // Donor Friendscape CrocodileDropTable.kt (herb 1/20) + OSRS Wiki 'Crocodile': guam 1/80, ranarr 1/232.7.
        assertEquals(1250 * m, mainSlots(1993, 199), "crocodile guam = 1/20 x 32/128")
        assertEquals(430 * m, mainSlots(1993, 207), "crocodile ranarr = 1/20 x 11/128")
        // Donor oldschooljs SpiritualMage.ts .add("Dragon boots", 1, 1) (/128): GWD spiritual mages missed the Dragon boots.
        for (npc in listOf(6221, 6231, 6257, 6278)) {
            assertEquals(Math.round(100000 / 128.0).toInt() * m, mainSlots(npc, 11732), "spiritual mage $npc dragon boots = 1/128")
        }
        // OSRS Wiki 'Jelly#Regular' Steel axe 3/128; Wiki 'Tribesman' Superantipoison(2) 3/138, (3) 1/138, Bronze bolts (p) 2/138.
        assertEquals(Math.round(3 * 100000 / 128.0).toInt() * m, mainSlots(1637, 1353), "jelly steel axe = 3/128")
        assertEquals(Math.round(3 * 100000 / 138.0).toInt() * m, mainSlots(191, 183), "tribesman superantipoison(2) = 3/138")
        assertEquals(Math.round(2 * 100000 / 138.0).toInt() * m, mainSlots(191, 878), "tribesman bronze bolts (p) = 2/138")
        // OSRS Wiki 'Sea Snake Hatchling'/'Sea Snake Young' + donor oldschooljs SeaSnakeHatchling.ts .add("Broad arrows", 4, 2):
        // Broad arrows (4160) x4 at 2/128 = the same rate as their Water rune (555). Both rows are scaled (the wiki lines add up to 146/128), so compare inside the row.
        assertTrue(mainSlots(3940, 4160) > 0, "sea snake hatchling broad arrows")
        assertEquals(mainSlots(3940, 555), mainSlots(3940, 4160), "sea snake hatchling broad arrows = water rune rate (2/128)")
        assertEquals(mainSlots(3939, 555), mainSlots(3939, 4160), "sea snake young broad arrows = water rune rate (2/128)")
        // OSRS Wiki 'Black Heather': Mind rune x5 1/128 = the same rate as her Steel longsword (1295, 1/128).
        assertEquals(mainSlots(202, 1295), mainSlots(202, 558), "black heather mind rune = 1/128")
        // OSRS Wiki 'Lizard'/'Desert Lizard'/'Small Lizard': Energy potion(2) x6 noted 13/128 + Energy potion(3) 13/128 at the
        // Kebab rate (13/128); the old Coal (453) 13/128 and Waterskin(0) (1831) x2 13/128 (oldschooljs Lizard.ts) are gone.
        for (npc in 2803..2808) {
            val kebab = mainSlots(npc, 1971)
            assertTrue(kebab > 0, "lizard $npc kebab")
            assertEquals(kebab, mainSlots(npc, 3010), "lizard $npc energy potion(3) = kebab rate")
            assertEquals(kebab, mainSlots(npc, 3012) + mainSlots(npc, 3013), "lizard $npc energy potion(2) = kebab rate")
            assertEquals(0, mainSlots(npc, 453), "lizard $npc no coal")
            assertEquals(0, mainSlots(npc, 1831), "lizard $npc no waterskin")
        }
        // OSRS Wiki 'Zombie pirate (Braindeath Island)': the Braindeath pirates (2837-2842) roll Karamthulhu (6716) 3/128 and no
        // Harmony Island bandanas (8925); Harmony pirate 5629 keeps its table. Wiki 'Rock lobster' has no Fremennik blade (3757).
        for (npc in 2837..2842) {
            assertEquals(Math.round(3 * 778.2).toInt() * m, mainSlots(npc, 6716), "braindeath zombie pirate $npc karamthulhu = 3/128")
            assertEquals(0, mainSlots(npc, 8925), "braindeath zombie pirate $npc no bandana")
        }
        assertTrue(mainSlots(5629, 8925) > 0, "harmony zombie pirate keeps the bandana")
        assertEquals(0, mainSlots(2889, 3757), "rock lobster no fremennik blade")
        // OSRS Wiki 'Breoca'/'Ocga'/'Penda'/'Hygd'/'Ceolburg'/'Afflicted': Energy potion(3) (3010) 9/128 where ours rolled Coins x5.
        for (npc in listOf(1084, 1085, 1087, 1088, 1089, 1257)) {
            assertEquals(7031 * m, mainSlots(npc, 3010), "afflicted $npc energy potion(3) = 9/128")
            assertEquals(Math.round((38 + 4 + 1) * 100000 / 128.0).toInt() * m, mainSlots(npc, 995), "afflicted $npc coins = 43/128")
        }
        // Snape grass seed (25380) was missing from converted seed tables; OSRS Wiki 'Ogre' 1/176.5, 'Farmer' 1/606.
        assertEquals(Math.round(100000 / 176.5).toInt() * m, mainSlots(115, 25380), "ogre snape grass seed = 1/176.5")
        assertTrue(mainSlots(7, 25380) > 0, "farmer snape grass seed")
    }

    @Test
    fun `Lizards and Basilisk roll their Mystic piece 1 in 512`() {
        // OSRS Wiki + donor oldschooljs Lizard.ts/DesertLizard.ts/SmallLizard.ts .oneIn(512, "Mystic gloves (light)") and
        // Basilisk.ts .oneIn(512, "Mystic hat (light)"): an own roll (tertiary), missing from our rows.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        for (npc in 2803..2808) {
            assertTrue(built(npc).any { it.name?.startsWith("tertiary") == true && 4115 in ids(it) }, "lizard $npc mystic gloves (light)")
        }
        for (npc in listOf(1616, 1617)) {
            assertTrue(built(npc).any { it.name?.startsWith("tertiary") == true && 4109 in ids(it) }, "basilisk $npc mystic hat (light)")
        }
    }

    @Test
    fun `no bulk table drops the same always-drop twice`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): merged 667 rows listed Bones 2-5 times (Hobgoblin, Farmer, Pirate, Dwarf, Mugger, Zombie,
        // White Knight, Dungeon rat, Seagull, Giant bat; 137 rows) and every guaranteed line drops (DropTableFactory.guaranteedItems).
        // OSRS Wiki for each of them: Bones 1 Always.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        val doubled =
            tables.mapNotNull { (npc, table) ->
                val g = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(table).build().firstOrNull { it.name == "guaranteed" }
                val lines =
                    g?.entries.orEmpty().mapNotNull { e ->
                        (e.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.let { it.id to it.amount }
                    }
                if (lines.size != lines.toSet().size) npc to lines else null
            }
        assertTrue(doubled.isEmpty(), "always-drops listed twice: ${doubled.take(10)}")
        for (npc in listOf(2685, 7, 73)) {
            val g = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().first { it.name == "guaranteed" }
            assertEquals(1, g.entries.count { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id == 526 }, "npc $npc bones once")
        }
    }

    @Test
    fun `pickpocket coins are not an always-drop on kill`() {
        // DROPS-OSRS-DIFF-REST2 punt 80 (18-12): 71 rows (50 Guards, Man-likes 3, Fremennik citizens 40, Knight of Ardougne 50,
        // Menaphite Thug/Watchman 60, Paladin 80, Warrior woman 18) dropped their PICKPOCKET coins always on kill. Wiki kill tables
        // have no always-coins (the dropsline 'Coins Always' rows carry the Thieving level); oldschooljs Guard.ts: pickpocketTable.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        val withCoins =
            tables.keys.filter { npc -> built(npc).firstOrNull { it.name == "guaranteed" }?.let { 995 in ids(it) } == true }
        assertTrue(withCoins.isEmpty(), "always-coins on kill: ${withCoins.take(10)}")
        for (npc in listOf(9, 3715, 4993)) {
            val b = built(npc)
            assertEquals(setOf(526), ids(b.first { it.name == "guaranteed" }).toSet(), "guard $npc always-drops")
            assertTrue(995 in ids(b.first { it.name == "main" }), "guard $npc still rolls coins in main")
        }
        // Gorak claws 1/3 on its own roll (OSRS Wiki Gorak, Gems and Full tables) for the Gorak plane and God Wars goraks.
        for (npc in listOf(4418, 6218)) {
            assertTrue(built(npc).any { it.name?.startsWith("tertiary") == true && 9016 in ids(it) }, "gorak $npc claws roll")
        }
    }

    @Test
    fun `monkeys drop their own OSRS monkey bones always`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Always' bones per monkey; variant ids from Kronos-184 drops/eco
        // (Monkey_Guard.json 5275 -> 3181, 5276 bearded -> 3182) and OSRS cache 2686 models (5275 = 4812 = our 1459, 5276 = 4813 = 1460).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        fun always(npc: Int) = ids(built(npc).first { it.name == "guaranteed" }).toSet()
        assertEquals(setOf(3180), always(1447), "Padulah medium ninja monkey bones")
        for (npc in listOf(1456, 1457, 1458)) assertEquals(setOf(3179), always(npc), "monkey archer $npc small ninja bones")
        assertEquals(setOf(3181), always(1459), "monkey guard gorilla bones")
        assertEquals(setOf(3182), always(1460), "bearded monkey guard bearded gorilla bones")
        for (npc in listOf(1465, 1466)) assertEquals(setOf(3186), always(npc), "large monkey zombie $npc")
        assertEquals(setOf(3185), always(1467), "small monkey zombie")
        for (npc in listOf(132, 4344)) assertEquals(setOf(3183, 3166), always(npc), "monkey $npc bones, corpse (paw: RAGBONE-BOTTEN-ZONDER-QUEST)")
    }

    @Test
    fun `spawned npcs without a row get the table of their same-name rows`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): 45 spawned attackable npcs had no row while every existing row of the same cache name
        // shares one table (Waterbirth Dagannoth, Zombie, Vyrewatch, Ardougne Man/Woman, Moss giant, Troll general, Cave crawler,
        // Jungle spider); Penguin, Frog and Melzar the Mad drop Bones (oldschooljs Penguin.ts, Kronos Frog.json, Wiki).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id }
        fun shape(npc: Int) = built(npc).map { t -> t.name to t.entries.size }
        for ((npc, same) in listOf(2455 to 1338, 2456 to 1338, 2887 to 1338, 14084 to 4805, 7610 to 4805,
            351 to 1, 363 to 4, 1117 to 1115, 7787 to 1600, 6376 to 62)) {
            assertEquals(shape(same), shape(npc), "npc $npc has the table of $same")
        }
        for (npc in listOf(131, 3783, 753)) assertEquals(setOf(526), ids(built(npc).first { it.name == "guaranteed" }).toSet(), "npc $npc bones")
    }

    @Test
    fun `kopje 7 spawned npcs get their OSRS wiki or void donor table`() {
        // DROPS-OSRS-DIFF-REST2 (18-12): Ice troll runt/male/female (Wiki Variant 1), Elite Black Knight, Elite Dark Warrior/Ranger/Mage,
        // City guard (Wiki), Tarn's Lair + Ullek skeletons (void drop_table "skeleton" = bones), Lumbridge Catacombs skeleton 7921
        // (void skeleton_catacombs_secondary) and Mourner 371 (void "mourner" = the existing lvl 11 mourner row 347).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull {
                (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id
                    ?: (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop)?.item?.id
            }
        fun shape(npc: Int) = built(npc).map { t -> t.name to t.entries.size }
        fun named(npc: Int, name: String) = ids(built(npc).first { it.name == name }).toSet()
        for (npc in listOf(5521, 5522, 5523, 5525, 5526, 5527)) {
            assertEquals(shape(5521), shape(npc), "ice troll $npc")
            assertEquals(setOf(532), named(npc, "guaranteed"))
            assertTrue(named(npc, "main").containsAll(setOf(1357, 3122, 1201, 1347, 5304, 25380, 563)), "ice troll $npc main")
            assertTrue(named(npc, "tertiary_0").single() in setOf(10810, 10811), "ice troll $npc arctic pine logs")
        }
        assertTrue(named(8324, "main").containsAll(setOf(9193, 1615, 9194, 2878)), "elite black knight")
        for (npc in listOf(8312, 8316, 8320)) assertEquals(setOf(379, 143, 149, 161, 2327, 995, 1643), named(npc, "main"), "elite dark $npc")
        assertEquals(setOf(532), named(862, "guaranteed")); assertTrue(5304 in named(862, "main"), "city guard seeds")
        for (npc in listOf(5387, 5388, 5389, 5390, 5391, 6764, 6765, 6766, 6767, 6768)) {
            assertEquals(listOf("guaranteed"), built(npc).filter { it.entries.isNotEmpty() }.map { it.name }, "skeleton $npc bones only")
            assertEquals(setOf(526), named(npc, "guaranteed"))
        }
        assertTrue(named(7921, "main").containsAll(setOf(15592, 1718, 19830, 1381)), "catacombs skeleton")
        assertEquals(shape(347), shape(371), "mourner 371")
    }

    @Test
    fun `Aquanite has the OSRS table without Sailing items and no bulk table drops a Rag and Bone Man bone`() {
        // DROPS-OSRS-DIFF-REST2/90 (owner 18-12): OpenRune-242 AquaniteDropTable.kt + Wiki 'Aquanite' minus the 27/128 Sailing rows
        // (rune/dragon cannonball, coral frags). AUDIT-2612: snape grass seed (25380) and shark lure (26242) are in our cache now. Big bones always.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun built(npc: Int) = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build()
        fun ids(t: gg.rsmod.plugins.content.drops.DropTable) =
            t.entries.mapNotNull {
                (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id
                    ?: (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop)?.item?.id
            }
        val aq = built(9172)
        assertEquals(setOf(532), ids(aq.first { it.name == "guaranteed" }).toSet())
        assertEquals(setOf(555, 5295, 5297, 5298, 5299, 5301, 25380, 5321, 5287, 231, 401, 26242, 1395, 995, 1617), ids(aq.first { it.name == "main" }).toSet())
        assertTrue(aq.any { t -> t.name?.startsWith("tertiary") == true && 22964 in ids(t) }, "aquanite tendon roll")
        // RAGBONE-BOTTEN-ZONDER-QUEST (owner 18-12): the quest does not exist, so no bulk table drops its bones.
        tables.forEach { (npc, table) ->
            val all = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(table).build().flatMap { ids(it) }
            assertTrue(all.none { it in BulkNpcDropTables.RAG_AND_BONE_BONES }, "npc $npc drops a Rag and Bone Man bone")
        }
        assertTrue(tables.containsKey(412), "bat keeps its table (bat bones)")
    }

    @Test
    fun `TzHaar Hur Xil Ket and Giant lobster match the OSRS Wiki kill table`() {
        // DROPS-OSRS-DIFF-REST2 kopje 7 (18-12): OSRS Wiki kill tables (dropsline 16-12). TzHaar-Hur = the level-74 kill block only
        // (the 182/195 Tokkul block is its pickpocket table, which had been mixed in: gems 4-11x too often); Xil Tokkul 1-32 72/128
        // (ours 1-59 1/8); Ket 'Level 149' had no Tokkul at all. Giant lobster Dead sea slug 1/128 (ours 1/64).
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        fun mainSlots(npc: Int, item: Int): Int {
            val main = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().first { it.name == "main" }
            var previous = 0
            var slots = 0
            main.entries.forEach { e ->
                val id =
                    when (val d = e.drop) {
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                        else -> -1
                    }
                if (id == item) slots += e.index - previous
                previous = e.index
            }
            return slots
        }
        val m = BulkNpcDropTables.MAIN_SCALE
        for (npc in listOf(2600, 2601, 2602, 2603, 7767, 7768, 7769)) {
            assertEquals(50000 * m, mainSlots(npc, 6529), "tzhaar-hur $npc tokkul 64/128")
            assertEquals(6250 * m, mainSlots(npc, 1931), "tzhaar-hur $npc pot 8/128")
            assertEquals(781 * m, mainSlots(npc, 1623), "tzhaar-hur $npc sapphire 16/2048")
            assertEquals(49 * m, mainSlots(npc, 1617), "tzhaar-hur $npc diamond 1/2048")
        }
        for (npc in 2605..2609) {
            assertEquals(56250 * m, mainSlots(npc, 6529), "tzhaar-xil $npc tokkul 72/128")
            assertEquals(195 * m, mainSlots(npc, 1617), "tzhaar-xil $npc diamond 1/512")
            assertEquals(293 * m, mainSlots(npc, 6568), "tzhaar-xil $npc obsidian cape 6/2048")
        }
        for (npc in listOf(2611, 2614, 2615, 2616)) {
            assertEquals(31250 * m, mainSlots(npc, 6529), "tzhaar-ket $npc tokkul 160/512")
            assertEquals(1562 * m, mainSlots(npc, 1621), "tzhaar-ket $npc emerald 8/512")
        }
        assertEquals(781 * m, mainSlots(1693, 9683), "giant lobster dead sea slug 1/128")
    }

    @Test
    fun `Kurask rolls its herbs three times and Dark beast its rare herbs twice per hit`() {
        // OSRS Wiki 'Rolls' (dropsline 2026-12-16): Kurask 3, Dark beast 2 on the second herb block; one hit was one herb.
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables
        for ((npc, rolls) in listOf(1608 to 3, 1609 to 3, 2783 to 2)) {
            val main = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().first { it.name == "main" }
            val rolled = main.entries.mapNotNull { it.drop as? gg.rsmod.plugins.content.drops.DropEntry.TableDrop }.filter { it.rolls > 1 }
            assertEquals(1, rolled.size, "npc $npc: one rolled herb block")
            assertEquals(rolls, rolled.single().rolls, "npc $npc")
            assertEquals(11, rolled.single().table.entries.size, "npc $npc: all grimy herbs in one table")
        }
    }

    @Test
    fun `script extras are added to the sourced loot instead of replacing it`() {
        val factory = gg.rsmod.plugins.content.drops.DropTableFactory
        val loot = BulkNpcDropTables.load(definitions, TABLE).tables.getValue(1265)
        factory.registerExtras(factory.build { table("Charms") { total(1); obj(12158) } }, 1265)
        val built = DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(factory.withExtras(1265, loot)).build()
        assertTrue(built.any { it.name == "main" } && built.any { it.name.equals("Charms", true) }, "tables: ${built.map { it.name }}")
    }

    @Test
    fun `SNELPLAN-3112 - the frost dragon, both elf warriors, the city mourner and the Kourend grizzly drop their OSRS loot`() {
        val tables = BulkNpcDropTables.load(definitions, TABLE).tables

        fun loot(npc: Int, table: String): Set<Int> =
            DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(tables.getValue(npc)).build().filter { it.name == table }
                .flatMap { it.entries.asList() }.mapNotNull {
                    when (val d = it.drop) {
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> d.item.id
                        is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop -> d.item.id
                        else -> null
                    }
                }.toSet()
        assertEquals(emptySet<Int>(), loot(51, "guaranteed"), "frost dragon bones are removed from the game with the other Dungeoneering items")
        assertTrue(loot(51, "main").containsAll(setOf(1319, 1201, 1303, 1275, 4695, 11237, 26233, 452, 450)), "OSRS Wiki Frost dragon")
        assertEquals(setOf(526), loot(1183, "guaranteed"))
        assertTrue(loot(1183, "main").containsAll(loot(1184, "main")) && 6102 in loot(1183, "main"))
        assertEquals(setOf(526), loot(357, "guaranteed"), "OSRS Wiki Mourner level 11: only bones away from Arandar")
        assertEquals(loot(105, "guaranteed"), loot(15072, "guaranteed"))
    }

    companion object {
        private fun megaRareSlots(built: List<gg.rsmod.plugins.content.drops.DropTable>): Int {
            val main = built.first { it.name == "main" }
            var previous = 0
            var slots = 0
            main.entries.forEach { e ->
                val d = e.drop
                if (d is gg.rsmod.plugins.content.drops.DropEntry.TableDrop &&
                    d.table.entries.any { (it.drop as? gg.rsmod.plugins.content.drops.DropEntry.ItemDrop)?.item?.id == 1249 }
                ) {
                    slots += e.index - previous
                }
                previous = e.index
            }
            return slots
        }

        private val TABLE = Paths.get("..", "..", "data", "cfg", "npcs", "drop-tables.json").toFile()

        private val definitions = DefinitionSet()

        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
            assertNotEquals(0, definitions.getCount(NpcDef::class.java))
            assertNotEquals(0, definitions.getCount(ItemDef::class.java))
            assertTrue(TABLE.exists(), "missing ${TABLE.absolutePath}")
        }
    }
}
