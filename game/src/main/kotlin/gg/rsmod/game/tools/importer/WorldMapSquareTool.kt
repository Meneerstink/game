package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ObjectDef
import java.io.ByteArrayOutputStream
import java.io.File
import gg.rsmod.game.tools.importer.WildernessDungeonsMapTool.Chunk
import gg.rsmod.game.tools.importer.WildernessDungeonsMapTool.Details

/**
 * Puts imported land on the world map (owner 23-12: 'onze worldmap moet precies goed zijn'). The map never reads the landscape: a square
 * shows only through a projection in `details`, a prebuilt record in `<map>/area` and labels in `<map>_staticelements` (index 23). A
 * [Batch] names the squares and the labels; everything else comes from the landscape in the cache, so it can be run again after a map change.
 *
 * **Object ids above 65535.** A record stores an object id in two bytes and every imported OSRS object lies above that. The client only
 * uses the definition behind the id: map scene (with size), map icon, and red or white for a wall ([standIn]). So such an object is written as
 * the lowest 667 object with those same values. An icon no 667 object carries becomes a static element.
 *
 * **Labels, links, projections** are the OSRS ones, read from index 19 of the OSRS cache (group `compositemap`: elements with their tiles;
 * `details`: the display position). Element ids are the first free ones at apply time; a label already on its tile is left alone.
 *
 * Usage: `<batch or group>... [--apply]`; servers stopped, like every cache tool. Several names run one after the other.
 */
object WorldMapSquareTool {
    /** Label text (`<br>` allowed), OSRS size (0 small .. 2 large), OSRS tile. */
    class Label(val text: String, val size: Int, val x: Int, val z: Int, val level: Int = 0)

    /** An OSRS 'Open Map' icon at ([x], [z]) that opens the map at ([toX], [toZ]); [surface] = it stands on the surface map. */
    class Link(val x: Int, val z: Int, val toX: Int, val toZ: Int, val surface: Boolean = false)

    /** The icon of an object the server places at run time, so the landscape does not hold it. */
    class LocIcon(val loc: Int, val x: Int, val z: Int)

    /** Name, title and opening tile of a map that does not exist in 667. */
    class NewMap(val title: String, val originX: Int, val originZ: Int)

    class Batch(
        val map: String,
        val chunks: List<Chunk>,
        val labels: List<Label> = emptyList(),
        val links: List<Link> = emptyList(),
        val icons: List<LocIcon> = emptyList(),
        val newMap: NewMap? = null,
        /** Main map: the squares already have a projection, only the records are written. */
        val projected: Boolean = false,
        /** Pieces taken off the map (land that moves to another place); the squares they covered become open sea again. */
        val drop: List<Chunk> = emptyList(),
        /** Display squares without land inside the map's new outline: open sea in the colour of the batch's own coast. */
        val sea: List<Pair<Int, Int>> = emptyList(),
    )

    /** Whole squares at their own place on the map. */
    fun squares(vararg squares: Pair<Int, Int>): List<Chunk> = squares.map { (x, z) -> moved(x, z, x * 64, z * 64) }

    /** Square [x], [z] drawn with its south-west corner on display tile ([dx], [dz]). */
    fun moved(
        x: Int,
        z: Int,
        dx: Int,
        dz: Int,
    ) = Chunk(0, x * 64, z * 64, x * 64 + 63, z * 64 + 63, dx, dz, dx + 63, dz + 63)

