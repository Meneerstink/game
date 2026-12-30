package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.message.impl.LogoutFullMessage
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.priv.Punishments
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.service.world.BannedAddresses
import gg.rsmod.game.service.world.BannedMachines
import gg.rsmod.game.service.world.LinkedAccounts
import gg.rsmod.game.service.world.BannedPlayers
import gg.rsmod.net.codec.login.Uid192
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.getCommandArgs
import gg.rsmod.plugins.api.ext.getInteractingOpcode
import gg.rsmod.plugins.api.ext.inputString
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.game.tools.importer.StaffCommandsInterfaceImportTool as Ui

/*
 * Owner 2026-10-16 (decision 7): moderators may kick and mute; bans and jail require admin. The command list and moderator
 * teleports are unchanged. Rules: Moderation.kt (Void Mute/Ban, Novite jail). Player names with a
 * space are typed with an underscore, as in every other command.
 */

fun Plugin.targetName(index: Int = 0): String? = player.getCommandArgs().getOrNull(index)?.replace("_", " ")

/** The online player named by the first argument, or null (the staff member is told). */
fun Plugin.onlineTarget(usage: String): Player? {
    val name = targetName() ?: run {
        player.message("Usage: $usage")
        return null
    }
    val target = world.getPlayerForName(name)
    if (target == null) player.message("$name is not online.")
    return target
}

fun Plugin.mayPunish(target: Player): Boolean {
    if (Moderation.mayPunish(player, target)) return true
    player.message("You can't punish ${target.username}.")
    return false
}

fun kickNow(target: Player) {
    target.requestLogout()
    target.write(LogoutFullMessage())
    target.channelClose()
}

// ---- the command list -------------------------------------------------------------------------------------------------

// Owner 2026-10-10: "::mod" opens it ("maak er mod van"); ::commands / ::cmds stay as aliases.
listOf("mod", "commands", "cmds").forEach { name ->
    on_command(name, Privilege.MOD_POWER) {
        // A fresh ::mod starts on Players (A17); "::mod tele" searches every command at once.
        val search = player.getCommandArgs().joinToString(" ")
        StaffCommands.open(player, search, 0)
    }
}

on_button(interfaceId = StaffCommands.INTERFACE_ID, component = Ui.SEARCH) {
    player.queue {
        val text = inputString("Search the commands (name or what it does):")
        StaffCommands.open(player, text)
    }
}

on_button(interfaceId = StaffCommands.INTERFACE_ID, component = Ui.CLEAR) {
    StaffCommands.open(player, "", 0)
}

Ui.TABS.forEachIndexed { index, id ->
    on_button(interfaceId = StaffCommands.INTERFACE_ID, component = id) {
        // A17: a tab shows its own category again, so a click also ends a search.
        StaffCommands.open(player, "", index)
    }
}

on_button(interfaceId = StaffCommands.INTERFACE_ID, component = gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE) {
    player.closeInterface(StaffCommands.INTERFACE_ID)
}

(0 until Ui.ROWS).forEach { r ->
    on_button(interfaceId = StaffCommands.INTERFACE_ID, component = Ui.row(r)) {
        when (player.getInteractingOpcode()) {
            StaffCommands.OPCODE_INFO -> StaffCommands.show(player, r)
            else -> StaffCommands.run(player, r)
        }
    }
}

// Owner 2026-10-10: the owner's gear presets (GearPresets), one command each; in the list through Search (A17, VRAGEN 17 = A).
GearPresets.ALL.forEach { preset ->
    on_command(preset.command, Privilege.OWNER_POWER) {
        GearPresets.apply(player, preset)
    }
}

