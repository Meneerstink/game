package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.catacombs.Catacombs
import gg.rsmod.plugins.content.areas.kourend.catacombs.Skotizo
import gg.rsmod.plugins.content.areas.kourend.forthos.Sarachnis
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra.Move
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra.Phase
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmArea
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmHydraIds
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmIds
import gg.rsmod.plugins.content.areas.kourend.lizardmen.LizardmanShamans
import gg.rsmod.plugins.content.areas.kourend.lizardmen.LizardmenDrops
import gg.rsmod.plugins.content.areas.kourend.lizardmen.MysticalBarrier
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTableFactory
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DONOR-2312-KOUREND-MONSTERS: the monsters of Kourend next to the OSRS Wiki of 23-12-2026. */
class KourendMonstersTests {
    companion object {
        val world = mockk<World>(relaxed = true)
        val repo = PluginRepository(world)
        val player = mockk<Player>(relaxed = true)

        val loader = URLClassLoader(arrayOf(File("scripts/build/classes/kotlin/main").toURI().toURL()), KourendMonstersTests::class.java.classLoader)

        /** Every script of the area, as the server loads them. */
        val scripts =
            listOf(
                "Kourend_spawns_plugin", "karuulm.Karuulm_monsters_plugin", "karuulm.Alchemical_hydra_plugin", "karuulm.Karuulm_dungeon_plugin",
                "catacombs.Catacombs_plugin", "forthos.Forthos_plugin", "lizardmen.Lizardmen_plugin",
                "Kourend_recipes_plugin",
            )

        init {
            every { world.definitions } returns WildernessBossTestSupport.definitions
            every { world.plugins } returns repo
            every { world.players } returns PawnList(arrayOfNulls<Player>(16))
            every { world.gameContext.npcStatCount } returns 5
            every { world.spawn(any<Npc>()) } returns true
            every { player.world } returns world
            every { player.attr } returns AttributeMap()
            every { player.timers } returns TimerMap()
            every { player.isOnline } returns true
            scripts.forEach {
                Class.forName("gg.rsmod.plugins.content.areas.kourend.$it", true, loader)
                    .getConstructor(PluginRepository::class.java, World::class.java, Server::class.java)
                    .newInstance(repo, world, mockk<Server>(relaxed = true))
            }
        }

        val SHAMAN = LizardmanShamans.CANYON[0]
        val BOSSES = listOf(KaruulmIds.WYRM, KaruulmIds.DRAKE, KaruulmIds.HYDRA, KaruulmHydraIds.HYDRA, Skotizo.SKOTIZO, Sarachnis.SARACHNIS, SHAMAN)
    }

    /** The chance of [item] in the table [name] (lower case) of [npc]. */
    private fun chance(npc: Int, name: String, item: Int): Double {
        val table = DropTableFactory.tables(player, npc)!!.first { it.name.equals(name, true) }
        val chances = DropTableFactory.lineChances(table, 1.0)
        return table.entries.indices.filter { i ->
            when (val drop = table.entries[i].drop) {
                is DropEntry.ItemDrop -> drop.item.id == item
                is DropEntry.ItemRangeDrop -> drop.getDrop().id == item
                else -> false
            }
        }.sumOf { chances[it] }
    }

    @Test
    fun `every script loads and every monster has a fight, stats and drops`() {
        for (id in BOSSES + LizardmanShamans.ids.toList()) {
            val def = assertNotNull(repo.allNpcCombatDefs()[id], "npc $id has no combat definition")
            assertTrue(def.lifepoints > 0, "npc $id")
            assertNotNull(DropTableFactory.tables(player, id), "npc $id has no drops")
        }
    }

    @Test
    fun `hitpoints, respawn and slayer experience are those of the Wiki`() {
        val wiki =
            mapOf( // hitpoints, respawn ticks, slayer experience
                Sarachnis.SARACHNIS to Triple(400, 17, 430.0),
                SHAMAN to Triple(150, 27, 157.5),
                LizardmanShamans.TEMPLE to Triple(150, 27, 157.5),
                Sarachnis.MELEE_SPAWN to Triple(30, 0, 30.7),
                Sarachnis.MAGIC_SPAWN to Triple(30, 0, 30.0),
                KaruulmHydraIds.HYDRA to Triple(1100, AlchemicalHydra.RESPAWN, 1320.0),
            )
        wiki.forEach { (id, row) ->
            val def = repo.allNpcCombatDefs().getValue(id)
            assertEquals(row.first, def.lifepoints, "hitpoints of $id")
            assertEquals(row.second, def.respawnDelay, "respawn of $id")
            assertEquals(row.third, def.slayerXp, "slayer experience of $id")
        }
    }

