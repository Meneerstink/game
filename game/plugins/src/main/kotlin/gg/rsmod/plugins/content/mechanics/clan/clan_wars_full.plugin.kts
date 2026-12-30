package gg.rsmod.plugins.content.mechanics.clan

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.mechanics.death.SafeDeath
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions

/**
 * Full (customizable-rules) Clan Wars: clan-vs-clan challenge, rule/arena/victory-condition
 * selection, and a real match. Q-052. See [ClanWarsMatch]'s doc for the two disclosed,
 * deliberate simplifications versus Novite's donor source: one shared war at a time at a real
 * static arena location (no instance/zone manager exists in this engine - same class of
 * limitation already recorded for Dungeoneering/Construction), and chat-menu configuration
 * instead of Novite's own (unverified-against-this-cache) interfaces 265/790/791.
 *
 * Entry is via `::clanwarenter` rather than a physical "Challenge Hall" portal object, because no
 * real obj id/placement for that specific room has been verified in this project's cache yet -
 * a disclosed simplification, not a guess at geometry.
 *
 * The rules: ITEMS_LOST turns the safe death off ([SafeDeath]); the others are [ClanWarRules] (audit 30-12: until then they could be
 * chosen but did nothing, and members of one clan could kill each other).
 */
val CLAN_WAR_TIMER = TimerKey()
val PENDING_RULES = gg.rsmod.game.model.attr.AttributeKey<MutableSet<ClanWarRule>>()
val PENDING_VICTORY = gg.rsmod.game.model.attr.AttributeKey<Int>()
val PENDING_TIME = gg.rsmod.game.model.attr.AttributeKey<Int>()
val DIED_IN_CLAN_WAR = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

fun world_random(
    min: Int,
    max: Int,
): Int = min + java.util.concurrent.ThreadLocalRandom.current().nextInt(max - min + 1)

fun clanWarArenaTiles(arena: ClanWarArena): Pair<Tile, Tile> {
    // Real donor bounding boxes are ~60-100 tiles per side; treat entry as "at/near the spawn tile"
    // rather than re-deriving the exact NE corner (not sourced independently of the SW+size in
    // AreaType, and not needed for a single shared, non-instanced arena).
    return arena.southWest to arena.southWest.transform(80, 80, 0)
}

fun inClanWarArena(tile: Tile): Boolean {
    val match = ClanWarsMatch.active ?: return false
    if (!match.started) return false
    val (sw, ne) = clanWarArenaTiles(match.arena)
    return tile.height == 0 && tile.x in sw.x..ne.x && tile.z in sw.z..ne.z
}

on_world_init {
    // Only safe when the active war's ITEMS_LOST rule is NOT set - Novite's flag means the
    // opposite of safe (items ARE lost) when active, replicated faithfully here.
    SafeDeath.register { player ->
        val match = ClanWarsMatch.active
            ?: ClanWarsMatch.lastEnded?.takeIf { player.world.currentCycle - ClanWarsMatch.lastEndedCycle <= ClanWarsMatch.ENDED_SAFE_CYCLES }
        match != null && match.teamOf(player) != 0 && inClanWarArena(player.tile) && ClanWarRule.ITEMS_LOST !in match.rules
    }
}

fun endWar(match: ClanWarsMatch) {
    ClanWarsMatch.lastEnded = match
    ClanWarsMatch.lastEndedCycle = world.currentCycle
    ClanWarsMatch.active = null
    // A knock-out is won by whoever still stands; the other wars by kills. On kills alone, a side that never came made it a draw.
    val lead =
        if (match.isKnockout() && match.firstPlayers.isEmpty() != match.secondPlayers.isEmpty()) {
            if (match.secondPlayers.isEmpty()) 1 else -1
        } else {
            match.firstKills.compareTo(match.secondKills)
        }
    fun outcome(score: Int) =
        when {
            score == 0 -> "Your clan war ended in a draw."
            score > 0 -> "Your clan is victorious!"
            else -> "Your clan has been defeated."
        }
    val firstMsg = outcome(lead)
    val secondMsg = outcome(-lead)
    (match.firstPlayers + match.secondPlayers).forEach { it.attr.remove(CLAN_WAR_ACCEPTED_TERMS) }
    match.firstPlayers.forEach {
        it.filterableMessage(firstMsg)
        // A member still dying stays put: moved out of the arena, his death would no longer be the war's safe death.
        if (!it.isDead()) it.moveTo(Tile(world_random(3266, 3270), world_random(3679, 3682), 0))
    }
    match.secondPlayers.forEach {
        it.filterableMessage(secondMsg)
        // A member still dying stays put: moved out of the arena, his death would no longer be the war's safe death.
        if (!it.isDead()) it.moveTo(Tile(world_random(3266, 3270), world_random(3679, 3682), 0))
    }
}