    val BATCHES: Map<String, Batch> =
        mapOf(
            "zul-andra" to Batch("main", squares(34 to 47, 35 to 47), listOf(Label("Zul-Andra", 0, 2201, 3068)), projected = true),
            "ungael" to Batch("main", squares(35 to 63), listOf(Label("Ungael", 0, 2272, 4066)), projected = true),
            "kraken-surface" to Batch("main", emptyList(), listOf(Label("Kraken<br>Cove", 0, 2272, 3602)), icons = listOf(LocIcon(72399, 2278, 3611)), projected = true),
            // OSRS shows the lair (source rows 1224-1279) on its Taverley map at 2656, 9856.
            "cerberus" to Batch("taverley_dungeon", listOf(Chunk(0, 1280, 1224, 1343, 1279, 2656, 9856, 2719, 9911))),
            "kraken" to Batch("stronghold_underground", squares(35 to 156), links = listOf(Link(2275, 9987, 2278, 3611)),
                newMap = NewMap("Stronghold Underground", 2275, 9995)),
            // The 667 Yanille map keeps its own rooms at 24-143, 40-127; the smoke devils' two squares go to its right.
            "thermy" to Batch("yanille_dungeon", listOf(moved(36, 147, 192, 64), moved(37, 147, 256, 64)),
                listOf(Label("Smoke devils", 0, 2408, 9438), Label("Thermonuclear<br>Smoke Devil", 0, 2362, 9456)), listOf(Link(2404, 9414, 2412, 3061))),
            // OSRS draws 46..48 x 74..76; the top row holds no land in either game.
            "sire" to Batch("the_abyss", WorldMapOsrsBatches.ABYSS_PIECES, WorldMapOsrsBatches.ABYSS_LABELS, newMap = NewMap("The Abyss", 3040, 4832)),
            // Great Kourend and Kebos where OSRS has them, west of the 667 map (it began at 2048). The four Kebos squares and Watson's
            // house leave the south-west corner (KebosWorldMapTool put them there while Kourend did not exist here).
            "kourend" to Batch("main", WorldMapOsrsBatches.KOUREND_PIECES, WorldMapOsrsBatches.KOUREND_LABELS,
                links = listOf(Link(1696, 3865, 1719, 10101), Link(1563, 3791, 1617, 10101), Link(1470, 3653, 1650, 9987)),
                drop = listOf(KebosWorldMapTool.chunk(), KebosWorldMapTool.watsonChunk()),
                sea = (17..38).flatMap { x -> (39..64).map { z -> x to z } }),
            "kebos-underground" to Batch("kebos_underground", WorldMapOsrsBatches.KEBOS_UNDERGROUND_PIECES, WorldMapOsrsBatches.KEBOS_UNDERGROUND_LABELS,
                listOf(Link(1312, 10188, 1311, 3806), Link(1305, 9974, 1309, 3574)), newMap = NewMap("Kebos Underground", 1266, 10206)),
            "kourend-underground" to Batch("kourend_underground", WorldMapOsrsBatches.KOUREND_UNDERGROUND_PIECES, WorldMapOsrsBatches.KOUREND_UNDERGROUND_LABELS,
                listOf(Link(1719, 10102, 1696, 3865), Link(1617, 10102, 1563, 3791), Link(1650, 9986, 1470, 3653), Link(1830, 9973, 1702, 3575),
                    Link(1800, 9968, 1670, 3569)),
                newMap = NewMap("Kourend Underground", 1664, 10048)),
            // KOUREND-RESTEN-2512: after region batch 'kourend-dungeons'.
            "kourend-dungeons" to Batch("kourend_underground", WorldMapOsrsBatches.KOUREND_DUNGEON_PIECES, WorldMapOsrsBatches.KOUREND_DUNGEON_LABELS,
                listOf(Link(1432, 9914, 1421, 3587), Link(1646, 9849, 1644, 3449), Link(1597, 9900, 1601, 3506))),
            "osrs-names" to Batch("main", emptyList(), WorldMapOsrsBatches.MAIN_LABELS, projected = true),
            // WERELDKAART-ONDERZOEK-2312 (owner 23-12 choice 2: rebuild the outdated squares): the Necropolis, Larran's ship and three coast
            // squares whose floor changed after their picture was made. Grand Exchange, Falador and east Varrock stay: there the picture
            // shows paving where the landscape has a hidden floor under an object, a rebuild would draw black spots.
            "outdated-2312" to Batch("main", squares(51 to 42, 52 to 42, 52 to 43, 53 to 43, 47 to 61, 35 to 48, 43 to 49, 41 to 53), projected = true),
            // Ruins of Unkah and the Tempoross dock (region batch 'tempoross-unkah', 25-12) came after the map work: open sea until now.
            "unkah" to Batch("main", squares(48 to 43, 48 to 44, 49 to 43, 49 to 44),
                listOf(Label("Ruins of<br>Unkah", 1, 3171, 2841), Label("Sea Spirit<br>Dock", 0, 3123, 2839), Label("The Storm<br>Tempor", 1, 3082, 2878)), projected = true),
        )

