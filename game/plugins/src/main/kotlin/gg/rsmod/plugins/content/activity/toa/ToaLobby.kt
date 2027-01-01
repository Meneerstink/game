package gg.rsmod.plugins.content.activity.toa

import gg.rsmod.plugins.content.mechanics.pvp.DeadmanRaidLobby

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.quests.foundation.BeneathCursedSands
import java.util.WeakHashMap
import gg.rsmod.plugins.content.combat.removeCombatTarget
import mu.KLogging
import gg.rsmod.game.model.queue.QueueTask

/** World-thread registry, independent of Friends Chat membership. */
class ToaLobby private constructor() {
    private var sequence = 0L
    private val parties = linkedMapOf<Long, ToaParty>()
    private val membership = hashMapOf<PlayerUID, ToaParty>()
    private val raids = hashMapOf<PlayerUID, ToaRaid>()
    private val rewardConfirmations = hashMapOf<PlayerUID, Long>()
    private val rewardPrompts = hashMapOf<Pair<Long, PlayerUID>, QueueTask>()

    fun party(uid: PlayerUID): ToaParty? = membership[uid]
    fun raid(uid: PlayerUID): ToaRaid? = raids[uid]
    fun create(uid: PlayerUID): ToaParty? {
        if (uid in membership || uid in raids) return null
        parties.values.forEach { it.withdraw(uid) }
        return ToaParty(++sequence, uid).also { parties[it.id] = it; membership[uid] = it }
    }

    fun join(uid: PlayerUID, leader: PlayerUID): Boolean {
        if (uid in membership || uid in raids) return false
        val party = membership[leader] ?: return false
        if (party.leader != leader || !party.join(uid)) return false
        membership[uid] = party
        return true
    }

    fun leave(uid: PlayerUID): Boolean {
        val party = membership[uid] ?: return false
        if (!party.leave(uid)) return false
        membership.remove(uid)
        rewardConfirmations.remove(uid)
        rewardPrompts.keys.removeAll { it.second == uid }
        if (party.members.isEmpty()) parties.remove(party.id)
        return true
    }

    fun kick(actor: PlayerUID, uid: PlayerUID): Boolean {
        val party = membership[actor] ?: return false
        if (!party.kick(actor, uid)) return false
        membership.remove(uid)
        rewardConfirmations.remove(uid)
        rewardPrompts.keys.removeAll { it.second == uid }
        return true
    }

    /** N604: the Grouping Obelisk party list (772) - every party that has not entered yet, in creation order. */
    fun listed(): List<ToaParty> = parties.values.filter { !it.started }
    fun partyById(id: Long): ToaParty? = parties[id]

    /** N604 party details (774) Apply: a player outside every party applies; the leader accepts or rejects. */
    fun apply(uid: PlayerUID, party: ToaParty): Boolean =
        uid !in membership && uid !in raids && parties[party.id] === party && party.apply(uid)

    fun withdraw(uid: PlayerUID, party: ToaParty): Boolean = party.withdraw(uid)

    fun accept(actor: PlayerUID, uid: PlayerUID): Boolean {
        val party = membership[actor] ?: return false
        if (uid in membership || uid in raids) { party.withdraw(uid); return false }
        if (!party.accept(actor, uid)) return false
        membership[uid] = party
        // A member applies nowhere else (OSRS: one party per player).
        parties.values.forEach { it.withdraw(uid) }
        return true
    }

    fun reject(actor: PlayerUID, uid: PlayerUID): Boolean = membership[actor]?.reject(actor, uid) == true

    /** 774 "Disband" (leader): the party is gone for every member and applicant. */
    fun disband(actor: PlayerUID): Boolean {
        val party = membership[actor] ?: return false
        if (party.leader != actor || party.started) return false
        party.members.forEach { uid -> membership.remove(uid); rewardConfirmations.remove(uid) }
        rewardPrompts.keys.removeAll { it.first == party.id }
        parties.remove(party.id)
        return true
    }

