package gg.rsmod.plugins.content.mechanics.restoration

import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.Npcs
import kotlin.math.sign

/**
 * NPC-HP-REGEN (nachtrun 05-12) + HERC-NPC-REGEN-OPENRUNE (18-12): taken over from the donor OpenRune
 * (import-source/donors/github-2811/OpenRune_OpenRune-Server/api/game-process/src/main/kotlin/org/rsmod/api/game/process/npc/NpcRegenProcessor.kt:11-33).
 * Every npc has its own clock ([gg.rsmod.game.model.entity.Npc.regenClock]) and a rate ([rate]); rate 0 = never regenerates.
 * When the clock is 0 it is re-armed with the rate and every combat stat (attack, strength, defence, ranged, magic) and the hitpoints
 * step ONE level back toward the base - so drained stats (dragon warhammer, BGS, Darklight) come back as well as lost hitpoints.
 * Otherwise the clock counts down by one per tick.
 *
 * Rates (donor or-cache NpcServerType.kt:63 default 100; content tomls): all Tombs of Amascut npcs 0 (toa_*.toml, 104 npcs, ids via
 * RuneLite gameval NpcID), Count Draynor 5 (vampyre_slayer_npcs.toml).
 *
 * One house rule kept from NPC-HP-REGEN: hitpoints ABOVE the maximum are left alone (bosses whose hitpoints a script raised above
 * their combat definition); the donor would walk them down. Drained/boosted combat stats do follow the donor both ways.
 */
object NpcHpRegen {
    /** Donor default regenRate (NpcServerType.kt:63). */
    const val DEFAULT_RATE = 100

    /** The per-tick world timer that runs every npc's clock. */
    const val INTERVAL = 1

    val TIMER = TimerKey()

    /** Donor vampyre_slayer_npcs.toml: npc.count_draynor regenRate = 5. */
    const val COUNT_DRAYNOR_RATE = 5

    /** OSRS Wiki "Corporeal Beast/Strategies": it "regenerates each drained stat once every 20 ticks (12 seconds)". */
    const val CORPOREAL_BEAST_RATE = 20

    /** Donor content/raids/toa/pack/.../toa_*.toml: regenRate = 0 for every one of these (OSRS ids, RuneLite gameval NpcID). */
    val TOA_NO_REGEN: Set<Int> =
        (
            listOf(11690) + (11697..11739) + (11741..11744) + (11746..11767) + (11769..11784) + (11788..11805)
        ).toSet()

    /** The regen rate of npc [id]: ticks between two regen steps, 0 = never. */
    fun rate(id: Int): Int =
        when {
            id in TOA_NO_REGEN -> 0
            id == Npcs.COUNT_DRAYNOR -> COUNT_DRAYNOR_RATE
            id == Npcs.CORPOREAL_BEAST -> CORPOREAL_BEAST_RATE
            else -> DEFAULT_RATE
        }

    /**
     * One tick of the donor's processStatsRegen: returns the new clock and whether the stats step this tick.
     * rate 0 = (clock, false).
     */
    fun tick(
        clock: Int,
        rate: Int,
    ): Pair<Int, Boolean> =
        when {
            rate == 0 -> clock to false
            clock == 0 -> rate to true
            else -> (clock - 1) to false
        }

    /** Donor stepToward: one level toward [target], up or down. */
    fun stepToward(
        current: Int,
        target: Int,
    ): Int = current + (target - current).sign

    /** The new hitpoints of an npc with [current] of [max]: one more, never above the maximum; dead or full/above = unchanged. */
    fun next(
        current: Int,
        max: Int,
    ): Int = if (current <= 0 || current >= max) current else current + 1
}
