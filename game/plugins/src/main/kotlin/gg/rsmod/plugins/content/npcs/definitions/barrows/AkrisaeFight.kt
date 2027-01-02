package gg.rsmod.plugins.content.npcs.definitions.barrows

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.plugins.api.cfg.Npcs

/**
 * Akrisae the Doomed's prayers. Fandom wiki, revision 2012-02-12: "Unlike the other Barrows brothers, he uses protection prayers. He switches
 * prayer according to the player's attack style, for every 150 damage received, similar to Tormented demons. When doing so, he skips an
 * attack. If you attack Akrisae for long enough he will eventually run out of prayer like a normal player would." Hagalaz (rev 742)
 * AkrisaeTheDoomed counts the 150 per style and has his line "Ahh, more prayers.". 150 life points = 15 hitpoints here.
 */
object AkrisaeFight {
    /** 14297 has no head icon; the 667 cache shows protect from melee / missiles / magic on 14298 / 14299 / 14300 (head icons 0 / 1 / 2). */
    const val NPC = Npcs.AKRISAE_THE_DOOMED_14297
    val PRAYING: Map<CombatClass, Int> =
        mapOf(
            CombatClass.MELEE to Npcs.AKRISAE_THE_DOOMED_14298,
            CombatClass.RANGED to Npcs.AKRISAE_THE_DOOMED_14299,
            CombatClass.MAGIC to Npcs.AKRISAE_THE_DOOMED_14300,
        )
    const val SWITCH_DAMAGE = 15

    /** "Like a normal player": level 70 (the level his robes ask) and the protection prayers' drain with the +24 prayer bonus of his set. */
    const val PRAYER_POINTS = 70
    const val TICKS_PER_POINT = 9

    private val PRAYED = AttributeKey<CombatClass>()
    private val POINTS = AttributeKey<Int>()
    private val DRAINED_AT = AttributeKey<Int>()
    private val TAKEN = AttributeKey<HashMap<CombatClass, Int>>()

    fun prayed(npc: Npc): CombatClass? = npc.attr[PRAYED]

    fun points(npc: Npc): Int = npc.attr[POINTS] ?: PRAYER_POINTS

    /** What [damage] of [style] does to him; a blocked style does nothing, as with a Tormented demon. */
    fun damageTaken(
        npc: Npc,
        style: CombatClass,
        damage: Int,
    ): Int {
        drain(npc)
        if (prayed(npc) == style) return 0
        if (damage <= 0 || points(npc) <= 0) return damage
        val taken = npc.attr[TAKEN] ?: HashMap<CombatClass, Int>().also { npc.attr[TAKEN] = it }
        val total = (taken[style] ?: 0) + damage
        taken[style] = total
        if (total >= SWITCH_DAMAGE) {
            taken.clear()
            npc.attr[PRAYED] = style
            npc.attr[DRAINED_AT] = npc.world.currentCycle
            npc.setTransmogId(PRAYING.getValue(style))
            // "When doing so, he skips an attack."
            npc.timers[ATTACK_DELAY] = (if (npc.timers.has(ATTACK_DELAY)) npc.timers[ATTACK_DELAY] else 0) + npc.combatDef.attackSpeed
        }
        return damage
    }

    /** The prayer points his prayer has cost since the last look; at 0 the prayer stops. */
    private fun drain(npc: Npc) {
        if (prayed(npc) == null) return
        val now = npc.world.currentCycle
        val used = (now - (npc.attr[DRAINED_AT] ?: now)) / TICKS_PER_POINT
        if (used <= 0) return
        npc.attr[DRAINED_AT] = (npc.attr[DRAINED_AT] ?: now) + used * TICKS_PER_POINT
        val left = (points(npc) - used).coerceAtLeast(0)
        npc.attr[POINTS] = left
        if (left == 0) {
            npc.attr.remove(PRAYED)
            npc.setTransmogId(-1)
        }
    }

    /** His own set effect: a part of the damage as prayer points from [target] to him. */
    fun doom(
        npc: Npc,
        target: Player,
        damage: Int,
    ) {
        drain(npc)
        target.decreasePrayerPoints(BarrowsSetEffects.doomDrain(damage))
        npc.attr[POINTS] = (points(npc) + BarrowsSetEffects.doomRestore(damage)).coerceAtMost(PRAYER_POINTS)
        npc.forceChat("Ahh, more prayers.")
    }
}
