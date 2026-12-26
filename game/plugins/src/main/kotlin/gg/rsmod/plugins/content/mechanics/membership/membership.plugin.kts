package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.priv.Privilege

/*
 * TIERS-2612 (owner 2026-12-26): what the webshop sells, handed out by staff until it has a checkout. The player must be online.
 *   ::givemember <name>            ::givelegendary <name> <months>            ::givestarter <name>
 */

on_login { Membership.onLogin(player) }

world.socialHooks.memberCrown = { p -> Membership.crown(p) }

on_command("givemember", Privilege.ADMIN_POWER) {
    val target = world.getPlayerForName(player.getCommandArgs().joinToString(" "))
    if (target == null) {
        player.message("Usage: ::givemember <name> (the player must be online).")
        return@on_command
    }
    player.message(if (Membership.giveMember(target)) "${target.username} is now a 78 Member." else "${target.username} already is a 78 Member.")
}

on_command("givelegendary", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val months = args.lastOrNull()?.toIntOrNull()
    val target = if (args.size < 2) null else world.getPlayerForName(args.dropLast(1).joinToString(" "))
    if (target == null || months == null || !Membership.giveLegendary(target, months)) {
        player.message("Usage: ::givelegendary <name> <months, 1-${Membership.MAX_MONTHS}> (the player must be online).")
        return@on_command
    }
    player.message("${target.username} is 78 Legendary until ${Membership.endDate(target)}.")
}

on_command("givestarter", Privilege.ADMIN_POWER) {
    val target = world.getPlayerForName(player.getCommandArgs().joinToString(" "))
    if (target == null) {
        player.message("Usage: ::givestarter <name> (the player must be online).")
        return@on_command
    }
    player.message(if (Membership.giveStarterPack(target)) "${target.username} got the Starter Pack." else "${target.username} already had the Starter Pack.")
}
