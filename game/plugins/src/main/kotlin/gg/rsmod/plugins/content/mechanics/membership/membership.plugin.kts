package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.service.store.PurchaseLedger

/*
 * TIERS-2612 (owner 2026-12-26): what the webshop sells arrives by itself (StoreDelivery). Staff can also hand it out, to a player who
 * is online, and look after the orders:
 *   ::givemember <name>            ::givelegendary <name> <months>            ::givestarter <name>
 *   ::orders [name]   ::moveorder <last 10 characters of the order> <name>   ::storeorder <name> <product> (test server only)
 */

on_world_init { StoreDelivery.install(world) }

on_login {
    Membership.onLogin(player)
    StoreDelivery.deliver(player)
}

on_command("claim") {
    if (StoreDelivery.deliver(player) == 0) player.message("There is nothing from the website waiting for you.")
}

on_command("orders", Privilege.ADMIN_POWER) {
    val name = player.getCommandArgs().joinToString(" ").ifBlank { null }
    val orders = PurchaseLedger.instance?.orders(name).orEmpty()
    player.message("Website orders${name?.let { " of $it" } ?: ""}: ${orders.size}, still to hand out: ${orders.count { it.status == PurchaseLedger.Status.PENDING }}")
    orders.takeLast(10).reversed().forEach { player.message(StoreDelivery.line(it)) }
}

on_command("moveorder", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val order = PurchaseLedger.instance?.orders().orEmpty().singleOrNull { args.size >= 2 && it.id.endsWith(args[0]) }
    val name = args.drop(1).joinToString(" ")
    if (order == null || PurchaseLedger.instance?.move(order.id, name) != true) {
        player.message("Usage: ::moveorder <last 10 characters of a waiting order> <name>.")
        return@on_command
    }
    player.message("Order moved to $name.")
    world.getPlayerForName(name)?.let { StoreDelivery.deliver(it) }
}

on_command("storeorder", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    if (System.getProperty("rsps.testServer") != "true" || args.size < 2) {
        player.message("Usage: ::storeorder <name> <product> (test server only).")
        return@on_command
    }
    val name = args.dropLast(1).joinToString(" ")
    PurchaseLedger.instance?.record("test_${System.nanoTime()}", name, args.last())
    PurchaseLedger.onOrder?.invoke(name)
    player.message("Order for $name: ${args.last()}.")
}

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
