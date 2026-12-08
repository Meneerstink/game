package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WAPENS-ZONDER-STIJL + CW-BANNER-KLASSE (08-12): every weapon of [WeaponStyleParamTool] carries its 667 weapon class (param 686) and,
 * where listed, its render set (param 644) in the game cache - writing the params again changes nothing - and items.yml has the same
 * weapon_type (the server half). The Castle Wars Saradomin/Zamorak banners 25755/25756 = the 667 flag class 14 with render set 131.
 */
class WeaponStyleParamToolTests {
    @Test fun `every listed weapon holds its class and render params in the cache`() {
        val cache = CacheLibrary(File("../data/cache").path)
        try {
            WeaponStyleParamTool.CLASSES.keys.forEach { id ->
                val bytes = cache.data(19, id ushr 8, id and 0xFF) ?: error("item $id missing")
                val again = ItemDefCodec.cloneWithOverrides(bytes, emptyMap(), intParams = WeaponStyleParamTool.params(id))
                assertTrue(again.contentEquals(bytes), "item $id lacks ${WeaponStyleParamTool.params(id)}")
            }
        } finally {
            cache.close()
        }
    }

    @Test fun `the castle wars banners fight as the 667 banner class`() {
        assertEquals(mapOf(686 to 14, 644 to 131), WeaponStyleParamTool.params(25755))
        assertEquals(mapOf(686 to 14, 644 to 131), WeaponStyleParamTool.params(25756))
        val yml = File("../data/cfg/items.yml").readLines()
        for (id in listOf(25755, 25756)) {
            val start = yml.indexOf("- id: $id")
            assertTrue(start >= 0, "items.yml has $id")
            val block = yml.drop(start + 1).takeWhile { !it.startsWith("- id:") }
            assertTrue(block.any { it.trim() == "weapon_type: 14" }, "items.yml $id weapon_type 14")
        }
    }
}
