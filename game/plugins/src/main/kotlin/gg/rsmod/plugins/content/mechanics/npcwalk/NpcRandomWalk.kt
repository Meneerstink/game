package gg.rsmod.plugins.content.mechanics.npcwalk

import gg.rsmod.game.model.timer.TimerKey

/** The random-walk timer of npc_random_walk.plugin.kts, shared so a world edit can start an npc roaming live. */
object NpcRandomWalk {
    val TIMER = TimerKey()

    /**
     * HERC-NPC-RONDLOOP-1OP8: OSRS wander rate = each server tick a 1 in 8 chance to pick a new destination, also while still
     * walking to the last one. Donor TSPS-241 NPCMovementCoordinator.ts:9 (WANDER_CHANCE = 1 / 8) and :59 (rolled per tick,
     * only in active regions) + docs/npc-spawns.md "Wander rate" (rev 242 rsprox captures: walks start on 10-13% of idle ticks).
     * Was a fixed 15..30 ticks (mean ~22, ~3x too slow).
     */
    const val WANDER_ODDS = 8

    /** Upper bound on one wait, so a long unlucky streak never parks an npc for minutes (P(> 100 ticks) = (7/8)^100 ~ 0.0002%). */
    const val MAX_DELAY = 100

    /**
     * Ticks until the next walk: the tick of the first 1-in-[WANDER_ODDS] hit. Rolling once per tick on a timer of 1 gives the same
     * distribution (geometric, P(1) = 1/8, mean 8) without running the timer plugin every tick for every npc.
     * [roll] returns a uniform 0..bound inclusive (World.random(bound)); a 0 is a hit.
     */
    fun nextDelay(roll: (Int) -> Int): Int {
        var ticks = 1
        while (ticks < MAX_DELAY && roll(WANDER_ODDS - 1) != 0) {
            ticks++
        }
        return ticks
    }
}