    /** Everything KOUREND-WERELDKAART-ONTBREEKT-2412 adds, in the order it has to be written. */
    val GROUPS = mapOf(
        "osrs-2412" to listOf("kourend", "kebos-underground", "kourend-underground", "sire", "ungael", "osrs-names"),
        // Everything again after a landscape change (run 25-12: floors and water of the imported squares).
        "refresh-2512" to listOf("kourend", "kebos-underground", "kourend-underground", "sire", "ungael", "zul-andra", "outdated-2312"),
        // 26-12: Unkah for the first time, and the Kourend squares whose land changed after the last run.
        "refresh-2612" to listOf("unkah", "kourend", "kourend-underground", "kourend-dungeons"),
    )

    private const val MAX_ID = 0xFFFF
    private const val INDEX = FeroxWorldMapTool.WORLD_MAP_INDEX
    private const val ELEMENTS = FeroxWorldMapTool.MAP_ELEMENT_GROUP
    private const val CONFIG = FeroxWorldMapTool.CONFIG_INDEX

    private fun wall(type: Int) = type == 0 || type == 2 || type == 3 || type == 9

    /** Everything the client map reads of an object. */
    private data class Look(val scene: Int, val element: Int, val width: Int, val length: Int, val interactive: Boolean)

    private fun look(
        def: ObjectDef,
        type: Int,
        scene: Boolean = true,
        element: Boolean = true,
        size: Boolean = true,
    ): Look {
        val s = if (scene) def.mapScene else -1
        val sized = size && s != -1
        return Look(s, if (element) def.mapElement else -1, if (sized) def.width else 0, if (sized) def.length else 0, wall(type) && s == -1 && def.interactive)
    }

    /** The lowest 667 object the map draws exactly like an imported one. */
    class StandIns(private val def: (Int) -> ObjectDef?) {
        private val candidates by lazy { (0..MAX_ID).mapNotNull { id -> def(id)?.takeIf { it.transforms == null && !it.mapSceneTurns }?.let { id to it } } }
        private val found = HashMap<Pair<Look, Boolean>, Int?>()

        fun of(
            id: Int,
            type: Int,
            element: Boolean = true,
        ): Int? {
            if (id <= MAX_ID) return id
            val d = def(id) ?: return null
            check(!d.mapSceneTurns) { "object $id turns its map scene" }
            return find(look(d, type, element = element), type, true) ?: find(look(d, type, element = element, size = false), type, false)
        }

        private fun find(
            wanted: Look,
            type: Int,
            size: Boolean,
        ): Int? = found.getOrPut(wanted to wall(type)) { candidates.firstOrNull { look(it.second, type, size = size) == wanted }?.first }
    }

    /** One display square: its floors and objects gathered from the source squares, and icons that need a static element (source tile). */
    class Square(val x: Int, val z: Int, val tiles: Rev667TileMap, val locs: List<Rev667Loc>, val loose: List<Triple<Int, Int, Int>>)

