package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.RenderAnimations
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Entry
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Kind
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Section
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Shop
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Store
import gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets

/**
 * VENSTERS-667-STIJL-0101 (owner 2-1-2027: both stores "Ja, allebei bouwen"): what the client needs to draw the 78 Store and the Deadman Store
 * (RspsStoreWindow: the approved drawings, categories, scrolling, the character that wears the item). Two texts, put on components the window no
 * longer draws: the catalogue of the open tab ([catalogue], in pieces) and everything that differs per player ([state]).
 */
object StoreWindow {
    /** Between the fields of an entry and between two entries; in no name of an item. */
    private const val FIELD = '~'
    private const val ENTRY = '^'

    /** Longest piece of the catalogue in one text: the client reads a packet of at most 15,000 bytes. */
    const val PIECE = 6_000

    /** The numbers of a click on the picture (RspsStoreWindow.ASK_): an entry of the open tab, a tab, or the button at the bottom left. */
    const val ASK_TAB = 1_000
    const val ASK_MORE = 1_010

    private const val NO_ARMS = 1
    private const val NO_HEAD = 2
    private const val NO_BEARD = 4
    private const val NO_HANDS = 8
    private const val MASK_HAIR = 16

    private const val WEAPON = 3
    private const val UNARMED = 1426
    private const val SKILL_NAMES = 680
    private const val STANCE_PARAM = 644
    private const val MASK_PARAM = 625

    /** The places of the body a player shows; anything else is drawn by itself. */
    private val WORN = setOf(0, 1, 2, WEAPON, 4, 5, 7, 9, 10)

    /** The categories of the Deadman Store; the 78 Store has those of [Section]. */
    enum class DeadmanSection(val label: String) {
        ARMOUR("Armour"),
        WEAPONS("Weapons"),
        RINGS("Rings"),
        DEFENDERS("Defenders"),
        UTILITY("Utility"),
    }

    private class Kit(val name: String, val section: DeadmanSection, val info: String)

    /** The Deadman kits by the short names of the drawing, and what they are for. */
    private val DEADMAN_KITS =
        mapOf(
            Items.ELDER_CHAOS_ROBES_ORNAMENT_KIT to Kit("Elder chaos kit", DeadmanSection.ARMOUR, "For your Elder chaos robes"),
            Items.DAGONHAI_ROBES_ORNAMENT_KIT to Kit("Dagon'hai kit", DeadmanSection.ARMOUR, "For your Dagon'hai robes"),
            OsrsOrnaments2012.VOID_KIT to Kit("Shattered void kit", DeadmanSection.ARMOUR, "For your Void Knight set"),
            OsrsOrnaments2012.MYSTIC_KIT to Kit("Shattered mystic kit", DeadmanSection.ARMOUR, "For your Mystic robes"),
            OsrsOrnaments2012.ARMADYL_KIT to Kit("Armadyl kit", DeadmanSection.ARMOUR, "For your Armadyl armour"),
            OsrsOrnaments2012.BANDOS_KIT to Kit("Bandos kit", DeadmanSection.ARMOUR, "For your Bandos armour"),
            OsrsOrnaments2012.BOUNTY_HUNTER_KIT to Kit("Bounty hunter kit", DeadmanSection.ARMOUR, "For torso and Neitiznot helm"),
            Items.HEAVY_BALLISTA_ORNAMENT_KIT to Kit("Heavy ballista kit", DeadmanSection.WEAPONS, "For your Heavy ballista"),
            OsrsOrnaments2012.VARIETY_KIT to Kit("Shattered relics kit", DeadmanSection.WEAPONS, "For whip, book or crossbow"),
            OsrsOrnaments2012.DRAGON_CLAWS_KIT to Kit("Dragon claws kit", DeadmanSection.WEAPONS, "For your Dragon claws"),
            OsrsOrnaments2012.DRAGON_WARHAMMER_KIT to Kit("Dragon warhammer kit", DeadmanSection.WEAPONS, "For your Dragon warhammer"),
            OsrsOrnaments2012.ELDER_MAUL_KIT to Kit("Elder maul kit", DeadmanSection.WEAPONS, "For your Elder maul"),
            OsrsOrnaments2012.DEMONIC_STAFF_KIT to Kit("Demonic staff kit", DeadmanSection.WEAPONS, "For your Iban's staff"),
            OsrsOrnaments2012.DEMONIC_TRIDENT_KIT to Kit("Demonic trident kit", DeadmanSection.WEAPONS, "For your Trident"),
        )

