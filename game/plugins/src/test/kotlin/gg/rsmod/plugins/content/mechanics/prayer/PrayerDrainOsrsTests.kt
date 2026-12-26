package gg.rsmod.plugins.content.mechanics.prayer

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HERC-PRAYER-DRAIN-OSRS (18-12): every standard-book prayer drains at the OSRS cache value param prayer_drain_effect (x10 here,
 * see [Prayer.drainEffect]). Source: friendscape .data/raw-cache/server/items.toml (the prayer objs in original book order) and the
 * OSRS Wiki Prayer table (Thick Skin "1 point per 36 seconds", drain effect 1).
 */
class PrayerDrainOsrsTests {
    private val osrs = mapOf(
        Prayer.THICK_SKIN to 1, Prayer.BURST_OF_STRENGTH to 1, Prayer.CLARITY_OF_THOUGHT to 1,
        Prayer.ROCK_SKIN to 6, Prayer.SUPERHUMAN_STRENGTH to 6, Prayer.IMPROVED_REFLEXES to 6,
        Prayer.RAPID_RESTORE to 1, Prayer.RAPID_HEAL to 2, Prayer.PROTECT_ITEM to 2,
        Prayer.STEEL_SKIN to 12, Prayer.ULTIMATE_STRENGTH to 12, Prayer.INCREDIBLE_REFLEXES to 12,
        Prayer.PROTECT_FROM_MAGIC to 12, Prayer.PROTECT_FROM_MISSILES to 12, Prayer.PROTECT_FROM_MELEE to 12,
        Prayer.RETRIBUTION to 3, Prayer.REDEMPTION to 6, Prayer.SMITE to 18,
        Prayer.SHARP_EYE to 1, Prayer.MYSTIC_WILL to 1, Prayer.HAWK_EYE to 6, Prayer.MYSTIC_LORE to 6,
        Prayer.EAGLE_EYE to 12, Prayer.MYSTIC_MIGHT to 12,
        Prayer.CHIVALRY to 12, Prayer.PIETY to 24, Prayer.RIGOUR to 24, Prayer.AUGURY to 24,
    )

    @Test
    fun `every standard prayer drains at the OSRS cache drain effect`() {
        val wrong = osrs.filter { (p, v) -> p.drainEffect != v * 10 }
            .map { (p, v) -> "${p.named}: ${p.drainEffect} want ${v * 10}" }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `Thick Skin lasts 36 seconds per point and Piety 1,5 seconds at prayer bonus 0`() {
        // ticks per point = resistance (60 x 10) / drainEffect; 1 tick = 0.6 s.
        assertTrue(600.0 / Prayer.THICK_SKIN.drainEffect * 0.6 == 36.0)
        assertTrue(600.0 / Prayer.PIETY.drainEffect * 0.6 == 1.5)
    }
}
