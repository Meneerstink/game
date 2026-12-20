package gg.rsmod.plugins.api.ext

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World

fun Tile.isMulti(world: World): Boolean {
    // ROOT_CAUSES #142 (2026-10-02): "instances keep multi.yml" (above), but instances are allocated at x >= 6400, z < 4500, which
    // the Deadman surface map below "covers" and never lists - so every instance (Pest Control islands, Fight Caves) was
    // single-combat and FightCaves' addMultiCombatRegion workaround never applied. An instance is a copy of real chunks: it is
    // multi where multi.yml (or a region an activity registered) makes its source or the instance region multi.
    world.instanceAllocator.getMap(this)?.let { map ->
        if (world.getMultiCombatRegions().contains(regionId) || world.getMultiCombatChunks().contains(chunkCoords.hashCode())) return true
        val source = instanceSource(map, this) ?: return false
        return world.getMultiCombatRegions().contains(source.regionId) || world.getMultiCombatChunks().contains(source.chunkCoords.hashCode())
    }
    gg.rsmod.plugins.content.areas.wilderness.ClanWarsFfaCombat.classification(this)?.let { return it }
    // Owner decision 2026-09-27: the surface follows the tile-exact OSRS Deadman: Annihilation multicombat map; dungeons and
    // instances keep data/cfg/areas/multi.yml (MultiCombatZones).
    val zones = gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones
    if (zones.loaded && zones.covers(x, z)) return zones.contains(x, z)
    val region = regionId
    val chunk = chunkCoords.hashCode()
    return world.getMultiCombatChunks().contains(chunk) || world.getMultiCombatRegions().contains(region)
}

val wildernessRegionIds =
    listOf(
        11831,
        11832,
        11833,
        11834,
        11835,
        11836,
        11837,
        12087,
        12088,
        12089,
        12090,
        12091,
        12092,
        12093,
        12190,
        // N573: Edgeville Dungeon north of the Wilderness boundary. The approach is excluded below.
        12443,
        12444,
        12343,
        12344,
        12345,
        12346,
        12347,
        12348,
        12349,
        12445,
        12446,
        12599,
        12600,
        12601,
        12602,
        12603,
        12604,
        12605,
        // N522 bundle 3: the imported OSRS Revenant Caves (underground level 17-40).
        12701,
        12702,
        12703,
        12855,
        12856,
        12857,
        12858,
        12859,
        12860,
        12861,
        // N522 bundle 3: the imported OSRS Revenant Caves (east half).
        12957,
        12958,
        12959,
        // N522: the imported OSRS Scorpion Pit (Scorpia), underground level 53-55.
        12961,
        // N522 bundle 4a: the OSRS Silk Chasm (Venenatis) and the Escape Caves.
        13727,
        13472,
        // N522 bundle 4b: the OSRS Web Chasm (Spindel) - far from the Wilderness coordinates, level 29 ([FIXED_WILDERNESS_LEVELS]).
        6580,
        // N522 (2026-11-04): Callisto's Den, Vet'ion's Rest, Hunter's End, Skeletal Tomb ([FIXED_WILDERNESS_LEVELS]).
        13473,
        13215,
        7092,
        7604,
        13111,
        13112,
        13113,
        13114,
        13115,
        13116,
        13117,
        13367,
        13368,
        13369,
        13370,
        13371,
        13372,
        13373,
        // DUNGEON-3005-WILDY-1812: Darkan WildernessController.java:233-244 RANGES {3008,3071,10240,10367} Deep Wilderness Dungeon
        // + {2988,3009,10337,10366} the pit under the Wilderness Agility Course (3005,10362). Level = (z-9920)/8+1 like Darkan :258-261.
        11937,
        12192,
        12193,
    )

/**
 * Deadman PvP guards plan (2026-09-16) root-cause fix: the previous version only excluded `z <=
 * 3524` and then unconditionally treated every `z > 6400` as the underground copy with no upper
 * bound and no final clamp, so any tile in a listed region but outside the real surface/
 * underground Wilderness height ranges (e.g. the unused 3525-6400 underground gap, or past the
 * top of either real range) produced an unbounded, sometimes negative, number - the reported
 * "-2 or other nonsense values". Both project reference donors independently bound this by an
 * explicit y-coordinate (here: `z`) range per zone and clamp the result:
 * - `Donors/void/game/src/main/kotlin/content/area/wilderness/Wilderness.kt` (same 9920
 *   underground offset already used here): surface `y in 3525..3967`, underground
 *   `y in 9920..10367`, final `coerceIn(0..60)`.
 * - `Donors/Novite/.../Wilderness.java` `getWildLevel` uses two separate underground ranges
 *   (`y 10302..10357` offset 9912, and `y 10050..10179` offset 10048/level+17) instead of one.
 * SOURCE_CONFLICT: the two donors disagree on the exact underground range/offset (void: one
 * continuous 9920-10367 range; Novite: two distinct sub-ranges with different offsets). This fix
 * adopts void's single-range model since it already shares this codebase's existing 9920
 * underground offset constant; the Novite alternative is recorded here, not silently discarded,
 * in case real revision-667 map geometry differs - see the M1 handoff for the open note.
 */
/**
 * Wilderness squares whose level does not follow from their coordinates. OSRS Wiki "Web Chasm": "The Web Chasm interior has been
 * adjusted to level 29 Wilderness, to match the entrance."
 */
// The boss lairs have one Wilderness level each (OSRS Wiki infobox "wilderness"): Web Chasm 29, Silk Chasm 35, Callisto's Den 40,
// Vet'ion's Rest 35, Hunter's End 21, Skeletal Tomb 21.
val FIXED_WILDERNESS_LEVELS = mapOf(6580 to 29, 13727 to 35, 13473 to 40, 13215 to 35, 7092 to 21, 7604 to 21)

fun Tile.getWildernessLevel(): Int {
    if (!wildernessRegionIds.contains(regionId)) {
        return 0
    }
    FIXED_WILDERNESS_LEVELS[regionId]?.let { return it }
    // Darkan WildernessController: the Edgeville Dungeon approach stays outside the Wilderness through z=9922.
    if (x in 3129..3135 && z in 9920..9922) return 0
    val level =
        when (z) {
            in 3525..3967 -> (z - 3520) / 8 + 1
            in 9920..10367 -> (z - 9920) / 8 + 1
            else -> 0
        }
    return level.coerceIn(0, 60)
}

/** The real map tile an instance tile was copied from (chunk-exact; tile-exact for unrotated chunks), or null for an empty chunk. */
fun instanceSource(
    map: gg.rsmod.game.model.instance.InstancedMap,
    tile: Tile,
): Tile? {
    val cx = (tile.x - map.area.bottomLeftX) shr 3
    val cz = (tile.z - map.area.bottomLeftZ) shr 3
    val chunk = map.chunks.values[gg.rsmod.game.model.instance.InstancedChunkSet.getCoordinates(cx, cz, tile.height)] ?: return null
    val base = Tile.fromRotatedHash(chunk.packed)
    return if (chunk.rot == 0) base.transform(tile.x and 7, tile.z and 7) else base.transform(3, 3)
}
