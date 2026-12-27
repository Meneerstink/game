package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanRaidLobby
import kotlin.random.Random

/*
 * CoX fase 5, first slice (dossier COX.txt): the entrance steps (RAIDS_ENTRANCE_STEPS 29777, op 'Enter') make a raid instance from a random
 * OSRS layout and put the player in the starting room; the exit steps (RAIDS_EXIT_STEPS 29778, op 'Climb') lead back out.
 * Release gate (like ToA 07-11 'closed on live except admins'): until the raid is complete and live-proven only the test server and the
 * own check accounts may enter (CoxTestGate); anyone else gets the rev-667 'Nothing interesting happens.' as for any unhandled option.
 */

// MULTI-GEBIEDEN 24-11 (GPT-B MULTI-02, OSRS Wiki Chambers of Xeric: party fights, Vanguards together): every raid room is
// multi-combat. An instance follows its source squares (Tile.isMulti), so register the copied cache regions - as ToaRaid does.
CoxMap.CACHE_REGIONS.forEach { region -> set_multi_combat_region(region) }

/** The entrance warning was accepted once (tsps: only the first time). */
val COX_WARNED = gg.rsmod.game.model.attr.AttributeKey<Boolean>(persistenceKey = "cox_entrance_warned")

CoxIds.loc(29777)?.let { steps ->
    on_obj_option(obj = steps, option = "enter") {
        if (!CoxTestGate.entrance(player)) {
            player.message("Nothing interesting happens.")
            return@on_obj_option
        }
        // tsps 'The entrance' (rsprox): the first time a warning, "Accept warning and proceed." or "Cancel.".
        if (!DeadmanRaidLobby.enforce(player)) return@on_obj_option
        if (player.attr[COX_WARNED] == true) {
            CoxRaids.enter(player)
            return@on_obj_option
        }
        player.queue {
            messageBox("Items left in a dungeon cannot be retrieved. Participants may be ejected at any time. Don't risk dropping items that you want to keep.")
            if (options("Accept warning and proceed.", "Cancel.") == 1) {
                player.attr[COX_WARNED] = true
                CoxRaids.enter(player)
            }
        }
    }
}

/** tsps (rsprox): the first room's steps ask "You will not be able to rejoin this raid again." (Leave the raid. / Stay.); the exit steps
 * by the ancient chest in the Olm's chamber ask "You won't be able to re-enter." (Leave. / Stay.). */
fun climbSteps(player: gg.rsmod.game.model.entity.Player) {
    val raid = CoxRaids.raidAt(player.tile)
    val olmChamber = raid != null && CoxMap.roomAt(raid.map, raid.layout, player.tile) == null
    player.queue {
        val leave = if (olmChamber) options("Leave.", "Stay.", title = "You won't be able to re-enter.")
            else options("Leave the raid.", "Stay.", title = "You will not be able to rejoin this raid again.")
        if (leave == 1) CoxRaids.leave(player)
    }
}

CoxIds.loc(29778)?.let { exit -> on_obj_option(obj = exit, option = "climb") { climbSteps(player) } }

/*
 * The leader's steps before the start (RAIDS_EXIT_STEPS_RELOAD 50000 'Steps' [Climb, Reload], shown to the leader per player on the
 * steps tile - CoxRaids.syncReload + engine LOC_ALIAS_ATTR): tsps (rsprox 2528) 'Reload the raid to generate a new layout?'. ONZEKER: the answer options (no capture text) ->
 * 'Yes.' / 'No.'.
 */
CoxIds.loc(50000)?.let { reload ->
    on_obj_option(obj = reload, option = "climb") { climbSteps(player) }
    on_obj_option(obj = reload, option = "reload") {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_obj_option
        if (raid.started || player.username.lowercase() != CoxRaids.leaderOf(raid)) return@on_obj_option
        player.queue {
            if (options("Yes.", "No.", title = "Reload the raid to generate a new layout?") == 1) CoxRaids.reload(player, raid)
        }
    }
}

