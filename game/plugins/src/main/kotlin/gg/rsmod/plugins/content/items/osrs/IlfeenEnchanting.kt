package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey

/**
 * Ilfeen turns a crystal seed (what a crystal bow becomes when it is reverted or lost to another player) into a crystal bow or shield for
 * coins. OSRS Wiki "Crystal weapon seed": the price depends on how many seeds she has enchanted for the player, down to a minimum:
 * bow 900,000 / 720,000 / 540,000 / 360,000 / 180,000, shield 750,000 / 600,000 / 450,000 / 300,000 / 150,000.
 */
object IlfeenEnchanting {
    /** Seeds Ilfeen has enchanted for this player (saved). */
    val ENCHANTED = AttributeKey<Int>(persistenceKey = "ilfeen_seeds_enchanted")

    private const val BOW_STEP = 180_000
    private const val SHIELD_STEP = 150_000

    fun bowPrice(enchanted: Int): Int = BOW_STEP * (5 - enchanted.coerceIn(0, 4))

    fun shieldPrice(enchanted: Int): Int = SHIELD_STEP * (5 - enchanted.coerceIn(0, 4))
}