    fun compose(
        displayX: Int,
        displayZ: Int,
        chunks: List<Chunk>,
        def: (Int) -> ObjectDef?,
        standIns: StandIns,
        land: (Int, Int) -> Pair<Rev667TileMap, List<Rev667Loc>>?,
    ): Square {
        val tiles = Rev667TileMap()
        val locs = ArrayList<Rev667Loc>()
        val loose = ArrayList<Triple<Int, Int, Int>>()
        for (c in chunks) {
            for (sx in c.sx1 / 64..c.sx2 / 64) for (sz in c.sz1 / 64..c.sz2 / 64) {
                val (from, objects) = land(sx, sz) ?: continue
                fun local(lx: Int, lz: Int): Pair<Int, Int>? {
                    val x = sx * 64 + lx
                    val z = sz * 64 + lz
                    if (x !in c.sx1..c.sx2 || z !in c.sz1..c.sz2) return null
                    val dx = x - c.sx1 + c.dx1 - displayX * 64
                    val dz = z - c.sz1 + c.dz1 - displayZ * 64
                    return if (dx in 0..63 && dz in 0..63) dx to dz else null
                }
                for (lx in 0..63) for (lz in 0..63) local(lx, lz)?.let { (x, z) -> tiles.tiles[0][x][z].copyFrom(from.tiles[c.level][lx][lz]) }
                objects.forEach { o ->
                    if (o.plane != c.level || !FeroxWorldMapTool.shown(o, def)) return@forEach
                    val (x, z) = local(o.localX, o.localZ) ?: return@forEach
                    val whole = standIns.of(o.id, o.type)
                    if (whole == null) loose += Triple(def(o.id)!!.mapElement, sx * 64 + o.localX, sz * 64 + o.localZ)
                    val id = whole ?: standIns.of(o.id, o.type, element = false) ?: error("no 667 object with map scene ${def(o.id)!!.mapScene} (object ${o.id})")
                    locs += Rev667Loc(id, x, z, 0, o.type, o.rotation)
                }
            }
        }
        // An object that only had its loose icon is not drawn itself.
        return Square(displayX, displayZ, tiles, locs.filter { FeroxWorldMapTool.shown(it, def) }, loose.filter { it.first != -1 })
    }

    /** A square's landscape as the map shows it: [NecropolisWorldMapTool.lowerFlaggedFloors] brings bridge floors down. */
    fun landReader(
        library: CacheLibrary,
        keys: Map<Int, IntArray>,
    ): (Int, Int) -> Pair<Rev667TileMap, List<Rev667Loc>>? {
        val cache = HashMap<Pair<Int, Int>, Pair<Rev667TileMap, List<Rev667Loc>>?>()
        return { x, z ->
            cache.getOrPut(x to z) {
                if (library.index(Rev667RegionProbeTool.MAP_INDEX).archive("m${x}_$z") == null) null
                else FeroxWorldMapTool.landscape(library, keys, x, z).also { NecropolisWorldMapTool.lowerFlaggedFloors(it.first) }
            }
        }
    }

    fun displaySquares(chunks: List<Chunk>): List<Pair<Int, Int>> =
        chunks.flatMap { c -> (c.dx1 / 64..c.dx2 / 64).flatMap { x -> (c.dz1 / 64..c.dz2 / 64).map { z -> x to z } } }.distinct()

    fun labelElement(label: Label): ByteArray =
        ByteArrayOutputStream().use { out ->
            out.write(3); out.write(label.text.toByteArray(Charsets.ISO_8859_1)); out.write(0)
            out.write(6); out.write(label.size)
            out.write(4); repeat(3) { out.write(0xFF) }
            out.write(8); out.write(1)
            out.write(19); out.write(950 ushr 8); out.write(950 and 0xFF)
            out.write(0)
            out.toByteArray()
        }

    private fun overlap(
        a: Chunk,
        b: Chunk,
    ) = a.dx1 <= b.dx2 && b.dx1 <= a.dx2 && a.dz1 <= b.dz2 && b.dz1 <= a.dz2

