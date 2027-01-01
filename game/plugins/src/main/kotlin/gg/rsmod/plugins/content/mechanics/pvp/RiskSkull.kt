package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.SkullIcon
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.hasSkullIcon
import gg.rsmod.plugins.api.ext.setSkullIcon
import gg.rsmod.plugins.content.mechanics.death.DeathRules
import gg.rsmod.plugins.content.mechanics.death.ItemRiskValueProvider

/**
 * Risk-coloured skulls, exactly like OSRS Deadman: Annihilation (owner 2026-09-26):
 *  - every player always shows a skull in the colour of the value they would lose right now ([calculateRiskedValue] -
 *    the very rules of the real death, [DeathRules.pvpLoss]);
 *  - the colour is only recalculated in a dangerous area and stays frozen in safe zones ([FROZEN_TIER], anti-scouting);
 *  - a really skulled player (or a loot key carrier) shows the yellow-eyed variant of the tier ([SkullIcon.skulled]).
 * The client's skull-timer HUD draws the local player's own head icon, so it always shows the same skull.
 *
 * Thresholds are the owner's explicit 2026-09-16 values:
 *
 * | Tier   | Risk                  |
 * |--------|-----------------------|
 * | Bronze | <= 200,000            |
 * | Iron   | 200,001 - 800,000     |
 * | Green  | 800,001 - 2,000,000   |
 * | Blue   | 2,000,001 - 8,000,000 |
 * | Red    | 8,000,001+            |
 */object RiskSkull {
    const val BRONZE_MAX = 200_000L
    const val IRON_MAX = 800_000L
    const val GREEN_MAX = 2_000_000L
    const val BLUE_MAX = 8_000_000L

    fun tierFor(riskedValue: Long): SkullIcon =
        when {
            riskedValue <= 0L -> SkullIcon.NONE
            riskedValue <= BRONZE_MAX -> SkullIcon.DMM_VERY_LOW_RISK
            riskedValue <= IRON_MAX -> SkullIcon.DMM_LOW_RISK
            riskedValue <= GREEN_MAX -> SkullIcon.DMM_MEDIUM_RISK
            riskedValue <= BLUE_MAX -> SkullIcon.DMM_HIGH_RISK
            else -> SkullIcon.DMM_VERY_HIGH_RISK
        }

    /**
     * The value [player] would give away if a player killed them right now: [DeathRules.pvpLoss] - the very rules the real
     * death runs (a PvP death keeps nothing, N503 D1/D2; conversions, untradeable repair coins at the level-20 rule of the player's
     * current tile and the loot behind carried keys), valued like the keep-1 ranking
     * ([DeathRules.rankValue]: guide price, coins at face value).
     */
    fun calculateRiskedValue(
        player: Player,
        valueProvider: ItemRiskValueProvider = DeathRules.rankValue(player.world),
    ): Long =
        DeathRules.pvpLoss(
            player = player,
            deepWilderness = DeathRules.deepWilderness(player.tile),
            value = valueProvider,
        ).sumOf { valueProvider.getValue(it.id) * it.amount }
    /** Loot keys carried in the inventory (0-5); OSRS Deadman: "The number of keys on the icon
     * reflects the number of keys a player has in their inventory." */
    fun heldKeys(player: Player): Int = LootKeys.heldKeyIndexes(player).size.coerceIn(0, LootKeys.MAX_KEYS)

    /**
     * The tier colour, last computed in a dangerous area (persisted). Owner 2026-09-26, OSRS Deadman anti-scouting: the colour
     * is only recalculated while the player stands in a dangerous area and stays frozen in safe zones, so it never leaks the
     * live value after a login or a teleport into a city.
     */
    val FROZEN_TIER = gg.rsmod.game.model.attr.AttributeKey<Int>(persistenceKey = "risk_skull_tier")

    /**
     * Admin `skullme <colour>` (owner 2026-10-09 Q9, for photos): the head icon shown instead of the risk skull until
     * `skullme off` or logout (not persisted). Only the icon - every "is skulled" rule keeps reading [PvpSkull.isSkulled].
     */
    val ADMIN_ICON = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /** FOTOBOTS 05-12 (owner 'keys op hun hoofd ... alsof ze kills hebben'): forced loot-key count on the head icon (0-5), photos only. */
    val ADMIN_KEYS = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /** The dark-eyed tier [player] shows right now: live in a dangerous area, frozen in a safe one (bronze if never seen). */
    fun tierNow(
        player: Player,
        valueProvider: ItemRiskValueProvider = DeathRules.rankValue(player.world),
    ): SkullIcon {
        // SKULLKLEUR-BOT-1812 (owner: 'een bot spawnt altijd met bronze skull ookal heeft die dure gear aan'): a photo bot never
        // stood in a dangerous area, so its frozen colour stayed bronze; a photo bot always shows the colour of what it wears now.
        if (player.attr[gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR] == true || AreaState.isDangerous(player.zoneTile())) {
            val live = tierFor(calculateRiskedValue(player, valueProvider)).let { if (it == SkullIcon.NONE) SkullIcon.DMM_VERY_LOW_RISK else it }
            player.attr[FROZEN_TIER] = live.id
            return live
        }
        return player.attr[FROZEN_TIER]?.let { SkullIcon.forId(it) }?.takeIf { it.id in 8..12 } ?: SkullIcon.DMM_VERY_LOW_RISK
    }

    /**
     * N510 / N503 D15 (owner 2026-11-01: "of je kunt respawnen met een skull dit mag nooit"): after a death the colour is worked out
     * again from what the player still carries - also in the safe zone they respawn in, the one moment the frozen colour
     * ([FROZEN_TIER]) may change outside a dangerous area: the death itself changed the risk, it leaks nothing.
     */
    fun recalculateAfterDeath(
        player: Player,
        valueProvider: ItemRiskValueProvider = DeathRules.rankValue(player.world),
    ) {
        val live = tierFor(calculateRiskedValue(player, valueProvider)).let { if (it == SkullIcon.NONE) SkullIcon.DMM_VERY_LOW_RISK else it }
        player.attr[FROZEN_TIER] = live.id
        refresh(player, valueProvider)
    }

    /**
     * The icon [player] should show right now. Owner 2026-09-26 (OSRS Deadman: Annihilation): every player always shows a
     * risk-coloured skull; a real skull ([PvpSkull.isSkulled] - attacked first, Emblem Trader) or carried loot keys show its
     * yellow-eyed variant. Only the icon changes here: every "is skulled" decision keeps reading [PvpSkull.isSkulled].
     */
    fun iconFor(
        player: Player,
        valueProvider: ItemRiskValueProvider = DeathRules.rankValue(player.world),
    ): SkullIcon {
        player.attr[ADMIN_ICON]?.let { forced -> SkullIcon.forId(forced)?.let { return it } }
        val tier = tierNow(player, valueProvider)
        return if (PvpSkull.isSkulled(player) || heldKeys(player) > 0) tier.skulled() else tier
    }
    /**
     * Refreshes [player]'s head icon and loot-key count from the current skull state and risk. A
     * no-op when nothing changed, so it is safe to call every cycle. [valueProvider] is threaded
     * through to [calculateRiskedValue] for cache-free testability.
     */
    fun refresh(
        player: Player,
        valueProvider: ItemRiskValueProvider = DeathRules.rankValue(player.world),
    ) {
        val keys = player.attr[ADMIN_KEYS]?.coerceIn(0, LootKeys.MAX_KEYS) ?: heldKeys(player)
        var changed = false
        if (player.lootKeyIcons != keys) {
            player.lootKeyIcons = keys
            changed = true
        }
        val icon = iconFor(player, valueProvider)
        if (!player.hasSkullIcon(icon)) {
            player.setSkullIcon(icon)
            changed = false // setSkullIcon already queued the appearance update
        }
        if (changed) {
            player.addBlock(UpdateBlockType.APPEARANCE)
        }
    }

    private val SEEN = gg.rsmod.game.model.attr.AttributeKey<Long>()
    private val SEEN_CYCLE = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /** At the latest this many ticks after the last time the value is worked out again (a price that changed). */
    const val RECHECK_TICKS = 10

    /**
     * [refresh] for the timer that runs every tick: only when something the icon depends on changed. Working out the value of everything a player carries,
     * every tick and for every player, was the second cost of the server with 300 players online (run 1-1-2027).
     */
    fun refreshIfChanged(player: Player) {
        val seen = signature(player)
        val cycle = player.world.currentCycle
        val last = player.attr[SEEN_CYCLE]
        if (last != null && cycle - last in 0 until RECHECK_TICKS && player.attr[SEEN] == seen) return
        player.attr[SEEN] = seen
        player.attr[SEEN_CYCLE] = cycle
        refresh(player)
    }

    /** What he carries and wears, where he stands and whether he is skulled. */
    internal fun signature(player: Player): Long {
        var sum = 17L
        fun mix(value: Int) { sum = sum * 1_000_003L + value }
        for (container in listOf(player.inventory, player.equipment)) {
            for (item in container.rawItems) {
                mix(item?.id ?: -1)
                mix(item?.amount ?: 0)
                if (item != null && item.attr.isNotEmpty()) mix(item.attr.hashCode())
            }
        }
        mix(if (AreaState.isDangerous(player.zoneTile())) 1 else 0)
        mix(if (DeathRules.deepWilderness(player.tile)) 1 else 0)
        mix(if (player.tile.getWildernessLevel() > 0) 1 else 0)
        mix(if (PvpSkull.isSkulled(player)) 1 else 0)
        mix(player.attr[ADMIN_ICON] ?: -1)
        mix(player.attr[ADMIN_KEYS] ?: -1)
        mix(player.attr[FROZEN_TIER] ?: -1)
        mix(player.skullIcon)
        mix(player.lootKeyIcons)
        return sum
    }
}
