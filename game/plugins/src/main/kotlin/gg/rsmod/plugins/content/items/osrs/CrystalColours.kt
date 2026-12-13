package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/**
 * SPELER-20261210-9/03 (owner 2026-12-10 "we missen veel crystal armour en bow of feardhinen color sets"): the Elven Clan colours.
 *
 * OSRS Wiki "Crystal armour" and "Bow of Faerdhinen" (fetched 2026-12-13): a crystal of a clan, one per piece and used up, recolours a
 * piece of crystal armour or the corrupted Bow of Faerdhinen, also one that already has another colour; Meilyr is the standard armour
 * colour, Hefin the standard colour of the corrupted bow. A colour is only a look: every rule (bonuses, charges, death) is that of the
 * standard item, so [base] is what the combat and death code asks ([gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base]).
 */
object CrystalColours {
    /**
     * @param crystal the crystal that gives this colour.
     * @param first the first of the six armour ids of the colour (body, inactive, legs, inactive, helm, inactive - the upstream order),
     *   or null when it is the standard armour colour.
     * @param bow the corrupted bow in this colour.
     */
    enum class Clan(
        val crystal: Int,
        private val first: Int?,
        val bow: Int,
        val arrowTravel: Int,
        val arrowLaunch: Int,
    ) {
        ITHELL(Items.CRYSTAL_OF_ITHELL, Items.CRYSTAL_BODY_ITHELL, Items.BOW_OF_FAERDHINEN_C_ITHELL, OsrsGfx.FAERDHINEN_ITHELL_TRAVEL, OsrsGfx.FAERDHINEN_ITHELL_LAUNCH),
        IORWERTH(Items.CRYSTAL_OF_IORWERTH, Items.CRYSTAL_BODY_IORWERTH, Items.BOW_OF_FAERDHINEN_C_IORWERTH, OsrsGfx.FAERDHINEN_IORWERTH_TRAVEL, OsrsGfx.FAERDHINEN_IORWERTH_LAUNCH),
        TRAHAEARN(Items.CRYSTAL_OF_TRAHAEARN, Items.CRYSTAL_BODY_TRAHAEARN, Items.BOW_OF_FAERDHINEN_C_TRAHAEARN, OsrsGfx.FAERDHINEN_TRAHAEARN_TRAVEL, OsrsGfx.FAERDHINEN_TRAHAEARN_LAUNCH),
        CADARN(Items.CRYSTAL_OF_CADARN, Items.CRYSTAL_BODY_CADARN, Items.BOW_OF_FAERDHINEN_C_CADARN, OsrsGfx.FAERDHINEN_CADARN_TRAVEL, OsrsGfx.FAERDHINEN_CADARN_LAUNCH),
        CRWYS(Items.CRYSTAL_OF_CRWYS, Items.CRYSTAL_BODY_CRWYS, Items.BOW_OF_FAERDHINEN_C_CRWYS, OsrsGfx.FAERDHINEN_CRWYS_TRAVEL, OsrsGfx.FAERDHINEN_CRWYS_LAUNCH),

        /** The standard armour colour. OSRS has no Meilyr arrow of its own: the ordinary bow's arrow (SP_ATTACK_ARROW_*_FAERDHINEN). */
        MEILYR(Items.CRYSTAL_OF_MEILYR, null, Items.BOW_OF_FAERDHINEN_C_MEILYR, OsrsGfx.FAERDHINEN_ARROW_TRAVEL, OsrsGfx.FAERDHINEN_ARROW_LAUNCH),

        /** The standard colour of the corrupted bow. */
        HEFIN(Items.CRYSTAL_OF_HEFIN, Items.CRYSTAL_BODY_HEFIN, Items.BOW_OF_FAERDHINEN_C, OsrsGfx.FAERDHINEN_HEFIN_TRAVEL, OsrsGfx.FAERDHINEN_HEFIN_LAUNCH),
        AMLODD(Items.CRYSTAL_OF_AMLODD, Items.CRYSTAL_BODY_AMLODD, Items.BOW_OF_FAERDHINEN_C_AMLODD, OsrsGfx.FAERDHINEN_AMLODD_TRAVEL, OsrsGfx.FAERDHINEN_AMLODD_LAUNCH),
        ;

        /** Standard item -> the item in this colour, for everything this colour exists for. */
        val items: Map<Int, Int> = (first?.let { id -> STANDARD_ARMOUR.withIndex().associate { (index, standard) -> standard to id + index } } ?: STANDARD_ARMOUR.associateWith { it }) +
            (Items.BOW_OF_FAERDHINEN_C to bow)
    }

    /** Coloured item -> standard item (the standard colours themselves are not in here). */
    val BASE: Map<Int, Int> = Clan.values().flatMap { clan -> clan.items.entries.filter { it.key != it.value }.map { it.value to it.key } }.toMap()

    private val CLAN_OF: Map<Int, Clan> = Clan.values().flatMap { clan -> clan.items.entries.filter { it.key != it.value }.map { it.value to clan } }.toMap()

    /** The same item in its standard colour with every attribute kept, or null when [item] has no clan colour. */
    fun baseItem(item: Item): Item? = BASE[item.id]?.let { Item(it, item.amount).copyAttr(item) }

    /** [result] (a standard item) in the colour of [original]; unchanged when [original] has none or the colour does not exist for it. */
    fun keepColour(
        original: Item,
        result: Item,
    ): Item {
        val coloured = CLAN_OF[original.id]?.items?.get(result.id) ?: return result
        return if (coloured == result.id) result else Item(coloured, result.amount).copyAttr(result)
    }

    /** What [item] becomes with a crystal of [clan], charges and progress kept; null when it cannot be recoloured or has that colour. */
    fun recolour(
        item: Item,
        clan: Clan,
    ): Item? {
        val standard = BASE[item.id] ?: item.id
        val coloured = clan.items[standard] ?: return null
        return if (coloured == item.id) null else Item(coloured, item.amount).copyAttr(item)
    }

    /** [id] (a standard item) and the same item in every other Elven Clan colour. */
    fun withColours(id: Int): Set<Int> = setOf(id) + BASE.filterValues { it == id }.keys

    /** Every item a crystal can be used on: all crystal armour and corrupted bows, in any colour. */
    val RECOLOURABLE: Set<Int> = Clan.values().flatMap { it.items.keys + it.items.values }.toSet()

    /** Travel and launch graphic of the shot of [weaponId], or null when it is not a corrupted Bow of Faerdhinen. */
    fun bowClan(weaponId: Int?): Clan? = Clan.values().firstOrNull { it.bow == weaponId }
}

/** The six standard armour ids in the upstream order of a colour set. */
private val STANDARD_ARMOUR =
    listOf(
        Items.CRYSTAL_BODY, Items.CRYSTAL_BODY_INACTIVE,
        Items.CRYSTAL_LEGS, Items.CRYSTAL_LEGS_INACTIVE,
        Items.CRYSTAL_HELM, Items.CRYSTAL_HELM_INACTIVE,
    )