    /** [allowCreate]: the test command may start a solo party; a party's own start never creates one (ultrareview #4). */
    fun start(player: Player, allowCreate: Boolean = true): ToaRaid? {
        val party = party(player.uid) ?: (if (allowCreate) create(player.uid) else null) ?: return null
        if (!allowCreate && party.leader != player.uid) return null
        val world = player.world
        val players = world.players.entries.filterNotNull().associateBy { it.uid }
        val roster = party.start(player.uid) { uid ->
            val member = players[uid]
            member != null && member.isOnline && !member.isLogoutPending && !member.isDead() &&
                ToaMap.inLobby(member.tile) && canEnter(member) && DeadmanRaidLobby.enforce(member) && raids[uid] == null
                && (!ToaRewards.hasUnclaimed(member) || rewardConfirmations[uid] == party.id)
        } ?: return null
        val map = ToaMap.allocate(world)
        if (map == null) { party.allocationFailed(); return null }
        val raid = ToaRaid(party.id, roster, party.settings.copy(invocations = party.settings.invocations.toSet()), map, world, leader = party.leader)
        try { raid.prepare(roster.map { players.getValue(it) }) } catch (e: Exception) {
            raid.close()
            world.instanceAllocator.release(world, map)
            party.allocationFailed()
            logger.error("PROBLEM ToA instance preparation failed for party ${party.id}", e)
            return null
        }
        roster.forEach { uid ->
            if (ToaRewards.stored(players.getValue(uid)) != null) ToaRewards.discard(players.getValue(uid))
            rewardConfirmations.remove(uid)
            raids[uid] = raid
            membership.remove(uid)
            players.getValue(uid).teleportTo(ToaMap.instance(map, ToaMap.NEXUS))
            // OSRS gameplay: Kaoz OSRS DQ6FzzXdA4E, 07:17 (N462 MELDINGEN-BRON).
            players.getValue(uid).message("You enter the Tombs of Amascut...")
        }
        parties.remove(party.id)
        return raid
    }

    fun requestStart(player: Player) {
        val party = party(player.uid) ?: create(player.uid) ?: return
        if (party.leader != player.uid || party.started) return
        val members = player.world.players.entries.filterNotNull().filter { it.uid in party.members }
        if (members.size != party.members.size || members.any { !ToaMap.inLobby(it.tile) || !canEnter(it) || !DeadmanRaidLobby.enforce(it) }) return
        val unconfirmed = members.filter { ToaRewards.hasUnclaimed(it) && rewardConfirmations[it.uid] != party.id }
        if (unconfirmed.isEmpty()) { start(player, allowCreate = false); return }
        unconfirmed.forEach { member ->
            val prompt = party.id to member.uid
            if (rewardPrompts[prompt]?.terminated != false) member.queue promptWork@ {
                if (rewardPrompts[prompt]?.terminated == false) return@promptWork
                rewardPrompts[prompt] = this
                try {
                    if (ToaUi.confirmRewards(this) && membership[member.uid] === party) {
                        rewardConfirmations[member.uid] = party.id
                        // The party's CURRENT leader starts it - the requester may have quit the party while this prompt was open.
                        val leader = member.world.players.entries.filterNotNull().firstOrNull { it.uid == party.leader }
                        if (leader != null && membership[leader.uid] === party &&
                            members.all { !ToaRewards.hasUnclaimed(it) || rewardConfirmations[it.uid] == party.id }) start(leader, allowCreate = false)
                    }
                } finally { if (rewardPrompts[prompt] === this) rewardPrompts.remove(prompt) }
            }
        }
    }

    fun leaveRaid(player: Player, returnToLobby: Boolean = true) {
        val raid = raids.remove(player.uid) ?: return
        player.setLargeViewport(false)
        raid.remove(player.uid)
        player.clearHits(); player.removeCombatTarget()
        ToaUi.close(player)
        ToaSupplies.cleanup(player)
        if (returnToLobby) player.teleportTo(ToaMap.LOBBY)
        releaseIfEmpty(raid)
    }

    fun logout(player: Player) {
        val raid = raids[player.uid]
        if (raid == null) { leave(player.uid); parties.values.forEach { it.withdraw(player.uid) }; return }
        raid.disconnect(player)
        // 21-supplies-dood: rejoin needs another online party member on the same world.
        releaseIfEmpty(raid)
    }

