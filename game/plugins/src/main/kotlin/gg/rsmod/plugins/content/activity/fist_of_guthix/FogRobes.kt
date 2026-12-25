package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.StaffOfTheDead
import gg.rsmod.plugins.content.magic.RunePouch

/**
 * The three robe sets, each only while hood, top and bottom are all worn and charged. RuneScape Wiki: battle robes 20% chance that the
 * mind, chaos, death or blood runes of a combat spell are supplied (50% chance of no runes at all together with a staff of light),
 * combat robes 5% chance for any catalytic rune, druidic mage robes 4.5% more hit chance for Bind, Snare and Entangle.
 */
object FogRobes {
    enum class RobeSet(val hood: FogReward, val top: FogReward, val bottom: FogReward) {
        BATTLE(FogReward.BATTLE_HOOD, FogReward.BATTLE_TOP, FogReward.BATTLE_BOTTOM),
        COMBAT(FogReward.COMBAT_HOOD, FogReward.COMBAT_TOP, FogReward.COMBAT_BOTTOM),
        DRUIDIC(FogReward.DRUIDIC_HOOD, FogReward.DRUIDIC_TOP, FogReward.DRUIDIC_BOTTOM),
        ;

        fun isWorn(head: Int?, chest: Int?, legs: Int?): Boolean = head in hood.stages && chest in top.stages && legs in bottom.stages
    }

    private const val BIND_BONUS = 0.045
    private const val SUPPLIED = "Your spell draws some of its destructive power from your robes."
    private val BATTLE_RUNES = setOf(Items.MIND_RUNE, Items.CHAOS_RUNE, Items.DEATH_RUNE, Items.BLOOD_RUNE)
    private val ELEMENTS = setOf(Items.AIR_RUNE, Items.WATER_RUNE, Items.EARTH_RUNE, Items.FIRE_RUNE)
    private val COMBINATIONS = setOf(Items.MIST_RUNE, Items.DUST_RUNE, Items.MUD_RUNE, Items.SMOKE_RUNE, Items.STEAM_RUNE, Items.LAVA_RUNE)
    private val CATALYTIC_RUNES = RunePouch.RUNES.filter { it !in ELEMENTS && it !in COMBINATIONS }.toSet() + FistOfGuthix.CATALYTIC_RUNE
    private val BINDS = setOf(CombatSpell.BIND, CombatSpell.SNARE, CombatSpell.ENTANGLE)

    fun wears(player: Player, set: RobeSet): Boolean =
        set.isWorn(player.equipment[EquipmentType.HEAD.id]?.id, player.equipment[EquipmentType.CHEST.id]?.id, player.equipment[EquipmentType.LEGS.id]?.id)

    /** The runes this cast of a combat spell does not cost [player]; rolled per cast. */
    fun suppliedRunes(player: Player): Set<Int> {
        val supplied =
            when {
                wears(player, RobeSet.BATTLE) ->
                    if (player.equipment[EquipmentType.WEAPON.id]?.id in StaffOfTheDead.STAFFS_OF_LIGHT && player.world.random(1) == 0) {
                        RunePouch.RUNES + FistOfGuthix.CATALYTIC_RUNE + FistOfGuthix.ELEMENTAL_RUNE
                    } else if (player.world.random(4) == 0) {
                        BATTLE_RUNES + FistOfGuthix.CATALYTIC_RUNE
                    } else {
                        emptySet()
                    }
                wears(player, RobeSet.COMBAT) && player.world.random(19) == 0 -> CATALYTIC_RUNES
                else -> emptySet()
            }
        if (supplied.isNotEmpty()) player.filterableMessage(SUPPLIED)
        return supplied
    }

    /** Extra hit chance (0..1) of the binding spell [pawn] is casting. */
    fun bindBonus(pawn: Pawn): Double = if (pawn is Player && pawn.attr[Combat.CASTING_SPELL] in BINDS && wears(pawn, RobeSet.DRUIDIC)) BIND_BONUS else 0.0
}