/*
 * Passages between rooms (RAIDS_DOORWAY 29789, op 'Enter'; placed by the cache map on every room edge - e.g. 6458,47 rot 0 in the
 * Muttadile room of layout 6/42, test server 15-11). tsps chambers-of-xeric.md 'Getting around the raid, from rsprox captures':
 * 'Passages: the player faces it and is through 2 ticks after arriving. Before the start the leader gets "Use the controls on the
 * <col=7f0000>side-panel</col><br>when you are ready to begin the raid." and the rest "You cannot proceed until <leader> has started the
 * raid." (message boxes).' Combat rooms' exit crystals (server-spawned, gone when the room is beaten) come with the rooms.
 */
CoxIds.loc(29789)?.let { passage ->
    on_obj_option(obj = passage, option = "enter") {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_obj_option
        val obj = player.getInteractingGameObj()
        if (!raid.started && CoxRaids.inStartRoom(raid, player.tile)) {
            player.queue {
                if (player.username.lowercase() == CoxRaids.leaderOf(raid)) {
                    messageBox("Use the controls on the <col=7f0000>side-panel</col><br>when you are ready to begin the raid.")
                } else {
                    messageBox("You cannot proceed until ${CoxRaids.leaderName(raid)} has started the raid.")
                }
            }
            return@on_obj_option
        }
        gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms.passRefusal(raid, player, obj.tile)?.let { refusal ->
            player.message(refusal)
            return@on_obj_option
        }
        val def = obj.getDef(world.definitions)
        val exit = CoxRaids.passageExit(player.tile, obj.tile, def.getRotatedWidth(obj), def.getRotatedLength(obj))
        player.faceTile(obj.tile, def.getRotatedWidth(obj), def.getRotatedLength(obj))
        player.lock()
        player.queue {
            wait(2)
            player.moveTo(exit)
            player.unlock()
        }
    }
}

/*
 * Between floors (import log cox-map: RAIDS_DESCENTTO2 29734 / RAIDS_BOSSENTRANCE 29735 'Hole' op 'Enter' 2x2; RAIDS_ASCENTTO3 29995 'Rope'
 * op 'Climb-up' 1x3). tsps chambers-of-xeric.md (rsprox): 'Holes down: 2 ticks after arriving, the climb and fade; "<col=ff289d>Upper level
 * complete! Duration: </col><col=ff0000>m:ss</col>" (Middle, Lower)'; climb animations 827/828; landings move to the nearest open tile.
 * The screen fade is not done here (no 667 fade interface found yet - COX.txt).
 */
val LEVEL_NAMES = listOf("Upper", "Middle", "Lower")

listOfNotNull(CoxIds.loc(29734), CoxIds.loc(29735)).forEach { hole ->
    on_obj_option(obj = hole, option = "enter") {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_obj_option
        val floor = CoxMap.roomAt(raid.map, raid.layout, player.tile)?.first ?: return@on_obj_option
        val landing = CoxRaids.holeLanding(raid, floor)
        val last = floor + 1 >= raid.layout.floors.size
        // Normal mode has two floors: leaving the top one completes 'Upper', reaching the Olm completes 'Lower'.
        val level = if (last) "Lower" else LEVEL_NAMES[floor]
        player.lock()
        player.queue {
            wait(2)
            player.animate(827)
            wait(1)
            player.teleportTo(landing)
            player.unlock()
            CoxMusic.floor(player, floor + 1, olm = last)
            player.message(CoxTimers.levelComplete(player, raid, level)) // RUNELITE-PLUGINS-12/11: floor + total with CoX Timers on
            val reached = if (last) 4 else floor + 2
            if (reached > raid.progress) { raid.progress = reached; CoxPartyTab.updateAll(raid) }
        }
    }
}

CoxIds.loc(29995)?.let { rope ->
    on_obj_option(obj = rope, option = "climb-up") {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_obj_option
        val floor = CoxMap.roomAt(raid.map, raid.layout, player.tile)?.first ?: return@on_obj_option
        val landing = CoxRaids.ropeLanding(raid, floor) ?: return@on_obj_option
        player.lock()
        player.queue {
            player.animate(828)
            wait(2)
            player.teleportTo(landing)
            player.unlock()
            CoxMusic.floor(player, floor - 1)
        }
    }
}