    @Test
    fun `the uniques have their OSRS rate`() {
        assertEquals(1.0 / 384, chance(Sarachnis.SARACHNIS, "pre_roll", KourendItems.SARACHNIS_CUDGEL), 1e-9)
        assertEquals(2.0 / 384, chance(Sarachnis.SARACHNIS, "pre_roll", Items.DRAGON_MED_HELM), 1e-9)
        assertEquals(1.0 / 2000, chance(Sarachnis.SARACHNIS, "Jar of eyes", KourendItems.JAR_OF_EYES), 1e-9)
        assertEquals(1.0 / 20, chance(Sarachnis.SARACHNIS, "Giant egg sac", KourendItems.GIANT_EGG_SAC_FULL), 1e-9)
        assertEquals(1.0 / 3000, chance(SHAMAN, "Dragon warhammer", Items.DRAGON_WARHAMMER), 1e-9)
        assertEquals(2.0 / 500, chance(SHAMAN, "main", LizardmenDrops.XERICS_TALISMAN_INERT), 1e-9)
    }

    @Test
    fun `an ordinary drop table never hands out more slots than it has`() {
        BOSSES.forEach { id ->
            DropTableFactory.tables(player, id)!!.filter { !it.name.equals("guaranteed", true) && it.entries.isNotEmpty() }.forEach { table ->
                assertTrue(table.entries.last().index <= table.totalSlots, "npc $id table ${table.name}: ${table.entries.last().index} of ${table.totalSlots}")
            }
        }
        // Sarachnis: every slot of the hundred is a drop.
        assertEquals(1.0, DropTableFactory.lineChances(DropTableFactory.tables(player, Sarachnis.SARACHNIS)!!.first { it.name == "main" }, 1.0).sum(), 1e-9)
    }

    @Test
    fun `the monsters use sequences, objects and items that are in the cache`() {
        val defs = WildernessBossTestSupport.definitions
        listOf(Sarachnis.MELEE, Sarachnis.RANGED, Sarachnis.DEATH, LizardmanShamans.MELEE, LizardmanShamans.RANGED, LizardmanShamans.BLOCK, LizardmanShamans.DEATH,
            17595, 17596, 17599, 17600, 17601, 18139, 18140, 18141).forEach { assertNotNull(defs.getNullable(AnimDef::class.java, it), "sequence $it") }
        listOf(71898, 72006, 71965, 71966, 71967, 71968, 71969, 71977, 66559, 72079, 72080, 72081, 72082, 72083, 70400, 70401, 70402, 70403, 72096, 69161, 70691)
            .forEach { id -> assertTrue(defs.get(ObjectDef::class.java, id).options.any { it != null && it != "null" }, "object $id has no option") }
        assertEquals("Lizardman fang", defs.get(ItemDef::class.java, LizardmenDrops.LIZARDMAN_FANG).name)
        assertTrue(defs.get(ItemDef::class.java, LizardmenDrops.XERICS_TALISMAN_INERT).name.startsWith("Xeric's talisman"))
        assertEquals(5, defs.get(NpcDef::class.java, Sarachnis.SARACHNIS).size)
        assertEquals(2, defs.get(NpcDef::class.java, LizardmanShamans.TEMPLE).size)
        assertEquals(3, defs.get(NpcDef::class.java, SHAMAN).size)
    }

    // --------------------------------------------------------------------------------------------------------- the Alchemical Hydra

    @Test
    fun `the hydra makes three attacks a style, its first special after three and the next after nine`() {
        val rhythm = AlchemicalHydra.Rhythm(magic = false)
        val moves = List(14) { rhythm.next() }
        assertEquals(3, moves.indexOf(Move.SPECIAL))
        assertEquals(1, moves.take(13).count { it == Move.SPECIAL })
        assertEquals(Move.SPECIAL, moves[13])
        val standard = moves.filter { it != Move.SPECIAL }
        assertEquals(List(3) { Move.RANGED } + List(3) { Move.MAGIC } + List(3) { Move.RANGED } + List(3) { Move.MAGIC }, standard)
    }

    @Test
    fun `the enraged hydra changes style with every attack`() {
        val rhythm = AlchemicalHydra.Rhythm(magic = false)
        rhythm.next()
        rhythm.enter(Phase.ENRAGED)
        val moves = List(3) { rhythm.next() }
        assertEquals(listOf(Move.MAGIC, Move.RANGED, Move.MAGIC), moves)
    }

