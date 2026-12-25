"""Compare items.yml with the Wiki DPS calculator and osrsreboxed requirements."""

import argparse
import csv
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

import yaml


SLOTS = {
    name: index
    for index, name in enumerate(
        ("head", "cape", "neck", "weapon", "body", "shield", None,
         "legs", None, "hands", "feet", None, "ring", "ammo")
    )
    if name is not None
}
# Skills.kt uses the same index for Constitution and OSRS Hitpoints, and for Runecrafting and Runecraft.
SKILLS = {name: index for index, name in enumerate((
    "attack", "defence", "strength", "hitpoints", "ranged", "prayer", "magic", "cooking",
    "woodcutting", "fletching", "fishing", "firemaking", "crafting", "smithing", "mining",
    "herblore", "agility", "thieving", "slayer", "farming", "runecraft", "hunter", "construction",
))}
SKILLS["runecrafting"] = SKILLS["runecraft"]
STYLES = ("stab", "slash", "crush", "magic", "ranged")
BONUSES = {"melee_strength": "str", "ranged_strength": "ranged_str", "magic_damage": "magic_str", "prayer": "prayer"}
HISTORICAL_EFFECTS = (
    ("Eclipse", "Eclipse atlatl", "Eclipse moon"),
    ("Dizana", "Dizana's quiver", "Blessed dizana's quiver"),
    ("Venator", "Venator bow"),
    ("Dark bow", "Dark bow"),
    ("Scorching bow", "Scorching bow"),
    ("Dragon claws", "Dragon claws"),
    ("Granite maul", "Granite maul", "Ornate granite maul"),
    ("Heavy ballista", "Heavy ballista"),
    ("Bandos godsword", "Bandos godsword"),
    ("Voidwaker", "Voidwaker"),
    ("Abyssal dagger", "Abyssal dagger"),
    ("Ancient godsword", "Ancient godsword"),
    ("Vesta", "Vesta's longsword"),
    ("Zamorak godsword", "Zamorak godsword"),
    ("Toxic blowpipe", "Toxic blowpipe"),
    ("Serpentine helm", "Serpentine helm", "Tanzanite helm", "Magma helm"),
)
SKIPPED = ("ivandis flail", "rod of ivandis", "purging staff", "ava's alerter")
OWNER_CHOICES = ("thunder khopesh", "dogsword", "the dogsword")
OPEN_STATIC_REVIEWS = {
    1033: "Owner choice pending: same ID as Zamorak monk bottom; local bonuses are twice the Wiki values.",
    1035: "Owner choice pending: same ID as Zamorak monk top; local bonuses are twice the Wiki values.",
    4159: "Owner choice pending: second local Leaf-bladed spear. The directly matched 4158 is two-handed.",
    23792: "Conflicting Wiki evidence: the ornament page lists 7 stab, but says the kit is cosmetic; the base page lists 10.",
}
SET_PREFIXES = (
    "Ahrim", "Dharok", "Guthan", "Karil", "Torag", "Verac", "Blood moon", "Blue moon",
    "Justiciar", "Inquisitor", "Crystal", "Masori", "Torva", "Virtus", "Ancestral",
    "Void knight", "Elite void", "Obsidian",
)


def normalize(name):
    return " ".join(name.casefold().replace("’", "'").split())


def family(name):
    normalized = normalize(name)
    base = re.sub(r"(?:\s+(?:\([^()]+\)|[0-9]+))+$", "", normalized)
    for label, *prefixes in HISTORICAL_EFFECTS:
        if any(normalized == normalize(prefix) or normalized.startswith(normalize(prefix) + " (")
               or (label == "Eclipse" and normalized.startswith("eclipse moon ")) for prefix in prefixes):
            return label, "see earlier family evidence"
    if base in SKIPPED:
        return base, "owner exclusion"
    if base in OWNER_CHOICES:
        return name, "owner PvP balance"
    if normalized == "staff of balance":
        return "Staff of balance", "runtime scenario"
    if base in ("dragon spear", "zamorakian spear", "zamorakian hasta"):
        return name[:len(base)], "partial Shove review"
    for label in SET_PREFIXES:
        if normalized.startswith((normalize(label) + "'s ", normalize(label) + " ")):
            return label, "open"
    return re.sub(r"(?:\s+(?:\([^()]+\)|[0-9]+))+$", "", name), "open"


