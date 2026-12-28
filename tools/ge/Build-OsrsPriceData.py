"""A14: build the id-keyed OSRS price data the server reads (run by a human/agent on the laptop, never on the VPS).

python -I tools\ge\Build-OsrsPriceData.py            fetch /mapping + /1h from the OSRS Wiki real-time price API and rebuild
python -I tools\ge\Build-OsrsPriceData.py --offline  rebuild the id map from the checked-in mapping (no network)

Writes data\cfg\ge\ in the script's worktree:
  osrs-item-mapping.json        {"<osrsId>": "<osrs name>"}           OSRS Wiki /mapping (names only)
  osrs-hourly-fallback.json     raw /1h response + "latest" for items without an hourly trade                     offline fallback / first-boot prices
  osrs-item-id-map.json         {"<local667Id>": <osrsId>}            which OSRS item each 667 item is (rules below)
  osrs-item-id-map-audit.tsv    local id, our name, osrs id, osrs name, rule   (the Keurmeester spot-checks this)
Rules (AGENTS.md 1.6, never guess a pair), strongest first:
  roster      OSRS_IMPORT_MASTER.yml roster pair local_item_id -> upstream_item_id (the import tool's sourced map)
  same-id-name   same id in both caches AND the names are equal after key()
  same-id-alias  previously verified rename at the same id, with both names checked
  same-id-model  same id AND same inventory model id AND same first inventory option (catches renames: Karil's top = Karil's leathertop)
Worn states without their own OSRS price keep their own cache value; an intact item is not an identity alias for a worn item.
Everything else is resolved at runtime by name (OsrsGuidePrices), and finally the cache value.
"""
import argparse, json, os, re, sys, urllib.request

ROOT = r"C:\RSPS"
WORKTREE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, r"tools\cache667"))
UA = "pricedata-fetch/1.0"
API = "https://prices.runescape.wiki/api/v2/osrs"
SAME_ID_ALIASES = {
    199: ("Grimy guam", "Grimy guam leaf"),
    207: ("Grimy ranarr", "Grimy ranarr weed"),
    209: ("Grimy irit", "Grimy irit leaf"),
    4207: ("Crystal seed", "Crystal weapon seed"),
    8007: ("Varrock teleport", "Varrock teleport (tablet)"),
    8010: ("Camelot teleport", "Camelot teleport (tablet)"),
    8012: ("Watchtower t'port", "Watchtower teleport (tablet)"),
}

# UITERLIJK-667 (28-12-2026): the 667 item that took over its OSRS import copy (DuplicateItems.TO_667) keeps the OSRS price.
MERGED = {19443: 12490, 19445: 12492, 19451: 12498, 19453: 12500, 19459: 12506, 19461: 12508, 19480: 12642, 13355: 19724, 19320: 23339}


def fetch(route):
    req = urllib.request.Request(API + route, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def key(name):
    return re.sub(r"\s+\(", "(", name.lower()).strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--cache", default=os.path.join(WORKTREE, "data", "cache"),
                        help="read item definitions from this 667 cache")
    args = parser.parse_args()
    offline = args.offline
    out = os.path.join(WORKTREE, "data", "cfg", "ge")
    mp_path = os.path.join(out, "osrs-item-mapping.json")
    if not offline:
        mapping = json.loads(fetch("/mapping"))
        names = {m["id"]: m["name"] for m in mapping}
        hour = json.loads(fetch("/1h"))
        latest = json.loads(fetch("/latest"))["data"]
        # items without a trade in the last hour: the latest high/low trade (the server does the same: OsrsPriceSync.compute)
        hour["latest"] = {k: v for k, v in latest.items()
                          if (v.get("high") or v.get("low")) and not (hour["data"].get(k) or {}).get("avgHighPrice")
                          and not (hour["data"].get(k) or {}).get("avgLowPrice")}
    else:
        with open(mp_path, encoding="utf-8") as f:
            names = {int(k): v for k, v in json.load(f).items()}

    import items as rs667
    import osrs_items
    from js5 import Cache
    it = rs667.Items()
    it.c = Cache(args.cache)
    osrs = osrs_items.Osrs()
    yml = open(os.path.join(ROOT, "OSRS_IMPORT_MASTER.yml"), encoding="utf-8").read()
    roster = {}
    for a, b in re.findall(r"local_item_id: (\d+)\n\s+name: .*\n\s+upstream_item_id: (\d+)", yml):
        roster.setdefault(int(a), int(b))

    result, audit = {}, []
    for iid in it.all_ids():
        d = it.get(iid)
        if not d or not d["name"] or d["name"].lower() == "null" or 98 in d:
            continue  # noted items are unnoted by every caller
        if iid in roster and roster[iid] in names:
            result[iid] = roster[iid]
            audit.append((iid, d["name"], roster[iid], names[roster[iid]], "roster"))
            continue
        if iid in MERGED and MERGED[iid] in names:
            result[iid] = MERGED[iid]
            audit.append((iid, d["name"], MERGED[iid], names[MERGED[iid]], "merged"))
            continue
        if iid not in names:
            continue
        if key(d["name"]) == key(names[iid]):
            result[iid] = iid
            audit.append((iid, d["name"], iid, names[iid], "same-id-name"))
            continue
        alias = SAME_ID_ALIASES.get(iid)
        if alias and (key(d["name"]), key(names[iid])) == tuple(map(key, alias)):
            result[iid] = iid
            audit.append((iid, d["name"], iid, names[iid], "same-id-alias"))
            continue
        try:
            od = osrs.get(iid)
        except Exception:
            od = None
        if od and od.get("model") is not None and od.get("model") == d.get("model") and od["inv"][1:2] == d["inv"][1:2]:
            result[iid] = iid
            audit.append((iid, d["name"], iid, names[iid], "same-id-model"))

    if not offline:
        with open(mp_path, "w", encoding="utf-8", newline="\n") as f:
            json.dump({str(k): v for k, v in names.items()}, f, ensure_ascii=False, sort_keys=True, indent=0)
        with open(os.path.join(out, "osrs-hourly-fallback.json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(hour, f, separators=(",", ":"))
    with open(os.path.join(out, "osrs-item-id-map.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({str(k): v for k, v in sorted(result.items())}, f, indent=0)
    with open(os.path.join(out, "osrs-item-id-map-audit.tsv"), "w", encoding="utf-8", newline="\n") as f:
        f.write("local_id\tour_name\tosrs_id\tosrs_name\trule\n")
        for row in sorted(audit):
            f.write("\t".join(str(x) for x in row) + "\n")
    from collections import Counter
    print("mapped", len(result), Counter(r[4] for r in audit))


if __name__ == "__main__":
    main()
