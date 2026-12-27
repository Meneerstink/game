package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261227-3: the mounted glory has its own minimap icon in the house. */
class PohMinimapIconToolTests {
    @Test
    fun `the glory icon is a 15x15 sprite like Jagex's icons and its element and marker point at it`() {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val ring = FeroxMapSpriteProbeTool.decodeSprites(library.data(8, 1304, 0)!!).single()
            val glory = FeroxMapSpriteProbeTool.decodeSprites(PohMinimapIconTool.glorySprite()).single()
            assertEquals(ring.w to ring.h, glory.w to glory.h)
            assertEquals(ring.argb.map { it ushr 24 != 0 }, glory.argb.map { it ushr 24 != 0 }, "the same round disc")
            assertTrue(0xD060F0 in glory.argb.map { it and 0xFFFFFF }, "the dragonstone")
            val element = PohMinimapIconTool.withSprite(PohMinimapIconTool.fixedElement(library.data(2, 36, 575)!!), PohMinimapIconTool.GLORY_SPRITE)
            assertEquals(PohMinimapIconTool.GLORY_SPRITE, ((element[1].toInt() and 0xFF) shl 8) or (element[2].toInt() and 0xFF))
            val marker = PohMinimapIconTool.withMapElement(library.data(16, 2752 ushr 8, 2752 and 0xFF)!!, 575, PohMinimapIconTool.GLORY_ELEMENT)
            assertEquals(PohMinimapIconTool.GLORY_ELEMENT, Rev667LocType.decode(PohMinimapIconTool.GLORY_MARKER, marker).let { marker.indexOf(107.toByte()).let { at -> ((marker[at + 1].toInt() and 0xFF) shl 8) or (marker[at + 2].toInt() and 0xFF) } })
        } finally {
            library.close()
        }
    }
}