/*
 * The Great Olm's emergency exit (RAIDS_BOSSEXIT 29996 'Rope' op 'Climb-up', examine 'Emergency exit.'; SPELER-20261220-9 'I can't
 * reach that' / 'Nothing interesting happens'): back up to the last floor's end room (Kronos ChambersOfXeric 29996 -> leaveOlmFloor).
 */
CoxIds.loc(29996)?.let { rope ->
    on_obj_option(obj = rope, option = "climb-up") {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_obj_option
        val landing = CoxRaids.olmRopeLanding(raid) ?: return@on_obj_option
        player.lock()
        player.queue {
            player.animate(828)
            wait(2)
            player.teleportTo(landing)
            player.unlock()
            CoxMusic.floor(player, raid.layout.floors.size - 1)
        }
    }
}

// OSRS Wiki, Deadman: Annihilation § Raids: the CoX lobby room's bank chest is disabled.
CoxIds.loc(47420)?.let { chest ->
    on_obj_option(obj = chest, option = "use") { player.message("Nothing interesting happens.") }
    on_obj_option(obj = chest, option = "collect") { player.message("Nothing interesting happens.") }
}

/*
 * Death in the chambers (OSRS Wiki Chambers of Xeric 'Death mechanics' - owner besluit 6a 'dood zoals OSRS'): safe (items kept, never
 * ejected), raid-only items dropped where the raider fell, respawn at the floor's respawn point (CoxRaids.respawnTile). The points
 * penalty (-40%, or the team -5%) comes with the points system.
 */
val COX_DIED_IN = gg.rsmod.game.model.attr.AttributeKey<Long>()

gg.rsmod.plugins.content.mechanics.death.SafeDeath.register { player -> CoxRaids.raidAt(player.tile) != null }

on_player_death_start {
    val raid = CoxRaids.raidAt(player.tile) ?: return@on_player_death_start
    player.attr[COX_DIED_IN] = raid.id
    if (raid.started) CoxRaids.deathPenalty(raid, player.username)
    CoxRaids.dropRaidItems(player, player.tile)
}

/** Logging out inside / logging back in (CoxRaids.loggedOut / loggedIn; 16-11 breaktest). The engine moved them to the exit tile first. */
on_logout {
    // A real logout: the engine's instance logout ran first and left the tile inside here; test bots (botlogout) skip it - their own tile.
    val inside = player.attr[gg.rsmod.game.model.attr.INSTANCE_LOGOUT_TILE_ATTR] ?: player.tile
    CoxRaids.loggedOut(player, inside)
}

on_login {
    val rejoins = CoxRaids.rejoins(player)
    CoxRaids.loggedIn(player)
    CoxRewards.recover(player, rejoins)
}

on_player_death {
    val id = player.attr[COX_DIED_IN] ?: return@on_player_death
    player.attr.remove(COX_DIED_IN)
    val raid = CoxRaids.byId(id) ?: return@on_player_death
    player.teleportTo(CoxRaids.respawnTile(raid))
    CoxMusic.resume(player)
}

/*
 * The raid's rules (tsps chambers-of-xeric.md from rsprox captures, word for word): 'no teleporting ("You cannot teleport from the Chambers
 * of Xeric."); no dropping items before the raid starts ("You should keep your raiding dungeon tidy until your raid has begun.")'.
 * Teleports go through ActivityRestrictions (every teleport route asks it). Dropping: the global drop confirmation of OpHeld5Handler, wrapped
 * at world init so the untradeable drop warning (drop_warning.plugin.kts) keeps working outside the raid. Escape crystals: later (COX.txt).
 */
gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.register { player, action ->
    if (action == gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.TELEPORT && CoxRaids.raidAt(player.tile) != null)
        "You cannot teleport from the Chambers of Xeric." else null
}

on_world_init {
    val previous = gg.rsmod.game.message.handler.OpHeld5Handler.confirm
    gg.rsmod.game.message.handler.OpHeld5Handler.confirm = { player, item, slot ->
        val raid = CoxRaids.raidAt(player.tile)
        if (raid != null && !raid.started) {
            player.message("You should keep your raiding dungeon tidy until your raid has begun.")
            true
        } else {
            previous?.invoke(player, item, slot) ?: false
        }
    }
}