    @Test
    fun `the hydra changes phase at three quarters, half and a quarter`() {
        assertEquals(Phase.POISON, AlchemicalHydra.phaseAt(0.76))
        assertEquals(Phase.LIGHTNING, AlchemicalHydra.phaseAt(0.75))
        assertEquals(Phase.FLAME, AlchemicalHydra.phaseAt(0.5))
        assertEquals(Phase.ENRAGED, AlchemicalHydra.phaseAt(0.25))
        assertEquals(55, AlchemicalHydra.maxHit(Phase.ENRAGED, 1.5))
    }

    // ----------------------------------------------------------------------------------------------------------------------- Karuulm

    @Test
    fun `the heat is everywhere in the dungeon but the lobby`() {
        assertTrue(KaruulmArea.inLobby(Tile(1312, 10188, 0)))
        assertFalse(KaruulmArea.isHot(Tile(1312, 10188, 0)))
        assertTrue(KaruulmArea.isHot(Tile(1270, 10190, 0)))
        assertFalse(KaruulmArea.inDungeon(Tile(1311, 3806, 0)))
    }

    /** HYDRA-ONZICHTBARE-AANVALLER-2412: teleported in without the boots, the damage looked like an invisible attacker. */
    @Test
    fun `the burning floor says so at once and then every fifteen seconds`() {
        val burned = mockk<Player>(relaxed = true)
        every { burned.attr } returns AttributeMap()
        assertTrue(KaruulmArea.heatLineDue(burned, 100))
        assertFalse(KaruulmArea.heatLineDue(burned, 101))
        assertFalse(KaruulmArea.heatLineDue(burned, 100 + KaruulmArea.HEAT_LINE_CYCLES - 1))
        assertTrue(KaruulmArea.heatLineDue(burned, 100 + KaruulmArea.HEAT_LINE_CYCLES))
    }

    @Test
    fun `only the slayer halls ask for a task`() {
        assertNull(KaruulmArea.requiredTask(KaruulmIds.WYRM, Tile(3200, 3200, 0)))
        val asked = repo.allNpcCombatDefs().keys.filter { id -> (1240..1360).any { x -> KaruulmArea.requiredTask(id, Tile(x, 10160, 0)) != null } }
        assertTrue(asked.all { it == KaruulmIds.WYRM || it == KaruulmIds.HYDRA }, "$asked")
    }

    // -------------------------------------------------------------------------------------------------------------------- catacombs

    @Test
    fun `the totem and shard rates follow the hitpoints`() {
        assertEquals(400, Catacombs.totemRate(100))
        assertEquals(800, Catacombs.shardRate(100))
        assertEquals(200, Catacombs.shardRate(1000))
    }

    @Test
    fun `the altars of Skotizo guard him and two opposite ones end it`() {
        assertEquals(0.0, Skotizo.taken(4, arclight = false), 1e-9)
        assertEquals(0.4, Skotizo.taken(4, arclight = true), 1e-9)
        assertEquals(1.0, Skotizo.taken(0, arclight = false), 1e-9)
        val altars = Skotizo.Altars({ it.first }, 0)
        assertNull(altars.due(24))
        val woke = generateSequence(25) { it + 50 }.take(4).map { altars.due(it)!! }.toList()
        assertEquals(4, woke.toSet().size)
        altars.broken(Skotizo.Altar.WEST, 200)
        assertFalse(altars.ended)
        altars.broken(Skotizo.Altar.EAST, 210)
        assertTrue(altars.ended)
        assertNull(altars.due(10_000))
    }

    // -------------------------------------------------------------------------------------------------------------------- Sarachnis

    @Test
    fun `Sarachnis calls her spawns at two thirds and one third of her health`() {
        assertEquals(0, Sarachnis.calls(0.67))
        assertEquals(1, Sarachnis.calls(0.66))
        assertEquals(1, Sarachnis.calls(0.34))
        assertEquals(2, Sarachnis.calls(0.33))
    }

    @Test
    fun `the crypt ends at the thick web`() {
        assertTrue(Sarachnis.inCrypt(Sarachnis.HOME))
        assertTrue(Sarachnis.SPOTS.all { Sarachnis.inCrypt(it) })
        assertFalse(Sarachnis.inCrypt(Sarachnis.OUTSIDE))
    }

    // -------------------------------------------------------------------------------------------------------------------- lizardmen

    @Test
    fun `a shaman lands on the player and the small one keeps him in its corner`() {
        val at = Tile(1424, 3700, 0)
        assertEquals(9, (-3..3).sumOf { x -> (-3..3).count { z -> LizardmanShamans.stomps(at, 3, at.transform(x, z)) } })
        assertEquals(4, (-3..3).sumOf { x -> (-3..3).count { z -> LizardmanShamans.stomps(at, 2, at.transform(x, z)) } })
        assertTrue(LizardmanShamans.stomps(at, 2, at))
        assertFalse(LizardmanShamans.stomps(at, 2, at.transform(1, 0)))
    }

