package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.magic.MagicSpells

/**
 * PROJECT48 DMM-ITEMS C2 Twinflame staff (OSRS Wiki "Twinflame staff", fetched 2026-11-21): a one-handed staff (60 Magic) that
 * "acts as an infinite source of fire and water runes", gives "a 10% increase in accuracy and damage when casting spells from the
 * standard spellbook" and, "when casting elemental spells (excluding Strike and Surge spells), fires off two spells at once; the
 * second hit will land one tick after the first, dealing 40% of the damage dealt by the first, rounded down" (no extra experience,
 * runes or tome charges).
 * It "will automatically cast the appropriate elemental spell for an NPC with a different elemental weakness than what the player is
 * autocasting, provided that the player has the required runes and Magic level for the selected spell" ([autocastSpell]); its attack and
 * cast speed is 6 (AutocastWeapons.SPELL_SPEED_EXCEPTIONS). Not built: the Royal Titans wall rule - that fight does not exist here.
 */
object TwinflameStaff {
    const val ID = 25494

    val DOUBLE_HIT_SPELLS =
        setOf(
            CombatSpell.WIND_BOLT, CombatSpell.WIND_BLAST, CombatSpell.WIND_WAVE,
            CombatSpell.WATER_BOLT, CombatSpell.WATER_BLAST, CombatSpell.WATER_WAVE,
            CombatSpell.EARTH_BOLT, CombatSpell.EARTH_BLAST, CombatSpell.EARTH_WAVE,
            CombatSpell.FIRE_BOLT, CombatSpell.FIRE_BLAST, CombatSpell.FIRE_WAVE,
        )

    fun worn(player: Player): Boolean = player.getEquipment(EquipmentType.WEAPON)?.id == ID

    /** Accuracy and damage factor: +10 % for every damaging spell of the standard spellbook (interface 192). */
    fun boost(
        player: Player,
        spell: CombatSpell?,
    ): Double = if (spell != null && worn(player) && spell.damaging && spell.interfaceId == 192) 1.1 else 1.0

    fun suppliesRune(
        player: Player,
        rune: Int,
    ): Boolean = (rune == Items.FIRE_RUNE || rune == Items.WATER_RUNE) && worn(player)

    fun doubleHit(
        player: Player,
        spell: CombatSpell,
    ): Boolean = spell in DOUBLE_HIT_SPELLS && worn(player)

    /** The spell of the same tier (strike, bolt, blast, wave, surge) as [spell] for [element]; null when [spell] is no elemental spell. */
    fun sameTier(
        spell: CombatSpell,
        element: ElementalWeakness.Element,
    ): CombatSpell? =
        CombatSpell.ELEMENTAL_TIERS.firstOrNull { row -> row.any { it.first == spell } }
            ?.firstOrNull { ElementalWeakness.elementOf(it.first) == element }?.first

    /** What the staff autocasts at [target] instead of [spell]: the same tier in the element an npc is weak to, when the player can cast it. */
    fun autocastSpell(
        player: Player,
        target: Pawn,
        spell: CombatSpell,
    ): CombatSpell {
        if (!worn(player)) return spell
        val weakness = ElementalWeakness.weaknessOf(target) ?: return spell
        val other = sameTier(spell, weakness.element)?.takeIf { it != spell } ?: return spell
        val needs = MagicSpells.getMetadata(other.uniqueId) ?: return spell
        return if (MagicSpells.castProblem(player, needs.lvl, needs.runes, spellId = other.uniqueId) == null) other else spell
    }

    /**
     * The second spell's damage: 40 % of the first, rounded down. Hit damage is 1:1 with the shown hitsplat and the lifepoints
     * (Pawn.processHits subtracts hitmark.damage from lifepoints; Player.getMaximumLifepoints = the Hitpoints level), so no x10 here.
     */
    fun secondDamage(first: Int): Int = first * 4 / 10
}
