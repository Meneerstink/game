package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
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

    /** GEAR-TRACE 03 (23-12): Light ballista, Eye of Ayak and the blazing bulwark have a special, so the client must show the bar. */
    @Test fun `the imported weapons with a special show the special bar`() {
        for (id in listOf(25840, 26021, 26025)) assertEquals(1, WeaponStyleParamTool.params(id)[687], "item $id")
        for (id in listOf(26022, 26023, 26024)) assertEquals(null, WeaponStyleParamTool.params(id)[687], "item $id has no special")
    }

    /** Every wielded weapon above the 667 item range (imported) with a weapon_type in items.yml has a combat style set in the client. */
    @Test fun `no imported weapon is left without a style set`() {
        val cache = CacheLibrary(File("../data/cache").path)
        val missing = ArrayList<String>()
        try {
            val definitions = DefinitionSet()
            definitions.load(cache, ItemDef::class.java)
            @Suppress("UNCHECKED_CAST")
            val items = definitions.getAll(ItemDef::class.java) as Map<Int, ItemDef>
            var id = -1
            var slot = -1
            File("../data/cfg/items.yml").forEachLine { line ->
                when {
                    line.startsWith("- id: ") -> { id = line.removePrefix("- id: ").trim().toInt(); slot = -1 }
                    line.startsWith("    equip_slot: ") -> slot = line.substringAfter(": ").trim().toInt()
                    line.startsWith("    weapon_type: ") && slot == 3 && id > 22300 && line.substringAfter(": ").trim().toInt() > 0 -> {
                        if (items[id]?.params?.containsKey(686) != true) missing += "$id"
                    }
                }
            }
        } finally {
            cache.close()
        }
        assertEquals(emptyList(), missing)
    }
}