fun checkVictory(match: ClanWarsMatch) {
    if (match.isKnockout()) {
        if (match.firstPlayers.isEmpty() || match.secondPlayers.isEmpty()) endWar(match)
        return
    }
    if (match.isMostKills()) return // resolved only by the timer running out
    if (match.firstKills >= match.victoryType || match.secondKills >= match.victoryType) endWar(match)
}

// CLANWARS-KILLS (LANCERING soort 11, 28-11): on_player_death runs AFTER the respawn teleport home, so the arena check there
// always failed - no kill ever counted, the dead member stayed in his team and a knock-out war never ended. The arena is judged
// at the moment of death (death start, still on the death tile); the bookkeeping stays after the respawn so the dying member is
// still in his team while SafeDeath resolves his items.
on_player_death_start {
    if (inClanWarArena(player.tile)) player.attr[DIED_IN_CLAN_WAR] = true else player.attr.remove(DIED_IN_CLAN_WAR)
}

on_player_death {
    val diedInArena = player.attr[DIED_IN_CLAN_WAR] == true
    player.attr.remove(DIED_IN_CLAN_WAR)
    val match = ClanWarsMatch.active ?: return@on_player_death
    val team = match.teamOf(player)
    if (team == 0 || !diedInArena) return@on_player_death
    val killer = player.attr[KILLER_ATTR]?.get() as? Player
    if (killer != null) {
        val killerTeam = match.teamOf(killer)
        if (killerTeam == 1) match.firstKills++ else if (killerTeam == 2) match.secondKills++
    }
    if (team == 1) match.firstPlayers.remove(player) else match.secondPlayers.remove(player)
    checkVictory(match)
}

/** One clock for the whole war. It hung on every player's own timer, so a war with twenty people online ran twenty times too fast. */
on_world_init {
    world.timers[CLAN_WAR_TIMER] = 1
    ActivityRestrictions.register(ClanWarRules::activityRefusal)
}

on_timer(CLAN_WAR_TIMER) {
    world.timers[CLAN_WAR_TIMER] = 1
    ClanWarsMatch.active?.let(::tickWar)
}

fun tickWar(match: ClanWarsMatch) {
    if (!match.started) {
        if (--match.preWarTicks > 0) return
        match.started = true
        match.ticksLeft = match.timeLimit
        (match.firstPlayers + match.secondPlayers).forEach { it.filterableMessage("The clan war has begun!") }
        // Nobody of one side came: a knock-out is over at once.
        checkVictory(match)
    } else if (match.firstPlayers.isEmpty() && match.secondPlayers.isEmpty()) {
        endWar(match) // Everybody left: a war without an end kept every other war from starting.
    } else if (match.timeLimit != -1 && --match.ticksLeft <= 0) {
        endWar(match)
    }
}

/** A player who logs out leaves the war; otherwise a knock-out waited for him forever. */
on_logout {
    val match = ClanWarsMatch.active ?: return@on_logout
    if (match.firstPlayers.remove(player) || match.secondPlayers.remove(player)) {
        if (match.started) checkVictory(match)
    }
}

/** He comes back in the hall, not alone in an arena he cannot walk out of. */
on_login {
    if (ClanWarArena.values().any { ClanWarRules.inArena(player.tile, it) }) {
        player.moveTo(Tile(world_random(3266, 3270), world_random(3679, 3682), 0))
    }
}

can_attack { attacker, target ->
    if (attacker !is Player || target !is Player) return@can_attack true
    val refusal = ClanWarRules.attackRefusal(attacker, target, CombatConfigs.getCombatClass(attacker)) ?: return@can_attack true
    if (world.plugins.notifyAttackRefusal) attacker.message(refusal)
    false
}

/*
 * CLAN-OF-FC-WEG (owner 2026-12-10 'Clan Wars via Friends Chat'): the clan system is off; a Clan War team is a Friends Chat channel,
 * named after its owner. Challenging needs the channel's Clan Wars rank (FriendsChatSettings.clanWarsRank, default the owner).
 */
fun warTeam(player: Player): String? = world.friendsChat.channelOf(player)?.owner

