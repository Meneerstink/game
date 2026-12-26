package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.RESPAWN_TILE_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.restorePrayer
import gg.rsmod.plugins.content.items.potion.PotionDecanting

/**
 * AUDIT-2612: the enchanted opal, jade and topaz jewellery could be made and worn, but did nothing. Numbers and texts: OSRS Wiki page of
 * every item (26-12-2026).
 *
 * The charges belong to the player, not to the item (like the Ring of recoil): a new one continues where the last one stopped, and only
 * the last charge or "Break" starts a full count.
 */
object SilverJewellery {
    enum class Jewel(
        val item: Int,
        val slot: EquipmentType,
        val charges: Int,
        /** "Your <label> ..." */
        val label: String,
    ) {
        DODGY_NECKLACE(Items.DODGY_NECKLACE, EquipmentType.AMULET, 10, "dodgy necklace"),
        EXPEDITIOUS_BRACELET(Items.EXPEDITIOUS_BRACELET, EquipmentType.GLOVES, 30, "expeditious bracelet"),
        BRACELET_OF_SLAUGHTER(Items.BRACELET_OF_SLAUGHTER, EquipmentType.GLOVES, 30, "bracelet of slaughter"),
        AMULET_OF_BOUNTY(Items.AMULET_OF_BOUNTY, EquipmentType.AMULET, 10, "amulet of bounty"),
        AMULET_OF_CHEMISTRY(Items.AMULET_OF_CHEMISTRY, EquipmentType.AMULET, 5, "amulet of chemistry"),
        EFARITAYS_AID(Items.EFARITAYS_AID, EquipmentType.RING, 200, "ring"),

        /** What these two speed up (tracking with a noose wand, the temple of Mort'ton) is not in this game: only Check and Break. */
        RING_OF_PURSUIT(Items.RING_OF_PURSUIT, EquipmentType.RING, 10, "ring of pursuit"),
        FLAMTAER_BRACELET(Items.FLAMTAER_BRACELET, EquipmentType.GLOVES, 80, "Flamtaer bracelet"),
        ;

        /** Charges already used; absent = a full item. */
        val used = AttributeKey<Int>(persistenceKey = "silver_jewel_used_${name.lowercase()}")
    }

    const val DODGY_CHANCE = 0.25
    const val SLAYER_CHANCE = 0.25
    const val BOUNTY_CHANCE = 0.25
    const val CHEMISTRY_CHANCE = 0.05

    /** Efaritay's aid: 10% more damage and 15% more accuracy against vampyres. */
    const val AID_DAMAGE = 1.10
    const val AID_ACCURACY = 1.15

    /** Amulet of chemistry "Options": stop mixing when the amulet crumbles to dust. */
    val CHEMISTRY_STOP = AttributeKey<Boolean>(persistenceKey = "amulet_of_chemistry_stop")
    private val AID_CYCLE = AttributeKey<Int>()

    fun chargesLeft(player: Player, jewel: Jewel): Int = (jewel.charges - (player.attr[jewel.used] ?: 0)).coerceIn(1, jewel.charges)

    fun worn(player: Player, jewel: Jewel): Boolean = player.hasEquipped(jewel.slot, jewel.item)

    /** Uses one charge of the worn [jewel]. Returns what is left; at 0 the item is gone and the next one is full again. */
    fun spend(player: Player, jewel: Jewel): Int {
        val left = chargesLeft(player, jewel) - 1
        if (left > 0) {
            player.attr[jewel.used] = jewel.charges - left
        } else {
            player.attr.remove(jewel.used)
            player.equipment.remove(jewel.item)
        }
        return left
    }

    /** Rolls [chance] while [jewel] is worn; on success a charge is used and [text] shown with what is left. */
    private fun activates(player: Player, jewel: Jewel, chance: Double, text: String): Boolean {
        if (!worn(player, jewel) || player.world.randomDouble() >= chance) return false
        player.message("$text ${leftText(spend(player, jewel))}")
        return true
    }

    private fun leftText(left: Int): String =
        when (left) {
            0 -> "It then crumbles to dust."
            1 -> "It has 1 charge left."
            else -> "It has $left charges left."
        }

    fun checkMessage(player: Player, jewel: Jewel): String {
        val left = chargesLeft(player, jewel)
        return "Your ${jewel.label} has $left charge${if (left == 1) "" else "s"} left."
    }

    /** A failed pickpocket without the stun and the damage. */
    fun dodges(player: Player): Boolean = activates(player, Jewel.DODGY_NECKLACE, DODGY_CHANCE, "Your dodgy necklace protects you.")

    /** How far a counted Slayer kill brings the task: 1, or 2 (expeditious bracelet), or 0 (bracelet of slaughter). */
    fun slayerKillCount(player: Player): Int =
        when {
            activates(player, Jewel.EXPEDITIOUS_BRACELET, SLAYER_CHANCE, "Your expeditious bracelet helps you progress your slayer task faster.") -> 2
            activates(player, Jewel.BRACELET_OF_SLAUGHTER, SLAYER_CHANCE, "Your bracelet of slaughter prevents your slayer count from decreasing.") -> 0
            else -> 1
        }

