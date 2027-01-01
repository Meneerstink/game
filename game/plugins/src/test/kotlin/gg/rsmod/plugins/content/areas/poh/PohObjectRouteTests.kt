package gg.rsmod.plugins.content.areas.poh

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Owner 2026-09-24: "poh alle objecten werken niet". The house placed locs whose cache options had no route (spirit tree Talk-to /
 * Inspect / Guide, lectern and infernal chart Study), so every click there said "Nothing interesting happens". This guard reads the
 * real options of every loc [PlayerHouse] places and demands a known route for each; a new house object fails here until it has one.
 */
class PohObjectRouteTests {
    /** loc -> (option -> the source file that binds it). */
    private val routes: Map<Int, Map<String, String>> =
        mapOf(
            13199 to mapOf("pray" to "player_house.plugin.kts"),
            // SPELER-20261220-7: VarrockPortalToggleTool adds op2 "Toggle" (bound as option 2 in player_house.plugin.kts).
            13629 to mapOf("enter" to "player_house.plugin.kts", "toggle" to "player_house.plugin.kts"),
            13631 to mapOf("enter" to "player_house.plugin.kts"),
            13632 to mapOf("enter" to "player_house.plugin.kts"),
            13405 to mapOf("enter" to "player_house.plugin.kts"),
            PlayerHouse.POOL to mapOf("drink" to "player_house.plugin.kts"),
            13523 to mapOf("rub" to "player_house.plugin.kts"),
            PlayerHouse.NEXUS to mapOf(
                "teleport" to "poh_furniture.plugin.kts", "teleport menu" to "poh_furniture.plugin.kts",
                // PohObjectOptionTool gave the cache nexus OSRS op3 "Configuration" (PohNexusLeftClick.OPTION).
                "configuration" to "poh_furniture.plugin.kts",
            ),
            13715 to mapOf("repair" to "poh_furniture.plugin.kts"),
            PlayerHouse.JEWELLERY_BOX to listOf("teleport menu", JewelleryBoxRecent.OPTION.lowercase())
                .associateWith { "poh_furniture.plugin.kts" },
            // A22: the cache gained these options together with the Wilderness/house handlers.
            14826 to listOf("activate", "teleport to destination", "set destination")
                .associateWith { "wilderness_obelisk.plugin.kts" },
            PlayerHouse.SPIRITUAL_FAIRY_TREE to
                mapOf(
                    "tree" to "poh_furniture.plugin.kts",
                    "ring-zanaris" to "poh_furniture.plugin.kts",
                    "ring-configure" to "poh_furniture.plugin.kts",
                    "ring-last-destination" to "poh_furniture.plugin.kts",
                ),
            PlayerHouse.TABLE_SPACE to mapOf("build" to "poh_build.plugin.kts"),
            PlayerHouse.BELL_PULL to mapOf("ring" to "poh_build.plugin.kts", "remove" to "poh_build.plugin.kts"),
            PlayerHouse.THEME_SPACE to mapOf("build" to "poh_build.plugin.kts"),
        ) + PlayerHouse.GardenTheme.values().associate { it.theme to mapOf("remove" to "poh_build.plugin.kts") } + PlayerHouse.OCCULT_ALTAR_VARIANTS.associateWith { OCCULT } +
            PohBuild.DINING_TABLES.associate { it.obj to mapOf("remove" to "poh_build.plugin.kts") }

    private val OCCULT_CHILDREN
        get() = DEFINITIONS.get(ObjectDef::class.java, PlayerHouse.OCCULT_ALTAR).transforms.orEmpty().filter { it >= 0 }.toSet()

    /** The Altar of the Occult variants: Venerate and the two other spellbooks. */
    private val OCCULT
        get() = listOf("venerate", "standard", "ancient", "lunar").associateWith { "poh_furniture.plugin.kts" }

