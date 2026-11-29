package gg.rsmod.plugins.content.activity.toa

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.activity.toa.bosses.ToaBossNpcs
import gg.rsmod.plugins.content.activity.toa.bosses.ToaEncounter
import gg.rsmod.plugins.content.activity.toa.bosses.ToaEncounterContext

/**
 * N462 raid adapter: a boss room of the raid starts the boss card's encounter (ToaEncounter.definitions, registered by
 * toa_bosses.plugin.kts) inside the room's scope, so every npc of the fight counts for the room points and is removed with
 * the room, and the boss's death clears the room. A boss whose card is not active yet leaves its room uncleared (ToaRooms).
 */
object ToaBossRooms {
    /** [centred] = [tile] is the OSRS Wiki map square (the npc's centre), not its south-west tile (07-11: Zebak 9x9 overlapped the platform). */
    class Spawn(val encounter: String, val tile: Tile, val centred: Boolean = false)

    /**
     * OSRS spawn tile per boss room. Kephri 3551,5409 and Zebak 3921,5408 = wiki infobox maps (04/05-brontekst); the plane is
     * the boss entry's plane (ToaPath.bossEntry), where the party lands. Akkha and Ba-Ba have no infobox map (map = No):
     * ONZEKER T02 - Akkha's arena tile is the one the boss screenshots used, to be checked against OSRS in the test client.
     */
    val SPAWNS: Map<ToaPath, Spawn> = mapOf(
        // Akkha (size 3, cache npc 11789): centred on the arena centre 3680,5407 = middle of the AKKHA_ARENA_OUTER ring locs
        // x3668-3692 / z5395-5419 (40-loc-placements, square 14676 plane 1). The floor cross is independently at3681,5408 below.
        ToaPath.HET to Spawn("akkha", Tile(3679, 5406, 1)),
        // Ba-Ba (size 5): ONZEKER T02 - no infobox map; centre of the arena locs of square 15188 (plane-1 decor x3786-3826, z5396-5420).
        ToaPath.APMEKEN to Spawn("baba", Tile(3804, 5406, ToaPath.APMEKEN.bossEntry.height)),
        // Cache2686 map15700: plane1's bridge bit lowers arena terrain/loc collision to plane0 (ToaZebakReachTests).
        ToaPath.CRONDIS to Spawn("zebak", Tile(3921, 5408), centred = true),
        ToaPath.SCABARAS to Spawn("kephri", Tile(3551, 5409, ToaPath.SCABARAS.bossEntry.height), centred = true),
    )

    /**
     * The Wardens: the encounter starts on the P1 obelisk (OSRS npc 11750/11751, Obelisk Wiki LocLine 3808,5154 plane 1). A multi-form
     * fight (obelisk -> P2 Warden -> core -> P3) keeps or replaces its root npc; the boss card marks the end of the WHOLE fight with
     * [ENCOUNTER_DONE] on the root npc (or the root npc itself dies) - only then the raid clears the Wardens and opens the vault.
     * ONZEKER T02: 3808,5154 is the obelisk's Wiki map square (centre); the obelisk is spawned with that tile as its south-west corner
     * minus half its size (cache size).
     */
    val WARDENS = Spawn("wardens", Tile(3808, 5154, 1), centred = true)
    val ENCOUNTER_DONE = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    fun register(): List<AutoCloseable> =
        SPAWNS.map { (path, spawn) -> ToaRooms.register(ToaRoomKey(path, true)) { raid -> Room(raid, spawn) } } +
            ToaRooms.register(ToaRoomKey(null, true)) { raid -> Room(raid, WARDENS) }

    /** The live raid view a boss card targets: the room's active players, the raid's level, children through the room scope. */
    class RaidContext(private val raid: ToaRaid, private val scope: ToaRoomScope, private val path: ToaPath? = null) : ToaEncounterContext {
        fun finalWardenDied() { raid.progress.freezeWardensClock(raid.world.currentCycle) }
        override val players get() = raid.activePlayers()
        override val partySize: Int get() = raid.roster.size.coerceIn(1, 8)
        override val raidLevel: Int get() = raid.settings.raidLevel.coerceIn(0, 600)
        // TOA-INVOCATIONS 1b: the room's path level (Wardens have none) and the party's invocations.
        override val pathLevel: Int get() = path?.let { raid.progress.pathLevel(it) } ?: 0
        override val invocations: Set<String> get() = raid.settings.invocations
        override fun spawnChild(npc: Npc): Boolean = scope.active && scope.spawn(npc)
    }

    class Room(private val raid: ToaRaid, private val spawn: Spawn) : ToaRoom {
        var boss: Npc? = null
            private set

        override fun start(run: ToaRoomRun) {
            val definition = ToaEncounter.definitions[spawn.encounter] ?: return
            val scope = raid.scope(run) ?: return
            val id = ToaBossNpcs.local(definition.osrsNpc) ?: return
            val half = if (spawn.centred) raid.world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).size / 2 else 0
            val npc = Npc(id, ToaMap.instance(raid.map, spawn.tile.transform(-half, -half)), raid.world)
            npc.respawnOverride = false
            val context = RaidContext(raid, scope, run.key.path)
            npc.attr[ToaEncounter.CONTEXT] = context
            if (!scope.spawn(npc)) return
            boss = npc
            val session = ToaEncounter.attach(npc, context, definition.factory)
            if (session is gg.rsmod.plugins.content.activity.toa.bosses.AkkhaCombat.Session) {
                // N601: floor glyphs and the quadrant split use the actual cache floor cross, independent of the unproven NPC spawn.
                session.centre = ToaMap.instance(raid.map, gg.rsmod.plugins.content.activity.toa.bosses.AkkhaArena.SOURCE_CENTRE)
            }
            // The boss's death clears this run once its death sequence has played (the death handler despawns it; clearing at the
            // first dead tick would close the scope and cut the animation). The generation token ignores a death after a wipe/retry.
            scope.queue {
                var died = false
                var at = npc.tile
                var facing = npc.faceDirection
                while (npc.isSpawned() && npc.attr[ENCOUNTER_DONE] != true) {
                    if (npc.isDead() && !died) { died = true; at = npc.tile; facing = npc.faceDirection }
                    wait(1)
                }
                // N606: Kephri / Zebak (+ tail) leave their cache2686 corpse npc where they died once the death sequence has played.
                // The tail is 9x9 on Zebak's own origin (ZebakCombat), so both corpses share the tile; both are spawned facing EAST.
                if (died) when (spawn.encounter) {
                    "kephri" -> raid.corpse(11722, at, facing)
                    "zebak" -> { raid.corpse(11733, at, gg.rsmod.game.model.Direction.EAST); raid.corpse(11734, at, gg.rsmod.game.model.Direction.EAST) }
                }
                if (died || npc.attr[ENCOUNTER_DONE] == true) run.clear(raid.world.currentCycle)
            }
        }

        override fun clear(run: ToaRoomRun) { boss = null }
        override fun wipe(run: ToaRoomRun) { boss = null }
        override fun reset(run: ToaRoomRun) { boss = null }
    }
}
