package gg.rsmod.plugins.content.items

import com.displee.cache.CacheLibrary
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.tools.importer.WornAppearanceRankTool
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import org.junit.AfterClass
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Owner 2026-12-27 "kan ze niet dragen": the Christmas ghost outfit had Wear in the cache but no equipment in items.yml. */
class ChristmasGhostOutfitTests {
    @Test
    fun `the Christmas ghost outfit can be worn and shows its own models`() {
        val slots =
            mapOf(
                Items.CHRISTMAS_GHOST_HOOD to EquipmentType.HEAD,
                Items.CHRISTMAS_GHOST_TOP to EquipmentType.CHEST,
                Items.CHRISTMAS_GHOST_TOP_15424 to EquipmentType.CHEST,
                Items.CHRISTMAS_GHOST_BOTTOMS to EquipmentType.LEGS,
            )
        slots.forEach { (id, slot) ->
            val equipment = YML.getValue(id).path("equipment")
            assertEquals(slot.id, equipment.path("equip_slot").asInt(-1), "slot of $id")
            val rank = WornAppearanceRankTool.rank(STORE, id)
            assertTrue(rank.targetQualifies, "$id must have worn models")
            assertEquals(rank.rank, equipment.path("appearance_id").asInt(), "appearance_id of $id")
        }
    }

    companion object {
        private lateinit var STORE: CacheLibrary
        private lateinit var YML: Map<Int, JsonNode>

        @BeforeClass
        @JvmStatic
        fun load() {
            STORE = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            val root = ObjectMapper(YAMLFactory()).readTree(Paths.get("..", "..", "data", "cfg", "items.yml").toFile())
            YML = root.associateBy { it.path("id").asInt() }
        }

        @AfterClass
        @JvmStatic
        fun close() {
            STORE.close()
        }
    }
}
