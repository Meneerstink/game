package gg.rsmod.plugins.content.starter

import com.google.gson.JsonParser
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.Tile
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class NigelSpawnTests {
    @Test
    fun `Nigel spawns on the tile south of the Lumbridge gravestone`() {
        val edits = File(RspsPaths.data("world_edits.json")).reader().use { JsonParser().parse(it).asJsonObject }
        val nigel = edits.getAsJsonArray("edits").map { it.asJsonObject }.single {
            it["op"].asString == "npc_spawn" && it["id"].asInt == 15316
        }
        assertEquals(Tile(3245, 3199, 0), Tile(nigel["x"].asInt, nigel["z"].asInt, nigel["level"].asInt))
    }
}