fun teamMembers(team: String): List<Player> = world.friendsChat.channelOwnedBy(team)?.members() ?: emptyList()

fun startNegotiation(
    leader: Player,
    opponentName: String,
) {
    val channel = world.friendsChat.channelOf(leader)
    val leaderClan = channel?.owner
    if (channel == null || leaderClan == null) {
        leader.filterableMessage("You're not in a Clan Chat channel.")
        return
    }
    val mayChallenge = world.friendsChat.settingsOf(leaderClan)?.clanWarsRank ?: gg.rsmod.game.model.social.FriendsChatRank.OWNER
    if (channel.rankOf(leader) < mayChallenge) {
        leader.filterableMessage("You do not have a high enough rank to challenge for this Clan Chat channel.")
        return
    }
    val opponent = leader.findOnlinePlayer(opponentName)
    val opponentClan = opponent?.let { warTeam(it) }
    if (opponent == null || opponentClan == null) {
        leader.filterableMessage("That player isn't online or isn't in a Clan Chat channel.")
        return
    }
    if (opponentClan == leaderClan) {
        leader.filterableMessage("You can't challenge your own Clan Chat channel.")
        return
    }
    if (ClanWarsMatch.active != null) {
        leader.filterableMessage("A clan war is already in progress.")
        return
    }
    leader.attr[CLAN_WAR_OPPONENT] = opponent.username
    opponent.attr[CLAN_WAR_OPPONENT] = leader.username
    leader.filterableMessage("You challenge ${opponent.username}'s channel to a Clan War. Use ::clanwarconfigure to set the rules.")
    opponent.filterableMessage("${leader.username}'s channel has challenged your channel to a Clan War. Use ::clanwarconfigure to set the rules.")
}

on_command("clanwarchallenge") {
    val args = player.getCommandArgs()
    val opponentName = args.joinToString(" ")
    if (opponentName.isBlank()) {
        player.message("Usage: ::clanwarchallenge <opponent player name>")
        return@on_command
    }
    startNegotiation(player, opponentName)
}

fun opponentLink(player: Player): Player? {
    val name = player.attr[CLAN_WAR_OPPONENT] ?: return null
    val other = player.findOnlinePlayer(name) ?: return null
    return if (other.attr[CLAN_WAR_OPPONENT] == player.username) other else null
}

on_command("clanwarconfigure") {
    val other = opponentLink(player)
    if (other == null) {
        player.message("You have no pending Clan War negotiation. Use ::clanwarchallenge first.")
        return@on_command
    }
    player.queue {
        val ruleNames = ClanWarRule.values().map { it.displayName }.toTypedArray()
        val choice = options(*ruleNames, title = "Toggle a rule (current war rules are shown separately):")
        if (choice < 1 || choice > ruleNames.size) return@queue
        val rule = ClanWarRule.values()[choice - 1]
        val pending = player.attr[PENDING_RULES] ?: mutableSetOf<ClanWarRule>().also { player.attr[PENDING_RULES] = it }
        if (rule in pending) pending.remove(rule) else pending.add(rule)
        player.attr.remove(CLAN_WAR_ACCEPTED_TERMS)
        other.attr.remove(CLAN_WAR_ACCEPTED_TERMS)
        player.filterableMessage("${rule.displayName}: ${if (rule in pending) "ON" else "OFF"}")
    }
}

on_command("clanwaraccept") {
    val other = opponentLink(player)
    if (other == null) {
        player.message("You have no pending Clan War negotiation. Use ::clanwarchallenge first.")
        return@on_command
    }
    if (other.attr[CLAN_WAR_ACCEPTED_TERMS] == true) {
        // Either side may have left its channel since the challenge.
        val leaderClan = warTeam(player)
        val opponentClan = warTeam(other)
        if (leaderClan == null || opponentClan == null || leaderClan == opponentClan) {
            player.message("Both sides must still be in their own Clan Chat channel.")
            return@on_command
        }
        val arena = ClanWarArena.values()[world_random(0, ClanWarArena.values().size - 1)]
        val match = ClanWarsMatch(leaderClan, opponentClan, arena)
        match.rules.addAll(player.attr[PENDING_RULES].orEmpty())
        match.rules.addAll(other.attr[PENDING_RULES].orEmpty())
        match.victoryType = player.attr[PENDING_VICTORY] ?: other.attr[PENDING_VICTORY] ?: -1
        match.timeLimit = player.attr[PENDING_TIME] ?: other.attr[PENDING_TIME] ?: -1
        ClanWarsMatch.active = match
        player.attr.remove(CLAN_WAR_OPPONENT)
        other.attr.remove(CLAN_WAR_OPPONENT)
        val firstRoster = teamMembers(leaderClan)
        val secondRoster = teamMembers(opponentClan)
        firstRoster.forEach { it.filterableMessage("Your clan war has been arranged. Use ::clanwarenter to join.") }
        secondRoster.forEach { it.filterableMessage("Your clan war has been arranged. Use ::clanwarenter to join.") }
    } else {
        player.attr[CLAN_WAR_ACCEPTED_TERMS] = true
        player.filterableMessage("You accept the current terms. Waiting for the other clan to accept.")
    }
}