// Owner 2026-11-04 ('je bent dood want je bot prayt niet'): boss tests on the team test accounts died between two restores.
// ::god toggles "take no damage" - only for the team test accounts (TeamAccountPresets), never for a real account.
on_command("god", Privilege.OWNER_POWER) {
    // Owner 05-12 'god commando ... maak em snel werkend': also the owner's own accounts (photos/fights on live).
    // Audit 30-12: every bot of the test server too ("god as teamtestq1: handled=true" did nothing and the bot died in the test).
    val testBot = System.getProperty("rsps.testServer") == "true" && player.username.startsWith("teamtest", ignoreCase = true)
    if (!testBot && TeamAccountPresets.forName(player.username) == null && player.username.lowercase() !in setOf("anudd", "anudd2", "anudd22")) {
        player.message("::god is only for the team test accounts and the owner.")
        return@on_command
    }
    // RUNELITE-PLUGINS-12 (rb 05-12): '::god on' / '::god off' set it outright, so a test scenario is the same every run; no
    // argument still toggles.
    val want = when (player.getCommandArgs().firstOrNull()?.lowercase()) {
        "on" -> true
        "off" -> false
        else -> player.hitModifier == null
    }
    if (want) {
        player.hitModifier = { hit -> hit.hitmarks.forEach { it.damage = 0 } }
        player.message("God mode on: you take no damage (test account).")
    } else {
        player.hitModifier = null
        player.message("God mode off.")
    }
}

// CON99-BUTLER-VERLIES T4 (30-11): a full bank cannot be set up any other way on the test server (800 slots). ::bankfill fills
// every free bank slot with distinct unnoted items (never planks or logs) - only for the team test accounts, like ::god.
// '::bankfill free <n>' leaves n slots free.
on_command("bankfill", Privilege.OWNER_POWER) {
    if (TeamAccountPresets.forName(player.username) == null) {
        player.message("::bankfill is only for the team test accounts.")
        return@on_command
    }
    val args = player.getCommandArgs()
    val keepFree = if (args.getOrNull(0) == "free") args.getOrNull(1)?.toIntOrNull() ?: 0 else 0
    val defs = player.world.definitions
    val skip = setOf(960, 8778, 8780, 8782, 1511, 1521, 6333, 6332) // planks + logs the butler handles
    var id = 1000
    var added = 0
    while (player.bank.freeSlotCount > keepFree && id < 30000) {
        val def = defs.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id)
        id++
        if (def == null || def.name.isBlank() || def.name == "null" || def.noted || def.id in skip) continue
        if (def.placeholderTemplate > 0 || player.bank.getItemCount(def.id) > 0) continue
        if (player.bank.add(def.id, 1, assureFullInsertion = false).hasSucceeded()) added++
    }
    player.message("bankfill: $added items added, ${player.bank.freeSlotCount} bank slots free.")
}

// ---- mute -------------------------------------------------------------------------------------------------------------

on_command("mute", Privilege.MOD_POWER) {
    val target = onlineTarget("::mute <player> <minutes> (0 = permanent)") ?: return@on_command
    if (!mayPunish(target)) return@on_command
    val minutes = player.getCommandArgs().getOrNull(1)?.toIntOrNull() ?: 60
    val until = Punishments.untilMinutes(minutes)
    target.attr[Punishments.MUTED_UNTIL] = until
    target.message("You have been muted ${Punishments.remaining(until)} for breaking a rule.")
    player.message("${target.username} is muted ${Punishments.remaining(until)}.")
    Moderation.log(player, "mute", target.username, if (minutes <= 0) "permanent" else "$minutes min")
}

on_command("unmute", Privilege.MOD_POWER) {
    val target = onlineTarget("::unmute <player>") ?: return@on_command
    target.attr.remove(Punishments.MUTED_UNTIL)
    target.message("You have been unmuted.")
    player.message("${target.username} is unmuted.")
    Moderation.log(player, "unmute", target.username)
}

// ---- AC/12 (17-12): yellmute, ipmute, revoke - Zenyte SanctionCommands.kt:11-17 + SanctionPlayerHandler.kt:56-110 -----------

on_command("yellmute", Privilege.MOD_POWER) {
    val target = onlineTarget("::yellmute <player> <minutes> (0 = permanent)") ?: return@on_command
    if (!mayPunish(target)) return@on_command
    val minutes = player.getCommandArgs().getOrNull(1)?.toIntOrNull() ?: 60
    val until = Punishments.untilMinutes(minutes)
    target.attr[Punishments.YELL_MUTED_UNTIL] = until
    target.message("You have been muted from the global chat ${Punishments.remaining(until)} for breaking a rule.")
    player.message("${target.username} is muted from the global chat ${Punishments.remaining(until)}.")
    Moderation.log(player, "yellmute", target.username, if (minutes <= 0) "permanent" else "$minutes min")
}