    /** What the useful things do; gear says its level and the rest where it is worn. */
    private val USES =
        mapOf(
            Items.RUNE_POUCH to "Holds your runes",
            Items.INFERNO_ADZE to "Axe and pickaxe in one",
            Items.DICE_BAG to "Holds your dice",
            Items.COOKING_GAUNTLETS to "You burn less food",
            Items.GOLDSMITH_GAUNTLETS to "More XP from gold bars",
            Sacks.SEED_BOX to "Holds your seeds",
            DmmItems.ETERNAL_TELEPORT_CRYSTAL to "A teleport crystal that never runs out",
            DmmItems.BOOK_OF_THE_DEAD to "Teleports around Kourend",
        )

    private fun def(
        definitions: DefinitionSet,
        item: Int,
    ): ItemDef? = definitions.getNullable(ItemDef::class.java, item)

    private fun nameOf(
        definitions: DefinitionSet,
        item: Int,
    ): String = (def(definitions, item)?.name ?: "item $item").replace(" (uncharged)", "")

    /** Number of the category button; 0 is All. */
    fun category(
        entry: Entry,
        definitions: DefinitionSet,
    ): Int =
        if (entry.shop != Shop.DEADMAN) {
            StoreCatalogue.section(entry).ordinal
        } else {
            1 + (DEADMAN_KITS[entry.purchaseItem]?.section ?: when (def(definitions, entry.purchaseItem)?.equipSlot) {
                12 -> DeadmanSection.RINGS
                5 -> DeadmanSection.DEFENDERS
                WEAPON -> DeadmanSection.WEAPONS
                -1, null -> DeadmanSection.UTILITY
                else -> DeadmanSection.ARMOUR
            }).ordinal
        }

    /** A kit for one thing is called by what it makes (Armadyl godsword (or)), one for more by its own name without "ornament". */
    fun name(
        entry: Entry,
        definitions: DefinitionSet,
    ): String =
        when {
            entry.shop == Shop.DEADMAN && entry.purchaseItem in DEADMAN_KITS -> DEADMAN_KITS.getValue(entry.purchaseItem).name
            entry.kind == Kind.KIT && entry.previewItems.size > 1 -> nameOf(definitions, entry.purchaseItem).replace(" ornament", "")
            entry.kind == Kind.KIT -> nameOf(definitions, entry.previewItems.first())
            else -> nameOf(definitions, entry.purchaseItem)
        }

    fun info(
        entry: Entry,
        definitions: DefinitionSet,
    ): String {
        val item = entry.purchaseItem
        val worn = def(definitions, entry.previewItems.first())
        val section = StoreCatalogue.section(entry)
        val kits = entry.kitsPerPurchase { def(definitions, it)?.equipSlot ?: -1 }
        return when {
            item in DEADMAN_KITS -> DEADMAN_KITS.getValue(item).info
            kits > 1 -> "$kits kits, one for every piece"
            entry.kind == Kind.KIT -> {
                val base = nameOf(definitions, entry.requiredBaseItems.first())
                if (section == Section.GEAR) "Upgrades your $base" else "New look for your $base"
            }
            entry.kind == Kind.UPGRADE -> "Swap your ${nameOf(definitions, entry.requiredBaseItems.first())}"
            entry.kind == Kind.UNLOCK -> StoreCatalogue.otherPrice(entry)?.let { "Or %,d Loyalty Points".format(java.util.Locale.US, it.price) } ?: "Look for your max cape"
            item in USES -> USES.getValue(item)
            BurdenTrinkets.tier(item) != null -> BurdenTrinkets.tier(item)!!.let { "+${it.slots} slots, level ${it.summoningLevel} Summoning" }
            section == Section.PETS -> "Follows you around"
            section == Section.GEAR || entry.shop == Shop.DEADMAN -> requirement(definitions, worn) ?: place(worn?.equipSlot)
            else -> place(worn?.equipSlot)
        }
    }

    private fun requirement(
        definitions: DefinitionSet,
        def: ItemDef?,
    ): String? =
        def?.skillReqs?.byte2ByteEntrySet()?.maxByOrNull { it.byteValue }?.takeIf { it.byteValue > 1 }
            ?.let { "Requires ${it.byteValue} ${definitions.get(EnumDef::class.java, SKILL_NAMES).getString(it.byteKey.toInt())}" }

