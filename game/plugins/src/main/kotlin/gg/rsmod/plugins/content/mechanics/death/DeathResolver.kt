package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.action.PlayerDeathAction
import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.attr.PVP_AGGRESSOR_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.PVP_AGGRESSOR_WINDOW_TIMER
import gg.rsmod.plugins.api.cfg.Items

/**
 * Where a death took place, for the purposes of item-risk resolution:
 * a Wilderness/PvP death (no gravestone - lost items become killer-owned
 * ground loot) or a PvM/safe death (lost items go into recovery/gravestone
 * state).
 *
 * Classification is cause-based: a player killer means PvP loot regardless of the victim's
 * coordinates, while an NPC/environmental death means recovery even in the Wilderness. The
 * legacy [WILDERNESS_PVP] enum name is retained for compatibility with existing breakable,
 * loot-key and logging consumers; its meaning is now "player-caused PvP loot".
 *
 * A player who is killed by an NPC immediately after being hit by another player is still a PvP
 * death while the shared aggressor window is active. This closes the delayed-hit/NPC-last-hit
 * boundary without inventing a new timer or a second combat attribution system.
 */
enum class DeathContext {
    WILDERNESS_PVP,
    PVM_SAFE,
}

/**
 * The complete, side-effect-free result of resolving a player's death: where
 * it happened, who (if anyone) is credited as the killer, and which item
 * stacks are protected vs. lost. Nothing about the player or world has been
 * mutated yet - see `DeathExecutor` for the execution layer that acts on
 * this result.
 */
data class DeathResolutionResult(
    val context: DeathContext,
    val victim: Player,
    val killer: Player?,
    val itemRisk: DeathItemRiskResult,
)

/**
 * Computes a [DeathResolutionResult] for a player's death without mutating
 * any game state. Calculation is intentionally kept separate from execution
 * (see `DeathExecutor`) so it can be reasoned about and tested in isolation,
 * and so a death's full outcome is always known before anything is removed
 * or granted.
 */
object DeathResolver {
    /**
     * Audit X-04: the player a death is credited to - the direct killer from the damage map, else the
     * recent PvP aggressor. A killer that is no longer online is never credited: loot handed to an
     * offline (already saved) player object is silently destroyed.
     *
     * TESTPLAN-3012 (part 96, "killer is uitgelogd"): when the top damager is gone, the online player with the most damage after him
     * gets the kill. It used to go to nobody, so a friend who hit hard and logged out could take the loot away from the real killer.
     */
    fun resolveKiller(victim: Player): Player? {
        fun creditable(player: Player?): Player? = player?.takeIf { it !== victim && it.isOnline }
        val direct = victim.attr[KILLER_ATTR]?.get()
        if (direct is Player) {
            creditable(direct)?.let { return it }
            val next = victim.damageMap.getMostDamageWhere(PlayerDeathAction.KILL_CREDIT_WINDOW_CYCLES) { it is Player && creditable(it) != null }
            (next as? Player)?.let { return it }
        }
        return if (victim.timers.has(PVP_AGGRESSOR_WINDOW_TIMER)) creditable(victim.attr[PVP_AGGRESSOR_ATTR]?.get()) else null
    }

    /**
     * The aggressor window alone decides: only a player's attack starts it (`PvpSkull.markAggression`), and the aggressor behind it is a
     * weak reference that is gone once he has logged out. Asking for the player as well turned such a death into a monster death:
     * the victim kept 3 items and the rest went to his gravestone.
     */
    fun resolveContext(victim: Player, killer: Player? = null): DeathContext =
        if (killer != null || victim.timers.has(PVP_AGGRESSOR_WINDOW_TIMER)) DeathContext.WILDERNESS_PVP else DeathContext.PVM_SAFE

    /**
     * @param skulled whether the victim is PK-skulled ([gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled]): N503 D2, an
     *   unskulled monster death keeps 3 items, a skulled one none ([DeathRules.keepCount]). Protect Item no longer counts (D1).
     * @param valueProvider the keep ranking value - production callers pass [DeathRules.rankValue].
     */
    fun resolve(
        victim: Player,
        killer: Player?,
        skulled: Boolean = gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled(victim),
        valueProvider: ItemRiskValueProvider,
        alwaysProtected: (itemId: Int) -> Boolean = { false },
        contextOverride: DeathContext? = null,
        // DOOD-HOUDEN-WENS/16: the real death un-attunes the carried sigils before it resolves, so it passes the Guardian Angel's
        // extra keep it read beforehand; previews (null) read it from the attuned list.
        guardianKeep: Int? = null,
    ): DeathResolutionResult {
        val context = contextOverride ?: resolveContext(victim, killer)
        // Snapshot the container backing arrays before any mutation happens.
        // ItemContainer.rawItems is a live alias to the same array the
        // container mutates in place, not a defensive copy, so calculation
        // must copy it explicitly to stay fully decoupled from execution.
        val itemRisk =
            DeathItemRiskCalculator.calculate(
                inventory = victim.inventory.items.copyOf(),
                equipment = victim.equipment.items.copyOf(),
                keepCount = DeathRules.keepCount(context, skulled) + (guardianKeep ?: DeathRules.guardianAngelKeep(victim, context)),
                valueProvider = valueProvider,
                // N593 owner 2026-11-05: only actually locked (l) states are extra keeps on PvM death.
                alwaysProtected = {
                    // DOOD-HOUDEN-WENS/07+08: pets, trinkets, ornament kits and the Deadman's skull stay on every death (replaces
                    // "attuned sigils are always kept": /12 every carried sigil is lost, DeathRules.alwaysLost).
                    DeathRules.alwaysKept(it) ||
                        alwaysProtected(it) ||
                        // The existing PvP-specific exceptions remain separate from N593's locked-only extra PvM keeps.
                        (if (context == DeathContext.PVM_SAFE) gg.rsmod.plugins.content.mechanics.trouver.TrouverRegistry.isLockedAnyState(it)
                        else it in UntradeableDeathProtection.ALWAYS_KEPT_PVP)
                },
                // Loot keys, Deadman emblems and carried sigils are never kept (RCV-012 3b, owner 2026-09-25/26, DOOD-HOUDEN-WENS/12).
                alwaysLost = { DeathRules.alwaysLost(it) || DeathRules.destroyInWilderness(victim, it) },
            )
        return DeathResolutionResult(context, victim, killer, itemRisk)
    }
}
