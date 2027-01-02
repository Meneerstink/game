package gg.rsmod.plugins.content.mechanics.statdrain

import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsSetEffects

/**
 * Akrisae the Doomed's set effect "Doom". Fandom wiki, revision 2012-02-23: "The effect saps opponents' prayer points, while boosting your own.
 * The effect is seemingly random and drains the prayer of an opponent by 1/3 of the damage hit and boosts your prayer by 1/5."; the later page
 * adds "If the effect activates in combat with an NPC, the player's prayer is restored despite NPCs not having any to drain". The page gives no
 * chance: the 25% of the other brothers' sets. Broken (0%) pieces do nothing, like the other sets.
 */
object AkrisaeDoom {
    fun wearing(player: Player): Boolean =
        player.hasEquipped(
            EquipmentType.HEAD,
            Items.AKRISAES_HOOD, Items.AKRISAES_HOOD_25, Items.AKRISAES_HOOD_50, Items.AKRISAES_HOOD_75, Items.AKRISAES_HOOD_100,
        ) &&
            player.hasEquipped(
                EquipmentType.WEAPON,
                Items.AKRISAES_WAR_MACE, Items.AKRISAES_WAR_MACE_25, Items.AKRISAES_WAR_MACE_50, Items.AKRISAES_WAR_MACE_75, Items.AKRISAES_WAR_MACE_100,
            ) &&
            player.hasEquipped(
                EquipmentType.CHEST,
                Items.AKRISAES_ROBE_TOP, Items.AKRISAES_ROBE_TOP_25, Items.AKRISAES_ROBE_TOP_50, Items.AKRISAES_ROBE_TOP_75, Items.AKRISAES_ROBE_TOP_100,
            ) &&
            player.hasEquipped(
                EquipmentType.LEGS,
                Items.AKRISAES_ROBE_SKIRT, Items.AKRISAES_ROBE_SKIRT_25, Items.AKRISAES_ROBE_SKIRT_50, Items.AKRISAES_ROBE_SKIRT_75, Items.AKRISAES_ROBE_SKIRT_100,
            )

    fun onDamageDealt(
        attacker: Pawn,
        target: Pawn,
        damage: Int,
    ) {
        if (attacker !is Player || damage <= 0 || !wearing(attacker)) return
        if (!attacker.world.chance(BarrowsSetEffects.SET_EFFECT_CHANCE_PERCENT, 100)) return
        val drain = BarrowsSetEffects.doomDrain(damage)
        if (target is Player && drain > 0) target.decreasePrayerPoints(drain)
        attacker.alterPrayerPoints(BarrowsSetEffects.doomRestore(damage))
    }
}