    private fun mutations(
        library: CacheLibrary,
        name: String,
        batch: Batch,
    ): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        val def = FeroxWorldMapTool.objectDefs(library)
        val index = library.index(INDEX)
        val groups = index.archives().size.let { index.archives().maxOf { a -> a.id } }
        val areaGroup = index.archive(batch.map)
        check((areaGroup == null) == (batch.newMap != null && index.archive(batch.map) == null)) { "map ${batch.map} does not exist and the batch does not describe it" }

        // 1. details: which land belongs to this map
        val detailsGroup = index.archive("details")!!
        val details = detailsGroup.fileIds().associateWith { WildernessDungeonsMapTool.decodeDetails(library.data(INDEX, detailsGroup.id, it)!!) }
        val present = details.entries.firstOrNull { it.value.file == batch.map }
        if (!batch.projected) {
            val file = present?.key ?: (details.keys.maxOrNull()!! + 1)
            val template = details.values.first { it.file == "slayer_cave" }
            val old = present?.value ?: batch.newMap!!.let { Details(batch.map, it.title, (it.originX shl 14) or it.originZ, template.colour, template.enabled, template.zoom, template.unknown, emptyList()) }
            val kept = old.chunks.filter { c -> batch.drop.none { it.toString() == c.toString() } }
            val fresh = batch.chunks.filter { c -> kept.none { it.toString() == c.toString() } }
            fresh.forEach { c -> (kept + fresh.filter { it !== c }).firstOrNull { overlap(it, c) }?.let { error("$c overlaps $it on ${batch.map}") } }
            fresh.flatMap { it.sourceSquares() }.forEach { s ->
                details.values.filter { it !== old }.forEach { d -> d.chunks.firstOrNull { s in it.sourceSquares() && it.level == 0 }?.let { println("NOTE square $s is also on map ${d.file}: $it") } }
            }
            if (fresh.isNotEmpty() || kept.size != old.chunks.size) {
                val bytes = Details(old.file, old.name, old.origin, old.colour, old.enabled, old.zoom, old.unknown, kept + fresh).encode()
                check(kept.size + fresh.size < 256) { "too many projections" }
                old.chunks.filter { it !in kept }.forEach { println("PROJECTION ${batch.map} dropped: $it") }
                fresh.forEach { println("PROJECTION ${batch.map}: $it") }
                out += CacheMutation(INDEX, detailsGroup.id, file, bytes, "world map $name details", present?.let { CacheItemProbeTool.sha1(library.data(INDEX, detailsGroup.id, it.key)!!) })
            }
        }

