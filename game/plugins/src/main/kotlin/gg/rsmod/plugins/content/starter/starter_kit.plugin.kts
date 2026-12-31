package gg.rsmod.plugins.content.starter

import gg.rsmod.game.model.attr.CREATION_DATE
import gg.rsmod.game.model.attr.FIRST_LOGIN_SETUP
import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.FIRST_LOGIN_WELCOME
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig
import gg.rsmod.plugins.content.quests.foundation.QuestChoices
import gg.rsmod.util.Misc

load_metadata {
    propertyFileName = "starter_kit"

    author = "Tomm"
    name = "Starter Kit"
    description = "Give items to new accounts."

    // Owner 2026-10-08: a new player starts with an empty inventory - no bronze tools, food or runes. His only item is the
    // Deadman starter pack, handed out on first login (NewPlayerStart.grantStarterPack).
    properties()
}

on_item_option(item = NewPlayerConfig.current.starterChestItem, option = "open") {
    NewPlayerStart.openStarterPack(player)
}

// N517 / N503 D9: the Deadman chest a PvP death victim receives (PvpRespawnChest).
on_item_option(item = PvpRespawnChest.ITEM, option = "open") {
    PvpRespawnChest.open(player)
}

on_login_early {
    if (player.attr[NEW_ACCOUNT_ATTR] != true) return@on_login_early
    player.message("Welcome to Deadman mode. On these worlds, you die.")
    BeginnerProtection.grantForFirstLogin(player)
    gg.rsmod.plugins.content.areas.poh.PlayerHouse.startEmpty(player)
    // INTRO-NIEUW/05 (owner 04-12): the dangerous-area warning starts on for a new character, like the OSRS Wilderness warning;
    // its own "don't ask again" row or the Doomsayer turns it off (saved).
    gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.setActive(player, true)
    // INTRO-NIEUW/04 (owner 04-12 'optie 2'): a new character starts in Lumbridge like OSRS - not moved here (a move in a login
    // hook left the client on the old map, black screen 04-12 18:30) but created there: NewPlayerConfig.reload ->
    // PlayerSerializerService.newPlayerTile. The server's home spawn stays the GE.
}

on_login {
    DeadmanStarterPack.migrate(player)
    if (player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME) {
        // The pack may already be in the first checkpoint save while the grant flag is still pending.
        NewPlayerStart.grantStarterPack(player)
    }
    if (player.attr[NewPlayerStart.STARTER_PACK_GIVEN] == true) {
        DeadmanStarterPack.grantIntroductionReward(player)
    }
    val newAccount = player.attr[NEW_ACCOUNT_ATTR] ?: return@on_login
    if (newAccount) {
        val inventory = player.getInventoryStarterItems()
        val bank = player.getBankStarterItems()

        inventory.forEach { slotItem ->
            player.inventory.add(item = slotItem.item, beginSlot = slotItem.slot)
        }

        bank.forEach { slotItem ->
            player.bank.add(item = slotItem.item, beginSlot = slotItem.slot)
        }

        // 1:1 prayer points (runetek5.plugin.kts): a full bar at his Prayer level. The old 10 here was the 667 x10 unit and
        // gave every new account 10 points at Prayer 1 (owner 2026-10-10: "wrm heeft onze character 10 prayer").
        player.setCurrentPrayerPoints(player.getMaximumPrayerPoints())
        player.setVarp(Bank.LAST_X_INPUT, 50)
        player.attr[CREATION_DATE] = System.currentTimeMillis()

        // INTRO-NIEUW/07-08 (owner 06-12): created in Death's Office, Death's Delegate speaks by himself, tells the rules and
        // sends the player next to Nigel, whose short greeting (NIGEL-UITLEG, owner 05-12) follows.
        player.attr[gg.rsmod.plugins.content.newplayer.DeathsDelegate.PENDING] = true
        // INTRO-NIEUW/19+23 (owner 11-12): first the Character Creator opens by itself (random crazy look); Death's Delegate
        // only speaks after Play! (character_creator.plugin.kts). CREATOR_PENDING reopens it at every login until Play!.
        player.attr[gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules.CREATOR_PENDING] = true
        // The pack grant saves immediately. Include the cohort and welcome flags in that same save.
        QuestChoices.cohort(player)
        if (player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_SETUP) {
            player.attr[FIRST_LOGIN_STAGE] = FIRST_LOGIN_WELCOME
        }
        NewPlayerStart.grantStarterPack(player)
        player.queue {
            wait(2)
            gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreator.open(player, firstLogin = true)
        }

        world.players.entries.filterNotNull().filter { it != player }.forEach {
            val color =
                when (it.interfaces.displayMode) {
                    DisplayMode.FIXED -> "0000ff"
                    DisplayMode.RESIZABLE_NORMAL -> "7fa9ff"
                    else -> "#fa9ff"
                }
            it.message(
                "[<col=d45b5b>Global</col>]: <col=$color>${Misc.formatForDisplay(
                    player.username,
                )} has just logged into 78 for the first time.</col>",
            )
        }
    }
}

fun Player.getInventoryStarterItems() = getStarterItems(inventory.capacity, { getItem }, { getItemAmount })

fun Player.getBankStarterItems() = getStarterItems(bank.capacity, { getBankItem }, { getBankItemAmount })

fun getStarterItems(
    containerCapacity: Int,
    itemProperty: (Int).() -> String,
    amountProperty: (Int).() -> String,
): List<SlotItem> {
    val items = mutableListOf<SlotItem>()
    for (i in 0 until containerCapacity) {
        val item = getProperty<Int>(itemProperty(i)) ?: continue
        val amt = getProperty<Int>(amountProperty(i)) ?: 1
        items.add(SlotItem(i, Item(item, amt)))
    }
    return items
}

val Int.getItem: String
    get() = "item[$this]"

val Int.getItemAmount: String
    get() = "amount[$this]"

val Int.getBankItem: String
    get() = "bank_item[$this]"

val Int.getBankItemAmount: String
    get() = "bank_amount[$this]"
