package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills

/**
 * ITEMTOOL-2712 (owner 27-12: "duidelijke scheidingen dus MAGE RANGE MELEE en dan bijvoorbeeld mage gear range gear crossbows staffs books
 * shield necklaces boots alles apart ... professioneel"): where the Item Tool shows an item. A [Group] is a tab on top, a [Category] a button
 * on the left, a [Section] a heading between the items. The client gets the names from here ([AdminItems.menuLines]), so a change needs no client.
 */
object AdminItemSorting {
    enum class Group(val label: String) {
        MELEE("Melee"), RANGED("Ranged"), MAGIC("Magic"), ALL_STYLES("All styles"), COSMETIC("Cosmetic"), SUPPLIES("Supplies"), EXTRA("Extra"),
        /** No tab: only the search finds these (owner 27-12 "als ik die items nodig heb zoek ik ze wel op via de search bar"). */
        SEARCH_ONLY(""),
    }

    enum class Category(val group: Group, val label: String) {
        SWORDS(Group.MELEE, "Swords"),
        TWO_HANDED(Group.MELEE, "Two-handed swords"),
        DAGGERS(Group.MELEE, "Daggers and claws"),
        WHIPS(Group.MELEE, "Whips"),
        AXES(Group.MELEE, "Axes and pickaxes"),
        MACES(Group.MELEE, "Maces and hammers"),
        SPEARS(Group.MELEE, "Spears and halberds"),
        MELEE_OTHER(Group.MELEE, "Other weapons"),
        MELEE_HEAD(Group.MELEE, "Helmets"),
        MELEE_BODY(Group.MELEE, "Platebodies"),
        MELEE_LEGS(Group.MELEE, "Platelegs and skirts"),
        MELEE_SHIELD(Group.MELEE, "Shields and defenders"),
        MELEE_GLOVES(Group.MELEE, "Gloves"),
        MELEE_BOOTS(Group.MELEE, "Boots"),
        MELEE_CAPE(Group.MELEE, "Capes"),
        MELEE_NECK(Group.MELEE, "Necklaces"),
        MELEE_RING(Group.MELEE, "Rings"),

        BOWS(Group.RANGED, "Bows"),
        CROSSBOWS(Group.RANGED, "Crossbows"),
        THROWN(Group.RANGED, "Thrown weapons and blowpipes"),
        ARROWS(Group.RANGED, "Arrows"),
        BOLTS(Group.RANGED, "Bolts"),
        AMMO_OTHER(Group.RANGED, "Other ammunition"),
        RANGED_HEAD(Group.RANGED, "Coifs and helmets"),
        RANGED_BODY(Group.RANGED, "D'hide bodies"),
        RANGED_LEGS(Group.RANGED, "D'hide chaps"),
        RANGED_GLOVES(Group.RANGED, "Vambraces"),
        RANGED_BOOTS(Group.RANGED, "Boots"),
        RANGED_SHIELD(Group.RANGED, "Shields"),
        RANGED_CAPE(Group.RANGED, "Capes"),
        RANGED_NECK(Group.RANGED, "Necklaces"),
        RANGED_RING(Group.RANGED, "Rings"),

        STAFFS(Group.MAGIC, "Staffs"),
        WANDS(Group.MAGIC, "Wands, tridents and sceptres"),
        RUNES(Group.MAGIC, "Runes"),
        MAGIC_HEAD(Group.MAGIC, "Robe hats"),
        MAGIC_BODY(Group.MAGIC, "Robe tops"),
        MAGIC_LEGS(Group.MAGIC, "Robe bottoms"),
        MAGIC_GLOVES(Group.MAGIC, "Gloves"),
        MAGIC_BOOTS(Group.MAGIC, "Boots"),
        BOOKS(Group.MAGIC, "Books"),
        MAGIC_SHIELD(Group.MAGIC, "Shields"),
        MAGIC_CAPE(Group.MAGIC, "Capes"),
        MAGIC_NECK(Group.MAGIC, "Necklaces"),
        MAGIC_RING(Group.MAGIC, "Rings"),

        ALL_HEAD(Group.ALL_STYLES, "Helmets"),
        ALL_BODY(Group.ALL_STYLES, "Bodies"),
        ALL_LEGS(Group.ALL_STYLES, "Legs"),
        ALL_SHIELD(Group.ALL_STYLES, "Shields"),
        ALL_GLOVES(Group.ALL_STYLES, "Gloves"),
        ALL_BOOTS(Group.ALL_STYLES, "Boots"),
        ALL_CAPE(Group.ALL_STYLES, "Capes"),
        ALL_NECK(Group.ALL_STYLES, "Necklaces"),
        ALL_RING(Group.ALL_STYLES, "Rings"),

