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
    private val LAYOUT_V3 = AttributeKey<Boolean>()
    private val LAYOUT_V4 = AttributeKey<Boolean>()
    private val LAYOUT_V5 = AttributeKey<Boolean>()

    /** v4: a full combat bar = the strongest familiar (Steel titan, 230). */
    private val TOP_LEVEL: Int by lazy { SummoningCombatLevels.levels.values.max() }

    /** v4: how far an upright bar's fill hangs below its top: 0 = full, [height] = empty; anything above zero shows 1 px. */
    internal fun fillY(value: Int, max: Int, height: Int = Widget.BAR_HEIGHT): Int {
        if (value <= 0 || max <= 0) return height
        val filled = (value.coerceAtMost(max).toLong() * height * 2 + max) / (max * 2L)
        return height - filled.toInt().coerceAtLeast(1)
    }

    internal fun combatFillY(level: Int?): Int = fillY(level ?: 0, TOP_LEVEL)

    /** FOLLOWER-DETAILS-TAB/08 (design F, owner 11-12: 'bij geen pet ... N/A BIJ COMBAT HP TIMER'). */
    internal const val NOT_AVAILABLE = "N/A"

    /**
     * FOLLOWER-DETAILS-TAB/08: a pet never runs out (OSRS), so its time line says so instead of a countdown. Keuze agent 11-12
     * (vooronderzoek punt 4: 'geen aftelling maar de werkelijke staat'), eigenaar nakijken.
     */
    internal const val PET_TIME = "No limit"

    /**
     * SPELER-20270102-16: what the blue bar of layout v5 shows. A battle pet: the time until his special and a green tick when it is [ready]; a
     * familiar: his points, and ready when he has enough of them for a scroll the player carries.
     */
    internal data class Special(val points: Int, val text: String, val ready: Boolean, val tick: Boolean)

    internal val NO_SPECIAL = Special(0, NOT_AVAILABLE, ready = false, tick = false)

    internal fun special(player: Player, familiar: Npc?, pet: Npc?): Special {
        if (familiar != null) {
            val points = Familiar.currentSpecialPoints(player)
            return Special(points, points.toString(), SummoningSpecialMoves.canUse(player), tick = false)
        }
        val fighter = pet?.let { BarrowsPets.fighter(it.id) }
        if (fighter == null || fighter.special == FightingPet.Special.NONE) return NO_SPECIAL
        val seconds = BarrowsPets.specialSeconds(player)
        if (seconds == 0) return Special(Familiar.MAX_SPECIAL_POINTS, "", ready = true, tick = true)
        return Special(BarrowsPets.specialPoints(player), "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}", ready = false, tick = false)
    }

    private data class Values(
        val currentHp: Int,
        val maxHp: Int,
        val combatLevel: Int?,
        val specialPoints: Int,
        val seconds: Long?,
        val special: Special = NO_SPECIAL,
    ) {
        val hpFillX: Int
            get() = if (maxHp <= 0) -Widget.HP_WIDTH else ((currentHp.toLong() * Widget.HP_WIDTH) / maxHp).toInt() - Widget.HP_WIDTH
        val specialX: Int
            get() = specialFillX(specialPoints)
        val time: String
            get() = seconds?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" } ?: PET_TIME
    }

    /** No follower: every value N/A, both bars empty. */
    private val EMPTY = Values(0, 0, null, 0, -1L)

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

    /** FOLLOWER-DETAILS-TAB/08: the cache carries layout v3 (old tab + design v4) once its last component exists. */
    fun layoutV3(player: Player): Boolean =
        player.attr[LAYOUT_V3] ?: runCatching {
            player.world.filestore.index(3).archive(SummoningUi.PANEL)?.fileIds()?.contains(Widget.LAST) == true
        }.getOrDefault(false).also { player.attr[LAYOUT_V3] = it }

    /** FOLLOWER-DETAILS-TAB-2612: the cache carries layout v4 (the original tab + two upright bars). */
    fun layoutV4(player: Player): Boolean =
        player.attr[LAYOUT_V4] ?: runCatching {
            player.world.filestore.index(3).archive(SummoningUi.PANEL)?.fileIds()?.contains(Widget.V4) == true
        }.getOrDefault(false).also { player.attr[LAYOUT_V4] = it }

    /** SPELER-20270102-16: the cache carries layout v5 (round orbs, the blue bar is the special). */
    private fun layoutV5(player: Player): Boolean =
        player.attr[LAYOUT_V5] ?: runCatching {
            player.world.filestore.index(3).archive(SummoningUi.PANEL)?.fileIds()?.contains(Widget.V5) == true
        }.getOrDefault(false).also { player.attr[LAYOUT_V5] = it }

    fun specialFillX(points: Int): Int =
        (points.coerceIn(0, Familiar.MAX_SPECIAL_POINTS) * Widget.SPECIAL_WIDTH) / Familiar.MAX_SPECIAL_POINTS - Widget.SPECIAL_WIDTH

    /** The combat level shown for [npc]: the summoning table for a familiar, the npc definition for a pet (design F: real data). */
    fun combatLevel(npc: Npc): Int? =
        SummoningCombatLevels.forNpc(npc.id) ?: BarrowsPets.combatLevel(npc.id) ?: npc.def.combatLevel.takeIf { it > 0 } // 0 = no combat (667 pets) -> N/A

    fun refresh(player: Player, familiar: Npc?, force: Boolean, pet: Npc? = null) {
        if (!enabled(player)) return
        val v3 = layoutV3(player)
        val follower = familiar ?: pet?.takeIf { v3 }
        val previous = player.attr[RENDERED]
        val panel = SummoningUi.PANEL
        if (force || (follower == null) != (previous == null || previous === EMPTY)) {
            player.setComponentHidden(panel, Widget.METRICS, follower == null && !v3)
        }
        if (follower == null && !v3) {
            player.attr.remove(RENDERED)
            return
        }

        val current = if (follower == null) EMPTY else {
            val maxHp = follower.getMaximumLifepoints().coerceAtLeast(1)
            val cycles = if (familiar != null && player.timers.has(FAMILIAR_LIFETIME_TIMER)) player.timers[FAMILIAR_LIFETIME_TIMER] else 0
            Values(
                follower.getCurrentLifepoints().coerceIn(0, maxHp),
                maxHp,
                combatLevel(follower),
                when {
                    familiar != null -> Familiar.currentSpecialPoints(player)
                    // BARROWS-PETS-2: a brother uses his special by himself; the bar fills up to the next one.
                    BarrowsPets.fighter(follower.id)?.special?.let { it != FightingPet.Special.NONE } == true -> BarrowsPets.specialPoints(player)
                    else -> 0
                },
                if (familiar != null) (cycles.coerceAtLeast(0).toLong() * player.world.gameContext.cycleTime + 999) / 1000 else null,
                if (layoutV5(player)) special(player, familiar, pet) else NO_SPECIAL,
            )
        }
        val empty = current === EMPTY
        if (layoutV4(player)) {
            refreshV4(player, previous.takeUnless { force }, current)
            player.attr[RENDERED] = current
            return
        }
        if (force || previous == null || previous.currentHp != current.currentHp || previous.maxHp != current.maxHp || (previous === EMPTY) != empty) {
            player.setComponentText(panel, Widget.HP, if (empty) "HP: $NOT_AVAILABLE" else "HP: ${current.currentHp} / ${current.maxHp}")
            player.setComponentPosition(panel, Widget.HP_FILL, current.hpFillX, 0)
        }
        if (force || previous == null || previous.combatLevel != current.combatLevel || (previous === EMPTY) != empty) {
            player.setComponentText(panel, Widget.COMBAT_LEVEL, "Combat lvl: ${if (empty) NOT_AVAILABLE else current.combatLevel ?: if (v3) NOT_AVAILABLE else "-"}")
        }
        if (force || previous?.specialPoints != current.specialPoints) {
            if (!v3) player.setComponentText(panel, Widget.SPECIAL_POINTS, current.specialPoints.toString())
            if (v3) player.setComponentPosition(panel, Widget.SPECIAL_FILL, current.specialX, 0)
        }
        if (force || previous?.seconds != current.seconds || (previous === EMPTY) != empty) {
            player.setComponentText(panel, Widget.TIME, if (empty) NOT_AVAILABLE else current.time)
        }
        player.attr[RENDERED] = current
    }

    /** v5: the blue bar, the orb on it and the words below it. */
    private fun refreshSpecial(player: Player, previous: Special?, current: Special) {
        val panel = SummoningUi.PANEL
        if (previous?.text != current.text) player.setComponentText(panel, Widget.COMBAT_LEVEL, current.text)
        if (previous?.points != current.points) {
            val y = fillY(current.points, Familiar.MAX_SPECIAL_POINTS, Widget.V5_BAR_HEIGHT)
            player.setComponentPosition(panel, Widget.SPECIAL_FILL, 0, y)
            player.setComponentPosition(panel, Widget.READY_FILL, 0, y)
        }
        if (previous?.ready != current.ready) {
            for (id in listOf(Widget.ORB_SPECIAL, Widget.SPECIAL_FILL)) player.setComponentHidden(panel, id, current.ready)
            for (id in listOf(Widget.ORB_READY, Widget.READY_FILL)) player.setComponentHidden(panel, id, !current.ready)
        }
        if (previous?.tick != current.tick) player.setComponentHidden(panel, Widget.TICK, !current.tick)
    }

    /** v4: HP and combat level as upright bars with only the number below; the time in the original tab's own style (42.53). */
    private fun refreshV4(player: Player, previous: Values?, current: Values) {
        val panel = SummoningUi.PANEL
        val empty = current === EMPTY
        val changed = previous == null || (previous === EMPTY) != empty
        val v5 = layoutV5(player)
        if (changed || previous?.currentHp != current.currentHp || previous.maxHp != current.maxHp) {
            player.setComponentText(panel, Widget.HP, if (empty) NOT_AVAILABLE else current.currentHp.toString())
            player.setComponentPosition(panel, Widget.HP_FILL, 0, fillY(current.currentHp, current.maxHp, if (v5) Widget.V5_BAR_HEIGHT else Widget.BAR_HEIGHT))
        }
        if (v5) {
            refreshSpecial(player, previous?.special.takeUnless { changed }, current.special)
        } else if (changed || previous?.combatLevel != current.combatLevel) {
            player.setComponentText(panel, Widget.COMBAT_LEVEL, current.combatLevel?.toString() ?: NOT_AVAILABLE)
            player.setComponentPosition(panel, Widget.COMBAT_FILL, 0, combatFillY(current.combatLevel))
        }
        if (changed || previous?.seconds != current.seconds) {
            // A pet never runs out, and "No limit" does not fit beside the divider.
            val seconds = current.seconds?.takeUnless { empty }
            player.setComponentText(panel, Widget.TIME, seconds?.let { "${it / 60}.${(it % 60).toString().padStart(2, '0')}" } ?: NOT_AVAILABLE)
        }
    }
}
