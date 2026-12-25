package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.calculateAndSetCombatLevel
import gg.rsmod.plugins.content.combat.getCombatTarget
import kotlin.random.Random

/**
 * FOTOSTUDIO-DMM-DRUKTE (owner 10-12 + 18-12): the Photo Studio as a busy Deadman server - 22 bots, five gear tiers
 * (1 defence pure / 20 defence / 42 defence void / 70 defence / maxed), each in cheap, mid or high gear, and bots that pick a random
 * monster by themselves and walk around.
 *
 * Donor (DEELS): 2009scape CombatBotAssembler.kt:16-41 (Tier -> levels + gear per tier) and PvMBots.java:32-90 (AttackNpcsInRadius:
 * a random valid npc in a radius, not one already fighting outside multi). Their gear is 2009-era, so the kits below are OSRS-DMM gear.
 */
object PhotoCrowd {
    enum class Tier(val key: String, val label: String, val attack: Int, val strength: Int, val defence: Int, val hitpoints: Int,
        val ranged: Int, val magic: Int, val prayer: Int, val weight: Int) {
        PURE("pure", "1 def pure", 60, 99, 1, 85, 99, 94, 52, 15),
        DEF20("20", "20 def", 70, 85, 20, 75, 80, 75, 43, 20),
        VOID("void", "42 def void", 75, 90, 42, 85, 90, 94, 44, 20),
        DEF70("70", "70 def", 85, 90, 70, 90, 90, 94, 70, 25),
        MAXED("max", "Maxed", 99, 99, 99, 99, 99, 99, 99, 20),
    }

    enum class Budget(val key: String, val label: String, val weight: Int) {
        CHEAP("cheap", "cheap", 45), MID("mid", "mid", 35), HIGH("high", "high", 20),
    }

    /** One look: every worn item (the slot comes from the item definition); ammo gets a stack. */
    class Kit(val style: String, vararg val items: Int)

    private const val AMMO_STACK = 1000

    private val VOID_BASE = intArrayOf(Items.VOID_KNIGHT_TOP, Items.VOID_KNIGHT_ROBE, Items.VOID_KNIGHT_GLOVES)
    private val ELITE_BASE = intArrayOf(Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_KNIGHT_ROBE, Items.VOID_KNIGHT_GLOVES)

