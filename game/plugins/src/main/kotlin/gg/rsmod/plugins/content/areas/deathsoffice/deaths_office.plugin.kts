package gg.rsmod.plugins.content.areas.deathsoffice

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.DEATHS_OFFICE_RETURN_ATTR
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.attr.LAST_ACTIVE_CYCLE_ATTR
import gg.rsmod.game.model.attr.RESPAWN_TILE_ATTR
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.areas.deathsoffice.DeathDialogue.firstDeath
import gg.rsmod.plugins.content.areas.deathsoffice.DeathDialogue.notFinished
import gg.rsmod.plugins.content.areas.deathsoffice.DeathDialogue.talk
import gg.rsmod.plugins.content.mechanics.death.CofferInterface
import gg.rsmod.plugins.content.mechanics.death.DeathExecutor
import gg.rsmod.plugins.content.mechanics.death.DeathsOffice
import gg.rsmod.plugins.content.mechanics.death.GraveInterface
import gg.rsmod.plugins.content.mechanics.death.Gravestone
import gg.rsmod.plugins.content.mechanics.death.GuidePriceValueProvider
import gg.rsmod.plugins.content.mechanics.death.ItemsKeptOnDeath
import gg.rsmod.plugins.content.mechanics.death.OfficeInterface
import gg.rsmod.plugins.content.mechanics.death.SafeDeath
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * Death's Office and the gravestone in the world (OSRS "Death Changes", 25 June 2020; OSRS Wiki "Death's Office", "Grave",
 * "Death (NPC)", "Portal (Death's Office)", "Death's Domain (scenery)"). The screens are in mechanics/death.
 */

// ---- Death in his office ----
spawn_npc(DeathsOfficeArea.DEATH, DeathsOfficeArea.DEATH_TILE.x, DeathsOfficeArea.DEATH_TILE.z, 0, walkRadius = 0, direction = DeathsOfficeArea.DEATH_FACING, static = true)

/*
 * Owner 2026-09-26: Death looks west, towards the portal (the exit). He turns to whoever talks to him; once that player has
 * closed the dialogue or the retrieval screen, or walked off, he turns back to the portal.
 */
val DEATH_TALKER = gg.rsmod.game.model.attr.AttributeKey<java.lang.ref.WeakReference<gg.rsmod.game.model.entity.Player>>()
val DEATH_WATCHING = gg.rsmod.game.model.attr.AttributeKey<Int>()

fun faceExit(death: gg.rsmod.game.model.entity.Npc) {
    death.resetFacePawn()
    // The model looks west at the default (south) orientation - see DeathsOfficeArea.DEATH_FACING.
    death.faceTile(death.tile.transform(0, -20), 2, 2)
}

fun busyWithDeath(player: gg.rsmod.game.model.entity.Player): Boolean =
    (228..245).any { player.isInterfaceVisible(it) } || (1160..1164).any { player.isInterfaceVisible(it) }

fun watchTalker(death: gg.rsmod.game.model.entity.Npc, player: gg.rsmod.game.model.entity.Player) {
    death.attr[DEATH_TALKER] = java.lang.ref.WeakReference(player)
    // One watcher at a time; a watcher that was stopped (queue replaced) is noticed by its age and started again.
    val started = death.attr[DEATH_WATCHING]
    if (started != null && death.world.currentCycle - started < 200) return
    death.attr[DEATH_WATCHING] = death.world.currentCycle
    death.queue {
        wait(2)
        while (true) {
            val talker = death.attr[DEATH_TALKER]?.get()
            if (talker == null || !talker.isOnline || !talker.tile.isWithinRadius(death.tile, 8) || !busyWithDeath(talker)) break
            death.attr[DEATH_WATCHING] = death.world.currentCycle
            wait(2)
        }
        death.attr.remove(DEATH_TALKER)
        death.attr.remove(DEATH_WATCHING)
        faceExit(death)
    }
}

/* Death sits behind his desk: he is spoken to across it (the desk does not block line of sight). */
on_npc_option(npc = DeathsOfficeArea.DEATH, option = "talk-to", lineOfSightDistance = 4) {
    watchTalker(player.getInteractingNpc(), player)
    player.queue { talk() }
}

on_npc_option(npc = DeathsOfficeArea.DEATH, option = "collect", lineOfSightDistance = 4) {
    watchTalker(player.getInteractingNpc(), player)
    player.queue { with(DeathDialogue) { collectAtDeath() } }
}

/* "Viewing Items Kept on Death whilst in the Death's Office will show ... the office being a safe area" - dying here is safe. */
SafeDeath.register { DeathsOfficeArea.inOffice(it.tile) }