/*
 * The Ancient chest (RAIDS_REWARD_CHEST 30028 'Search', OsrsLocImportTool 'cox-locs'): opens the rewards (CoxRewards, OSRS 539). The chest
 * replaces the crystal 30027 when the Olm dies (with the Olm). ::coxloot (test server / check accounts) = the raid's completion now.
 */
CoxIds.loc(30028)?.let { chest ->
    on_obj_option(obj = chest, option = "search") { if (CoxRewards.has(player)) CoxRewards.open(player) }
}

CoxInterfaces.of(CoxInterfaces.REWARDS)?.let { iface ->
    (listOf(CoxRewards.CLOSE, CoxRewards.BANK_ALL, CoxRewards.TAKE_ALL, CoxRewards.DISCARD_ALL, CoxRewards.BOOK) +
        (CoxRewards.FIRST_SLOT until CoxRewards.FIRST_SLOT + CoxRewards.SLOTS)).forEach { component ->
        on_button(iface, component) {
            CoxRewards.click(player, component, gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.opOf(player.getInteractingOpcode()))
        }
    }
}

on_command("coxloot", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    val raid = CoxRaids.raidAt(player.tile) ?: return@on_command
    // The raid's end as the Olm's death does it (CoxChest): loot rolled, the crystal by the steps turns into the chest 6 ticks later.
    CoxChest.complete(raid)
    CoxRewards.open(player)
}

/** Test server / check accounts: ::coxbegin = the leader starts the raid (the party tab's start button follows with the party UI). */
on_command("coxbegin", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    val raid = CoxRaids.raidAt(player.tile) ?: return@on_command
    CoxRaids.begin(player, raid)
}

/** The party tab's 'Start raid' (OSRS 500:14, rebuilt as component 24 - CoxPartyTab): the leader begins the raid. */
CoxInterfaces.of(CoxInterfaces.PARTY_TAB)?.let { tab ->
    on_button(tab, CoxPartyTab.START) {
        val raid = CoxRaids.raidAt(player.tile) ?: return@on_button
        CoxRaids.begin(player, raid)
    }
}

on_world_init {
    world.queue {
        while (true) {
            wait(10)
            CoxRaids.releaseEmpty(world)
        }
    }
    world.queue {
        while (true) {
            wait(1)
            CoxRaids.tick(world)
            // SPELER-20261226-4: nobody keeps the Raiding Party tab outside the raid; a raider who died comes back in on_player_death.
            world.players.forEach { p ->
                if (p.attr[CoxPartyTab.RAID] != null && p.attr[COX_DIED_IN] == null && !p.isDead() && CoxRaids.raidAt(p.tile) == null) CoxRaids.leftWithoutSteps(p)
            }
        }
    }
}

/** Test server / check accounts: ::coxstart [pattern index 0-26] [seed] = a raid with that OSRS layout code (CoxLayouts.LAYOUT_CODES). */
on_command("coxstart", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    val args = player.getCommandArgs()
    if (args.firstOrNull() == "find") {
        val want = CoxRoom.values().firstOrNull { it.name.equals(args.getOrNull(1), ignoreCase = true) }
            ?: run { player.message("Rooms: ${CoxRoom.values().joinToString(" ")}"); return@on_command }
        // ::coxstart find <ROOM> [version 0-2] (16-11: without a version 'find' always gave the same seed = the same version).
        val version = args.getOrNull(2)?.toIntOrNull()
        // ::coxstart find <ROOM> <version> r<0-3> = also that rotation (HERCONTROLE-COX/22: the same room turned vs not turned).
        val rotation = args.getOrNull(3)?.removePrefix("r")?.toIntOrNull()
        val found = (1..20000).firstNotNullOfOrNull { s -> CoxLayouts.normal(Random(s)).takeIf { l -> l.floors.any { f -> f.any { it.room == want && (version == null || it.variant == version) && (rotation == null || it.rotation == rotation) } } }?.let { s to it } }
            ?: run { player.message("No seed with $want v$version r$rotation."); return@on_command }
        if (CoxRaids.raidAt(player.tile) != null) CoxRaids.leave(player)
        val raid = CoxRaids.enter(player, found.second)
        player.message("CoX test raid ${raid?.id}: ${found.second.pattern} seed ${found.first} (has $want)")
        return@on_command
    }
    val seed = args.getOrNull(1)?.toIntOrNull() ?: Random.Default.nextInt()
    val pattern = args.getOrNull(0)?.toIntOrNull()?.takeIf { it in CoxLayouts.PATTERNS.indices }
    val layout = if (pattern != null) CoxLayouts.normal(Random(seed), listOf(CoxLayouts.PATTERNS[pattern])) else CoxLayouts.normal(Random(seed))
    if (CoxRaids.raidAt(player.tile) != null) CoxRaids.leave(player)
    val raid = CoxRaids.enter(player, layout)
    player.message("CoX test raid ${raid?.id}: ${layout.pattern} seed $seed")
}