on_command("unyellmute", Privilege.MOD_POWER) {
    val target = onlineTarget("::unyellmute <player>") ?: return@on_command
    target.attr.remove(Punishments.YELL_MUTED_UNTIL)
    target.message("You may use the global chat again.")
    player.message("${target.username} may use the global chat again.")
    Moderation.log(player, "unyellmute", target.username)
}

on_command("ipmute", Privilege.MOD_POWER) {
    val args = player.getCommandArgs()
    val argument = args.getOrNull(0)
    if (argument == null) {
        player.message("Usage: ::ipmute <online player or IP> <minutes> (0 = permanent)")
        return@on_command
    }
    val target = world.getPlayerForName(argument.replace('_', ' ')) as? Client
    val address = BannedAddresses.parse(argument) ?: target?.ipAddress
    if (address == null) {
        player.message("Enter an IP address or the name of an online player.")
        return@on_command
    }
    if (world.players.any { it is Client && it.ipAddress == address && !Moderation.mayPunish(player, it) }) {
        player.message("You can't mute this address because it is shared by a protected account.")
        return@on_command
    }
    val minutes = args.getOrNull(1)?.toIntOrNull() ?: 60
    val until = Punishments.untilMinutes(minutes)
    Punishments.mutedAddresses.mute(address, until)
    val ip = address.hostAddress
    world.players.forEach {
        if (it is Client && it.ipAddress == address) it.message("You have been muted ${Punishments.remaining(until)} for breaking a rule.")
    }
    player.message("IP $ip is muted ${Punishments.remaining(until)}.")
    Moderation.log(player, "ipmute", ip, if (minutes <= 0) "permanent" else "$minutes min")
}

on_command("unipmute", Privilege.MOD_POWER) {
    val argument = player.getCommandArgs().singleOrNull()
    val address = argument?.let { BannedAddresses.parse(it) ?: (world.getPlayerForName(it.replace('_', ' ')) as? Client)?.ipAddress }
    if (address == null) {
        player.message("Usage: ::unipmute <IP or online player>")
        return@on_command
    }
    val ip = address.hostAddress
    if (Punishments.mutedAddresses.unmute(address)) {
        player.message("IP $ip is unmuted.")
        Moderation.log(player, "unipmute", ip)
    } else {
        player.message("IP $ip is not muted.")
    }
}

/** Zenyte startSanctionRevoke: pick one of the player's active sanctions from a list and lift it. */
on_command("revoke", Privilege.MOD_POWER) {
    val target = onlineTarget("::revoke <player>") ?: return@on_command
    val now = Punishments.epochSeconds()
    val active = buildList<Pair<String, () -> Unit>> {
        target.attr[Punishments.MUTED_UNTIL]?.takeIf { it > now }?.let { until ->
            add("Mute ${Punishments.remaining(until)}" to { target.attr.remove(Punishments.MUTED_UNTIL); target.message("You have been unmuted.") })
        }
        target.attr[Punishments.YELL_MUTED_UNTIL]?.takeIf { it > now }?.let { until ->
            add("Yell mute ${Punishments.remaining(until)}" to { target.attr.remove(Punishments.YELL_MUTED_UNTIL); target.message("You may use the global chat again.") })
        }
        val address = (target as? Client)?.ipAddress
        Punishments.mutedAddresses.until(address)?.let { until ->
            add("IP mute ${Punishments.remaining(until)}" to { Punishments.mutedAddresses.unmute(address!!); target.message("You have been unmuted.") })
        }
        // Zenyte sanction.eligible(revoker.privilege): jail is an admin punishment here, so only admins lift it.
        if (Privilege.ADMIN_POWER in player.privilege.powers) target.attr[Punishments.JAILED_UNTIL]?.takeIf { it > now }?.let { until ->
            add("Jail ${Punishments.remaining(until)}" to { Moderation.release(target) })
        }
    }
    if (active.isEmpty()) {
        player.message("${target.username} has no active sanctions.")
        return@on_command
    }
    if (!mayPunish(target)) return@on_command
    player.queue {
        val choice = options(*active.map { it.first }.toTypedArray(), title = "Select the punishment to revoke")
        val picked = active.getOrNull(choice - 1) ?: return@queue
        picked.second()
        player.message("Revoked from ${target.username}: ${picked.first}.")
        Moderation.log(player, "revoke", target.username, picked.first)
    }
}

