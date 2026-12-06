package gg.rsmod.plugins.content.areas.deathsoffice

import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.GRAVESTONE_ANGEL_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.death.Gravestone

/**
 * The gravestone in the world: the OSRS "Grave" npc (9856, or the Angel of Death 9857) on the gravestone tile. Owner decision
 * 2026-09-26 (RS 2009 gravestones): every player sees it and may Bless or Repair it, only its owner can Loot it, and only the
 * owner gets the hint arrow ("Your gravestone would be marked with an arrow to help to spot it"). The npc is public, so the
 * owner is kept on the npc ([ownerOf]); it is removed when its owner logs out and [respawn] puts it back on login. OSRS
 * trivia: "upon unloading and reloading ... it will rotate by a random multiple of 45 degrees".
 */
object GravestoneWorld {
    private val NPC = AttributeKey<Npc>()
    private val OWNER = AttributeKey<Player>()
    private val OWNER_NAME = AttributeKey<String>()
    private val EXPIRES_AT_MS = AttributeKey<Long>()

    /**
     * DOOD-HOUDEN-WENS/14 (owner 06-12 'het graf blijft voor iedereen staan als de eigenaar uitlogt'): every standing gravestone npc by
     * owner name, also while its owner is logged out. [sweep] removes an offline owner's gravestone once its time ran out; the items
     * themselves stay in the owner's save and drop at the gravestone tile at the next login (Gravestone.catchUpOffline).
     */
    private val standing = java.util.concurrent.ConcurrentHashMap<String, Npc>()

    /** The player whose gravestone [npc] is, while they are online. */
    fun ownerOf(npc: Npc): Player? = npc.attr[OWNER]?.takeIf { it.isOnline && npc(it) === npc }

    /** The owner's name of any gravestone npc (online or not). */
    fun ownerName(npc: Npc): String? = npc.attr[OWNER_NAME]

    /** Seconds left on a gravestone whose owner is logged out (0 when unknown or run out). */
    fun offlineSecondsLeft(npc: Npc): Int = (((npc.attr[EXPIRES_AT_MS] ?: 0L) - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L).toInt()

    /** At logout: the gravestone keeps standing for everyone with its own end time; the owner's hint arrow ends with the session. */
    fun leaveStanding(player: Player) {
        val npc = player.attr[NPC]?.takeIf { it.isSpawned() } ?: return
        player.attr.remove(NPC)
        npc.attr.remove(OWNER)
        npc.attr[EXPIRES_AT_MS] = System.currentTimeMillis() + Gravestone.ticksLeft(player) * 600L
    }

    /** Removes the gravestones of logged-out owners whose time ran out. Called every 30 seconds. */
    fun sweep(world: gg.rsmod.game.model.World) {
        val now = System.currentTimeMillis()
        standing.entries.removeIf { (_, npc) ->
            val gone = !npc.isSpawned() || (npc.attr[OWNER] == null && (npc.attr[EXPIRES_AT_MS] ?: 0L) <= now)
            if (gone && npc.isSpawned()) world.remove(npc)
            gone
        }
    }

    private fun removeStanding(player: Player) {
        standing.remove(player.username.lowercase())?.let { if (it.isSpawned()) player.world.remove(it) }
    }

    /** Hint arrow slot used for the gravestone. */
    private const val HINT_SLOT = 0

    fun npc(player: Player): Npc? = player.attr[NPC]?.takeIf { it.isSpawned() }

    fun respawn(player: Player) {
        despawn(player)
        val tile = Gravestone.tile(player) ?: return
        if (player.gravestone.isEmpty) return
        val id = if (player.attr[GRAVESTONE_ANGEL_ATTR] == true) DeathsOfficeArea.GRAVE_ANGEL else DeathsOfficeArea.GRAVE
        val npc = Npc(id, tile, player.world)
        npc.attr[OWNER] = player
        npc.attr[OWNER_NAME] = player.username
        npc.respawns = false
        npc.walkRadius = 0
        // A gravestone never turns to the player looting it (owner 2026-10-04 030706: it kept rotating towards him).
        npc.static = true
        npc.setSpawnFacing(Direction.RS_ORDER.random())
        if (!player.world.spawn(npc)) return
        player.attr[NPC] = npc
        standing[player.username.lowercase()] = npc
        player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_NPC, target = npc.index))
        sendMapMarker(player)
    }

    /**
     * Owner 2026-10-04 031637 ("when you still have a grave and a timer it must always show the exact location in the
     * worldmap, even when you log out"): the gravestone's tile and the time left, for the client's world map marker
     * (GraveWorldMapMarker); "grave|" once there is none. Sent when it appears (death, login), when it goes and every
     * 30 seconds of its timer, which pauses while the player is idle.
     */
    fun sendMapMarker(player: Player) {
        val tile = Gravestone.tile(player)
        val payload =
            if (tile == null || player.gravestone.isEmpty) {
                "grave|"
            } else {
                "grave|${tile.x}|${tile.z}|${tile.height}|${Gravestone.ticksLeft(player) * 3 / 5}"
            }
        gg.rsmod.game.model.hud.ClientHud.send(player, payload)
    }

    fun despawn(player: Player) {
        val npc = player.attr[NPC]
        player.attr.remove(NPC)
        // The gravestone left standing at the last logout (a new session has a new Player object).
        removeStanding(player)
        if (npc != null) {
            if (npc.isSpawned()) player.world.remove(npc)
            player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
        }
        if (player.isOnline) sendMapMarker(player)
    }
}
