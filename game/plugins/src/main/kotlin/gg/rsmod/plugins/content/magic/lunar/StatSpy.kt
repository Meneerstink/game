package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText

/**
 * STAT-SPY-CHATBOX-1812 (owner: 'stat spy laat in chatbox zien check de donors op interface'): Stat Spy shows the target's levels in
 * the cache's own Stat Spy window 523 over the side tabs, like Darkan 727 LunarSpellbook.kt:992-1030 (sendInventoryInterface(523),
 * component 103 'Player:<br>name', per skill level at 1 + i*4 and its base level at 2 + i*4, 106 the life points) and OSRS / Zenyte
 * StatSpy.java:51-59 (the target reads '<name> is spying upon your stats...'). Component 105 is the window's own Close button; the
 * window also closes when the caster walks away.
 */
object StatSpy {
    const val INTERFACE = 523
    const val NAME = 103
    const val CLOSE = 105
    const val LIFEPOINTS = 106
    val WATCH = TimerKey("stat_spy_watch")
    private val FROM = AttributeKey<Tile>()

    /** Darkan's component order (the order of the window's skill rows). */
    val ORDER = listOf(
        Skills.ATTACK, Skills.CONSTITUTION, Skills.MINING, Skills.STRENGTH, Skills.AGILITY, Skills.SMITHING, Skills.DEFENCE,
        Skills.HERBLORE, Skills.FISHING, Skills.RANGED, Skills.THIEVING, Skills.COOKING, Skills.PRAYER, Skills.CRAFTING,
        Skills.FIREMAKING, Skills.MAGIC, Skills.FLETCHING, Skills.WOODCUTTING, Skills.RUNECRAFTING, Skills.SLAYER, Skills.FARMING,
        Skills.CONSTRUCTION, Skills.HUNTER, Skills.SUMMONING, Skills.DUNGEONEERING,
    )

    fun levelComponent(index: Int) = 1 + index * 4

    fun open(player: Player, target: Player) {
        player.openInterface(INTERFACE, InterfaceDestination.TAB_AREA)
        player.setComponentText(INTERFACE, NAME, "Player:<br>${target.username}")
        ORDER.forEachIndexed { i, skill ->
            player.setComponentText(INTERFACE, levelComponent(i), target.skills.getCurrentLevel(skill).toString())
            player.setComponentText(INTERFACE, levelComponent(i) + 1, target.skills.getMaxLevel(skill).toString())
        }
        player.setComponentText(INTERFACE, LIFEPOINTS, "Lifepoints: ${target.getCurrentLifepoints()}/${target.getMaximumLifepoints()}")
        player.attr[FROM] = player.tile
        player.timers[WATCH] = 1
        target.message("${player.username} is spying upon your stats...")
    }

    /** Every tick while open: walking away closes the window (Darkan closes inventory windows on movement). */
    fun watch(player: Player) {
        if (!player.isInterfaceVisible(INTERFACE)) return
        if (player.attr[FROM] != player.tile) {
            close(player)
            return
        }
        player.timers[WATCH] = 1
    }

    fun close(player: Player) {
        player.attr.remove(FROM)
        player.timers.remove(WATCH)
        if (player.isInterfaceVisible(INTERFACE)) player.closeInterface(InterfaceDestination.TAB_AREA)
    }
}
