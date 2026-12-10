package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.game.model.FollowerDetailsWidgets as Widget

internal object FollowerDetailsStats {
    private val ENABLED = AttributeKey<Boolean>()
    private val RENDERED = AttributeKey<Values>()
    private val LAYOUT_V2 = AttributeKey<Boolean>()

    /** The text the second FollowerDetailsLayoutTool apply bakes into 662:[Widget.NO_FOLLOWER]. */
    internal const val NO_FOLLOWER_TEXT = "You don't have a follower."

    private data class Values(
        val currentHp: Int,
        val maxHp: Int,
        val combatLevel: Int?,
        val specialPoints: Int,
        val seconds: Long,
    ) {
        val hpFillX: Int
            get() = ((currentHp.toLong() * Widget.HP_WIDTH) / maxHp).toInt() - Widget.HP_WIDTH
        val specialX: Int
            get() = specialFillX(specialPoints)
        val time: String
            get() = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    }

    fun mounted(player: Player) {
        player.attr[ENABLED] = cacheHasMetrics(player)
    }

    // A server can be built and started before the two caches are migrated.
    private fun cacheHasMetrics(player: Player): Boolean =
        runCatching { player.world.filestore.index(3).archive(SummoningUi.PANEL)?.fileIds()?.contains(Widget.METRICS) == true }
            .getOrDefault(false)

    /**
     * Claude 10-12 (rb photo TAB-SUMMONING-CLANCHAT-05, fixed mode): at login 662 is mounted by the gameframe, not by
     * [SummoningUi.restorePanel], so [mounted] never ran and HP / Combat lvl / attack stayed hidden until a window-mode switch.
     */
    fun enabled(player: Player): Boolean = player.attr[ENABLED] ?: cacheHasMetrics(player).also { player.attr[ENABLED] = it }

    /**
     * FOLLOWER-DETAILS-TAB 01/03/05: the frames, the 'no follower' line and the blue special bar exist only after the second
     * cache apply; on an older cache 662:5-10 are still hidden legacy graphics that must not be shown or moved.
     */
    fun layoutV2(player: Player): Boolean =
        player.attr[LAYOUT_V2] ?: runCatching {
            player.world.filestore.data(3, SummoningUi.PANEL, Widget.NO_FOLLOWER)?.let { String(it, Charsets.ISO_8859_1).contains(NO_FOLLOWER_TEXT) } == true
        }.getOrDefault(false).also { player.attr[LAYOUT_V2] = it }

    fun specialFillX(points: Int): Int =
        (points.coerceIn(0, Familiar.MAX_SPECIAL_POINTS) * Widget.SPECIAL_WIDTH) / Familiar.MAX_SPECIAL_POINTS - Widget.SPECIAL_WIDTH

    fun refresh(player: Player, familiar: Npc?, force: Boolean) {
        if (!enabled(player)) return
        val previous = player.attr[RENDERED]
        val panel = SummoningUi.PANEL
        if (force || (familiar == null) != (previous == null)) {
            player.setComponentHidden(panel, Widget.METRICS, familiar == null)
        }
        if (familiar == null) {
            player.attr.remove(RENDERED)
            return
        }

        val maxHp = familiar.getMaximumLifepoints().coerceAtLeast(1)
        val cycles = if (player.timers.has(FAMILIAR_LIFETIME_TIMER)) player.timers[FAMILIAR_LIFETIME_TIMER] else 0
        val current = Values(
            familiar.getCurrentLifepoints().coerceIn(0, maxHp),
            maxHp,
            SummoningCombatLevels.forNpc(familiar.id),
            Familiar.currentSpecialPoints(player),
            (cycles.coerceAtLeast(0).toLong() * player.world.gameContext.cycleTime + 999) / 1000,
        )
        if (force || previous == null || previous.currentHp != current.currentHp || previous.maxHp != current.maxHp) {
            player.setComponentText(panel, Widget.HP, "HP: ${current.currentHp} / ${current.maxHp}")
            player.setComponentPosition(panel, Widget.HP_FILL, current.hpFillX, 0)
        }
        if (force || previous == null || previous.combatLevel != current.combatLevel) {
            player.setComponentText(panel, Widget.COMBAT_LEVEL, "Combat lvl: ${current.combatLevel ?: "-"}")
        }
        if (force || previous?.specialPoints != current.specialPoints) {
            player.setComponentText(panel, Widget.SPECIAL_POINTS, current.specialPoints.toString())
            if (layoutV2(player)) player.setComponentPosition(panel, Widget.SPECIAL_FILL, current.specialX, 0)
        }
        if (force || previous?.seconds != current.seconds) {
            player.setComponentText(panel, Widget.TIME, current.time)
        }
        player.attr[RENDERED] = current
    }
}
