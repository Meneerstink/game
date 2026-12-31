package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import kotlin.math.floor

/**
 * Audit I-08: the OSRS passives of Zuriel's staff (normal and degraded item ids) on Ancient Magicks:
 * blood spells heal 50 % more, ice spells get +10 % accuracy, the poison of smoke spells and the Attack drain of shadow spells are doubled
 * (OSRS Wiki "Zuriel's staff (Deadman Mode)", 31-12-2026). A longer freeze is not on that list; it was a guess of the audit and is gone.
 *
 * Not implemented: the audit's "Ancient Magicks cast speed 4" - that value could not be confirmed, so the 5-tick spell speed stays.
 */
object ZurielsStaff {
    val STAVES: Set<Int> =
        setOf(Items.ZURIELS_STAFF, Items.ZURIELS_STAFF_DEG)

    /** Blood spells heal 50 % more (OSRS Wiki "Zuriel's staff"). */
    const val BLOOD_HEAL_MULTIPLIER = 1.5

    /** Ice spells +10 % accuracy (OSRS Wiki "Zuriel's staff"). */
    const val ICE_ACCURACY_MULTIPLIER = 1.1

    /** Smoke spells: poison damage + 100 %; shadow spells: Attack drain + 100 % (OSRS Wiki). */
    const val SMOKE_AND_SHADOW_MULTIPLIER = 2

    fun wielding(pawn: Pawn): Boolean {
        val weapon = (pawn as? Player)?.getEquipment(EquipmentType.WEAPON)?.id ?: return false
        return weapon in STAVES
    }

    fun bloodHeal(
        pawn: Pawn,
        heal: Int,
    ): Int = if (wielding(pawn)) floor(heal * BLOOD_HEAL_MULTIPLIER).toInt() else heal

    fun iceAccuracyMultiplier(
        pawn: Pawn,
        spell: CombatSpell?,
    ): Double = if (spell != null && spell in AncientSceptres.ICE_SPELLS && wielding(pawn)) ICE_ACCURACY_MULTIPLIER else 1.0

    /** The start of a smoke spell's poison. */
    fun smokeSeverity(
        pawn: Pawn,
        severity: Int,
    ): Int = if (wielding(pawn)) severity * SMOKE_AND_SHADOW_MULTIPLIER else severity

    /** The percentage of Attack a shadow spell takes. */
    fun shadowDrainPercent(
        pawn: Pawn,
        percent: Int,
    ): Int = if (wielding(pawn)) percent * SMOKE_AND_SHADOW_MULTIPLIER else percent
}