        COSMETIC_HEAD(Group.COSMETIC, "Hats and masks"),
        COSMETIC_BODY(Group.COSMETIC, "Tops"),
        COSMETIC_LEGS(Group.COSMETIC, "Legs"),
        COSMETIC_GLOVES(Group.COSMETIC, "Gloves"),
        COSMETIC_BOOTS(Group.COSMETIC, "Boots"),
        COSMETIC_CAPE(Group.COSMETIC, "Capes"),
        /** Owner 29-12 "aapjes ook onder item tool backpacks": what one carries on the back instead of a cape. */
        COSMETIC_BACKPACK(Group.COSMETIC, "Backpacks"),
        COSMETIC_HELD(Group.COSMETIC, "In the hand"),
        COSMETIC_OTHER(Group.COSMETIC, "Other"),

        FOOD(Group.SUPPLIES, "Food"),
        POTIONS(Group.SUPPLIES, "Potions"),
        TELEPORTS(Group.SUPPLIES, "Teleports"),
        SUMMONING(Group.SUPPLIES, "Summoning"),

        KITS(Group.EXTRA, "Ornament kits and sets"),
        /** Owner 29-12 "itemtool moet ook optie in de pets dan battlepets hebben sorteren": the pets that fight, apart from the others. */
        BATTLE_PETS(Group.EXTRA, "Battle pets"),
        PETS(Group.EXTRA, "Pets"),
        CLUES(Group.EXTRA, "Clues"),

        TOOLS(Group.SEARCH_ONLY, ""),
        MATERIALS(Group.SEARCH_ONLY, ""),
        OTHER(Group.SEARCH_ONLY, "");

        val isGear: Boolean get() = group <= Group.ALL_STYLES && this != RUNES

        /** The small heading above the buttons of a style. */
        val part: String
            get() = when {
                group > Group.ALL_STYLES -> ""
                this == ARROWS || this == BOLTS || this == AMMO_OTHER || this == RUNES -> "Ammunition"
                name.endsWith("_NECK") || name.endsWith("_RING") -> "Jewellery"
                this <= MELEE_OTHER || this in BOWS..THROWN || this == STAFFS || this == WANDS -> "Weapons"
                else -> "Armour"
            }
    }

    /** The heading an item of a gear list stands under: best gear first, so the low levels end at the bottom. */
    enum class Section(val key: Char, val label: String) {
        L80('a', "Level 80 and higher"), L70('b', "Level 70 to 79"), L60('c', "Level 60 to 69"), L40('d', "Level 40 to 59"), L1('e', "Level 1 to 39"),
        NONE('f', "No level needed"), PLAIN('z', ""),
        /** The two pet lists: as you get him, and with a burden trinket on him. */
        PET('p', "Pets"), PET_UPGRADED('q', "Upgraded"),
    }

    enum class Style { MELEE, RANGED, MAGIC, ALL }

    fun section(category: Category, level: Int): Section =
        when {
            !category.isGear -> Section.PLAIN
            level >= 80 -> Section.L80
            level >= 70 -> Section.L70
            level >= 60 -> Section.L60
            level >= 40 -> Section.L40
            level > 0 -> Section.L1
            else -> Section.NONE
        }

    private fun words(pattern: String) = Regex(".*\\b($pattern)\\b.*")

    private val CROSSBOW = Regex(".*(crossbow|c'bow|ballista|hand cannon).*")
    private val BOW = Regex(".*(\\bbow\\b|shortbow|longbow|seercull).*")
    private val THROWN = words("darts?|throwing knife|thrownaxe|throwing axe|javelins?|chinchompa|blowpipe|atlatl|salamander|swamp lizard|tonalztics.*|toktz-xil-ul|sling")
    private val WAND = words("wand|tridents?|trident|sceptre|shadow|crook|sanguinesti staff|eye of ayak")
    private val TWO_HANDED = Regex(".*(2h sword|godsword|saradomin sword|blessed sword|colossal blade|two-handed).*")
    private val WHIP = Regex(".*(whip|tentacle).*")
    private val DAGGER = words("daggers?|claws?|keris.*|stiletto|sickle")
    private val AXE = words("axe|battleaxe|greataxe|hatchet|pickaxe|adze")
    private val SPEAR = words("spears?|hasta|halberd|scythe|polearm|harpoon|javelin|lance|trident|partisan")
    private val SWORD = Regex(".*(sword|scimitar|rapier|sabre|saber|cutlass|blade|\\bfang\\b|voidwaker|machete|darklight|silverlight|arclight|emberlight).*")
    private val MACE = Regex(".*(mace|hammer|maul|\\bclub\\b|flail|cudgel|bludgeon|anchor|cane|macuahuitl|mjolnir|tzhaar-ket-om).*")
    private val STAFF = Regex(".*(staff|crozier|stave).*")