    val KITS: Map<Tier, Map<Budget, List<Kit>>> = mapOf(
        Tier.PURE to mapOf(
            Budget.CHEAP to listOf(
                Kit("melee", Items.COIF, Items.AMULET_OF_STRENGTH, Items.LEATHER_BODY, Items.LEATHER_VAMBRACES, Items.RUNE_SCIMITAR,
                    Items.ZAMORAK_ROBE_LEGS, Items.CLIMBING_BOOTS, Items.RED_CAPE),
                Kit("range", Items.COIF, Items.AMULET_OF_POWER, Items.LEATHER_BODY, Items.GREEN_DHIDE_CHAPS, Items.GREEN_DHIDE_VAMBRACES,
                    Items.MAPLE_SHORTBOW, Items.MITHRIL_ARROW, Items.SNAKESKIN_BOOTS),
            ),
            Budget.MID to listOf(
                Kit("melee", Items.COIF, Items.AMULET_OF_GLORY, Items.ZAMORAK_CAPE, Items.DRAGON_SCIMITAR, Items.ZAMORAK_ROBE_TOP,
                    Items.BLACK_DHIDE_CHAPS, Items.GLOVES_7462, Items.CLIMBING_BOOTS),
                Kit("range", Items.COIF, Items.AMULET_OF_GLORY, Items.AVAS_ACCUMULATOR, Items.LEATHER_BODY, Items.BLACK_DHIDE_CHAPS,
                    Items.BLACK_DHIDE_VAMBRACES, Items.MAGIC_SHORTBOW, Items.RUNE_ARROW, Items.SNAKESKIN_BOOTS),
            ),
            Budget.HIGH to listOf(
                Kit("melee", Items.FIRE_CAPE, Items.AMULET_OF_TORTURE, Items.ARMADYL_GODSWORD, Items.ZAMORAK_ROBE_TOP,
                    Items.BLACK_DHIDE_CHAPS, Items.GLOVES_7462, Items.CLIMBING_BOOTS, Items.BERSERKER_RING_I),
                Kit("melee", Items.FIRE_CAPE, Items.AMULET_OF_FURY, Items.DRAGON_CLAWS, Items.ZAMORAK_ROBE_TOP,
                    Items.BLACK_DHIDE_CHAPS, Items.GLOVES_7462, Items.CLIMBING_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", Items.COIF, Items.NECKLACE_OF_ANGUISH, Items.AVAS_ASSEMBLER, Items.LEATHER_BODY, Items.BLACK_DHIDE_CHAPS,
                    Items.GLOVES_7462, Items.ARMADYL_CROSSBOW, Items.DRAGON_BOLTS_E, Items.CLIMBING_BOOTS),
            ),
        ),
        Tier.DEF20 to mapOf(
            Budget.CHEAP to listOf(
                Kit("melee", Items.IRON_FULL_HELM, Items.STEEL_PLATEBODY, Items.IRON_PLATELEGS, Items.MITHRIL_SCIMITAR,
                    Items.AMULET_OF_STRENGTH, Items.LEATHER_VAMBRACES, Items.CLIMBING_BOOTS, Items.RED_CAPE),
                Kit("range", Items.COIF, Items.STUDDED_BODY, Items.STUDDED_CHAPS, Items.LEATHER_VAMBRACES, Items.WILLOW_SHORTBOW,
                    Items.IRON_ARROW, Items.AMULET_OF_ACCURACY),
            ),
            Budget.MID to listOf(
                Kit("melee", Items.COIF, Items.AMULET_OF_GLORY, Items.ZAMORAK_CAPE, Items.DRAGON_SCIMITAR, Items.STUDDED_BODY,
                    Items.BLACK_DHIDE_CHAPS, Items.GLOVES_7462, Items.CLIMBING_BOOTS, Items.WARRIOR_RING),
                Kit("range", Items.COIF, Items.AMULET_OF_GLORY, Items.AVAS_ACCUMULATOR, Items.STUDDED_BODY, Items.BLACK_DHIDE_CHAPS,
                    Items.BLACK_DHIDE_VAMBRACES, Items.MAGIC_SHORTBOW, Items.RUNE_ARROW, Items.SNAKESKIN_BOOTS),
            ),
            Budget.HIGH to listOf(
                Kit("melee", Items.FIRE_CAPE, Items.AMULET_OF_FURY, Items.ABYSSAL_WHIP, Items.DRAGON_DEFENDER, Items.STUDDED_BODY,
                    Items.BLACK_DHIDE_CHAPS, Items.GLOVES_7462, Items.CLIMBING_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", Items.AVAS_ASSEMBLER, Items.NECKLACE_OF_ANGUISH, Items.COIF, Items.STUDDED_BODY, Items.BLACK_DHIDE_CHAPS,
                    Items.GLOVES_7462, Items.ARMADYL_CROSSBOW, Items.DRAGON_BOLTS_E, Items.ARCHERS_RING),
            ),
        ),
        Tier.VOID to mapOf(
            Budget.CHEAP to listOf(
                Kit("melee", *VOID_BASE, Items.VOID_MELEE_HELM, Items.RUNE_SCIMITAR, Items.RUNE_KITESHIELD, Items.AMULET_OF_STRENGTH,
                    Items.CLIMBING_BOOTS, Items.RED_CAPE),
                Kit("range", *VOID_BASE, Items.VOID_RANGER_HELM, Items.MAGIC_SHORTBOW, Items.ADAMANT_ARROW, Items.AMULET_OF_POWER,
                    Items.SNAKESKIN_BOOTS, Items.AVAS_ACCUMULATOR),
            ),
            Budget.MID to listOf(
                Kit("melee", *VOID_BASE, Items.VOID_MELEE_HELM, Items.ABYSSAL_WHIP, Items.DRAGON_DEFENDER, Items.AMULET_OF_GLORY,
                    Items.FIRE_CAPE, Items.DRAGON_BOOTS, Items.BERSERKER_RING),
                Kit("range", *VOID_BASE, Items.VOID_RANGER_HELM, Items.RUNE_CROSSBOW, Items.DIAMOND_BOLTS_E, Items.SPIRIT_SHIELD,
                    Items.AMULET_OF_GLORY, Items.AVAS_ACCUMULATOR, Items.SNAKESKIN_BOOTS),
                Kit("mage", *VOID_BASE, Items.VOID_MAGE_HELM, Items.TRIDENT_OF_THE_SWAMP, Items.MAGES_BOOK, Items.AMULET_OF_GLORY,
                    Items.IMBUED_ZAMORAK_CAPE, Items.INFINITY_BOOTS),
            ),
            Budget.HIGH to listOf(
                Kit("melee", *ELITE_BASE, Items.VOID_MELEE_HELM, Items.ARMADYL_GODSWORD, Items.AMULET_OF_TORTURE, Items.INFERNAL_CAPE,
                    Items.PRIMORDIAL_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", *ELITE_BASE, Items.VOID_RANGER_HELM, Items.ARMADYL_CROSSBOW, Items.DRAGON_BOLTS_E, Items.SPIRIT_SHIELD,
                    Items.NECKLACE_OF_ANGUISH, Items.AVAS_ASSEMBLER, Items.PEGASIAN_BOOTS),
                Kit("mage", *ELITE_BASE, Items.VOID_MAGE_HELM, Items.SANGUINESTI_STAFF, Items.BOOK_OF_DARKNESS, Items.OCCULT_NECKLACE,
                    Items.IMBUED_ZAMORAK_CAPE, Items.ETERNAL_BOOTS),
            ),
        ),
        Tier.DEF70 to mapOf(
            Budget.CHEAP to listOf(
                Kit("melee", Items.RUNE_FULL_HELM, Items.RUNE_PLATEBODY, Items.RUNE_PLATELEGS, Items.RUNE_KITESHIELD, Items.RUNE_SCIMITAR,
                    Items.AMULET_OF_GLORY, Items.CLIMBING_BOOTS, Items.RED_CAPE),
                Kit("range", Items.COIF, Items.BLACK_DHIDE_BODY, Items.BLACK_DHIDE_CHAPS, Items.BLACK_DHIDE_VAMBRACES, Items.MAGIC_SHORTBOW,
                    Items.RUNE_ARROW, Items.AMULET_OF_POWER, Items.SNAKESKIN_BOOTS, Items.AVAS_ACCUMULATOR),
                Kit("mage", Items.MYSTIC_HAT, Items.MYSTIC_ROBE_TOP, Items.MYSTIC_ROBE_BOTTOM, Items.TRIDENT_OF_THE_SWAMP,
                    Items.AMULET_OF_POWER, Items.ZAMORAK_CAPE, Items.INFINITY_BOOTS),
            ),
            Budget.MID to listOf(
                Kit("melee", Items.HELM_OF_NEITIZNOT, Items.FIGHTER_TORSO, Items.DRAGON_PLATELEGS, Items.ABYSSAL_WHIP, Items.DRAGON_DEFENDER,
                    Items.AMULET_OF_FURY, Items.FIRE_CAPE, Items.GLOVES_7462, Items.DRAGON_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", Items.KARILS_COIF, Items.KARILS_TOP, Items.BLACK_DHIDE_CHAPS, Items.RUNE_CROSSBOW, Items.DIAMOND_BOLTS_E,
                    Items.SPIRIT_SHIELD, Items.AMULET_OF_GLORY, Items.GLOVES_7462, Items.AVAS_ACCUMULATOR, Items.SNAKESKIN_BOOTS),
                Kit("mage", Items.AHRIMS_HOOD, Items.AHRIMS_ROBE_TOP, Items.AHRIMS_ROBE_SKIRT, Items.TRIDENT_OF_THE_SWAMP, Items.MAGES_BOOK,
                    Items.AMULET_OF_GLORY, Items.IMBUED_ZAMORAK_CAPE, Items.GLOVES_7462, Items.INFINITY_BOOTS),
            ),
            Budget.HIGH to listOf(
                Kit("melee", Items.HELM_OF_NEITIZNOT, Items.BANDOS_CHESTPLATE, Items.BANDOS_TASSETS, Items.DRAGON_CLAWS,
                    Items.AMULET_OF_TORTURE, Items.INFERNAL_CAPE, Items.FEROCIOUS_GLOVES, Items.PRIMORDIAL_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", Items.ARMADYL_HELMET, Items.ARMADYL_CHESTPLATE, Items.ARMADYL_CHAINSKIRT, Items.ARMADYL_CROSSBOW,
                    Items.DRAGON_BOLTS_E, Items.DRAGONFIRE_SHIELD, Items.NECKLACE_OF_ANGUISH, Items.AVAS_ASSEMBLER, Items.GLOVES_7462,
                    Items.PEGASIAN_BOOTS, Items.ARCHERS_RING),
                Kit("mage", Items.AHRIMS_HOOD, Items.AHRIMS_ROBE_TOP, Items.AHRIMS_ROBE_SKIRT, Items.SANGUINESTI_STAFF,
                    Items.BOOK_OF_DARKNESS, Items.OCCULT_NECKLACE, Items.IMBUED_ZAMORAK_CAPE, Items.TORMENTED_BRACELET, Items.ETERNAL_BOOTS,
                    Items.MAGUS_RING),
            ),
        ),
        Tier.MAXED to mapOf(
            Budget.CHEAP to listOf(
                Kit("melee", Items.HELM_OF_NEITIZNOT, Items.FIGHTER_TORSO, Items.DRAGON_PLATELEGS, Items.ABYSSAL_WHIP, Items.DRAGON_DEFENDER,
                    Items.AMULET_OF_GLORY, Items.FIRE_CAPE, Items.GLOVES_7462, Items.DRAGON_BOOTS),
                Kit("range", Items.COIF, Items.BLACK_DHIDE_BODY, Items.BLACK_DHIDE_CHAPS, Items.BLACK_DHIDE_VAMBRACES, Items.RUNE_CROSSBOW,
                    Items.DIAMOND_BOLTS_E, Items.SPIRIT_SHIELD, Items.AMULET_OF_GLORY, Items.AVAS_ACCUMULATOR, Items.SNAKESKIN_BOOTS),
                Kit("mage", Items.MYSTIC_HAT, Items.MYSTIC_ROBE_TOP, Items.MYSTIC_ROBE_BOTTOM, Items.TRIDENT_OF_THE_SWAMP,
                    Items.MAGES_BOOK, Items.AMULET_OF_GLORY, Items.IMBUED_ZAMORAK_CAPE, Items.INFINITY_BOOTS),
            ),
            Budget.MID to listOf(
                Kit("melee", Items.DHAROKS_HELM, Items.DHAROKS_PLATEBODY, Items.DHAROKS_PLATELEGS, Items.DHAROKS_GREATAXE,
                    Items.AMULET_OF_FURY, Items.FIRE_CAPE, Items.GLOVES_7462, Items.DRAGON_BOOTS, Items.BERSERKER_RING_I),
                Kit("range", Items.KARILS_COIF, Items.KARILS_TOP, Items.BLACK_DHIDE_CHAPS, Items.DARK_BOW, Items.DRAGON_ARROW,
                    Items.AMULET_OF_FURY, Items.AVAS_ASSEMBLER, Items.GLOVES_7462, Items.SNAKESKIN_BOOTS),
                Kit("mage", Items.AHRIMS_HOOD, Items.AHRIMS_ROBE_TOP, Items.AHRIMS_ROBE_SKIRT, Items.TRIDENT_OF_THE_SWAMP, Items.MAGES_BOOK,
                    Items.OCCULT_NECKLACE, Items.IMBUED_ZAMORAK_CAPE, Items.GLOVES_7462, Items.INFINITY_BOOTS),
            ),
            Budget.HIGH to listOf(
                Kit("melee", Items.TORVA_FULL_HELM, Items.TORVA_PLATEBODY, Items.TORVA_PLATELEGS, Items.OSMUMTENS_FANG,
                    Items.AVERNIC_DEFENDER, Items.AMULET_OF_RANCOUR, Items.INFERNAL_MAX_CAPE, Items.FEROCIOUS_GLOVES,
                    Items.PRIMORDIAL_BOOTS, Items.ULTOR_RING),
                Kit("range", Items.MASORI_MASK_F, Items.MASORI_BODY_F, Items.MASORI_CHAPS_F, Items.TWISTED_BOW, Items.DRAGON_ARROW,
                    Items.NECKLACE_OF_ANGUISH, Items.DIZANAS_QUIVER, Items.ZARYTE_VAMBRACES, Items.PEGASIAN_BOOTS, Items.VENATOR_RING),
                Kit("mage", Items.ANCESTRAL_HAT, Items.ANCESTRAL_ROBE_TOP, Items.ANCESTRAL_ROBE_BOTTOM, Items.SANGUINESTI_STAFF,
                    Items.ELIDINIS_WARD, Items.OCCULT_NECKLACE, Items.IMBUED_ZAMORAK_CAPE, Items.TORMENTED_BRACELET, Items.ETERNAL_BOOTS,
                    Items.MAGUS_RING),
            ),
        ),
    )

