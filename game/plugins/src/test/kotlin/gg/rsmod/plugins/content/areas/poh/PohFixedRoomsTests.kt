package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * SPELER-20261229-20 / -21 (owner 29-12: 'vanuit de house viewer kun je nu nog geen kamer verwijderen', 'je kunt geen combat dummy
 * aanmaken in de combat dummy space'; 30-12 'spelers moeten alles kunnen bouwen').
 */
class PohFixedRoomsTests {
    private val garden = PlayerHouse.GARDEN_CHUNK_X to PlayerHouse.GARDEN_CHUNK_Z

    private fun cells(vararg saved: String) = PlayerHouse.fixedCells(saved.toList())

    /** HUIS-LEEG-3112 (owner 31-12 'totaal onduidelijk waarom 4 vaste kamers', 'iedereen begint leeg'). */
    @Test
    fun `every house starts with only the garden, whatever an account had saved`() {
        val bare = mapOf(PlayerHouse.Room.GARDEN to garden)
        assertEquals(bare, PlayerHouse.fixedCells(saved = null))
        assertEquals(bare, cells())
        assertEquals(bare, cells("CHAPEL=1,2", "DINING_ROOM=-", "PVM_ROOM=0,1", "GARDEN=-"), "the garden with the exit portal always stays")
        assertEquals(mapOf(PlayerHouse.Room.GARDEN to (5 to 5)), cells("GARDEN=5,5"), "the garden can move")
    }

    @Test
    fun `a damaged garden entry puts it back in the middle instead of off the map`() {
        listOf("GARDEN=", "GARDEN=9,1", "GARDEN=-1,2", "GARDEN=3", "GARDEN=a,b", "GARDEN", "NOROOM=1,1").forEach {
            assertEquals(garden, cells(it)[PlayerHouse.Room.GARDEN], it)
        }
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
