package gg.rsmod.plugins.content.areas.wilderness.bosses

/**
 * N522 (owner 2026-11-04 17:0x): Callisto's Den, Vet'ion's Rest, Hunter's End and the Skeletal Tomb ([WildernessLairs.LAIRS]).
 * The entrances share the lair fee ([WildernessLairs.enter]); Deadman blocks "Peek" like at the spider lairs. The
 * big lairs leave into the Escape Caves (same point within 10 seconds per lair), the small ones back to the surface.
 */

WildernessLairs.LAIRS.forEach { lair ->
    // OSRS ops: "Enter" on the caves and the Memorial, "Jump-Down" on Vet'ion's Crevice (cache 2686 loc defs 47140/47141/46996/46995).
    val enter = if (lair.entrance == WildernessLairs.VETION_REST_ENTRANCE) "jump-down" else "enter"
    on_obj_option(obj = lair.entrance, option = enter) {
        WildernessLairs.enter(player, WildernessLairs.bossTask(lair.name)) { WildernessLairs.crawl(player, lair.arrival) }
    }

    on_obj_option(obj = lair.entrance, option = "peek") {
        player.message(WildernessLairs.DEADMAN_PEEK_MESSAGE)
    }

    on_obj_option(obj = lair.entrance, option = "check-fee") {
        player.queue { itemMessageBox(WildernessLairs.checkFeeText(player), item = gg.rsmod.plugins.api.cfg.Items.COINS_995, amountOrZoom = 100) }
    }
}

// The exits: one loc type serves two lairs each, told apart by its tile.
listOf(WildernessLairs.DEN_EXIT, WildernessLairs.REST_EXIT).forEach { id ->
    on_obj_option(obj = id, option = "exit") {
        val lair = WildernessLairs.lairByExit(id, player.getInteractingGameObj().tile) ?: return@on_obj_option
        val dest =
            lair.surfaceExit
                ?: WildernessLairs.lairExitPoint(lair.entrance, world.currentCycle) { world.random(WildernessLairs.LAIR_EXIT_POINTS.size - 1) }
        WildernessLairs.crawl(player, dest)
    }
}

// Jagex 25 March 2026 supersedes the older Wiki logout rule. Ordinary exits still lead underground.
on_npc_completed { killer, npc -> WildernessLairs.onCompletedKill(killer, npc.id) }

on_logout {
    WildernessLairs.logoutExit(player.tile, world.currentCycle) { world.random(WildernessLairs.ESCAPE_ROUTES.size - 1) }?.let { player.moveTo(it) }
}

// Also rescue a saved location from an older build or interrupted shutdown, using the same six-lair rule.
on_login {
    WildernessLairs.logoutExit(player.tile, world.currentCycle) { world.random(WildernessLairs.ESCAPE_ROUTES.size - 1) }?.let { player.moveTo(it) }
}
