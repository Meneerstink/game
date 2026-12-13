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

    companion object {
        const val REPEAT_MS = 5 * 60 * 1000L

        val world = StaffAlerts()
    }
}
