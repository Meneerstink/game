"""Read-only GE audit against the pinned OpenRS2 cache 2686.

The checked-in Python source is also used by the launcher in
C:/RSPS/work/claude-scripts/probes. Use --fixture to refresh the nightly
test's upstream evidence after an intentional reference-cache change.
"""

import argparse
from collections import defaultdict
from dataclasses import dataclass
from datetime import date
import gzip
import json
import re
import struct
import sys
from pathlib import Path


@dataclass(frozen=True)
class Item:
    name: str
    ge: bool
    tradeable: bool
    note_link: int
    note_template: int
    cost: int


# Payload widths from ItemDef.kt and ModernItemDef.kt. Parse the opcodes
# rather than searching for byte 65 inside names, models or parameters.
COMMON_WIDTHS = {
    **dict.fromkeys((1, 4, 5, 6, 7, 8, 24, 26, 78, 79, 90, 91, 92, 93, 95, 110, 111, 112, 139, 140), 2),
    **dict.fromkeys((113, 114, 115), 1),
    **dict.fromkeys(range(100, 110), 4),
    11: 0,
    16: 0,
}
LOCAL_WIDTHS = {
    **COMMON_WIDTHS, 18: 2, 23: 2, 25: 2, 96: 1, 121: 2, 122: 2, 124: 12,
    125: 3, 126: 3, 127: 3, 128: 3, 129: 3, 130: 3, 134: 1, 240: 5,
}
OSRS_WIDTHS = {
    **COMMON_WIDTHS, 13: 1, 14: 1, 23: 3, 25: 3, 27: 1, 75: 2, 94: 2,
    **dict.fromkeys((44, 46, 47, 49, 50, 51, 52, 53, 54), 4),
    45: 5, 48: 5, 148: 2, 149: 2, 160: 0, 251: 0,
}


def decode(raw, modern, cursor):
    reader = cursor(raw)
    widths = OSRS_WIDTHS if modern else LOCAL_WIDTHS
    name, ge, tradeable, note_link, note_template = "", False, modern, -1, -1
    cost = 1 if modern else 0
    while opcode := reader.u8():
        if opcode in widths:
            reader.p += widths[opcode]
        elif opcode == 2:
            name = reader.s()
        elif opcode == 12:
            cost = reader.i32()
        elif opcode == 15 and modern:
            tradeable = False
        elif opcode == 65:
            ge = True
        elif opcode == 97:
            note_link = reader.u16()
        elif opcode == 98:
            note_template = reader.u16()
        elif (opcode in (3, 9) and modern) or 30 <= opcode <= 39:
            reader.s()
        elif opcode in (40, 41):
            reader.p += 4 * reader.u8() + 1
        elif opcode == 42:
            reader.p += 1 if modern else reader.u8() + 1
        elif opcode == 43 and modern:
            reader.u8()
            while reader.u8():
                reader.s()
        elif opcode in (132, 161):
            count = reader.u8() if opcode == 132 else reader.u16()
            reader.p += 2 * count
        elif opcode in (200, 201, 202) and modern:
            reader.p += {200: 2, 201: 13, 202: 15}[opcode]
            reader.s()
        elif opcode == 249:
            for _ in range(reader.u8()):
                is_string = reader.u8()
                reader.u24()
                reader.s() if is_string else reader.i32()
        else:
            raise ValueError(f"unknown opcode {opcode} at byte {reader.p}")
    return Item(name, ge, tradeable, note_link, note_template, cost)


def read_cache(path, modern, cache_class, cursor):
    cache = cache_class(str(path))
    cache.osrs = modern
    archive = 2 if modern else 19
    groups = {10: cache.reference(archive)[10]} if modern else cache.reference(archive)
    items = {}
    with cache.dat:
        for group, ids in groups.items():
            data = cache.decompress(cache.raw(archive, group))
            for file_id, raw in zip(ids, split_group(data, len(ids)), strict=True):
                item_id = file_id if modern else group * 256 + file_id
                try:
                    items[item_id] = decode(raw, modern, cursor)
                except (ValueError, IndexError) as exc:
                    raise ValueError(f"{path}: item {item_id}: {exc}") from exc
    return items


