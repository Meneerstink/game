package gg.rsmod.plugins.content.mechanics.moderation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.potion.Potion
import gg.rsmod.plugins.content.items.potion.RemovedPotions
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import it.unimi.dsi.fastutil.bytes.Byte2ByteOpenHashMap
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ADMINTOOL-2512 (owner 25-12 'elke item kunnen spawnen die wij in game hebben'). */
class AdminItemsTests {
    @Test
    fun `the list has all OSRS test gear, food and potions and nothing the game removed`() {
        val ids = AdminItems.entries(definitions).map { it.id }.toSet()
        assertTrue(ids.size > 5_000, "only ${ids.size} items")
        val gear = Paths.get("..", "..", "data", "cfg", "osrs_gear_testlist.txt").toFile().readLines()
            .mapNotNull { Regex("^item (\\d+) ").find(it)?.groupValues?.get(1)?.toInt() }
        assertTrue(gear.size > 300)
        assertEquals(emptyList(), gear.filter { it !in ids && !RemovedItems.blocksSpawn(definitions.get(ItemDef::class.java, it)) }.map { name(it) })
        assertEquals(emptyList(), Food.values().map { it.item }.filter { it !in ids && AdminItems.spawnable(definitions.get(ItemDef::class.java, it)) }.map { name(it) })
        assertEquals(emptyList(), Potion.values().map { it.item }.filter { it !in ids && it !in RemovedPotions.itemIds && !unspawnable(it) }.map { name(it) })
        assertTrue(ids.none { RemovedItems.blocksSpawn(definitions.get(ItemDef::class.java, it)) || definitions.get(ItemDef::class.java, it).noted })
        assertFalse(Items.PERNIX_COWL in ids)
        val categories = AdminItems.entries(definitions).associate { it.id to it.category }
        assertEquals(AdminItems.Category.FOOD, categories[Items.SHARK])
        assertEquals(AdminItems.Category.POTIONS, categories[Items.SUPER_RESTORE_4])
        assertEquals(AdminItems.Category.RUNES, categories[Items.DEATH_RUNE])
    }

    @Test
    fun `the hud lines carry every id once and stay short enough for the client`() {
        val entries = AdminItems.entries(definitions)
        val read = mutableListOf<Int>()
        for (line in AdminItems.lines(entries)) {
            assertTrue(line.length <= 235, "${line.length}: $line")
            var id = 0
            line.split('|')[2].split(',').forEach { id += it.toInt(36); read += id }
        }
        assertEquals(entries.map { it.id }.sorted(), read.sorted())
    }

    @Test
    fun `gear below level 60 is low level, high level and OSRS gear is not`() {
        fun gear(id: Int, name: String, slot: EquipmentType, level: Int, vararg bonus: Int) = AdminItems.entry(
            ItemDef(id).apply {
                this.name = name
                equipSlot = slot.id
                if (level > 0) skillReqs = Byte2ByteOpenHashMap().also { it[Skills.ATTACK.toByte()] = level.toByte() }
                bonus.forEachIndexed { i, b -> bonuses[i] = b }
            },
        )!!
        assertTrue(gear(Items.RUNE_SCIMITAR, "Rune scimitar", EquipmentType.WEAPON, 40, 7, 45).low)
        assertTrue(gear(Items.IRON_SCIMITAR, "Iron scimitar", EquipmentType.WEAPON, 0, 2, 10).low)
        val whip = gear(Items.ABYSSAL_WHIP, "Abyssal whip", EquipmentType.WEAPON, 70, 0, 82)
        assertFalse(whip.low)
        assertEquals(AdminItems.Category.MELEE, whip.category)
        assertFalse(gear(AdminItems.FIRST_OSRS_ID + 5, "New bow", EquipmentType.WEAPON, 1, 0, 0, 0, 0, 20).low)
        assertEquals(AdminItems.Category.RANGED, gear(AdminItems.FIRST_OSRS_ID + 5, "New bow", EquipmentType.WEAPON, 1, 0, 0, 0, 0, 20).category)
    }

    @Test
    fun `fully charged fills what an item can hold and leaves the rest alone`() {
        assertTrue(AdminItems.charged(Item(Items.ABYSSAL_WHIP)).attr.isEmpty())
        assertEquals(11_000, AdminItems.charged(Item(Items.TOXIC_STAFF_UNCHARGED)).attr[ItemAttribute.CHARGES])
        assertEquals(50, AdminItems.charged(Item(Items.DRAGONFIRE_SHIELD)).attr[ItemAttribute.CHARGES])
        assertNotNull(AdminItems.charged(Item(Items.CRAWS_BOW_U)).attr[ItemAttribute.CHARGES])
        AdminItems.entries(definitions).forEach { AdminItems.charged(Item(it.id)) }
        assertNull(AdminItems.entry(ItemDef(1).apply { name = "null" }))
    }

    private fun unspawnable(id: Int) = !AdminItems.spawnable(definitions.get(ItemDef::class.java, id))

    private fun name(id: Int) = "$id ${definitions.getNullable(ItemDef::class.java, id)?.name}"

    private companion object {
        val definitions = DefinitionSet().also { it.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())) }
    }
}
