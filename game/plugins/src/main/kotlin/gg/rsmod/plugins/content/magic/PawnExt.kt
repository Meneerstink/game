package gg.rsmod.plugins.content.magic

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.timer.TELEBLOCK_TIMER
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/**
 * Shared teleport restrictions, the one gate of every teleport route - Home Teleport included since N90 (2026-10-17): the
 * 2011 ten-second combat wait (Novite HomeTeleport.process) and its walking/attacking refusals are gone.
 *
 * Compatibility check for tests and callers that only need a yes/no result. Production routes
 * use the callback overload so delayed teleports complete automatically. Delayed approval is
 * deliberately not cached: a reusable confirmation flag could survive a new hit or Tele Block
 * and become an escape bypass on the next click.
 */
fun Player.canTeleport(type: TeleportType): Boolean {
    return canTeleport(type) {}
}

/**
 * [onConfirmed] runs automatically once a skulled player's 7-second countdown finishes
 * uninterrupted - call sites that pass their whole post-check teleport action here get true
 * automatic completion instead of the legacy "click again" fallback the one-arg overload uses.
 * Returns false (and starts/continues the countdown) for as long as the countdown is running;
 * [onConfirmed] is invoked directly by [SevenSecondAction], not by this function's return value,
 * so a caller must not also run its teleport logic itself when this returns false.
 */
fun Player.canTeleport(
    type: TeleportType,
    onConfirmed: () -> Unit,
): Boolean {
    if (!validateTeleportRestrictions(type)) {
        return false
    }

    // Owner 2026-09-17 ("deadmanmode vervijning", OSRS Deadman wiki wording; DeadmanTimerGate): a PK-skulled
    // player gets the 7-second countdown interface; an unskulled player hit by a player or a non-boss npc in
    // the last 7 seconds is refused with "You must be out of combat for another X seconds to teleport." (no
    // interface); a fight with any boss never delays a teleport. Otherwise the teleport is instant.
    // (N91 / VRAGEN 30 asks the owner whether npc/player combat should give the countdown instead.) The deferred callback revalidates every server-side restriction at completion so a
    // same-tick Tele Block, movement into deeper Wilderness, activity lock, or death cannot race it.
    when (DeadmanTimerGate.teleportDecision(this)) {
        DeadmanTimerGate.Teleport.COUNTDOWN -> {
            if (!SevenSecondAction.isActive(this)) {
                SevenSecondAction.start(this, SevenSecondAction.Kind.TELEPORT) {
                    if (validateTeleportRestrictions(type)) {
                        gg.rsmod.plugins.content.mechanics.pvp.KillGrace.endEarly(this)
                        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilEffects.recordTeleport(this, type)
                        onConfirmed()
                    }
                }
            }
            return false
        }
        DeadmanTimerGate.Teleport.BLOCKED_IN_COMBAT -> {
            message(DeadmanTimerGate.blockedMessage(this))
            return false
        }
        DeadmanTimerGate.Teleport.INSTANT -> {}
    }

    // N511 (D6): a teleport that goes ahead ends the post-kill grace - every route passes this gate.
    gg.rsmod.plugins.content.mechanics.pvp.KillGrace.endEarly(this)
    // PROJECT48 S45 Sigil of Last Recall: every teleport route passes this gate (tablets, home teleport, levers, spells, jewellery),
    // so this is where "the location from which your most recent teleport occurred" is remembered.
    gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilEffects.recordTeleport(this, type)
    onConfirmed()
    return true
}

/** Restrictions that must hold both when a teleport is requested and when a delayed one fires. */
private fun Player.validateTeleportRestrictions(type: TeleportType): Boolean {
    val refusal = teleportRefusal(type) ?: return true
    refusal.forEach { message(it) }
    return false
}

/**
 * The restrictions [canTeleport] enforces, without the Deadman countdown and without telling the player: null when a
 * [type] teleport is allowed right now, otherwise the lines the player would be told (an empty list for a silent
 * refusal - dead, or locked). Shared with routes that move a player without a prompt (a minigame that starts, a duel
 * that begins), so those obey Tele Block, the Wilderness level and activity locks exactly like a teleport does.
 */
fun Player.teleportRefusal(type: TeleportType): List<String>? {
    if (isDead() || !lock.canTeleport()) {
        return emptyList()
    }

    gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refusal(
        this, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.TELEPORT,
    )?.let { return listOf(it) }

    if (timers.has(TELEBLOCK_TIMER)) {
        return listOf("A magical force has stopped you from teleporting.")
    }

    val wildLvlRestriction = type.wildLvlRestriction
    if (tile.getWildernessLevel() > wildLvlRestriction) {
        return listOf("A mysterious force blocks your teleport spell!", "You can't use this teleport after level $wildLvlRestriction wilderness.")
    }

    if (tile.regionId == 12619) {
        return listOf("You can't use this teleport here.")
    }

    // OSRS Wiki Silk Chasm: someone entered this boss lair less than 3 ticks ago - no teleport (the wiki names no message).
    if (gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs.entryTeleportLocked(tile, world.currentCycle, this as? gg.rsmod.game.model.entity.Player)) {
        return emptyList()
    }

    return null
}

fun Pawn.prepareForTeleport() {
    // N511 (owner 2026-11-01 D6, OSRS Deadman): teleporting ends the post-kill grace.
    (this as? Player)?.let { gg.rsmod.plugins.content.mechanics.pvp.KillGrace.endEarly(it) }
    stopMovement()
    resetInteractions()
    clearHits()
}

/**
 * @param startSound false when the caller already played the start sound (a spell's own cast sound).
 * @param exact true when the caller already chose a walkable tile in the area it means (quest travel lands beside the
 *   step's npc, FoundationQuests.landing): no Landing correction, which would move it out of a small room.
 * @param questTrip a trip a quest itself offers: the fragile vials of Biohazard survive it.
 */
fun Pawn.teleport(
    endTile: Tile,
    type: TeleportType,
    startSound: Boolean = true,
    exact: Boolean = false,
    questTrip: Boolean = false,
) {
    lock = LockState.FULL_WITH_DAMAGE_IMMUNITY
    if (!questTrip) (this as? Player)?.let { gg.rsmod.plugins.content.quests.foundation.bracket.Biohazard.onTeleport(it) }

    queue(TaskPriority.STRONG) {
        // PROJECT48 S45 Sigil of Last Recall: remember where this teleport started (routes that teleport without the canTeleport gate).
        (this@teleport as? gg.rsmod.game.model.entity.Player)?.let { gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilEffects.recordTeleport(it, type) }
        prepareForTeleport()

        if (startSound) type.startSound?.let { (this@teleport as? Player)?.playSound(it) }
        animate(type.animation)
        type.graphic?.let {
            graphic(it)
        }

        wait(type.teleportDelay)

        // The destination's walkable ground, never a tile inside scenery (Landing, owner 2026-09-30 Trollheim).
        teleportTo(if (exact) endTile else gg.rsmod.game.model.collision.Landing.resolve(world.collision, endTile))
        type.landSound?.let { (this@teleport as? Player)?.playSound(it) }

        type.endAnimation?.let {
            animate(it)
        }

        type.endGraphic?.let {
            graphic(it)
        }

        type.endAnimation?.let {
            val def = world.definitions.get(AnimDef::class.java, it)
            wait(def.cycleLength)
        }

        animate(Anims.RESET)
        unlock()
    }
}
