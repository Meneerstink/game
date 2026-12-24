package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems

/**
 * OSRS-ONTBREKEND-2012/09 (owner 20-12 'van punt 9 willen we alle slayer helmets in kleur'): the 14 recoloured OSRS Slayer helmets
 * and their (i) forms (import batch slayer-colours, tx-20261220-055726, OSRS stats, 10 Defence like the plain helmet).
 *
 * OSRS: a boss head used on a Slayer helmet or Slayer helmet (i) recolours it once its Slayer reward is unlocked (1,000 Slayer
 * points each: King black bonnet, Kalphite khat, Unholy helmet, Dark Mantle, Undead head, Use more head); Disassemble gives the parts and the head back. Of the
 * heads this server has the KBD heads, the KQ head, the Abyssal head, Vorkath's head, the Dark claw (Skotizo) and the Alchemical hydra heads. ADAPTED: the Slayer Rewards window is the
 * fixed OSRS catalogue, so the unlock is bought on the first recolour itself (same price, asked first).
 *
 * Owner rule 20-12 (c) 'Deadman Points bij Nigel': the colours whose OSRS source is not on this server (Twisted horns / CoX, Araxyte head, the Combat Achievement tiers for TzTok/Vampyric/TzKal, Hueycoatl and the
 * League helmets) are a recolour at Nigel for Deadman Points: hand in a Slayer helmet or Slayer helmet (i), get the colour back
 * with the imbue kept. Disassembling one of those gives the parts only (no head exists).
 */
object SlayerHelmColours {
    /** The imported OSRS Slayer helmet (i) (p48-items, 25484); the plain one is the 667 [Items.SLAYER_HELMET]. */
    const val SLAYER_HELMET_I = 25484
    const val UNLOCK_COST = 1_000

    enum class Colour(
        val helm: Int,
        val imbued: Int,
        val named: String,
        /** The head used on the helmet in OSRS, when this server has it. */
        val head: Int? = null,
        /** OSRS Slayer reward name of the head recolour. */
        val unlock: String? = null,
        /** Deadman Points at Nigel when [head] is null. */
        val nigelPrice: Int = 0,
    ) {
        BLACK(25969, 25970, "Black slayer helmet", Items.KBD_HEADS, "King black bonnet"),
        GREEN(25971, 25972, "Green slayer helmet", Items.KQ_HEAD, "Kalphite khat"),
        RED(25973, 25974, "Red slayer helmet", Items.ABYSSAL_HEAD, "Unholy helmet"),
        PURPLE(25975, 25976, "Purple slayer helmet", KourendItems.DARK_CLAW, "Dark Mantle"),
        TURQUOISE(25977, 25978, "Turquoise slayer helmet", Items.VORKATHS_HEAD, "Undead head"),
        HYDRA(25979, 25980, "Hydra slayer helmet", KourendItems.ALCHEMICAL_HYDRA_HEADS, "Use more head"),
        TWISTED(25981, 25982, "Twisted slayer helmet", nigelPrice = 5_000),
        TZTOK(25983, 25984, "Tztok slayer helmet", nigelPrice = 7_500),
        VAMPYRIC(25985, 25986, "Vampyric slayer helmet", nigelPrice = 10_000),
        TZKAL(25987, 25988, "Tzkal slayer helmet", nigelPrice = 15_000),
        ARAXYTE(25989, 25990, "Araxyte slayer helmet", nigelPrice = 5_000),
        HOODED(25991, 25992, "Hooded slayer helmet", nigelPrice = 5_000),
        OATHPLATE(25993, 25994, "Oathplate slayer helmet", nigelPrice = 5_000),
        RADIANT(25995, 25996, "Radiant slayer helmet", nigelPrice = 5_000),
        ;

        val unlockKey: AttributeKey<Boolean>? get() = unlock?.let { UNLOCK_KEYS[it] }
    }

    private val UNLOCK_KEYS: Map<String, AttributeKey<Boolean>> =
        Colour.values().mapNotNull { it.unlock }.associateWith { AttributeKey<Boolean>(persistenceKey = "slayer_helm_unlock_" + it.lowercase().replace(' ', '_')) }

    val BASES = intArrayOf(Items.SLAYER_HELMET, SLAYER_HELMET_I)
    val ALL: IntArray = Colour.values().flatMap { listOf(it.helm, it.imbued) }.toIntArray()
    val IMBUED: Set<Int> = Colour.values().map { it.imbued }.toSet() + SLAYER_HELMET_I

    fun byHead(head: Int): Colour? = Colour.values().firstOrNull { it.head == head }

    fun of(item: Int): Colour? = Colour.values().firstOrNull { it.helm == item || it.imbued == item }

    fun isImbued(item: Int): Boolean = item in IMBUED

    /** The coloured form of [base] (plain or (i)); null when [base] is not a plain/imbued Slayer helmet. */
    fun coloured(base: Int, colour: Colour): Int? =
        when (base) {
            Items.SLAYER_HELMET -> colour.helm
            SLAYER_HELMET_I -> colour.imbued
            else -> null
        }

    /** The plain helmet a coloured one came from (imbue kept). */
    fun base(item: Int): Int? {
        val colour = of(item) ?: return null
        return if (item == colour.imbued) SLAYER_HELMET_I else Items.SLAYER_HELMET
    }

    fun unlocked(player: Player, colour: Colour): Boolean = colour.unlockKey?.let { player.attr[it] == true } ?: false

    fun setUnlocked(player: Player, colour: Colour) {
        colour.unlockKey?.let { player.attr[it] = true }
    }

    enum class Result { OK, NO_HELMET, NO_HEAD, NOT_UNLOCKED }

    /** Head on helmet in slot [helmSlot]: replaces the helmet in place and uses up the head. The unlock must be bought already. */
    fun recolour(player: Player, helmSlot: Int, head: Int): Result {
        val colour = byHead(head) ?: return Result.NO_HEAD
        val helm = player.inventory[helmSlot] ?: return Result.NO_HELMET
        val target = coloured(helm.id, colour) ?: return Result.NO_HELMET
        if (!unlocked(player, colour)) return Result.NOT_UNLOCKED
        if (player.inventory.remove(head, 1).completed == 0) return Result.NO_HEAD
        player.inventory[helmSlot] = Item(target, 1).copyAttr(helm)
        return Result.OK
    }

    /** What Disassemble of [item] returns besides the Slayer helmet parts and the (imbued) black mask: the head, if any. */
    fun returnedHead(item: Int): Int? = of(item)?.head
}