    /** Names the way players pick them (never an existing account: PhotoStudio adds a number when a name is taken). */
    val NAMES = listOf(
        "Ashen Vale", "Mire Rowan", "Rook Ember", "Vera Flint", "Kestrel Oak", "Grim Talon", "Lune Barrow", "Quill Mercy", "Hollow Pike", "Riven Ash",
        "Wick Thane", "Tansy Rook", "Spec Bot", "Rng Carried", "Dry Again", "One More Kc", "No Teles", "Ge Goblin", "Lvl 3 Lenny", "Sir Whiffs",
        "Tank Tess", "Brew Sipper", "Sharkbait", "Lobster Bob", "Freeze Kid", "Tb Denied", "Off Prayer", "Max Eventual", "Afk Annie", "Tick Eater",
        "Bank Stander", "Ditch Hopper", "Loot Gremlin", "Old School Ed", "Yew Wife", "Coal Train", "Big Hitz", "Zero Dmg", "Low Hp Larry", "Runs Off",
        "Mum Says Hi", "Nightshift", "Dino Nuggs", "Cabbage Lord", "Wet Socks",
    )

    fun tier(key: String?): Tier? = Tier.values().firstOrNull { it.key == key }
    fun budget(key: String?): Budget? = Budget.values().firstOrNull { it.key == key }

