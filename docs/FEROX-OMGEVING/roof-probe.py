import csv

with open("build/ferox-tiles.tsv", encoding="ascii") as stream:
    tiles = {
        (int(row["p"]), int(row["x"]), int(row["z"])): row
        for row in csv.DictReader(stream, delimiter="\t")
    }

# FeroxImportTool bounds, with the ground-level player in the reported hall.
ferox = {(x, z) for x in range(3122, 3189) for z in range(3602, 3648)}
player = (3141, 3635)


def flags(plane, tile):
    return int(tiles[plane, *tile]["loc_flags"])


for tile in ferox:
    for plane in range(4):
        row = tiles[plane, *tile]
        assert row["loc_flags"] == row["os_flags"], (plane, tile)


def roofed(tile):
    return flags(0, tile) & 4 or flags(1, tile) & 32


# Overestimate Static409's reach by admitting every diagonal and ignoring its
# edge-wall checks. Even this flood cannot reach the measured upper-floor hole.
visited = {player}
pending = [player]
assert roofed(player)
while pending:
    x, z = tile = pending.pop()
    if roofed(tile):
        neighbours = {(x + dx, z + dz) for dx in (-1, 0, 1) for dz in (-1, 0, 1)}
        for neighbour in (neighbours & ferox) - visited:
            visited.add(neighbour)
            pending.append(neighbour)

hole = (3134, 3637)
assert hole not in visited
assert int(tiles[1, *hole]["loc_o"]) == 41
assert flags(1, hole) == 0
assert flags(1, (3134, 3639)) & 8
print(f"Ferox: {len(visited)} tiles in permissive roof flood, upper floor at {hole} outside reach")
