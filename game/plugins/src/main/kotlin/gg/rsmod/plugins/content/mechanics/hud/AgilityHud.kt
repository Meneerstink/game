package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills

/**
 * RUNELITE-PLUGINS-12/31 (nachtrun 06-12, eigenaar 06-12 'agility plugin runelite'): the server half of RuneLite's Agility plugin.
 * RuneLite knows the obstacles from its Obstacles id lists and a lap from the course's lap message; here the server says it:
 * - `agilo|<course ids>|<shortcut ids>` at login: every object whose option is handled by the agility code (courses, shortcuts, cliffsides,
 *   pyramid; PluginRepository.objectsBoundBy on the agility package) - the client draws their clickboxes ("Show clickboxes");
 * - `agilap|<lap xp>|<xp to the next level>` when a lap is completed (SkillingPets.agilityLap and the werewolf / pyramid lap ends)
 *   - the client's lap counter (laps, laps per hour, laps until goal).
 */
object AgilityHud {
    /** The agility xp when the previous lap ended (this session): the next lap's xp is the difference. */
    private val LAST_LAP_XP = AttributeKey<Double>()

    @Volatile private var obstacles: String? = null

    private const val PACKAGE = "gg.rsmod.plugins.content.skills.agility."

    /** A shortcut script (agility_shortcuts, sourced_shortcuts, grapple_shortcuts, cliffsides, ShortcutSupport / DarkanShortcuts). */
    fun isShortcutScript(className: String): Boolean {
        val name = className.removePrefix(PACKAGE).lowercase()
        return "shortcut" in name || "cliffside" in name
    }

    /** `agilo|<course obstacle ids>|<shortcut ids>` (comma lists): the client draws both, shortcuts only with "Highlight agility shortcuts". */
    fun obstacleIds(world: World): String =
        obstacles ?: run {
            val shortcuts = world.plugins.objectsBoundBy { it.startsWith(PACKAGE) && isShortcutScript(it) }
            val courses = world.plugins.objectsBoundBy { it.startsWith(PACKAGE) && !isShortcutScript(it) }.filter { it !in shortcuts }
            "agilo|${courses.joinToString(",")}|${shortcuts.joinToString(",")}"
        }.also { obstacles = it }

    fun login(player: Player) {
        player.attr.remove(LAST_LAP_XP)
        ClientHud.send(player, obstacleIds(player.world))
    }

    fun payload(lapXp: Int, xpToNext: Int): String = "agilap|$lapXp|$xpToNext"

    /** A lap ended: the xp of this lap (0 for the first lap of a session, it is not known) and the xp left to the next level. */
    fun lap(player: Player) {
        val xp = player.skills.getCurrentXp(Skills.AGILITY)
        val last = player.attr[LAST_LAP_XP]
        player.attr[LAST_LAP_XP] = xp
        val level = player.skills.getMaxLevel(Skills.AGILITY)
        val toNext = if (level >= 99) 0 else (SkillSet.getXpForLevel(level + 1) - xp).toInt().coerceAtLeast(0)
        ClientHud.send(player, payload(if (last == null) 0 else (xp - last).toInt().coerceAtLeast(0), toNext))
    }
}