on_command("clanwarenter") {
    val match = ClanWarsMatch.active
    if (match == null) {
        player.message("There is no arranged Clan War to join.")
        return@on_command
    }
    val clan = warTeam(player)
    val team =
        when (clan) {
            match.firstClan -> 1
            match.secondClan -> 2
            else -> 0
        }
    if (team == 0) {
        player.message("Your Clan Chat channel isn't part of the arranged Clan War.")
        return@on_command
    }
    // Bug search 2026-10-02: this moved a player into the arena from anywhere (out of any fight, through Tele Block).
    // Entering by command is a remote travel route: safe zone, out of combat, the full teleport gate (RemoteAccess).
    gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.travel(player, "enter the Clan War arena") {
        val current = ClanWarsMatch.active
        if (current !== match) return@travel
        if (match.started && match.isKnockout()) {
            player.message("The clan war has already begun.")
            return@travel
        }
        val spawn = if (team == 1) match.arena.firstSpawn() else match.arena.secondSpawn()
        if (team == 1) match.firstPlayers.add(player) else match.secondPlayers.add(player)
        player.moveTo(spawn)
        player.filterableMessage("You enter the Clan War arena.")
    }
}

on_command("clanwarleave") {
    val match = ClanWarsMatch.active ?: return@on_command
    val team = match.teamOf(player)
    if (team == 0) return@on_command
    // Only a player standing in the arena is walked out; a team member who already left it some other way is just
    // taken off the team (this used to move them back from wherever they were - a free escape). Leaving by command is a
    // move too: not out of a fight, not through Tele Block (RemoteAccess.escapeRefusal, bug search 2026-10-02).
    val (sw, ne) = clanWarArenaTiles(match.arena)
    val tile = player.tile
    val inArena = tile.height == 0 && tile.x in sw.x..ne.x && tile.z in sw.z..ne.z
    if (inArena) {
        gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.escapeRefusal(player)?.let {
            player.message(it)
            return@on_command
        }
    }
    if (team == 1) match.firstPlayers.remove(player) else match.secondPlayers.remove(player)
    if (inArena) {
        player.moveTo(Tile(world_random(3266, 3270), world_random(3679, 3682), 0))
        player.filterableMessage("You leave the Clan War arena.")
    } else {
        player.message("You are no longer part of the Clan War.")
    }
    checkVictory(match)
}

on_command("clanwarvictory") {
    player.queue {
        val labels = CLAN_WAR_VICTORY_TYPES.map { if (it == -1) "Knockout" else if (it == -2) "Most kills" else "$it kills" }.toTypedArray()
        val choice = options(*labels, title = "Select the victory condition:")
        if (choice < 1 || choice > labels.size) return@queue
        player.attr[PENDING_VICTORY] = CLAN_WAR_VICTORY_TYPES[choice - 1]
        player.attr.remove(CLAN_WAR_ACCEPTED_TERMS)
        opponentLink(player)?.attr?.remove(CLAN_WAR_ACCEPTED_TERMS)
        player.filterableMessage("Victory condition set to: ${labels[choice - 1]}")
    }
}

on_command("clanwartime") {
    player.queue {
        val labels = CLAN_WAR_TIME_LIMITS.map { if (it == -1) "Unlimited" else "${it / 100} minutes" }.toTypedArray()
        val choice = options(*labels, title = "Select the time limit:")
        if (choice < 1 || choice > labels.size) return@queue
        player.attr[PENDING_TIME] = CLAN_WAR_TIME_LIMITS[choice - 1]
        player.attr.remove(CLAN_WAR_ACCEPTED_TERMS)
        opponentLink(player)?.attr?.remove(CLAN_WAR_ACCEPTED_TERMS)
        player.filterableMessage("Time limit set to: ${labels[choice - 1]}")
    }
}
