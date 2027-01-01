package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeFullscreenInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.areas.poh.PohFurniture
import gg.rsmod.plugins.content.items.food.ConsumableTable
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.InedibleFoods
import gg.rsmod.plugins.content.items.osrs.AbyssalTentacle
import gg.rsmod.plugins.content.items.osrs.BloodFury
import gg.rsmod.plugins.content.items.osrs.Blowpipe
import gg.rsmod.plugins.content.items.osrs.BryophytasStaff
import gg.rsmod.plugins.content.items.osrs.CrystalEquipment
import gg.rsmod.plugins.content.items.osrs.Demonbane
import gg.rsmod.plugins.content.items.osrs.DizanasQuiver
import gg.rsmod.plugins.content.items.osrs.DragonfireShield
import gg.rsmod.plugins.content.items.osrs.FunnyGear
import gg.rsmod.plugins.content.items.osrs.PoweredStaves
import gg.rsmod.plugins.content.items.osrs.RevenantBows
import gg.rsmod.plugins.content.items.osrs.RevenantWeapons
import gg.rsmod.plugins.content.items.osrs.RingOfSuffering
import gg.rsmod.plugins.content.items.osrs.SerpentineHelm
import gg.rsmod.plugins.content.items.osrs.StaffOfTheDead
import gg.rsmod.plugins.content.items.osrs.Tomes
import gg.rsmod.plugins.content.items.osrs.Tonalztics
import gg.rsmod.plugins.content.items.potion.Potion
import gg.rsmod.plugins.content.items.potion.RemovedPotions
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemSorting.Category
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemSorting.Section
import gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData
import gg.rsmod.plugins.content.skills.summoning.SummoningScrollData
import java.io.File

/**
 * ADMINTOOL-2512 (owner 25-12: "een tool voor admins ... net als de photostudio dat je erop kan klikken in de zijbalk ... elke item kunnen
 * spawnen die wij in game hebben, geen low level gear, zoiezo alle osrs gear, alle food, alle potions, alles wat er is ... om te gaan
 * testen"): the server side of the client's Item Tool window. Its buttons arrive as `hud admin <action> ...`.
 *
 * Who: the same accounts as the Photo Studio ([PhotoStudio.mayDirect]) - every admin on the test server, on the live world only the owner.
 * The list is every item of the cache the game still has: no notes, placeholders, lent or recoloured shadows, nothing [RemovedItems] or
 * [RemovedPotions] took out. The client shows names and icons from its own cache, so only ids travel ([lines]).
 */
object AdminItems {
    /**
     * One item of the list. [searchOnly] = a worn down, poisoned, locked or half empty copy, or a thing nobody browses for: no button on the
     * left shows it, the search does. [osrs] = imported from OSRS.
     */
    data class Entry(val id: Int, val category: Category, val section: Section, val searchOnly: Boolean, val osrs: Boolean)

    /** The first item this server added to the 667 cache; everything from here on is OSRS content. */
    const val FIRST_OSRS_ID = 22_324
    /** "Everything shown to the bank" stops here, so one click never floods a bank. */
    const val MAX_BATCH = 200
    private const val MESSAGES_PER_CYCLE = 40

