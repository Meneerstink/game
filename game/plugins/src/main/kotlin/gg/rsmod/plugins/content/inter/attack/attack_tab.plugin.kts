package gg.rsmod.plugins.content.inter.attack

import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.timer.SPECIAL_ATTACK_TIMER
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks

/**
 * First log-in logic (when accounts have just been made).
 */
on_login {
    if (player.attr.getOrDefault(NEW_ACCOUNT_ATTR, false)) {
        AttackTab.setEnergy(player, 100)
    }

    SpecialEnergyRegen.onLogin(player.timers, SpecialEnergyRegen.wearingLightbearer(player))
    // SPELER-20261225-17: a client starts with varc 1000 at -1, which the combat tab shows as "Combat Lvl: 0.01".
    player.refreshCombatLevelDisplay()
}

/**
 * Raise spec by 10% every 30 seconds (15 seconds with the Lightbearer), capping at 100 - see [SpecialEnergyRegen].
 */
on_timer(SPECIAL_ATTACK_TIMER) {
    val spec = AttackTab.getEnergy(player)
    val newSpec = SpecialEnergyRegen.onTimer(player.timers, spec, SpecialEnergyRegen.wearingLightbearer(player))
    AttackTab.setEnergy(player, newSpec)
    // PROJECT48 S34 Sigil of the Lightbearer: 15 seconds per 10% (10 seconds with a Lightbearer ring as well).
    gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.specRegenTicks(player, SpecialEnergyRegen.wearingLightbearer(player))?.let { player.timers[SPECIAL_ATTACK_TIMER] = it }
}

on_item_equip(item = Items.LIGHTBEARER) {
    SpecialEnergyRegen.onLightbearerEquipped(player.timers)
}

on_item_unequip(item = Items.LIGHTBEARER) {
    SpecialEnergyRegen.onLightbearerUnequipped(player.timers)
}

/**
 * Attack style buttons
 */
listOf(11, 12, 13, 14).forEachIndexed { style, component ->
    on_button(interfaceId = 884, component = component) {
        val wasBlocking = gg.rsmod.plugins.content.activity.cox.DinhsBulwark.blocking(player)
        player.setVarp(AttackTab.ATTACK_STYLE_VARP, style)
        if (gg.rsmod.plugins.content.activity.cox.DinhsBulwark.wields(player))
            gg.rsmod.plugins.content.activity.cox.DinhsBulwark.changed(player, wasBlocking, gg.rsmod.game.model.timer.ATTACK_DELAY)
        // Choosing a melee style turns autocast off and empties the Spell box (owner 2026-10-09 174151 / 175432).
        gg.rsmod.plugins.content.combat.magic.Autocast.onMeleeStyle(player)
    }
}

/**
 * Toggle auto-retaliate button.
 */
on_button(interfaceId = 884, component = 15) {
    player.toggleVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP)
}

/**
 * Toggle special attack.
 */
on_button(interfaceId = 884, component = 4) {
    AttackTab.clickSpecialBar(player) // also the OSRS special attack orb (RUNELITE-PLUGINS-12/33, 'hud spec')
}

/**
 * Disable special attack when switching weapons.
 */
on_equip_to_slot(EquipmentType.WEAPON.id) {
    player.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 0)
}

// A style the new weapon lacks (4th box -> 3rd, else 1st) is corrected on every weapon change by Autocast.sync / validStyle.

/**
 * Disable special attack on log-out.
 */
on_logout {
    player.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 0)
}
