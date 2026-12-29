package gg.rsmod.plugins.content.skills

import gg.rsmod.game.model.attr.LAST_COMBAT_LEVEL
import gg.rsmod.game.model.attr.LAST_TOTAL_LEVEL
import gg.rsmod.game.model.attr.LEVEL_UP_INCREMENT
import gg.rsmod.game.model.attr.LEVEL_UP_SKILL_ID
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.util.Misc

val SKILL_LEVEL_UP_MUSIC_EFFECTS =
    intArrayOf(
        30,
        38,
        65,
        48,
        58,
        56,
        52,
        34,
        70,
        44,
        42,
        39,
        36,
        64,
        54,
        46,
        28,
        68,
        62,
        -1,
        60,
        50,
        32,
        300,
        417,
    )

fun findMasterCrafter(
    player: Player,
    radius: Int = 15,
): Npc? {
    for (npc in world.npcs.entries) {
        if (npc != null) {
            if (npc.id == Npcs.MASTER_CRAFTER && npc.tile.isWithinRadius(player.tile, radius)) {
                return npc
            }
        }
    }
    return null
}

set_level_up_logic {
    val skill = player.attr[LEVEL_UP_SKILL_ID]!!
    val increment = player.attr[LEVEL_UP_INCREMENT]!!
    val skillName = Skills.getSkillName(player.world, skill)
    // D5: a new 99 trims every untrimmed skillcape the player owns once he has two (OSRS Wiki "Cape of Accomplishment").
    if (player.skills.getMaxLevel(skill) >= 99) SkillcapeTrim.trimAll(player)
    // Skilling Basement (owner 2026-09-26): only a chat line - no window, jingle, fireworks or flashing icon - and the
    // training queue is not interrupted.
    if (gg.rsmod.plugins.content.newplayer.AfkArea.quietLevelUp(player, skill, skillName)) return@set_level_up_logic
    val levelFormat = if (increment == 1) Misc.formatForVowel(skillName) else "$increment"
    val inCraftingGuild = player.tile.regionId == 11571
    player.graphic(Gfx.LEVEL_UP_FIREWORKS)
    player.message(
        "You've just advanced $levelFormat $skillName ${"level".pluralSuffix(
            increment,
        )}. You have reached level ${player.skills.getMaxLevel(skill)}.",
        type = ChatMessageType.GAME_MESSAGE,
    )

    val musicEffect = SKILL_LEVEL_UP_MUSIC_EFFECTS[skill]
    if (musicEffect != -1) player.playJingle(musicEffect)

    if (player.skills.getMaxLevel(skill) == SkillSet.MAX_LVL) {
        player.message(
            "<col=800000>Well done! You've achieved the highest possible level in this skill!",
            type = ChatMessageType.GAME_MESSAGE,
        )
    }

    if (inCraftingGuild && skill == Skills.CRAFTING) {
        val npc = findMasterCrafter(player)
        npc?.forceChat("Congratulations for advancing a crafting level, ${player.username}")
    }

    player.setVarbit(Skills.LEVEL_UP_DIALOGUE_VARBIT, Skills.CLIENTSCRIPT_ID[skill])
    player.setVarbit(Skills.FLASHING_ICON_VARBITS[skill], 1)

    // XP-DROPS-PER-BRACKET-2912: a skill past level 50, 70 or 90 gains slower from here on.
    val newLevel = player.skills.getMaxLevel(skill)
    gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier.announceSkillRate(player, skill, skillName, newLevel - increment, newLevel)

    /*
     * * Calculate the combat level for the player if they leveled up a combat skill.
     */
    if (Skills.isCombat(skill)) {
        val oldCombat = player.combatLevel
        player.calculateAndSetCombatLevel()

        val currentCombatLevel = player.combatLevel
        val changed = currentCombatLevel != oldCombat
        if (changed) {
            // A new combat bracket (51, 71, 91, 111) -> the red rate line, once per rise.
            gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier.announceIfRaised(player)
            // DMM-ARMAGEDDON D8: a new combat bracket -> its PvP protection hour and its quests.
            val bracketBefore = player.attr[gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.REACHED] ?: -1
            gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.onCombatLevelRaised(player)?.let {
                gg.rsmod.plugins.content.quests.foundation.QuestBrackets.onBracketReached(player, bracketBefore)
            }
            player.attr[LAST_COMBAT_LEVEL] = oldCombat
            val combatArray = Skills.COMBAT_MILESTONE_ARRAY
            val lastCombat = player.attr[LAST_COMBAT_LEVEL] ?: player.combatLevel
            for (i in combatArray.indices) {
                if (lastCombat >= combatArray[i] || currentCombatLevel < combatArray[i]) {
                    continue
                }
                if (currentCombatLevel == Skills.MAX_COMBAT_LVL) {
                    player.message(
                        "<col=800000>Congratulations! Your Combat level is now ${Skills.MAX_COMBAT_LVL}! You've achieved the highest Combat level possible!",
                        type = ChatMessageType.GAME_MESSAGE,
                    )
                } else {
                    player.message(
                        "<col=800000>Well done! You've reached the Combat level ${combatArray[i]} milestone!",
                        type = ChatMessageType.GAME_MESSAGE,
                    )
                }
                player.setVarbit(Skills.COMBAT_MILESTONE_VARBIT, 1)
                player.setVarbit(Skills.COMBAT_MILESTONE_VALUE, i)
            }
            player.setVarbit(Skills.SLAYER_MASTER_MILESTONE_VARBIT, 1)
        }
    }

    if (skill == Skills.CONSTITUTION) {
        player.heal(increment)
    }

    val totalArray = Skills.TOTAL_MILESTONE_ARRAY
    val lastTotal = player.attr[LAST_TOTAL_LEVEL] ?: player.skills.calculateTotalLevel
    val currentTotal = player.skills.calculateTotalLevel
    if (currentTotal == Skills.MAX_TOTAL_LVL) {
        player.message(
            "<col=800000>Congratulations! Your total level is now ${Skills.MAX_TOTAL_LVL}! You've achieved the highest total level possible!",
            type = ChatMessageType.GAME_MESSAGE,
        )
    }
    for (i in totalArray.indices) {
        if (lastTotal >= totalArray[i] || currentTotal < totalArray[i]) {
            continue
        }
        player.setVarbit(Skills.TOTAL_MILESTONE_VARBIT, 1)
        player.setVarbit(Skills.TOTAL_MILESTONE_VALUE, i)
        player.message(
            "<col=800000>Well done! You've reached the total level ${totalArray[i]} milestone!",
            type = ChatMessageType.GAME_MESSAGE,
        )
    }

    /*
     * Show the level-up chatbox interface.
     */
    // All Settings 315 "Level-up pop-up notifications" = Disabled: only the chat line, no window and no interruption (OSRS).
    if (gg.rsmod.plugins.content.inter.gameframe.AllSettings.levelUpPopupDisabled(player)) return@set_level_up_logic
    // 26-12: a pet or familiar still earns XP for a player who is dying. The window went in front of the death task and waited for a click
    // the death's lock refuses, so the death never finished: no window then, the chat lines above still tell it.
    if (player.hasDeathTask) return@set_level_up_logic
    // LEVELUP-STOPT-AANVAL (30-11): skilling stops at a level-up, the fight goes on with the window open (OSRS).
    player.interruptQueues(keepPersistent = true)
    player.queue(TaskPriority.WEAK) {
        levelUpMessageBox(skill, increment)
    }
}

// D5: capes bought, banked or picked up before the second 99 (or before this rule) are trimmed at login too.
on_login {
    SkillcapeTrim.trimAll(player)
}