    /** Barrows gear and the like, worn down to a part of its charges. */
    private val WORN_DOWN = Regex(".* (0|20|25|40|50|60|75|80)$|.* \\d+/10$|worn-out .*")
    private val POISONED = Regex(".*\\((p|p\\+|p\\+\\+|kp|deg|damaged|mangled)\\)$", RegexOption.IGNORE_CASE)
    /** Copies of an item that also exists whole: "(2)" next to "(4)", "(uncharged)". */
    private val DOSES = Regex("^(.*?) ?\\((\\d+)\\)$")
    private val PART = Regex("^(uncharged )(.*)$|^(.*?) ?\\((uncharged|empty|u)\\)(.*)$", RegexOption.IGNORE_CASE)
    /** Stealing Creation's own gear: it only exists inside that game. */
    private val CLASS_GEAR = Regex(".*\\(class \\d\\).*", RegexOption.IGNORE_CASE)
    /** Owner 27-12 "inactive items uit de 78 item tool": the crystal gear, Arclight ... without a charge; the working one is in the list. */
    private val INACTIVE = Regex(".*\\(inactive\\).*", RegexOption.IGNORE_CASE)
    /**
     * 667 gear the owner does not want: the Glacor boots (N271, again 27-12) and, chosen 27-12, the Elemental Workshop gear and the loose 667
     * weapons; the locked Elite void has the 667 Elite void knight set beside it. The Conquest sets (Battle-mage, Trickster, Vanguard) and Sacred clay stay.
     */
    private val UNWANTED = Regex(
        "(steadfast|glaiven|ragefire) boots|(elemental|mind|body|cosmic|chaos) (helmet|body|shield|gloves|boots)|brackish blade|sagaie|bolas|balmung|blisterwood (staff|stake|polearm)|" +
            "elite void (top|robe) \\(l\\)",
        RegexOption.IGNORE_CASE,
    )
    private val LOCKED = Regex(" ?\\(l\\)", RegexOption.IGNORE_CASE)
    private val JUNK_NAME = Regex("^(picture|[^\\p{L}\\d]+)$|.*\\(bugged\\).*", RegexOption.IGNORE_CASE)
    private val BROKEN = Regex("^(broken|damaged) .*|.*\\((broken|damaged|mangled)\\).*|.* 0$", RegexOption.IGNORE_CASE)
    private val WEAR_OPTIONS = setOf("wear", "wield", "equip", "hold", "ride")
    // Owner 25-12 'alle ornament kits ... alle food potions teleports en meer': what carries no slot is sorted by its name.
    private val TELEPORT = Regex(
        ".*(teleport|teletab|tele tab).*|.*(house|bones to \\w+) tablet|(games necklace|ring of duell?ing|amulet of glory|skills necklace|combat bracelet|" +
            "burning amulet|digsite pendant|necklace of passage|ring of wealth|slayer ring|ring of returning|explorer's ring|ring of slaying) ?\\(.*|" +
            "ectophial|royal seed pod|xeric's talisman.*|drakan's medallion|pharaoh's sceptre.*|enchanted lyre.*|kharedst's memoirs|book of the dead|" +
            "ring of the elements|chronicle|teleport crystal.*|.*teleport crystal.*|skull sceptre.*|camulet|.*home portal.*",
        RegexOption.IGNORE_CASE,
    )
    private val KIT = Regex(".*(ornament kit|recolou?r kit|colou?r kit|upgrade kit|ornament|armou?r set| kit)( \\(.*\\))?$|.*\\b(dye|paint)$", RegexOption.IGNORE_CASE)
    private val CLUE = Regex(".*(clue scroll|scroll box|reward casket|puzzle box|challenge scroll|clue bottle|clue geode|clue nest).*|casket.*", RegexOption.IGNORE_CASE)
    private val TOOL = Regex(
        "(.* )?(hammer|saw|chisel|knife|tinderbox|harpoon|fishing net|fishing rod|lobster pot|spade|needle|mould|rake|secateurs|watering can.*|gardening trowel|" +
            "shears|bucket|pestle and mortar|seed dibber|plant cure|rope|lockpick|butterfly net|box trap|bird snare|noose wand|teasing stick|impling jar|jar|" +
            "bag|pouch|sack|box|basket|barrel|toolkit|glassblowing pipe|bellows.*|rock hammer|cannon (base|stand|barrels|furnace))",
        RegexOption.IGNORE_CASE,
    )
    private val MATERIAL = Regex(
        "(raw|burnt|uncut|grimy|clean|unfinished|crushed|ground) .*|.*\\b(ore|bar|logs?|plank|pyre logs|seeds?|sapling|bones?|ashes|d'?hide|dragonhide|hide|leather|" +
            "essence|sapphire|emerald|ruby|diamond|dragonstone|onyx|zenyte|opal|jade|topaz|feather|feathers|bowstring|bow string|thread|nails|wool|flax|cloth|clay|" +
            "coal|scales?|shards?|dust|powder|roots?|leaf|leaves|berries|mushroom|limpwurt root|horn|horns|fangs?|claws?|eye|eyes|heart|egg|eggs|orb|crystal|" +
            "stem|vine|ink|glass|sand|soda ash|seaweed|compost|supercompost|ultracompost|tar|charm|charms|spirit shards|tips|heads|shaft|shafts|unstrung)|.*\\((u|unf)\\)",
        RegexOption.IGNORE_CASE,
    )
    private val COMBAT_SKILLS = listOf(Skills.ATTACK, Skills.DEFENCE, Skills.STRENGTH, Skills.RANGED, Skills.PRAYER, Skills.MAGIC)
    private val SENDING = AttributeKey<Boolean>()

