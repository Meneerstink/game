package gg.rsmod.plugins.content.inter.attack

import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.hasStorageBit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.api.ext.toggleVarp

/**
 * @author Tom <rspsmods@gmail.com>
 */
object AttackTab {
    const val ATTACK_STYLE_VARP = 43
    const val DISABLE_AUTO_RETALIATE_VARP = 172

    private const val SPECIAL_ATTACK_ENERGY_VARP = 300
    const val SPECIAL_ATTACK_VARP = 301

    fun setEnergy(
        p: Player,
        amount: Int,
    ) {
        check(amount in 0..100)
        p.setVarp(SPECIAL_ATTACK_ENERGY_VARP, if (endless(p)) 1000 else amount * 10)
    }

    /** `::infspec`, the Item Tool's "Endless special" (owner 1-1-2027): a special costs nothing and the bar stays full. */
    fun endless(p: Player): Boolean = p.hasStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.SPEC)

    fun getEnergy(p: Player): Int = p.getVarp(SPECIAL_ATTACK_ENERGY_VARP) / 10

    /**
     * A special attack's cost in the varp's own tenths. N462 ToA Liquid adrenaline (OSRS Wiki Liquid adrenaline?oldid=15355208:
     * "special attack costs are halved", 25% -> 12.5%, 75% -> 37.5%): half while [gg.rsmod.plugins.content.activity.toa.ToaConsumables.ADRENALINE_TIMER] runs.
     */
    fun specialCostTenths(p: Player, percent: Int): Int =
        if (p.timers.has(gg.rsmod.plugins.content.activity.toa.ToaConsumables.ADRENALINE_TIMER)) percent * 5 else percent * 10

    fun canAffordSpecial(p: Player, percent: Int): Boolean = p.getVarp(SPECIAL_ATTACK_ENERGY_VARP) >= specialCostTenths(p, percent)

    fun spendSpecial(p: Player, percent: Int) {
        gg.rsmod.plugins.content.activity.toa.ToaRaidStats.of(p)?.specialAttack(p, percent) // N462 Raid Summary title The Specialist
        if (endless(p)) {
            p.setVarp(SPECIAL_ATTACK_ENERGY_VARP, 1000)
            return
        }
        p.setVarp(SPECIAL_ATTACK_ENERGY_VARP, (p.getVarp(SPECIAL_ATTACK_ENERGY_VARP) - specialCostTenths(p, percent)).coerceAtLeast(0))
    }

    fun refundSpecial(p: Player, percent: Int) {
        p.setVarp(SPECIAL_ATTACK_ENERGY_VARP, minOf(1000, p.getVarp(SPECIAL_ATTACK_ENERGY_VARP) + specialCostTenths(p, percent)))
    }

    /**
     * A click on the special attack bar (interface 884 component 4) - and on the OSRS special attack orb (RUNELITE-PLUGINS-12/33,
     * client 'hud spec'): Granite maul bar logic, an instant special, else spec on/off. The orb does nothing without a special
     * weapon (the bar is hidden then).
     */
    fun clickSpecialBar(p: Player, fromOrb: Boolean = false) {
        if (fromOrb) {
            val weapon = p.equipment[gg.rsmod.plugins.api.EquipmentType.WEAPON.id]?.id ?: return
            if (!gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks.hasSpecialAttack(weapon)) return
        }
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                p, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.SPECIAL_ATTACK,
            )
        ) {
            return
        }
        // Granite maul: bar clicks drive Quick Smash homing and the deselect window (GraniteMaul).
        if (gg.rsmod.plugins.content.items.osrs.GraniteMaul.isWielding(p)) {
            gg.rsmod.plugins.content.items.osrs.GraniteMaul.onBarClick(p)
            return
        }
        if (gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks.executeInstant(p)) {
            return
        }
        p.toggleVarp(SPECIAL_ATTACK_VARP)
    }

    fun disableSpecial(p: Player) {
        p.setVarp(SPECIAL_ATTACK_VARP, 0)
    }

    fun isSpecialEnabled(p: Player): Boolean = p.getVarp(SPECIAL_ATTACK_VARP) == 1
}