    /** One allotment seed instead of three. */
    fun savesSeeds(player: Player): Boolean = activates(player, Jewel.AMULET_OF_BOUNTY, BOUNTY_CHANCE, "Your amulet of bounty saves some seeds for you.")

    private var fourDoses: Map<Int, Int>? = null

    /** The four-dose potion of a three-dose [product], or null when it has none. */
    private fun fourDose(player: Player, product: Int): Int? {
        val known = fourDoses ?: PotionDecanting.cacheFamilies(player.world.definitions).associate { it[2] to it[3] }.also { fourDoses = it }
        return known[product]
    }

    /** What mixing gives: the four-dose potion when the amulet of chemistry works, else [product]. */
    fun brewed(player: Player, product: Int, fourDoseOf: (Int) -> Int? = { fourDose(player, it) }): Int {
        if (!worn(player, Jewel.AMULET_OF_CHEMISTRY)) return product
        val four = fourDoseOf(product) ?: return product
        val text = "Your amulet of chemistry helps you create a 4-dose potion."
        return if (activates(player, Jewel.AMULET_OF_CHEMISTRY, CHEMISTRY_CHANCE, text)) four else product
    }

    private val VAMPYRE_NAMES = Regex("vampyre|vampire|juvinate|vyrewatch|vyrelord|vyrelady|vanstrom|vanescula|ranis drakan|count draynor", RegexOption.IGNORE_CASE)

    fun isVampyre(name: String): Boolean = VAMPYRE_NAMES.containsMatchIn(name) && !name.startsWith("Revenant", ignoreCase = true) && !name.contains(" bat", ignoreCase = true)

    private fun aids(player: Player, target: Pawn): Boolean = target is Npc && worn(player, Jewel.EFARITAYS_AID) && isVampyre(target.def.name)

    fun damageFactor(player: Player, target: Pawn): Double = if (aids(player, target)) AID_DAMAGE else 1.0

    /** The accuracy is for silver weapons only (OSRS Wiki DPS calculator, isWearingSilverWeapon). */
    fun accuracyFactor(player: Player, target: Pawn): Double =
        if (aids(player, target) && gg.rsmod.plugins.content.combat.formula.WeaponBanes.isSilver(player.equipment[EquipmentType.WEAPON.id]?.id ?: -1)) AID_ACCURACY else 1.0

    /** A successful hit on a vampyre: one charge an attack (a multi-hit special lands in one game tick). */
    fun onHitLanded(player: Player, target: Npc) {
        if (!aids(player, target)) return
        val cycle = player.world.currentCycle
        if (player.attr[AID_CYCLE] == cycle) return
        player.attr[AID_CYCLE] = cycle
        when (spend(player, Jewel.EFARITAYS_AID)) {
            0 -> player.message("<col=ff0000>Your ring crumbles to dust.")
            10 -> player.message("<col=ff0000>Your ring has 10 charges left.")
        }
    }

    /**
     * Necklace of faith: below 20% Hitpoints it gives 25% of the Prayer level back, once. It goes before Redemption, as the first action of
     * a hit (see PhoenixNecklace, the same slot). ADAPTED text: the wiki does not quote one.
     */
    fun onHitTaken(player: Player) {
        val current = player.getCurrentLifepoints()
        if (current <= 0 || current * 5 >= player.getMaximumLifepoints()) return
        if (!player.hasEquipped(EquipmentType.AMULET, Items.NECKLACE_OF_FAITH)) return
        if (!player.equipment.remove(Items.NECKLACE_OF_FAITH).hasSucceeded()) return
        player.restorePrayer(player.skills.getMaxLevel(Skills.PRAYER) / 4)
        player.message("Your necklace of faith restores some of your Prayer points, but crumbles to dust.")
    }

    val RETURNING =
        listOf(Items.RING_OF_RETURNING_5, Items.RING_OF_RETURNING_4, Items.RING_OF_RETURNING_3, Items.RING_OF_RETURNING_2, Items.RING_OF_RETURNING_1)
    val PASSAGE =
        listOf(
            Items.NECKLACE_OF_PASSAGE_5,
            Items.NECKLACE_OF_PASSAGE_4,
            Items.NECKLACE_OF_PASSAGE_3,
            Items.NECKLACE_OF_PASSAGE_2,
            Items.NECKLACE_OF_PASSAGE_1,
        )

    /** The next lower charge in [family], or -1 when it was the last one. */
    fun next(family: List<Int>, item: Int): Int = family.getOrElse(family.indexOf(item) + 1) { -1 }

    fun usesMessage(label: String, family: List<Int>, item: Int): String =
        when (family.size - 1 - family.indexOf(item)) {
            0 -> "Your $label crumbles away."
            1 -> "Your $label has one use left."
            2 -> "Your $label has two uses left."
            3 -> "Your $label has three uses left."
            else -> "Your $label has four uses left."
        }

    /** The player's own respawn point: bought at Death, else the Grand Exchange home. */
    fun respawnTile(player: Player): Tile =
        player.attr[RESPAWN_TILE_ATTR]?.let { Tile.from30BitHash(it) } ?: player.world.gameContext.home.transform(0, -1)
}