/*
 * OSRS Wiki "Player-owned house": "If any player dies within a house (via the combat room or dungeon rooms), they will be
 * teleported to outside the house but will retain all their items" (PlayerDeathAction already respawns an instance death at
 * the instance's exit).
 */
SafeDeath.register { gg.rsmod.plugins.content.areas.poh.PlayerHouse.isSafeTile(it.tile) }

// ---- entrances and the portal ----

/**
 * OSRS (owner 2026-10-09 201554: "als je death room binnen komt net als bij osrs moet de character automatisch naar death toelopen
 * en met hem praten"): on arrival the player walks up to Death and talks to him - exactly the Talk-to click (OpNpc1Handler: the
 * interaction attributes and the shared walk-then-interact action), one tick after the move so it starts from the arrival tile.
 */
fun walkToDeath(player: Player) {
    player.queue(TaskPriority.STANDARD) {
        wait(1)
        val death =
            player.world.npcs.entries.filterNotNull().firstOrNull {
                it.id == DeathsOfficeArea.DEATH && it.tile.height == player.tile.height && it.tile.isWithinRadius(player.tile, 15)
            } ?: return@queue
        player.attr[gg.rsmod.game.model.attr.INTERACTING_OPT_ATTR] = 1
        player.attr[gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR] = java.lang.ref.WeakReference(death)
        player.executePlugin(gg.rsmod.game.action.PawnPathAction.walkPlugin)
    }
}

on_world_init {
    DeathsOfficeArea.ENTRANCES.forEach { entrance ->
        entrance.replaces.forEach { tile ->
            world.getObject(tile, ObjectType.INTERACTABLE)?.let { world.remove(it) }
        }
        world.spawn(DynamicObject(entrance.loc, 10, entrance.rotation, entrance.tile))
    }
}

/**
 * "Enter": the player goes to Death's Office; the portal brings them back to the tile they entered from (OSRS Wiki "Portal
 * (Death's Office)": "It returns the player to a specific tile surrounding the coffin they accessed the area from"). A Death's
 * Domain entrance is a non-magical escape route, so the Deadman countdown applies to it like every other transport - but
 * not in a safe (guarded) zone such as the Grand Exchange, where nobody can be attacked by a player (owner 2026-09-26:
 * "death entrance geeft een timer aan van 7 seconden dit is een safezone en hoort niet").
 */
DeathsOfficeArea.ENTRANCE_LOCS.forEach { loc ->
    on_obj_option(obj = loc, option = "enter") {
        val from = Tile(player.tile)
        val enter = {
            player.attr[DEATHS_OFFICE_RETURN_ATTR] = from.as30BitInteger
            player.moveTo(DeathsOfficeArea.ARRIVAL)
            walkToDeath(player)
        }
        // The displayed tile (zoneTile): mid-transit the player still counts where the move started (ZoneTransitGuardTests).
        if (GuardedZones.contains(player.zoneTile())) {
            enter()
        } else {
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT, enter)
        }
    }
}

on_obj_option(obj = DeathsOfficeArea.PORTAL, option = "use") {
    // INTRO-NIEUW/07-08: a new player who walks out before Death's Delegate finished goes where he would have sent him.
    if (gg.rsmod.plugins.content.newplayer.DeathsDelegate.pending(player)) {
        gg.rsmod.plugins.content.newplayer.DeathsDelegate.sendOn(player)
        // DMM-STARTPLEK-KEUZE: walked out early - still the OSRS start-location menu once he is in Lumbridge.
        if (!gg.rsmod.plugins.content.newplayer.DeathsDelegate.pending(player)) gg.rsmod.plugins.content.newplayer.DmmStartLocation.open(player)
        return@on_obj_option
    }
    if (!DeathDialogue.mayLeave(player)) {
        player.queue { notFinished() }
        return@on_obj_option
    }
    DeathDialogue.leave(player)
    // "... or the player's respawn point on their first death." (Mod Ash, 8 November 2021)
    val back =
        player.attr[DEATHS_OFFICE_RETURN_ATTR]?.let { Tile.from30BitHash(it) }
            ?: player.attr[RESPAWN_TILE_ATTR]?.let { Tile.from30BitHash(it) }
            ?: world.gameContext.home.transform(0, -1)
    player.attr.remove(DEATHS_OFFICE_RETURN_ATTR)
    player.moveTo(back)
}

on_obj_option(obj = DeathsOfficeArea.COFFER, option = "sacrifice") {
    CofferInterface.open(player)
}

// ---- the gravestone ----

val GRAVE_TIMER = TimerKey()

fun startGraveTimer(player: gg.rsmod.game.model.entity.Player) {
    if (Gravestone.exists(player)) player.timers[GRAVE_TIMER] = 1
}

