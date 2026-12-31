package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.setVarp

/** The essence pouches: what they hold, how they wear and how they are repaired. The options are in pouches.plugin.kts. */
enum class Pouch(
    val id: Int,
    val capacity: Int,
    val requiredLevel: Int,
    /** Fills before it can hold less (0 = never wears). */
    val uses: Int,
) {
    SMALL_POUCH(Items.SMALL_POUCH, 3, 1, 0),
    MEDIUM_POUCH(Items.MEDIUM_POUCH, 6, 25, 44),
    LARGE_POUCH(Items.LARGE_POUCH, 9, 50, 34),
    GIANT_POUCH(Items.GIANT_POUCH, 12, 75, 10),
}

val SMALL_POUCH_VARP = 760
val MEDIUM_POUCH_VARP = 761
val LARGE_POUCH_VARP = 762
val GIANT_POUCH_VARP = 763

val SMALL_POUCH_DEGRADATION_VARP = 770
val MEDIUM_POUCH_DEGRADATION_VARP = 771
val LARGE_POUCH_DEGRADATION_VARP = 772
val GIANT_POUCH_DEGRADATION_VARP = 773

data class PouchRepairInfo(
    val degradedItemId: Int,
    val repairedItemId: Int,
    val pouch: Pouch,
    val pouchSize: String,
)

/**
 * The Lunar spell Repair Rune Pouch (430:68; RuneScape Wiki "Repair Rune Pouch", Livid Farm 4 April 2011): "not only repairs a designated
 * pouch but also increases the durability of the pouch to 400%". So three times the normal fills go by before the wear counts again.
 */
object PouchRepair {
    val POUCHES =
        listOf(
            PouchRepairInfo(Items.GIANT_POUCH, Items.GIANT_POUCH, Pouch.GIANT_POUCH, "giant"),
            PouchRepairInfo(Items.LARGE_POUCH, Items.LARGE_POUCH, Pouch.LARGE_POUCH, "large"),
            PouchRepairInfo(Items.MEDIUM_POUCH, Items.MEDIUM_POUCH, Pouch.MEDIUM_POUCH, "medium"),
            PouchRepairInfo(Items.GIANT_POUCH_5515, Items.GIANT_POUCH, Pouch.GIANT_POUCH, "giant"),
            PouchRepairInfo(Items.LARGE_POUCH_5513, Items.LARGE_POUCH, Pouch.LARGE_POUCH, "large"),
            PouchRepairInfo(Items.MEDIUM_POUCH_5511, Items.MEDIUM_POUCH, Pouch.MEDIUM_POUCH, "medium"),
        )

    fun strengthKey(pouch: Pouch) = AttributeKey<Int>(persistenceKey = "pouch_strength_${pouch.name.lowercase()}")

    fun strengthFills(pouch: Pouch): Int = 3 * pouch.uses

    /** The pouch behind [item], null for anything else and for the small pouch, which never wears. */
    fun of(item: Int): PouchRepairInfo? = POUCHES.firstOrNull { it.degradedItemId == item }

    /** Worn, or strengthened before and part of that already used ("even before it has visibly degraded"). */
    fun isWorn(player: Player, info: PouchRepairInfo): Boolean {
        val strength = player.attr[strengthKey(info.pouch)]
        return info.degradedItemId != info.repairedItemId || player.getPouchDegradation(info.pouch) > 0 ||
            (strength != null && strength < strengthFills(info.pouch))
    }

    /** What the spell does to the pouch in [slot]; the caller has paid for the cast. */
    fun strengthen(player: Player, info: PouchRepairInfo, slot: Int) {
        if (info.degradedItemId != info.repairedItemId) {
            if (!player.inventory.remove(info.degradedItemId, 1, beginSlot = slot).hasSucceeded()) return
            player.inventory.add(info.repairedItemId, 1, beginSlot = slot)
        }
        player.setPouchDegradation(info.pouch, 0)
        player.attr[strengthKey(info.pouch)] = strengthFills(info.pouch)
    }

    /** One fill out of the extra durability; false = nothing left, the pouch wears as usual. */
    fun useStrength(player: Player, pouch: Pouch): Boolean {
        val left = player.attr[strengthKey(pouch)] ?: return false
        if (left <= 1) player.attr.remove(strengthKey(pouch)) else player.attr[strengthKey(pouch)] = left - 1
        return left > 0
    }
}

/** How much of the pouch's content is rune essence; the varp only holds the total, the rest is pure essence. */
fun pouchRuneKey(pouch: Pouch) = AttributeKey<Int>(persistenceKey = "pouch_rune_essence_${pouch.name.lowercase()}")

fun Player.runeEssenceIn(pouch: Pouch): Int = (attr[pouchRuneKey(pouch)] ?: 0).coerceIn(0, getPouchAmount(pouch))

fun Player.getPouchAmount(pouch: Pouch): Int {
    return this.getVarp(pouchVarpId(pouch))
}

fun Player.setPouchAmount(
    pouch: Pouch,
    amount: Int,
) {
    this.setVarp(pouchVarpId(pouch), amount)
}

fun Player.getPouchDegradation(pouch: Pouch): Int {
    return this.getVarp(pouchDegradationVarpId(pouch))
}

fun Player.setPouchDegradation(
    pouch: Pouch,
    degradation: Int,
) {
    this.setVarp(pouchDegradationVarpId(pouch), degradation)
}

fun pouchVarpId(pouch: Pouch): Int {
    return when (pouch) {
        Pouch.SMALL_POUCH -> SMALL_POUCH_VARP
        Pouch.MEDIUM_POUCH -> MEDIUM_POUCH_VARP
        Pouch.LARGE_POUCH -> LARGE_POUCH_VARP
        Pouch.GIANT_POUCH -> GIANT_POUCH_VARP
    }
}

fun pouchDegradationVarpId(pouch: Pouch): Int {
    return when (pouch) {
        Pouch.SMALL_POUCH -> SMALL_POUCH_DEGRADATION_VARP
        Pouch.MEDIUM_POUCH -> MEDIUM_POUCH_DEGRADATION_VARP
        Pouch.LARGE_POUCH -> LARGE_POUCH_DEGRADATION_VARP
        Pouch.GIANT_POUCH -> GIANT_POUCH_DEGRADATION_VARP
    }
}
