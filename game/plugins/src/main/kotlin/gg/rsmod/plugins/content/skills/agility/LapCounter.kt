package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

/**
 * The laps of every Agility course (OSRS Wiki "Grace": "Grace keeps count of the number of completed laps of every rooftop or agility course in
 * the game. Players may speak to Grace to toggle completed lap chatbox announcements, which does not disable tracking their count.").
 */
object LapCounter {
    /** "event=count;...", keyed by the lap event of the course. */
    private val LAPS = AttributeKey<String>(persistenceKey = "agility_laps")
    private val SILENT = AttributeKey<Boolean>(persistenceKey = "agility_lap_counter_off")

    /** The lap event of each course (SkillingPets.agilityLap) and its name in the chat line. */
    val COURSES: Map<String, String> =
        linkedMapOf(
            "lap:35609" to "Gnome Stronghold Agility",
            "lap:44376" to "Barbarian Outpost",
            "lap:34666" to "Wilderness Agility",
            "lap:32597" to "Werewolf Agility",
            "lap:9901" to "Agility Pyramid",
            "lap:ape atoll" to "Ape Atoll Agility",
            "lap:varrock" to "Varrock Rooftop",
            "lap:seers" to "Seers' Village Rooftop",
            "lap:pollnivneach" to "Pollnivneach Rooftop",
            "lap:rellekka" to "Rellekka Rooftop",
            "lap:shayzien" to "Shayzien Basic Course",
            "lap:shayzien_advanced" to "Shayzien Advanced Course",
        )

    fun parse(saved: String?): Map<String, Int> =
        saved.orEmpty().split(';').mapNotNull { row -> row.substringAfterLast('=').toIntOrNull()?.let { row.substringBeforeLast('=') to it } }.toMap()

    fun laps(player: Player, event: String): Int = parse(player.attr[LAPS])[event] ?: 0

    fun on(player: Player): Boolean = player.attr[SILENT] != true

    /** A finished lap: counted for every course, told only while the counter is on. */
    fun lap(player: Player, event: String) {
        val course = COURSES[event] ?: return
        val laps = parse(player.attr[LAPS]).toMutableMap()
        val count = (laps[event] ?: 0) + 1
        laps[event] = count
        player.attr[LAPS] = laps.entries.joinToString(";") { "${it.key}=${it.value}" }
        if (on(player)) player.message("Your $course lap count is: <col=ff0000>${"%,d".format(java.util.Locale.US, count)}</col>.")
    }

    /** Turns the chat line on or off; what Grace says. */
    fun toggle(player: Player): String {
        if (on(player)) {
            player.attr[SILENT] = true
            return "Sure, I've disabled your lap counter messages, if you want to turn it back on, so you can see your total laps after you finish one, speak to me again."
        }
        player.attr.remove(SILENT)
        return "Sure, I've turned on your lap counter, you'll get a message when you complete a lap on a rooftop course. To help you keep track."
    }
}
