package gg.rsmod.plugins.content.mechanics.moderation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.service.game.ItemMetadataService
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.cox.CoxRoom
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.potion.Potion
import gg.rsmod.plugins.content.items.potion.RemovedPotions
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemSorting.Category
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.UniquePet
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import java.io.File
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
        assertEquals(emptyList(), gear.filter { it !in ids && "(l)" !in name(it) && !RemovedItems.blocksSpawn(definitions.get(ItemDef::class.java, it)) && !AdminItems.isBroken(definitions.get(ItemDef::class.java, it)) && !AdminItems.isDead(definitions.get(ItemDef::class.java, it)) }.map { name(it) })
        // Owner 1-1 "er staan 2 buckets of water": a second Cabbage of a quest is hidden, the real one is there.
        val listed = ids.mapTo(HashSet()) { name(it).substringAfter(" ").lowercase() }
        assertEquals(emptyList(), Food.values().map { it.item }.filter { it !in ids && name(it).substringAfter(" ").lowercase() !in listed && AdminItems.spawnable(definitions.get(ItemDef::class.java, it)) }.map { name(it) })
        assertEquals(emptyList(), Potion.values().map { it.item }.filter { it !in ids && it !in RemovedPotions.itemIds && name(it).substringAfter(" ").lowercase() !in listed && !unspawnable(it) }.map { name(it) })
        assertTrue(ids.none { RemovedItems.blocksSpawn(definitions.get(ItemDef::class.java, it)) || definitions.get(ItemDef::class.java, it).noted })
        assertFalse(Items.PERNIX_COWL in ids)
        val categories = AdminItems.entries(definitions).associate { it.id to it.category }
        assertEquals(Category.FOOD, categories[Items.SHARK])
        assertEquals(Category.POTIONS, categories[Items.SUPER_RESTORE_4])
        assertEquals(Category.RUNES, categories[Items.DEATH_RUNE])
    }

    @Test
    fun `every item imported from OSRS is in the list unless the owner had it removed`() {
        val ids = AdminItems.entries(definitions).map { it.id }.toSet()
        val imported = (AdminItems.FIRST_OSRS_ID until definitions.getCount(ItemDef::class.java)).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }
            .filter { it.name.isNotBlank() && !it.name.equals("null", ignoreCase = true) && !it.noted && !it.isPlaceholder }
        val left = imported.filter { it.id !in ids }
        println("ADMINTOOL imported ${imported.size}, in the list ${imported.count { it.id in ids }}, left out: ${left.map { name(it.id) }}")
        assertTrue(imported.size > 1_000, "only ${imported.size} imported items")
        assertEquals(emptyList(), left.filter { !RemovedItems.blocksSpawn(it) && it.id !in RemovedPotions.itemIds && !AdminItems.isBroken(it) && !AdminItems.isUnwearable(it) && !AdminItems.isDead(it) && !AdminItems.isSecondSigil(it) && "(l)" !in it.name }.map { name(it.id) })
        // SPELER-20270101-10: every sigil that is in the game stands there once, the one you can attune.
        val sigils = gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.values()
        assertEquals(sigils.filter { it.enabled }.map { it.unattunedId }.toSet(), ids.intersect(sigils.flatMap { listOf(it.attunedId, it.unattunedId) }.toSet()))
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
    fun `owner 27-12 melee, ranged and magic apart, every kind its own button, 667 and OSRS`() {
        val all = AdminItems.entries(definitions).filter { !it.searchOnly }
        fun category(name: String, osrs: Boolean) = all.filter { it.osrs == osrs && plain(it.id) == name }.map { it.category }.toSet()
        val wanted = listOf(
            Triple("dragon scimitar", false, Category.SWORDS), Triple("armadyl godsword", false, Category.TWO_HANDED), Triple("abyssal whip", false, Category.WHIPS),
            Triple("dragon claws", false, Category.DAGGERS), Triple("dragon halberd", false, Category.SPEARS), Triple("granite maul", false, Category.MACES),
            Triple("dharok's greataxe", false, Category.AXES), Triple("dharok's platebody", false, Category.MELEE_BODY), Triple("dragon defender", false, Category.MELEE_SHIELD),
            Triple("amulet of strength", false, Category.MELEE_NECK), Triple("berserker ring", false, Category.MELEE_RING), Triple("primordial boots", true, Category.MELEE_BOOTS),
            Triple("magic shortbow", false, Category.BOWS), Triple("twisted bow", true, Category.BOWS), Triple("rune crossbow", false, Category.CROSSBOWS),
            Triple("armadyl crossbow", true, Category.CROSSBOWS), Triple("toxic blowpipe", true, Category.THROWN), Triple("black d'hide body", false, Category.RANGED_BODY),
            Triple("black d'hide chaps", false, Category.RANGED_LEGS), Triple("black d'hide vambraces", false, Category.RANGED_GLOVES), Triple("pegasian boots", true, Category.RANGED_BOOTS),
            Triple("necklace of anguish", true, Category.RANGED_NECK), Triple("dragon arrow", false, Category.ARROWS), Triple("runite bolts", false, Category.BOLTS),
            Triple("ahrim's staff", false, Category.STAFFS), Triple("kodai wand", true, Category.WANDS), Triple("mystic hat", false, Category.MAGIC_HEAD),
            Triple("mystic robe top", false, Category.MAGIC_BODY), Triple("mystic robe bottom", false, Category.MAGIC_LEGS), Triple("ancestral robe bottom", true, Category.MAGIC_LEGS),
            Triple("infinity boots", false, Category.MAGIC_BOOTS), Triple("mages' book", false, Category.BOOKS), Triple("tome of fire", true, Category.BOOKS),
            Triple("occult necklace", true, Category.MAGIC_NECK), Triple("vanguard body", false, Category.MELEE_BODY), Triple("trickster robe", false, Category.RANGED_BODY),
            Triple("amulet of fury", false, Category.ALL_NECK), Triple("barrows gloves", false, Category.ALL_GLOVES), Triple("santa hat", false, Category.COSMETIC_HEAD),
            Triple("varrock teleport", false, Category.TELEPORTS), Triple("shark", false, Category.FOOD),
        )
        assertEquals(emptyList(), wanted.filter { (name, osrs, to) -> category(name, osrs) != setOf(to) }.map { (name, osrs, to) -> "$name $osrs is ${category(name, osrs)}, not $to" })
        // Tools, ore and quest things have no button; the search still finds them.
        val searched = AdminItems.entries(definitions).filter { it.searchOnly }.map { plain(it.id) }.toSet()
        assertTrue(searched.containsAll(listOf("hammer", "iron bar", "coins", "super restore (1)", "dragon dagger (p++)", "ahrim's hood 25")))
        assertTrue(all.none { it.category.group == AdminItemSorting.Group.SEARCH_ONLY })
        for (category in Category.values()) println("ITEMTOOL $category 667 ${all.count { it.category == category && !it.osrs }} OSRS ${all.count { it.category == category && it.osrs }}")
    }

    @Test
    fun `owner 27-12 all 667 gear and robes are there, inactive, locked and unwanted ones are not`() {
        val all = AdminItems.entries(definitions)
        val names = all.map { plain(it.id) }
        assertEquals(emptyList(), names.filter { "(inactive)" in it || "(l)" in it || it in setOf("steadfast boots", "glaiven boots", "ragefire boots", "elemental shield", "chaos gloves", "balmung", "picture") })
        assertTrue("berserker ring (i)" in names && "slayer helmet (i)" in names, "imbued items stay")
        assertTrue(listOf("battle-mage robe", "trickster robe", "vanguard body").all { it in names }, "the Conquest sets stay")
        val shown = all.filter { !it.searchOnly }.map { it.id }.toSet()
        // Every wearable 667 item the Grand Exchange trades has its button, down to bronze; only copies of another one do not.
        val missing = (0 until AdminItems.FIRST_OSRS_ID).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }
            .filter { it.equipSlot >= 0 && it.grandExchange && AdminItems.spawnable(it) && !AdminItems.isBroken(it) && !AdminItems.isUnwearable(it) && !AdminItems.isDead(it) && it.id !in shown }
            .map { plain(it.id) }.filterNot { Regex(".*(\\((p|kp|\\d).*\\)| \\d+)$|worn-out .*").matches(it) }
        assertEquals(emptyList(), missing)
    }

    @Test
    fun `owner 29-12 the pets that fight have their own list, the upgraded ones under their own heading`() {
        val all = AdminItems.entries(definitions).associateBy { it.id }
        loadPets() // another class in the same run may have put its own small pet list in place
        val pets = all.values.filter { it.category == Category.PETS || it.category == Category.BATTLE_PETS }
        val battle = pets.filter { it.category == Category.BATTLE_PETS }
        assertEquals(pets.filter { FightingPet.of(Pets.variantOfItem(it.id)) != null }.map { it.id }, battle.map { it.id })
        assertTrue(battle.size >= 2 * UniquePet.values().size, "every battle pet and his upgraded copy: ${battle.size}")
        assertTrue(pets.size > battle.size, "the other pets stay in Pets")
        for (pet in pets) {
            val upgraded = Pets.variantOfItem(pet.id)!!.item != pet.id
            assertEquals(if (upgraded) AdminItemSorting.Section.PET_UPGRADED else AdminItemSorting.Section.PET, pet.section, "item ${pet.id}")
        }
    }

    /** MARBLE-BLOCK-ITEMTOOL (owner 31-12 'marble fireplace vraagt 1 marble block in de item tool kan ik die niet vinden'). */
    @Test
    fun `what the house is built from stands under Materials`() {
        val all = AdminItems.entries(definitions).associateBy { it.id }
        listOf(Items.MARBLE_BLOCK, Items.MAGIC_STONE_8788, Items.GOLD_LEAF_8784, 3420, 8431, 8433, 8435).forEach { id ->
            val entry = assertNotNull(all[id], name(id))
            assertEquals(Category.MATERIALS, entry.category, name(id))
        }
        // SPELER-20261231-19: the raw and the stuffed trophies of the skill hall are found by their name.
        ((7975..7981) + (7989..7994)).forEach { id -> assertNotNull(all[id], name(id)) }
    }

    @Test
    fun `the best gear comes first`() {
        val whips = AdminItems.entries(definitions).filter { !it.searchOnly && !it.osrs && it.category == Category.SWORDS }
        assertEquals(whips.map { it.section }.sorted(), whips.map { it.section })
        assertEquals(AdminItemSorting.Section.L1, AdminItemSorting.section(Category.SWORDS, 1))
        assertEquals(AdminItemSorting.Section.L80, AdminItemSorting.section(Category.MELEE_BODY, 80))
        assertEquals(AdminItemSorting.Section.PLAIN, AdminItemSorting.section(Category.FOOD, 80))
    }

    @Test
    fun `monsters are there once per name and level, without what cannot fight here`() {
        fun npc(id: Int, name: String, level: Int, vararg options: String) = NpcDef(id).apply { this.name = name; combatLevel = level; options.forEachIndexed { i, o -> this.options[i] = o } }
        val list = AdminMonsters.build(
            listOf(
                npc(1, "Man", 2, "Talk-to", "Attack"), npc(2, "Man", 2, "Talk-to", "Attack"), npc(3, "Banker", 0, "Talk-to"), npc(50, "King Black Dragon", 276, "", "Attack"),
                npc(60, "Nobody", 10, "", "Attack"), npc(10_000, "Bal'lak the Pummeller", 400, "", "Attack"), npc(12_345, "Man", 4, "", "Attack"),
                npc(AdminMonsters.FIRST_OSRS_ID + 5, "Abyssal demon", 124, "", "Attack"), npc(15_180, "<col=00ffff>Boulder</col>", 10, "", "Attack"), npc(16_080, "A pet", 5, "Talk-to", "Attack", "Pick-up"),
            ),
            combat = setOf(1, 2, 10_000, 12_345, AdminMonsters.FIRST_OSRS_ID + 5, 15_180, 16_080), drops = setOf(2), slayer = { it > AdminMonsters.FIRST_OSRS_ID },
        )
        assertEquals(listOf(50, AdminMonsters.FIRST_OSRS_ID + 5, 12_345, 2), list.map { it.id })
        assertEquals(listOf(AdminMonsters.Category.BOSSES, AdminMonsters.Category.SLAYER, AdminMonsters.Category.PEOPLE), list.take(3).map { it.category })
        assertTrue(AdminMonsters.lines(list).contains("admnpc|01b|${(AdminMonsters.FIRST_OSRS_ID + 5).toString(36)}".replace("|01b|", "|11b|")))
        // A 3 x 3 monster next to the player never stands on him, and the nearest places come first.
        val from = Tile(3200, 3200)
        val places = AdminMonsters.around(from, 3).toList()
        assertTrue(places.none { from.x in it.x..it.x + 2 && from.z in it.z..it.z + 2 })
        assertTrue(places.take(12).all { from.x in it.x - 1..it.x + 3 && from.z in it.z - 1..it.z + 3 })
    }

    @Test
    fun `owner 1-1 every CoX and ToA boss is in the list and has its room, and quest bosses have a place`() {
        fun npc(id: Int, name: String, level: Int) = NpcDef(id).apply { this.name = name; combatLevel = level; options[1] = "Attack" }
        val raid = listOf(npc(15_253, "Tekton", -1), npc(15_279, "<col=00ffff>Guardian</col>", -1), npc(15_264, "Great Olm", 1043), npc(15_119, "Kephri", 341), npc(15_105, "Elidinis' Warden", 489))
        val list = AdminMonsters.build(raid + npc(14_261, "Ice demon", 300) + npc(5_666, "Nobody", 10), combat = emptySet(), drops = emptySet(), slayer = { false })
        assertEquals(raid.map { it.id }.toSet(), list.map { it.id }.toSet())
        assertTrue(list.all { it.category == AdminMonsters.Category.BOSSES })
        listOf(CoxRoom.TEKTON, CoxRoom.VASA_NISTIRIO, CoxRoom.VESPULA, CoxRoom.MUTTADILES, CoxRoom.VANGUARD, CoxRoom.ICE_DEMON, CoxRoom.DARK_ALTAR_ROOM, CoxRoom.GUARDIANS, CoxRoom.DEATHLY_ROOM)
            .forEach { assertNotNull(AdminBossPlaces.layoutWith(it), "no raid with $it") }
        val table = AdminBossPlaces.load(File("../../data/cfg/npcs/fight-places.tsv"))
        val names = (0 until definitions.getCount(NpcDef::class.java)).mapNotNull { definitions.getNullable(NpcDef::class.java, it)?.name?.trim()?.lowercase() }.toSet()
        assertEquals(emptySet(), table.keys - names, "names that no monster has")
        assertTrue("hazeel" in table && "ice strykewyrm" in table && "dharok the wretched" in table)
    }

    @Test
    fun `the places of a monster are its groups, the largest first`() {
        val few = listOf(Tile(3000, 3000), Tile(3004, 3002))
        val many = listOf(Tile(2800, 9500), Tile(2810, 9500), Tile(2820, 9500), Tile(2835, 9500))
        val upstairs = Tile(2800, 9500, 1)
        val places = AdminMonsters.places(few + upstairs + many)
        assertEquals(3, places.size, "$places")
        assertTrue(places[0] in many.subList(1, 3), "in the middle of the largest group: ${places[0]}")
        assertTrue(places[1] in few)
        assertEquals(upstairs, places[2])
        assertEquals(emptyList(), AdminMonsters.places(emptyList()))
    }

    @Test
    fun `every monster stands with its own kind`() {
        val kinds = mapOf(
            "Green dragon" to "DRAGONS", "Skeletal Wyvern" to "DRAGONS", "Lesser demon" to "DEMONS", "Imp Champion" to "DEMONS", "Skeleton Mage" to "UNDEAD", "Undead cow" to "UNDEAD",
            "Revenant ork" to "UNDEAD", "Vampyre Juvinate" to "UNDEAD", "Hill Giant" to "GIANTS", "Troll general" to "GIANTS", "Giant rat" to "ANIMALS", "Giant bat" to "ANIMALS",
            "Shadow spider" to "CRAWLIES", "Goblin guard" to "SMALL_FOLK", "Fire elemental" to "ELEMENTALS", "Animated Rune Armour" to "ELEMENTALS", "Guard" to "PEOPLE",
            "Sir Bedivere" to "PEOPLE", "Dark wizard" to "PEOPLE", "Tentacle" to "OTHER",
        )
        assertEquals(kinds, kinds.keys.associateWith { AdminMonsters.kind(it).name })
        assertTrue(AdminMonsters.Category.values().size <= 36, "one character per category")
        val words = AdminMonsters.Category.values().flatMap { it.words }
        assertEquals(emptyList(), words.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
    }

    @Test
    fun `at most 30 admin buttons, each a command that exists, short enough for the client`() {
        assertTrue(AdminCommands.ALL.size in 20..AdminCommands.MAX_BUTTONS, "${AdminCommands.ALL.size}")
        val sources = Paths.get("src", "main", "kotlin").toFile().walk().filter { it.name.endsWith(".kts") }.map { it.readText() }.toList()
        assertEquals(emptyList(), AdminCommands.ALL.filter { it.run == null }.map { it.command.substringBefore(' ') }.filter { c -> sources.none { "on_command(\"$c\"" in it } })
        assertTrue(AdminCommands.ALL.all { (it.run == null) != it.command.isEmpty() })
        assertEquals(emptyList(), (AdminCommands.lines() + AdminItems.menuLines()).filter { it.length > 235 })
        assertTrue(AdminCommands.lines().filter { it.startsWith("admcmd") }.all { it.count { c -> c == '|' } == 6 })
    }

    private fun plain(id: Int) = definitions.get(ItemDef::class.java, id).name.trim().lowercase()

    @Test
    fun `the hud lines carry every id once and stay short enough for the client`() {
        val entries = AdminItems.entries(definitions)
        val read = mutableListOf<Int>()
        for (line in AdminItems.lines(entries)) {
            assertTrue(line.length <= gg.rsmod.game.model.hud.ClientHud.MAX_PAYLOAD, "${line.length}: $line")
            var id = 0
            line.split('|')[2].split(',').forEach { id += it.toInt(36); read += id }
        }
        assertEquals(entries.map { it.id }.sorted(), read.sorted())
        // Owner 1-1-2027: food and potions stand under 667 and under OSRS.
        val both = AdminItems.lines(entries).map { it.split('|')[1] }.filter { it[2].digitToInt() >= 4 }.map { it.take(2).toInt(36) }.toSet()
        assertEquals(setOf(AdminItemSorting.Category.FOOD.ordinal, AdminItemSorting.Category.POTIONS.ordinal), both)
        assertEquals(entries.groupBy { listOf(it.category, it.searchOnly, it.osrs, it.section) }.values.flatten().map { it.id }, read, "in the order the window shows")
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

    internal companion object {
        fun loadPets() {
            val pets = Paths.get("..", "..", "data", "cfg", "pets").toFile()
            Pets.load(pets.resolve("pets.tsv"), pets.resolve("pet_tiers.tsv"), pets.resolve("pets_667.tsv"))
        }

        init {
            // The list is made once and asks which items are pets.
            loadPets()
        }

        val definitions = DefinitionSet().also { set ->
            set.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            // Equipment slots, levels and bonuses come from items.yml at boot, not from the cache.
            val world = mockk<World>()
            every { world.definitions } returns set
            ItemMetadataService().init(mockk(), world, ServerProperties().loadMap(mapOf("path" to "../../data/cfg/items.yml")))
        }
    }
}
