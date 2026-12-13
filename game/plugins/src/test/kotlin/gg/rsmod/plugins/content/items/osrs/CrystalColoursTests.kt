package gg.rsmod.plugins.content.items.osrs

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics
import gg.rsmod.plugins.content.mechanics.death.ItemRiskValueProvider
import gg.rsmod.plugins.content.mechanics.death.PvpDeathBreakables
import gg.rsmod.plugins.content.mechanics.death.UntradeableDeathProtection
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SPELER-20261210-9/03: an Elven Clan colour is only a look - same item name, stats, charges and death as the standard item. */
class CrystalColoursTests {
    private fun charged(
        id: Int,
        charges: Int,
    ) = Item(id, 1).also { it.attr[ItemAttribute.CHARGES] = charges }

    @Test
    fun `there are 49 coloured items and each is the standard item in the cache and in items yml`() {
        assertEquals(49, CrystalColours.BASE.size, "7 armour colours of 6 items and 7 bow colours")
        assertEquals((Items.CRYSTAL_OF_AMLODD + 1..Items.CRYSTAL_HELM_AMLODD_INACTIVE).toSet(), CrystalColours.BASE.keys)
        val rows = itemRows()
        CrystalColours.BASE.forEach { (coloured, standard) ->
            val def = assertNotNull(DEFINITIONS.getNullable(ItemDef::class.java, coloured), "item $coloured is missing in the cache")
            val base = DEFINITIONS.get(ItemDef::class.java, standard)
            assertEquals(base.name, def.name, "item $coloured")
            assertEquals(base.inventoryMenu.toList(), def.inventoryMenu.toList(), "options of item $coloured")
            assertEquals(base.equipmentMenu.toList(), def.equipmentMenu.toList(), "worn options of item $coloured")
            assertEquals(rows.getValue(standard), rows.getValue(coloured), "stats of item $coloured")
        }
        CrystalColours.Clan.values().forEach { clan ->
            val name = clan.name.lowercase().replaceFirstChar { it.uppercase() }
            assertEquals("Crystal of $name", DEFINITIONS.get(ItemDef::class.java, clan.crystal).name)
        }
    }

    @Test
    fun `a crystal recolours any colour, keeps the charges and does nothing for the same colour`() {
        CrystalColours.Clan.values().forEach { from ->
            CrystalColours.Clan.values().forEach { to ->
                from.items.forEach { (standard, coloured) ->
                    val result = CrystalColours.recolour(charged(coloured, 1234), to)
                    if (from == to) {
                        assertNull(result, "$from on $coloured")
                    } else {
                        assertEquals(to.items.getValue(standard), result?.id, "$from -> $to, item $standard")
                        assertEquals(1234, result?.attr?.get(ItemAttribute.CHARGES))
                    }
                }
            }
        }
        // Only the corrupted bow can be recoloured (OSRS Wiki "Crystal equipment#Recolouring").
        assertNull(CrystalColours.recolour(Item(Items.BOW_OF_FAERDHINEN), CrystalColours.Clan.ITHELL))
        assertNull(CrystalColours.recolour(Item(Items.TWISTED_BOW), CrystalColours.Clan.ITHELL))
    }

    @Test
    fun `charging and running out keep the colour and the armour bonus counts`() {
        CrystalColours.Clan.values().forEach { clan ->
            CrystalEquipment.ARMOUR.forEach { piece ->
                val active = clan.items.getValue(piece.active)
                val inactive = clan.items.getValue(piece.inactive)
                assertEquals(2_500, CrystalEquipment.charges(Item(active)))
                assertEquals(inactive, CrystalEquipment.withCharges(charged(active, 1), 0).id)
                val filled = CrystalEquipment.withCharges(Item(inactive), 100)
                assertEquals(active, filled.id)
                assertEquals(100, CrystalEquipment.charges(filled))
                assertEquals(piece.active, DeadmanCosmetics.base(active))
                assertEquals(CrystalEquipment.revertSeedCount(piece.active), CrystalEquipment.revertSeedCount(active))
                assertEquals(CrystalEquipment.revertSeedCount(piece.active), CrystalEquipment.revertSeedCount(inactive))
            }
            assertTrue(CrystalEquipment.isCrystalBow(clan.bow))
            assertEquals(clan, CrystalColours.bowClan(clan.bow))
        }
        assertNull(CrystalColours.bowClan(Items.BOW_OF_FAERDHINEN))
    }

    @Test
    fun `a PvP death treats a coloured item exactly like the standard one`() {
        val prices = ItemRiskValueProvider { 1_000L }
        CrystalColours.BASE.forEach { (coloured, standard) ->
            assertEquals(PvpDeathBreakables.converts(standard), PvpDeathBreakables.converts(coloured), "item $coloured")
            if (PvpDeathBreakables.converts(standard)) {
                assertEquals(
                    PvpDeathBreakables.killerItems(charged(standard, 500), prices)?.map { it.id to it.amount },
                    PvpDeathBreakables.killerItems(charged(coloured, 500), prices)?.map { it.id to it.amount },
                    "loot of item $coloured",
                )
            }
            listOf(false, true).forEach { deep ->
                assertEquals(
                    UntradeableDeathProtection.fateOf(DEFINITIONS, Item(standard), deep),
                    UntradeableDeathProtection.fateOf(DEFINITIONS, Item(coloured), deep),
                    "fate of item $coloured",
                )
            }
        }
    }

    @Test
    fun `coloured armour without a charge count becomes the inactive piece of the same colour`() {
        CrystalColours.Clan.values().forEach { clan ->
            CrystalEquipment.ARMOUR.forEach { piece ->
                assertEquals(clan.items[piece.inactive], ChargedItems.unchargedFor(clan.items.getValue(piece.active)), "$clan ${piece.active}")
            }
        }
        assertNull(ChargedItems.unchargedFor(Items.BOW_OF_FAERDHINEN_C_ITHELL), "the corrupted bow stays charged permanently")
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        /** id -> its items.yml row without the id and the worn-model number. */
        private fun itemRows(): Map<Int, List<String>> {
            val rows = HashMap<Int, MutableList<String>>()
            var current: MutableList<String>? = null
            File("../../data/cfg/items.yml").forEachLine { line ->
                if (line.startsWith("- id: ")) {
                    current = rows.getOrPut(line.removePrefix("- id: ").trim().toInt()) { mutableListOf() }
                } else if (!line.trim().startsWith("appearance_id:")) {
                    current?.add(line)
                }
            }
            return rows
        }

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
