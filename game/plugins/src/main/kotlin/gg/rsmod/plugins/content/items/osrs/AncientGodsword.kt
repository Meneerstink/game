package gg.rsmod.plugins.content.items.osrs

import kotlin.math.floor

/**
 * OSRS-IMPORT Ancient godsword - Blood Sacrifice (OSRS Wiki "Ancient godsword" raw wikitext, 2026-09-14):
 * "In addition to doubled accuracy, it inflicts damage with a 10% higher maximum hit than a normal attack, consuming 50%
 * of the player's special attack energy." "Upon a successful hit, the target will be marked for sacrifice and will have
 * eight ticks (4.8 seconds) to move at least five tiles away from the attacker." "If the target fails to do so, they will
 * take 25 typeless magic damage, and the attacker will be healed for 15% of the target's max Hitpoints level, up to a cap
 * of 25 against NPCs and 15 against players." "The sacrifice must deal the full 25 damage in order to receive the full
 * healing effect, otherwise the attacker will only be healed for the damage done by the sacrifice up to the max of 15%."
 * Changelog 29 May 2024: "reduced from 25 to 15% of the target's base hitpoints, up to a cap of 25 against NPCs and 14
 * against players" (players: floor(15 % of 99) = 14). OWNER DECISION 2026-09-14 "net als OSRS": this sourced sentence
 * replaces the earlier provisional rule; the heal is min(damage dealt, floor(15 % max hitpoints), cap).
 */
object AncientGodsword {
    const val SPECIAL_ENERGY = 50
    const val SPECIAL_ACCURACY = 2.0
    const val MARK_TICKS = 8

    /**
     * GEAR-ANCIENT-SACRIFICE-TICKS/01: the world-queue wait that puts the sacrifice [MARK_TICKS] ticks after the special.
     * Donor Zenyte SpecialAttack.java:1137-1164 (BLOOD_SACRIFICE) schedules the sacrifice 8 ticks after the hit. Our
     * world.queue from a player's special is invoked and counted on the same world cycle as the special
     * (WorldQueueTaskSet.cycle: resume + task.cycle in one pass, WaitCondition decrements at once), so wait(8) resolved
     * 7 ticks later (conformance systems-20261216-185158: mark/outcome ticks 6/13, 19/26, 32/39). One extra cycle = 8.
     */
    const val SACRIFICE_QUEUE_WAIT = MARK_TICKS + 1
    const val ESCAPE_DISTANCE = 5

    /** Whether [victim] got away from the mark: [ESCAPE_DISTANCE] tiles from his body (a large monster's corner lies that far off by itself). */
    fun escaped(attacker: gg.rsmod.game.model.entity.Pawn, victim: gg.rsmod.game.model.entity.Pawn): Boolean {
        val body = victim.getSize().coerceAtLeast(1) - 1
        val nearest = gg.rsmod.game.model.Tile(
            attacker.tile.x.coerceIn(victim.tile.x, victim.tile.x + body),
            attacker.tile.z.coerceIn(victim.tile.z, victim.tile.z + body),
            victim.tile.height,
        )
        return victim.tile.height != attacker.tile.height || nearest.getDistance(attacker.tile) >= ESCAPE_DISTANCE
    }
    const val SACRIFICE_DAMAGE = 25
    const val HEAL_CAP_NPC = 25
    const val HEAL_CAP_PLAYER = 15

    /**
     * DONATOR-WAPENS-CHECK/13: while marked the target glows red (OSRS video Echo slash). Hue/saturation/lightness/amount =
     * the values in Zenyte's Blood Sacrifice (logic read only, no code taken); ONZEKER until compared with an OSRS video frame.
     */
    const val MARK_TINT_HUE = 0
    const val MARK_TINT_SATURATION = 6
    const val MARK_TINT_LIGHTNESS = 28
    const val MARK_TINT_AMOUNT = 112

    /** 30 client cycles per game tick: the tint lasts exactly the [MARK_TICKS] of the mark. */
    const val MARK_TINT_CYCLES = MARK_TICKS * 30

    /** The red glow of the Ancient mark on [victim] (Ancient godsword and dogsword Blood Sacrifice). */
    fun markTint(victim: gg.rsmod.game.model.entity.Pawn) =
        victim.recolour(MARK_TINT_HUE, MARK_TINT_SATURATION, MARK_TINT_LIGHTNESS, MARK_TINT_AMOUNT, 0, MARK_TINT_CYCLES)

    /** Heal for a sacrifice that dealt [dealt] damage to a target with [targetMaxHitpoints]. */
    fun heal(
        targetMaxHitpoints: Int,
        targetIsPlayer: Boolean,
        dealt: Int,
    ): Int {
        val cap = if (targetIsPlayer) HEAL_CAP_PLAYER else HEAL_CAP_NPC
        val full = minOf(cap, floor(targetMaxHitpoints * 0.15).toInt())
        return minOf(full, dealt).coerceAtLeast(0)
    }
}