    fun <T> weighted(values: Array<T>, weight: (T) -> Int, random: Random = Random): T {
        var roll = random.nextInt(values.sumOf(weight))
        for (v in values) {
            roll -= weight(v)
            if (roll < 0) return v
        }
        return values.last()
    }

    /** "mix" (or anything unknown) = a weighted random tier / budget like a busy DMM world. */
    fun pickTier(key: String?, random: Random = Random): Tier = tier(key) ?: weighted(Tier.values(), { it.weight }, random)
    fun pickBudget(key: String?, random: Random = Random): Budget = budget(key) ?: weighted(Budget.values(), { it.weight }, random)

    /** Levels of the tier (other skills stay 99), hitpoints full, combat level redrawn. */
    fun applyLevels(actor: Client, tier: Tier) {
        val levels = mapOf(Skills.ATTACK to tier.attack, Skills.STRENGTH to tier.strength, Skills.DEFENCE to tier.defence,
            Skills.CONSTITUTION to tier.hitpoints, Skills.RANGED to tier.ranged, Skills.MAGIC to tier.magic, Skills.PRAYER to tier.prayer)
        levels.forEach { (skill, level) -> actor.skills.setBaseLevel(skill, level) }
        actor.setCurrentLifepoints(actor.getMaximumLifepoints())
        actor.setCurrentPrayerPoints(actor.skills.getMaxLevel(Skills.PRAYER))
        actor.calculateAndSetCombatLevel()
    }