/*
 * One tick of the 15-minute gravestone timer. It stands still while the player is idle for more than 10 seconds, while the
 * gravestone window is open, and in Death's Office (the first-death tutorial holds it: "it will wait until you leave").
 */
on_timer(GRAVE_TIMER) {
    // DOOD-HOUDEN-WENS/14 (owner 06-12 klik 'Timer loopt altijd door'): no pause for idling, the gravestone window or Death's Office
    // any more (was: idle > 10 s, window open, in the office); logged-out time counts at the next login (on_login below).
    val gone = Gravestone.tick(player, active = true)
    if (gone) {
        player.message("<col=ef1020>Your gravestone has collapsed: its items fell to the ground for everyone; untradeable items went to Death's Office.")
        GravestoneWorld.despawn(player)
        if (OfficeInterface.isOpen(player)) OfficeInterface.refresh(player)
    }
    if (Gravestone.exists(player)) {
        player.timers[GRAVE_TIMER] = 1
        // The world map marker's countdown runs on in the client; resynced every 30 s (the timer pauses while idle).
        if (world.currentCycle % 50 == 0) GravestoneWorld.sendMapMarker(player)
    }
}

fun timeLeft(owner: gg.rsmod.game.model.entity.Player): String {
    val seconds = maxOf(1, Gravestone.ticksLeft(owner) * 3 / 5)
    return "${seconds / 60}:${"%02d".format(seconds % 60)}"
}

listOf(DeathsOfficeArea.GRAVE, DeathsOfficeArea.GRAVE_ANGEL).forEach { grave ->
    // Owner 2026-09-26: "Check" tells how long the gravestone has left (the OSRS wording is not documented); on someone
    // else's gravestone the RS 2009 line (2009scape GraveController).
    on_npc_option(npc = grave, option = "check") {
        val npc = player.getInteractingNpc()
        val owner = GravestoneWorld.ownerOf(npc)
        if (owner == null) {
            // DOOD-HOUDEN-WENS/10+14: the gravestone of a logged-out owner keeps standing and its time is visible to everyone.
            val name = GravestoneWorld.ownerName(npc) ?: return@on_npc_option
            val s = maxOf(1, GravestoneWorld.offlineSecondsLeft(npc))
            player.message("This is $name's gravestone. It looks like it'll survive another ${s / 60}:${"%02d".format(s % 60)}.")
            return@on_npc_option
        }
        if (owner === player) {
            player.message("Your gravestone will collapse in ${timeLeft(owner)}.")
        } else {
            player.message("This is ${owner.username}'s gravestone. It looks like it'll survive another ${timeLeft(owner)}.")
        }
    }
    // "can be accessed from a distance of up to 7 tiles away, provided the player has line-of-sight"; only the owner.
    on_npc_option(npc = grave, option = "loot", lineOfSightDistance = 7) {
        if (GravestoneWorld.ownerOf(player.getInteractingNpc()) !== player) {
            player.message("This isn't your gravestone.")
            return@on_npc_option
        }
        GraveInterface.open(player)
    }
    // Owner 2026-09-26: Bless and Repair like RS 2009 (2009scape GraveController): once each per gravestone.
    on_npc_option(npc = grave, option = "bless") {
        val owner = GravestoneWorld.ownerOf(player.getInteractingNpc())
        if (owner == null) {
            player.message("The owner of this gravestone is not here.")
            return@on_npc_option
        }
        when (val outcome = Gravestone.bless(player, owner)) {
            Gravestone.PrayOutcome.OwnGrave -> player.message("The gods don't seem to approve of people attempting to bless their own gravestones.")
            Gravestone.PrayOutcome.AlreadyDone -> player.message("This grave has already been blessed.")
            is Gravestone.PrayOutcome.LevelTooLow -> player.message("You need a Prayer level of ${outcome.level} to bless a grave.")
            Gravestone.PrayOutcome.NoPrayerPoints -> player.message("You do not have enough prayer points to do that.")
            is Gravestone.PrayOutcome.Done -> {
                player.animate(Anims.ALTAR_PRAY)
                player.playSound(Sfx.PRAYER_RECHARGE)
                player.message("You bless the gravestone. It will last another ${outcome.minutes} minutes.")
                owner.message("<col=ff0000>Your grave has been blessed.</col>")
            }
        }
    }
    on_npc_option(npc = grave, option = "repair") {
        val owner = GravestoneWorld.ownerOf(player.getInteractingNpc())
        if (owner == null) {
            player.message("The owner of this gravestone is not here.")
            return@on_npc_option
        }
        when (val outcome = Gravestone.repair(player, owner)) {
            Gravestone.PrayOutcome.AlreadyDone -> player.message("This grave has already been repaired.")
            is Gravestone.PrayOutcome.LevelTooLow -> player.message("You need a Prayer level of ${outcome.level} to repair a grave.")
            Gravestone.PrayOutcome.NoPrayerPoints -> player.message("You do not have enough prayer points to do that.")
            is Gravestone.PrayOutcome.Done -> {
                player.animate(Anims.ALTAR_PRAY)
                player.playSound(Sfx.PRAYER_RECHARGE)
                player.message("You repair the gravestone. It will last another ${outcome.minutes} minutes.")
                if (owner !== player) owner.message("<col=ff0000>Your grave has been repaired.</col>")
            }
            Gravestone.PrayOutcome.OwnGrave -> {}
        }
    }
}

