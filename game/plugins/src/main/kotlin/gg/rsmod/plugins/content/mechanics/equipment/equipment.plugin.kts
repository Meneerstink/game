package gg.rsmod.plugins.content.mechanics.equipment

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.model.attr.INTERACTING_PLAYER_ATTR
import gg.rsmod.plugins.content.mechanics.trading.getTradeSession
import gg.rsmod.plugins.content.mechanics.trading.removeTradeSession
import gg.rsmod.plugins.content.quests.finishedQuest
import gg.rsmod.plugins.content.quests.impl.LostCity
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp
import gg.rsmod.plugins.content.mechanics.death.ItemsKeptOnDeath

// RANGED-ZONDER-WAPEN (29-11): every weapon-slot change, whatever removed or added the item (requirement drop, degrade, break,
// a raid/death strip), refreshes the cached weapon type + combat tab - bare hands are melee again, not a ranged "fist" shot.
gg.rsmod.game.model.entity.Player.weaponChanged = { p -> p.sendWeaponComponentInformation() }

val questItems = arrayOf(Items.QUEST_POINT_CAPE, Items.QUEST_POINT_HOOD)
questItems.forEach {
    can_equip_item(item = it) {
        if (!player.completedAllQuests()) {
            player.message("You need to complete all of the available Quests before you can wear this.")
            false
        } else {
            true
        }
    }
}

val dragonSqShields = arrayOf(Items.DRAGON_SQ_SHIELD, Items.DRAGON_SQ_SHIELD_SP, Items.DRAGON_SQUARE_SHIELD_OR)
dragonSqShields.forEach {
    // TODO: Once Legends Quest is released, make this require Legends Quest instead
    can_equip_item(item = it) {
        if (!player.completedAllQuests()) {
            player.message("You need to complete all of the available Quests before you can wear this.")
            false
        } else {
            true
        }
    }
}

can_equip_item(item = Items.DRAGON_LONGSWORD) {
    if (!player.finishedQuest(LostCity)) {
        player.message("You need to complete <col=0000ff>Lost City</col> before you can equip the Dragon Longsword.")
        false
    } else {
        true
    }
}

can_equip_item(item = Items.DRAGON_DAGGER) {
    if (!player.finishedQuest(LostCity)) {
        player.message("You need to complete <col=0000ff>Lost City</col> before you can equip the Dragon Dagger.")
        false
    } else {
        true
    }
}

can_equip_item(item = Items.DRAGON_DAGGER_P) {
    if (!player.finishedQuest(LostCity)) {
        player.message("You need to complete <col=0000ff>Lost City</col> before you can equip the Dragon Dagger.")
        false
    } else {
        true
    }
}

can_equip_item(item = Items.DRAGON_DAGGER_P_5680) {
    if (!player.finishedQuest(LostCity)) {
        player.message("You need to complete <col=0000ff>Lost City</col> before you can equip the Dragon Dagger.")
        false
    } else {
        true
    }
}

can_equip_item(item = Items.DRAGON_DAGGER_P_5698) {
    if (!player.finishedQuest(LostCity)) {
        player.message("You need to complete <col=0000ff>Lost City</col> before you can equip the Dragon Dagger.")
        false
    } else {
        true
    }
}

on_button(interfaceId = 387, component = 45) {
    when (player.getInteractingOpcode()) {
        // OSRS "Items Kept on Death" (owner 2026-09-26), filled by the server from the real death rules - see ItemsKeptOnDeath.
        61 -> ItemsKeptOnDeath.open(player)
    }
}

// WORN-FOLLOWER-KNOP (owner 24-11): OSRS's 4th bottom button "Call follower" (387:54, WornFollowerButtonTool). Same call as the
// summoning tab's Call button (familiar, else pet); OSRS Wiki "Call follower": "You do not have a follower." without one.
on_button(interfaceId = 387, component = 54) {
    if (!gg.rsmod.plugins.content.skills.summoning.Familiar.call(player) && !gg.rsmod.plugins.content.skills.summoning.Pets.call(player)) {
        player.message("You do not have a follower.")
    }
}