    /** Wears [kit] on [actor]: every slot cleared first, each item in the slot its definition names, no shield under a 2h weapon. */
    fun wear(actor: Client, kit: Kit) {
        val defs = actor.world.definitions
        EquipmentType.values.forEach { actor.equipment[it.id] = null }
        var twoHanded = false
        kit.items.forEach { id ->
            val def = defs.getNullable(ItemDef::class.java, id) ?: return@forEach
            val slot = def.equipSlot
            if (slot < 0) return@forEach
            if (slot == EquipmentType.WEAPON.id && def.equipType == 5) twoHanded = true
            actor.equipment[slot] = Item(id, if (slot == EquipmentType.AMMO.id) AMMO_STACK else 1)
        }
        if (twoHanded) actor.equipment[EquipmentType.SHIELD.id] = null
    }

    fun kitFor(tier: Tier, budget: Budget, random: Random = Random): Kit = KITS.getValue(tier).getValue(budget).random(random)

    /** Skull colours a busy DMM world shows: most players unskulled, some low risk, a few high. */
    private val SKULL_ROLL = listOf("off" to 40, "bronze" to 15, "white" to 15, "green" to 12, "blue" to 10, "red" to 8)

    fun randomSkull(random: Random = Random): String {
        var roll = random.nextInt(SKULL_ROLL.sumOf { it.second })
        for ((colour, weight) in SKULL_ROLL) {
            roll -= weight
            if (roll < 0) return colour
        }
        return "off"
    }