    private val table by lazy {
        // Tests run from game/plugins.
        ConsumableTable.read(listOf("./data/cfg/consumables.tsv", "../../data/cfg/consumables.tsv").map(::File).firstOrNull { it.exists() } ?: File("./data/cfg/consumables.tsv"))
    }
    private val foods: Set<Int> by lazy {
        (Food.values().map { it.item } + table.filter { !it.drink }.map { it.id }).toSet() -
            InedibleFoods.refusals.keys
    }
    private val drinks: Set<Int> by lazy {
        (Potion.values().map { it.item } + table.filter { it.drink }.map { it.id }).toSet()
    }
    /** MARBLE-BLOCK-ITEMTOOL (owner 31-12): what the house is built from (marble block, magic stone, limestone brick, bagged plants). */
    private val building: Set<Int> by lazy { PohFurniture.DECOS.values.flatMap { deco -> deco.materials.map { it.first } }.toSet() }
    private val summoning: Set<Int> by lazy {
        (SummoningPouchData.values.map { it.pouch } + SummoningScrollData.values().map { it.scroll }).toSet()
    }

    @Volatile
    private var cached: List<Entry>? = null

    fun entries(definitions: DefinitionSet): List<Entry> = cached ?: build(definitions).also { cached = it }

    /**
     * Owner 1-1-2027 "er staan 2 buckets of water in de itemtool": quests and minigames have a Bucket of water, Steel bar ... of their own that works
     * nowhere else. The one the Grand Exchange trades or the house is built from stays, its look-alikes go. Gear and OSRS items are left alone.
     */
    private fun withoutCopies(defs: List<ItemDef>): List<ItemDef> {
        fun real(def: ItemDef) = def.grandExchange || def.id in building
        fun plain(def: ItemDef) = def.id < FIRST_OSRS_ID && def.equipSlot < 0
        val names = defs.filter { plain(it) && real(it) }.mapTo(HashSet()) { it.name.trim().lowercase() }
        return defs.filter { !plain(it) || real(it) || it.name.trim().lowercase() !in names }
    }