// ---- ban (online or offline, by name) ----------------------------------------------------------------------------------

on_command("ban", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val name = targetName() ?: run {
        player.message("Usage: ::ban <player> <hours> <reason> (0 hours = permanent)")
        return@on_command
    }
    val hours = args.getOrNull(1)?.toIntOrNull() ?: 48
    val reason = args.drop(2).joinToString(" ").ifBlank { "No reason given" }
    val online = world.getPlayerForName(name)
    if (online != null && !mayPunish(online)) return@on_command
    if (online == null) {
        // Review 2026-10-10: an offline account is checked too - no ban for a typo, none for an equal or higher rank.
        val savedRank = Moderation.offlinePrivilegeId(name)
        if (savedRank == null) {
            player.message("There is no account named $name.")
            return@on_command
        }
        if (!Moderation.mayPunishOffline(player, savedRank)) {
            player.message("You can't punish $name.")
            return@on_command
        }
    }
    val until = Punishments.untilHours(hours)
    BannedPlayers.ban(name, until, "${player.username}: $reason")
    online?.let(::kickNow)
    player.message("$name is banned ${Punishments.remaining(until)}${if (online == null) " (offline)" else ""}. Reason: $reason")
    Moderation.log(player, "ban", name, "${if (hours <= 0) "permanent" else "$hours h"} - $reason")
}

on_command("unban", Privilege.ADMIN_POWER) {
    val name = targetName() ?: run {
        player.message("Usage: ::unban <player>")
        return@on_command
    }
    if (BannedPlayers.unban(name)) {
        player.message("$name is unbanned.")
        Moderation.log(player, "unban", name)
    } else {
        player.message("$name is not banned.")
    }
}

// ---- Linked accounts (AC-4) -----------------------------------------------------------------------------------------

val LINKED_SHOWN = 20

/** Names and what they share; the address and PC code themselves stay in the server files. */
on_command("linked", Privilege.MOD_POWER) {
    val name = player.getCommandArgs().joinToString(" ").replace('_', ' ').trim()
    if (name.isEmpty()) {
        player.message("Usage: ::linked <player>")
        return@on_command
    }
    // A higher rank's accounts are not shown to a lower one.
    fun outranks(account: String): Boolean = (Moderation.offlinePrivilegeId(account) ?: 0) > player.privilege.id
    if (!LinkedAccounts.world.isKnown(name) || outranks(name)) {
        player.message("No login is recorded for $name.")
        return@on_command
    }
    Moderation.log(player, "linked", name)
    val links = LinkedAccounts.world.of(name).filterNot { outranks(it.name) }
    player.message(
        if (links.isEmpty()) "$name shares no IP address or PC with another account." else "Accounts linked to $name: ${links.size}.",
    )
    if (LinkedAccounts.world.usedVpn(name)) player.message("$name has logged in through a VPN.")
    links.take(LINKED_SHOWN).forEach { link ->
        val address = if (link.onlyVpn) "same VPN address" else if (link.sameIp) "same IP address" else null
        val shared = listOfNotNull(address, if (link.samePc) "same PC" else null).joinToString(" and ")
        val online = if (world.getPlayerForName(link.name) != null) " (online)" else ""
        player.message("<col=ff981f>${link.name}</col>$online: $shared")
    }
    if (links.size > LINKED_SHOWN) player.message("...and ${links.size - LINKED_SHOWN} more.")
}

// ---- IP ban (Novite: use the target's connected address; no offline save lookup) -------------------------------------

on_command("ipban", Privilege.ADMIN_POWER) {
    val argument = player.getCommandArgs().singleOrNull()
    if (argument == null) {
        player.message("Usage: ::ipban <online player or IP>")
        return@on_command
    }
    val target = world.getPlayerForName(argument.replace('_', ' ')) as? Client
    val address = BannedAddresses.parse(argument) ?: target?.ipAddress
    if (address == null) {
        player.message("Enter an IP address or the name of an online player.")
        return@on_command
    }
    if (world.players.any { it is Client && it.ipAddress == address && !Moderation.mayPunish(player, it) }) {
        player.message("You can't ban this address because it is shared by a protected account.")
        return@on_command
    }
    val ip = address.hostAddress
    val added = BannedAddresses.world.ban(address)
    if (added) Moderation.log(player, "ipban", ip)
    world.players.forEach { if (it is Client && it.ipAddress == address) kickNow(it) }
    player.message(if (added) "IP $ip is banned." else "IP $ip is already banned.")
}

