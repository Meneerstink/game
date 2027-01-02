package gg.rsmod.plugins.content.magic

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.service.game.ItemMetadataService
import gg.rsmod.game.service.game.OsrsItemValues
import gg.rsmod.plugins.content.magic.alchemy.Alchemy
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20270102-23: items the 667 cache values differently pay the OSRS high alchemy. */
class AlchOsrsValueTests {
    @Test
    fun `alchemy pays the OSRS value`() {
        val definitions = DefinitionSet()
        definitions.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        val world = mockk<World>()
        every { world.definitions } returns definitions
        ItemMetadataService().init(mockk(), world, ServerProperties().loadMap(mapOf("path" to "../../data/cfg/items.yml")))
        fun high(id: Int) = Alchemy.coins(definitions.get(ItemDef::class.java, id), highAlchemy = true)
        assertEquals(120_000, high(6571), "uncut onyx")
        assertEquals(120_000, high(6573), "onyx")
        assertEquals(150_000, high(3204), "dragon halberd")
        assertEquals(38_400, high(3202), "rune halberd")
        assertEquals(72_000, high(4151), "abyssal whip, already the same")
        OsrsItemValues.VALUES.forEach { (id, value) -> assertEquals(value, definitions.get(ItemDef::class.java, id).cost, "item $id") }
    }
}