    private fun build(definitions: DefinitionSet): List<Entry> {
        val defs = (0 until definitions.getCount(ItemDef::class.java)).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }.filter { isListed(it) }.let { withoutLocked(it) }.let { withoutCopies(it) }
        val names = defs.mapTo(HashSet()) { it.name.trim().lowercase() }
        val fullest = HashMap<String, Int>()
        for (def in defs) DOSES.matchEntire(def.name.trim().lowercase())?.let { fullest.merge(it.groupValues[1], it.groupValues[2].toInt(), ::maxOf) }
        // What the house is built from comes first (a quest has a "Marble block" of its own), then the copy the Grand Exchange trades; between equals the oldest id.
        val first = HashMap<String, Int>()
        for (def in defs.sortedWith(compareByDescending<ItemDef> { it.id in building }.thenByDescending { it.grandExchange }.thenBy { it.id })) first.putIfAbsent(copyKey(def), def.id)
        // Owner 28-12 "sorteer alles beter": in a list of gear the best comes first, so the highest level and then the best numbers.
        val best = HashMap<Int, Int>()
        val order = defs.map { def ->
            val category = categoryOf(def)
            if (category.isGear) best[def.id] = requirement(def) * 10_000 + AdminItemSorting.power(def)
            val copy = isPartOf(def, names, fullest) || first[copyKey(def)] != def.id
            def to Entry(def.id, category, sectionOf(def, category), copy || category.group == AdminItemSorting.Group.SEARCH_ONLY, def.id >= FIRST_OSRS_ID)
        }
        // As the window shows them: list by list, best gear first, then by name.
        return order.sortedWith(compareBy({ it.second.category }, { it.second.section }, { -(best[it.first.id] ?: 0) }, { it.first.name.trim().lowercase() }, { it.first.id })).map { it.second }
    }

    /** Owner 27-12: no "(l)" copies (locked by Trouver) of what the list already has; the imbued "(i)" items stay. */
    internal fun withoutLocked(defs: List<ItemDef>): List<ItemDef> {
        val names = defs.mapTo(HashSet()) { it.name.trim().lowercase() }
        return defs.filterNot { def ->
            val name = def.name.trim().lowercase()
            LOCKED.containsMatchIn(name) && LOCKED.replace(name, "").trim().let { it in names || it.replace("(", " (").replace("  ", " ") in names }
        }
    }

    /** Two items with this key are the same thing twice. Worn things of one name can differ in colour, so those also compare their looks. */
    private fun copyKey(def: ItemDef): String {
        val osrs = def.id >= FIRST_OSRS_ID
        val name = def.name.trim().lowercase()
        // The second colour of the beach boxing gloves has the same name and model: each funny piece is its own item.
        if (FunnyGear.ALL.any { it.item == def.id }) return "$osrs|$name|${def.id}"
        return if (def.equipSlot < 0) "$osrs|$name" else if (def.grandExchange) "$osrs|$name|${def.id}" else "$osrs|$name|${def.equipSlot}|${def.maleWornModel}|${def.bonuses.joinToString(",")}"
    }

    private fun isPartOf(def: ItemDef, names: Set<String>, fullest: Map<String, Int>): Boolean {
        val name = def.name.trim().lowercase()
        if (def.equipSlot >= 0 && (WORN_DOWN.matches(name) || CLASS_GEAR.matches(name)) || POISONED.matches(name)) return true
        if (name.endsWith(" 100") && name.removeSuffix(" 100") in names) return true
        DOSES.matchEntire(name)?.let { if (it.groupValues[2].toInt() < fullest.getValue(it.groupValues[1])) return true }
        val part = PART.matchEntire(name) ?: return false
        val whole = if (part.groupValues[1].isNotEmpty()) part.groupValues[2] else part.groupValues[3] + part.groupValues[5]
        return whole.trim() in names || (part.groupValues[3] + " " + part.groupValues[5]).trim() in names
    }

    /** [def] as an item of the list, or null when nobody should be able to spawn it. */
    fun entry(def: ItemDef): Entry? {
        if (!isListed(def)) return null
        val category = categoryOf(def)
        val name = def.name.trim().lowercase()
        val part = def.equipSlot >= 0 && WORN_DOWN.matches(name) || POISONED.matches(name)
        return Entry(def.id, category, sectionOf(def, category), part || category.group == AdminItemSorting.Group.SEARCH_ONLY, def.id >= FIRST_OSRS_ID)
    }

    private fun isListed(def: ItemDef): Boolean = spawnable(def) && !isBroken(def) && !isUnwearable(def) && !isDead(def) && !isSecondSigil(def)

    /** SPELER-20270101-10: every sigil stood in the list twice, attuned and not; only the one you can attune stays, and none that is out of the game. */
    fun isSecondSigil(def: ItemDef): Boolean = Sigil.ofAttuned(def.id) != null || Sigil.ofUnattuned(def.id)?.enabled == false

    /**
     * Owner 27-12 "dode items eruit halen": a nameless "Picture", worn things without a look on the body, and the [dead] list: old 667 things
     * that nothing in this server gives, takes, uses or trades (searched on 27-12 in the sources and data files; a line can be taken out by hand).
     */
    fun isDead(def: ItemDef): Boolean =
        JUNK_NAME.matches(def.name.trim()) || INACTIVE.matches(def.name.trim()) || UNWANTED.matches(def.name.trim()) || (def.equipSlot in VISIBLE_SLOTS && def.maleWornModel < 0) ||
            (def.id in dead && def.equipSlot < 0 && !def.grandExchange && def.id !in foods && def.id !in drinks && def.id !in summoning && !Pets.isPetItem(def.id))

    private val VISIBLE_SLOTS = setOf(EquipmentType.HEAD, EquipmentType.CHEST, EquipmentType.LEGS, EquipmentType.SHIELD, EquipmentType.CAPE, EquipmentType.GLOVES, EquipmentType.BOOTS)
        .map { it.id }.toSet()

    /** Lines "id" or "first-last", # = remark. */
    private val dead: Set<Int> by lazy {
        val file = listOf("./data/cfg/item_tool_dead.txt", "../../data/cfg/item_tool_dead.txt").map(::File).firstOrNull { it.exists() } ?: return@lazy emptySet()
        file.readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.flatMapTo(HashSet()) { line ->
            val ends = line.split('-').map { it.trim().toInt() }
            ends.first()..ends.last()
        }
    }

    /** Owner 26-12 'uit de item tool haal je de items die broken zijn': "(broken)", "Broken ...", Barrows and PvP gear worn down to 0. */
    fun isBroken(def: ItemDef): Boolean = BROKEN.matches(def.name.trim())

    /** Owner 26-12 '... of je niet kunt wearen': it says Wear but has no place on the body, or it has a place but no Wear option. */
    fun isUnwearable(def: ItemDef): Boolean = (def.equipSlot >= 0) != def.inventoryMenu.any { it?.lowercase() in WEAR_OPTIONS }

    fun spawnable(def: ItemDef): Boolean {
        val name = def.name.trim()
        return name.isNotEmpty() && !name.equals("null", ignoreCase = true) && !def.noted && !def.isPlaceholder &&
            def.lendTemplateId < 0 && def.recolourTemplateId < 0 && !RemovedItems.blocksSpawn(def) && def.id !in RemovedPotions.itemIds
    }

    private fun sectionOf(def: ItemDef, category: Category): Section =
        when {
            category != Category.PETS && category != Category.BATTLE_PETS -> AdminItemSorting.section(category, requirement(def))
            Pets.variantOfItem(def.id)?.item == def.id -> Section.PET
            else -> Section.PET_UPGRADED
        }

    private fun categoryOf(def: ItemDef): Category {
        when (def.id) {
            in foods -> return Category.FOOD
            in drinks -> return Category.POTIONS
            in summoning -> return Category.SUMMONING
        }
        val name = def.name.trim()
        if (Pets.isPetItem(def.id)) return if (FightingPet.of(Pets.variantOfItem(def.id)) != null) Category.BATTLE_PETS else Category.PETS
        if (TELEPORT.matches(name)) return Category.TELEPORTS
        if (def.equipSlot < 0) {
            val options = def.inventoryMenu.filterNotNull().map { it.lowercase() }
            when {
                "eat" in options -> return Category.FOOD
                "drink" in options -> return Category.POTIONS
                name.endsWith(" rune", ignoreCase = true) && def.stacks -> return Category.RUNES
                KIT.matches(name) -> return Category.KITS
                CLUE.matches(name) -> return Category.CLUES
                TOOL.matches(name) -> return Category.TOOLS
                MATERIAL.matches(name) || def.id in building -> return Category.MATERIALS
            }
        }
        return if (def.equipSlot >= 0) AdminItemSorting.gear(def) else Category.OTHER
    }

    /** The highest combat level [def] asks for (0 = none). */
    fun requirement(def: ItemDef): Int = def.skillReqs?.let { reqs -> COMBAT_SKILLS.maxOf { reqs.getOrDefault(it.toByte(), 0.toByte()).toInt() } } ?: 0

    /** `admgrp|<n>|<tab>`, `admcat|<n>|<tab n>|<heading>|<button>`, `admsec|<key>|<heading>`: the names the window shows. */
    internal fun menuLines(): List<String> =
        AdminItemSorting.Group.values().filter { it.label.isNotEmpty() }.map { "admgrp|${it.ordinal}|${it.label}" } +
            Category.values().filter { it.label.isNotEmpty() }.map { "admcat|${it.ordinal}|${it.group.ordinal}|${it.part}|${it.label}" } +
            Section.values().filter { it.label.isNotEmpty() }.map { "admsec|${it.key}|${it.label}" }

    /**
     * The list as hud payloads: `admitems|<category, 2 characters base 36><flags><section>|<id>,<step>,...` - ids in base 36 in the order the
     * window shows them, every id after the first as the step (also back) from the one before. Flags: 1 = only the search, 2 = OSRS.
     */
    /** Owner 1-1-2027 "zorg dat potions en food zowel onder osrs als 667 terecht komen": these lists are the same under 667 and under OSRS. */
    private val BOTH_GAMES = setOf(Category.FOOD, Category.POTIONS)

    internal fun lines(entries: List<Entry>): List<String> {
        val out = mutableListOf<String>()
        entries.groupBy { it.category.ordinal.toString(36).padStart(2, '0') + ((if (it.searchOnly) 1 else 0) + (if (it.osrs) 2 else 0) + (if (it.category in BOTH_GAMES) 4 else 0)) + it.section.key }.forEach { (group, items) ->
            out += steps("admitems|$group|", items.map { it.id })
        }
        return out
    }

    internal fun steps(head: String, ids: List<Int>): List<String> {
        val out = mutableListOf<String>()
        val line = StringBuilder()
        var last = 0
        for (id in ids) {
            val next = (id - last).toString(36)
            if (line.isNotEmpty() && head.length + line.length + next.length + 1 > MAX_LINE) {
                out += head + line
                line.setLength(0)
                line.append(id.toString(36))
            } else {
                if (line.isNotEmpty()) line.append(',')
                line.append(next)
            }
            last = id
        }
        if (line.isNotEmpty()) out += head + line
        return out
    }

    /** 1-1-2027: at 225 the server cut every full line in two on its way out and the client lost the end of it (Steel bar, Mahogany plank, Super restore). */
    private const val MAX_LINE = ClientHud.MAX_PAYLOAD

    fun login(player: Player) {
        if (PhotoStudio.mayDirect(player)) ClientHud.send(player, "admintool|1")
    }

    /** In his chatbox and at the bottom of the Item Tool: what really happened, also when it did not work. */
    internal fun tell(player: Player, text: String) {
        player.message(text)
        ClientHud.send(player, "admsay|" + text.replace(TAGS, "").replace('|', ' ').take(200))
    }

    private val TAGS = Regex("<[^>]*>")

    /** One button of the client's Item Tool: `hud admin <action> [args]`. */
    fun panel(player: Player, args: List<String>) {
        if (!PhotoStudio.mayDirect(player)) return
        when (args.getOrNull(0)) {
            null, "open" -> ClientHud.send(player, "admintool|open")
            "list" -> sendList(player)
            "state" -> AdminCommands.sendState(player)
            // give <inv|bank|wear> <n|c|-> <amount> <id> [id ...]: n = noted, c = fully charged.
            "give" -> {
                val amount = (args.getOrNull(3)?.toLongOrNull() ?: 1L).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
                val ids = args.drop(4).mapNotNull { it.toIntOrNull() }.distinct().take(MAX_BATCH)
                give(player, args.getOrNull(1) ?: "inv", args.getOrNull(2) ?: "-", amount, ids)
            }
            "set" -> args.getOrNull(1)?.toIntOrNull()?.let { GearPresets.ALL.getOrNull(it) }?.let { GearPresets.apply(player, it) }
            "empty" -> {
                for (slot in 0 until player.inventory.capacity) player.inventory[slot] = null
                player.message("Your inventory is empty.")
            }
            // ITEMTOOL-2712: the tabs Monsters and Admin.
            "spawn" -> AdminMonsters.spawn(player, args.drop(1).mapNotNull { it.toIntOrNull() })
            "unspawn" -> AdminMonsters.remove(player, args.getOrNull(1))
            "goto" -> args.getOrNull(1)?.toIntOrNull()?.let { AdminMonsters.teleport(player, it) }
            "cmd" -> args.getOrNull(1)?.toIntOrNull()?.let { AdminCommands.run(player, it, args.drop(2)) }
            // Right click on the world map -> Teleport here (owner 25-12 "als ik op de worldmap klik rechtermuisknop teleport ik ernaar toe").
            "tele" -> {
                val x = args.getOrNull(1)?.toIntOrNull() ?: return
                val z = args.getOrNull(2)?.toIntOrNull() ?: return
                teleport(player, Tile(x, z, (args.getOrNull(3)?.toIntOrNull() ?: 0).coerceIn(0, 3)))
            }
        }
    }

    private fun sendList(player: Player) {
        if (player.attr[SENDING] == true) return
        val sets = GearPresets.ALL.mapIndexed { i, preset -> "admset|$i|" + preset.title.replace('|', ' ').take(120) }
        player.attr[SENDING] = true
        player.world.queue {
            try {
                // Sorting some 15,000 items takes seconds the first time: not on the game thread.
                val made = java.util.concurrent.CompletableFuture.supplyAsync { menuLines() + lines(entries(player.world.definitions)) + AdminMonsters.lines(player) }
                while (!made.isDone) wait(1)
                val lines = made.join() + AdminCommands.lines()
                ClientHud.send(player, "admitems|start")
                (lines + sets).chunked(MESSAGES_PER_CYCLE).forEach { part ->
                    if (!player.isOnline) return@queue
                    part.forEach { ClientHud.send(player, it) }
                    wait(1)
                }
                ClientHud.send(player, "admitems|end")
                AdminCommands.sendState(player)
            } finally {
                player.attr.remove(SENDING)
            }
        }
    }

    internal fun teleport(player: Player, tile: Tile) {
        if (tile.x !in 0..16_383 || tile.z !in 0..16_383) return
        player.closeFullscreenInterface()
        player.animate(Anims.RESET)
        Trace.log(Trace.Cat.INTERACT) { "admintool teleport ${player.username} to ${tile.x},${tile.z},${tile.height}" }
        player.moveTo(tile)
        player.message("Teleported to ${tile.x}, ${tile.z}${if (tile.height > 0) ", floor ${tile.height}" else ""}.")
    }

    private fun give(player: Player, where: String, form: String, amount: Int, ids: List<Int>) {
        val defs = player.world.definitions
        var given = 0
        var last = ""
        val failed = mutableListOf<String>()
        for (id in ids) {
            val def = defs.getNullable(ItemDef::class.java, id) ?: continue
            if (!spawnable(def)) {
                failed += "${def.name} (removed from the game)"
                continue
            }
            if (DeadmanEmblem.adminSpawn(player, id)) continue
            val done = if (where == "wear") wear(player, def, amount) else store(player, def, amount, form, toBank = where == "bank")
            if (done > 0) {
                given++
                last = if (done > 1) "$done x ${def.name}" else def.name
            } else {
                failed += def.name
            }
        }
        Trace.log(Trace.Cat.ITEM) { "admintool give ${player.username} $where $form x$amount: ${ids.joinToString(",")} given=$given" }
        val place = when (where) { "bank" -> "in your bank"; "wear" -> "worn"; else -> "in your inventory" }
        if (given == 1) tell(player, "$last $place.") else if (given > 1) tell(player, "$given different items $place.")
        if (failed.isNotEmpty()) tell(player, "<col=ff0000>Not given:</col> ${failed.take(5).joinToString(", ")}${if (failed.size > 5) " and ${failed.size - 5} more" else ""}.")
    }

    /** How many arrived. A charged item is its own item with its own charges, so those go one by one. */
    private fun store(player: Player, def: ItemDef, amount: Int, form: String, toBank: Boolean): Int {
        val charged = if (form == "c") charged(Item(def.id)) else Item(def.id)
        if (charged.attr.isNotEmpty()) {
            val container = if (toBank) player.bank else player.inventory
            var done = 0
            repeat(minOf(amount, container.freeSlotCount, player.inventory.capacity)) {
                container[container.nextFreeSlot] = Item(charged)
                done++
            }
            return done
        }
        if (toBank) return player.bank.add(charged.id, amount, assureFullInsertion = false).completed
        val id = if (form == "n" && def.noteLinkId > 0 && !def.stacks) def.noteLinkId else charged.id
        return player.inventory.add(id, amount, assureFullInsertion = false).completed
    }

    /** Puts one [def] on (a stack for ammo and thrown weapons); what it replaces goes to the inventory as always. */
    private fun wear(player: Player, def: ItemDef, amount: Int): Int {
        if (def.equipSlot < 0) return store(player, def, amount, "-", toBank = false)
        val slot = player.inventory.nextFreeSlot
        if (slot < 0) return 0
        val item = charged(Item(def.id, if (def.stacks) amount else 1))
        player.inventory[slot] = item
        if (EquipAction.equip(player, item, slot) == EquipAction.Result.SUCCESS) return item.amount
        // Not wearable right now (a level, a quest): it stays in the inventory, the game already said why.
        return if (player.inventory[slot] != null) item.amount else 0
    }

    /** [item] with everything it can hold (charges, scales, ether, darts); an item without charges comes back as it is. */
    internal fun charged(item: Item): Item {
        val id = item.id
        val staff = PoweredStaves.staffFor(id)
        Blowpipe.Pipe.forItem(id)?.let { pipe ->
            return Item(pipe.charged).also {
                it.attr[ItemAttribute.ATTACHED_ITEM_ID] = pipe.strongestDart.itemId
                it.attr[ItemAttribute.ATTACHED_ITEM_COUNT] = Blowpipe.MAX_AMOUNT
                if (pipe.usesScales) it.attr[ItemAttribute.CHARGES] = Blowpipe.MAX_AMOUNT
            }
        }
        val base = DeadmanCosmetics.base(id) ?: id
        return when {
            staff != null && staff.revenant -> RevenantWeapons.withEther(Item(staff.charged, item.amount), RevenantWeapons.MAX_ETHER)
            staff != null -> PoweredStaves.withCharges(item, staff.maxCharges)
            id in RevenantWeapons.CHARGED_FOR -> RevenantWeapons.withEther(Item(RevenantWeapons.CHARGED_FOR.getValue(id)), RevenantWeapons.MAX_ETHER)
            id in RevenantWeapons.CHARGED_FOR.values -> RevenantWeapons.withEther(item, RevenantWeapons.MAX_ETHER)
            id in RevenantBows.CHARGED_FOR || id in RevenantBows.CHARGED_FOR.values ->
                Item(RevenantBows.CHARGED_FOR[id] ?: id).also { it.attr[ItemAttribute.CHARGES] = RevenantBows.MAX_ETHER }
            id == Items.TOXIC_STAFF_OF_THE_DEAD || id == Items.TOXIC_STAFF_UNCHARGED -> StaffOfTheDead.withScales(item, StaffOfTheDead.MAX_SCALES)
            id == Items.SERPENTINE_HELM || id == Items.SERPENTINE_HELM_UNCHARGED -> SerpentineHelm.withScales(item, SerpentineHelm.MAX_SCALES)
            id == Items.ARCLIGHT || id == Items.ARCLIGHT_INACTIVE -> Demonbane.arclight(Demonbane.MAX_CHARGES, 0)
            id in Tonalztics.ALL -> Tonalztics.withCharges(item, Tonalztics.MAX_CHARGES)
            id in DizanasQuiver.CHARGED_FOR || id in DizanasQuiver.CHARGED_FOR.values ->
                Item(DizanasQuiver.CHARGED_FOR[id] ?: id).also { it.attr[ItemAttribute.CHARGES] = DizanasQuiver.MAX_CHARGES }
            DragonfireShield.familyOf(id) != null -> DragonfireShield.withCharges(item, DragonfireShield.MAX_CHARGES)
            base in CrystalEquipment.CHARGED_FOR || base in CrystalEquipment.CHARGED_FOR.values -> CrystalEquipment.withCharges(item, CrystalEquipment.MAX_CHARGES)
            AbyssalTentacle.isTentacle(id) -> AbyssalTentacle.withCharges(item, AbyssalTentacle.MAX_CHARGES)
            Tomes.tomeFor(id) != null -> Tomes.withCharges(item, Tomes.MAX_CHARGES)
            id in RingOfSuffering.ALL -> RingOfSuffering.withCharges(item, RingOfSuffering.MAX_CHARGES)
            id == Items.AMULET_OF_BLOOD_FURY -> BloodFury.withCharges(item, BloodFury.MAX_CHARGES)
            id == BryophytasStaff.CHARGED || id == BryophytasStaff.UNCHARGED -> BryophytasStaff.withCharges(item, BryophytasStaff.MAX_CHARGES)
            else -> item
        }
    }
}
