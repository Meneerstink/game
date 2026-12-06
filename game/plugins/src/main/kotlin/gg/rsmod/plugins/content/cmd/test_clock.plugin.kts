package gg.rsmod.plugins.content.cmd

import gg.rsmod.plugins.api.TestClock

/**
 * OPSLAAN-GEREEDSCHAP/03 (soort 16): command-port 'testclock' moves the game's wall clock on a TEST server, so a scenario can
 * check daily resets (diary/skillcape/shop dailies), the next Deadman breach and farming growth without waiting.
 *   testclock            -> 'testclock offset=<min>m now=<UTC>'
 *   testclock +2h|+90m|+1d -> moves forward, re-syncs the farming tick, same reply
 *   testclock reset      -> back to the real clock
 * Refused outside SharedDataFiles.testServer() (live never moves).
 */
gg.rsmod.game.CommandServerCommands.handlers["testclock"] = { w, a ->
    val arg = a.getOrNull(0)
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "testclock: test server only"
    } else if (arg != null && arg != "reset" && TestClock.parse(arg) == null) {
        "usage: testclock [+<n>m|+<n>h|+<n>d|reset]"
    } else {
        when (arg) {
            null -> Unit
            "reset" -> {
                TestClock.reset()
                gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.resyncSchedule()
            }
            else -> TestClock.advance(TestClock.parse(arg)!!)
        }
        if (arg != null) gg.rsmod.plugins.content.skills.farming.core.FarmTicker.initialize(w)
        "testclock offset=${TestClock.offsetMillis / 60_000}m now=${TestClock.utcNow().withNano(0)} day=${TestClock.utcEpochDay()} breach: ${gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.statusLine()}"
    }
}
