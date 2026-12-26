package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.message
import kotlin.math.floor

/**
 * AUDIT-2612: the Soulreaper axe had its stats and a special bar, but no Soul Stacks and no special. OSRS Wiki "Soulreaper axe" (26-12-2026):
 * every attack with it, a miss too, gives a stack (at most 5) after the damage of that attack; a stack raises Strength 6 %, additive with
 * prayers; a stack is lost for every 50 ticks without an attack with the axe; the stacks stay when the weapon is switched. Since the change
 * of 22 July 2026 a stack costs no hitpoints, so losing them heals nothing either. The special, Behead, takes every stack: +12 % accuracy
 * and +6 % minimum and maximum hit each, without special attack energy.
 */
object SoulreaperAxe {
    const val MAX_STACKS = 5
    const val DECAY_TICKS = 50
    const val STRENGTH_PERCENT = 6
    const val BEHEAD_ACCURACY_PERCENT = 12
    const val BEHEAD_DAMAGE_PERCENT = 6

    private val STACKS = AttributeKey<Int>()
    private val LAST_ATTACK = AttributeKey<Int>()

    fun isWielding(player: Player): Boolean = player.hasEquipped(EquipmentType.WEAPON, OsrsMeleeWeapons.SOULREAPER_AXE)

    /** What is left of [stacks] after [idleTicks] without an attack with the axe. */
    fun decayed(stacks: Int, idleTicks: Int): Int = (stacks - idleTicks.coerceAtLeast(0) / DECAY_TICKS).coerceIn(0, MAX_STACKS)

    fun stacks(player: Player): Int {
        val stacks = player.attr[STACKS] ?: return 0
        return decayed(stacks, player.world.currentCycle - (player.attr[LAST_ATTACK] ?: 0))
    }

    /** After a normal attack with the axe. */
    fun afterAttack(player: Player) {
        if (!isWielding(player)) return
        val before = stacks(player)
        val now = minOf(before + 1, MAX_STACKS)
        player.attr[STACKS] = now
        player.attr[LAST_ATTACK] = player.world.currentCycle
        // ADAPTED: OSRS shows the number on the buff bar, which this client has no box for.
        if (now != before) player.message(if (now == MAX_STACKS) "You have $now soul stacks, the most your axe can hold." else "You have $now soul stack${if (now == 1) "" else "s"}.")
    }

    /** Behead: all stacks are used up. */
    fun takeStacks(player: Player): Int = stacks(player).also { player.attr.remove(STACKS) }

    /** The levels the stacks add: a share of the visible Strength [level], next to the prayer bonus and not on top of it. */
    fun strengthBonus(player: Player, level: Int): Double = if (isWielding(player)) floor(level * stacks(player) * STRENGTH_PERCENT / 100.0) else 0.0
}
