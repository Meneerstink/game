package gg.rsmod.plugins.content.mechanics.pvp.annihilation

import gg.rsmod.game.model.skill.XpRates
import gg.rsmod.plugins.api.ext.calculateAndSetCombatLevel

/*
 * N92 + N100: the Annihilation tier (AnnihilationTier) is the engine's one experience rate. Player.addXp reads it through
 * XpRates for every gain with modifiers on (skilling, combat, familiars); fixed rewards (quests, lamps) are exact. The red rate line is sent from the level-up route (skills/level_up.plugin.kts).
 */

// Nachtrun 27-11 (CONSTRUCTION-99 C7): the carpenter's outfit (OSRS: up to 2.5 % on every Construction gain) on top of the tier rate.
XpRates.factor = { player, skill ->
    AnnihilationTier.xpRate(player, skill) * gg.rsmod.plugins.content.skills.construction.mahogany.MahoganyHomes.outfitBonus(player, skill) *
        gg.rsmod.plugins.content.items.SkillOutfits.miningBonus(player, skill)
}

on_login {
    // The combat level is known before the tier is recorded (runetek5's login computes it too; doing it here keeps the
    // order of the login scripts irrelevant).
    player.calculateAndSetCombatLevel()
    AnnihilationTier.recordAtLogin(player)
    // DMM-ARMAGEDDON D8: the Armageddon bracket (PvP + protection + quests), recorded silently at login.
    gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.recordAtLogin(player)
}
