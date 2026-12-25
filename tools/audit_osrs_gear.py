"""Compare items.yml with the Wiki equipment snapshot, DPS calculator and osrsreboxed."""

import argparse
import csv
import json
import re
import subprocess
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
HISTORICAL_VARIANTS = {
    861: "GEAR-TRACE-COMPLEET block 4, Snapshot: systems-20261216-030002.",
    22753: "GEAR-TRACE-COMPLEET block 4, Snapshot: systems-20261216-030002.",
    11694: "GEAR-TRACE-COMPLEET block 5, The Judgement: systems-20261216-081600.",
    23666: "GEAR-TRACE-COMPLEET block 5, The Judgement: systems-20261216-081600.",
    **dict.fromkeys((1215, 1231, 5680, 5698),
                    "GEAR-TRACE-COMPLEET block 5, Puncture: systems-20261216-081428."),
}
BARROWS_FAMILIES = {
    "Ahrim": "Blighted Aura in AhrimBlightedAuraTests; Amulet of the damned enables Ancient autocast and boosts spell damage.",
    "Dharok": "Dharok's damage scaling was measured at 9/99 HP in barrows_dharok.py; the amulet adds an occasional recoil.",
    "Guthan": "GuthanLifestealTests and barrows_guthan.py cover healing; the amulet raises the healing cap.",
    "Karil": "KarilAgilityDrainTests covers the agility drain; the amulet can add a half-damage hit.",
    "Torag": "ToragEnergyDrainTests covers the run-energy drain; the amulet raises defence as HP falls.",
    "Verac": "MeleeCombatStrategy uses the one-in-four Defiler proc and the PvM damage bonus; the amulet adds prayer.",
}
SKIPPED = (
    "ivandis flail", "rod of ivandis", "purging staff", "ava's alerter",
    "saradomin bow", "guthix bow", "zamorak bow", "dragon staff", "penguin staff", "bat staff", "wolf staff", "cat staff",
)
OWNER_CHOICES = ("thunder khopesh", "dogsword", "the dogsword")
OPEN_STATIC_REVIEWS = {
    1033: "Owner choice pending: same ID as Zamorak monk bottom; local bonuses are twice the Wiki values.",
    1035: "Owner choice pending: same ID as Zamorak monk top; local bonuses are twice the Wiki values.",
    4159: "Owner choice pending: second local Leaf-bladed spear. The directly matched 4158 is two-handed.",
    23004: "The Wiki bonus table is explicitly for the active crystal bow; this comparison uses the uncharged variant.",
    23792: "Conflicting Wiki evidence: the ornament page lists 7 stab, but says the kit is cosmetic; the base page lists 10.",
    24976: "The Wiki item stats say 6 ticks and its combat styles say 7. DPS data and the local Deadman variant use 7.",
}
WIKI_REQUIREMENTS = (
    ((4153, 22720), "Granite maul", {"attack": 50, "strength": 50}),
    ((5553, 5554, 5555, 5556, 5557), "Rogue equipment (50 Agility and Thieving to obtain)", {}),
    ((5574, 5575, 5576), "Initiate armour", {"defence": 20, "prayer": 10}),
    ((6235, 6257, 6279), "Broodoo shield", {"defence": 25, "magic": 25}),
    ((9084,), "Lunar staff", {"magic": 65, "defence": 40}),
    ((20135, 20137, 20139, 20141, 20143, 20145), "Torva armour", {"defence": 80}),
    ((22326,), "Twisted bow", {"ranged": 85}),
    ((22330,), "Occult necklace", {"magic": 70}),
    ((22356,), "Amulet of rancour", {"hitpoints": 90}),
    ((22364,), "Zaryte vambraces", {"ranged": 80, "defence": 45}),
    ((22372, 22374, 22376), "Masori armour", {"ranged": 80, "defence": 30}),
    ((22378, 22380, 22382), "Masori armour", {"ranged": 80, "defence": 80}),
    ((22413,), "Zaryte crossbow", {"ranged": 80}),
    ((22638,), "Dragon warhammer", {"strength": 60}),
    ((22672,), "Voidwaker", {"attack": 75}),
    ((22713,), "Sanguinesti staff", {"magic": 82}),
    ((22737, 22739, 22741), "Crystal armour", {"defence": 70, "agility": 50}),
    ((22933, 22935, 22936), "Elidinis' ward", {"magic": 80, "defence": 80, "prayer": 80}),
    ((26032, 26033, 26034), "Justiciar armour", {"defence": 75}),
)
WIKI_REQUIREMENTS_BY_ID = {
    item_id: (page, {SKILLS[skill]: level for skill, level in levels.items()})
    for item_ids, page, levels in WIKI_REQUIREMENTS
    for item_id in item_ids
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
    if normalized in ("dorgeshuun crossbow", "bone dagger", "bone dagger (p)", "bone dagger (p+)", "bone dagger (p++)"):
        return "Bone weapons", "changed special"
    if normalized.startswith("amulet of the damned"):
        return "Amulet of the damned", "see earlier family evidence"
    if normalized.startswith(("blood moon ", "dual macuahuitl")):
        return "Blood moon", "see earlier per-item evidence"
    if normalized.startswith("blue moon "):
        return "Blue moon", "see earlier per-item evidence"
    if base in ("dragon halberd", "crystal halberd", "dragon scimitar", "dragon mace", "zaryte crossbow"):
        return name[:len(base)], "changed special"
    if base in ("dragon spear", "zamorakian spear", "zamorakian hasta"):
        return name[:len(base)], "partial Shove review"
    for label in SET_PREFIXES:
        if normalized.startswith((normalize(label) + "'s ", normalize(label) + " ")):
            return label, "see earlier family evidence" if label in BARROWS_FAMILIES else "open"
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
    return differences(local, expected)


def compare_wiki(local, reference):
    source = reference["bonuses"]
    expected = {}
    for kind in ("attack", "defence"):
        for style in STYLES:
            wiki_style = "range" if style == "ranged" else style
            expected[f"{kind}_{style}"] = source.get(f"{wiki_style}_{kind}_bonus")
    for local_field, wiki_field in (
        ("melee_strength", "strength_bonus"), ("ranged_strength", "ranged_strength_bonus"),
        ("magic_damage", "magic_damage_bonus"), ("prayer", "prayer_bonus"),
    ):
        expected[local_field] = source.get(wiki_field)
    slot = source.get("equipment_slot")
    expected["equip_slot"] = SLOTS.get("weapon" if slot == "2h" else slot)
    if slot in ("weapon", "2h"):
        speed = source.get("weapon_attack_speed")
        if speed is not None and speed > 0:
            expected["attack_speed"] = speed
        expected["two_handed"] = slot == "2h"
    return differences(local, expected)


def differences(local, expected):
    actual = {**local, "two_handed": local.get("equip_type") == SLOTS["shield"]}
    return [f"{key} {actual.get(key, 0)}->{value}"
            for key, value in expected.items() if value is not None and actual.get(key, 0) != value]


def wiki_reference(rows, name):
    if len(rows) == 1:
        return rows[0]
    matches = [row for row in rows if normalize(row["name"]) == normalize(name)]
    return matches[0] if len(matches) == 1 else None


def equipped_requirements(local):
    return {entry["skill"]: entry["level"] for entry in local.get("skill_reqs") or () if entry["level"] > 1}


def requirements(local, reference):
    if not reference or not reference["equipment"]:
        return "source missing"
    expected = reference["equipment"]["requirements"] or {}
    if any(skill not in SKILLS for skill in expected):
        return f"unmapped requirements {expected}"
    wanted = {SKILLS[skill]: level for skill, level in expected.items() if level > 1}
    actual = equipped_requirements(local)
    return "match" if actual == wanted else f"{actual}->{wanted}"


def requirement_review(item_id, local, difference):
    if item_id in WIKI_REQUIREMENTS_BY_ID:
        page, expected = WIKI_REQUIREMENTS_BY_ID[item_id]
        actual = equipped_requirements(local)
        if actual == expected:
            return f"match (OSRS Wiki: {page})"
        return f"OSRS Wiki {page}: {actual}->{expected}"
    if difference in ("match", "source missing"):
        return difference
    return "Open: verify with the current Wiki before editing."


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
    if normalized in ("pet rock", "easter ring", "banner", "crate with zanik", "phasmatys flag", "noose wand", "magic butterfly net"):
        return "Outside combat gear: cosmetic, quest, activity or Hunter equipment."
    if item_id in (22873, 22874, 22875) and stats == "magic_damage 1.0->0":
        return "Matches live Dagon'hai robes. The Wiki ornament pages describe an archived poll variant."
    return OPEN_STATIC_REVIEWS.get(item_id, "Open: confirm source values and local equipment behaviour.")


def effect_review(item_id, osrs_id, label):
    if item_id in HISTORICAL_VARIANTS:
        return HISTORICAL_VARIANTS[item_id]
    if label in ("Void knight", "Elite void"):
        return ("GEAR-TRACE-COMPLEET block 5 tested five ranged Void combinations in "
                "systems-20261216-081508. See OsrsCombatExactnessTests for the formula tests.")
    if label in BARROWS_FAMILIES:
        return f"BOSSES-BARROWS-GWD/10 (player gear and brothers). {BARROWS_FAMILIES[label]}"
    if label == "Amulet of the damned":
        return ("BOSSES-BARROWS-GWD/10 references AmuletOfTheDamned.kt:39-80 for the six player-set "
                "effects. Individual PvP/PvM integration remains open.")
    if label == "Blood moon":
        return ("MoonSets.kt:24-28,63-66,109-121 and OsrsMoonsImportTests cover equipment, "
                "Bloodrager and the Blood Infusion wiring; PvP/PvM integration remains open.")
    if label == "Blue moon":
        return ("MoonSets.kt:29-31,67-70 and OsrsMoonsImportTests cover equipment and "
                "Frostweaver/Break Shackles wiring; BLUE-MOON-SPEC-GELUID covers audio. "
                "PvP/PvM integration remains open.")
    if label == "Crystal" and osrs_id in (23971, 23975, 23979):
        return ("Crystal helm, legs and body add per-piece ranged accuracy and damage with crystal bows. "
                "Local CrystalEquipment.kt:95-122 and CrystalEquipmentTests.kt:15-28 match the DPS donor "
                "PlayerVsNPCCalc.ts:581-584, 740-743. PvP/PvM integration remains open.")
    if item_id in (26032, 26033, 26034):
        return ("Justiciar's full set reduces styled NPC damage only. Final damage rounds down (DPS donor "
                "NPCVsPlayerCalc.ts:95-101 and Jagex The Theatre of Blood), with a minimum reduction of 1 "
                "(OSRS Wiki Justiciar armour). OsrsRaidUpgradesTests covers the rounding. Full-set integration remains open.")
    if item_id == 22413:
        return ("Evoke costs 75%, doubles accuracy and guarantees a bolt proc on an eligible successful hit. "
                "The passive now boosts damage and emerald poison on ordinary procs and on Evoke. "
                "See OsrsCrossbowSpecialsTests and EnchantedBoltsTests; Sapphire prayer drain has conflicting Wiki evidence.")
    if label == "Bone weapons":
        return ("Snipe and Backstab guarantee accuracy if the last damaging hit came from someone else "
                "or the target has taken no damage. Defence can only drain from base or higher; Backstab "
                "rolls against stab. Wiki Dorgeshuun crossbow and Bone dagger; Near Reality "
                "SpecialAttack.java:812-821,906-919; OsrsCrossbowSpecialsTests.")
    if label in ("Dragon halberd", "Crystal halberd"):
        return ("Sweep damages the primary and targets on the two flanking tiles against slash defence, "
                "or lands two hits on a large primary. Void DragonHalberd.kt:19-31, Near Reality "
                "SpecialAttack.java:531-545, DPS PlayerVsNPCCalc.ts:159-179 and both item Wiki pages. "
                "SplashTargetTests covers geometry and large targets.")
    if label in ("Dragon scimitar", "Dragon mace"):
        return ("Special accuracy uses slash defence for Sever and crush defence for Shatter. "
                "DPS PlayerVsNPCCalc.ts:159-179, the item Wiki page and SplashTargetTests.")
    if label in ("Dragon spear", "Zamorakian spear", "Zamorakian hasta"):
        return ("Shove costs 25% on success, has five-tick attack delay, refunds when it cannot stun, "
                "and checks straight then diagonal collision. Player bind immunity starts when the stun ends. "
                "Void SpearShove.kt:18-35, Near Reality DragonSpearCombat.java:41-54, "
                "Wiki Dragon spear and the stun conformance scenario.")
    if label == "Staff of balance":
        return ("Power of Death costs 100%, halves melee for up to 100 ticks, and ends after an "
                "unprotected damaging hit. Staff-of-balance conformance covers 14 checks including PvP and PvM. "
                "Wiki Staff of balance, Near Reality SpecialAttack.java:969-987; local visuals and sound remain open.")
    return ""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("C:/RSPS"))
    parser.add_argument("--items", type=Path, default=Path("data/cfg/items.yml"))
    parser.add_argument("--prior-inventory", type=Path, help="Older conformance gear-inventory.tsv with sourced identities")
    parser.add_argument("--baseline-ref", help="Git ref to compare before this round of equipment fixes")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    donors = args.root / "import-source/donors/github-1712"
    dps_dir = donors / "weirdgloop_osrs-dps-calc/cdn/json"
    dps = json.loads((dps_dir / "equipment.json").read_text(encoding="utf-8"))
    wiki_rows = json.loads((args.root / "reference/weapons/osrs_weapons.json").read_text(encoding="utf-8"))["weapons"]
    aliases = json.loads((dps_dir / "equipment_aliases.json").read_text(encoding="utf-8"))
    canonical = {int(alias): base for alias, base in aliases.items()}
    reboxed = json.loads((donors / "0xNeffarion_osrsreboxed-db/docs/items-complete.json").read_text(encoding="utf-8"))
    by_id = {entry["id"]: entry for entry in dps}
    by_name = defaultdict(list)
    for entry in dps:
        by_name[normalize(entry["name"])].append(entry["id"])
    wiki_by_id = defaultdict(list)
    for entry in wiki_rows:
        for item_id in entry["osrs_ids"]:
            wiki_by_id[item_id].append(entry)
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
    baseline = {}
    if args.baseline_ref:
        original = subprocess.check_output(["git", "show", f"{args.baseline_ref}:data/cfg/items.yml"])
        baseline = {item["id"]: item.get("equipment") for item in yaml.load(original, Loader=yaml.CSafeLoader)}
    counts = Counter()
    families = defaultdict(Counter)
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output / "items.tsv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        writer.writerow(("local_id", "name", "family", "slot", "osrs_id", "identity", "candidates", "dps_id",
                         "stats_slot_speed_handedness", "wiki_page", "wiki_stats_slot_speed_handedness",
                         "wiki_special_name", "wiki_special_energy", "static_review", "changes_since_baseline",
                         "requirements_osrsreboxed",
                         "requirement_review", "effect_evidence", "effect_review",
                         "prior_wearability", "prior_variant", "prior_source_version",
                         "prior_effect_reference", "prior_test_coverage",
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
            if osrs_id is None:
                exact_wiki = [row for row in wiki_by_id[item_id] if normalize(row["name"]) == normalize(name)]
                if len(exact_wiki) == 1:
                    osrs_id, identity = item_id, "same id and Wiki name"
            if osrs_id is None and candidates:
                identity = "name candidates"
            reference = by_id.get(osrs_id) or by_id.get(canonical.get(osrs_id))
            wiki = wiki_reference(wiki_by_id.get(osrs_id, ()), name)
            special = (wiki.get("special") or {}) if wiki else {}
            label, effects = family(name)
            stats = "source missing"
            wiki_stats = "source missing"
            reqs = requirements(equipment, reboxed.get(str(osrs_id)))
            if reference:
                stats = "; ".join(compare(equipment, reference)) or "match"
            if wiki:
                wiki_stats = "; ".join(compare_wiki(equipment, wiki)) or "match"
            review_stats = wiki_stats if stats == "source missing" else stats
            if stats == "match" and wiki_stats != "source missing":
                review_stats = wiki_stats
            if item_id in HISTORICAL_VARIANTS or (
                effects == "open" and historical.get("test_coverage") not in (None, "", "NOT_TESTED")
            ):
                effects = "see earlier per-item evidence"
            previous = baseline.get(item_id)
            changes = differences(previous, equipment) if previous is not None else []
            counts[identity] += 1
            families[label]["items"] += 1
            families[label]["changed items"] += bool(changes)
            families[label]["stats match" if stats == "match" else "stats open"] += 1
            families[label]["Wiki stats match" if wiki_stats == "match" else "Wiki stats open"] += 1
            req_review = requirement_review(item_id, equipment, reqs)
            families[label]["reqs match" if req_review.startswith("match") else "reqs open"] += 1
            families[label][effects] += 1
            writer.writerow((item_id, name, label, equipment["equip_slot"], osrs_id, identity,
                             ",".join(map(str, candidates)), reference["id"] if reference else "",
                             stats, wiki["page"] if wiki else "", wiki_stats,
                             special.get("special_name", ""), special.get("energy_percent", ""),
                             static_review(item_id, name, review_stats, effects),
                             "; ".join(changes),
                             reqs, req_review, effects, effect_review(item_id, osrs_id, label),
                             historical.get("wearability", ""), historical.get("variant", ""),
                             historical.get("source_version", ""), historical.get("effect_reference", ""),
                             historical.get("test_coverage", ""),
                             "2026-12-25" if 26026 <= item_id <= 26410 else ""))
    with (args.output / "families.tsv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        columns = ("items", "changed items", "stats match", "stats open", "Wiki stats match", "Wiki stats open",
                   "reqs match", "reqs open",
                   "see earlier family evidence", "see earlier per-item evidence", "owner exclusion",
                   "owner PvP balance", "runtime scenario", "changed special", "partial Shove review", "open")
        writer.writerow(("family", *columns))
        for label, results in sorted(families.items(), key=lambda row: normalize(row[0])):
            writer.writerow((label, *(results[column] for column in columns)))
    print(f"{sum(counts.values())} equipment rows, {len(families)} families, identities: {dict(counts)}")


if __name__ == "__main__":
    main()