    fun login(player: Player) {
        ToaChest.reconcileOffline(player)
        val raid = raids[player.uid]
        if (raid == null) ToaSupplies.cleanup(player) else raid.reconnect(player)
    }

    fun cycle() {
        raids.values.toSet().forEach { raid ->
            // One raid's failure must not stop the others (ultrareview #4): it is logged and that raid is closed and released.
            try {
                // Engine teleports (spells, items, staff tools) also end membership; keep the requested destination.
                raid.world.players.entries.filterNotNull().filter {
                    it.uid in raid.remaining && it.uid !in raid.offline && !raid.map.area.contains(it.tile)
                }.forEach { leaveRaid(it, returnToLobby = false) }
                if (raid.remaining.isNotEmpty()) {
                    // The big rooms: npcs up to the large-viewport distance reach the client (Player.setLargeViewport).
                    raid.players().forEach { if (!it.hasLargeViewport()) it.setLargeViewport(true) }
                    raid.cycle()
                    if (raid.progress.failed) {
                        raid.players().filter { !it.isDead() }.forEach { leaveRaid(it) }
                    }
                    releaseIfEmpty(raid)
                }
            } catch (e: Exception) {
                logger.error(e) { "ToA raid ${raid.id} failed its cycle - closing it" }
                abandon(raid)
            }
        }
    }

    /** A raid whose cycle threw: everybody to the lobby (safe, items kept), the instance released even when closing throws too. */
    private fun abandon(raid: ToaRaid) {
        try {
            raid.world.players.entries.filterNotNull().filter { it.uid in raid.remaining }.forEach { p ->
                runCatching { leaveRaid(p) }.onFailure { logger.error(it) { "ToA abandon: leaveRaid ${p.username}" } }
            }
            raid.remaining.toList().forEach { raids.remove(it) }
            raid.remaining.clear()
            runCatching { raid.close() }.onFailure { logger.error(it) { "ToA abandon: close ${raid.id}" } }
        } finally {
            runCatching { raid.world.instanceAllocator.release(raid.world, raid.map) }
        }
    }

    private fun releaseIfEmpty(raid: ToaRaid) {
        if (raid.closed) return
        val present = raid.world.players.any {
            it.uid in raid.remaining && it.uid !in raid.offline && it.isOnline && raid.map.area.contains(it.tile)
        }
        if (present) return
        raid.world.players.entries.filterNotNull().filter { it.uid in raid.remaining }.forEach { ToaSupplies.cleanup(it); ToaUi.close(it) }
        raid.remaining.toList().forEach { raids.remove(it) }
        raid.remaining.clear()
        raid.close()
        raid.world.instanceAllocator.release(raid.world, raid.map)
    }

    companion object : KLogging() {
        private val worlds = WeakHashMap<World, ToaLobby>()
        fun of(world: World): ToaLobby = worlds.getOrPut(world) { ToaLobby() }

        /** N462 08-11: a tile of a running raid instance. The raid is a private party instance (Wiki ToA: deaths in the raid are
         *  safe); Deadman PvP between party members must not be possible there - folded into GuardedZones like Pest Control. */
        fun isRaidTile(tile: gg.rsmod.game.model.Tile): Boolean =
            worlds.values.any { lobby -> lobby.raids.values.any { !it.closed && it.map.area.contains(tile) } }

        /** OSRS: the Tombs of Amascut need Beneath Cursed Sands (N462 short quest; owner E2: old completions kept by BeneathCursedSands.migrate). */
        fun canEnter(player: Player): Boolean = player.attr[DeadmanRaidLobby.STAFF_VISIT] == true || isOpenFor(player) && BeneathCursedSands.isFinished(player)

        /**
         * Release gate (owner 07-11 14:5x interim release A: closed on live except admins). OPENED for everyone 12-11 (owner 11-11
         * 'ja als alles af is': 3 full runs Entry/Normal/Expert played without test commands, N462 werklijst h).
         */
        @Suppress("UNUSED_PARAMETER")
        fun isOpenFor(player: Player): Boolean = true
    }
}