    /** A random monster [actor] may attack right now, like 2009scape's AttackNpcsInRadius; null = none around. */
    fun randomTarget(actor: Client, radius: Int, allowed: (Npc) -> Boolean, random: Random = Random): Npc? {
        val origin = actor.tile
        val candidates = actor.world.npcs.entries.filterNotNull().asSequence()
            .filter { it.tile.height == origin.height && it.tile.isWithinRadius(origin, radius) }
            .filter { it.isSpawned() && it.isAlive() && !it.invisible && it.lock.canBeAttacked() }
            .filter { it.def.isAttackable() && it.combatDef.lifepoints != -1 }
            .filter { allowed(it) }
            .toList()
        return candidates.randomOrNull(random)
    }

    /** True when [actor] stands still and has nothing to do (no fight, no walk). */
    fun idle(actor: Client): Boolean = actor.isAlive() && actor.getCombatTarget() == null && !actor.hasMoveDestination()

    /** A walkable tile within [radius] of [anchor] for an idle bot to stroll to. */
    fun strollTile(actor: Client, anchor: Tile, radius: Int, canStand: (Tile) -> Boolean, random: Random = Random): Tile? {
        repeat(6) {
            val tile = anchor.transform(random.nextInt(-radius, radius + 1), random.nextInt(-radius, radius + 1), 0)
            if (tile != actor.tile && canStand(tile)) return tile
        }
        return null
    }
}
