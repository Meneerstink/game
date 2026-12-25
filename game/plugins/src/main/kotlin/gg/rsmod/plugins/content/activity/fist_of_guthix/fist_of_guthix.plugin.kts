package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.plugins.content.mechanics.death.SafeDeath
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions

// Fist of Guthix (RuneScape Wiki; donors darkanrs and Void-634). Rules in FistOfGuthix.kt, the match in FogMatch.kt.

val FOG_TICK = TimerKey()

on_world_init {
    world.timers[FOG_TICK] = 1
    SafeDeath.register { FistOfGuthix.isPlaying(it) }
    ActivityRestrictions.register(FistOfGuthix::activityRefusal)
}

on_timer(FOG_TICK) {
    world.timers[FOG_TICK] = 1
    FogQueue.tick(world)
}

on_login {
    // After a crash the supplies were still in the pack; nobody comes back into the waiting room or the arena.
    FogQueue.forget(player)
    FogMatch.cleanUp(player)
    if (FogArena.inWaitingRoom(player.tile) || FogArena.inArena(player.tile)) player.moveTo(FogArena.LOBBY_RETURN)
}

on_logout {
    if (FogQueue.isWaiting(player)) FogQueue.leave(player, move = true)
    FistOfGuthix.matchOf(player)?.forfeit(player)
}

on_player_death { FistOfGuthix.matchOf(player)?.died(player) }

// ---- the cave ----

/** Through a portal or tunnel: a moment, then the other side. */
fun walkThrough(player: Player, after: () -> Unit) {
    player.lockingQueue {
        wait(1)
        after()
    }
}

on_obj_option(20608, "Enter") { walkThrough(player) { player.moveTo(FogArena.LOBBY_ARRIVAL) } }

on_obj_option(30203, "Exit") { walkThrough(player) { player.moveTo(FogArena.GROTTO_RETURN) } }

on_obj_option(30224, "Go-through") {
    if (FogArena.inWaitingRoom(player.tile)) {
        walkThrough(player) { FogQueue.leave(player, move = true) }
        return@on_obj_option
    }
    if (player.attr[FogTalk.PLACE_EXPLAINED] != true) {
        player.queue { with(FogGetorix) { stopAtPassageway() } }
        return@on_obj_option
    }
    val refusal = FogQueue.entryRefusal(player)
    if (refusal != null) {
        player.queue { messageBox(refusal) }
        return@on_obj_option
    }
    walkThrough(player) { FogQueue.enter(player) }
}

on_obj_option(30205, "Look-at") { FogResults.openScoreboard(player) }

// ---- the arena ----

on_obj_option(30143, "Take-stone") { FistOfGuthix.matchOf(player)?.takeStone(player) }

on_obj_option(30141, "Pass") { FistOfGuthix.matchOf(player)?.passBarrier(player, player.getInteractingGameObj()) }

on_obj_option(30146, "Enter") { FistOfGuthix.matchOf(player)?.usePortal(player) }

listOf(30144, 30145).forEach { tunnel ->
    on_obj_option(tunnel, "Exit-through") {
        val match = FistOfGuthix.matchOf(player) ?: return@on_obj_option
        player.queue {
            if (options("Yes, forfeit the match.", "No, keep fighting.", title = "Leave the arena?") == 1) match.forfeit(player)
        }
    }
}

on_item_option(FistOfGuthix.BANDAGES, "Heal") {
    if (!FistOfGuthix.isPlaying(player)) {
        player.message("You can only use these bandages in the arena.")
        return@on_item_option
    }
    if (player.timers.has(FOOD_DELAY)) return@on_item_option
    if (!player.inventory.remove(FistOfGuthix.BANDAGES).hasSucceeded()) return@on_item_option
    player.timers[FOOD_DELAY] = 3
    player.animate(829)
    player.heal(FistOfGuthix.bandageHeal(player.getMaximumLifepoints()))
    player.message("You apply the bandages.")
}

on_item_option(FistOfGuthix.TELE_ORB, "Teleport") {
    val match = FistOfGuthix.matchOf(player)
    if (match == null) player.message("The tele-orb only works inside the arena.") else match.useOrb(player)
}

FistOfGuthix.MATCH_ITEMS.forEach { item ->
    can_drop_item(item) {
        player.message("You can't drop that here.")
        false
    }
}

FistOfGuthix.STONES.forEach { stone ->
    can_equip_item(stone) {
        val allowed = FistOfGuthix.matchOf(player)?.isHunted(player) == true
        if (!allowed) player.message("Only the hunted can wield the stone of power.")
        allowed
    }
}

// ---- the people ----

spawn_npc(npc = 7600, x = 1714, z = 5602, walkRadius = 0, direction = Direction.SOUTH)
spawn_npc(npc = 7601, x = 1697, z = 5605, walkRadius = 0, direction = Direction.SOUTH)
spawn_npc(npc = 7602, x = 1693, z = 5598, walkRadius = 3, direction = Direction.SOUTH)
spawn_npc(npc = 7603, x = 1696, z = 5600, walkRadius = 3, direction = Direction.SOUTH)
spawn_npc(npc = 7604, x = 1699, z = 5599, walkRadius = 3, direction = Direction.SOUTH)
spawn_npc(npc = 7605, x = 1705, z = 5599, walkRadius = 0, direction = Direction.NORTH)

on_npc_option(7600, "Talk-to") { player.queue { with(FogFiara) { talk() } } }
on_npc_option(7601, "Talk-to") { player.queue { with(FogReggie) { talk() } } }
on_npc_option(7602, "Talk-to") { player.queue { with(FogGetorix) { talk() } } }
on_npc_option(7603, "Talk-to") { player.queue { with(FogPontimer) { talk() } } }
on_npc_option(7604, "Talk-to") { player.queue { with(FogAlran) { talk() } } }
on_npc_option(7601, "Trade") { FogRewards.open(player) }

FogReward.RECHARGEABLE.forEach { item ->
    on_item_on_npc(item = item, npc = 7601) {
        val slot = player.getInteractingItemSlot()
        player.queue { with(FogRewards) { handOver(slot, item) } }
    }
}

/** The opcodes of the first to fifth option of a button. */
val SHOP_OPTIONS = listOf(61, 64, 4, 52, 81)

FogReward.values().forEach { reward ->
    on_button(FogRewards.SHOP, reward.button) {
        // Gloves have Value, Buy 1 and Information only.
        when (SHOP_OPTIONS.indexOf(player.getInteractingOpcode()) + 1) {
            1 -> FogRewards.value(player, reward)
            2 -> FogRewards.buy(player, reward, 1)
            3 -> if (reward.single) FogRewards.information(player, reward) else FogRewards.buy(player, reward, 5)
            4 -> FogRewards.buy(player, reward, 10)
            5 -> FogRewards.information(player, reward)
        }
    }
}

FogGlove.values().forEach { glove ->
    val inspect: Plugin.(Item?) -> Unit = { item -> player.message("Your gloves have ${item?.let { FogGloves.usesLeft(it) } ?: 0} charges left.") }
    on_item_option(glove.item, "Inspect") { inspect(player.inventory[player.getInteractingItemSlot()]) }
    on_equipment_option(glove.item, "Inspect") { inspect(player.equipment[gg.rsmod.plugins.api.EquipmentType.GLOVES.id]) }
}

on_command("fogmin", Privilege.ADMIN_POWER) {
    FogQueue.minimum = player.getCommandArgs().getOrNull(0)?.toIntOrNull()?.coerceIn(2, 16) ?: FogQueue.MINIMUM
    player.message("Fist of Guthix starts with ${FogQueue.minimum} players.")
}
