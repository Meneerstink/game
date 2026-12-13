import com.displee.cache.CacheLibrary;
import gg.rsmod.game.tools.importer.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Read-only candidate scan. Run with the installed game's library jars on the classpath. */
class OsrsRegionVisualAudit {
    private static final Rev667RegionProbeTool REGIONS = Rev667RegionProbeTool.INSTANCE;

    public static void main(String[] args) throws Exception {
        var squares = new TreeMap<Integer, Map<Integer, String>>();
        var inventory = Files.readAllLines(Path.of(args[0]));
        for (String line : inventory.subList(1, inventory.size())) {
            var columns = line.split("\t", -1);
            int square = Integer.parseInt(columns[0]);
            var sources = squares.computeIfAbsent(square, ignored -> new TreeMap<>());
            if (!columns[3].isBlank()) {
                int source = Integer.parseInt(columns[3]);
                if (columns[1].equals("master")) sources.put(source, columns[2]);
                else sources.putIfAbsent(source, columns[4].split(" ", 2)[0] + " (journal)");
            }
        }
        var cache = new CacheLibrary(args[1], false, null);
        var keys = REGIONS.loadKeys(new File(args[3]));
        var meshes = new HashMap<Integer, MeshReport>();
        var modelIds = new HashMap<Integer, Map<Integer, ? extends List<Integer>>>();
        try (var source = new ModernCacheReader(new File(args[2]))) {
            var sourceFloors = new HashMap<Integer, ModernOverlayDef>();
            for (var entry : source.files(2, 4).entrySet()) {
                sourceFloors.put(entry.getKey() + 1, ModernFloorDefs.INSTANCE.decodeOverlay(entry.getValue()));
            }
            var localFloors = FeroxImportTool.INSTANCE.decodeLocalFloors(cache, 4, Rev667FloorCodec.INSTANCE::decodeOverlay);
            System.out.println("square\tarea\tsource\tmissingOverlay\taddedOverlay\tchangedShape\tundefinedOverlay\tdifferentOcclusion\tnoSource\tlocsReadable\tlocsWithoutMesh\thorizontalOverlapPairs\tflatGroundCandidates\tfirstOverlap\tfirstOverlayDifference");
            for (var entry : squares.entrySet()) {
                int square = entry.getKey();
                if (args.length > 4 && square != Integer.parseInt(args[4])) continue;
                var name = (square >> 8) + "_" + (square & 255);
                var mapBytes = REGIONS.regionGroupData(cache, "m" + name, null);
                if (mapBytes == null) {
                    System.err.println("Missing local tile map " + square);
                    continue;
                }
                var map = Rev667TileCodec.INSTANCE.decode(mapBytes).getTiles();
                var locs = REGIONS.regionGroupData(cache, "l" + name, keys.get(square));
                if (locs == null && keys.containsKey(square)) locs = REGIONS.regionGroupData(cache, "l" + name, null);
                long overlapping = 0;
                int unchecked = 0;
                int floorCandidates = 0;
                String first = "";
                if (locs != null) {
                    for (var loc : Rev667LocCodec.INSTANCE.decode(locs)) {
                        int shape = loc.getType() == 11 ? 10 : loc.getType();
                        var ids = modelIds.computeIfAbsent(loc.getId(), id -> locModels(cache, id)).get(shape);
                        if (ids == null || ids.isEmpty()) {
                            unchecked++;
                            continue;
                        }
                        for (int id : new java.util.LinkedHashSet<>(ids)) {
                            var mesh = meshes.computeIfAbsent(id, model -> measure(cache, model));
                            if (!mesh.readable) unchecked++;
                            if (mesh.overlapPairs > 0 && first.isEmpty()) {
                                first = String.format("%d/%d/%d loc=%d model=%d", loc.getPlane(), loc.getLocalX(),
                                    loc.getLocalZ(), loc.getId(), id);
                            }
                            overlapping += mesh.overlapPairs;
                            if (loc.getType() == 22 && mesh.hasBaseFace && flatCoveredTile(map, loc)) floorCandidates++;
                        }
                    }
                }
                var sources = entry.getValue();
                if (sources.isEmpty()) sources = Map.of(-1, "journal-only");
                for (var reference : sources.entrySet()) {
                    var raw = reference.getKey() < 0 ? null : source.file(5, reference.getKey(), 0);
                    int missing = 0, added = 0, shape = 0, undefined = 0, occlusion = 0;
                    String firstOverlay = "";
                    var tiles = raw == null ? null : ModernRegion.Companion.decodeTiles(raw);
                    for (int p = 0; p < 4; p++) {
                        for (int x = 0; x < 64; x++) {
                            for (int z = 0; z < 64; z++) {
                                var local = map[p][x][z];
                                var toFloor = localFloors.get((local.getOverlayId() & 255) - 1);
                                if (local.getOverlayId() != 0 && toFloor == null) undefined++;
                                if (tiles != null) {
                                    var original = tiles[p][x][z];
                                    var fromFloor = sourceFloors.get(original.getOverlayId() - 1);
                                    if (fromFloor != null && toFloor != null && fromFloor.getHideUnderlay() != toFloor.getOccludes()) occlusion++;
                                    boolean isMissing = original.getOverlayId() != 0 && local.getOverlayId() == 0;
                                    boolean isAdded = original.getOverlayId() == 0 && local.getOverlayId() != 0;
                                    boolean changedShape = original.getOverlayId() != 0 && local.getOverlayId() != 0 &&
                                        (original.getOverlayPath() != local.getOverlayShape() ||
                                        (original.getOverlayPath() != 0 && original.getOverlayRotation() != local.getOverlayRotation()));
                                    if (isMissing) missing++;
                                    if (isAdded) added++;
                                    if (changedShape) shape++;
                                    if (firstOverlay.isEmpty() && (isMissing || isAdded || changedShape)) {
                                        firstOverlay = String.format("%d/%d/%d", p, x, z);
                                    }
                                }
                            }
                        }
                    }
                    System.out.printf("%d\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%b\t%b\t%d\t%d\t%d\t%s\t%s%n",
                        square, reference.getValue(), reference.getKey(), missing, added, shape, undefined, occlusion, raw == null, locs != null,
                        unchecked, overlapping, floorCandidates, first, firstOverlay);
                }
            }
        } finally {
            cache.close();
        }
    }

