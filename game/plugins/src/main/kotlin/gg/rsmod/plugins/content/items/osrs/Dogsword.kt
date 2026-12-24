package gg.rsmod.plugins.content.items.osrs

import kotlin.math.ceil
import kotlin.math.floor

/**
 * DONATOR-WAPENS-CHECK punt 09 (owner 03-12 'doen we in de nachtrun'): The dogsword, Deadman Mode version (OSRS Wiki
 * "The dogsword (Deadman Mode)", raw wikitext read 05-12; OSRS item 33038 = local 25723, note 25724, OsrsItemImportTool batch
 * 'dogsword', tx-20261205-002407). 2h Sword, 60 Attack, +132 slash / +80 crush / +132 str / +8 prayer, speed 6, tradeable.
 *
 * Special "Power of the Gods": 60% energy, "applies all of the godswords' special attacks at once":
 *  - Armadyl: +37.5% damage, +100% accuracy (one hit, rolled against slash like every godsword special);
 *  - Bandos: the damage dealt is drained from the target's stats (Defence, Strength, Prayer, Attack, Magic, Ranged);
 *  - Zamorak: the target is frozen for 20 seconds (the ZGS freeze of this server, 32 ticks);
 *  - Saradomin: the wielder heals 50% of the damage and restores 25% of it as Prayer (SGS minimums 10 / 5);
 *  - Ancient: the target is marked; after 4.8 s within 5 tiles it takes 25 magic damage and the wielder heals up to 25 -
 *    "PvP only: reduced to 15 magic damage and healing up to 10 hitpoints".
 * Look: the OSRS special sequence (gameval THE_GODSWORD_SPECIAL_ATTACK 11893) cannot be converted (OsrsFxImportTool dry-run
 * 05-12: 'vertical offset 8'), so it plays the Armadyl godsword special look - ADAPTED, the Wiki only shows a gif.
 */
object Dogsword {
    const val ITEM = 25723
    const val NOTE = 25724
    const val SPECIAL_ENERGY = 60

    /** The godsword special sound (667 synth 3865 = the imported OSRS godwars_godsword_special_attack, byte for byte). */
    const val SPECIAL_SOUND = 3865
    const val SPECIAL_ACCURACY = 2.0
    const val FREEZE_TICKS = 32
    const val MARK_TICKS = 8

    /**
     * DOGSWORD-SACRIFICE-TICKS: the world-queue wait that resolves the sacrifice [MARK_TICKS] ticks after the special - same fix
     * as [AncientGodsword.SACRIFICE_QUEUE_WAIT] (donor Zenyte SpecialAttack.java:1137-1164 schedules it 8 ticks after the hit;
     * a world.queue started by the special is counted on the special's own cycle, so wait(8) resolved after 7).
     */
    const val SACRIFICE_QUEUE_WAIT = MARK_TICKS + 1

    /** OSRS spotanims LEAGUE_5_THE_GODSWORD_TRAIL_1..5 (3048-3052), imported as local 3526-3530 (tx-20261207-144746). */
    val TRAILS = intArrayOf(3526, 3527, 3528, 3529, 3530)
    const val ESCAPE_DISTANCE = 5
    const val SACRIFICE_DAMAGE_NPC = 25
    const val SACRIFICE_DAMAGE_PLAYER = 15
    const val SACRIFICE_HEAL_NPC = 25
    const val SACRIFICE_HEAL_PLAYER = 10

    fun sacrificeDamage(targetIsPlayer: Boolean): Int = if (targetIsPlayer) SACRIFICE_DAMAGE_PLAYER else SACRIFICE_DAMAGE_NPC

    /** Heal of the Ancient part: the damage the mark dealt, at most 15 % of the target's max hitpoints and the cap. */
    fun sacrificeHeal(
        targetMaxHitpoints: Int,
        targetIsPlayer: Boolean,
        dealt: Int,
    ): Int {
        val cap = if (targetIsPlayer) SACRIFICE_HEAL_PLAYER else SACRIFICE_HEAL_NPC
        return minOf(cap, floor(targetMaxHitpoints * 0.15).toInt(), dealt).coerceAtLeast(0)
    }

    /** Saradomin part: hitpoints healed for [damage] (50 %, at least 10). */
    fun saradominHeal(damage: Int): Int = ceil(damage * 0.5).toInt().coerceAtLeast(10)

    /** Saradomin part: prayer restored for [damage] (25 %, at least 5). */
    fun saradominPrayer(damage: Int): Int = ceil(damage * 0.25).toInt().coerceAtLeast(5)

    /**
     * Bandos part: drains [damage] from [levels] in order (the leftover of a stat at 0 spills into the next one).
     * Returns the new levels, same order.
     */
    fun bandosDrain(
        levels: IntArray,
        damage: Int,
    ): IntArray {
        val out = levels.copyOf()
        var remaining = damage
        for (i in out.indices) {
            if (remaining <= 0) break
            val drain = out[i].coerceAtLeast(0).coerceAtMost(remaining)
            out[i] -= drain
            remaining -= drain
        }
        return out
    }
}