    @Test
    fun `the barrier hurts after three passes and cools down one pass a minute`() {
        assertEquals(listOf(0, 0, 0, 10, 10, 10, 20, 20), List(8) { MysticalBarrier.damage(it) })
        val hot = MysticalBarrier.Heat(6, 0)
        assertEquals(6, MysticalBarrier.passesAt(hot, 99))
        assertEquals(5, MysticalBarrier.passesAt(hot, 100))
        assertEquals(2, MysticalBarrier.passesAt(hot, 400)) // green again after four minutes
        assertEquals(0, MysticalBarrier.passesAt(hot, 600))
    }

    @Test
    fun `the cave shamans ask for a lizardman task`() {
        assertEquals(setOf(15484, 15485), LizardmanShamans.CAVES.toSet())
        assertEquals(SlayerAssignment.LIZARDMEN, repo.allNpcCombatDefs().getValue(15484).slayerAssignment)
    }

    /** Lijst 24-12 punt 1: the animals, monsters and bankers above ground stand on their OSRS tile as the npc the cache already has. */
    @Test
    fun `the surface npcs are real npcs of the same name and no two share a tile`() {
        val file = File(System.getProperty("rsps.data") ?: "../../data", "cfg/npcs/kourend-surface-spawns.json")
        val rows: List<com.google.gson.JsonObject> =
            file.reader().use { reader -> com.google.gson.Gson().fromJson(reader, com.google.gson.JsonArray::class.java).map { row -> row.asJsonObject } }
        assertTrue(rows.size > 700, "rows ${rows.size}")
        val defs = WildernessBossTestSupport.definitions
        for (row in rows) {
            val id = row["id"].asInt
            val def = assertNotNull(defs.getNullable(NpcDef::class.java, id), "npc $id is not in the cache")
            assertTrue(def.name.equals(row["name"].asString, ignoreCase = true), "npc $id is '${def.name}', not '${row["name"].asString}'")
            assertTrue(row["x"].asInt in 1088..1855 && row["z"].asInt in 3392..4031, "npc $id at ${row["x"]},${row["z"]} is outside Kourend")
        }
        assertEquals(rows.size, rows.map { row -> Triple(row["x"].asInt, row["z"].asInt, row["height"].asInt) }.toSet().size, "two npcs on one tile")
        assertTrue(rows.filter { row -> row["name"].asString == "Banker" }.all { row -> row["walk"].asInt == 0 }, "a banker walks away from the booth")
        assertNotNull(Class.forName("gg.rsmod.plugins.content.areas.kourend.Kourend_surface_spawns_plugin", true, loader))
    }

    @Test
    fun `the Warrens script loads and its people are the imported npcs`() {
        assertNotNull(Class.forName("gg.rsmod.plugins.content.areas.kourend.Warrens_plugin", true, loader))
        val defs = WildernessBossTestSupport.definitions
        val people = listOf(16001 to "Devan Rutter", 16005 to "Bartender", 16006 to "Fish monger", 16007 to "Shop keeper", 16010 to "Thief", 16011 to "Pirate", 16013 to "Man", 16015 to "Woman")
        for ((id, name) in people) assertEquals(name, defs.getNullable(NpcDef::class.java, id)?.name, "npc $id")
        assertEquals("Manhole", defs.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, 70192)?.name)
    }

    /** SPELER-20261228-14: the dragons wear the rev-667 model, so their breath is the rev-667 one; magic = OSRS 133 / 130 / 88 under local ids. */
    @Test
    fun `the dragons of the catacombs breathe and cast with graphics that fit their model`() {
        val rows = gg.rsmod.plugins.content.areas.kourend.catacombs.CatacombsMonsters.attackRows(File("../../data/cfg/npcs/npc-attacks.json")).associateBy { it.id }
        for (id in listOf(15446, 15447, 15448, 15466, 15467, 15468)) {
            assertEquals(listOf(2465), rows.getValue(id).attacks.single { it.id == "dragonfire" }.gfx.map { it.id }, "breath of $id")
        }
        val balls = mapOf(15466 to 3105, 15467 to 3114, 15468 to 3155)
        for ((id, ball) in balls) assertEquals(listOf(ball), rows.getValue(id).attacks.single { it.id == "magic" }.projectiles.map { it.id }, "magic of $id")
    }
}