    private fun place(slot: Int?): String =
        when (slot) {
            0 -> "Worn on your head"
            1 -> "Worn on your back"
            2 -> "Worn round your neck"
            WEAPON, 5 -> "Held in your hand"
            4 -> "Worn on your body"
            7 -> "Worn on your legs"
            9 -> "Worn on your hands"
            10 -> "Worn on your feet"
            12 -> "Worn on your finger"
            else -> "Goes to your backpack"
        }

    /** What the character wears: of every place the first item, as slot.item.hides.stance; an item that is worn nowhere is shown by itself. */
    fun pieces(
        entry: Entry,
        definitions: DefinitionSet,
        female: Boolean,
    ): String {
        val worn = entry.previewItems.mapNotNull { def(definitions, it) }.distinctBy { it.equipSlot }.filter { it.equipSlot in WORN }
        if (worn.isEmpty()) return "-1.${entry.previewItems.first()}.0.$UNARMED"
        // A kit for a whip, a book or a crossbow: the weapon; its book goes in the other hand.
        return worn.joinToString(",") { d ->
            val hides = (if (d.removeArms) NO_ARMS else 0) or (if (d.removeHead) NO_HEAD else 0) or (if (d.removeBeard) NO_BEARD else 0) or
                (if (d.removeHands) NO_HANDS else 0) or (if (d.params[MASK_PARAM] == 1) MASK_HAIR else 0)
            val stance = if (d.equipSlot == WEAPON) RenderAnimations.forWeapon(d.id, female) ?: d.params[STANCE_PARAM] as? Int ?: UNARMED else UNARMED
            "${d.equipSlot}.${d.id}.$hides.$stance"
        }
    }

    /** The picture on the tile: what you get, not the scroll it comes as. */
    private fun icon(entry: Entry): Int = if (entry.purchaseItem == OsrsOrnaments2012.VOID_KIT) OsrsOrnaments2012.ELITE_VOID_TOP_OR else entry.previewItems.first()

    private fun line(
        entry: Entry,
        definitions: DefinitionSet,
        female: Boolean,
    ): String =
        listOf(
            icon(entry),
            name(entry, definitions),
            entry.price,
            entry.currency.ordinal,
            category(entry, definitions),
            info(entry, definitions),
            pieces(entry, definitions, female),
            StorePreview.npcFor(entry.previewItems.first()) ?: -1,
            if (entry.kind == Kind.UPGRADE) nameOf(definitions, entry.requiredBaseItems.first()) else "",
            StoreCatalogue.otherPrice(entry)?.price ?: 0,
        ).joinToString("$FIELD")

    fun lines(
        store: Store,
        definitions: DefinitionSet,
        female: Boolean,
    ): List<String> = StoreCatalogue.entries(store).map { line(it, definitions, female) }

    /** The catalogue of a tab in pieces of at most [PIECE]; each starts with the [number] of this sending, its place and how many there are. */
    fun catalogue(
        store: Store,
        definitions: DefinitionSet,
        female: Boolean,
        number: Int,
    ): List<String> {
        val pieces = lines(store, definitions, female).joinToString("$ENTRY").chunked(PIECE)
        return pieces.mapIndexed { i, piece -> "$number/$i/${pieces.size}/$piece" }
    }

    /**
     * number | tab | featured | chosen | armed amount | tokens, deadman, loyalty | woman | looks | hair under a hat, under a mask | his | what he
     * must have first. [number] as in [catalogue]: the client waits until both are there.
     */
    fun state(
        player: Player,
        number: Int,
        store: Store,
        featured: Int,
        chosen: Int,
        armed: Int,
        yours: List<Int>,
        missing: List<Int>,
    ): String {
        val look = player.appearance
        val hair = look.looks[0]
        val hats = if (LegendaryLooks.isLegendaryKit(hair)) listOf(hair, hair) else listOf(look.lookupHairStyle(player.world, hair, false), look.lookupHairStyle(player.world, hair, true))
        return listOf(
            number, store.ordinal, featured, chosen, armed,
            StoreCatalogue.Currency.values().joinToString(",") { "${player.attr[it.attr] ?: 0}" },
            if (look.gender.isMale()) 0 else 1,
            look.looks.take(7).joinToString(","),
            hats.joinToString(","),
            yours.joinToString(","),
            missing.joinToString(","),
        ).joinToString("|")
    }
}