    private val ROBE = Regex(
        ".*(\\brobes?\\b|mystic|\\bwizard|infinity|ancestral|ahrim|\\bsplitbark|zuriel|enchanted (hat|top|robe)|skeletal|lunar|ghostly|\\bmonk's\\b|\\bdruid|priest|" +
            "\\bmage|gown|\\bvirtus|akrisae|\\bstole\\b|\\bmitre\\b|dagon'hai|bloodbark|swampbark).*",
    )
    private val HIDE = Regex(
        ".*(d'hide|dragonhide|d-hide|\\bhide\\b|\\bcoif\\b|leather|studded|karil|morrigan|pernix|masori|snakeskin|frog-leather|spined|kyatt|graahk|larupia|" +
            "\\branger|\\barcher|robin hood|armadyl (helmet|chestplate|chainskirt|plateskirt)|chaps|vambraces).*",
    )
    private val BOOK = Regex(".*(\\bbook\\b|\\btome\\b|tome of|codex).*")
    private val CONQUEST = mapOf("battle-mage" to Style.MAGIC, "trickster" to Style.RANGED, "vanguard" to Style.MELEE)
    /** Held for the look, whatever little it hits. */
    private val HELD = Regex(".*(banner|\\bflag\\b|flowers|casket|\\bbell\\b|clueless scroll|carrot|chicken|magnifying glass|mouse toy|mud pie|jester stick|falconer).*")
    private val BRACELET = Regex(".*(bracelet|gauntlets|braces?\\b).*")
    private val VOID = Regex(".*\\bvoid\\b.*(top|robe|gloves).*")

    /** How good [def] is among things of its own kind and level: its attack, defence and strength together, 0-9999. */
    fun power(def: ItemDef): Int = def.bonuses.filterIndexed { i, _ -> i <= 9 || i in 14..17 }.sumOf { maxOf(it, 0) }.coerceAtMost(9_999)

    /** Which fighting style [def] is for; [Style.ALL] when it helps two styles about as much, or none of them. */
    fun style(def: ItemDef): Style {
        val b = def.bonuses
        val name = def.name.trim().lowercase()
        if (VOID.matches(name)) return Style.ALL
        // The Conquest sets: their numbers say little, their names say it all.
        CONQUEST.forEach { (set, style) -> if (name.startsWith(set)) return style }
        val melee = maxOf(b[0], b[1], b[2], 0) + maxOf(b[14], 0)
        val magic = maxOf(b[3], 0) + (maxOf(b[17], 0) + 9) / 10
        val ranged = maxOf(b[4], 0) + maxOf(b[15], 0)
        val best = maxOf(melee, magic, ranged)
        if (best > 0 && listOf(melee, magic, ranged).count { it * 2 >= best } == 1) {
            return when (best) { magic -> Style.MAGIC; ranged -> Style.RANGED; else -> Style.MELEE }
        }
        val clothes = def.equipSlot in CLOTHES
        if (best > 0 && !clothes) return Style.ALL
        val magicLevel = needs(def, Skills.MAGIC)
        val rangedLevel = needs(def, Skills.RANGED)
        return when {
            best > 0 && !ROBE.matches(name) && !HIDE.matches(name) -> Style.ALL
            magicLevel > 1 && rangedLevel <= 1 -> Style.MAGIC
            rangedLevel > 1 && magicLevel <= 1 -> Style.RANGED
            HIDE.matches(name) -> Style.RANGED
            ROBE.matches(name) -> Style.MAGIC
            // Metal: it guards and it hinders magic and ranged.
            clothes || b[3] < 0 || b[4] < 0 -> Style.MELEE
            else -> Style.ALL
        }
    }

    /** The backpacks, the Bonesack and the six monkeys of Monkey Madness II; Ava's devices stay with the ranged capes. */
    private val BACKPACK = Regex(".*backpack.*|bonesack.*|(karamjan|zombie|maniacal|skeleton|princely) monkey|kruk jr\\.?")

    private val CLOTHES = setOf(EquipmentType.HEAD.id, EquipmentType.CHEST.id, EquipmentType.LEGS.id)

    fun needs(def: ItemDef, skill: Int): Int = def.skillReqs?.getOrDefault(skill.toByte(), 0.toByte())?.toInt() ?: 0

    /** A robe or a leather piece without any bonus is still found with the robes and the leather, not with the party hats. */
    private fun isPlain(def: ItemDef): Boolean = def.bonuses.all { it == 0 } && AdminItems.requirement(def) == 0

