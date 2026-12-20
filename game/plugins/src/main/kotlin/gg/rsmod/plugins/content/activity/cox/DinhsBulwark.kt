package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.CombatConfigs
import java.util.concurrent.ConcurrentHashMap

/**
 * Dinh's bulwark styles (OSRS Wiki Dinh's_bulwark, raw work/claude-logs/cox/wiki/dinhs.wiki, 16-11): 'Block' = the player cannot attack,
 * incoming damage -20% (not in PvP), only 8 ticks after switching to the bulwark; Block -> Pummel = 8 ticks without attacking, even when
 * switching to another weapon; no combat spells: 'Your bulwark gets in the way'.
 * Style set 29 'Bulwark' (WeaponType.BULWARK, clientscript 1142 case by BulwarkStyleSetTool, HERCONTROLE-COX/11): box 1 = Pummel,
 * box 2 = Block (the defensive style). Pummel strength passive: [pummelBonus] (MeleeCombatFormula).
 */
object DinhsBulwark {
    const val OSRS = 21015
    const val SWITCH_TICKS = 8
    private val since = ConcurrentHashMap<String, Int>()

    fun wields(p: Player): Boolean {
        val id = p.getEquipment(EquipmentType.WEAPON)?.id ?: return false
        // OSRS-ONTBREKEND-2012/04: Dinh's blazing bulwark is the same weapon.
        return id == CoxLootItems.local(OSRS) || id == gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BLAZING_BULWARK
    }

    fun blocking(p: Player): Boolean = wields(p) && runCatching { CombatConfigs.getAttackStyle(p) == WeaponStyle.DEFENSIVE }.getOrDefault(false)

    /** On equipping the bulwark or changing the attack style: the 8 ticks start again; leaving Block locks attacks for 8 ticks. */
    fun changed(p: Player, wasBlocking: Boolean, attackDelay: TimerKey) {
        since[p.username.lowercase()] = p.world.currentCycle
        if (wasBlocking && !blocking(p)) p.timers[attackDelay] = maxOf(SWITCH_TICKS, if (p.timers.has(attackDelay)) p.timers[attackDelay] else 0)
    }

    /** -20% of a hit from an NPC while blocking for at least 8 ticks (Wiki: not in PvP). */
    fun modifyIncoming(p: Player, damage: Int): Int {
        if (damage <= 0 || !blocking(p)) return damage
        val start = since[p.username.lowercase()] ?: return damage
        return blockReduce(damage, p.world.currentCycle - start)
    }

    /** The Block arithmetic: -20% (rounded in the player's favour: 9 -> 8) once the style has been held for [SWITCH_TICKS] ticks. */
    fun blockReduce(damage: Int, ticksInBlock: Int): Int =
        if (damage <= 0 || ticksInBlock < SWITCH_TICKS) damage else damage - damage / 5

    /**
     * Wiki 'Strength buff': in the Pummel style the strength bonus rises by max(0, (stab + slash + crush + ranged defence - 800) / 12 - 38)
     * (no bonus under an average defence of 314). ONZEKER: rounding - floored here (the Wiki writes the plain fraction).
     */
    fun pummelBonus(p: Player): Int {
        if (!wields(p) || blocking(p)) return 0
        val b = p.equipmentBonuses
        val sum = b[gg.rsmod.plugins.api.BonusSlot.DEFENCE_STAB.id] + b[gg.rsmod.plugins.api.BonusSlot.DEFENCE_SLASH.id] +
            b[gg.rsmod.plugins.api.BonusSlot.DEFENCE_CRUSH.id] + b[gg.rsmod.plugins.api.BonusSlot.DEFENCE_RANGED.id]
        return maxOf(0, Math.floorDiv(sum - 800, 12) - 38)
    }

    /** Null = may attack; else the refusal ("" = silently, as the Block style has no attack). */
    fun refusal(p: Player, magic: Boolean): String? = when {
        !wields(p) -> null
        magic -> "Your bulwark gets in the way."
        blocking(p) -> ""
        else -> null
    }
}