/** Test server / check accounts: ::coxroom <floor 1|2> <room index> | ::coxroom olm = teleport to the middle of that room of your raid. */
on_command("coxroom", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    val raid = CoxRaids.raidAt(player.tile) ?: run { player.message("Not in a CoX raid."); return@on_command }
    val args = player.getCommandArgs()
    if (args.firstOrNull() == "olmgate") {
        player.teleportTo(CoxRaids.nearestOpen(world, CoxMap.olmTile(raid.map, CoxMap.OLM_ENTRANCE_SOURCE)))
        return@on_command
    }
    if (args.firstOrNull() == "olm") {
        player.teleportTo(CoxMap.olmTile(raid.map, CoxMap.OLM_CENTRE_SOURCE))
        return@on_command
    }
    // ::coxroom here = which room tile this is in the SOURCE room (0-31, before the turn) - HERCONTROLE-COX/22: a tile seen in a turned
    // room traced back to the cache (m51_*) without guessing the rotation.
    if (args.firstOrNull() == "here") {
        val (f, r) = CoxMap.roomAt(raid.map, raid.layout, player.tile) ?: run { player.message("Not in a room."); return@on_command }
        val base = CoxMap.roomTile(raid.map, f, r, gg.rsmod.game.model.Tile(r.sourceChunkX * 8, r.room.chunkZ * 8))
        val src = (0 until CoxMap.ROOM_TILES).flatMap { x -> (0 until CoxMap.ROOM_TILES).map { z -> x to z } }.firstOrNull { (x, z) ->
            CoxMap.roomTile(raid.map, f, r, gg.rsmod.game.model.Tile(r.sourceChunkX * 8 + x, r.room.chunkZ * 8 + z)) == gg.rsmod.game.model.Tile(player.tile.x, player.tile.z, base.height)
        }
        player.message("CoX ${r.room} v${r.variant} r${r.rotation}: source local ${src?.first},${src?.second} = cache ${src?.let { r.sourceChunkX * 8 + it.first + CoxMap.CACHE_OFFSET_X }},${src?.let { r.room.chunkZ * 8 + it.second + CoxMap.CACHE_OFFSET_Z }} plane ${r.room.plane}")
        return@on_command
    }
    val named = CoxRoom.values().firstOrNull { it.name.equals(args.firstOrNull(), ignoreCase = true) }
    // ::coxroom <ROOM> <x> <z> = that SOURCE-room tile (0-31), wherever the turn put it.
    val sourceLocal = if (named != null) args.getOrNull(1)?.toIntOrNull()?.let { x -> args.getOrNull(2)?.toIntOrNull()?.let { z -> x to z } } else null
    val hit = named?.let { n -> raid.layout.floors.withIndex().firstNotNullOfOrNull { (f, rooms) -> rooms.indexOfFirst { it.room == n }.takeIf { it >= 0 }?.let { f to it } } }
    if (named != null && hit == null) { player.message("No $named in this raid."); return@on_command }
    val floor = hit?.first ?: ((args.getOrNull(0)?.toIntOrNull() ?: 1) - 1)
    val index = hit?.second ?: (args.getOrNull(1)?.toIntOrNull() ?: 0)
    val room = raid.layout.floors.getOrNull(floor)?.getOrNull(index) ?: run { player.message("No room $floor/$index."); return@on_command }
    if (sourceLocal != null) {
        player.teleportTo(CoxMap.roomTile(raid.map, floor, room, gg.rsmod.game.model.Tile(room.sourceChunkX * 8 + sourceLocal.first, room.room.chunkZ * 8 + sourceLocal.second)))
        player.message("CoX room ${floor + 1}/$index ${room.room} v${room.variant} r${room.rotation}: source local ${sourceLocal.first},${sourceLocal.second}")
        return@on_command
    }
    val middle = gg.rsmod.game.model.Tile(room.sourceChunkX * 8 + 16, room.room.chunkZ * 8 + 16)
    player.teleportTo(CoxRaids.nearestOpen(world, CoxMap.roomTile(raid.map, floor, room, middle), 10))
    player.message("CoX room ${floor + 1}/$index ${room.room} entry=${room.entry} v${room.variant} r${room.rotation}")
}

