package gg.rsmod.plugins.content.areas.wilderness

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.areas.wilderness.bosses.ChaosFanaticCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.CrazyArchaeologistCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.ScorpiaCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaves
import gg.rsmod.plugins.content.areas.wilderness.bosses.ScorpiaPit
import gg.rsmod.plugins.content.areas.wilderness.bosses.VolcanicForge
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages
import gg.rsmod.plugins.content.skills.summoning.Pets
import java.io.File
import java.nio.file.Paths
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * N522 bundle 1: the OSRS Chaos Fanatic and Crazy archaeologist - the imported cache definitions, the OSRS Wiki attack patterns,
 * the blast areas, the pet rate per boss and the Collection log lists.
 */
class WildernessBossesTests {
    private val library = CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString())

    @AfterTest
    fun close() {
        library.close()
    }

    @Test
    fun `the imported bosses, the clouds and the fedora decode from the game cache with their OSRS names and options`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        definitions.load(library, ItemDef::class.java)
        val npcs =
            listOf(
                Triple(Npcs.CHAOS_FANATIC, "Chaos Fanatic", listOf(null, "Attack", null, null, null)),
                Triple(Npcs.CRAZY_ARCHAEOLOGIST, "Crazy archaeologist", listOf(null, "Attack", null, null, null)),
                Triple(Npcs.MINIATURE_CHAOTIC_CLOUDS, "Miniature chaotic clouds", listOf<String?>(null, null, null, null, null)),
            )
        npcs.forEach { (id, name, ops) ->
            val def = definitions.get(NpcDef::class.java, id)
            assertEquals(name, def.name, "$id")
            assertEquals(ops, def.options.map { it?.takeIf { o -> o.isNotEmpty() } }, "$id $name options")
            assertTrue(def.basId >= 0, "$id $name has a BAS")
        }
        assertEquals("Fedora", definitions.get(ItemDef::class.java, Items.FEDORA).name)
        assertEquals(Items.FEDORA, definitions.get(ItemDef::class.java, Items.FEDORA_NOTED).noteLinkId)
    }

    @Test
    fun `the Chaos Fanatic follows the OSRS Wiki pattern - 12 red attacks after an explosion, else 10, 4 and 1 out of 15`() {
        assertEquals(10, (0..14).count { ChaosFanaticCombat.choose(0, it) == ChaosFanaticCombat.Attack.RED })
        assertEquals(4, (0..14).count { ChaosFanaticCombat.choose(0, it) == ChaosFanaticCombat.Attack.EXPLOSION })
        assertEquals(1, (0..14).count { ChaosFanaticCombat.choose(0, it) == ChaosFanaticCombat.Attack.DISARM })
        (1..ChaosFanaticCombat.COOLDOWN_ATTACKS).forEach { left ->
            assertTrue((0..14).all { ChaosFanaticCombat.choose(left, it) == ChaosFanaticCombat.Attack.RED }, "cooldown $left")
        }
        assertEquals(12, ChaosFanaticCombat.COOLDOWN_ATTACKS)
        assertEquals(6, ChaosFanaticCombat.SHOUTS.size)
        // WILDY-BAZEN-1512/01: Kronos-184 Chaos_Fanatic.json max_damage 31 on the red attack, the explosion 31, the disarm 5.
        assertEquals(31, ChaosFanaticCombat.MAX_RED)
        assertEquals(31, ChaosFanaticCombat.MAX_EXPLOSION)
        assertEquals(5, ChaosFanaticCombat.MAX_DISARM)
    }

    @Test
    fun `the Crazy archaeologist kicks only from a cardinal neighbour and his books blast a 3x3 area`() {
        val c = Tile(2977, 3702, 0)
        assertTrue(CrazyArchaeologistCombat.isAdjacent(c, c.transform(1, 0)))
        assertTrue(CrazyArchaeologistCombat.isAdjacent(c, c.transform(0, -1)))
        assertFalse(CrazyArchaeologistCombat.isAdjacent(c, c.transform(1, 1)), "diagonal is no melee reach")
        assertFalse(CrazyArchaeologistCombat.isAdjacent(c, c.transform(2, 0)))
        assertFalse(CrazyArchaeologistCombat.isAdjacent(c, Tile(2978, 3702, 1)), "other plane")
        assertEquals(9, (-3..3).sumOf { dx -> (-3..3).count { dz -> CrazyArchaeologistCombat.inBlast(c, c.transform(dx, dz)) } })
        assertEquals(CrazyArchaeologistCombat.Attack.SPECIAL, CrazyArchaeologistCombat.choose(adjacent = true, specialRoll = 0, meleeRoll = 0))
        assertEquals(CrazyArchaeologistCombat.Attack.MELEE, CrazyArchaeologistCombat.choose(adjacent = true, specialRoll = 3, meleeRoll = 0))
        assertEquals(CrazyArchaeologistCombat.Attack.RANGED, CrazyArchaeologistCombat.choose(adjacent = false, specialRoll = 3, meleeRoll = 0))
        assertEquals(CrazyArchaeologistCombat.Attack.RANGED, CrazyArchaeologistCombat.choose(adjacent = true, specialRoll = 3, meleeRoll = 1))
    }

    @Test
    fun `Pet chaos elemental drops at 1 in 300 from the Chaos Elemental and 1 in 1000 from the Chaos Fanatic`() {
        val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"))
        val info = Pets.dropFor(Npcs.CHAOS_FANATIC)
        assertEquals("Pet chaos elemental", info?.pet)
        assertEquals(1000, info!!.rateFor(Npcs.CHAOS_FANATIC))
        assertEquals(300, info.rateFor(Npcs.CHAOS_ELEMENTAL))
        assertEquals(1.0 / 1000, Pets.dropChance(Npcs.CHAOS_FANATIC), 1e-12)
        assertEquals(1.0 / 300, Pets.dropChance(Npcs.CHAOS_ELEMENTAL), 1e-12)
        val parsed = Pets.parseTiers(listOf("X\t2\t1,2:50\t10"))
        assertEquals(10, parsed[0].rateFor(1))
        assertEquals(50, parsed[0].rateFor(2))
    }

    @Test
    fun `the Collection log lists the OSRS items of both bosses`() {
        assertEquals(listOf("Pet chaos elemental", "Odium shard 1", "Malediction shard 1"), CollectionLogPages.OSRS["chaos fanatic"])
        assertEquals(listOf("Odium shard 2", "Malediction shard 2", "Fedora"), CollectionLogPages.OSRS["crazy archaeologist"])
    }

    @Test
    fun `N522 bundle 2 - Scorpia, her offspring and guardians and the pit locs decode from the game cache`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        definitions.load(library, ObjectDef::class.java)
        val attack = listOf(null, "Attack", null, null, null)
        listOf(
            Triple(Npcs.SCORPIA, "Scorpia", 5),
            Triple(Npcs.SCORPIAS_OFFSPRING, "Scorpia's offspring", 1),
            Triple(Npcs.SCORPIAS_GUARDIAN, "Scorpia's guardian", 1),
        ).forEach { (id, name, size) ->
            val def = definitions.get(NpcDef::class.java, id)
            assertEquals(name, def.name, "$id")
            assertEquals(size, def.size, "$id $name size")
            assertEquals(attack, def.options.map { it?.takeIf { o -> o.isNotEmpty() } }, "$id $name options")
        }
        val cavern = definitions.get(ObjectDef::class.java, ScorpiaPit.CAVERN)
        assertEquals("Cavern", cavern.name)
        assertTrue(cavern.options.any { it.equals("Enter", ignoreCase = true) }, "Cavern: Enter")
        val crevice = definitions.get(ObjectDef::class.java, ScorpiaPit.CREVICE)
        assertEquals("Crevice", crevice.name)
        assertTrue(crevice.options.any { it.equals("Use", ignoreCase = true) }, "Crevice: Use")
    }

    @Test
    fun `N522 bundle 2 - every surface cavern leads into the pit and every crevice back to the surface by that cavern`() {
        assertEquals(3, ScorpiaPit.CAVERNS.size)
        assertEquals(3, ScorpiaPit.CREVICES.size)
        ScorpiaPit.CAVERNS.forEach { c ->
            assertEquals(c.exit, ScorpiaPit.cavernExit(c.tile))
            assertEquals(12961, c.exit.regionId, "cavern ${c.tile} leads into the pit")
            assertTrue(c.tile.z in 3900..3999, "cavern ${c.tile} stands in the level 50+ Wilderness")
        }
        ScorpiaPit.CREVICES.forEach { (loc, exit) ->
            assertEquals(12961, loc.regionId)
            assertEquals(exit, ScorpiaPit.creviceExit(loc))
            val nearest = ScorpiaPit.CAVERNS.minOf { maxOf(kotlin.math.abs(it.tile.x - exit.x), kotlin.math.abs(it.tile.z - exit.z)) }
            assertTrue(nearest <= 3, "crevice $loc comes out next to a cavern ($exit)")
        }
        assertEquals(null, ScorpiaPit.cavernExit(Tile(3000, 3900)))
    }

    @Test
    fun `N522 bundle 2 - guardians heal from 3 tiles of her 5x5 and appear inside it`() {
        val o = Tile(3234, 10340)
        assertEquals(0, ScorpiaCombat.distanceToArea(o.transform(2, 2), o, 5), "under her")
        assertEquals(3, ScorpiaCombat.distanceToArea(o.transform(7, 0), o, 5), "3 east of her east edge")
        assertEquals(4, ScorpiaCombat.distanceToArea(o.transform(-4, 1), o, 5))
        assertEquals(3, ScorpiaCombat.distanceToArea(o.transform(-3, -3), o, 5), "diagonal")
        assertEquals(Int.MAX_VALUE, ScorpiaCombat.distanceToArea(Tile(o.x, o.z, 1), o, 5), "other plane")
        assertEquals(99, ScorpiaCombat.GUARDIAN_THRESHOLD)
        assertEquals(8, ScorpiaCombat.HEAL)
        assertEquals(3, ScorpiaCombat.HEAL_TICKS)
        assertEquals(25, ScorpiaCombat.GUARDIAN_IDLE_TICKS)
        assertEquals(2, ScorpiaCombat.PRAYER_DRAIN)
        assertEquals(16, ScorpiaCombat.MAX_HIT)
    }

    @Test
    fun `Scorpia's pet roll follows the shard pre-roll and the pit and log keep their existing integration`() {
        val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"))
        assertEquals("Scorpia's offspring", Pets.dropFor(Npcs.SCORPIA)?.pet)
        assertEquals(127.0 / 256000, Pets.dropChance(Npcs.SCORPIA), 1e-12)
        val multi = Paths.get("..", "..", "data", "cfg", "areas", "multi.yml").toFile().readLines().map { it.trim() }
        assertTrue("- 12961" in multi, "Scorpion Pit region in multi.yml")
        // The pit is Wilderness (PvP rules, teleport limits, loot timers): OSRS level 53 at Scorpia, 54 at the north crevices.
        assertEquals(53, Tile(3234, 10340).getWildernessLevel())
        assertEquals(55, Tile(3232, 10352).getWildernessLevel())
        assertEquals(listOf("Scorpia's offspring", "Odium shard 3", "Malediction shard 3", "Dragon 2h sword"), CollectionLogPages.OSRS["scorpia"])
    }

    @Test
    fun `N522 bundle 2 - the Volcanic Forge decodes from the cache and turns each set of three shards into its own ward`() {
        val definitions = DefinitionSet()
        definitions.load(library, ObjectDef::class.java)
        assertEquals("Volcanic Forge", definitions.get(ObjectDef::class.java, VolcanicForge.FORGE).name)
        assertEquals(6, VolcanicForge.SHARDS.size)
        listOf(Items.ODIUM_SHARD_1, Items.ODIUM_SHARD_2, Items.ODIUM_SHARD_3).forEach { assertEquals(VolcanicForge.Ward.ODIUM, VolcanicForge.SHARDS[it]) }
        listOf(Items.MALEDICTION_SHARD_1, Items.MALEDICTION_SHARD_2, Items.MALEDICTION_SHARD_3).forEach {
            assertEquals(VolcanicForge.Ward.MALEDICTION, VolcanicForge.SHARDS[it])
        }
        assertEquals(Items.ODIUM_WARD, VolcanicForge.Ward.ODIUM.ward)
        assertEquals(Items.MALEDICTION_WARD, VolcanicForge.Ward.MALEDICTION.ward)
        assertTrue(VolcanicForge.TILES.all { it.getWildernessLevel() >= 50 }, "the forge stands in the deep Wilderness")
    }

    @Test
    fun `N522 bundle 3 - the Revenant Caves locs decode and the ways in and out sit at their OSRS Wilderness levels`() {
        val definitions = DefinitionSet()
        definitions.load(library, ObjectDef::class.java)
        mapOf(
            RevenantCaves.CAVERN_17 to ("Cavern" to "Enter"),
            RevenantCaves.CAVERN_40 to ("Cavern" to "Enter"),
            RevenantCaves.STAIRS_SOUTH to ("Stairs" to "Climb-up"),
            RevenantCaves.STAIRS_NORTH to ("Stairs" to "Climb-up"),
            RevenantCaves.PILLAR to ("Pillar" to "Jump-to"),
        ).forEach { (id, v) ->
            val def = definitions.get(ObjectDef::class.java, id)
            assertEquals(v.first, def.name, "$id")
            assertTrue(def.options.any { it.equals(v.second, ignoreCase = true) }, "$id ${v.first}: ${v.second}")
        }
        assertEquals("Trapdoor", definitions.get(ObjectDef::class.java, RevenantCaves.TRAPDOOR).name)
        // OSRS Wiki: the caves run from level 17 to 40; the southern stairs come out in level 17, the northern in level 36.
        // The level 17 cavern lands at y 10056: (10056 - 9920) / 8 + 1 = 18 (the caves start at level 17 on y 10048).
        assertEquals(17, gg.rsmod.game.model.Tile(3196, 10048).getWildernessLevel())
        assertEquals(18, RevenantCaves.ENTRANCES.getValue(RevenantCaves.CAVERN_17).getWildernessLevel())
        assertEquals(40, RevenantCaves.ENTRANCES.getValue(RevenantCaves.CAVERN_40).getWildernessLevel())
        assertEquals(17, RevenantCaves.EXITS.getValue(RevenantCaves.STAIRS_SOUTH).getWildernessLevel())
        assertEquals(36, RevenantCaves.EXITS.getValue(RevenantCaves.STAIRS_NORTH).getWildernessLevel())
        // "exclusively a singles-plus combat area": none of the cave squares is multi.
        val multi = Paths.get("..", "..", "data", "cfg", "areas", "multi.yml").toFile().readLines().map { it.trim() }
        listOf(12701, 12702, 12703, 12957, 12958, 12959).forEach { assertFalse("- $it" in multi, "cave square $it must stay single-way") }
    }

    @Test
    fun `N522 bundle 3 - a pillar is jumped from one take-off tile two away to the other, at its OSRS Agility level`() {
        assertEquals(5, RevenantCaves.PILLARS.size)
        assertEquals(listOf(65, 75, 75, 75, 89), RevenantCaves.PILLARS.map { it.agility }.sorted())
        RevenantCaves.PILLARS.forEach { p ->
            assertEquals(p.sideB, RevenantCaves.landing(p, p.sideA))
            assertEquals(p.sideA, RevenantCaves.landing(p, p.sideB))
            assertEquals(null, RevenantCaves.landing(p, p.tile), "standing on the pillar is no take-off")
            assertEquals(4, kotlin.math.abs(p.sideA.x - p.sideB.x) + kotlin.math.abs(p.sideA.z - p.sideB.z))
            assertEquals(p, RevenantCaves.pillarAt(p.tile))
        }
        // OSRS Wiki Agility info: 6.5 / 7.5 / 8.9 xp; a bind lets go of the pillars 3 ticks before it wears off.
        assertEquals(listOf(6.5, 7.5, 7.5, 7.5, 8.9), RevenantCaves.PILLARS.map { RevenantCaves.xp(it) }.sorted())
        assertEquals(3, RevenantCaves.THAW_TICKS)
    }

    @Test
    fun `N522 V4 - a pillar fails about 20 percent at its own Agility level, less with more Agility, and still 5 in 256 at 99`() {
        RevenantCaves.PILLARS.forEach { p ->
            assertEquals(51 / 256.0, RevenantCaves.failChance(p, p.agility), 1e-9)
            assertEquals(5 / 256.0, RevenantCaves.failChance(p, 99), 1e-9, "never 0% (owner)")
            assertEquals(5 / 256.0, RevenantCaves.failChance(p, 120), 1e-9, "boosted past 99 counts as 99")
            assertTrue(RevenantCaves.failChance(p, minOf(99, p.agility + 5)) < 51 / 256.0)
        }
        assertEquals(listOf(3.5, 3.8, 3.8, 3.8, 4.5), RevenantCaves.PILLARS.map { RevenantCaves.failXp(it) }.sorted())
    }

    @Test
    fun `N522 bundle 3b - the revenant drop formula matches the OSRS Wiki template per combat level`() {
        // Template:Revenants/Drops: A = floor(2200 / floor(sqrt(cb))), B = 15 + floor((cb + 60)^2 / 200).
        assertEquals(1100, RevenantCaveRevenants.a(7))
        assertEquals(37, RevenantCaveRevenants.b(7))
        assertEquals(200, RevenantCaveRevenants.a(135))
        assertEquals(205, RevenantCaveRevenants.b(135))
        assertEquals(6, RevenantCaveRevenants.maxEther(7)) // 2 .. (2 + 1) * 2
        assertEquals(24, RevenantCaveRevenants.maxEther(135)) // 2 .. (11 + 1) * 2
        assertEquals(51, RevenantCaveRevenants.maxCoins(7))
        // N424 / N561: no looting bag roll (the bag is out of the game; LootingBagRemovedTests guards every drop file).
        // Avarice "Check" (donor AmuletOfAvaricePlugin): ticks x 0.6 s, each part only when above 0.
        assertEquals("30 minutes", gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.surgeTimeText(3000))
        assertEquals("1 minutes and 6 seconds", gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.surgeTimeText(110))
        assertEquals("3 seconds", gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.surgeTimeText(5))
        // Ether only in even amounts, every even amount 2 .. max reachable (both the bracelet roll and the table line).
        val rolls = (1..2000).map { RevenantCaveRevenants.rollEther(135) }.toSet()
        assertEquals((2..24 step 2).toSet(), rolls)
        val line = gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop(gg.rsmod.game.model.item.Item(23017), 2..24, step = 2)
        assertEquals((2..24 step 2).toSet(), (1..2000).map { line.getDrop().amount }.toSet())
        // Uniques are their own roll (15 slots of uniqueTotal): 1/(A x 26.667), skulled 1/(A x 14.667), on task 1/(A x 5.333) / 1/(A x 2.933).
        val a = RevenantCaveRevenants.a(135).toDouble()
        assertEquals(a * 26.667, RevenantCaveRevenants.uniqueTotal(200, skulled = false, onTask = false) / 15.0, a * 0.01)
        assertEquals(a * 14.667, RevenantCaveRevenants.uniqueTotal(200, skulled = true, onTask = false) / 15.0, a * 0.01)
        assertEquals(a * 5.333, RevenantCaveRevenants.uniqueTotal(200, skulled = false, onTask = true) / 15.0, a * 0.01)
        assertEquals(a * 2.933, RevenantCaveRevenants.uniqueTotal(200, skulled = true, onTask = true) / 15.0, a * 0.01)
        // The six ancient artefacts are the six Deadman emblem tiers, by rank.
        assertEquals((23864..23869).toList(), (1..6).map { RevenantCaveRevenants.emblem(it) })
    }

    @Test
    fun `N522 bundle 3b - the cave holds the OSRS Wiki number of each revenant, all inside the imported cave squares`() {
        val counts = RevenantCaveRevenants.REVS.associate { it.name to it.spawns.size }
        assertEquals(
            mapOf(
                "Revenant imp" to 4, "Revenant goblin" to 2, "Revenant pyrefiend" to 4, "Revenant hobgoblin" to 2, "Revenant cyclops" to 2,
                "Revenant hellhound" to 2, "Revenant demon" to 4, "Revenant ork" to 4, "Revenant dark beast" to 2, "Revenant knight" to 2,
                "Revenant dragon" to 2,
            ),
            counts,
        )
        val squares = setOf(12701, 12702, 12703, 12957, 12958, 12959)
        RevenantCaveRevenants.REVS.forEach { r -> r.spawns.forEach { assertTrue(it.regionId in squares, "${r.name} at $it") } }
        assertEquals(listOf(7, 15, 52, 60, 82, 90, 98, 105, 120, 126, 135), RevenantCaveRevenants.REVS.map { it.combat })
    }

    @Test
    fun `N522 bundle 3b - revenants use magic unless it is protected, then the style the target defends worse against`() {
        val c = RevenantCaveRevenants.Combat
        assertEquals(RevenantCaveRevenants.Combat.Style.MAGIC, c.chooseStyle(protectsMagic = false, stabDef = 0, rangedDef = 500))
        assertEquals(RevenantCaveRevenants.Combat.Style.MELEE, c.chooseStyle(protectsMagic = true, stabDef = 50, rangedDef = 200))
        assertEquals(RevenantCaveRevenants.Combat.Style.RANGED, c.chooseStyle(protectsMagic = true, stabDef = 200, rangedDef = 50))
    }

    @Test
    fun `N522 bundle 3c - the Revenant maledictus decodes, spawns only inside the caves and rolls the donor attack table`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        val def = definitions.get(NpcDef::class.java, gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC)
        assertEquals("Revenant maledictus", def.name)
        assertEquals(5, def.size)
        assertEquals(listOf(null, "Attack", null, null, null), def.options.map { it?.takeIf { o -> o.isNotEmpty() } })
        val m = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus
        assertEquals(11, gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.Spawn.values().size, "OSRS Wiki: eleven spawn areas")
        assertEquals(mapOf("north" to 3, "middle" to 5, "south" to 3), gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.Spawn.values().groupingBy { it.hint }.eachCount())
        gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.Spawn.values().forEach { assertTrue(gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveFee.inCaves(it.tile), "$it") }
        // Out of 19: blood 3, ice 2, air surge 1, the standard spike 13.
        assertEquals(mapOf("blood" to 3, "ice" to 2, "surge" to 1, "standard" to 13), (0..18).groupingBy { gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.Combat.attackFor(it) }.eachCount())
        assertTrue(gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.isRevenant(
            io.mockk.mockk<gg.rsmod.game.model.entity.Npc>(relaxed = true).also { io.mockk.every { it.id } returns m.NPC }), "avarice / bracelet treat it as a revenant")
    }

    @Test
    fun `N522 bundle 4a - Venenatis, her spiderling, the Escape Caves monsters and the lair locs decode from the game cache`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        definitions.load(library, ObjectDef::class.java)
        mapOf(
            Npcs.VENENATIS_OSRS to ("Venenatis" to 4),
            Npcs.VENENATIS_SPIDERLING_OSRS to ("Venenatis' Spiderling" to 1),
            Npcs.GRIZZLY_BEAR_ESCAPE_CAVES to ("Grizzly bear" to 2),
            Npcs.POISON_SPIDER_ESCAPE_CAVES to ("Poison spider" to 1),
        ).forEach { (id, v) ->
            val def = definitions.get(NpcDef::class.java, id)
            assertEquals(v.first, def.name, "$id")
            assertEquals(v.second, def.size, "$id size")
            assertTrue(def.options.any { it.equals("Attack", ignoreCase = true) }, "$id attackable")
        }
        val lairs = gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs
        mapOf(
            lairs.SILK_CHASM_ENTRANCE to listOf("Enter", "Peek", "Check-Fee"),
            lairs.ESCAPE_CAVE_SURFACE to listOf("Enter"),
            lairs.SILK_CHASM_EXIT to listOf("Exit"),
            lairs.ESCAPE_EXIT_1 to listOf("Exit"),
            lairs.ESCAPE_EXIT_2 to listOf("Exit"),
            lairs.ESCAPE_EXIT_3 to listOf("Climb-up"),
        ).forEach { (id, ops) ->
            val def = definitions.get(ObjectDef::class.java, id)
            ops.forEach { op -> assertTrue(def.options.any { it.equals(op, ignoreCase = true) }, "$id ${def.name} option $op: ${def.options.toList()}") }
        }
        // The Silk Chasm and the Escape Caves are multi-combat in OSRS.
        val multi = Paths.get("..", "..", "data", "cfg", "areas", "multi.yml").toFile().readLines().map { it.trim() }
        listOf(13727, 13472).forEach { assertTrue("- $it" in multi, "square $it multi") }
    }

    @Test
    fun `N522 bundle 4a - Venenatis' cycle - 8 ranged then 8 magic, spiderlings on the 1st ranged, web on the 3rd magic, a move every 4`() {
        val v = gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat
        assertEquals((0..7).toList(), (0..15).filter { v.ranged(it) })
        assertEquals(listOf(0), (0..15).filter { v.spawnsSpiderlings(it) })
        assertEquals(listOf(10), (0..15).filter { v.shootsWeb(it) })
        assertEquals(listOf(0, 4, 8, 12), (0..15).filter { v.movesAfter(it) })
        // The donor web: 9x9 minus the corners; the outer ring harmless (47085), 4 corner pieces (47086), the rest the centre (47084).
        val pieces = (0..8).flatMap { r -> (0..8).mapNotNull { c -> v.webPiece(r, c) } }
        assertEquals(69, pieces.size)
        assertEquals(4, pieces.count { it == v.WEB_CORNER })
        assertEquals(20, pieces.count { it == v.WEB_EDGE })
        assertEquals(45, pieces.count { it == v.WEB_CENTRE })
        assertTrue(v.inChasm(v.SPAWN) && v.inMoveArea(v.SPAWN.x, v.SPAWN.z))
    }

    @Test
    fun `N522 bundle 4a - Venenatis spiderling drops from Venenatis at 1 in 1500, the log lists the 6 Venenatis and Spindel items`() {
        val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"))
        assertEquals("Venenatis spiderling", Pets.dropFor(Npcs.VENENATIS_OSRS)?.pet)
        assertEquals(1.0 / 1500, Pets.dropChance(Npcs.VENENATIS_OSRS), 1e-12)
        assertEquals(
            listOf("Venenatis spiderling", "Treasonous ring", "Dragon pickaxe", "Dragon 2h sword", "Fangs of Venenatis", "Voidwaker gem"),
            CollectionLogPages.OSRS["venenatis"],
        )
    }

    @Test
    fun `N522 bundle 4b - Spindel decodes, keeps her own arena and max hits, her chasm is level 29 and she drops the pet at 1 in 2800`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        definitions.load(library, ObjectDef::class.java)
        assertEquals("Spindel", definitions.get(NpcDef::class.java, Npcs.SPINDEL_OSRS).name)
        assertEquals("Spindel's Spiderling", definitions.get(NpcDef::class.java, Npcs.SPINDEL_SPIDERLING_OSRS).name)
        val lairs = gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs
        val entrance = definitions.get(ObjectDef::class.java, lairs.WEB_CHASM_ENTRANCE)
        listOf("Enter", "Peek", "Check-Fee").forEach { op -> assertTrue(entrance.options.any { it.equals(op, ignoreCase = true) }, op) }
        assertTrue(definitions.get(ObjectDef::class.java, lairs.WEB_CHASM_EXIT).options.any { it.equals("Exit", ignoreCase = true) })
        val v = gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat
        val a = v.SPINDEL_ARENA
        assertEquals(listOf(14, 31, 24), listOf(a.maxMelee, a.maxRanged, a.maxMagic))
        assertTrue(a.inChasm(lairs.LAIR_ARRIVAL.getValue(lairs.WEB_CHASM_ENTRANCE)) && a.inChasm(a.spawn) && a.inMoveArea(a.middle.x, a.middle.z))
        assertFalse(v.VENENATIS_ARENA.inChasm(a.spawn))
        val exit = lairs.WEB_CHASM_SURFACE_EXIT
        assertTrue(kotlin.math.abs(exit.x - lairs.WEB_CHASM_ENTRANCE_TILE.x) <= 2 && kotlin.math.abs(exit.z - lairs.WEB_CHASM_ENTRANCE_TILE.z) <= 3, "exit in front of the entrance")
        assertEquals(29, a.spawn.getWildernessLevel(), "OSRS Wiki: the Web Chasm interior is level 29")
        assertEquals(35, v.VENENATIS_ARENA.spawn.getWildernessLevel(), "OSRS Wiki infobox Silk Chasm: wilderness = 35")
        val multi = Paths.get("..", "..", "data", "cfg", "areas", "multi.yml").toFile().readLines().map { it.trim() }
        assertFalse("- 6580" in multi, "the Web Chasm is singles-plus")
        val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"))
        assertEquals("Venenatis spiderling", Pets.dropFor(Npcs.SPINDEL_OSRS)?.pet)
        assertEquals(1.0 / 2800, Pets.dropChance(Npcs.SPINDEL_OSRS), 1e-12)
        assertEquals(1.0 / 1500, Pets.dropChance(Npcs.VENENATIS_OSRS), 1e-12)
    }

    @Test
    fun `N522 bundle 5 - the classic Callisto, Vet'ion, Vet'ion Reborn and hellhounds decode, with their donor attack rolls and pets`() {
        val definitions = DefinitionSet()
        definitions.load(library, NpcDef::class.java)
        val o = gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses
        mapOf(
            o.CALLISTO to ("Callisto" to 5),
            o.VETION to ("Vet'ion" to 3),
            o.VETION_REBORN to ("Vet'ion Reborn" to 3),
            o.HELLHOUND to ("Skeleton Hellhound" to 2),
            o.GREATER_HELLHOUND to ("Greater Skeleton Hellhound" to 2),
        ).forEach { (id, v) ->
            val def = definitions.get(NpcDef::class.java, id)
            assertEquals(v.first, def.name, "$id")
            assertEquals(v.second, def.size, "$id size")
            assertTrue(def.basId >= 0, "$id has a BAS")
        }
        // Kronos: claws 80% next to him, else shockwave 80% / roar.
        assertEquals("claws", o.callistoAttack(true, 79, 99))
        assertEquals("shockwave", o.callistoAttack(true, 80, 79))
        assertEquals("roar", o.callistoAttack(false, 0, 80))
        assertEquals("shockwave", o.callistoAttack(false, 0, 0))
        assertTrue(o.CALLISTO_SPAWN.getWildernessLevel() > 0 && o.VETION_SPAWN.getWildernessLevel() > 0)
        val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"))
        assertEquals("Callisto cub", Pets.dropFor(o.CALLISTO)?.pet)
        assertEquals("Vet'ion Jr.", Pets.dropFor(o.VETION)?.pet)
        assertEquals(1.0 / 1500, Pets.dropChance(o.CALLISTO), 1e-12)
        assertEquals(1.0 / 1500, Pets.dropChance(o.VETION), 1e-12)
        assertEquals(listOf("Callisto cub", "Tyrannical ring", "Dragon pickaxe", "Dragon 2h sword", "Claws of Callisto", "Voidwaker hilt"), CollectionLogPages.OSRS["callisto"])
        assertEquals(listOf("Vet'ion Jr.", "Ring of the gods", "Dragon pickaxe", "Dragon 2h sword", "Skull of Vet'ion", "Voidwaker blade"), CollectionLogPages.OSRS["vet'ion"])
    }

    @Test
    fun `WILDY-BAZEN-1512-09 no Escape Caves spider spawns on the walk-blocking rock 63095 so it can pursue players`() {
        val definitions = DefinitionSet()
        definitions.load(library, ObjectDef::class.java)
        // OSRS 47158 / our 63095 carries opcode 27 (blockwalk); the Wiki tile 3381,10265 is that rock's tile.
        assertTrue(definitions.get(ObjectDef::class.java, 63095).solid, "63095 blocks walking")
        val spawns = gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs.ESCAPE_CAVE_SPIDER_SPAWNS
        assertEquals(18, spawns.size)
        assertFalse((3381 to 10265) in spawns, "the spider on the rock tile could not step off it")
        assertTrue((3382 to 10265) in spawns)
    }
}
