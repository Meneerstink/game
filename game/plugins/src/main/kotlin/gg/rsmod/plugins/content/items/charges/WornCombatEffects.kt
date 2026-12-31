package gg.rsmod.plugins.content.items.charges

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula

/**
 * Three worn items whose passive effect was missing (OSRS Wiki "Passive effect", 31-12-2026).
 *
 * Black mask (1)-(10): a monster within 10 tiles that attacks the wearer has a 1/10 chance to be cursed; the wearer's magic accuracy decides
 * whether it takes. Defence goes down by 2 + 7%, one charge is used. Broodoo shield (1)-(10), all three colours: 10% when the wearer
 * takes damage from a monster, at any distance: Attack (blue), Strength (orange) or Defence (green) down by 1 + 5%, one charge. Both only while the
 * monster has half its Hitpoints or more and that stat has not been lowered yet. There is no way to recharge them.
 *
 * Blackjack in a fight ("Combat mechanics", Mod Ash 28 April and 3 June 2020): a random number from 0 to the damage against one from 0 to
 * the target's current Hitpoints; the first one higher delays the target's next attack by 1 (oak), 2 (willow) or 3 (maple) ticks, and stuns stack.
 */
object WornCombatEffects {
    const val MASK_DISTANCE = 10

    private class Shield(val full: Int, val empty: Int, val skill: Int)

    private val SHIELDS =
        listOf(
            Shield(Items.BROODOO_SHIELD_10, Items.BROODOO_SHIELD, NpcSkills.DEFENCE), // green, "Broodoo shield (poison)"
            Shield(Items.BROODOO_SHIELD_10_6237, Items.BROODOO_SHIELD_6257, NpcSkills.STRENGTH), // orange, "(disease)"
            Shield(Items.BROODOO_SHIELD_10_6259, Items.BROODOO_SHIELD_6279, NpcSkills.ATTACK), // blue, "(combat)"
        )

    private val BLACKJACK_TICKS =
        mapOf(
            Items.OAKBLACKJACK to 1, Items.OAK_BLACKJACK_O to 1, Items.OAK_BLACKJACK_D to 1,
            Items.WILLOWBLACKJACK to 2, Items.WILLOW_BLACKJACK_O to 2, Items.WILLOW_BLACKJACK_D to 2,
            Items.MAPLE_BLACKJACK to 3, Items.MAPLE_BLACKJACK_O to 3, Items.MAPLE_BLACKJACK_D to 3,
        )

    /** The item with one charge less (these items keep their charges in the id: each step is 2 further, the noted form in between), null when it holds none. */
    fun oneLess(item: Int): Int? =
        if (item in Items.BLACK_MASK_10 until Items.BLACK_MASK && (item - Items.BLACK_MASK_10) % 2 == 0) item + 2 else shieldOf(item)?.let { item + 2 }

    private fun shieldOf(item: Int): Shield? = SHIELDS.firstOrNull { item in it.full until it.empty && (item - it.full) % 2 == 0 }

    /** The stat a charged broodoo shield lowers, null for anything else. */
    fun shieldSkill(item: Int): Int? = shieldOf(item)?.skill

    fun maskDrain(level: Int): Int = 2 + level * 7 / 100

    fun shieldDrain(level: Int): Int = 1 + level * 5 / 100

    fun blackjackTicks(item: Int): Int = BLACKJACK_TICKS[item] ?: 0

    /** An attack of [npc] on [player] arrives; [damage] 0 is a miss or a block. */
    fun onAttacked(
        npc: Npc,
        player: Player,
        damage: Int,
    ) {
        if (npc.isDead() || player.isDead()) return
        val mask = player.getEquipment(EquipmentType.HEAD)?.id
        if (mask != null && mask in Items.BLACK_MASK_10 until Items.BLACK_MASK) curse(npc, player, mask)
        val shield = player.getEquipment(EquipmentType.SHIELD)?.id ?: return
        val skill = shieldSkill(shield) ?: return
        if (damage > 0 && mayDrain(npc, skill) && player.world.random(9) == 0) {
            drain(npc, skill, shieldDrain(npc.stats.getCurrentLevel(skill)))
            player.equipment[EquipmentType.SHIELD.id] = Item(oneLess(shield)!!)
        }
    }

    private fun curse(
        npc: Npc,
        player: Player,
        mask: Int,
    ) {
        val next = oneLess(mask) ?: return
        if (!mayDrain(npc, NpcSkills.DEFENCE) || !npc.tile.isWithinRadius(player.tile, MASK_DISTANCE)) return
        if (player.world.random(9) != 0) return
        if (MagicCombatFormula.getUnprotectedAccuracy(player, npc) < player.world.randomDouble()) return
        drain(npc, NpcSkills.DEFENCE, maskDrain(npc.stats.getCurrentLevel(NpcSkills.DEFENCE)))
        player.equipment[EquipmentType.HEAD.id] = Item(next)
    }

    internal fun mayDrain(
        npc: Npc,
        skill: Int,
    ): Boolean = npc.getCurrentLifepoints() * 2 >= npc.getMaximumLifepoints() && npc.stats.getCurrentLevel(skill) >= npc.stats.getMaxLevel(skill)

    private fun drain(
        npc: Npc,
        skill: Int,
        amount: Int,
    ) = npc.stats.setCurrentLevel(skill, (npc.stats.getCurrentLevel(skill) - amount).coerceAtLeast(0))

    /** A melee hit of [player] lands on [target]. */
    fun onMeleeHit(
        player: Player,
        target: Pawn,
        damage: Int,
        hitType: HitType,
    ) {
        if (damage <= 0 || hitType != HitType.MELEE && hitType != HitType.CRIT_MELEE || target.isDead()) return
        val ticks = blackjackTicks(player.getEquipment(EquipmentType.WEAPON)?.id ?: return)
        if (ticks == 0) return
        if (player.world.random(damage) <= player.world.random(target.getCurrentLifepoints())) return
        target.timers[ATTACK_DELAY] = (if (target.timers.has(ATTACK_DELAY)) target.timers[ATTACK_DELAY] else 0) + ticks
    }
}
