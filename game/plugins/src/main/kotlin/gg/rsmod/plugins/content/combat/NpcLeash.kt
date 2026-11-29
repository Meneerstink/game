package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.entity.zoneTile

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import java.io.File
import java.io.FileReader
import kotlin.math.abs

/**
 * RCV-005 root cause (owner retest 2026-09-13: npcs forget you when you walk or run away): npcs had no
 * leash model. The combat cycle guessed one - drop the fight when a route failed in single combat and
 * the target was more than 6 tiles away - so a running player was forgotten, while elsewhere an npc
 * could be dragged anywhere.
 *
 * This is Void's model, `CombatMovement.withinAggro`: an npc keeps fighting while its target stays
 * within `max_range + attack range` tiles of the npc's spawn tile on both axes (a melee npc also loses
 * the exact diagonal corner). `max_range` is per npc (`npc_ranges`, Void `NPC.maxRange()`, default 7),
 * generated into `data/cfg/npcs/npc-ranges.json` by `C:\RSPS\tools\npc-ranges\generate.js`.
 */
object NpcLeash {
    const val DEFAULT_PATH = "./data/cfg/npcs/npc-ranges.json"

    /** Void `NPC.maxRange()` fallback when an npc has no `npc_ranges` row. */
    const val DEFAULT_MAX_RANGE = 7

    class Row(
        val id: Int = -1,
        val name: String = "",
        @SerializedName("void_key") val voidKey: String = "",
        @SerializedName("max_range") val maxRange: Int = DEFAULT_MAX_RANGE,
    )

    @Volatile
    private var ranges: Map<Int, Int> = emptyMap()

    fun load(file: File = File(DEFAULT_PATH)): Int {
        val loaded: Array<Row> = FileReader(file).use { Gson().fromJson(it, Array<Row>::class.java) }
        ranges = loaded.associate { it.id to it.maxRange }
        return ranges.size
    }

    fun maxRange(npcId: Int): Int = ranges[npcId] ?: DEFAULT_MAX_RANGE

    /** Void `CombatMovement.withinAggro`, axis-aligned against the spawn tile. */
    fun withinAggro(
        spawn: Tile,
        target: Tile,
        maxRange: Int,
        attackRange: Int,
    ): Boolean {
        val aggroRange = maxRange + attackRange
        val absX = abs(target.x - spawn.x)
        val absZ = abs(target.z - spawn.z)
        if (attackRange == 1 && absX == absZ && absX == aggroRange) {
            return false
        }
        return absX <= aggroRange && absZ <= aggroRange
    }

    /**
     * Walks a leashed-out [npc] back to its spawn tile when it stands outside its own wander area (breach audit 2026-09-27, B5).
     * Familiars and npcs that never wander (walk radius 0 on their spawn tile) are left alone.
     */
    fun returnHome(npc: Npc) {
        if (npc.owner != null || npc.static) return
        // PC-MONSTERS-STAAN-STIL (30-11): a Pest Control pest never walks back to its portal (it marches on the knight).
        if (gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.gameOf(npc)?.monsters?.contains(npc) == true) return
        if (npc.tile.height != npc.spawnTile.height) return
        if (npc.tile.isWithinRadius(npc.spawnTile, npc.walkRadius.coerceAtLeast(0))) return
        // PATHING-DONORS deel 4 (owner 29-11 'alle gerelateerde subsystemen', Darkan NPC.forceWalkRespawnTile/processNPC): the walk home
        // is a real route round obstacles (routeEntityToTile), and an npc that has no way back is put on its spawn tile. Every npc now
        // walks the OSRS 'dumb' way (NaivePathFindingStrategy), which stops at the first wall - a monster lured behind a fence would
        // otherwise stand there for ever (a permanent safespot away from its spawn).
        val size = npc.getSize()
        val route =
            gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy(npc.world.collision).calculateRoute(
                gg.rsmod.game.model.path.PathRequest.Builder()
                    .setPoints(Tile(npc.tile), Tile(npc.spawnTile))
                    .setSourceSize(size, size)
                    .setTargetSize(0, 0)
                    .clipPathNodes(node = true, link = true)
                    .build(),
            )
        if (route.success) {
            npc.walkPath(java.util.ArrayDeque(route.path), gg.rsmod.game.model.MovementQueue.StepType.NORMAL, detectCollision = true)
        } else {
            npc.stopMovement()
            npc.moveTo(npc.spawnTile)
        }
    }

    /**
     * Whether [npc] may keep fighting [target]. Familiars (an owner is set) are never leashed, and
     * neither is an npc fighting a familiar: Void `Combat.retaliate` skips the leash when the source is
     * a familiar, so an npc hit by one always defends itself.
     */
    fun mayPursue(
        npc: Npc,
        target: Pawn,
        attackRange: Int,
    ): Boolean {
        if (npc.owner != null) return true
        // Deadman audit 2026-09-28: a breach monster keeps its own leash and its safe-zone rule when it fights a familiar. The
        // familiar exception below let a player drag a breach boss anywhere - into a safe zone, even the GE - behind his familiar.
        if (gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.isBreachNpc(npc)) return breachMayPursue(npc, target, attackRange)
        if (target is Npc && target.owner != null) return true
        // PC-MONSTERS-STAAN-STIL (30-11): a Pest Control pest walks from its portal across the island to the Void Knight (20+ tiles;
        // Darkan PestMonsters/2009scape PCNPC have no spawn leash). The 7-tile leash released the knight at once, the pest walked home
        // and picked the knight again every tick - it stood at its portal for the whole game.
        if (gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.gameOf(npc)?.monsters?.contains(npc) == true) return true
        val territories = gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossTerritory
        territories.mayPursue(npc, target.tile)?.let { return it }
        // Deadman guards (owner 2026-09-17: "they need to be always aggro in a safezone when a player
        // enters with a skull, so even if a barrier or object is in the way the guard needs to walk
        // behind it and still attack the player"): a guard is leashed to its safe zone, not to a
        // radius around its post - it pursues anywhere inside the zone and stops the moment the
        // intruder steps out or loses the skull (CityGuards.mayPursue).
        if (gg.rsmod.plugins.content.mechanics.pvp.CityGuards.isGuard(npc)) {
            return gg.rsmod.plugins.content.mechanics.pvp.CityGuards.mayPursue(npc, target)
        }
        val max = if (npc.id in territories.SURFACE_BOSSES) maxOf(maxRange(npc.id), npc.combatDef.aggressiveRadius) else maxRange(npc.id)
        return withinAggro(npc.spawnTile, target.tile, max, attackRange)
    }

    /**
     * A breach monster never follows anyone - player or familiar - into a Safe (guarded) zone: breaches are Dangerous-area events
     * only; except Zemouregal's summons, which "can be lured even into safezones" (OSRS Wiki "Zemouregal Summon"). Otherwise it
     * chases up to [gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.CHASE_RANGE] from its landing tile.
     */
    private fun breachMayPursue(
        npc: Npc,
        target: Pawn,
        attackRange: Int,
    ): Boolean {
        if (npc.id !in gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters.FOLLOW_INTO_SAFE_ZONES &&
            gg.rsmod.plugins.content.mechanics.pvp.GuardedZones.contains(target.zoneTile())
        ) {
            return false
        }
        return withinAggro(npc.spawnTile, target.tile, gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.CHASE_RANGE, attackRange)
    }
}