def compare(local, reference):
    expected = {}
    for local_prefix, osrs_group in (("attack", "offensive"), ("defence", "defensive")):
        for style in STYLES:
            expected[f"{local_prefix}_{style}"] = reference[osrs_group][style]
    for local_field, osrs_field in BONUSES.items():
        expected[local_field] = reference["bonuses"][osrs_field]
    expected["magic_damage"] /= 10
    expected["equip_slot"] = SLOTS[reference["slot"]]
    if reference["slot"] == "weapon":
        if reference["speed"] > 0:
            expected["attack_speed"] = reference["speed"]
        expected["two_handed"] = reference["isTwoHanded"]
    actual = {**local, "two_handed": local.get("equip_type") == SLOTS["shield"]}
    return [f"{key} {actual.get(key, 0)}->{value}"
            for key, value in expected.items() if actual.get(key, 0) != value]


def requirements(local, reference):
    if not reference or not reference["equipment"]:
        return "source missing"
    expected = reference["equipment"]["requirements"] or {}
    if any(skill not in SKILLS for skill in expected):
        return f"unmapped requirements {expected}"
    wanted = {SKILLS[skill]: level for skill, level in expected.items() if level > 1}
    actual = {entry["skill"]: entry["level"] for entry in local.get("skill_reqs") or () if entry["level"] > 1}
    return "match" if actual == wanted else f"{actual}->{wanted}"


