package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.model.Tile

/**
 * Thieving doors: locked from the outside, free from the inside. The object ids are the curated list of 2009scape's
 * `content/global/skill/thieving/PickableDoorHandler.java`; the same ids stand in dozens of other places that are no thieving doors, so only the
 * tiles of [PickLock.DOORS] are handled here and everywhere else the general door mechanism (`doors.plugin.kts`) skips them as before.
 * Levels, chances, traps and which side is free: OSRS Wiki, see [PickLock]. Until 31-12-2026 every door had one chance and was locked on both sides.
 */
/** Failed attempts at the door on this tile (the locks of the two jails get easier every time). */
val LOCK_FAILS = gg.rsmod.game.model.attr.AttributeKey<Pair<Tile, Int>>()

/** 2009scape's `PickableDoorHandler.DOORS`: ids that carry `Pick-lock` somewhere in this cache. */
val PICKABLE_DOOR_IDS =
    intArrayOf(
        42028, 2550, 2551, 2554, 2555, 2556, 2557, 2558, 2559, 5501, 7246, 9565,
        13314, 13317, 13320, 13323, 13326, 13344, 13345, 13346, 13347, 13348, 13349,
        15759, 34005, 34805, 34806, 34812,
    )

fun attemptPickableDoor(player: Player) {
    val obj = player.getInteractingGameObj()
    val site = PickLock.doorAt(obj.tile) ?: return
    val free = site.inside?.invoke(player.tile) == true
    if (!free && player.skills.getCurrentLevel(Skills.THIEVING) < site.level) {
        player.message("You need a Thieving level of ${site.level} to pick this lock.")
        return
    }
    if (!free && site.requiresLockpick && !player.inventory.contains(Items.LOCKPICK)) {
        player.message("You need a lockpick in order to pick this lock.")
        return
    }
    player.queue {
        // Clicked from the tile beside the door (reach allows that): step in front of it first instead of "The door is blocked" (26-12).
        if (gg.rsmod.plugins.content.mechanics.doors.DoorCrossing.destination(player.tile, obj) == null) {
            gg.rsmod.plugins.content.mechanics.doors.DoorCrossing.nearSide(player.tile, obj)?.let { player.walkTo(this, it) }
            var waited = 0
            while (player.movementQueue.hasDestination() && waited++ < 10) wait(1)
        }
        // One shared crossing rule for every door script (DoorCrossing, owner priority #1 2026-10-03).
        if (gg.rsmod.plugins.content.mechanics.doors.DoorCrossing.destination(player.tile, obj) == null) {
            player.message("The door is blocked.")
            return@queue
        }
        if (free) {
            player.filterableMessage("The door is already unlocked.")
            player.lock = LockState.FULL
            gg.rsmod.plugins.content.mechanics.doors.DoorCrossing.cross(this, player, obj)
            player.lock = LockState.NONE
            return@queue
        }
        player.message("You attempt to pick the lock.")
        wait(2)
        val level = gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.THIEVING)
        val trap = site.trap
        if (trap != null && !trap.avoided(level, player.world.random(255))) {
            val damage = trap.damage(player.getCurrentLifepoints(), player.getMaximumLifepoints())
            player.message("You have activated a trap on the lock.")
            if (damage > 0) player.hit(damage, HitType.REGULAR_HIT)
            return@queue
        }
        val failed = player.attr[LOCK_FAILS]?.takeIf { it.first.sameAs(site.tile) }?.second ?: 0
        val lock = if (player.inventory.contains(Items.LOCKPICK)) site.withLockpick else site.lock
        if (player.world.random(255) >= lock.chance(level, failed)) {
            player.attr[LOCK_FAILS] = site.tile to failed + 1
            player.message("You fail to pick the lock.")
            if (site.failXp > 0.0) player.addXp(Skills.THIEVING, site.failXp)
            return@queue
        }
        player.attr.remove(LOCK_FAILS)
        player.message("You manage to pick the lock.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "picklock:${site.tile.x},${site.tile.z}") // DIARIES-OSRS Ardougne (Yanille dungeon basement, West Ardougne door)
        player.addXp(Skills.THIEVING, site.xp, checkBrawlingGloves = true)
        player.lock = LockState.FULL
        gg.rsmod.plugins.content.mechanics.doors.DoorCrossing.cross(this, player, obj)
        player.lock = LockState.NONE
    }
}

on_world_init {
    PICKABLE_DOOR_IDS.forEach { id ->
        if (if_obj_has_option(id, "open")) {
            on_obj_option(id, "open") { attemptPickableDoor(player) }
        } else {
            logger.info("Pickable doors: object {} has no 'Open' option in this cache; skipped.", id)
        }
        if (if_obj_has_option(id, "pick-lock")) {
            on_obj_option(id, "pick-lock") { attemptPickableDoor(player) }
        }
    }
    // The cell door of the Port Sarim jail: 'Open' was handled, 'Pick-lock' did nothing.
    on_obj_option(Objs.CELL_DOOR_40186, "pick-lock") { attemptPickableDoor(player) }
}
