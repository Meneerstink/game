package gg.rsmod.game.service.world

import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.service.log.ActivityLog

/** Anti-cheat alerts (AC-5): a red chat line for every online moderator or higher, and a line in the [ActivityLog]. */
class StaffAlerts(private val clock: () -> Long = System::currentTimeMillis) {
    private val lastShown = HashMap<String, Long>()

    /** A login refused by the two-accounts limit. Staff see one line per account per [REPEAT_MS]; a client may keep retrying. */
    fun multilogRefused(
        world: World,
        client: Client,
        reason: String,
    ) {
        ActivityLog.write(
            "MULTILOG_REFUSED",
            "account" to ActivityLog.quoted(client),
            "shared" to ActivityLog.quoted(reason),
            "ip" to client.ipAddress?.hostAddress,
        )
        val now = clock()
        lastShown.values.removeIf { now - it >= REPEAT_MS }
        if (lastShown.putIfAbsent(client.username.lowercase(), now) != null) return
        val line = "<col=ff0000>[Anti-cheat] ${client.username} was refused: already 2 accounts online on the same $reason."
        for (staff in world.players.entries) {
            if (staff == null || Privilege.MOD_POWER !in staff.privilege.powers) continue
            staff.write(MessageGameMessage(type = 0, message = line, username = null))
        }
    }

    /**
     * AC/01 (spec 11-12 'killcap 15' + skill rsps-anticheat 2: kill farming 'flagged for mods'): a PvP kill the kill rules
     * did not count or found suspicious (alt on the same IP/PC, fed kill, repeat victim, daily cap, gifted risk) used to go only
     * to the emblem log. Now it is a PK_SUSPICIOUS line in the [ActivityLog] (always) and a red line for online staff, at most
     * once per killer/victim pair per [REPEAT_MS] so a farming pair does not flood the staff chat. Returns true when staff were told.
     */
    fun suspiciousKill(
        world: World,
        killer: String,
        victim: String,
        verdict: String,
        notes: String,
    ): Boolean {
        ActivityLog.write(
            "PK_SUSPICIOUS",
            "killer" to ActivityLog.quoted(killer),
            "victim" to ActivityLog.quoted(victim),
            "verdict" to verdict,
            "notes" to ActivityLog.quoted(notes),
        )
        val now = clock()
        lastShown.values.removeIf { now - it >= REPEAT_MS }
        val a = killer.lowercase()
        val b = victim.lowercase()
        val key = "pk:" + if (a < b) "$a|$b" else "$b|$a"
        if (lastShown.putIfAbsent(key, now) != null) return false
        val line = "<col=ff0000>[Anti-cheat] Suspicious kill: $killer killed $victim ($notes). ::linked $killer"
        // Called from inside the death pipeline (exactly-once item transfer): an alert may never break a death.
        return runCatching {
            for (staff in world.players.entries) {
                if (staff == null || Privilege.MOD_POWER !in staff.privilege.powers) continue
                staff.write(MessageGameMessage(type = 0, message = line, username = null))
            }
        }.isSuccess
    }

    companion object {
        const val REPEAT_MS = 5 * 60 * 1000L

        val world = StaffAlerts()
    }
}