    @Test
    fun `every option of every loc the house places has a route`() {
        val missing = mutableListOf<String>()
        // A multiloc (the Altar of the Occult) shows its variants' menus, so those are checked instead of the empty base.
        val shown = PlayerHouse.PLACED_OBJECTS.flatMap { id -> DEFINITIONS.get(ObjectDef::class.java, id).transforms?.filter { it >= 0 }?.distinct() ?: listOf(id) }
        // SPELER-20261220-6 (JewelleryBoxLastTool): the box is a multiloc whose children name the last destination on op3. A click
        // on a child arrives as the base box's own slot, so a child is routed by the base: op2 Teleport Menu, op3 Last-destination.
        // SPELER-20261225-2 (PohNexusLeftClickTool): the portal nexus the same way, its children name the left-click teleport on op1.
        val baseOf =
            listOf(PlayerHouse.JEWELLERY_BOX, PlayerHouse.NEXUS).flatMap { base ->
                DEFINITIONS.get(ObjectDef::class.java, base).transforms.orEmpty().filter { it >= 0 }.map { it to base }
            }.toMap()
        // 13199 stood only in the fixed chapel, which no house has since HUIS-LEEG-3112; the altars a player builds are 13179..13197.
        assertEquals(setOf(PlayerHouse.Room.GARDEN), PlayerHouse.fixedCells(null).keys)
        shown.filter { it != PlayerHouse.ALTAR }.forEach { id ->
            val def = DEFINITIONS.get(ObjectDef::class.java, id)
            def.options.forEachIndexed { slot, option ->
                if (option.isNullOrBlank() || option.lowercase() == "examine") return@forEachIndexed
                // HUIS-LEEG-3112: Remove on a piece a player can build is [PohConstruct.override]'s.
                // A lit altar or burner and a directed portal are pieces too; a multiloc child is removed as its base, on the same slot.
                val piece = baseOf[id] ?: if (id in OCCULT_CHILDREN) PlayerHouse.OCCULT_ALTAR else id
                val sameSlot = DEFINITIONS.get(ObjectDef::class.java, piece).options.getOrNull(slot).equals("remove", true)
                val removable = piece in PohFurniture.PIECE_IDS || piece in PohFurnitureUse.PORTALS || piece in PohRoomExtras.LIT_PIECES
                if (option.equals("remove", true) && sameSlot && removable) return@forEachIndexed
                val routed =
                    if (id in baseOf) {
                        val base = baseOf.getValue(id)
                        val baseOption = DEFINITIONS.get(ObjectDef::class.java, base).options.getOrNull(slot)
                        baseOption != null && routes.getValue(base).containsKey(baseOption.lowercase())
                    } else {
                        routes[id]?.containsKey(option.lowercase()) == true
                    }
                if (!routed) missing += "$id ${def.name}: $option"
            }
        }
        assertEquals(emptyList(), missing, "house locs with an unrouted option")
    }

    @Test
    fun `the listed routes exist in their files`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content")
        val files = root.walkTopDown().filter { it.isFile }.associateBy { it.name }
        routes.values.flatMap { it.values }.toSet().forEach { name -> assertTrue(files.containsKey(name), "$name missing") }
        val furniture = files.getValue("poh_furniture.plugin.kts").readText()
        val obelisk = files.getValue("wilderness_obelisk.plugin.kts").readText()
        routes.getValue(14826).keys.forEach { option ->
            assertTrue("on_obj_option(obeliskID, option = \"$option\")" in obelisk, "house obelisk: $option")
        }
        listOf("tree", "ring-configure", "ring-zanaris", "ring-last-destination").forEach {
            assertTrue("on_obj_option(obj = PlayerHouse.SPIRITUAL_FAIRY_TREE, option = \"$it\")" in furniture, it)
        }
    }

    /**
     * 30-12: the scratching post space lay under the 2x2 habitat space, so a turned menagerie lost that habitat in building mode.
     * The menagerie template (667 map 29,79 chunk 7,2, the same in every style) has these spaces: loc to its corner tile and rotation.
     */
    @Test
    fun `the spaces added to the menagerie stand free of the spaces it has`() {
        fun tiles(
            loc: Int,
            x: Int,
            z: Int,
            rot: Int,
        ): Set<Pair<Int, Int>> {
            val def = DEFINITIONS.get(ObjectDef::class.java, loc)
            val (w, l) = if (rot and 1 == 1) def.length to def.width else def.width to def.length
            return (x until x + w).flatMap { a -> (z until z + l).map { a to it } }.toSet()
        }
        val own = listOf(listOf(44907, 6, 6, 0), listOf(44908, 1, 5, 0), listOf(44909, 1, 1, 2), listOf(44910, 5, 1, 3), listOf(44911, 5, 5, 1))
        val taken = own.flatMap { (loc, x, z, rot) -> tiles(loc, x, z, rot) }.toMutableList()
        assertEquals(17, taken.toSet().size, "four spaces of 2x2 and the obelisk")
        PohRooms.EXTRA_SPOTS.getValue(PohRooms.RoomType.MENAGERIE).forEach { spot ->
            val pieces = PohFurniture.hotspotOf(spot.loc)!!.decos.filterNotNull().flatMap { it.objs.toList() }
            (pieces + spot.loc).flatMap { tiles(it, spot.x, spot.z, spot.rot) }.toSet().forEach { tile ->
                assertTrue(tile !in taken, "${spot.loc} on $tile")
                assertTrue(tile.first in 0..7 && tile.second in 0..7, "${spot.loc} stays in the room")
                taken += tile
            }
        }
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
