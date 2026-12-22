package gg.rsmod.plugins.content.activity.duel_arena

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item

val DUEL_MATCH_ATTR = AttributeKey<DuelArenaMatch>()

fun Player.getDuelMatch(): DuelArenaMatch? = this.attr[DUEL_MATCH_ATTR]

enum class DuelStage { CONFIGURING, FIGHTING }

/**
 * One challenge/duel, shared by reference between both participants (via [DUEL_MATCH_ATTR] on
 * each [Player]) so a rule/stake change made by either side is immediately visible to both -
 * avoids the two-object-mirroring bookkeeping Novite's own `DuelRules` needs.
 */
class DuelArenaMatch(
    val challenger: Player,
    val opponent: Player,
) {
    val rules =
        mutableSetOf<DuelRule>().apply {
            DuelRule.values().filter { it.defaultActive }.forEach { add(it) }
        }
    val lockedSlots = mutableSetOf<DuelEquipLock>()
    val challengerStake = ItemContainer(challenger.world.definitions, challenger.inventory.capacity, ContainerStackType.NORMAL)
    val opponentStake = ItemContainer(opponent.world.definitions, opponent.inventory.capacity, ContainerStackType.NORMAL)
    var challengerAccepted = false
    var opponentAccepted = false
    var stage = DuelStage.CONFIGURING
    var arenaTile: gg.rsmod.game.model.Tile? = null

    /** RCV-010 C2-a: friendly duels use interfaces 637/639 and carry no stake. */
    var friendly = false

    /** True once both players accepted the rules screen and the confirmation screen (626/639) is shown. */
    var confirming = false

    /**
     * DUEL-GELIJKSPEL (LANCERING soort 11, 28-11): both players died in the same fight. The first death to finish leaves the
     * match FIGHTING with this flag (so the other death is still a safe arena death); the second ends it as a draw - each
     * stake back to its owner (RuneScape Wiki 'Duel Arena': 'A duel ending in an honourable draw').
     */
    var draw = false

    /**
     * DUELARENA-CONTROLE/05: arrows, bolts and thrown weapons that would have landed on the arena floor, per duelist and item id.
     * Near-Reality `Duel.ammunitions` (RangedCombat.java:789) keeps them off the floor and hands them back when the duel ends.
     */
    private val firedAmmo = hashMapOf<Player, LinkedHashMap<Int, Int>>()

    fun keepAmmo(player: Player, item: Int, amount: Int) {
        firedAmmo.getOrPut(player) { linkedMapOf() }.merge(item, amount, Int::plus)
    }

    /** The kept ammunition of [player]; a second call gives nothing. */
    fun takeAmmo(player: Player): List<Item> = firedAmmo.remove(player).orEmpty().map { (id, amount) -> Item(id, amount) }

    fun other(player: Player): Player = if (player == challenger) opponent else challenger

    fun stakeOf(player: Player): ItemContainer = if (player == challenger) challengerStake else opponentStake

    fun setAccepted(player: Player, value: Boolean) {
        if (player == challenger) challengerAccepted = value else opponentAccepted = value
    }

    fun isAccepted(player: Player): Boolean = if (player == challenger) challengerAccepted else opponentAccepted

    fun bothAccepted(): Boolean = challengerAccepted && opponentAccepted

    /** Resets both sides' accept flags - Novite cancels acceptance whenever a rule/stake changes. */
    fun resetAccepted() {
        challengerAccepted = false
        opponentAccepted = false
    }

    fun clear() {
        challenger.attr.remove(DUEL_MATCH_ATTR)
        opponent.attr.remove(DUEL_MATCH_ATTR)
    }
}