/** Test server / check accounts: ::coxpoints [n] = add n personal points (until the rooms give points), always tells the points. */
on_command("coxpoints", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    val raid = CoxRaids.raidAt(player.tile) ?: return@on_command
    player.getCommandArgs().firstOrNull()?.toIntOrNull()?.let { raid.addPoints(player.username, it) }
    player.message("CoX points: mine ${raid.points[player.username.lowercase()] ?: 0}, total ${raid.totalPoints()}")
}

/**
 * Command port only (test server, bots): `coxjoin <member> <leader>` = the member joins the leader's party and enters its raid through the
 * steps' own route (CoxRaids.enter) - the party board's Join + 'Enter' without the interfaces (CoX breaktest 16-11: two raiders).
 */
gg.rsmod.game.CommandServerCommands.handlers["coxjoin"] = { w, a ->
    val member = w.getPlayerForName(a.getOrNull(0) ?: "")
    val party = CoxParties.of(a.getOrNull(1) ?: "")
    if (member == null || party == null) "usage: coxjoin <member online> <leader with a party>"
    else if (!party.join(member.username) && !party.isMember(member.username)) "coxjoin: party full"
    else "coxjoin: ${member.username} -> raid ${CoxRaids.enter(member)?.id}"
}

/**
 * Command port only (test server): `coxcrabs <player> <ticks> <x,z:c> [x,z:c ...]` (c = w|r|g|b) = CrabsRoom.testSet in the player's raid:
 * the crabs exactly on those tiles, stunned (and coloured) for <ticks> - the orb-route proof of the Crab puzzle (16-11).
 */
gg.rsmod.game.CommandServerCommands.handlers["coxcrabs"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0) ?: "")
    val raid = p?.let { CoxRaids.raidAt(it.tile) }
    val room = raid?.let { r -> gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms.rooms(r).filterIsInstance<gg.rsmod.plugins.content.activity.cox.rooms.CrabsRoom>().firstOrNull() }
    val ticks = a.getOrNull(1)?.toIntOrNull()
    if (p == null || room == null || ticks == null) "usage: coxcrabs <player in a raid with crabs> <ticks> <x,z:w|r|g|b> ..."
    else {
        val colours = mapOf("w" to 7576, "r" to 7577, "g" to 7578, "b" to 7579)
        val spots = a.drop(2).mapNotNull { s ->
            val (xz, c) = s.split(":").let { it[0] to (it.getOrNull(1) ?: "w") }
            val (x, z) = xz.split(",").map { it.toInt() }
            gg.rsmod.game.model.Tile(x, z, p.tile.height) to (colours[c] ?: 7576)
        }
        "coxcrabs: " + room.testSet(spots, ticks)
    }
}

on_command("coxleave", Privilege.ADMIN_POWER) {
    if (!CoxTestGate.allowed(player)) return@on_command
    CoxRaids.leave(player)
}

