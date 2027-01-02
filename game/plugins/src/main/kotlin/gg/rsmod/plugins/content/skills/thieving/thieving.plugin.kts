package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.Blackjacking
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.Pickpocketing
import gg.rsmod.plugins.content.skills.thieving.stalls.StallTarget
import gg.rsmod.plugins.content.skills.thieving.stalls.Stalls

PickpocketTarget.values().forEach { target ->
    DropTableFactory.register(target.drops, *target.objectIds.toIntArray(), type = DropTableType.PICKPOCKET)
    target.objectIds.forEach { targetId ->
        // Some ids in a target's list have no "Pickpocket" option in this cache (e.g. H.A.M. guards
        // 1710-1712, Menaphite thug 1904, monkey knife fighters 13195/13213 only carry Talk-to/Attack).
        // Binding those would abort the whole plugin scan at boot, so bind only where the option exists.
        // The Digsite workmen carry the same thing under another name.
        val option = listOf("pickpocket", "steal-from").firstOrNull { if_npc_has_option(targetId, it) }
        if (option == null) {
            logger.warn("Pickpocket target {} npc {} has no Pickpocket option in the cache - skipped.", target.name, targetId)
            return@forEach
        }
        on_npc_option(targetId, option) {
            val npc = player.getInteractingNpc()
            player.queue {
                Pickpocketing.pickpocket(this, npc, target)
            }
        }
    }
}

// AUDIT-2612: the blackjack in Pollnivneach, see [Blackjacking].
Blackjacking.VICTIMS.forEach { (id, target) ->
    on_npc_option(id, "knock-out") {
        val npc = player.getInteractingNpc()
        player.queue { Blackjacking.knockOut(this, npc, target) }
    }
    on_npc_option(id, "lure") { Blackjacking.lure(player, player.getInteractingNpc(), target) }
}

// OSRS-GEBIED-WERKING-2412: the townspeople of an imported OSRS map (Great Kourend: about 220 of them) answer like their 667 twins.
(PickpocketTarget.FIRST_IMPORTED until world.definitions.getCount(NpcDef::class.java)).forEach { id ->
    val def = world.definitions.getNullable(NpcDef::class.java, id) ?: return@forEach
    val slot = def.options.indexOfFirst { it.equals("pickpocket", ignoreCase = true) } + 1
    val target = PickpocketTarget.imported(def.name) ?: return@forEach
    if (slot == 0 || slot in world.plugins.boundNpcOptions(id)) return@forEach
    DropTableFactory.register(target.drops, id, type = DropTableType.PICKPOCKET)
    on_npc_option(id, "pickpocket") {
        val npc = player.getInteractingNpc()
        player.queue { Pickpocketing.pickpocket(this, npc, target) }
    }
}

StallTarget.values().filter { it != StallTarget.WallSafe }.forEach { target ->
    DropTableFactory.register(target.drops, *target.fullAndEmptyObjectIds.keys.toIntArray(), type = DropTableType.STALL)
    target.fullAndEmptyObjectIds.keys.forEach { targetId ->
        val option =
            if (if_obj_has_option(targetId, "steal-from")) {
                "steal-from"
            } else {
                "steal from"
            }
        on_obj_option(targetId, option) {
            val obj = player.getInteractingGameObj()
            player.queue {
                Stalls.stealFromStall(this, obj, target)
            }
        }
    }
}

on_obj_option(obj = Objs.WALL_SAFE, option = "crack") {
    // Find the target wall safe in the list of stall targets
    val target = StallTarget.values().first { it == StallTarget.WallSafe }

    // Register the drop table for the wall safe object
    DropTableFactory.register(target.drops, *target.fullAndEmptyObjectIds.keys.toIntArray(), type = DropTableType.STALL)

    // Check if the player has the required thieving level to crack the safe
    if (player.skills.getCurrentLevel(Skills.THIEVING) < target.level) {
        // Notify the player that they need level 50 thieving to crack the safe
        player.message("You need to be a level 50 thief to crack this safe.")
        return@on_obj_option
    }

    // Check if the player has enough inventory space
    if (!player.inventory.hasSpace) {
        // Notify the player that they do not have enough inventory space
        player.message("Not enough inventory space.")
        return@on_obj_option
    }

    // Notify the player that they have started cracking the safe
    player.filterableMessage("You start cracking the safe.")

    // Queue the actions for cracking the safe
    player.queue {
        // OSRS Wiki "Wall safe (lobby)": 8 to 160 out of 256, 16 to 192 with a stethoscope in the inventory. Half of the misses is a trap, after the
        // other half the next attempt follows by itself every 4 ticks.
        val safe = player.getInteractingGameObj()
        val listening = player.inventory.contains(Items.STETHOSCOPE)
        val low = if (listening) 16 else target.lowChance
        val high = if (listening) 192 else target.highChance
        var success: Boolean
        do {
            success = interpolate(low, high, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.THIEVING)) > world.random(255)

            // Play the safe-cracking animation
            player.animate(Anims.CRACKING_SAFE)
            wait(4)
            if (!world.isSpawned(safe)) return@queue // somebody else emptied it meanwhile
        } while (!success && world.random(1) == 0)

        // Check if the safe-cracking attempt was unsuccessful
        if (!success) {
            // Notify the player that they have triggered a trap
            player.filterableMessage("You slip and trigger a trap!")

            // Play the trap triggering animation
            player.animate(Anims.HURT_BY_TRAP)

            // Apply damage to the player
            // OSRS Wiki (Rogues' Den wall safe): the trap deals 2 to 6 damage. Was 20..60 - x10 life points (ROOT_CAUSES #72).
            player.hit(world.random(2..6), type = HitType.REGULAR_HIT)
            wait(1)

            // Reset the player's animation
            player.animate(Anims.RESET)

            // Interrupt the player's queued actions
            player.interruptQueues()
        } else {
            // Handle the success scenario, including giving the player the loot from the safe
            Stalls.handleSuccess(player, safe, target)
        }
    }
}

// OSRS Wiki "Clothes stall" (Keldagrim Palace): the one stall there that cannot be robbed.
on_obj_option(obj = Objs.CLOTHES_STALL, option = "steal-from") {
    player.message("You don't really see anything you'd want to steal from this stall.")
}
