package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * SPELER-20261229-20 / -21 (owner 29-12: 'vanuit de house viewer kun je nu nog geen kamer verwijderen', 'je kunt geen combat dummy
 * aanmaken in de combat dummy space'; 30-12 'spelers moeten alles kunnen bouwen').
 */
class PohFixedRoomsTests {
    private val plan = PlayerHouse.Room.values().associateWith { (it.dx + PlayerHouse.GARDEN_CHUNK_X) to (it.dz + PlayerHouse.GARDEN_CHUNK_Z) }

    @Test
    fun `a house nobody changed has the five rooms of the plan`() {
        assertEquals(plan, PlayerHouse.fixedCells(saved = null))
        assertEquals(plan, PlayerHouse.fixedCells(emptyList()))
    }

    @Test
    fun `a room can be moved and taken away, the garden with the exit portal always stays`() {
        val cells = PlayerHouse.fixedCells(listOf("CHAPEL=1,2", "DINING_ROOM=-", "GARDEN=-"))
        assertEquals(1 to 2, cells[PlayerHouse.Room.CHAPEL])
        assertFalse(PlayerHouse.Room.DINING_ROOM in cells)
        assertEquals(plan[PlayerHouse.Room.GARDEN], cells[PlayerHouse.Room.GARDEN])
        assertEquals(plan[PlayerHouse.Room.PVM_ROOM], cells[PlayerHouse.Room.PVM_ROOM])
        assertEquals(4, cells.size)
        assertEquals(5 to 5, PlayerHouse.fixedCells(listOf("GARDEN=5,5"))[PlayerHouse.Room.GARDEN], "the garden can move")
    }

    @Test
    fun `a damaged entry puts the room back on the plan instead of off the map`() {
        listOf("CHAPEL=", "CHAPEL=9,1", "CHAPEL=-1,2", "CHAPEL=3", "CHAPEL=a,b", "CHAPEL", "NOROOM=1,1").forEach {
            assertEquals(plan, PlayerHouse.fixedCells(listOf(it)), it)
        }
    }

    /** HUIS-LEEG-3112 (owner 31-12 'totaal onduidelijk waarom 4 vaste kamers', 'iedereen begint leeg'). */
    @Test
    fun `a new account starts with only the garden, its portal and no theme`() {
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        val attr = gg.rsmod.game.model.attr.AttributeMap()
        io.mockk.every { player.attr } returns attr
        assertFalse(PlayerHouse.startedEmpty(player), "an older account keeps its house")
        assertEquals(plan, PlayerHouse.fixedCells(player))
        PlayerHouse.startEmpty(player)
        assertEquals(setOf(PlayerHouse.Room.GARDEN), PlayerHouse.fixedCells(player).keys)
        assertTrue(PlayerHouse.startedEmpty(player))
        assertFalse(PlayerHouse.hasGardenTheme(player))
        val login = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/starter/starter_kit.plugin.kts").readText().substringAfter("on_login_early {")
        val guard = login.indexOf("NEW_ACCOUNT_ATTR] != true) return@on_login_early")
        assertTrue(guard >= 0 && login.indexOf("PlayerHouse.startEmpty(player)") > guard, "only on the first login of a new account")
    }

    @Test
    fun `the Deadman rug can be built on every rug space and gives only the Armageddon rug back`() {
        val rugs = PohFurniture.HOTSPOTS.filter { h -> h.decos.any { it?.key?.startsWith("OPULENT_RUG") == true } }
        assertTrue(rugs.size >= 14)
        rugs.forEach { h ->
            val deco = assertNotNull(h.decos.last(), h.key)
            assertTrue(deco.key.startsWith("DEADMAN_RUG_"), h.key)
            assertEquals(listOf(Items.DMM2_ARMAGEDDON_RUG_OSRS_29619 to 1), PohConstruct.returnedItems(h.key, deco))
            assertEquals(28, deco.level)
            assertEquals(283.0, deco.xp)
        }
    }

    @Test
    fun `mounted items and armour come back, the planks and gold leaf of the frame do not`() {
        fun back(
            hotspot: String,
            deco: String,
        ) = PohConstruct.returnedItems(hotspot, PohFurniture.DECOS.getValue(deco))
        assertEquals(listOf(4071 to 1, 4069 to 1, 4072 to 1), back("ARMOUR_SPACE1", "CW_ARMOUR1"))
        assertTrue(back("FIREPLACE", "CW_ARMOUR1").isEmpty(), "an ordinary piece gives nothing back")
        val frame = setOf(Items.PLANK, Items.OAK_PLANK, Items.TEAK_PLANK, Items.MAHOGANY_PLANK, Items.GOLD_LEAF_8784, PohBuild.ANY_NAILS)
        listOf("ARMOUR_SPACE", "ARMOUR_SPACE1", "ARMOUR_SPACE2", "HEAD_TROPHY", "FISHING_TROPHY", "GUILD_TROPHY", "SWORD", "NEXUS_AMULET").forEach { key ->
            val hotspot = assertNotNull(PohFurniture.HOTSPOTS.firstOrNull { it.key == key }, key)
            hotspot.decos.filterNotNull().forEach { deco ->
                val items = PohConstruct.returnedItems(key, deco)
                assertTrue(items.isNotEmpty(), "$key ${deco.name} gives its item back")
                assertTrue(items.none { it.first in frame }, "$key ${deco.name}")
            }
        }
    }

    @Test
    fun `the mounted talisman gives back the talisman and not its fangs`() {
        assertEquals(listOf(24917 to 1), PohConstruct.returnedItems("NEXUS_AMULET", PohFurniture.DECOS.getValue("MOUNTED_XERICS_TALISMAN")))
    }

    @Test
    fun `each portal nexus costs the one before it plus its own OSRS row`() {
        val tiers = PohFurniture.hotspotOf(71388)!!.decos.filterNotNull()
        assertEquals(tiers, PohFurniture.hotspotOf(71415)!!.decos.filterNotNull(), "the same in both OSRS house squares")
        assertEquals(listOf(72 to 2000.0, 82 to 4600.0, 92 to 7200.0), tiers.map { it.level to it.xp })
        tiers.zipWithNext().forEach { (from, to) ->
            val row = PohNexusRoom.UPGRADES.getValue(to.key)
            assertEquals(to.level, row.level)
            assertEquals(to.xp, from.xp + row.xp)
            val sum = (from.materials + row.materials).groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
            assertEquals(to.materials.toMap(), sum, to.name)
        }
        assertTrue(tiers.all { it.objs.single() in PohNexusRoom.NEXUSES })
    }

    @Test
    fun `the Room Creation Menu lists every room that can be built, once`() {
        val rows = PohBuildUi.ROOM_ROWS.flatten()
        assertEquals(rows.size, rows.toSet().size)
        assertEquals(PohRooms.RoomType.values().toSet(), rows.toSet())
    }

    @Test
    fun `every space added to a room has something to build on it`() {
        PohRooms.EXTRA_SPOTS.forEach { (room, spots) ->
            spots.forEach { spot ->
                val hotspot = assertNotNull(PohFurniture.hotspotOf(spot.loc), "$room ${spot.loc}")
                assertTrue(hotspot.decos.filterNotNull().isNotEmpty(), "$room ${hotspot.key}")
                assertTrue(spot.x in 0..7 && spot.z in 0..7)
            }
        }
        val dummies = PohFurniture.hotspotOf(67052)!!.decos.filterNotNull()
        assertEquals(listOf(48, 53, 58), dummies.map { it.level }, "OSRS Wiki levels")
        // Building up step by step costs exactly what building the last one at once does.
        val steps = listOf(PohDummies.UPGRADES.getValue(PohDummies.UNDEAD), PohDummies.UPGRADES.getValue(PohDummies.ORNATE))
        assertEquals(dummies[2].xp, dummies[0].xp + steps.sumOf { it.xp })
        assertEquals(dummies[2].materials.toMap(), (dummies[0].materials + steps.flatMap { it.materials }).toMap())
    }
}