on_command("unipban", Privilege.ADMIN_POWER) {
    val address = player.getCommandArgs().singleOrNull()?.let { BannedAddresses.parse(it) }
    if (address == null) {
        player.message("Usage: ::unipban <IP address>")
        return@on_command
    }
    val ip = address.hostAddress
    if (BannedAddresses.world.unban(address)) {
        player.message("IP $ip is unbanned.")
        Moderation.log(player, "unipban", ip)
    } else {
        player.message("IP $ip is not banned.")
    }
}

on_command("pcban", Privilege.ADMIN_POWER) {
    val argument = player.getCommandArgs().singleOrNull()
    if (argument == null) {
        player.message("Usage: ::pcban <online player or PC code>")
        return@on_command
    }
    val target = world.getPlayerForName(argument.replace('_', ' ')) as? Client
    val uid = Uid192.parse(argument) ?: target?.uuid?.let(Uid192::parse)
    if (uid == null) {
        player.message("Enter a PC code or the name of an online player with a known PC code.")
        return@on_command
    }
    val connected = world.players.entries.filterIsInstance<Client>().filter { it.uuid == uid }
    if (connected.any { !Moderation.mayPunish(player, it) }) {
        player.message("You can't ban this PC code because it is shared by a protected account.")
        return@on_command
    }
    val added = BannedMachines.world.ban(uid)
    if (added) Moderation.log(player, "pcban", uid)
    connected.forEach { kickNow(it) }
    player.message(if (added) "PC code $uid is banned." else "PC code $uid is already banned.")
}

on_command("unpcban", Privilege.ADMIN_POWER) {
    val uid = player.getCommandArgs().singleOrNull()?.let(Uid192::parse)
    if (uid == null) {
        player.message("Usage: ::unpcban <PC code>")
        return@on_command
    }
    if (BannedMachines.world.unban(uid)) {
        player.message("PC code $uid is unbanned.")
        Moderation.log(player, "unpcban", uid)
    } else {
        player.message("PC code $uid is not banned.")
    }
}

// ---- jail (Novite JailCommand / JailControler) ------------------------------------------------------------------------

on_command("jail", Privilege.ADMIN_POWER) {
    val target = onlineTarget("::jail <player> <hours> (0 = until ::unjail)") ?: return@on_command
    if (!mayPunish(target)) return@on_command
    val hours = player.getCommandArgs().getOrNull(1)?.toIntOrNull() ?: 1
    val until = Punishments.untilHours(hours)
    Moderation.jail(target, until)
    target.message("You have been jailed ${Punishments.remaining(until)}!")
    player.message("You have jailed ${target.username} ${Punishments.remaining(until)}.")
    Moderation.log(player, "jail", target.username, if (hours <= 0) "until unjail" else "$hours h")
}

on_command("unjail", Privilege.ADMIN_POWER) {
    val target = onlineTarget("::unjail <player>") ?: return@on_command
    if (!Punishments.isJailed(target)) {
        player.message("${target.username} is not jailed.")
        return@on_command
    }
    Moderation.release(target)
    player.message("${target.username} is released from jail.")
    Moderation.log(player, "unjail", target.username)
}

on_timer(Moderation.JAIL_TIMER) { Moderation.check(player) }

on_login {
    if (player.attr.has(Punishments.JAILED_UNTIL)) Moderation.check(player)
}

// Novite JailControler.sendDeath: a jailed player who dies is put back in a cell.
on_player_death {
    if (Punishments.isJailed(player)) player.moveTo(Moderation.jailTile(player))
}

// Novite JailControler.processMagicTeleport / processItemTeleport: no teleport of any kind.
gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.register { p, action ->
    if (action == gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.TELEPORT && Punishments.isJailed(p)) Moderation.JAILED_MESSAGE else null
}

on_world_init {
    // Novite JailControler.processObjectClick1: no object (doors included) while jailed.
    world.plugins.bindObjectOverride { p, _, _ ->
        if (!Punishments.isJailed(p) || p.privilege.powers.contains(Privilege.MOD_POWER)) return@bindObjectOverride false
        p.message("You cannot do any activities while being jailed.")
        true
    }
}