def split_group(data, file_count):
    """Unpack the JS5 chunk table once per group, including OSRS's 30k-item group."""
    if file_count == 1:
        return [data]
    chunks = data[-1]
    table_start = len(data) - 1 - chunks * file_count * 4
    files = [bytearray() for _ in range(file_count)]
    offset = 0
    for chunk in range(chunks):
        size = 0
        for index, file in enumerate(files):
            size += struct.unpack_from(">i", data, table_start + (chunk * file_count + index) * 4)[0]
            file.extend(data[offset:offset + size])
            offset += size
    if offset != table_start:
        raise ValueError(f"Bad JS5 chunk table: consumed {offset}, expected {table_start}")
    return files


def item_metadata(path):
    result = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("- id: "):
            item_id = int(line.removeprefix("- id: "))
        elif line.startswith("  tradeable: "):
            result[item_id] = line.removeprefix("  tradeable: ") == "true"
    if not result:
        raise ValueError(f"No tradeable fields in {path}")
    return result


def normalized(name):
    return re.sub(r"\s+\(", "(", name.lower()).replace("duelling", "dueling").strip()


def identity(osrs_items, explicit, item_id, item, by_name):
    if item_id in explicit:
        return explicit[item_id]
    same_id = osrs_items.get(item_id)
    if same_id and normalized(same_id.name) == normalized(item.name):
        return item_id
    candidates = by_name[normalized(item.name)]
    return candidates[0] if len(candidates) == 1 else None


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def numbers(path):
    return {int(line) for line in path.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def reference_items(osrs):
    return {i: item for i, item in osrs.items() if item.note_template < 0 and item.name.lower() not in ("", "null")}


def reference_roster(path, local, osrs):
    # This is the sourced local/upstream pairing, including degraded variants
    # sharing a name with their pristine form. Exclude stale/reused local IDs.
    matches = re.findall(r"^\s*local_item_id: (\d+)\s*\n\s*name: ['\"]?(.*?)['\"]?\s*\n\s*upstream_item_id: (\d+)",
                         path.read_text(encoding="utf-8"), re.MULTILINE)
    pairs = defaultdict(set)
    for local_id, name, osrs_id in matches:
        local_id, osrs_id = int(local_id), int(osrs_id)
        if local_id in local and osrs_id in osrs and normalized(local[local_id].name) == normalized(name):
            pairs[local_id].add(osrs_id)
    # Same IDs and dose order in both caches, with spelling differences.
    for first, local_name, osrs_name, mature in (
        (5787, "Greenman's ale", "Greenmans ale", ""),
        (5867, "Greenman's ale", "Greenmans ale", "m"),
        (5891, "M'light mead", "Moonlight mead", "m"),
        (5915, "Slayer respite", "Slayer's respite", "m"),
    ):
        for dose in range(1, 5):
            item_id = first + 2 * (dose - 1)
            suffix = f"({mature}{dose})"
            if (item_id in local and item_id in osrs
                    and normalized(local[item_id].name) == normalized(local_name + suffix)
                    and normalized(osrs[item_id].name) == normalized(osrs_name + suffix)):
                pairs[item_id].add(item_id)
    # The 667 Deadman drop is the tradable OSRS DMM variant. LMS has a
    # different, non-GE item (23619) with the same name.
    if (13879 in local and 22636 in osrs
            and local[13879].name == osrs[22636].name == "Morrigan's javelin"):
        pairs[13879].add(22636)
    return {i: next(iter(matches)) for i, matches in pairs.items() if len(matches) == 1}


def price_for(ge_dir):
    hourly = read_json(ge_dir / "osrs-hourly-fallback.json")
    wiki_names = read_json(ge_dir / "osrs-item-mapping.json")
    guide = {name: price for name, price in read_json(ge_dir / "osrs-ge-guide-prices.json").items()
             if not name.startswith("%")}
    guides_by_key = defaultdict(list)
    for name, price in guide.items():
        guides_by_key[normalized(name)].append(price)
    wiki_ids = defaultdict(list)
    for item_id, name in wiki_names.items():
        wiki_ids[normalized(name)].append(item_id)

    def guide_price(name):
        candidates = guides_by_key[normalized(name)]
        return guide.get(name, candidates[0] if len(candidates) == 1 else 0)

    def compute(item_id, local_item, mapped_id):
        rename = {8013: "Teleport to house (tablet)", 9244: "Dragonstone bolts (e)"}.get(item_id, "")
        candidates = wiki_ids[normalized(local_item.name)] or wiki_ids[normalized(rename)]
        key = str(mapped_id) if mapped_id is not None else (candidates[0] if len(candidates) == 1 else "")
        entry = hourly["data"].get(key, {})
        high, low = entry.get("avgHighPrice"), entry.get("avgLowPrice")
        if high is not None and low is not None:
            high_volume = entry.get("highPriceVolume") or 0
            low_volume = entry.get("lowPriceVolume") or 0
            total = high_volume + low_volume
            price = (high * high_volume + low * low_volume) / total if total else (high + low) / 2
        else:
            price = high if high is not None else low
        if price is None:
            latest = hourly.get("latest", {}).get(key, {})
            prices = [latest[side] for side in ("high", "low") if latest.get(side) is not None]
            price = sum(prices) / len(prices) if prices else 0
        return (max(1, int(price + 0.5)) if price > 0 else
                guide_price(wiki_names.get(key, "")) or guide_price(local_item.name) or guide_price(rename) or local_item.cost)

    return compute


def audit(local, client, osrs, metadata, excluded, explicit, price_ids, price):
    by_name = defaultdict(list)
    for item_id, item in osrs.items():
        by_name[normalized(item.name)].append(item_id)
    groups = {letter: [] for letter in "abcdef"}
    a_ids, b_ids, available_osrs = set(), set(), set()
    blocked_candidates = []
    for item_id, item in local.items():
        if item.note_template > 0 or item.name.lower() in ("", "null"):
            continue
        client_flag = bool(client.get(item_id) and client[item_id].ge)
        admitted = metadata.get(item_id, False) and item_id != 995 and item_id not in excluded
        available = client_flag and admitted
        upstream_id = identity(osrs, explicit, item_id, item, by_name)
        upstream = osrs.get(upstream_id)
        row = f"{item_id}\t{item.name}\tOSRS {upstream_id if upstream else '-'}"
        if upstream and upstream.ge and upstream.tradeable and available:
            available_osrs.add(upstream_id)
        if upstream and not (upstream.ge and upstream.tradeable) and available:
            b_ids.add(item_id)
            groups["b"].append(row)
        if available and price(item_id, item, price_ids.get(item_id)) <= 1:
            groups["c"].append(row)
        if upstream and upstream_id != item_id and normalized(upstream.name) == normalized(item.name):
            groups["d"].append(row)
        if upstream and upstream.ge and upstream.tradeable and not available:
            blocked_candidates.append((upstream_id, row, client_flag, admitted))
        if available and not upstream:
            groups["f"].append(row)
    for item_id, upstream in osrs.items():
        if upstream.ge and upstream.tradeable and item_id not in available_osrs:
            a_ids.add(item_id)
            note = f"\tOSRS note {upstream.note_link}" if upstream.note_link >= 0 else ""
            groups["a"].append(f"{item_id}\t{upstream.name}{note}")
    for upstream_id, row, client_flag, admitted in blocked_candidates:
        groups["e"].append(f"{row}\tzoekbaar={client_flag}\tserver={admitted}\tOSRS-variant-ontbreekt={upstream_id in a_ids}")
    return groups, a_ids, b_ids


LABELS = {
    "a": "OSRS GE-item ontbreekt bij ons",
    "b": "GE-item bij ons zonder GE-toelating in OSRS (bewezen koppeling)",
    "c": "GE-item met gidsprijs ontbrekend/0/1 (ingecheckte prijsbasis)",
    "d": "Zelfde naam met verschillend item-ID (informatie)",
    "e": "Lokale koppeling zonder handelspad (kan dubbel zijn naast een aanwezige variant)",
    "f": "Lokaal GE-item zonder eenduidige OSRS-koppeling (brononderzoek nodig)",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("C:/RSPS"))
    parser.add_argument("--worktree", type=Path, help="Defaults to game/game under --root")
    parser.add_argument("--server-cache", type=Path, help="Defaults to the selected worktree cache, if present")
    parser.add_argument("--client-cache", type=Path)
    parser.add_argument("--out", type=Path)
    parser.add_argument("--fixture", type=Path, help="Regenerate pinned upstream evidence for the nightly audit")
    args = parser.parse_args()
    root = args.root
    worktree = args.worktree or root / "game/game"
    cache = worktree / "data/cache"
    server_path = args.server_cache or (cache if (cache / "main_file_cache.dat2").is_file() else root / "game/game/data/cache")
    client_path = args.client_cache or root / "file-server/cache"
    out = args.out or root / "bugs" / f"ge-handel-{date.today().isoformat()}.txt"
    osrs_path = root / "import-source/openrs2-2686/cache"
    cfg = worktree / "data/cfg"
    ge_dir = cfg / "ge"

    # Reuse the repository tooling's read-only JS5 reader.
    sys.path.insert(0, str(root / "tools/cache667"))
    from js5 import Cache
    from items import Buf

    local = read_cache(server_path, False, Cache, Buf)
    client = read_cache(client_path, False, Cache, Buf) if client_path != server_path else local
    osrs = reference_items(read_cache(osrs_path, True, Cache, Buf))
    price_ids = {int(i): j for i, j in read_json(ge_dir / "osrs-item-id-map.json").items() if j in osrs}
    roster = reference_roster(root / "OSRS_IMPORT_MASTER.yml", local, osrs)
    groups, a_ids, b_ids = audit(
        local, client, osrs, item_metadata(cfg / "items.yml"), numbers(cfg / "removed/ge_hidden.txt"),
        price_ids | roster, price_ids, price_for(ge_dir),
    )
    header = [f"GE-HANDEL | OSRS OpenRS2 2686 | {date.today().isoformat()}"]
    header += [f"{letter}: {len(groups[letter])} | {label}" for letter, label in LABELS.items()]
    header += [f"a+b: {len(a_ids) + len(b_ids)}", f"Metadata: {cfg / 'items.yml'}",
               f"Servercache: {server_path}", f"Zoekcache: {client_path}", f"OSRS-cache: {osrs_path}"]
    sections = ["\n".join(header)]
    sections += ["\n".join([f"[{letter}] {label}", *groups[letter]]) for letter, label in LABELS.items()]
    out.write_text("\n\n".join(sections) + "\n", encoding="utf-8")
    print("\n".join(header[:8]), f"\n{out}")
    if args.fixture:
        snapshot = {
            "upstream": [[i, item.name, item.ge and item.tradeable] for i, item in osrs.items()],
            "roster": [[i, local[i].name, j] for i, j in sorted(roster.items())],
            "missing": sorted(a_ids),
            "extra": sorted(b_ids),
        }
        args.fixture.write_bytes(gzip.compress(json.dumps(snapshot, ensure_ascii=False, separators=(",", ":")).encode(),
                                               mtime=0))


if __name__ == "__main__":
    main()