        // 2. area: the picture of each square
        val keys = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))
        val land = landReader(library, keys)
        val standIns = StandIns(def)
        val areaId = areaGroup?.id ?: (groups + 1)
        val areaFile = areaGroup?.file("area")?.id ?: 0
        val current = areaGroup?.let { library.data(INDEX, it.id, areaFile)!! } ?: byteArrayOf(0, 0)
        val area = FeroxWorldMapTool.parse(current)
        val built = displaySquares(batch.chunks).associateWith { (x, z) -> compose(x, z, batch.chunks, def, standIns, land) }
        val records = ByteArrayOutputStream()
        records.write(current, 0, area.records.minOfOrNull { it.start } ?: current.size)
        fun encode(s: Square) = FeroxWorldMapTool.encodeSquare(s.x, s.z, s.tiles, s.locs, area, def)
        // Open sea: a square that lost its land gets the 667 sea next to it, a new square beside the batch's land that land's own sea.
        val dropped = displaySquares(batch.drop).filter { it !in built }.toSet()
        val oldSea by lazy {
            area.records.filter { it.square && (it.x to it.z) !in dropped }.sortedBy { r -> dropped.minOf { kotlin.math.abs(it.first - r.x) + kotlin.math.abs(it.second - r.z) } }
                .firstNotNullOfOrNull { r -> KebosWorldMapTool.uniformBody(current.copyOfRange(r.start, r.end)) } ?: error("no open sea on ${batch.map}")
        }
        val newSea by lazy {
            val coast = built.values.filter { s -> listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) -> (s.x + dx to s.z + dz) !in built } }
            val tile = coast.flatMap { s -> s.tiles.tiles[0].flatMap { it.toList() } }.filter { it.overlayShape == 0 }
                .groupingBy { it.underlayId to it.overlayId }.eachCount().maxByOrNull { it.value }?.key ?: error("no coast to take the sea from")
            println("SEA ${batch.map}: underlay ${tile.first} overlay ${tile.second}")
            Rev667TileMap().also { map -> map.tiles[0].forEach { row -> row.forEach { it.underlayId = tile.first; it.overlayId = tile.second } } }
        }
        fun seaRecord(x: Int, z: Int) = FeroxWorldMapTool.encodeSquare(x, z, newSea, emptyList(), area, def)
        area.records.sortedBy { it.start }.forEach { r ->
            val square = built[r.x to r.z]
            if (square != null) {
                check(r.square) { "display square ${r.x}_${r.z} is stored as chunks" }
                records.write(encode(square))
            } else if (r.x to r.z in dropped) {
                check(r.square) { "display square ${r.x}_${r.z} is stored as chunks" }
                records.write(0); records.write(r.x); records.write(r.z); records.write(oldSea)
            } else {
                records.write(current, r.start, r.end - r.start)
            }
        }
        built.filter { (at, _) -> area.records.none { it.x == at.first && it.z == at.second } }.values.forEach { records.write(encode(it)) }
        val sea = batch.sea.filter { at -> at !in built && area.records.none { it.x == at.first && it.z == at.second } }
        sea.forEach { (x, z) -> records.write(seaRecord(x, z)) }
        if (sea.isNotEmpty() || dropped.isNotEmpty()) println("SEA ${batch.map}: ${sea.size} new squares, ${dropped.size} squares back to sea")
        val updated = records.toByteArray()
        FeroxWorldMapTool.parse(updated)
        built.values.forEach { s ->
            val floor = (0..63).sumOf { x -> (0..63).count { z -> s.tiles.tiles[0][x][z].let { t -> t.underlayId != 0 || t.overlayId != 0 } } }
            println("SQUARE ${batch.map} ${s.x}_${s.z}: floor=$floor objects=${s.locs.size} loose icons=${s.loose}")
            if (floor == 0) println("NOTE square ${s.x}_${s.z} holds no floor")
        }
        // OSRS lays bare rock too (a Karuulm floor that only exists one level up); a batch without any floor read the wrong land.
        check(built.isEmpty() || built.values.any { s -> s.tiles.tiles[0].any { row -> row.any { it.underlayId != 0 || it.overlayId != 0 } } }) { "no floor in any square of $name" }
        if (!updated.contentEquals(current)) {
            out += CacheMutation(INDEX, areaId, areaFile, updated, "world map $name area", areaGroup?.let { CacheItemProbeTool.sha1(current) },
                groupName = if (areaGroup == null) batch.map else null, fileName = if (areaGroup == null) "area" else null)
        }

        // 3. labels, icons and links
        val staticName = "${batch.map}_staticelements"
        val staticGroup = index.archive(staticName)
        val statics = staticGroup?.let { g -> g.fileIds().associateWith { library.data(INDEX, g.id, it)!! } }.orEmpty()
        val staticId = staticGroup?.id ?: (groups + (if (areaGroup == null) 2 else 1))
        var staticFile = (statics.keys.maxOrNull() ?: -1) + 1
        fun elementOf(d: ByteArray) = ((d[4].toInt() and 0xFF) shl 8) or (d[5].toInt() and 0xFF)
        fun place(element: Int, x: Int, z: Int, level: Int, note: String) {
            val entry = MansionMapIconTool.staticEntry(element, x, z, level)
            if (statics.values.any { it.contentEquals(entry) }) return println("IN PLACE $note")
            println("ELEMENT $element at $x, $z: $note")
            out += CacheMutation(INDEX, staticId, staticFile++, entry, "world map $name $note", null, groupName = if (staticGroup == null) staticName else null)
        }
        val elementIds = library.index(CONFIG).archive(ELEMENTS)!!.fileIds().toSet()
        var nextElement = elementIds.maxOrNull()!! + 1
        val madeLabels = HashMap<String, Int>()
        batch.labels.forEach { l ->
            val bytes = labelElement(l)
            val element = madeLabels.getOrPut(l.text) {
                elementIds.sorted().firstOrNull { library.data(CONFIG, ELEMENTS, it)!!.contentEquals(bytes) }
                    ?: nextElement++.also { out += CacheMutation(CONFIG, ELEMENTS, it, bytes, "world map label '${l.text}'", null) }
            }
            place(element, l.x, l.z, l.level, "label '${l.text}'")
        }
        built.values.flatMap { it.loose }.forEach { (element, x, z) -> place(element, x, z, 0, "icon") }
        batch.icons.forEach { i ->
            val element = def(i.loc)?.mapElement ?: -1
            if (element == -1) println("NOTE object ${i.loc} has no map icon") else place(element, i.x, i.z, 0, "icon of object ${i.loc}")
        }
        val scripts = library.index(WildernessMapOsrsTool.SCRIPT_INDEX)
        var nextScript = scripts.archives().maxOf { it.id } + 1
        batch.links.forEach { l ->
            val coordBytes = MansionMapIconTool.staticEntry(0, l.x, l.z, 0).copyOf(4)
            if (statics.values.any { it.copyOf(4).contentEquals(coordBytes) }) return@forEach println("IN PLACE link at ${l.x}, ${l.z}")
            val element = nextElement++
            val template = library.data(CONFIG, ELEMENTS, if (l.surface) WildernessMapOsrsTool.UP_TEMPLATE else WildernessMapOsrsTool.DOWN_TEMPLATE)!!
            out += CacheMutation(CONFIG, ELEMENTS, element, WildernessMapLinkIconTool.patched(template, WildernessMapLinkIconTool.spriteFor(l.surface)), "world map link icon", null)
            val script = library.data(WildernessMapOsrsTool.SCRIPT_INDEX, WildernessMapOsrsTool.LINK_SCRIPT_TEMPLATE, 0)!!
            out += CacheMutation(WildernessMapOsrsTool.SCRIPT_INDEX, nextScript++, 0,
                WildernessMapOsrsTool.linkScript(script, WildernessMapOsrsTool.coord(0, 3045, 10329), WildernessMapOsrsTool.coord(0, l.toX, l.toZ)),
                "Open Map of element $element -> ${l.toX}, ${l.toZ}", null, groupNameHash = WildernessMapOsrsTool.OP_MAPELEMENT1 or (element shl 10))
            place(element, l.x, l.z, 0, "link to ${l.toX}, ${l.toZ}")
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val names = args.filter { !it.startsWith("--") }.flatMap { GROUPS[it] ?: listOf(it) }
        require(names.isNotEmpty()) { "Usage: <batch or group>... [--apply]; batches: ${BATCHES.keys}, groups: ${GROUPS.keys}" }
        // One transaction per batch: a later batch counts on the ids the earlier one took.
        names.forEach { name ->
            println("BATCH $name")
            run(name, BATCHES[name] ?: error("Unknown batch $name; batches: ${BATCHES.keys}"), "--apply" in args)
        }
    }

    private fun run(
        name: String,
        batch: Batch,
        apply: Boolean,
    ) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = try { mutations(library, name, batch) } finally { library.close() }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return println("DRY_RUN transaction=${transaction.id} (nothing written)")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} skipped=${applied.skipped} VERIFY_OK")
    }
}
