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
import gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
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
    /** Order = the number the client gets; never reorder without the client (RspsAdminItems.CATEGORIES). */
    enum class Category {
        MELEE, RANGED, MAGIC, AMMO, HEAD, BODY, LEGS, SHIELD, GLOVES, BOOTS, CAPE, NECK, RING, COSMETIC, RUNES, FOOD, POTIONS, SUMMONING, OTHER,
        TELEPORTS, KITS, PETS, CLUES, TOOLS, MATERIALS,
    }

    /** One item of the list. [low] = low level gear (hidden in the window until asked for), [osrs] = imported from OSRS. */
    data class Entry(val id: Int, val category: Category, val low: Boolean, val osrs: Boolean)

    /** The first item this server added to the 667 cache; everything from here on is OSRS content. */
    const val FIRST_OSRS_ID = 22_324
    /** Gear that needs less than this in every combat skill is low level. */
    const val HIGH_LEVEL = 60
    /** "Everything shown to the bank" stops here, so one click never floods a bank. */
    const val MAX_BATCH = 200
    private const val MESSAGES_PER_CYCLE = 40

    private val LOW_NAME = Regex(
        "^(bronze|iron|steel|black|white|mithril|adamant|rune|leather|hardleather|studded|wooden|oak|willow|maple|training|initiate|" +
            "proselyte|green d'hide|blue d'hide|snakeskin|wizard|xerician|amulet of accuracy)\\b.*",
        RegexOption.IGNORE_CASE,
    )
    /** Owner 25-12 'veel low level rommel': worn down, broken and weakly poisoned copies, heraldic paint and arrow parts of low metals. */
    private val LEFTOVER = Regex(
        ".*( (0|25|50|75)|\\((broken|damaged|mangled|deg|p|p\\+|h[1-5]|t|g)\\))$|.*\\((broken|damaged|mangled)\\).*",
        RegexOption.IGNORE_CASE,
    )
    private val BROKEN = Regex("^(broken|damaged) .*|.*\\((broken|damaged|mangled)\\).*|.* 0$", RegexOption.IGNORE_CASE)
    private val WEAR_OPTIONS = setOf("wear", "wield", "equip", "hold", "ride")
    private val LOW_METAL = Regex("^(bronze|iron|steel|black|mithril|adamant|rune)\\b.*", RegexOption.IGNORE_CASE)
    /** Imported javelins carry the level of the ballista: these metals are low whatever level they ask for. */
    private val ALWAYS_LOW = Regex("^(bronze|iron|steel|mithril|adamant)\\b.*", RegexOption.IGNORE_CASE)
    private val AMMO_PART = Regex(".*(tips?|heads?|bolts? ?\\(unf\\)|unfinished bolts?)$", RegexOption.IGNORE_CASE)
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
    private val summoning: Set<Int> by lazy {
        (SummoningPouchData.values.map { it.pouch } + SummoningScrollData.values().map { it.scroll }).toSet()
    }

    @Volatile
    private var cached: List<Entry>? = null

    fun entries(definitions: DefinitionSet): List<Entry> =
        cached ?: (0 until definitions.getCount(ItemDef::class.java)).mapNotNull { id ->
            definitions.getNullable(ItemDef::class.java, id)?.let { entry(it) }
        }.also { cached = it }

    /** [def] as an item of the list, or null when nobody should be able to spawn it. */
    fun entry(def: ItemDef): Entry? {
        if (!spawnable(def) || isBroken(def) || isUnwearable(def)) return null
        val category = categoryOf(def)
        val osrs = def.id >= FIRST_OSRS_ID
        return Entry(def.id, category, isLow(def, category, osrs), osrs)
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

    private fun categoryOf(def: ItemDef): Category {
        when (def.id) {
            in foods -> return Category.FOOD
            in drinks -> return Category.POTIONS
            in summoning -> return Category.SUMMONING
        }
        val name = def.name.trim()
        if (Pets.isPetItem(def.id)) return Category.PETS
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
                MATERIAL.matches(name) -> return Category.MATERIALS
            }
        }
        val plain = def.bonuses.all { it == 0 }
        return when (def.equipSlot) {
            EquipmentType.WEAPON.id -> if (plain && requirement(def) == 0) Category.COSMETIC else weaponStyle(def)
            EquipmentType.AMMO.id -> Category.AMMO
            EquipmentType.CAPE.id -> Category.CAPE
            EquipmentType.AMULET.id -> Category.NECK
            EquipmentType.RING.id -> Category.RING
            EquipmentType.HEAD.id -> if (plain) Category.COSMETIC else Category.HEAD
            EquipmentType.CHEST.id -> if (plain) Category.COSMETIC else Category.BODY
            EquipmentType.LEGS.id -> if (plain) Category.COSMETIC else Category.LEGS
            EquipmentType.SHIELD.id -> if (plain) Category.COSMETIC else Category.SHIELD
            EquipmentType.GLOVES.id -> if (plain) Category.COSMETIC else Category.GLOVES
            EquipmentType.BOOTS.id -> if (plain) Category.COSMETIC else Category.BOOTS
            else ->
                when {
                    def.name.endsWith(" rune") && def.stacks -> Category.RUNES
                    def.equipSlot >= 0 -> Category.COSMETIC
                    else -> Category.OTHER
                }
        }
    }

    private fun weaponStyle(def: ItemDef): Category {
        val melee = maxOf(def.bonuses[0], def.bonuses[1], def.bonuses[2])
        val magic = def.bonuses[3]
        val ranged = def.bonuses[4]
        val needs = { skill: Int -> def.skillReqs?.getOrDefault(skill.toByte(), 0.toByte())?.toInt() ?: 0 }
        return when {
            ranged > 0 && ranged >= maxOf(melee, magic) -> Category.RANGED
            magic > 0 && (magic >= melee || needs(Skills.MAGIC) > needs(Skills.ATTACK)) -> Category.MAGIC
            melee <= 0 && needs(Skills.RANGED) > 0 -> Category.RANGED
            melee <= 0 && needs(Skills.MAGIC) > 0 -> Category.MAGIC
            else -> Category.MELEE
        }
    }

    /** The highest combat level [def] asks for (0 = none). */
    private fun requirement(def: ItemDef): Int = def.skillReqs?.let { reqs -> COMBAT_SKILLS.maxOf { reqs.getOrDefault(it.toByte(), 0.toByte()).toInt() } } ?: 0

    private fun isLow(def: ItemDef, category: Category, osrs: Boolean): Boolean {
        val name = def.name.trim()
        if (category == Category.COSMETIC) return LOW_METAL.matches(name) || LEFTOVER.matches(name)
        if (category == Category.MATERIALS) return LOW_METAL.matches(name) && AMMO_PART.matches(name)
        if (category == Category.OTHER) return ALWAYS_LOW.matches(name) || LEFTOVER.matches(name) || (LOW_METAL.matches(name) && AMMO_PART.matches(name))
        if (category > Category.RING) return false // food, potions, teleports, kits, pets ... are never low level
        if (LEFTOVER.matches(name) || ALWAYS_LOW.matches(name)) return true
        if (category > Category.BOOTS) return false
        val needs = requirement(def)
        if (needs > 0) return needs < HIGH_LEVEL
        // An OSRS item without a level is only low by its name: its bonuses may be small on purpose.
        return LOW_NAME.matches(name) || (!osrs && category != Category.AMMO && def.bonuses.maxOrNull()!! < 10)
    }

    /**
     * The list as hud payloads: `admitems|<category letter><flags>|<id>,<step>,...` - ids in base 36, every id after the first as the
     * step from the one before. Flags: 1 = low level, 2 = OSRS.
     */
    internal fun lines(entries: List<Entry>): List<String> {
        val out = mutableListOf<String>()
        entries.groupBy { "${'a' + it.category.ordinal}${(if (it.low) 1 else 0) + (if (it.osrs) 2 else 0)}" }.toSortedMap().forEach { (group, items) ->
            val head = "admitems|$group|"
            val line = StringBuilder()
            var last = 0
            for (id in items.map { it.id }.sorted()) {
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
        }
        return out
    }

    /** A hud payload over ~235 characters is dropped whole. */
    private const val MAX_LINE = 225

    fun login(player: Player) {
        if (PhotoStudio.mayDirect(player)) ClientHud.send(player, "admintool|1")
    }

    /** One button of the client's Item Tool: `hud admin <action> [args]`. */
    fun panel(player: Player, args: List<String>) {
        if (!PhotoStudio.mayDirect(player)) return
        when (args.getOrNull(0)) {
            null, "open" -> ClientHud.send(player, "admintool|open")
            "list" -> sendList(player)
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
        val lines = lines(entries(player.world.definitions))
        val sets = GearPresets.ALL.mapIndexed { i, preset -> "admset|$i|" + preset.title.replace('|', ' ').take(120) }
        player.attr[SENDING] = true
        player.world.queue {
            try {
                ClientHud.send(player, "admitems|start")
                (lines + sets).chunked(MESSAGES_PER_CYCLE).forEach { part ->
                    if (!player.isOnline) return@queue
                    part.forEach { ClientHud.send(player, it) }
                    wait(1)
                }
                ClientHud.send(player, "admitems|end")
            } finally {
                player.attr.remove(SENDING)
            }
        }
    }

    private fun teleport(player: Player, tile: Tile) {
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
        if (given == 1) player.message("$last $place.") else if (given > 1) player.message("$given different items $place.")
        if (failed.isNotEmpty()) player.message("<col=ff0000>Not given:</col> ${failed.take(5).joinToString(", ")}${if (failed.size > 5) " and ${failed.size - 5} more" else ""}.")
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