// Owner 2026-09-26: every respawn point Death sells must be a standable tile in a Deadman safe zone (RespawnPoints).
on_world_init {
    // Never allowed to stop the boot: on any error no point is offered and everyone respawns at the Grand Exchange.
    runCatching { RespawnPoints.verify(world) }.onSuccess { lines -> lines.forEach { println(it) } }
        .onFailure { println("respawn_verify: FAILED ($it) - only the Grand Exchange respawn is offered") }
}

on_login {
    // Perdu's Lost Property: an item seen with the player counts as earned (OSRS: "only has to be unlocked once").
    gg.rsmod.plugins.content.mechanics.death.PerduLostProperty.observe(player)
    DeathsOffice.migrateLegacy(player)
    RespawnPoints.sanitize(player)
    if (Gravestone.exists(player) && player.gravestone.isEmpty) Gravestone.clear(player)
    // DOOD-HOUDEN-WENS/14: the logged-out time counts; a gravestone that ran out meanwhile drops its items now, at its own tile.
    // Only the stamp of a real logout with a gravestone counts (a crash leaves none: no time is taken then).
    val loggedOutAt = (player.attr[Gravestone.LOGOUT_AT_S] as Any?) as? Number
    player.attr.remove(Gravestone.LOGOUT_AT_S)
    if (loggedOutAt != null && Gravestone.catchUpOffline(player, System.currentTimeMillis() - loggedOutAt.toLong() * 1000L)) {
        GravestoneWorld.despawn(player)
        player.message("<col=ef1020>Your gravestone collapsed while you were away: its items fell to the ground for everyone; untradeable items went to Death's Office.")
    }
    if (Gravestone.exists(player)) {
        GravestoneWorld.respawn(player)
        startGraveTimer(player)
    }
    DeathsOffice.loginNotices(if (Gravestone.exists(player)) Gravestone.ticksLeft(player) else null, !DeathsOffice.isEmpty(player)).forEach { player.message(it) }
}

on_logout {
    GraveInterface.close(player)
    OfficeInterface.close(player)
    CofferInterface.close(player)
    ItemsKeptOnDeath.close(player)
    // DOOD-HOUDEN-WENS/14 (owner 06-12): the gravestone stays standing for everyone while its owner is logged out, and its time runs on.
    if (Gravestone.exists(player)) player.attr[Gravestone.LOGOUT_AT_S] = (System.currentTimeMillis() / 1000L).toInt()
    GravestoneWorld.leaveStanding(player)
}

val GRAVE_SWEEP = TimerKey()
world.timers[GRAVE_SWEEP] = 50
on_timer(GRAVE_SWEEP) {
    GravestoneWorld.sweep(world)
    world.timers[GRAVE_SWEEP] = 50
}

/*
 * After the respawn: the gravestone appears, "Some of your items have been added to your previous gravestone." follows
 * "Oh dear, you are dead!", and a first death that cost items takes the player to Death for the explanation.
 */
on_player_death {
    val deposit = player.attr[DeathExecutor.LAST_DEPOSIT] ?: return@on_player_death
    player.attr.remove(DeathExecutor.LAST_DEPOSIT)
    if (deposit.addedToPrevious) player.message("Some of your items have been added to your previous gravestone.")
    if (!Gravestone.exists(player)) return@on_player_death
    GravestoneWorld.respawn(player)
    startGraveTimer(player)
    if (DeathDialogue.needsTutorial(player)) {
        player.attr[DEATHS_OFFICE_RETURN_ATTR] = player.tile.as30BitInteger
        DeathDialogue.set(player, DeathDialogue.IN_TUTORIAL)
        player.moveTo(DeathsOfficeArea.ARRIVAL)
        player.queue(TaskPriority.STANDARD) {
            wait(2)
            firstDeath()
        }
    }
}
