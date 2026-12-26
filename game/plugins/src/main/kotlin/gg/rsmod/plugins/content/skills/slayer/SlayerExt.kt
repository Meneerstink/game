package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.CONSECUTIVE_SLAYER_TASKS
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.attr.SLAYER_MASTER
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playJingle
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster

/**
 * @author Alycia <https://github.com/alycii>
 */

/**
 * Returns the [SlayerAssignment] associated with this player's current slayer task, if any.
 * If the player does not have a slayer task or the slayer assignment cannot be found,
 * this function returns null.
 *
 * @return The [SlayerAssignment] associated with this player's current slayer task, or null
 * if the player does not have a slayer task or the slayer assignment cannot be found.
 */
fun Player.getSlayerAssignment(): SlayerAssignment? {
    return attr.getOrNull(SLAYER_ASSIGNMENT)?.let { identifier ->
        SlayerAssignment.values().find { it.identifier == identifier }
    }
}

/**
 * Decreases the slayer task count for this player by one, adds slayer XP to the player's
 * [Skills.SLAYER] skill, and removes the player's [SLAYER_AMOUNT] attribute if the count
 * reaches zero. If the attribute is not present, no action is taken.
 *
 * @param npc The NPC that the player killed to decrease their slayer task count.
 */
fun Player.handleDecrease(npc: Npc, awardXp: Boolean = true, ownKill: Boolean = true) {
    if (!npc.combatDef.completesEncounter) return
    if ((attr[SLAYER_AMOUNT] ?: 0) <= 0) return
    if (!gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.matches(this, npc)) return
    val jadTask = SlayerJad.active(this)
    if (jadTask && !SlayerJad.final(npc)) {
        if (awardXp) addXp(Skills.SLAYER, SlayerJad.experience(npc))
        return
    }
    if (ownKill) {
        SlayerPartners.recordOwn(this)
        SlayerPartners.recipient(this, npc)?.handleDecrease(npc, awardXp = false, ownKill = false)
    }
    // N522 nachtrun deel 3: Larran's key on a Krystilia task kill, before the count goes down (the last kill of the task counts too).
    if (ownKill && attr[Krystilia.TASK] == true) LarransChests.rollKey(this, npc)
    // N570: Slayer's enchantment, Krystilia's second unusual loot (not tied to Larran's switch).
    if (ownKill && attr[Krystilia.TASK] == true) SlayersStaffE.rollEnchantment(this, npc)
    // Konar's Brimstone key: every kill that counts for her task (matches above already checked the location).
    if (ownKill && Konar.active(this)) BrimstoneChest.rollKey(this, npc)
    // OSRS-ONTBREKEND-2012/13: Bigger and Badder - a 1/200 chance the superior of the killed monster appears.
    if (ownKill) SlayerSuperiors.roll(this, npc)
    if (attr.has(SLAYER_AMOUNT)) {
        if (awardXp) {
            val xp = (if (jadTask) SlayerJad.experience(npc) else SlayerXp.forKill(npc)) * gg.rsmod.plugins.content.diaries.DiaryItems.slayerTowerFactor(this)
            addXp(Skills.SLAYER, xp + (if (ownKill) gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.slayerXp(this, npc, xp) else 0.0))
        }
        val amount = attr.getOrDefault(SLAYER_AMOUNT, 0)
        // PROJECT48 S63 Sigil of Slaughter: "a 50% chance for a Slayer Task kill to not count towards the task while still gaining
        // you Slayer XP" (OSRS Wiki). A kill the sigil already keeps costs no bracelet charge.
        if (jadTask || !gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilEffects.slaughterKeepsCount(this)) {
            // Expeditious bracelet (counts twice) and bracelet of slaughter (does not count): the own kill, not Jad.
            val counted = if (ownKill && !jadTask) gg.rsmod.plugins.content.items.jewellery.SilverJewellery.slayerKillCount(this) else 1
            attr.put(SLAYER_AMOUNT, (amount - counted).coerceAtLeast(0))
        }
    }
    if (attr.getOrDefault(SLAYER_AMOUNT, 0) <= 0) {
        if (SlayerBossTasks.current(this) != null) addXp(Skills.SLAYER, 5000.0, modifiers = false)
        if (attr[Krystilia.TASK] == true) {
            Krystilia.complete(this)
            return
        }
        // Increment the consecutive slayer tasks counter
        val consecutiveTasks = attr.getOrDefault(CONSECUTIVE_SLAYER_TASKS, 0) + 1

        // Retrieve the slayer master id from player's attributes
        val slayerMasterId = attr.getOrDefault(SLAYER_MASTER, 0)

        // Check that the master exists for the given id
        val getMaster = SlayerMaster.getMaster(slayerMasterId)
        if (getMaster != null) {
            // Determine the amount of slayer points to award
            val reward = SlayerPartners.reward(this, getMaster.getPoints(), getMaster.pointsAt(consecutiveTasks))
            val pointsAmount = reward.points
            if (reward.advancesStreak) attr.put(CONSECUTIVE_SLAYER_TASKS, consecutiveTasks)

            // Add the slayer points to the player
            addSlayerPoints(pointsAmount)

            // Send messages to the player
            if (reward.advancesStreak) message("You have completed $consecutiveTasks tasks in a row and receive $pointsAmount slayer points!")
            else message("You did not kill at least 20% of this partner task yourself, so it does not advance your streak or award Slayer points.")
            message("You've completed your slayer task; return to a Slayer master.")
        } else {
            message("Slayer master not found for id $slayerMasterId")
        }
        playJingle(61)
        attr.remove(SLAYER_ASSIGNMENT, SLAYER_AMOUNT)
        attr.remove(SlayerJad.ACTIVE)
        attr.remove(Konar.AREA)
        SlayerPartners.clearTask(this)
    }
}

/**
 * Removes the current slayer task from the player by deleting the slayer assignment
 * and slayer amount attributes. If the player has no slayer task, no action is taken.
 */
fun Player.removeSlayerAssignment() {
    attr.remove(SlayerJad.ACTIVE)
    attr.remove(Krystilia.TASK)
    attr.remove(Konar.AREA)
    attr.remove(SlayerBossTasks.PENDING)
    SlayerPartners.clearTask(this)
    if (attr.has(SLAYER_ASSIGNMENT)) {
        message("Your slayer assignment has been removed.")
        attr.remove(SLAYER_ASSIGNMENT)
    }
    if (attr.has(SLAYER_AMOUNT)) {
        attr.remove(SLAYER_AMOUNT)
    }
}
