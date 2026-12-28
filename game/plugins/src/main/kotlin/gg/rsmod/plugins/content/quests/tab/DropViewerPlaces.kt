package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.plugins.content.areas.kourend.forthos.GrubbyChest
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld

/**
 * Where a Drop Viewer entry lives (N108, the head labels "Wild 40 / Multi / Dangerous" and "Show on map"): the spawn tile of the
 * first npc of that id the world spawned, read live - an npc nobody spawned has no place (no labels, no map button). Breach
 * monsters are where the open breach is; the chest where the timed chest stands.
 */
object DropViewerPlaces {
    class Place(val tile: Tile, val wilderness: Int, val multi: Boolean, val safe: Boolean, val entrance: Boolean = false)

    /** Bosses fought on a copy of their lair (no spawn in the world) or in a lair on no world map: the entrance, by the entry's name. */
    private val ENTRANCES: Map<String, Tile> by lazy {
        mapOf(
            "zulrah" to gg.rsmod.plugins.content.bosses.zulrah.ZulrahFight.PIER,
            "vorkath" to gg.rsmod.plugins.content.bosses.vorkath.VorkathFight.OUTSIDE,
            "cerberus" to gg.rsmod.plugins.content.bosses.cerberus.CerberusLair.TAVERLEY,
            "corporeal beast" to Tile(3214, 3782), // the cave in the Wilderness (corporeal_beast_lair.plugin.kts)
            "kraken" to gg.rsmod.plugins.content.bosses.kraken.KrakenCove.MOUTH,
            "dusk" to gg.rsmod.plugins.content.bosses.guardians.GuardiansFight.TOWER,
            "alchemical hydra" to gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra.OUTSIDE,
            "skotizo" to gg.rsmod.plugins.content.areas.kourend.catacombs.Skotizo.OUTSIDE,
        ) + gg.rsmod.plugins.content.bosses.giants.GiantLairs.ALL.associate { it.key to it.gate }
    }

    private val spawns = java.util.concurrent.ConcurrentHashMap<Int, Tile>()

    /** The spawn tile of npc [id]: the first live npc of that id (its spawn tile, which never moves); cached once found. */
    fun spawnOf(world: World, id: Int): Tile? {
        spawns[id]?.let { return it }
        var found: Tile? = null
        // N415: an owned npc (a Mage Arena II follower, Kolodion's duel forms) is a per-player spawn, never a fixed place.
        world.npcs.forEach { npc -> if (found == null && npc.id == id && npc.owner == null) found = Tile(npc.spawnTile) }
        return found?.also { spawns[id] = it }
    }

    fun place(world: World, tile: Tile): Place =
        Place(
            tile,
            runCatching { tile.getWildernessLevel() }.getOrDefault(0),
            runCatching { tile.isMulti(world) }.getOrDefault(false),
            runCatching { gg.rsmod.plugins.content.mechanics.pvp.GuardedZones.contains(tile) }.getOrDefault(false),
        )

    fun of(world: World, source: DropSources.Source): Place? {
        val tile =
            when (source.kind) {
                DropSources.Kind.BREACH -> DeadmanBreach.active?.sites?.firstOrNull()?.spawners?.firstOrNull()
                DropSources.Kind.CHEST -> DeadmanChestWorld.activeTimed()?.tile
                DropSources.Kind.GUARDIAN -> DeadmanChestWorld.activeTimed()?.tile
                DropSources.Kind.BARROWS -> Tile(3565, 3289)
                DropSources.Kind.GRUBBY -> GrubbyChest.TILE
                DropSources.Kind.KEY_CHEST -> gg.rsmod.plugins.content.bosses.giants.GiantLairs.byChest(source.key)?.gate ?: UnlockChests.byKey(source.key)?.tile
                // N462: the Jaltevas Pyramid entrance in the Necropolis (toa_necropolis.plugin.kts ENTRANCE).
                DropSources.Kind.TOA -> Tile(3357, 2711)
                // CoX: the entrance steps on Mount Quidamortem (cox_raid.plugin.kts, RAIDS_ENTRANCE_STEPS 29777 at 1232,3573).
                DropSources.Kind.COX -> Tile(1232, 3573)
                DropSources.Kind.TEMPOROSS -> gg.rsmod.plugins.content.activity.tempoross.TemporossLobby.DOCK
                // GIDSEN-DROPS-LOG-2812: any of the monster's ids - 54 entries had no map button because only the one shown was looked up.
                else -> (spawnOf(world, source.modelNpc) ?: source.npcs.asSequence().mapNotNull { spawnOf(world, it) }.firstOrNull())
                    ?: return ENTRANCES[source.name.lowercase()]?.takeIf { source.group == DropSources.Group.BOSSES }?.let { Place(it, 0, multi = false, safe = false, entrance = true) }
            } ?: return null
        return place(world, tile)
    }

    /**
     * Where "Show on map" looks: a Wilderness boss lair is on no world map (the client then falls back to the player), so its entrance on
     * the surface; every other place is itself.
     */
    fun mapTile(tile: Tile): Tile {
        val lair = WildernessLairs.LAIRS.firstOrNull { it.contains(tile) }
        val entrance = lair?.entrance ?: WildernessLairs.LAIR_ARRIVAL.entries.firstOrNull { it.value.regionId == tile.regionId }?.key ?: return tile
        return WildernessLairs.SURFACE.firstOrNull { it.id == entrance }?.tile ?: lair?.surfaceExit ?: tile
    }

    /** As above, for one entry: a lair that is on no world map (Cerberus, the Corporeal Beast) shows the way in ([ENTRANCES]). */
    fun mapTile(world: World, source: DropSources.Source, place: Place): Tile {
        val tile = mapTile(place.tile)
        return if (WorldMapAreas.visible(world, tile) != null) tile else ENTRANCES[source.name.lowercase()] ?: tile
    }

    /** The part of the world an imported monster lives in, for the name of its entry ([DropSources.Source.title]); null = nowhere special. */
    fun land(tile: Tile): String? =
        when {
            tile.x in KOUREND_X && tile.z % 6400 in KOUREND_Z -> "Kourend"
            runCatching { tile.getWildernessLevel() > 0 }.getOrDefault(false) || WildernessLairs.LAIRS.any { it.contains(tile) } -> "Wilderness"
            else -> null
        }

    /** Great Kourend and Kebos; its dungeons lie 6400 tiles further north. */
    private val KOUREND_X = 1150..1920
    private val KOUREND_Z = 3390..4030

    fun inWilderness(world: World, npcId: Int): Boolean = spawnOf(world, npcId)?.let { runCatching { it.getWildernessLevel() > 0 }.getOrDefault(false) } ?: false
}
