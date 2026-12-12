package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * RCV-011 home minimap floors, roster-wide over every modern overlay definition: the importer's overlay match keeps
 * whether the floor has a minimap colour, picks an identical local definition whenever one exists, and sends the
 * Ferox path overlays to the local definitions that draw them.
 */
class FeroxFloorMatchTests {
    @Test
    fun `overlay match keeps minimap colour for every modern overlay`() {
        val modernOverlays = ModernCacheReader(File(FeroxImportTool.MODERN_CACHE)).use { it.files(2, 4) }.mapValues { ModernFloorDefs.decodeOverlay(it.value) }
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        try {
            val locals = FeroxImportTool.decodeLocalFloors(library, Rev667RegionProbeTool.OVERLAY_GROUP) { Rev667FloorCodec.decodeOverlay(it) }
            modernOverlays.forEach { (id, def) ->
                val best = locals.getValue(FeroxImportTool.bestOverlay(def, locals))
                assertEquals(def.secondaryRgb == -1, best.blendRgb == -1, "modern overlay $id minimap colour presence")
                if (locals.values.any { FeroxImportTool.overlayScore(def, it) == 0L }) {
                    assertEquals(0L, FeroxImportTool.overlayScore(def, best), "modern overlay $id has an identical local definition")
                }
            }
            val ferox = listOf(41, 54, 60, 99, 160).associateWith { FeroxImportTool.bestOverlay(modernOverlays.getValue(it), locals) }
            // 99: local 45 is now identical (score 0: rgb 16711935, no texture, minimap 2236962); 58 (score 76) was the nearest on 13-09.
            assertEquals(mapOf(41 to 41, 54 to 54, 60 to 60, 99 to 45, 160 to 160), ferox)
        } finally {
            library.close()
        }
    }

    /**
     * SPELER-20261210-6: modern underlay 144 (404040, rock ground) became local 103, the same colour with an ornamental floor-tile
     * texture, because the lowest id won the tie. Whenever the local floor with the same id has the same colour, that one is used.
     */
    @Test
    fun `underlay match keeps the same floor id when its colour is identical`() {
        val modern = ModernCacheReader(File(FeroxImportTool.MODERN_CACHE)).use { it.files(2, 1) }.mapValues { ModernFloorDefs.decodeUnderlay(it.value).rgb }
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        try {
            val locals = FeroxImportTool.decodeLocalFloors(library, Rev667RegionProbeTool.UNDERLAY_GROUP) { Rev667FloorCodec.decodeUnderlay(it).rgb }
            val sameFloor = modern.filter { (id, rgb) -> locals[id] == rgb }
            sameFloor.forEach { (id, rgb) -> assertEquals(id, FeroxImportTool.bestUnderlay(id, rgb, locals), "modern underlay $id") }
            assertEquals(setOf(144, 63, 49, 62, 71, 53, 145, 64), setOf(144, 63, 49, 62, 71, 53, 145, 64).intersect(sameFloor.keys), "the Ferox grounds")
        } finally {
            library.close()
        }
    }
}
