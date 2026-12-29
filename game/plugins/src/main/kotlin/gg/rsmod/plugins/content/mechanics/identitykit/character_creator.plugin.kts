package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.FIRST_LOGIN_WELCOME
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.inter.gameframe.AccountManagement
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorUi as Ui

/*
 * INTRO-NIEUW/18-19: the Character Creator window (CharacterCreator.kt). Every click area has its op baked in the cache
 * (gen_layout.py click layers, events 0x2), so no IF_SETEVENTS is needed.
 */

Ui.PART_CLICK.forEachIndexed { part, component ->
    on_button(interfaceId = Ui.INTERFACE, component = component) { CharacterCreator.selectPart(player, part) }
}
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_EXIT) { CharacterCreator.clickExit(player) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_GENDER_MALE) { CharacterCreator.selectGender(player, female = false) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_GENDER_FEMALE) { CharacterCreator.selectGender(player, female = true) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_RANDOMISE) { if (CharacterCreator.isOpen(player)) CharacterCreator.randomise(player) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_UNDO) { CharacterCreator.undo(player) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_BARE) {
    if (CharacterCreator.state(player)?.petMode == true) {
        CharacterCreator.selectPetColour(player, gg.rsmod.plugins.content.skills.summoning.PetColours.ORIGINAL)
    } else {
        CharacterCreator.selectBare(player)
    }
}
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_COLOURS) { CharacterCreator.backToColours(player) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_PART_PET) { CharacterCreator.selectPet(player) }
on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_STORE) { CharacterCreator.openStore(player) }

Ui.SKIN_FREE_CLICK.forEachIndexed { i, component ->
    on_button(interfaceId = Ui.INTERFACE, component = component) {
        CharacterCreator.freeSkins(player).getOrNull(i)?.let { CharacterCreator.selectSkin(player, it) }
    }
}
Ui.SKIN_MEMBER_CLICK.forEachIndexed { i, component ->
    on_button(interfaceId = Ui.INTERFACE, component = component) {
        CharacterCreator.memberSkins.getOrNull(i)?.let { CharacterCreator.selectSkin(player, it) }
    }
}
Ui.SKIN_UNLOCK_CLICK.forEachIndexed { i, component ->
    on_button(interfaceId = Ui.INTERFACE, component = component) {
        CharacterCreator.unlockSkins.getOrNull(i)?.let { CharacterCreator.selectSkin(player, it) }
    }
}
Ui.LOOK_CLICK.forEachIndexed { i, component ->
    on_button(interfaceId = Ui.INTERFACE, component = component) { CharacterCreator.selectLook(player, i) }
}
Ui.COLOURS.forEach { (set, colours) ->
    colours.click.forEachIndexed { i, component ->
        on_button(interfaceId = Ui.INTERFACE, component = component) { CharacterCreator.selectColour(player, set, i) }
    }
}
Ui.LISTS.forEach { list ->
    list.click.forEachIndexed { row, component ->
        on_button(interfaceId = Ui.INTERFACE, component = component) { CharacterCreator.selectRow(player, list.key, row) }
    }
}

on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_PLAY) {
    val firstLogin = CharacterCreator.state(player)?.firstLogin ?: return@on_button
    CharacterCreator.play(player) ?: return@on_button
    if (firstLogin) {
        player.attr[CharacterCreatorRules.CREATOR_PENDING] = false
        if (player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME) {
            player.persistNow()
        }
        // INTRO-NIEUW/19: Death's Delegate welcomes the new player only after Play! (he waited behind the creator)
        player.queue {
            wait(2)
            gg.rsmod.plugins.content.newplayer.DeathsDelegate.talk(this)
        }
    }
}

// A creator left without Play! (logout, disconnect): nothing of the try-on was saved; drop the preview.
on_logout { CharacterCreator.discard(player) }
on_interface_close(Ui.INTERFACE) { CharacterCreator.onClosed(player) }
on_timer(CharacterCreator.POSITION_CHECK) { CharacterCreator.checkPosition(player) }

