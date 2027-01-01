package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.inter.ge.GeItemSet
import gg.rsmod.plugins.content.items.DiceBag
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.items.osrs.FunnyGear
import gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades
import gg.rsmod.plugins.content.items.store.StoreBoxConfig
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import mu.KLogging
import java.io.File

/**
 * HANDIG-0101 (owner 2027-01-01: "alleen nog van spelers"): what the Grand Exchange house no longer deals in, because the keys and boxes of the
 * 78 Store, Nigel or the player's own work is where it comes from. Players still trade all of it with each other on the exchange.
 * What the 78 Store itself sells has its own list ([gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.HOUSE_EXCLUDED]).
 */
object PlayerTradedOnly : KLogging() {
    /** The exchange's "Akrisae's set" ([GeItemSet.AKRISAE]), right behind his pieces. */
    private const val AKRISAE_SET = 21768

    /** Everything a key, box or pot can hold (`data/cfg/store/boxes.yml`). */
    val CHESTS: Set<Int> by lazy {
        val file = listOf(StoreBoxConfig.PATH, "../../${StoreBoxConfig.PATH}").map(::File).firstOrNull { it.isFile }
        val config = file?.let { StoreBoxConfig.load(it) }
        if (config == null) {
            logger.error { "PROBLEM ${StoreBoxConfig.PATH} missing or unreadable: the exchange would sell what is in the store boxes." }
            return@lazy emptySet<Int>()
        }
        val prizes = config.boxes.values.flatMap { it.prizes } + config.pots.values.flatten()
        (config.lists.values.flatten().flatten() + prizes.mapNotNull { it.item } + config.boxes.keys + config.lamps.keys).toSet()
    }

    /** Everything Nigel sells or makes ([NigelWares]). */
    val NIGEL: Set<Int> by lazy {
        val gear = NigelWares.Gear.values().flatMap { listOfNotNull(it.item, it.extra) }
        val upgrades = OsrsRaidUpgrades.Upgrade.values().flatMap { u -> u.accepted.mapNotNull { u.resultFor(it) } }
        (gear + upgrades + FunnyGear.FOR_SALE.flatMap { it.items } + CrystalColours.Clan.values().map { it.crystal } +
            PrayerScrolls.Upgrade.values().map { it.scroll }).toSet()
    }

    /**
     * The strong gear without a route of its own, with every look of it that can be traded; the store boxes have it too. The Infinity set stays
     * with the house (his later answer).
     */
    val STRONG: Set<Int> =
        setOf(
            Items.NIGHTMARE_STAFF, Items.STAFF_OF_BALANCE, Items.MAGUS_RING, Items.DRAGON_KITESHIELD,
            Items.ZANIKS_CROSSBOW, Items.ZANIKS_CROSSBOW_14686, Items.ZANIKS_CROSSBOW_14689,
            Items.KORASIS_SWORD, Items.KORASIS_SWORD_19780, Items.KORASIS_SWORD_19784,
            Items.STAFF_OF_LIGHT, Items.STAFF_OF_LIGHT_22207, Items.STAFF_OF_LIGHT_22209, Items.STAFF_OF_LIGHT_22211, Items.STAFF_OF_LIGHT_22213,
            Items.DIVINE_SPIRIT_SHIELD, Items.DIVINE_SIGIL,
        ) + (Items.BATTLEMAGE_HELM..Items.VANGUARD_BOOTS) + (Items.BATTLEMAGE_HELM_21537..Items.VANGUARD_BOOTS_21566)

    /**
     * Akrisae's set comes from the Barrows chest, Hexcrest and Focus sight from the Slayer masters, the five little pets
     * from their own monster (his "ja mag", 2027-01-02).
     */
    private val EARNED: Set<Int> = (Items.AKRISAES_HOOD..AKRISAE_SET).toSet() + setOf(Items.HEXCREST, Items.FOCUS_SIGHT) +
        (Items.ABYSSAL_MINION..Items.BABY_KURASK_14660)

    /** "Niet in het spel": nobody gets these here, so the house does not make them either (what cannot be traded was never on the exchange). */
    val NOT_IN_GAME: Set<Int> =
        setOf(Items.CLOCKWORK_CAT) + (18668..18672) + // tooth creatures
            (21527..21530) + // Stealing Creation clay
            (21640..21675 step 5) + (21680..21735) + (21823..21858 step 5) // bane arrows and bolts, poisoned ones included

    /** The useful items that got a place of their own (the Gilded pickaxes and the Dice bag are on the 78 Store's list); a die is the bag in use. */
    val USEFUL: Set<Int> = setOf(Items.GLOVES_OF_SILENCE, Items.AVAS_ALERTER, Items.MEERKATS_POUCH) + EARNED + NOT_IN_GAME + DiceBag.DICE.map { it.item }

    private val PIECES: Set<Int> by lazy { CHESTS + NIGEL + STRONG + USEFUL }

    /** The exchange sets with one of these in it: a set can be unpacked on the spot. */
    val SETS: Set<Int> by lazy { GeItemSet.values().filter { set -> set.items.any { it in PIECES } }.map { it.id }.toSet() }

    val ALL: Set<Int> by lazy { PIECES + SETS }

    operator fun contains(item: Int): Boolean = item in ALL
}
