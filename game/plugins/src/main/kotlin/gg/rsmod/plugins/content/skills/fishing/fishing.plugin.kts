package gg.rsmod.plugins.content.skills.fishing


/*
 * Every (spot npc, tool option) pair that has already been bound. FishingSpot's lists repeat the
 * same npc more than once (e.g. FISHING_SPOT_NET_HARPOON is listed twice) and the same npc can
 * appear under two groups, and the engine refuses a second binding for a npc option - which took
 * the whole server down at boot with "Npc is already bound to a plugin".
 */
val boundSpotOptions = mutableSetOf<Pair<Int, String>>()
val boundSpotTools = mutableSetOf<Pair<Int, Int>>()

FishingSpot.values().forEach { spot ->
    spot.objectIds.forEach { spotId ->
        /*
         * FishingSpot groups spot npcs by the tools they normally offer, but a few npcs in this
         * cache carry only part of their group's options - npc 233 has [Bait] and no "Net", for
         * example. on_npc_option throws on an option the npc does not have, which is the other way
         * this used to take the server down, so an unsupported pair is skipped instead.
         */
        val options = world.definitions.get(NpcDef::class.java, spotId).options
        spot.tools.forEach { tool ->
            if (options.none { it?.lowercase() == tool.option.lowercase() }) {
                return@forEach
            }
            if (!boundSpotOptions.add(spotId to tool.option.lowercase())) {
                return@forEach
            }
            // Point 52: using the tool itself on the spot fishes too (OpenRune scripts/Fishing.kt).
            val toolId = tool.id
            if (toolId != null && boundSpotTools.add(spotId to toolId)) {
                on_item_on_npc(item = toolId, npc = spotId) {
                    val fishingSpot = player.getInteractingNpc()
                    player.queue { Fishing.fish(this, fishingSpot, tool) }
                }
            }
            on_npc_option(spotId, tool.option) {
                val fishingSpot = player.getInteractingNpc()
                player.queue {
                    var attempts = 0
                    while (player.tile.getDistance(fishingSpot.tile) > 1) {
                        if (attempts++ >= 10) {
                            player.message(Entity.YOU_CANT_REACH_THAT)
                            return@queue
                        }
                        wait(1)
                    }
                    Fishing.fish(this, fishingSpot, tool)
                }
            }
        }
    }
}

/*
 * Point 50: the spots move (FishingSpotRotation). A player fishing at a spot that left simply stops: Fishing.canFish
 * checks every round that the spot is still next to them.
 */
val SPOT_MOVE_TIMER = gg.rsmod.game.model.timer.TimerKey()
val allSpotIds = FishingSpot.values().flatMap { it.objectIds }.toSet()

on_global_npc_spawn {
    if (npc.id in allSpotIds && FishingSpotRotation.areaOf(npc.tile) != null) {
        npc.timers[SPOT_MOVE_TIMER] = FishingSpotRotation.delay()
    }
}

on_timer(SPOT_MOVE_TIMER) {
    val spot = npc
    val next = FishingSpotRotation.next(spot.tile) { tile -> world.npcs.any { it.tile == tile && it.id in allSpotIds } }
    if (next != null) {
        spot.teleportNpc(next)
    }
    spot.timers[SPOT_MOVE_TIMER] = FishingSpotRotation.delay()
}