// INTRO-NIEUW/43 (T4 11-12): death with the creator open (poison, an npc in a safe zone, a test hit) closes it, nothing saved.
on_player_death_start { CharacterCreator.closeWithoutSaving(player) }

// Old saves may have a creator flag from before registration phases were saved.
on_login {
    if (player.attr[gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR] == true) return@on_login
    if (player.attr[FIRST_LOGIN_STAGE] != FIRST_LOGIN_WELCOME) return@on_login
    if (player.attr[CharacterCreatorRules.CREATOR_PENDING] != true) return@on_login
    player.queue {
        wait(2)
        CharacterCreator.open(player, firstLogin = true)
    }
}

// Staff test commands (blok (A) 'Staff: commando om hem te openen').
on_command("creator", Privilege.ADMIN_POWER) {
    val first = player.getCommandArgs().firstOrNull() == "new"
    if (first) CharacterCreator.open(player, firstLogin = true) else CharacterCreator.openLater(player)
}
// INTRO-NIEUW/31 (test server only): ::creatorbot <name> - another player (a toabot without a client) gets a random look and
// presses Play! (member + legendary on, so every random choice is kept): the CALLER's client then draws a real random look of
// someone else = the path of the 11-12 crash (ObjTypeCustomisation NPE). Bots cannot run ::creator themselves (no privilege).
// '::creatorbot <name> open' (INTRO-NIEUW/34c): only open + randomise, no Play! - the caller must keep seeing the bot's REAL
// look, never its preview.
on_command("creatorbot", Privilege.ADMIN_POWER) {
    if (System.getProperty("rsps.testServer") != "true") return@on_command
    val args = player.getCommandArgs()
    val name = args.firstOrNull()
    val target = name?.let { world.getPlayerForName(it) }
    if (target == null) {
        player.message("creatorbot: no player '$name' online")
        return@on_command
    }
    target.attr[CharacterCreatorRules.MEMBER78] = true
    target.attr[CharacterCreatorRules.LEGENDARY78] = true
    if (!CharacterCreator.isOpen(target)) CharacterCreator.open(target, firstLogin = false)
    CharacterCreator.randomise(target)
    if (args.getOrNull(1) == "open") {
        player.message(
            "creatorbot ${target.username} open: real looks=${target.appearance.looks.joinToString(",")} " +
                "colours=${target.appearance.colors.joinToString(",")}",
        )
        return@on_command
    }
    val r = CharacterCreator.play(target)
    player.message(
        "creatorbot ${target.username}: looks=${target.appearance.looks.joinToString(",")} " +
            "colours=${target.appearance.colors.joinToString(",")} kept=${r?.keptSkin}/${r?.keptLook}",
    )
}
on_command("setmember", Privilege.ADMIN_POWER) {
    val on = player.getCommandArgs().firstOrNull() != "off"
    player.attr[CharacterCreatorRules.MEMBER78] = on
    AccountManagement.refreshMembership(player)
    gg.rsmod.plugins.content.inter.bank.Bank.applySize(player)
    player.message("78 Member: ${if (on) "on" else "off"}")
}
on_command("setlegendary", Privilege.ADMIN_POWER) {
    val on = player.getCommandArgs().firstOrNull() != "off"
    player.attr[CharacterCreatorRules.LEGENDARY78] = on
    if (!on) player.attr.remove(gg.rsmod.plugins.content.mechanics.membership.Membership.LEGENDARY_UNTIL)
    AccountManagement.refreshMembership(player)
    gg.rsmod.plugins.content.inter.bank.Bank.applySize(player)
    player.message("78 Legendary Member: ${if (on) "on" else "off"}")
}
// INTRO-NIEUW/36 (11-12): ::setunlockskins all|off|<mask> - test only: the 6 unlock-in-game skins (bit i = i-th unlock skin). No
// content grants them yet (how to earn them = owner), so without this the unlock row could never be tried on a real character.
// INTRO-NIEUW/48 (eigenaar 11-12 14:5x 'geef me dat ik alles unlock op me anudd account'): ook op live, voor de beheerrang.
on_command("setunlockskins", Privilege.ADMIN_POWER) {
    val arg = player.getCommandArgs().firstOrNull()
    val mask = when (arg) {
        "all", null -> (1 shl CharacterCreator.unlockSkins.size) - 1
        "off" -> 0
        else -> arg.toIntOrNull() ?: return@on_command
    }
    player.attr[CharacterCreatorRules.UNLOCKED_SKINS] = mask
    player.message("Unlocked skins mask: $mask")
}
// INTRO-NIEUW (eigenaar 11-12 15:0x 'geef me 1 commando dat ik alles unlock'): ::unlockall [off] = 78 Member + 78 Legendary + alle
// 6 unlock-huiden in een keer (beheerrang, ook live).
on_command("unlockall", Privilege.ADMIN_POWER) {
    val on = player.getCommandArgs().firstOrNull() != "off"
    player.attr[CharacterCreatorRules.MEMBER78] = on
    player.attr[CharacterCreatorRules.LEGENDARY78] = on
    player.attr[CharacterCreatorRules.UNLOCKED_SKINS] = if (on) (1 shl CharacterCreator.unlockSkins.size) - 1 else 0
    player.message(if (on) "Everything unlocked: 78 Member, 78 Legendary and all unlock skins." else "Unlock all: off.")
}
// Test setup (design screens 2-4): ::creatorpick top|legs|hair|beard|arms|hands <row> [colour] - same as clicking that part, row
// and colour; the list scrolls like the design (chosen row lowest in view). Proof of the clicks themselves = KLIK in tl.py.
on_command("creatorpick", Privilege.ADMIN_POWER) {
    val a = player.getCommandArgs()
    val part = listOf("skin", "hair", "beard", "top", "arms", "hands", "legs", "looks").indexOf(a.getOrNull(0)?.lowercase())
    val s = CharacterCreator.state(player) ?: return@on_command
    if (part !in CharacterCreator.PART_HAIR..CharacterCreator.PART_LEGS) return@on_command
    CharacterCreator.selectPart(player, part)
    val key = CharacterCreator.listKey(part, s.female) ?: return@on_command
    a.getOrNull(1)?.toIntOrNull()?.let { row ->
        CharacterCreator.selectRow(player, key, row)
        s.highlighted.remove(key)
        CharacterCreator.refreshAll(player, s)
    }
    a.getOrNull(2)?.toIntOrNull()?.let { CharacterCreator.selectColour(player, CharacterCreator.colourSet(part)!!, it) }
}
// CHARCUST-SETS-1912: ::legendlook <0-8|-1> - wear a Legendary look for real (staff; photos of the new Mummy/Ghost sets, -1 = back)
on_command("legendlook", Privilege.ADMIN_POWER) {
    val look = player.getCommandArgs().firstOrNull()?.toIntOrNull() ?: -1
    gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.setLegendaryLook(player, look)
    player.message("Legendary look: ${gg.rsmod.game.model.LegendaryLooks.LOOKS.getOrNull(look)?.name ?: "off"}")
}
on_command("creatorcam", Privilege.ADMIN_POWER) {
    val a = player.getCommandArgs().mapNotNull { it.toIntOrNull() }
    if (a.isNotEmpty()) CharacterCreator.dollZoom = a[0]
    if (a.size > 1) CharacterCreator.dollPitch = a[1]
    CharacterCreator.state(player)?.let { CharacterCreator.refreshAll(player, it) }
    player.message("creator doll zoom=${CharacterCreator.dollZoom} pitch=${CharacterCreator.dollPitch}")
}