    private static Map<Integer, ? extends List<Integer>> locModels(CacheLibrary cache, int id) {
        var data = cache.data(16, id >>> 8, id & 255);
        if (data == null) return Map.of();
        try {
            return Rev667LocType.Companion.decode(id, data).getModelsByShape();
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    private static boolean flatCoveredTile(Rev667Tile[][][] map, Rev667Loc loc) {
        int x = loc.getLocalX(), z = loc.getLocalZ();
        if (loc.getPlane() != 0 || x == 63 || z == 63) return false;
        var ground = map[0];
        var tile = ground[x][z];
        return tile.getHeight() >= 0 && (tile.getUnderlayId() != 0 || tile.getOverlayId() != 0) &&
            tile.getHeight() == ground[x + 1][z].getHeight() && tile.getHeight() == ground[x][z + 1].getHeight() &&
            tile.getHeight() == ground[x + 1][z + 1].getHeight();
    }

    private static MeshReport measure(CacheLibrary cache, int id) {
        var data = ModelArchive.INSTANCE.read(cache, id);
        if (data == null) return new MeshReport(false, false, 0);
        try {
            var mesh = Rev667ModelDecoder.INSTANCE.decode(data, true);
            var heights = new HashMap<Integer, List<Triangle>>();
            var y = mesh.getVertexY();
            for (int i = 0; i < mesh.getFaceCount(); i++) {
                int a = mesh.getFaceA()[i], b = mesh.getFaceB()[i], c = mesh.getFaceC()[i];
                if (y[a] != y[b] || y[a] != y[c]) continue;
                var face = new Triangle(mesh, a, b, c);
                if (face.winding != 0) heights.computeIfAbsent(y[a], ignored -> new ArrayList<>()).add(face);
            }
            long pairs = 0;
            for (var layer : heights.values()) {
                layer.sort(Comparator.comparingLong(face -> face.minX));
                for (int i = 0; i < layer.size(); i++) {
                    var first = layer.get(i);
                    for (int j = i + 1; j < layer.size() && layer.get(j).minX < first.maxX; j++) {
                        var second = layer.get(j);
                        if (first.winding == second.winding && first.overlaps(second)) pairs++;
                    }
                }
            }
            return new MeshReport(true, heights.containsKey(0), pairs);
        } catch (RuntimeException e) {
            return new MeshReport(false, false, 0);
        }
    }

    private static final class MeshReport {
        final boolean readable;
        final boolean hasBaseFace;
        final long overlapPairs;

        MeshReport(boolean readable, boolean hasBaseFace, long overlapPairs) {
            this.readable = readable;
            this.hasBaseFace = hasBaseFace;
            this.overlapPairs = overlapPairs;
        }
    }

    private static final class Triangle {
        final long[] x = new long[3];
        final long[] z = new long[3];
        final long minX, maxX;
        final int winding;

        Triangle(ModelData mesh, int a, int b, int c) {
            var vertices = new int[] { a, b, c };
            for (int i = 0; i < 3; i++) {
                x[i] = mesh.getVertexX()[vertices[i]];
                z[i] = mesh.getVertexZ()[vertices[i]];
            }
            minX = Math.min(x[0], Math.min(x[1], x[2]));
            maxX = Math.max(x[0], Math.max(x[1], x[2]));
            winding = Long.signum((x[1] - x[0]) * (z[2] - z[0]) - (x[2] - x[0]) * (z[1] - z[0]));
        }

        boolean overlaps(Triangle other) {
            return hasOverlapOnAllNormals(other) && other.hasOverlapOnAllNormals(this);
        }

        // The separating axis test excludes touching edges and points.
        boolean hasOverlapOnAllNormals(Triangle other) {
            for (int i = 0; i < 3; i++) {
                int next = (i + 1) % 3;
                long nx = z[next] - z[i], nz = x[i] - x[next];
                long ownMin = Long.MAX_VALUE, ownMax = Long.MIN_VALUE;
                long otherMin = Long.MAX_VALUE, otherMax = Long.MIN_VALUE;
                for (int j = 0; j < 3; j++) {
                    long own = x[j] * nx + z[j] * nz;
                    long candidate = other.x[j] * nx + other.z[j] * nz;
                    ownMin = Math.min(ownMin, own);
                    ownMax = Math.max(ownMax, own);
                    otherMin = Math.min(otherMin, candidate);
                    otherMax = Math.max(otherMax, candidate);
                }
                if (ownMax <= otherMin || otherMax <= ownMin) return false;
            }
            return true;
        }
    }
}