fun bind_unequip(
    equipment: EquipmentType,
    child: Int,
) {
    on_button(interfaceId = 387, component = child) {
        val opt = player.getInteractingOpcode()
        if (player.equipment[equipment.id] != null) player.recordAction()
        /*
         * Unequipping mid-trade puts an item into the real inventory that the trade's snapshot
         * inventory does not know about; completing the trade would then overwrite it. The old
         * code dropped both session attributes silently (leaving the partner's window open on a
         * dead session, and NPE'd if the interacting player was no longer set). Decline properly
         * for both sides instead - the same path the Decline button uses.
         */
        player.getTradeSession()?.let { session ->
            session.decline(forced = true)
            player.message("The trade has been cancelled.")
            return@on_button
        }
        when (opt) {
            61 -> {
                // Finding 9 (audit): EquipAction.unequip moves the item straight into the
                // player's real inventory with no Practice-block check, and PracticePvp.cleanup
                // only clears equipment slots (already empty once unequipped) - so granted temp
                // gear could be kept permanently by simply unequipping it mid-match.
                if (PracticePvp.isHoldingTempGear(player)) {
                    player.filterableMessage("You can't remove free Practice PvP gear - it's cleared automatically when the match ends.")
                    return@on_button
                }
                val removed = player.equipment[equipment.id]?.id
                val result = EquipAction.unequip(player, equipment.id)
                // R04.7: every slot affects combat bonuses, not just weapon/shield - the bonus
                // screen (interface 667) went stale after unequipping e.g. a helmet or boots
                // via the ordinary equipment tab, since only WEAPON refreshed it before this.
                if (result == EquipAction.Result.SUCCESS) {
                    // Owner 2026-09-29 (taking an item off was silent): the item's own equip sound (EquipSounds), ADAPTED.
                    if (removed != null) EquipSounds.play(player, removed, equipment)
                    player.refreshBonuses()
                    if (equipment == EquipmentType.WEAPON) {
                        player.sendWeaponComponentInformation()
                    }
                }
            }

            25 -> {
                val item = player.equipment[equipment.id] ?: return@on_button
                world.sendExamine(player, item.id, ExamineEntityType.ITEM)
            }

            else -> {
                val item = player.equipment[equipment.id] ?: return@on_button
                val menuOpt =
                    when (opt) {
                        64 -> 1
                        4 -> 2
                        52 -> 3
                        81 -> 4
                        91 -> 5
                        else -> 0
                    }
                val action = item.getDef(world.definitions).equipmentMenu[menuOpt]
                if (!world.plugins.executeEquipmentOption(player, item.id, menuOpt)) {
                    gg.rsmod.game.action.UnhandledInteractions.recordInteraction(
                        kind = "equipment",
                        id = item.id,
                        option = menuOpt,
                        name = "item",
                        context = "slot=${equipment.id} action=$action",
                    )
                    if (world.devContext.debugItemActions) {
                        player.message(
                            "Unhandled equipment action: [item=${item.id}, option=$menuOpt, action=$action]",
                            ChatMessageType.CONSOLE,
                        )
                    }
                }
            }
        }
    }
}

for (equipment in EquipmentType.values) {
    on_equip_to_slot(equipment.id) {
        // The item is already in its slot here; its sound follows slot, weapon kind and material (EquipSounds).
        val equipped = player.equipment[equipment.id]
        if (equipped != null) EquipSounds.play(player, equipped.id, equipment) else player.playSound(Sfx.EQUIP_FUN)
        // R04.7: same fix as the unequip side above - refresh on every slot, not just
        // weapon/shield, so the bonus screen never shows stale numbers after any equip change.
        player.refreshBonuses()
        if (equipment == EquipmentType.WEAPON || equipment == EquipmentType.SHIELD) {
            player.sendWeaponComponentInformation()
        }
    }
}

bind_unequip(EquipmentType.HEAD, child = 8)
bind_unequip(EquipmentType.CAPE, child = 11)
bind_unequip(EquipmentType.AMULET, child = 14)
bind_unequip(EquipmentType.AMMO, child = 38)
bind_unequip(EquipmentType.WEAPON, child = 17)
bind_unequip(EquipmentType.CHEST, child = 20)
bind_unequip(EquipmentType.SHIELD, child = 23)
bind_unequip(EquipmentType.LEGS, child = 26)
bind_unequip(EquipmentType.GLOVES, child = 29)
bind_unequip(EquipmentType.BOOTS, child = 32)
bind_unequip(EquipmentType.RING, child = 35)
