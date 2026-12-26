package gg.rsmod.plugins.content.mechanics.moderation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.service.game.ItemMetadataService
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.potion.Potion
import gg.rsmod.plugins.content.items.potion.RemovedPotions
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import it.unimi.dsi.fastutil.bytes.Byte2ByteOpenHashMap
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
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
        assertEquals(emptyList(), gear.filter { it !in ids && !RemovedItems.blocksSpawn(definitions.get(ItemDef::class.java, it)) && !AdminItems.isBroken(definitions.get(ItemDef::class.java, it)) }.map { name(it) })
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
    fun `every item imported from OSRS is in the list unless the owner had it removed`() {
        val ids = AdminItems.entries(definitions).map { it.id }.toSet()
        val imported = (AdminItems.FIRST_OSRS_ID until definitions.getCount(ItemDef::class.java)).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }
            .filter { it.name.isNotBlank() && !it.name.equals("null", ignoreCase = true) && !it.noted && !it.isPlaceholder }
        val left = imported.filter { it.id !in ids }
        println("ADMINTOOL imported ${imported.size}, in the list ${imported.count { it.id in ids }}, left out: ${left.map { name(it.id) }}")
        assertTrue(imported.size > 1_000, "only ${imported.size} imported items")
        assertEquals(emptyList(), left.filter { !RemovedItems.blocksSpawn(it) && it.id !in RemovedPotions.itemIds && !AdminItems.isBroken(it) && !AdminItems.isUnwearable(it) }.map { name(it.id) })
    }

    @Test
    fun `owner 26-12 broken gear and gear that cannot be worn are not in the list, food and good gear are`() {
        val all = AdminItems.entries(definitions).map { it.id }.toSet()
        // Chaotic rapier (broken), Ahrim's hood 0, Broken pickaxe, Eclipse moon helm (broken), a whip without a slot, a "Picture".
        assertEquals(emptyList(), listOf(18350, 4860, 468, 23110, 14661, 15601).filter { it in all }.map { name(it) })
        assertTrue(listOf(Items.ABYSSAL_WHIP, Items.DRAGON_SCIMITAR, 4708, Items.SHARK, Items.SUPER_RESTORE_4, Items.DEATH_RUNE).all { it in all })
        val left = (0 until definitions.getCount(ItemDef::class.java)).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }
            .filter { AdminItems.spawnable(it) && it.id !in all }
        println("ADMINTOOL broken or not wearable ${left.size}, OSRS ones: " +
            left.filter { it.id >= AdminItems.FIRST_OSRS_ID }.map { "${it.id} ${it.name}" })
    }

    @Test
    fun `low level OSRS gear and worn down copies are hidden, the good gear is not`() {
        val all = AdminItems.entries(definitions)
        val names = all.associate { it.id to definitions.get(ItemDef::class.java, it.id).name.lowercase() }
        fun low(name: String) = all.filter { names[it.id] == name }.also { assertTrue(it.isNotEmpty(), name) }
        for (category in AdminItems.Category.values()) for (osrs in listOf(true, false)) {
            val part = all.filter { it.category == category && it.osrs == osrs }
            println("ADMINTOOL group ${if (osrs) "OSRS" else "667"} $category ${part.count { !it.low }} (+${part.count { it.low }} low): " +
                part.filter { !it.low }.map { names[it.id] }.distinct().let { l -> if (category == AdminItems.Category.OTHER) l.take(400) else l.shuffled(java.util.Random(1)).take(12) })
        }
        listOf("adamant javelin", "adamant javelin tips", "adamant defender (l)", "adamant platebody (h1)", "ahrim's staff 50", "abyssal dagger (p)")
            .forEach { name -> assertEquals(emptyList(), low(name).filter { !it.low }, name) }
        listOf("twisted bow", "abyssal dagger", "abyssal dagger (p++)", "ahrim's staff", "torva platebody", "osmumten's fang", "scythe of vitur",
            "dragon javelin", "amulet of torture", "primordial boots", "infernal cape", "ancestral hat", "zaryte crossbow", "abyssal whip")
            .forEach { name -> assertTrue(low(name).any { !it.low }, name) }
        val shown = all.filter { it.osrs && !it.low }
        println("ADMINTOOL shown: OSRS ${shown.size} of ${all.count { it.osrs }}, 667 ${all.count { !it.osrs && !it.low }} of ${all.count { !it.osrs }}")
        fun group(name: String) = all.first { names[it.id] == name }.category
        assertEquals(AdminItems.Category.TELEPORTS, group("varrock teleport"))
        assertEquals(AdminItems.Category.CLUES, group("clue scroll (elite)"))
        assertEquals(AdminItems.Category.MATERIALS, group("iron bar"))
        assertEquals(AdminItems.Category.TOOLS, group("hammer"))
        val kits = all.filter { it.category == AdminItems.Category.KITS && it.osrs }
        assertEquals(emptyList(), all.filter { names[it.id]!!.contains("ornament kit") && it !in kits && it.osrs }.map { names[it.id] })
        assertTrue(kits.none { it.low } && kits.isNotEmpty())
        println("ADMINTOOL hidden OSRS: " + all.filter { it.osrs && it.low }.map { names[it.id] }.distinct().joinToString("; "))
        println("ADMINTOOL shown OSRS gear: " + shown.filter { it.category <= AdminItems.Category.BOOTS }.map { names[it.id] }.distinct().joinToString("; "))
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
                inventoryMenu[1] = "Wield"
                if (level > 0) skillReqs = Byte2ByteOpenHashMap().also { it[Skills.ATTACK.toByte()] = level.toByte() }
                bonus.forEachIndexed { i, b -> bonuses[i] = b }
            },
        )!!
        assertTrue(gear(Items.RUNE_SCIMITAR, "Rune scimitar", EquipmentType.WEAPON, 40, 7, 45).low)
        assertTrue(gear(Items.IRON_SCIMITAR, "Iron scimitar", EquipmentType.WEAPON, 0, 2, 10).low)
        val whip = gear(Items.ABYSSAL_WHIP, "Abyssal whip", EquipmentType.WEAPON, 70, 0, 82)
        assertFalse(whip.low)
        assertEquals(AdminItems.Category.MELEE, whip.category)
        assertFalse(gear(AdminItems.FIRST_OSRS_ID + 5, "New bow", EquipmentType.WEAPON, 0, 0, 0, 0, 0, 20).low)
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
        val definitions = DefinitionSet().also { set ->
            set.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            // Equipment slots, levels and bonuses come from items.yml at boot, not from the cache.
            val world = mockk<World>()
            every { world.definitions } returns set
            ItemMetadataService().init(mockk(), world, ServerProperties().loadMap(mapOf("path" to "../../data/cfg/items.yml")))
        }
    }
}