    fun gear(def: ItemDef): Category {
        val name = def.name.trim().lowercase()
        val plain = isPlain(def)
        // A skill hood asks level 99 and does nothing: it goes with the hats.
        val plainLook = def.bonuses.all { it == 0 }
        val style = style(def)
        fun pick(melee: Category, ranged: Category, magic: Category, all: Category) =
            when (style) { Style.MELEE -> melee; Style.RANGED -> ranged; Style.MAGIC -> magic; Style.ALL -> all }
        fun clothes(cosmetic: Category, melee: Category, ranged: Category, magic: Category, all: Category) =
            if (plainLook && !ROBE.matches(name) && !HIDE.matches(name)) cosmetic else pick(melee, ranged, magic, all)
        return when (def.equipSlot) {
            EquipmentType.WEAPON.id -> if (plain && !STAFF.matches(name) || HELD.matches(name)) Category.COSMETIC_HELD else weapon(def, name)
            EquipmentType.AMMO.id -> when {
                name.contains("arrow") -> Category.ARROWS
                name.contains("bolt") -> Category.BOLTS
                else -> Category.AMMO_OTHER
            }
            EquipmentType.HEAD.id -> clothes(Category.COSMETIC_HEAD, Category.MELEE_HEAD, Category.RANGED_HEAD, Category.MAGIC_HEAD, Category.ALL_HEAD)
            EquipmentType.CHEST.id -> clothes(Category.COSMETIC_BODY, Category.MELEE_BODY, Category.RANGED_BODY, Category.MAGIC_BODY, Category.ALL_BODY)
            EquipmentType.LEGS.id -> clothes(Category.COSMETIC_LEGS, Category.MELEE_LEGS, Category.RANGED_LEGS, Category.MAGIC_LEGS, Category.ALL_LEGS)
            EquipmentType.GLOVES.id -> if (plainLook && BRACELET.matches(name)) Category.ALL_GLOVES else clothes(Category.COSMETIC_GLOVES, Category.MELEE_GLOVES, Category.RANGED_GLOVES, Category.MAGIC_GLOVES, Category.ALL_GLOVES)
            EquipmentType.BOOTS.id -> clothes(Category.COSMETIC_BOOTS, Category.MELEE_BOOTS, Category.RANGED_BOOTS, Category.MAGIC_BOOTS, Category.ALL_BOOTS)
            EquipmentType.SHIELD.id -> when {
                BOOK.matches(name) -> Category.BOOKS
                plain -> Category.COSMETIC_HELD
                else -> pick(Category.MELEE_SHIELD, Category.RANGED_SHIELD, Category.MAGIC_SHIELD, Category.ALL_SHIELD)
            }
            EquipmentType.CAPE.id -> if (BACKPACK.matches(name)) Category.COSMETIC_BACKPACK else if (plain) Category.COSMETIC_CAPE else pick(Category.MELEE_CAPE, Category.RANGED_CAPE, Category.MAGIC_CAPE, Category.ALL_CAPE)
            EquipmentType.AMULET.id -> pick(Category.MELEE_NECK, Category.RANGED_NECK, Category.MAGIC_NECK, Category.ALL_NECK)
            EquipmentType.RING.id -> pick(Category.MELEE_RING, Category.RANGED_RING, Category.MAGIC_RING, Category.ALL_RING)
            else -> Category.COSMETIC_OTHER
        }
    }

    /** The name says it best; the weapon type (which attack tab it opens) decides what has a name of its own. */
    private fun weapon(def: ItemDef, name: String): Category {
        val style = style(def)
        val type = def.weaponType
        val requirement = AdminItems.requirement(def)
        return when {
            CROSSBOW.matches(name) || type == 17 -> Category.CROSSBOWS
            BOW.matches(name) -> Category.BOWS
            THROWN.matches(name) && style != Style.MELEE || type in 18..19 || type == 21 -> Category.THROWN
            type == 16 -> Category.BOWS
            WAND.matches(name) && (style != Style.MELEE || type == 1) -> Category.WANDS
            STAFF.matches(name) || type == 1 || type == 26 && style == Style.MAGIC -> Category.STAFFS
            TWO_HANDED.matches(name) || type == 7 -> Category.TWO_HANDED
            WHIP.matches(name) || type == 11 -> Category.WHIPS
            AXE.matches(name) -> Category.AXES
            DAGGER.matches(name) || type == 9 || type == 28 -> Category.DAGGERS
            SPEAR.matches(name) || type in 14..15 || type == 22 -> Category.SPEARS
            MACE.matches(name) -> Category.MACES
            SWORD.matches(name) || type in 5..6 -> Category.SWORDS
            type == 2 || type == 4 -> Category.AXES
            type == 8 || type == 10 -> Category.MACES
            style == Style.MAGIC -> Category.STAFFS
            style == Style.RANGED -> Category.THROWN
            requirement == 0 && def.bonuses.take(3).sum() + def.bonuses[14] < 15 -> Category.COSMETIC_HELD
            else -> Category.MELEE_OTHER
        }
    }
}