/*
 * The recruiting board (RAIDS_RECRUITING_BOARD 29776 'Read' on Mount Quidamortem, OSRS 499) and the party details (OSRS 507): CoxPartyBoard.
 * Parties are 78legacy's own (besluit 5a, ToA pattern) instead of OSRS's chat-channel parties.
 */
CoxIds.loc(29776)?.let { board ->
    on_obj_option(obj = board, option = "read") {
        if (!CoxTestGate.entrance(player)) {
            player.message("Nothing interesting happens.")
            return@on_obj_option
        }
        CoxPartyBoard.openBoard(player)
    }
}

CoxInterfaces.of(CoxInterfaces.PARTY_LIST)?.let { iface ->
    (listOf(CoxPartyBoard.CLOSE, CoxPartyBoard.REFRESH, CoxPartyBoard.MAKE_PARTY, CoxPartyBoard.MY_PARTY) +
        (0 until CoxPartyBoard.MAX_ROWS).map { CoxPartyBoard.ROW_CONTAINER + it }).forEach { component ->
        on_button(iface, component) { CoxPartyBoard.clickBoard(player, component) }
    }
}

CoxInterfaces.of(CoxInterfaces.PARTY_DETAILS)?.let { iface ->
    listOf(CoxPartyBoard.D_CLOSE, CoxPartyBoard.D_JOIN, CoxPartyBoard.D_ADVERTISE, CoxPartyBoard.D_DISBAND, CoxPartyBoard.D_BACK, CoxPartyBoard.D_REFRESH).forEach { component ->
        on_button(iface, component) { CoxPartyBoard.clickDetails(player, component) }
    }
}

/*
 * CoX weapons' stand / walk / run (OsrsBasImportTool stances 'elder_maul' -> BAS 2530 = HUMAN_ELDER_MAUL_READY 7518 / _WALK 7520 / _RUN 7519,
 * 'dinhs_bulwark' -> BAS 2531 = HUMAN_DINHS_BULWARK_READY 7508 / _WALK 7510 / _RUN 7509; cache round 5 tx in COX.txt).
 */
CoxLootItems.local(21003)?.let { gg.rsmod.game.model.RenderAnimations.register(2530, it) }
CoxLootItems.local(21015)?.let { gg.rsmod.game.model.RenderAnimations.register(2531, it, gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BLAZING_BULWARK) }

/*
 * CoX weapons' attack / block (OsrsWeaponLooks): Elder maul = HUMAN_ELDER_MAUL_ATTACK 7516 / _BLOCK 7517 on every style (OsrsSeq, imported
 * with the Colossal blade); Dinh's bulwark = HUMAN_DINHS_BULWARK_CRUSH 7507 (Pummel) / _BLOCK 7512 (fx 'cox-weapons-seq').
 * ONZEKER: Dinh's 'Block' style (no attack) and its special 'Shield bash' (HUMAN_DINHS_BULWARK_BASH 7511) come with the K-ITEM work.
 */
CoxLootItems.local(21003)?.let { maul ->
    val a = gg.rsmod.plugins.content.items.osrs.OsrsSeq.ELDER_MAUL_ATTACK
    gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.register(
        gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.Look(intArrayOf(a, a, a, a), block = gg.rsmod.plugins.content.items.osrs.OsrsSeq.ELDER_MAUL_DEFEND), maul)
}
CoxLootItems.local(21015)?.let { bulwark ->
    val crush = CoxIds.seq(7507) ?: return@let
    gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.register(
        gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.Look(intArrayOf(crush, crush, crush, crush), block = CoxIds.seq(7512)), bulwark, gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BLAZING_BULWARK)
}
// DinhsBulwark: equipping the bulwark starts the 8 ticks before Block reduces damage.
CoxLootItems.local(DinhsBulwark.OSRS)?.let { bulwark -> on_item_equip(bulwark) { DinhsBulwark.changed(player, false, gg.rsmod.game.model.timer.ATTACK_DELAY) } }
on_item_equip(gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BLAZING_BULWARK) { DinhsBulwark.changed(player, false, gg.rsmod.game.model.timer.ATTACK_DELAY) }
