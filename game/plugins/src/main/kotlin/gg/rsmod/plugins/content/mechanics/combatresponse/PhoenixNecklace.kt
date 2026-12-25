package gg.rsmod.plugins.content.mechanics.combatresponse

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.activity.toa.ToaConsumables
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction

/**
 * Phoenix necklace (audit 25-12: it could be enchanted and worn, but did nothing). OSRS Wiki "Phoenix necklace": "automatically
 * restore the wearer's Hitpoints by 30% of maximum if they drop to 20% of the maximum or below. They only have one use, after which
 * they are destroyed"; it "also clears out any pending attacks on the player from the attack buffer". The heal is
 * floor(Hitpoints level x 3 / 10). It counts as food: no effect where eating is forbidden (a duel without food, the "On a Diet"
 * invocation). It goes before Redemption, because this is the first action of every hit (Pawn.hit); any damage sets it off, also
 * poison and recoil. Message: Zenyte-NR Player.java removeHitpoints, Void crafting.items.toml [phoenix_necklace].
 */
object PhoenixNecklace {
    const val MESSAGE = "Your phoenix necklace heals you, but is destroyed in the process."

    fun belowThreshold(current: Int, max: Int): Boolean = current * 5 <= max

    fun healAmount(level: Int): Int = level * 3 / 10

    fun onHitTaken(player: Player) {
        val current = player.getCurrentLifepoints()
        if (current <= 0 || !belowThreshold(current, player.getMaximumLifepoints())) return
        if (!player.hasEquipped(EquipmentType.AMULET, Items.PHOENIX_NECKLACE)) return
        if (ActivityRestrictions.refusal(player, RestrictedAction.EAT) != null || ToaConsumables.onADiet(player)) return
        if (!player.equipment.remove(Items.PHOENIX_NECKLACE).hasSucceeded()) return
        player.heal(healAmount(player.skills.getMaxLevel(Skills.CONSTITUTION)))
        player.clearHits()
        player.message(MESSAGE)
    }
}