def static_review(item_id, name, stats, effects):
    if stats in ("match", "source missing"):
        return stats
    if effects == "owner exclusion":
        return "Owner exclusion."
    normalized = normalize(name)
    if "equip_slot 3->13" in stats and ("javelin" in normalized or "jav'n" in normalized):
        return "GEAR-DIFF-REST-1812: legacy thrown javelin; keep the original behaviour."
    if normalized.startswith(("dragonhide body", "dragonhide chaps")):
        return "Source identity pending: local names omit the colour; verify the exact trim and tier."
    return OPEN_STATIC_REVIEWS.get(item_id, "Open: confirm source values and local equipment behaviour.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("C:/RSPS"))
    parser.add_argument("--items", type=Path, default=Path("data/cfg/items.yml"))
    parser.add_argument("--prior-inventory", type=Path, help="Older conformance gear-inventory.tsv with sourced identities")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    donors = args.root / "import-source/donors/github-1712"
    dps_dir = donors / "weirdgloop_osrs-dps-calc/cdn/json"
    dps = json.loads((dps_dir / "equipment.json").read_text(encoding="utf-8"))
    aliases = json.loads((dps_dir / "equipment_aliases.json").read_text(encoding="utf-8"))
    canonical = {int(alias): base for alias, base in aliases.items()}
    reboxed = json.loads((donors / "0xNeffarion_osrsreboxed-db/docs/items-complete.json").read_text(encoding="utf-8"))
    by_id = {entry["id"]: entry for entry in dps}
    by_name = defaultdict(list)
    for entry in dps:
        by_name[normalize(entry["name"])].append(entry["id"])
    with args.items.with_name("ge").joinpath("osrs-item-id-map-audit.tsv").open(encoding="utf-8") as file:
        mapped = {int(row["local_id"]): (int(row["osrs_id"]), row["rule"])
                  for row in csv.DictReader(file, delimiter="\t")}
    master_text = (args.root / "OSRS_IMPORT_MASTER.yml").read_text(encoding="utf-8")
    roster = yaml.load(master_text.split("\nimport_status_document:", 1)[0], Loader=yaml.CSafeLoader)["roster"]["entries"]
    for entry in roster:
        if isinstance(entry.get("local_item_id"), int) and isinstance(entry.get("upstream_item_id"), int):
            mapped[entry["local_item_id"]] = (entry["upstream_item_id"], "import roster")
    # GEAR-TRACE-COMPLEET/10 uses OSRS dragon bolts, including their 122 strength.
    # The same-id model maps to dragonstone bolts, the original revision's item.
    mapped[9341] = (21905, "GEAR-TRACE-COMPLEET/10")
    prior = defaultdict(dict)
    if args.prior_inventory:
        with args.prior_inventory.open(encoding="utf-8-sig", newline="") as file:
            for row in csv.DictReader(file, delimiter="\t"):
                prior[int(row["local_id"])][(normalize(row["name"]), row["slot_id"])] = row
    items = yaml.load(args.items.read_text(encoding="utf-8"), Loader=yaml.CSafeLoader)
    counts = Counter()
    families = defaultdict(Counter)
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output / "items.tsv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        writer.writerow(("local_id", "name", "family", "slot", "osrs_id", "identity", "candidates", "dps_id",
                         "stats_slot_speed_handedness", "static_review", "requirements_osrsreboxed", "effect_evidence",
                         "prior_wearability", "prior_variant", "prior_test_coverage",
                         "prior_bonus_speed_review"))
        for item in items:
            equipment = item.get("equipment")
            if not equipment or equipment.get("equip_slot") not in SLOTS.values():
                continue
            item_id, name = item["id"], item["name"] or ""
            candidates = by_name[normalize(name)]
            historical = prior.get(item_id, {}).get((normalize(name), str(equipment["equip_slot"])), {})
            osrs_id, identity = mapped.get(item_id, (None, "unresolved"))
            if osrs_id is None and item_id in candidates:
                osrs_id, identity = item_id, "same id and name"
            if osrs_id is None and historical.get("identity") == "SOURCED" and historical["osrs_id"]:
                osrs_id, identity = int(historical["osrs_id"]), "previous sourced inventory"
            if osrs_id is None and candidates:
                identity = "name candidates"
            reference = by_id.get(osrs_id) or by_id.get(canonical.get(osrs_id))
            label, effects = family(name)
            stats = "source missing"
            reqs = stats
            if reference:
                stats = "; ".join(compare(equipment, reference)) or "match"
                reqs = requirements(equipment, reboxed.get(str(osrs_id)))
            if effects == "open" and historical.get("test_coverage") == "WITH_EVIDENCE":
                effects = "see earlier per-item evidence"
            counts[identity] += 1
            families[label]["items"] += 1
            families[label]["stats match" if stats == "match" else "stats open"] += 1
            families[label]["reqs match" if reqs == "match" else "reqs open"] += 1
            families[label][effects] += 1
            writer.writerow((item_id, name, label, equipment["equip_slot"], osrs_id, identity,
                             ",".join(map(str, candidates)), reference["id"] if reference else "",
                             stats, static_review(item_id, name, stats, effects), reqs, effects,
                             historical.get("wearability", ""), historical.get("variant", ""),
                             historical.get("test_coverage", ""),
                             "2026-12-25" if 26026 <= item_id <= 26410 else ""))
    with (args.output / "families.tsv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        columns = ("items", "stats match", "stats open", "reqs match", "reqs open",
                   "see earlier family evidence", "see earlier per-item evidence", "owner exclusion",
                   "owner PvP balance", "runtime scenario", "partial Shove review", "open")
        writer.writerow(("family", *columns))
        for label, results in sorted(families.items(), key=lambda row: normalize(row[0])):
            writer.writerow((label, *(results[column] for column in columns)))
    print(f"{sum(counts.values())} equipment rows, {len(families)} families, identities: {dict(counts)}")


if __name__ == "__main__":
    main()
