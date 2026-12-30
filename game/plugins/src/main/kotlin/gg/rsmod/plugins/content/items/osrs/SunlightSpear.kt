package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy

/**
 * Sunlight spear (owner bug 2026-12-29: its special bar did nothing). OSRS Wiki "Sunlight spear", 30-12-2026:
 * - "Every time the player attacks using the spear, they will gain a Sunlight Stack, which can be stacked up to 20"; one goes after 50
 *   ticks without an attack and a teleport takes them all.
 * - Sol Slam "consumes 7 Sunlight Stacks (rather than special attack energy)", hits "all targets within three tiles of the player", its
 *   damage goes up "by 3% per prayer bonus", it is typeless and needs no fight: it fires from the special bar itself.
 * Base damage (the player's max hit, always landing), animation, graphics and sound: TSPS pull request 7043 (recorded on OSRS, rsprox 3299).
 * ADAPTED: as every other area attack here it only takes more than one target in multi-way combat; OSRS shows the stacks in the special
 * bar, here a message says when Sol Slam is ready.
 */
object SunlightSpear {
    const val MAX_STACKS = 20
    const val COST = 7
    const val DECAY_TICKS = 50
    const val REACH = 3

    val STACKS = AttributeKey<Int>(resetOnDeath = true)
    val DECAY_TIMER = TimerKey(resetOnDeath = true)

    fun isWielding(player: Player): Boolean = player.getEquipment(EquipmentType.WEAPON)?.id == OsrsMeleeWeapons.SUNLIGHT_SPEAR

    fun stacks(player: Player): Int = player.attr[STACKS] ?: 0

    fun afterSwing(player: Player) {
        if (!isWielding(player)) return
        set(player, minOf(MAX_STACKS, stacks(player) + 1))
        if (stacks(player) == COST) player.message("You have $COST Sunlight Stacks: Sol Slam is ready.")
    }

    fun decay(player: Player) = set(player, stacks(player) - 1)

    fun onTeleport(player: Player) = set(player, 0)

    /** Takes the stacks of one Sol Slam; false (with the message) when there are too few. */
    fun spend(player: Player): Boolean {
        if (stacks(player) < COST) {
            player.message("You need $COST Sunlight Stacks to do that.")
            return false
        }
        set(player, stacks(player) - COST)
        return true
    }

    /** "Increasing by 3% per prayer bonus", in whole numbers: 50 with +38 prayer is 107. */
    fun maxHit(base: Int, prayerBonus: Int): Int = base * (100 + 3 * prayerBonus.coerceAtLeast(0)) / 100

    /** Everyone Sol Slam hits: the one the player fights, and in multi-way combat every other target he may attack within [REACH]. */
    fun targets(player: Player): List<Pawn> {
        val world = player.world
        val fought = player.attr[COMBAT_TARGET_FOCUS_ATTR]?.get()
            ?.takeIf { !it.isDead() && inReach(player, it) && Combat.canAttack(player, it, MeleeCombatStrategy) }
        val others =
            if (!player.tile.isMulti(world)) {
                emptyList()
            } else {
                world.npcs.all { it !== fought && inReach(player, it) && SpecialAttackSupport.canSplash(player, it) } +
                    world.players.all { it !== fought && it !== player && inReach(player, it) && SpecialAttackSupport.canSplash(player, it) }
            }
        return listOfNotNull(fought) + others
    }

    private fun inReach(player: Player, other: Pawn): Boolean {
        val size = other.getSize()
        val dx = maxOf(0, other.tile.x - player.tile.x, player.tile.x - (other.tile.x + size - 1))
        val dz = maxOf(0, other.tile.z - player.tile.z, player.tile.z - (other.tile.z + size - 1))
        return other.tile.height == player.tile.height && maxOf(dx, dz) <= REACH && (other !is Npc || other.isSpawned())
    }

    private fun set(player: Player, stacks: Int) {
        if (stacks <= 0) {
            player.attr.remove(STACKS)
            player.timers.remove(DECAY_TIMER)
        } else {
            player.attr[STACKS] = stacks
            player.timers[DECAY_TIMER] = DECAY_TICKS
        }
    }
}
