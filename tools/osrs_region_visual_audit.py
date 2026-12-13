"""Inventory imported regions and report terrain and mesh candidates from a private 667 cache."""

import argparse
import csv
import re
import subprocess
from collections import defaultdict
from pathlib import Path


MASTER = re.compile(r"name: OSRS region import '([^']+)'.*?\(squares \[([^\]]*)\](?:, moved .*? -> \[([^\]]*)\])?")
JOURNAL_LABEL = re.compile(r"\blabel=([^\t]+)\toutcome=(?:CREATE|REPLACE|IDENTICAL)")
MAP_SUFFIX = re.compile(r"\bu?[ml](\d+)_(\d+)\b")
OSRS_SUFFIX = re.compile(r"\(OSRS ([^, )]+)")


def square_ids(text):
    return [int(value) for value in re.findall(r"\d+", text)]


def map_square(match):
    x, z = map(int, match.groups())
    return (x << 8) | z


def read_master(path):
    regions = defaultdict(set)
    with path.open(encoding="utf-8-sig") as file:
        for line in file:
            match = MASTER.search(line)
            if not match:
                continue
            name, original, moved = match.groups()
            source = square_ids(original)
            destination = square_ids(moved) if moved is not None else source
            if len(source) != len(destination):
                raise ValueError(f"{name}: source and destination list lengths differ")
            for src, dst in zip(source, destination):
                regions[dst].add((name, src))
    return regions


def read_journal(root):
    regions = defaultdict(set)
    for path in root.glob("tx-*/plan.txt"):
        with path.open(encoding="utf-8-sig") as file:
            for line in file:
                if "\tlocation=idx5_grp" not in line:
                    continue
                match = JOURNAL_LABEL.search(line)
                if not match:
                    continue
                label = match[1]
                destination = MAP_SUFFIX.search(label)
                if not destination:
                    continue
                original_name = OSRS_SUFFIX.search(label)
                original = MAP_SUFFIX.fullmatch(original_name[1]) if original_name else None
                regions[map_square(destination)].add(
                    (path.parent.name, label, map_square(original) if original else "")
                )
    return regions


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True, help="directory with the master and import-journal")
    parser.add_argument("--local", type=Path, required=True, help="private copy of the 667 cache")
    parser.add_argument("--source", type=Path, required=True, help="unpacked OSRS cache such as OpenRS2 2686")
    parser.add_argument("--xteas", type=Path, required=True, help="667 map XTEAs")
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--square", type=int)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    inventory = args.out / "inventory.tsv"
    master = read_master(args.root / "OSRS_IMPORT_MASTER.yml")
    journal = read_journal(args.root / "import-journal")
    with inventory.open("w", encoding="utf-8", newline="") as output:
        rows = csv.writer(output, delimiter="\t")
        rows.writerow(("destination", "authority", "provenance", "source", "label"))
        for dst in sorted(master.keys() | journal.keys()):
            for name, src in sorted(master.get(dst, ())):
                rows.writerow((dst, "master", name, src, ""))
            for transaction, label, src in sorted(journal.get(dst, ()), key=lambda row: row[:2]):
                rows.writerow((dst, "journal", transaction, src, label))

    script = Path(__file__).with_name("OsrsRegionVisualAudit.java")
    libraries = script.parent.parent / "game/build/install/game/lib/*"
    command = [
        "java", "-Xmx768m", "-cp", str(libraries), str(script), str(inventory),
        str(args.local), str(args.source), str(args.xteas),
    ]
    if args.square is not None:
        command.append(str(args.square))
    with (args.out / "regions.tsv").open("w", encoding="utf-8") as output:
        subprocess.run(command, stdout=output, check=True)
    print(f"{len(master)} master squares, {len(journal.keys() - master.keys())} journal-only squares")


if __name__ == "__main__":
    main()
