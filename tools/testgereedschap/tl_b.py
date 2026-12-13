"""N620 TESTBIBLIOTHEEK - de vaste test-runner voor ALLE content (eigenaar 14-11 'zo uitgebreid mogelijk').

Praat direct met de commandopoort van de testserver (token uit game.yml, nooit geprint): ~0,1 s per vraag i.p.v. ~1 s PowerShell.

  python tl.py cmd <commando ...>                 een commando, antwoord op stdout
  python tl.py state <speler>                     teststate (alles in 1 regel)
  python tl.py events <speler> [since]            genummerde gebeurtenissen na <since>
  python tl.py wait <speler> <regex> <sec> [since] wacht op een gebeurtenis (meldingen, vensters, geluid, anim, deny ...)
  python tl.py waitstate <speler> <regex> <sec>   wacht tot teststate de regex bevat (bv. 'npcs=\\[\\]' of 'hp=0/')
  python tl.py hook <commando>                    TestHook van de client (TL_SLOT=1|2|3): ping, state, fps, view on|off, shot <png> ...
  python tl.py stopjob <tekst>                    stopt bash/powershell/python-processen met <tekst> in de commandoregel (nooit zichzelf)
  python tl.py run <scenario.txt> [VAR=waarde ...] een SCENARIO: stop bij eerste FAIL, met foto, zichtbare onderdelen en laatste 8 events

Poort: env TL_PORT (standaard 50217 = testserver). LIVE (A9, 28-11): TL_LIVE=1 TL_SLOT=3 -> commando's via lc.sh (ssh, alleen
check78/check79); event:/state: werken op live mogelijk niet - gebruik daar SETUP, KLIK (zonder verwacht) en FOTO. Meestal via live_ronde.sh.

SCENARIO-BESTAND (een regel per opdracht; # = commentaar; ${VAR} wordt vervangen, ook ${SPELER};
  '~dx ~dz' = tegel relatief aan de speler, bv. 'oploc ${SPELER} 5 15273 ~9 ~0' - ook op live via teststate):
  NAAM ma2-symbool
  SPELER teamtest1
  VAR x=3105
  SETUP as ${SPELER} gear_maxmage            commando zonder controle (fout = alleen melden)
  STAP <naam> | <commando> | <verwacht> | <sec>   (velden gescheiden door ' | ' MET spaties; regex mag a|b bevatten)
       <verwacht> = '-' (niets) | 'reply:<regex>' (antwoord) | 'event:<regex>' (gebeurtenis NA het commando, standaard)
                    | 'state:<regex>' (teststate) | 'nostate:<regex>' (weg uit teststate) | 'noevent:<regex>' (mag NIET komen binnen <sec>)
                    | 'geluid:<nr>' (server stuurt geluid) | 'geluid:geen' (geen geluid gedurende <sec>)
                    meerdere met ' && '. KLIK en STAP tonen geluid, animatie, gfx en chat uit testevents.
  HOOK <commando>                            client-stap via de TestHook (err = FAIL); de eerste zet de client op 'view on'
                                             (alleen kijken, eigenaar kan niet per ongeluk ingrijpen), aan het eind 'view off'
  KLIK spel <x> <y> [knop] [| ...]           vaste plek in het spelkader van 765x503, bijvoorbeeld bij een tegel zonder naam;
                                             de runner meet per klik waar het spelkader nu staat. Gebruik waar mogelijk een doel hieronder.
  KLIK menu <tekst> [| ...]                  regel van het OPEN rechtsklikmenu op tekst (na 'KLIK spel x y right'), geen vaste pixel
  KLIK knop <if> <comp> [slot] [optie]       onderdeel uit het huidige frame, met optionele menuactie
  KLIK tekst <tekst> [| ...]                 exacte zichtbare tekst, kleurcodes genegeerd
  KLIK item <naam|id> [:: optie]            item in een getekend venster, bijvoorbeeld 'KLIK item 995 :: Examine'
  KLIK npc|object <naam> [:: optie]         naam of id van een zichtbaar scenedoel, bijvoorbeeld 'KLIK npc Man :: Talk-to'
  KLIK <x> <y> [knop] [| <verwacht> | <sec>]  ECHTE klik in de client (TestHook click: door de muisafhandeling van de client zoals een speler),
                                             daarna optioneel wachten op <verwacht> (zelfde vormen als STAP, bv. 'event:interface 1256')
                                             i.p.v. een vaste sleep. Bewijs voor een knop = KLIK, nooit 'ifbutton' (die slaat de client over).
  SLEEP spel <x1> <y1> <x2> <y2> [foto]     slepen met de linkermuisknop; [foto] = foto halverwege met de knop ingedrukt
  FOTO <naam.png>                            foto via de TestHook (TL_SLOT) in screens\scenario\<naam>-<tijd>\ (absoluut pad mag ook);
                                             aan het eind EEN overzichtsfoto _overzicht.png met alle foto's verkleind (1 plaatje bekijken)
  BEGIN uit | resizable [b h]                het VASTE BEGIN draait vanzelf voor elk script met de testclient (scenarios/opzet/begin.txt: inloggen als
                                             SPELER, alles dicht, 765x503 fixed, LOW detail, geladen). Alleen deze regel als het anders moet.
  GEBRUIK <bestand>                          gedeelde opzet (bv. GEBRUIK opzet/bot-maxmelee.txt), regels worden ingevoegd
  WACHT <sec>                                alleen als er echt niets is om op te wachten (liever event:/state:)
  ZOLANG <max> | <commando> | <tot-regex state/event>   herhaal commando tot de regex komt (bv. aanvallen tot de npc dood is)
  CONTROLE venster [if] [| reply:<regex>]   meet tekst, knoppen en centrering. Zonder verwachting meldt hij alle bevindingen.
  CONTROLE osrs <if> [| reply:<regex>]      vergelijkt het open venster met zijn gekoppelde OpenRS2-cachegroep.
  CONTROLE knoppen <if> | <klik om te openen> [>> meer kliks] [| reply:<regex>]
       test elke zichtbare gelabelde optie, met sluit/heropen per knop en alleen op teamtest op de testserver.
  CONTROLE lopen npc|object <naam> [:: optie] [| reply:<regex>]
       volgt de tegels per servertick na een echte klik. Meldt stilstand, lussen, afstand en omwegen.
DOORGAAN boven de stappen behoudt de oude afhandeling voor matrixrondes.
Vaste coördinaten in nieuwe of gewijzigde scripts vereisen '# vast: <reden>' aan het einde van die regel.
Ongewijzigde scripts uit de vastgelegde lijst tl_vaste_basis.tsv mogen hun vaste coördinaten blijven gebruiken.
python tl.py zie [if] toont de getekende onderdelen, één regel per onderdeel.
TL_CLIENT_LOG en TL_SERVER_LOG wijzen zo nodig naar lokale kopieën van de actuele logbestanden.
Rapport: work\claude-scripts\testruns\<naam>-<tijd>.txt; slotregel 'RESULTAAT <naam>: x/y PASS ...' (die zet de agent in de chat).
"""

from functools import lru_cache
import hashlib
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import sys
from tempfile import TemporaryDirectory
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.path.append("C:/RSPS/work/claude-scripts/lib")
import tl_begin  # noqa: E402
import tl_live  # noqa: E402

YML = r"C:\RSPS\game\game\game.yml"
RUNS = r"C:\RSPS\work\claude-scripts\testruns"
SHOT = r"C:\RSPS\work\claude-scripts\shot.sh"
LC = r"C:/RSPS/work/claude-scripts/lc.sh"
SCREENS = r"C:\RSPS\screens\scenario"
BASH = r"C:\Program Files\Git\bin\bash.exe"
SCENARIOS = Path("C:/RSPS/work/claude-scripts/scenarios")
FIXED_BASE = Path(__file__).with_name("tl_vaste_basis.tsv")
IFBUTTON_WARN = ("LET OP: 'ifbutton' slaat de client over (server-injectie) - werkt een knop alleen zo, dan kan hij met een echte klik "
                 "kapot zijn (HOUSE-VIEWER 28-11). Bewijs met KLIK x y.")


def canvas_width(slot=None):
    m = re.search(r"canvas (\d+)x", hook("ping", slot))
    return int(m.group(1)) if m else None


def canvas_top(slot=None):
    """Height of the client's own title bar above the canvas (INTRO-NIEUW/60: it was counted as game, clicks landed ~18 px too high)."""
    m = re.search(r"canvas \d+x\d+ at -?\d+,(-?\d+)", hook("ping", slot))
    return max(0, int(m.group(1))) if m else 0


def game_box(im, cw=None, top=0):
    """Where the 765x503 game frame sits in a client photo (it moves: centred, stretched, after login ~50 px). Only the canvas
    (left of the client side strip with its icons); the frame edges (chat, side panel, tabs) are never black."""
    cw = cw or im.width - 30
    top = top if top < im.height // 4 else 0
    g = im.crop((0, top, min(cw, im.width), im.height)).convert("L").point(lambda v: 255 if v > 12 else 0)
    b = g.getbbox()
    return (b[0], b[1] + top, b[2], b[3] + top) if b else None


def game_xy(x, y, slot=None):
    """Game coordinates (fixed 765x503, also what the cache interface dumps use) -> click coordinates in the client now."""
    # TIJDWINST-1112/26 (12-12): in het venster van het vaste begin IS een spelpixel een canvaspixel: geen foto nodig (~1,5 s per klik)
    m = re.search(r"canvas 765x503 at (-?\d+),(-?\d+)", hook("ping", slot))
    if m:
        return (int(m.group(1)) + x, int(m.group(2)) + y), "venster 765x503"
    from PIL import Image
    tmp = os.path.join(RUNS, f"_klik{slot or os.environ.get('TL_SLOT', '1')}.png")
    r = hook("shot " + tmp.replace("\\", "/"), slot, timeout=25)
    if not r.startswith("ok"):
        return None, f"geen foto voor de klikplek: {r[:120]}"
    b = game_box(Image.open(tmp).convert("RGB"), canvas_width(slot), canvas_top(slot))
    if not b:
        return None, "spelkader niet gevonden (scherm zwart?)"
    sx, sy = (b[2] - b[0]) / 765.0, (b[3] - b[1]) / 503.0
    return (int(round(b[0] + x * sx)), int(round(b[1] + y * sy))), f"kader {b} schaal {sx:.3f}"


def plain(text):
    return re.sub(r"<[^>]*>", "", text).strip().casefold()


def contains(rect, point):
    left, top, right, bottom = rect
    return left <= point[0] < right and top <= point[1] < bottom


def target_point(rows, kind, query):
    """Resolve visible widgets and refuse overlaps before a mouse event is sent."""
    def matches(row):
        if kind == "knop":
            group, component, slot = query
            return (row["if"], row["comp"]) == (group, component) and (slot is None or row["slot"] == slot)
        if kind == "tekst":
            return plain(row["text"]) == plain(query)
        return row["item"] >= 0 and (str(row["item"]) == query or plain(row["itemName"]) == plain(query))

    hits = [(index, row) for index, row in enumerate(rows) if "if" in row and matches(row)]
    visible = [(index, row) for index, row in hits if not row.get("clipped")]
    if not visible:
        raise ValueError("doel afgeknipt" if hits else "doel ontbreekt, is verborgen of staat buiten beeld")
    if len(visible) != 1:
        ids = ", ".join(f"{row['if']}:{row['comp']}:{row['slot']}" for _, row in visible)
        raise ValueError(f"doel komt {len(visible)} keer voor ({ids})")
    index, row = visible[0]
    point = row["x"] + row["w"] // 2, row["y"] + row["h"] // 2
    by_id = {widget_key(widget): widget for widget in rows if "if" in widget}
    for other in rows[index + 1:]:
        if "if" not in other or not contains(other["clip"], point):
            continue
        if not (other["click"] or other.get("intercept")) and descendant_of(other, row, by_id):
            continue
        if other["block"] or other["click"] and (kind != "tekst" or other["if"] != row["if"]):
            raise ValueError(f"doel bedekt door {other['if']}:{other['comp']}:{other['slot']}")
    return row, point


def target_rows(selector=""):
    answer = hook(f"targets {selector}".rstrip())
    if not answer.startswith("ok targets "):
        raise ValueError(answer)
    return json.loads(answer[len("ok targets "):])


def inspect_widgets(selector=""):
    answer = hook(f"inspect {selector}".rstrip())
    if not answer.startswith("ok inspect "):
        raise ValueError(answer)
    return json.loads(answer[len("ok inspect "):])


def widget_key(row):
    return row["if"], row["comp"], row["slot"]


def widget_id(row):
    return ":".join(map(str, widget_key(row)))


def widget_bounds(row):
    return row["x"], row["y"], row["x"] + row["w"], row["y"] + row["h"]


def descendant_of(child, ancestor, by_id):
    layer = child.get("layer", -1)
    seen = set()
    while layer != -1 and layer not in seen:
        key = (layer >> 16, layer & 65535, -1)
        if key == widget_key(ancestor):
            return True
        seen.add(layer)
        layer = by_id.get(key, {}).get("layer", -1)
    return False


def intersection(first, second):
    return max(first[0], second[0]), max(first[1], second[1]), min(first[2], second[2]), min(first[3], second[3])


def overlaps(first, second):
    left, top, right, bottom = intersection(first, second)
    # Font padding includes room for descenders and accents beyond typical glyphs.
    return right - left > 2 and bottom - top > 2


def window_findings(rows, group=None):
    widgets = [row for row in rows if row.get("kind") != "text"]
    chosen = [row for row in widgets if group is None or row["if"] == group]
    if not chosen:
        raise ValueError(f"venster {group} ontbreekt of is verborgen")
    chosen_ids = {widget_key(row) for row in chosen}
    by_id = {widget_key(row): row for row in widgets}
    text_rows = [row for row in rows if row.get("kind") == "text" and widget_key(row) in chosen_ids]
    findings = []
    for index, row in enumerate(text_rows):
        widget = by_id[widget_key(row)]
        if not plain(row["text"]):
            continue
        width, height = row["needed"]
        if width > widget["w"] or height > widget["h"] + 2 or row["actualLines"] > row["fitsLines"]:
            findings.append(f"tekst past niet {widget_id(row)} ({width}x{height} in {widget['w']}x{widget['h']}): {row['text']}")
        for other in text_rows[index + 1:]:
            if row["if"] != other["if"] or not plain(other["text"]) or widget_key(row) == widget_key(other):
                continue
            if any(overlaps(intersection(a, widget["clip"]), intersection(b, by_id[widget_key(other)]["clip"]))
                   for a in row["lines"] for b in other["lines"]):
                findings.append(f"tekst overlapt {widget_id(row)} / {widget_id(other)}: {row['text']} / {other['text']}")
    for index, row in enumerate(widgets):
        if widget_key(row) not in chosen_ids or not row["click"] or row["item"] >= 0:
            continue
        if row["clipped"]:
            findings.append(f"knop buiten beeld of venster {widget_id(row)} ({', '.join(row['ops'])})")
            continue
        point = row["x"] + row["w"] // 2, row["y"] + row["h"] // 2
        for other in widgets[index + 1:]:
            # Child artwork and action labels are part of the button itself.
            if not (other["click"] or other.get("intercept")) and descendant_of(other, row, by_id):
                continue
            if other["block"] and contains(other["clip"], point):
                findings.append(f"knop bedekt {widget_id(row)} door {widget_id(other)}")
                break
    for current in dict.fromkeys(row["if"] for row in chosen):
        roots = [r for r in chosen if r["if"] == current and r["layer"] == -1
                 and r["type"] == 0 and r["w"] >= 180 and r["h"] >= 100]
        if not roots:
            continue
        root = max(roots, key=lambda row: row["w"] * row["h"])
        left, top, right, bottom = widget_bounds(root)
        h_left, h_top, h_right, h_bottom = root["host"]
        off_x, off_y = (left + right - h_left - h_right) // 2, (top + bottom - h_top - h_bottom) // 2
        if abs(off_x) > 2 or abs(off_y) > 2:
            findings.append(f"venster {current} uit het midden ({off_x:+d}, {off_y:+d} px)")
    return findings


OSRS_CACHE = Path("C:/RSPS/import-source/openrs2-2686/cache")
OSRS_GROUPS = Path("C:/RSPS/register/naslag/INTERFACE-MATEN-0712.tsv")
OSRS_DUMP = Path("C:/RSPS/tools/cache667/osrs_ifdump.py")
WINDOW_PARTS = {3, 4, 5, 6, 9}


@lru_cache(maxsize=1)
def osrs_groups():
    groups = {}
    with OSRS_GROUPS.open(encoding="utf-8-sig") as source:
        for line in source:
            fields = line.rstrip("\n").split("\t")
            if len(fields) < 4:
                continue
            local, _, _, group, *_ = fields
            if local.isdecimal() and group.isdecimal():
                notes = fields[7] if len(fields) > 7 else ""
                references = re.search(r"667 comp (\d+).*?OSRS comp (\d+)", notes)
                groups[int(local)] = (int(group), *(map(int, references.groups()) if references else (None, None)))
    return groups


def osrs_window(group, viewport):
    with TemporaryDirectory() as work:
        destination = Path(work) / "interface.json"
        result = subprocess.run([sys.executable, "-B", str(OSRS_DUMP), str(OSRS_CACHE), str(group),
                                 "--json", str(destination)], stdout=subprocess.DEVNULL,
                                stderr=subprocess.PIPE, text=True, timeout=15)
        if result.returncode or not destination.is_file():
            raise ValueError(f"OpenRS2 groep {group} niet gelezen: {result.stderr.strip()[:160]}")
        source = json.loads(destination.read_text(encoding="utf-8"))
    return osrs_layout(source, viewport)


def osrs_layout(source, viewport):
    parts = {row["id"]: row for row in source}
    sizes = {0: lambda value, parent: value, 1: lambda value, parent: parent - value,
             2: lambda value, parent: value * parent >> 14}

    def position(mode, value, parent, size):
        middle = (parent - size) // 2
        proportional = value * parent >> 14
        return (value, value + middle, parent - size - value,
                proportional, proportional + middle, parent - size - proportional)[mode]

    @lru_cache(maxsize=None)
    def layout(component):
        row = parts[component]
        if row.get("hidden") or row.get("err"):
            return None
        parent = (0, 0, *viewport) if row["parent"] == -1 else layout(row["parent"])
        if parent is None:
            return None
        px, py, pw, ph = parent
        w = sizes[row.get("wmode", 0)](row["w"], pw)
        h = sizes[row.get("hmode", 0)](row["h"], ph)
        x = px + position(row.get("xmode", 0), row["x"], pw, w)
        y = py + position(row.get("ymode", 0), row["y"], ph, h)
        return x, y, w, h

    visible = []
    skipped = 0
    for row in source:
        try:
            rect = layout(row["id"])
        except (IndexError, KeyError, RecursionError):
            skipped += 1
            continue
        if rect and rect[2] > 0 and rect[3] > 0:
            visible.append(row | dict(zip(("x", "y", "w", "h"), rect)))
    return visible, skipped


def window_outline(widgets):
    parts = [widget_bounds(row) for row in widgets if row["type"] in WINDOW_PARTS]
    if not parts:
        raise ValueError("geen zichtbare onderdelen voor de vensterrand")
    left = min(rect[0] for rect in parts)
    top = min(rect[1] for rect in parts)
    return left, top, max(rect[2] for rect in parts) - left, max(rect[3] for rect in parts) - top


def paired_parts(widgets):
    labels = {}
    for row in widgets:
        for label in {plain(row.get("text", "")), *(plain(op) for op in row.get("ops", []))} - {""}:
            labels.setdefault(label, []).append(row)
    return labels


def osrs_findings(rows, local_group):
    mapping = osrs_groups().get(local_group)
    if mapping is None:
        return [f"geen OSRS-koppeling voor venster {local_group}"]
    group, local_border, osrs_border = mapping
    widgets = [row for row in rows if row["if"] == local_group and row.get("kind") != "text"
               and row["clip"][0] < row["clip"][2] and row["clip"][1] < row["clip"][3]]
    if not widgets:
        raise ValueError(f"open eerst venster {local_group}")
    base = next((widget for widget in widgets if widget["layer"] == -1), widgets[0])
    left, top, right, bottom = base["host"]
    source, skipped = osrs_window(group, (right - left, bottom - top))
    local = [row | {"x": row["x"] - left, "y": row["y"] - top} for row in widgets]
    rendered = {widget_key(row): row["text"] for row in rows if row.get("kind") == "text"}
    for row in local:
        row["text"] = rendered.get(widget_key(row), row["text"])
    local_frame = next((row for row in local if row["comp"] == local_border and row["slot"] == -1), None)
    osrs_frame = next((row for row in source if row["id"] == osrs_border), None)
    axes = ("x", "y", "w", "h")
    a = tuple(local_frame[axis] for axis in axes) if local_frame else window_outline(local)
    b = tuple(osrs_frame[axis] for axis in axes) if osrs_frame else window_outline(source)
    output = [f"OpenRS2 2686 groep {group}, speelvak {right - left}x{bottom - top}"]
    if a != b:
        output.append(f"venster x,y,b,h 78legacy {a} / OSRS {b}")
    here, there = paired_parts(local), paired_parts(source)
    unique = [label for label in here.keys() & there.keys() if len(here[label]) == len(there[label]) == 1]
    for label in sorted(unique):
        now, old = here[label][0], there[label][0]
        if widget_bounds(now) != widget_bounds(old):
            output.append(f"{label} ({widget_id(now)} / OSRS {old['id']}): x1,y1,x2,y2 {widget_bounds(now)} / {widget_bounds(old)}")
    output.append(f"{len(unique)} tekst/optielabels gekoppeld, {len(here) - len(unique)} lokaal en "
                  f"{len(there) - len(unique)} in de cache zonder unieke overeenkomst")
    if skipped:
        output.append(f"{skipped} OSRS-componenten zonder decodeerbare layout")
    return output


SKIP_OPTION = re.compile(r"\b(destroy|drop|alch\w*|log[\s-]?out|buy|sell|confirm)\b", re.I)
BUTTON_EVENT = re.compile(r"^(msg |ifopen |ifclose |iftop |sound |areasound |jingle |song )")


def button_options(rows, group):
    seen = set()
    for row in rows:
        if row.get("if") != group or row.get("kind") == "text" or row["clipped"]:
            continue
        for option in row["ops"]:
            key = widget_key(row), plain(option)
            if key not in seen:
                seen.add(key)
                yield row, option, any(SKIP_OPTION.search(plain(label)) for label in (option, row["text"], row["opBase"]))


def button_state(rows, player, group):
    state = next((row for row in rows if row.get("kind") == "state"), {})
    if plain(state.get("player", "")) != player.casefold() or "vars" not in state:
        raise ValueError(f"testclient staat niet als {player} in het spel")
    visible = [row for row in rows if row.get("clip") and row["clip"][0] < row["clip"][2]
               and row["clip"][1] < row["clip"][3]]
    target = [row for row in visible if row["if"] == group]
    return state["vars"], {row["if"] for row in visible}, target


def require_test_client(player):
    port = os.environ.get("TL_PORT", "50217")
    slot = os.environ.get("TL_SLOT", "1")
    if (os.environ.get("TL_LIVE") == "1" or not re.fullmatch(r"teamtest\d*", player)
            or not (port == "50317" and slot == "101" or port == "50217" and slot in ("1", "2"))):
        raise ValueError("controle vereist een teamtest-account op de testserver en bijbehorende testclient")


def sweep_buttons(player, group, open_steps):
    require_test_client(player)
    openers = [step.strip().partition(" ") for step in open_steps.split(">>")]
    if any(kind not in ("knop", "tekst") or not argument or SKIP_OPTION.search(plain(argument))
           for kind, _, argument in openers):
        raise ValueError("geef een veilige knop of tekst op om het venster telkens te heropenen")

    def reopen():
        button_state(inspect_widgets("state"), player, group)
        reply = cmd(f"as {player} closeall")
        if "handled=true" not in reply:
            raise ValueError(f"testvensters sluiten mislukt: {reply}")
        for kind, _, argument in openers:
            reply = click_named(kind, argument)
            if not reply.startswith("ok"):
                raise ValueError(f"heropenen mislukt bij {kind} {argument}: {reply}")
            time.sleep(0.65)
        current = inspect_widgets("state")
        if group not in button_state(current, player, group)[1]:
            raise ValueError(f"heropenen toont venster {group} niet")
        return current

    current = inspect_widgets("state")
    if group not in button_state(current, player, group)[1]:
        current = reopen()
    options = list(button_options(current, group))
    if not options:
        raise ValueError(f"venster {group} heeft geen zichtbare gelabelde opties")
    findings = []
    for row, option, skip in options:
        label = f"{widget_id(row)} {option}"
        if skip:
            findings.append(f"overgeslagen {label}")
            continue
        before = button_state(reopen(), player, group)
        since = seq_now(player)
        reply = click_named("knop", f"{row['if']} {row['comp']} {row['slot']} :: {option}")
        if not reply.startswith("ok"):
            findings.append(f"onmeetbaar {label}: {reply}")
            continue
        origin = hook("canvaspoint 0 0")
        if origin.startswith("ok canvaspoint "):
            hook("move " + origin.split(" ", 2)[2])
        deadline = time.monotonic() + 2.4
        effect = ""
        while time.monotonic() < deadline:
            seq, activity = events(player, since)
            after = button_state(inspect_widgets("state"), player, group)
            if seq is None:
                raise ValueError("testevents niet beschikbaar")
            effects = [event for event in activity if BUTTON_EVENT.match(EVENT_HEADER.sub("", event))
                       and not internal_message(event)]
            if effects:
                effect = effects[0]
            elif before[:2] != after[:2]:
                effect = "spelvariabelen of open vensters gewijzigd"
            elif before[2] != after[2]:
                effect = "getekende onderdelen gewijzigd"
            if effect:
                break
            time.sleep(0.2)
        findings.append(f"reactie {label}: {effect}" if effect else f"geen reactie {label}")
    return findings


def click_point(point, button=""):
    answer = hook(f"canvaspoint {point[0]} {point[1]}")
    if not answer.startswith("ok canvaspoint "):
        return answer
    return hook(f"click {answer.split(' ', 2)[2]} {button}".strip())


def click_named(kind, argument, before_action=None):
    query, _, option = argument.partition("::")
    query, option = query.strip(), option.strip()
    try:
        if not query:
            raise ValueError("naam of onderdeel ontbreekt")
        if kind == "knop":
            fields = query.split()
            if len(fields) < 2:
                raise ValueError("KLIK knop <if> <comp> [slot] [optie]")
            group, component = map(int, fields[:2])
            extra = fields[2:]
            slot = int(extra.pop(0)) if extra and re.fullmatch(r"-?\d+", extra[0]) else None
            option = option or " ".join(extra)
            query = group, component, slot
        if kind in ("npc", "object"):
            rows = target_rows(f"{kind} {query}")
            targets = [row for row in rows if row.get("kind") == kind]
            if not targets and not option and " " in query:
                name, option = query.rsplit(None, 1)
                rows = target_rows(f"{kind} {name}")
                targets = [row for row in rows if row.get("kind") == kind]
            if len(targets) != 1:
                raise ValueError("scenedoel ontbreekt of staat buiten beeld" if not targets
                                 else f"{len(targets)} zichtbare scenedoelen met die naam of id")
            target = targets[0]
            # Picking cylinders give candidate points. The real context menu verifies identity before an action.
            point = next((p for p in target["points"] if not any(
                row.get("block") and row["type"] != 0 and contains(row["clip"], p) for row in rows
            )), None)
            if point is None:
                raise ValueError("scenedoel bedekt door een venster")
            key = target["key"]
        else:
            target, point = target_point(target_rows(), kind, query)
            if not option:
                return click_point(point)
            widget = (target["if"] << 16) | target["comp"]
            key = (widget << 32) | (target["slot"] & 0xFFFFFFFF)
            if key >= 1 << 63:
                key -= 1 << 64
            kind = "widget"
        result = click_point(point, "right")
        if not result.startswith("ok"):
            return result
        menu = f"testmenu {kind} {key} {option}".rstrip()
        deadline = time.monotonic() + 2
        while True:
            result = hook(menu)
            if result != "err menu nog dicht" or time.monotonic() >= deadline:
                break
        if not result.startswith("ok testmenu "):
            return result
        _, _, x, y, selected = result.split(" ", 4)
        if before_action is not None:
            before_action(target, selected)
        x, y = int(x), int(y)
        return click_point((x, y))
    except (ValueError, KeyError) as error:
        return f"err {error}"


ROUTE_EVENT = re.compile(r"^\d+:c(\d+) route (\S+) (\S+) ([012]) (true|false)$")


def route_tile(text):
    x, z, level = map(int, text.split(","))
    return x, z, level


def route_gap(tile, target, width, length):
    return (max(target[0] - tile[0], tile[0] - target[0] - width + 1,
                target[1] - tile[1], tile[1] - target[1] - length + 1, 0)
            if tile[2] == target[2] else float("inf"))


def route_findings(samples, width, length, reach, shortest, settled):
    start = samples[0][1]
    moved = [start]
    distance = 0
    for previous, current in zip(samples, samples[1:]):
        _, tile, _, steps, _ = current
        if tile != previous[1]:
            delta = route_gap(tile, previous[1], 1, 1)
            if delta > 2:
                break
            moved.append(tile)
            distance += max(steps, delta)
    last_target = next((target for _, tile, target, _, _ in reversed(samples) if tile == moved[-1]), None)
    closest = route_gap(moved[-1], last_target, width, length) if last_target is not None else float("inf")
    target_moved = len({target for _, _, target, _, _ in samples if target is not None}) > 1
    findings = []
    if samples[-1][2] is None and closest > reach:
        findings.append("doel verdwenen vóór aankomst")
    if not settled:
        findings.append("loopt nog bij het einde van de meting")
    if distance == 0 and closest > reach:
        findings.append("speler blijft staan")
    if any(moved[i:i + period] == moved[i + period:i + 2 * period]
           for period in range(2, len(moved) // 2 + 1)
           for i in range(len(moved) - 2 * period + 1)):
        findings.append("speler loopt heen en weer (lus)")
    if closest > reach:
        findings.append(f"speler stopt buiten bereik: {closest:g} > {reach}")
    if shortest >= 0 and not target_moved and distance > shortest + max(2, shortest // 4):
        findings.append(f"omweg: {distance} stappen, kortste route {shortest}")
    baseline = "wisselend doel" if target_moved else ("onbereikbaar" if shortest < 0 else str(shortest))
    direct = max(0, route_gap(start, samples[0][2], width, length) - reach)
    summary = (f"{distance} stappen; kortste route {baseline}; eindafstand {closest:g}; "
               f"bereik {reach}; NPC bewoog {'ja' if target_moved else 'nee'}; "
               f"rechte afstand {direct:g}; om obstakel {'ja' if shortest > direct else 'nee'}")
    return findings, summary


def walk_check(player, argument):
    require_test_client(player)
    kind, _, name = argument.partition(" ")
    if kind not in ("npc", "object") or not name:
        raise ValueError("CONTROLE lopen npc|object <naam> [:: optie]")

    start = None

    def arm(target, selected):
        nonlocal start
        key = int(target["key"])
        if kind == "npc":
            query = f"npc {key}" + (" attack" if selected.casefold() == "attack" else "")
        else:
            x, z, _ = target["tile"]
            query = f"object {x} {z} {(key >> 14) & 31} {(key >> 32) & 0x7fffffff}"
        result = cmd(f"testroute {player} {query}").split()
        if len(result) != 9 or result[0] != "route":
            raise ValueError("routecontrole kon niet starten: " + " ".join(result))
        start = result[1:]

    try:
        clicked = click_named(kind, name, before_action=arm)
        if start is None or not clicked.startswith("ok"):
            raise ValueError(clicked)
        since, tick, tile, target, width, length, reach, shortest = start
        width, length, reach, shortest = map(int, (width, length, reach, shortest))
        samples = [(int(tick), route_tile(tile), route_tile(target), 0, False)]
        since = int(since)
        settled = False
        deadline = time.monotonic() + 38
        while time.monotonic() < deadline:
            seq, new = events(player, since)
            if seq is None:
                raise ValueError("kon routegegevens niet ophalen: " + " ".join(new))
            since = seq
            for entry in new:
                match = ROUTE_EVENT.fullmatch(entry)
                if match:
                    c, position, goal, steps, walking = match.groups()
                    if int(c) > samples[-1][0]:
                        samples.append((int(c), route_tile(position), None if goal == "-" else route_tile(goal),
                                        int(steps), walking == "true"))
            tail = samples[-3:]
            if len(samples) >= 5 and len({sample[1] for sample in tail}) == 1 and not any(sample[4] for sample in tail):
                settled = True
                break
            time.sleep(0.15)
        if len(samples) < 2:
            raise ValueError("geen serverticks ontvangen")
        skipped = [b[0] for a, b in zip(samples, samples[1:]) if b[0] != a[0] + 1]
        if skipped:
            raise ValueError(f"ontbrekende routeticks voor tick {skipped[0]}")
        findings, summary = route_findings(samples, width, length, reach, shortest, settled)
        trace = " ".join(f"{tick}:{','.join(map(str, tile))}>{','.join(map(str, target)) if target else '-'}"
                         for tick, tile, target, _, _ in samples)
        return findings, [summary, "ticks speler>doel " + trace]
    finally:
        if start is not None:
            cmd(f"testroute {player} stop")


EXCEPTION = re.compile(r"(?:^|\s)((?:[\w$]+\.)+[\w$]*(?:Exception|Error))(?=[:\s]|$)")
NOTHING = "nothing interesting happens"
COORD = r"(?:-?\d+|\$\{\w+\})"
FIXED = re.compile(
    rf"^\s*(?:KLIK\s+(?:spel\s+)?|(?:MUIS|SLEEP)\s+spel\s+|HOOK\s+(?:click|postclick|move|press|release|drag|wheel)\s+)"
    rf"{COORD}\s+{COORD}(?:\s|$)"
)
FIXED_COMMENT = re.compile(r"\s+#\s*vast:\s*(.*?)\s*$", re.IGNORECASE)


def fixed_issue(path, lines, legacy):
    mentions = [(number, line) for number, line in enumerate(lines, start=1) if FIXED.match(line)]
    if not mentions:
        return None
    try:
        name = Path(path).resolve().relative_to(SCENARIOS.resolve()).as_posix().casefold()
    except ValueError:
        name = ""
    digest = hashlib.sha256("\n".join(lines).encode("utf-8")).hexdigest()
    if name and legacy.get(name) == digest:
        return None
    for number, line in mentions:
        note = FIXED_COMMENT.search(line)
        if not note or not note.group(1).strip():
            return f"{path}:{number}: vaste coördinaten vereisen '# vast: <reden>'"
    return None


class LogWatch:
    def __init__(self, paths):
        self.offsets = {}
        for path in paths:
            path = Path(path)
            self.offsets[path] = path.stat().st_size if path.is_file() else 0

    def read(self):
        for path, offset in self.offsets.items():
            try:
                with path.open("rb") as stream:
                    bom = stream.read(2)
                    encoding = "utf-16-le" if bom == b"\xff\xfe" else "utf-16-be" if bom == b"\xfe\xff" else "utf-8"
                    end = stream.seek(0, os.SEEK_END)
                    stream.seek(offset if end >= offset else 0)
                    contents = stream.read().decode(encoding, "replace")
            except OSError:
                continue
            # A writer may have flushed part of an exception header. Leave that line for the next check.
            complete, newline, tail = contents.rpartition("\n")
            if not newline:
                continue
            self.offsets[path] = end - len(tail.encode(encoding))
            for line in complete.splitlines():
                match = EXCEPTION.search(line)
                if match:
                    return f"{path.name}: {match.group(1)}"
        return None


def scenario_logs(live):
    paths = [Path(os.environ[key]) for key in ("TL_CLIENT_LOG", "TL_SERVER_LOG") if os.environ.get(key)]
    if not live and int(os.environ.get("TL_SLOT", "1")) != 101:
        logdir = Path("C:/RSPS/launcher-logs")
        for env, pattern in (("TL_CLIENT_LOG", "client-*.out.log"), ("TL_SERVER_LOG", "game-server-test-*.out.log")):
            if not os.environ.get(env):
                newest = max(logdir.glob(pattern), key=lambda path: path.stat().st_mtime, default=None)
                if newest is not None:
                    paths.extend((newest, newest.with_name(newest.name.replace(".out.log", ".err.log")),
                                  newest.with_name(newest.name + ".err")))
    return paths


def unexpected_noop(expect, lines):
    expected = any(
        re.match(r"(?:event:)?(?:\^)?nothing interesting happens", part.strip(), re.IGNORECASE)
        or part.strip().casefold().startswith("event:") and NOTHING in part.casefold()
        for part in expect.split(" && ")
    )
    return not expected and any("msg " in line and NOTHING in line.casefold() for line in lines)


def overview(paths, dest, width=640, cols=2):
    """All photos of a run, scaled down, in ONE picture (the agent looks at 1 image instead of N)."""
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return "geen overzicht (PIL ontbreekt)"
    imgs = []
    for p in paths:
        try:
            imgs.append((p, Image.open(p).convert("RGB")))
        except OSError:
            continue
    # zwarte rand weg (de client staat vaak klein in een groot venster): EEN gezamenlijk kader, dan blijven de foto's vergelijkbaar
    box = None
    for _, im in imgs:
        b = game_box(im)
        if b:
            box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    thumbs = []
    for p, im in imgs:
        try:
            if box and im.size == imgs[0][1].size:
                im = im.crop(box)
            h = max(1, int(im.height * width / im.width))
            thumbs.append((os.path.basename(p), im.resize((width, h))))
        except OSError:
            continue
    if not thumbs:
        return "geen overzicht (geen foto's)"
    rows = [thumbs[i:i + cols] for i in range(0, len(thumbs), cols)]
    rh = [max(t[1].height for t in r) + 18 for r in rows]
    sheet = Image.new("RGB", (cols * (width + 6), sum(rh)), (30, 30, 30))
    d = ImageDraw.Draw(sheet)
    y = 0
    for r, hgt in zip(rows, rh):
        for i, (label, im) in enumerate(r):
            x = i * (width + 6)
            d.text((x + 4, y + 2), label, fill=(255, 255, 0))
            sheet.paste(im, (x, y + 18))
        y += hgt
    sheet.save(dest)
    return dest


def token():
    inblock = False
    with open(YML, encoding="utf-8") as f:
        for line in f:
            if line.startswith("commandServer:"):
                inblock = True
                continue
            if inblock and line[:1].strip():
                inblock = False
            m = re.match(r'^\s+token:\s*"?([^"\s#]+)"?', line) if inblock else None
            if m:
                return m.group(1)
    raise SystemExit("geen commandServer.token in game.yml")


TOKEN = None


def relative(text):
    """'~dx ~dz' in a command (oploc/oplocitem/tp/walk ...) = relative to the player's tile (30-11 BOUWKAMER-GUI: a house
    instance lands somewhere else at every 'pohdev enter', so a scenario cannot know the absolute tile). The 1st '~' token
    becomes x, the 2nd z; the player is the 2nd word of the command."""
    toks = text.split()
    if len(toks) < 3 or not any(t.startswith("~") for t in toks):
        return text
    m = re.search(r"@(\d+),(\d+)", cmd(f"teststate {toks[1]}"))
    if not m:
        return text
    base = [int(m.group(1)), int(m.group(2))]
    n = 0
    for i, t in enumerate(toks):
        if t.startswith("~") and n < 2:
            toks[i] = str(base[n] + int(t[1:] or 0))
            n += 1
    return " ".join(toks)


def cmd(text, timeout=20):
    global TOKEN
    if "~" in text:
        text = relative(text)
    if os.environ.get("TL_LIVE") == "1":
        # A9 op LIVE (28-11): via lc.sh = ssh naar game-command.py op de VPS; lc.sh weigert alles behalve check78/check79.
        try:
            r = subprocess.run([BASH, LC, text], capture_output=True, text=True, timeout=timeout + 20)
            keep = [x for x in (r.stdout + r.stderr).splitlines()
                    if x.strip() and not re.search(r"quantum|store now|upgraded", x, re.I)]
            return keep[-1].strip() if keep else ""
        except Exception as e:  # noqa: BLE001 - a run must report, not crash
            return f"GEEN SERVER (live: {type(e).__name__})"
    if TOKEN is None:
        # TL_TOKEN_FILE: de server op de werklaptop (lib/rb_server.sh, TL_PORT=50317) heeft de placeholder uit git, niet het lokale token.
        tf = os.environ.get("TL_TOKEN_FILE")
        TOKEN = open(tf, encoding="utf-8").read().strip() if tf else token()
    port = int(os.environ.get("TL_PORT", "50217"))
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=5) as s:
            s.settimeout(timeout)
            s.sendall(f"{TOKEN} {text}\n".encode("utf-8"))
            buf = b""
            while not buf.endswith(b"\n"):
                part = s.recv(65536)
                if not part:
                    break
                buf += part
            return buf.decode("utf-8", "replace").strip()
    except (ConnectionRefusedError, socket.timeout, OSError) as e:
        return f"GEEN SERVER ({type(e).__name__} op poort {port})"


def events(player, since=0):
    r = cmd(f"testevents {player} {since}")
    m = re.match(r"events=(-?\d+)", r)
    if not m:
        return None, [r]
    parts = r.split(" || ")[1:]
    return int(m.group(1)), parts


def seq_now(player):
    s, _ = events(player, 10**15)
    return s if s is not None else 0


SOUND_EVENT = re.compile(r"(sound|areasound|jingle|song) (-?\d+)\b")
EVENT_HEADER = re.compile(r"^\d+:c\d+ ")


def internal_message(event):
    return bool(re.match(r"msg type=\d+ '__RSPS_", EVENT_HEADER.sub("", event)))


@lru_cache(maxsize=1)
def sound_names():
    source = Path("C:/RSPS/reference/runelite/gameval/SoundEffectID.java")
    names = {}
    # NigelExperience documents the dedicated import from OSRS cache 2686.
    imports = {11121: 4023, 11122: 4024}
    if source.is_file():
        names = {int(number): name for name, number in
                 re.findall(r"int (\w+) = (\d+);", source.read_text(encoding="utf-8"))}
    for zone in ("toa", "cox"):
        root = Path(os.environ.get("TL_DATA_ROOT", "C:/RSPS/game/game/data"))
        ids = root / "cfg" / zone / "ids.tsv"
        if ids.is_file():
            for osrs, local in re.findall(r"^synth\t(\d+)\t(\d+)(?:\t|$)", ids.read_text(encoding="utf-8"), re.M):
                imports.setdefault(int(local), int(osrs))
    return names, imports


def activity_summary(seq, lines):
    if seq is None:
        return "testevents niet beschikbaar"
    audio, animation, graphics, chat = [], [], [], []
    for event in lines:
        line = EVENT_HEADER.sub("", event)
        sound = SOUND_EVENT.match(line)
        if sound:
            kind, number = sound.groups()
            name = None
            if kind in ("sound", "areasound"):
                names, imports = sound_names()
                osrs_id = imports.get(int(number))
                name = names.get(osrs_id) if osrs_id is not None else "OSRS-naam onbekend"
            audio.append(f"{kind} {number}" + (f" ({name})" if name else ""))
        elif line.startswith("self "):
            animation.extend(re.findall(r"\banim id=(-?\d+)", line))
            graphics.extend(re.findall(r"\bgfx id=(-?\d+)", line))
        elif line.startswith("msg ") and not internal_message(line):
            chat.append(line.partition(" '")[2].removesuffix("'"))
    return " | ".join((", ".join(audio) or "STIL",
                       "animatie " + (", ".join(animation) or "-"),
                       "gfx " + (", ".join(graphics) or "-"),
                       "chat " + (" / ".join(chat) or "-")))


def expect_sound(player, requested, sec, since):
    if requested != "geen" and not re.fullmatch(r"\d+", requested):
        return False, "geluid verwacht een nummer of 'geen'"
    end = time.monotonic() + sec
    while True:
        seq, lines = events(player, since)
        if seq is None:
            return False, "geluid niet gemeten: " + lines[0]
        for line in lines:
            sound = SOUND_EVENT.match(EVENT_HEADER.sub("", line))
            if sound and (requested == "geen" or int(sound[2]) == int(requested)):
                return requested != "geen", line
        since = seq
        if time.monotonic() >= end:
            return requested == "geen", f"STIL ({sec:g}s)" if requested == "geen" else f"geluid {requested} ontbreekt"
        time.sleep(min(0.3, max(0, end - time.monotonic())))


def wait_event(player, regex, sec, since):
    rx = re.compile(regex)
    end = time.time() + sec
    last = since
    while True:
        s, lines = events(player, last)
        if s is None:
            return False, lines[0], last
        for ln in lines:
            if rx.search(ln):
                return True, ln, s
        last = s
        if time.time() >= end:
            return False, f"TIMEOUT {sec}s zonder event:{regex}", last
        time.sleep(0.3)


def wait_state(player, regex, sec):
    rx = re.compile(regex)
    end = time.time() + sec
    st = ""
    while True:
        st = cmd(f"teststate {player}")
        if rx.search(st):
            return True, st
        if time.time() >= end:
            return False, f"TIMEOUT {sec}s zonder state:{regex} | laatste: {st}"
        time.sleep(0.3)


def shot(name):
    try:
        r = subprocess.run([BASH, SHOT.replace("\\", "/"), name], capture_output=True, text=True, timeout=25)
        return (r.stdout or r.stderr).strip().splitlines()[0] if (r.stdout or r.stderr).strip() else "foto: geen antwoord"
    except Exception as e:  # never block a run on a photo
        return f"GEEN FOTO ({type(e).__name__})"


def check(player, expect, reply, since, sec):
    """All expectations joined with ' && ' must hold. Returns (ok, detail)."""
    # 15-11: 'as bot botstate' -> handled=false (no admin) passed silently; a command that did not run is always a FAIL,
    # unless the step expects exactly that reply.
    bad = ("handled=false", "usage:", "Unknown command", "GEEN SERVER", "An error occurred", "nothing clicked")
    if any(b in reply for b in bad) and not any(b in expect for b in bad):
        return False, f"commando niet uitgevoerd: {reply[:200]}"
    if expect.strip() in ("", "-"):
        return True, reply
    details = []
    for part in [p.strip() for p in expect.split(" && ")]:
        kind, _, rx = part.partition(":") if re.match(r"^(reply|event|state|nostate|noevent|geluid):", part) else ("event", "", part)
        if kind == "reply":
            ok = re.search(rx, reply) is not None
            details.append(("reply ok: " if ok else f"reply mist '{rx}': ") + reply[:200])
        elif kind == "event":
            ok, ln, _ = wait_event(player, rx, sec, since)
            details.append(ln)
        elif kind == "noevent":
            hit, ln, _ = wait_event(player, rx, sec, since)
            ok = not hit
            details.append(f"ongewenst event: {ln}" if hit else f"geen '{rx}' in {sec}s (goed)")
        elif kind == "geluid":
            ok, detail = expect_sound(player, rx, sec, since)
            details.append(detail)
        elif kind == "nostate":
            # slaagt zodra de regex NIET (meer) in teststate staat (bv. 'nostate:npcs=\[[^\]]*41#' = geen levende kip meer)
            ok, st = wait_state(player, "(?s)^(?!.*(?:" + rx + "))", sec)
            details.append(st[:300])
        else:
            ok, st = wait_state(player, rx, sec)
            details.append(st[:300])
        if not ok:
            return False, " | ".join(details)
    return True, " | ".join(details)


def run(path, overrides):
    os.makedirs(RUNS, exist_ok=True)
    vars_ = {}
    name = os.path.splitext(os.path.basename(path))[0]
    player = "teamtest1"
    legacy = {}
    if FIXED_BASE.is_file():
        legacy = dict(line.rstrip("\n").split("\t", 1) for line in FIXED_BASE.read_text(encoding="utf-8").splitlines())
    for kv in overrides:
        k, _, v = kv.partition("=")
        vars_[k] = v
    def load(p, depth=0):
        # 'GEBRUIK <bestand>' = gedeelde opzet/stappen (scenarios\opzet\*.txt), relatief aan de scenariomap.
        with open(p, encoding="utf-8") as f:
            raw_lines = [ln.rstrip("\n") for ln in f]
        issue = fixed_issue(p, raw_lines, legacy)
        if issue:
            raise ValueError(issue)
        out_lines = []
        for ln in raw_lines:
            if ln.strip().startswith("GEBRUIK ") and depth < 5:
                inc = ln.strip()[8:].strip()
                inc_path = inc if os.path.isabs(inc) else os.path.join(os.path.dirname(os.path.abspath(path)), inc)
                out_lines.append(f"# >>> {inc}")
                out_lines += [x for x in load(inc_path, depth + 1) if not x.strip().startswith(("NAAM ", "SPELER "))]
            else:
                out_lines.append(FIXED_COMMENT.sub("", ln) if FIXED.match(ln) else ln)
        return out_lines

    try:
        lines = load(path)
    except (OSError, ValueError) as error:
        print(f"FAIL scenario: {error}")
        return 2
    stamp = time.strftime("%Y%m%d-%H%M%S")
    t0 = time.time()
    report = []
    passed = failed = 0
    fails_in_row = {}
    stopped = None
    viewing = [False]
    photos = []
    warned = [False]

    def warn_ifbutton(command):
        if not warned[0] and re.search(r"(^|\s)ifbutton\s", command):
            warned[0] = True
            out(IFBUTTON_WARN)

    def ensure_view():
        if not viewing[0] and hook("ping").startswith("ok"):
            out(f"VIEW {hook('view on 30')} (testclient op alleen kijken tijdens de run)")
            viewing[0] = True

    def out(line):
        line = f"{time.strftime('%H:%M:%S')} {line}"
        print(line, flush=True)
        report.append(line)

    def sub(s):
        return re.sub(r"\$\{(\w+)\}", lambda m: vars_.get(m.group(1), "${" + m.group(1) + "}"), s)

    # TIJDWINST-1112/26 (12-12): het vaste begin, voor de eerste regel van elk script met de testclient (lib/tl_begin.py)
    first = next((ln.strip()[7:].strip() for ln in lines if ln.strip().startswith("SPELER ")), player)
    early = dict(ln.strip()[4:].split("=", 1) for ln in lines if re.match(r"\s*VAR\s+\w+\s*=", ln))  # 'SPELER ${BANK_TEST_PLAYER}'
    first = re.sub(r"\$\{(\w+)\}", lambda m: vars_.get(m.group(1), early.get(m.group(1), "").strip()), first) or player
    ask = tl_begin.wish(lines, os.environ, os.path.abspath(path), first)
    live = os.environ.get("TL_LIVE") == "1"
    keep_going = False
    for line in lines:
        directive = line.strip().split(maxsplit=1)
        if directive == ["DOORGAAN"]:
            keep_going = True
            break
        if directive and not directive[0].startswith("#") and directive[0] not in ("NAAM", "SPELER", "VAR", "BEGIN"):
            break
    logwatch = LogWatch(scenario_logs(live))

    def new_exception():
        nonlocal failed
        fault = logwatch.read()
        if fault:
            failed += 1
            out(f"FAIL nieuwe exception in {fault}")

    def diagnostics():
        p = os.path.join(SCREENS, f"{name}-{stamp}", "FAIL.png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        result = hook("shot " + p.replace("\\", "/"), timeout=25)
        out(f"     foto {p}: {result[:160]}")
        result = hook("zie")
        path = os.path.join(RUNS, f"{name}-{stamp}-zie.txt")
        with open(path, "w", encoding="utf-8") as dump:
            dump.write(result + "\n")
        out(f"     zie: {path}")
        _, recent = events(player, max(0, seq_now(player) - 8))
        for event in recent[-8:]:
            out(f"     {event}")

    if live and not tl_live.echte_controles(lines):  # 13-12: 'RESULTAAT a9-flikker-1312: 0/0 PASS' telde als bewijs
        out("FAIL geen echte controle in dit script (alleen SETUP/KLIK/FOTO): zet er een STAP met state:<regex> bij")
        failed += 1
        lines, ask = [], None
    if ask:
        stopped = tl_begin.begin(ask, first, hook, cmd, out)
        if stopped:
            lines = []

    for raw in lines:
        if not keep_going and not failed:
            new_exception()
        if failed and not keep_going:
            break
        ln = raw.strip()
        if not ln or ln.startswith("#"):
            continue
        word, _, rest = ln.partition(" ")
        if word in ("BEGIN", "DOORGAAN"):
            continue
        if word == "NAAM":
            name = rest.strip()
            continue
        if word == "SPELER":
            player = sub(rest.strip())
            vars_["SPELER"] = player
            continue
        if word == "VAR":
            k, _, v = rest.partition("=")
            vars_.setdefault(k.strip(), sub(v.strip()))
            continue
        vars_.setdefault("SPELER", player)
        rest = sub(rest)
        if word == "SETUP":
            warn_ifbutton(rest)
            r = cmd(rest)
            bad = tl_live.setup_fout(r, live)
            if bad or not keep_going and tl_live.setup_fout(r, True):
                failed += 1
            out(f"SETUP {'FOUT ' if bad else ''}{rest} -> {r[:160]}")
            if r.startswith("GEEN SERVER"):
                stopped = "geen server"
                break
            continue
        if word == "HOOK":
            # client-stap (TestHook, TL_SLOT): 'HOOK click 900 400', 'HOOK keydown F1' ... err = FAIL
            ensure_view()
            r = hook(rest)
            if r.startswith("ok"):
                passed += 1
                out(f"PASS hook {rest} -> {r[:160]}")
            else:
                failed += 1
                out(f"FAIL hook {rest} -> {r[:300]}")
            continue
        if word == "WACHT":
            time.sleep(float(rest))
            continue
        if word == "MUIS":
            # RUNELITE-PLUGINS-12/17 (05-12): 'MUIS spel x y' = de muis naar spelcoordinaten (765x503) zonder klik (hover-tests:
            # restore-preview, tooltips); omgerekend zoals 'KLIK spel'. 'HOOK move' krijgt ruwe canvascoordinaten.
            ensure_view()
            where = rest.split()
            if len(where) >= 3 and where[0] == "spel":
                xy, info = game_xy(int(where[1]), int(where[2]))
                r = f"err {info}" if xy is None else hook(f"move {xy[0]} {xy[1]}")
            else:
                r = "err gebruik: MUIS spel x y"
            if r.startswith("ok"):
                passed += 1
                out(f"PASS muis {rest} -> {r[:120]}")
            else:
                failed += 1
                out(f"FAIL muis {rest} -> {r[:300]}")
            continue
        if word == "SLEEP":
            # PRAYER-/SPELLBOOK-FILTER-OSRS (12-12): 'SLEEP spel x1 y1 x2 y2 [foto]' = slepen met de linkermuisknop in spelcoordinaten
            # (indrukken, in stappen bewegen, loslaten); [foto] = naam van een foto halverwege, met de knop nog ingedrukt.
            ensure_view()
            where = rest.split()
            r = "err gebruik: SLEEP spel x1 y1 x2 y2 [foto]"
            if len(where) >= 5 and where[0] == "spel":
                a, info = game_xy(int(where[1]), int(where[2]))
                b, info = game_xy(int(where[3]), int(where[4]))
                r = f"err {info}"
                if a is not None and b is not None:
                    hook(f"move {a[0]} {a[1]}")
                    time.sleep(0.2)
                    hook(f"press {a[0]} {a[1]} left")
                    for k in range(1, 9):
                        time.sleep(0.08)
                        hook(f"drag {a[0] + (b[0] - a[0]) * k // 8} {a[1] + (b[1] - a[1]) * k // 8} left")
                    time.sleep(0.3)
                    if len(where) > 5:
                        p = os.path.join(SCREENS, f"{name}-{stamp}", where[5] + ".png")
                        os.makedirs(os.path.dirname(p), exist_ok=True)
                        hook("shot " + p.replace(os.sep, "/"), timeout=25)
                        if os.path.exists(p):
                            photos.append(p)
                    r = hook(f"release {b[0]} {b[1]} left")
                    time.sleep(0.8)
            if r.startswith("ok"):
                passed += 1
                out(f"PASS sleep {rest}")
            else:
                failed += 1
                out(f"FAIL sleep {rest} -> {r[:300]}")
            continue
        if word == "KLIK":
            # 28-11 (eigenaar 'echte-klik-bewaker'): echte klik door de client + wachten op het gevolg i.p.v. 'sleep 3'
            f = [p.strip() for p in re.split(r"\s\|\s", rest)]
            expect = f[1] if len(f) > 1 else "-"
            sec = float(f[2]) if len(f) > 2 and f[2] else 8
            ensure_view()
            since = seq_now(player)
            s0 = time.time()
            where = f[0].split()
            if where and where[0] in ("knop", "tekst", "item", "npc", "object"):
                r = click_named(where[0], f[0][len(where[0]):].strip())
            elif where and where[0] == "menuwijs":
                # SPELER-20261206-3 (06-12): 'KLIK menuwijs <tekst>' = de muis OP die menuregel zetten zonder te klikken (opent een
                # RuneLite-submenu 'Swap left-click'); 'KLIK menu sub <tekst>' klikt daarna een regel van dat submenu
                fnd = hook("menufind " + " ".join(where[1:]))
                if fnd.startswith("err") or len(fnd.split(" ", 2)) < 2:
                    r = fnd if fnd.startswith("err") else f"err menufind: {fnd[:120]}"
                else:
                    mx, my = (int(v) for v in fnd.split(" ", 2)[:2])
                    xy, info = game_xy(mx, my)
                    r = f"err {info}" if xy is None else hook(f"move {xy[0]} {xy[1]}")
                    if xy is not None:
                        r = f"{r} -> wijs '{fnd.split(' ', 2)[2] if len(fnd.split(' ', 2)) > 2 else ''}' spel {mx},{my}"
            elif where and where[0] == "menu":
                # TESTHOOK-MENU-TEKST (05-12): 'KLIK menu <tekst>' = de regel van het open rechtsklikmenu met die tekst (eerst een
                # rechtsklik: 'KLIK spel x y right'); de client zegt waar die regel staat in SPELcoordinaten (menufind) en de
                # runner rekent die om naar het canvas zoals bij 'KLIK spel' (05-12: de client-klik zelf viel 242 px naast het menu)
                fnd = hook("menufind " + " ".join(where[1:]))
                if fnd.startswith("err") or len(fnd.split(" ", 2)) < 2:
                    r = fnd if fnd.startswith("err") else f"err menufind: {fnd[:120]}"
                else:
                    mx, my = (int(v) for v in fnd.split(" ", 2)[:2])
                    xy, info = game_xy(mx, my)
                    r = f"err {info}" if xy is None else hook(f"click {xy[0]} {xy[1]}")
                    if xy is not None:
                        r = f"{r} -> menu '{fnd.split(' ', 2)[2] if len(fnd.split(' ', 2)) > 2 else ''}' spel {mx},{my} canvas {xy[0]},{xy[1]}"
            elif where and where[0] == "spel":
                # 'KLIK spel x y [knop]' = spelcoordinaten (765x503); de runner meet zelf waar het spel nu staat
                xy, info = game_xy(int(where[1]), int(where[2]))
                r = f"err {info}" if xy is None else hook(f"click {xy[0]} {xy[1]} {' '.join(where[3:])}".strip())
                if xy is not None:
                    r = f"{r} -> {xy[0]},{xy[1]} ({info})"
            else:
                r = hook("click " + f[0])
            if not r.startswith("ok"):
                ok, detail = False, f"klik mislukt: {r[:200]}"
            elif expect in ("", "-"):
                time.sleep(float(os.environ.get("TL_KLIK_PAUZE", "0.8")))
                ok, detail = True, r[:120]
            else:
                ok, detail = check(player, expect, "", since, sec)
            event_seq, activity = events(player, since)
            out(f"     {activity_summary(event_seq, activity)}")
            if not keep_going and r.startswith("ok"):
                if unexpected_noop(expect, activity):
                    ok, detail = False, "Nothing interesting happens"
            dt = time.time() - s0
            if ok:
                passed += 1
                out(f"PASS klik {f[0]} ({dt:.1f}s) {detail[:200]}")
            else:
                failed += 1
                out(f"FAIL klik {f[0]} ({dt:.1f}s) {detail[:300]}")
            continue
        if word == "FOTO":
            nm = rest if rest.lower().endswith(".png") else rest + ".png"
            p = nm if re.match(r"^([A-Za-z]:[\\/]|/)", nm) else os.path.join(SCREENS, f"{name}-{stamp}", nm)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            r = hook("shot " + p.replace("\\", "/"), timeout=25)
            if not r.startswith("ok"):
                r = shot(p.replace("\\", "/"))  # fallback: shot.sh (PowerShell, SLOT)
            if os.path.exists(p):
                photos.append(p)
            out(f"FOTO {p}: {r[:120]}")
            # N620/14 (05-12): a client that stayed connected through a server restart drew a black world (mean 1.6) and every photo
            # of that run looked fine to the scenario. A pure black world is no evidence: FAIL, so the client gets restarted.
            zw = _black_world(p) if os.path.exists(p) else None
            if zw is not None:
                failed += 1
                out(f"FAIL foto ZWART spelbeeld (gem. helderheid {zw:.1f}) - client opnieuw starten (rb_client.sh down/up), foto is geen bewijs")
            continue
        if word == "CONTROLE":
            fields = re.split(r"\s\|\s", rest, maxsplit=2)
            operation, _, argument = fields[0].partition(" ")
            try:
                if operation == "venster":
                    ensure_view()
                    findings = window_findings(inspect_widgets(), int(argument) if argument else None)
                elif operation == "osrs":
                    ensure_view()
                    findings = osrs_findings(inspect_widgets(), int(argument))
                elif operation == "knoppen":
                    if len(fields) < 2:
                        raise ValueError("CONTROLE knoppen <if> | <knop om te heropenen>")
                    ensure_view()
                    findings = sweep_buttons(player, int(argument), fields.pop(1))
                elif operation == "lopen":
                    ensure_view()
                    faults, findings = walk_check(player, argument)
                    if faults:
                        for detail in findings:
                            out(f"     {detail}")
                        raise ValueError("; ".join(faults))
                else:
                    raise ValueError(f"onbekende controle: {operation}")
                result = "\n".join(findings) or "geen afwijkingen"
                for detail in result.splitlines():
                    out(f"     {detail}")
                ok, detail = check(player, fields[1], result, 0, 0) if len(fields) > 1 else (True, "")
            except ValueError as error:
                ok, detail = False, str(error)
            if ok:
                passed += 1
                out(f"PASS controle {fields[0]}")
            else:
                failed += 1
                out(f"FAIL controle {fields[0]}: {detail}")
            continue
        if word in ("STAP", "ZOLANG"):
            f = [p.strip() for p in re.split(r"\s\|\s", rest)]  # 15-11: alleen " | " scheidt (regex mag | bevatten)
            if word == "STAP":
                if len(f) < 3:
                    out(f"SCENARIO-FOUT (STAP wil 'naam | commando | verwacht | sec'): {raw}")
                    failed += 1
                    continue
                label, command, expect = f[0], f[1], f[2]
                warn_ifbutton(command)
                sec = float(f[3]) if len(f) > 3 and f[3] else 10
                since = seq_now(player)
                s0 = time.time()
                reply = cmd(command) if command not in ("", "-") else ""
                ok, detail = check(player, expect, reply, since, sec)
                out(f"     {activity_summary(*events(player, since))}")
            else:
                label = f"zolang {f[1][:40]}"
                sec, command, expect = float(f[0]), f[1], f[2]
                s0 = time.time()
                ok, detail = False, ""
                while time.time() - s0 < sec:
                    since = seq_now(player)
                    reply = cmd(command)
                    ok, detail = check(player, expect, reply, since, 2.5)
                    if ok:
                        break
                if not ok:
                    detail = f"{detail} | laatste antwoord: {reply[:200]}"
            dt = time.time() - s0
            if ok:
                passed += 1
                fails_in_row.clear()
                out(f"PASS {label} ({dt:.1f}s) {detail[:220]}")
            else:
                failed += 1
                out(f"FAIL {label} ({dt:.1f}s) {detail[:400]}")
                if not keep_going:
                    continue
                out(f"     toestand: {cmd('teststate ' + player)[:500]}")
                _, evs = events(player, max(0, seq_now(player) - 8))
                out(f"     laatste events: {' || '.join(evs)[:600]}")
                if os.environ.get("SHOT") == "1":
                    out(f"     foto: {shot(f'{name}-FAIL-{label}.png'.replace(' ', '_'))}")
                key = (command, expect)
                fails_in_row[key] = fails_in_row.get(key, 0) + 1
                if fails_in_row[key] >= 3 or os.environ.get("TL_STOP_ON_FAIL") == "1":
                    stopped = f"3x dezelfde fout bij '{label}'" if fails_in_row[key] >= 3 else f"eerste fout bij '{label}'"
                    break
            continue
        out(f"SCENARIO-FOUT onbekende regel: {raw}")
        failed += 1
    if not keep_going:
        if not failed and not stopped:
            new_exception()
        if failed or stopped:
            stopped = stopped or "eerste fout"
            diagnostics()
    if viewing[0]:
        out(f"VIEW {hook('view off')}")
    if photos:
        out(f"OVERZICHT {overview(photos, os.path.join(os.path.dirname(photos[0]), '_overzicht.png'))} ({len(photos)} foto's)")
    total = passed + failed
    summary =f"RESULTAAT {name}: {passed}/{total} PASS in {time.time() - t0:.0f}s" + (f" - GESTOPT: {stopped}" if stopped else "")
    out(summary)
    rp = os.path.join(RUNS, f"{name}-{stamp}.txt")
    with open(rp, "w", encoding="utf-8") as f:
        f.write("\n".join(report) + "\n")
    print(f"rapport: {rp}")
    return 0 if failed == 0 and not stopped else 1


def hook(text, slot=None, timeout=20):
    """One TestHook command (client slot 1 = 50290, 2 = 50291, 3 = 50293 live A9) - no PowerShell, no window focus."""
    slot = int(slot or os.environ.get("TL_SLOT", "1"))
    port = {1: 50290, 2: 50291, 3: 50293}.get(slot, 50289 + slot)
    if slot == 101 and text.startswith("shot "):
        return _rb_shot(text[5:].strip(), timeout)
    return _hook_send(text, port, timeout)


def _black_world(path, limit=3.0):
    """Mean brightness of the 3D part of a client photo when it is (nearly) pure black, else None (also None without Pillow)."""
    try:
        from PIL import Image
        im = Image.open(path).convert("L")
        w, h = im.size
        box = im.crop((int(w * 0.25), int(h * 0.05), int(w * 0.55), int(h * 0.45)))
        data = box.get_flattened_data() if hasattr(box, "get_flattened_data") else box.getdata()
        mean = sum(data) / max(1, box.width * box.height)
        return mean if mean < limit else None
    except Exception:
        return None


def _rb_shot(dest, timeout):
    """Client on the work laptop (rb_client.sh): the photo is made there and copied here with scp."""
    there = "C:/RSPS/rb/client/logs/shot.png"
    r = _hook_send("shot " + there, 50390, timeout)
    if not r.startswith("ok"):
        return r
    os.makedirs(os.path.dirname(os.path.abspath(dest)), exist_ok=True)
    c = subprocess.run(["scp", "-q", "-o", "BatchMode=yes", "-o", "LogLevel=ERROR", "rb:" + there, dest],
                       capture_output=True, text=True, timeout=30)
    return r.replace(there.replace("/", "\\"), dest) if c.returncode == 0 else "err scp " + c.stderr.strip()[:120]


def _hook_send(text, port, timeout):
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=3) as s:
            s.settimeout(timeout)
            s.sendall((text + "\n").encode("utf-8"))
            buf = b""
            while not buf.endswith(b"\n"):
                part = s.recv(65536)
                if not part:
                    break
                buf += part
            return buf.decode("utf-8", "replace").strip()
    except (ConnectionRefusedError, socket.timeout, OSError) as e:
        return f"err GEEN HOOK ({type(e).__name__} op poort {port})"


def stopjob(pattern):
    """Stops the bash/powershell processes whose command line contains <pattern> - but never this process or its parents
    (15-11: a kill on a CommandLine match killed the agent's own command twice)."""
    import json

    ps = (
        "Get-CimInstance Win32_Process | Where-Object { $_.Name -in 'bash.exe','powershell.exe','python.exe','timeout.exe' } | "
        "Select-Object ProcessId,ParentProcessId,CommandLine | ConvertTo-Json -Compress"
    )
    out = subprocess.run(["powershell", "-NoProfile", "-Command", ps], capture_output=True, text=True).stdout
    procs = json.loads(out) if out.strip() else []
    procs = procs if isinstance(procs, list) else [procs]
    parent = {p["ProcessId"]: p["ParentProcessId"] for p in procs}
    mine = set()
    pid = os.getpid()
    while pid and pid not in mine:
        mine.add(pid)
        pid = parent.get(pid) or (os.getppid() if pid == os.getpid() else 0)
    hits = [p for p in procs if pattern in (p.get("CommandLine") or "") and p["ProcessId"] not in mine and "tl.py stopjob" not in (p.get("CommandLine") or "")]
    for p in hits:
        subprocess.run(["taskkill", "/PID", str(p["ProcessId"]), "/T", "/F"], capture_output=True)
    return f"stopjob '{pattern}': {len(hits)} gestopt ({', '.join(str(p['ProcessId']) for p in hits) or '-'})"


GRENS_FILE = r"C:\RSPS\work\claude-scripts\tmp\tl-runteller.json"
GRENS_LOG = r"C:\RSPS\work\claude-scripts\tmp\tl-grens.log"
GRENS_N, GRENS_SEC = 2, 3 * 3600


def run_grens(path):
    """OMGOOIEN 11-12 (eigenaar, na ANALYSE-FABLE-2026-12-11): 127x werd hetzelfde testscript 4-19x in een chat gedraaid (58% van
    alle runs) - bijna altijd een verschoven klikplek, het inloggen of een venster dat nog open stond, niet de bug zelf. Daarom:
    hetzelfde script (zelfde server/slot) mag 2x per 3 uur; een 3e keer alleen met TL_REDEN="<wat is er veranderd>" ervoor.
    Geen grens voor live (TL_LIVE=1, A9) en met TL_GEEN_GRENS=1 (nachtsuite). Geeft '' (mag) of de weigertekst."""
    if os.environ.get("TL_LIVE") == "1" or os.environ.get("TL_GEEN_GRENS") == "1":
        return ""
    import json
    sleutel = "%s|%s|%s" % (os.path.normcase(os.path.abspath(path)), os.environ.get("TL_PORT", ""), os.environ.get("TL_SLOT", ""))
    nu = time.time()
    try:
        with open(GRENS_FILE, encoding="utf-8") as f:
            data = json.load(f)
    except Exception:
        data = {}
    data = {k: [t for t in v if nu - t < GRENS_SEC] for k, v in data.items()}
    data = {k: v for k, v in data.items() if v}
    eerder = data.get(sleutel, [])
    reden = (os.environ.get("TL_REDEN") or "").strip()
    stempel = time.strftime("%Y-%m-%d %H:%M")
    if len(eerder) >= GRENS_N and len(reden) < 8:
        try:
            with open(GRENS_LOG, "a", encoding="utf-8") as f:
                f.write("%s GEWEIGERD %s (al %dx)\n" % (stempel, path, len(eerder)))
        except Exception:
            pass
        return ("TL-GRENS (eigenaar 11-12): %s draaide al %dx in de laatste 3 uur (%s). Nog een keer draaien lost een verschoven "
                "klikplek, het inloggen of een open venster niet op. Eerst: (1) kijk naar de foto en 'tl.py hook state' van de "
                "laatste run, (2) repareer het script of het vaste begin (inloggen, alles dicht), of (3) bewijs het met een "
                "unit-test. Is er echt iets VERANDERD (nieuwe build, script aangepast): zet TL_REDEN=\"<wat is er veranderd>\" "
                "voor het commando." % (os.path.basename(path), len(eerder),
                                        ", ".join(time.strftime("%H:%M", time.localtime(t)) for t in eerder)))
    if len(eerder) >= GRENS_N:
        try:
            with open(GRENS_LOG, "a", encoding="utf-8") as f:
                f.write("%s TOCH %s (run %d) reden: %s\n" % (stempel, path, len(eerder) + 1, reden[:200]))
        except Exception:
            pass
    data[sleutel] = eerder + [nu]
    try:
        os.makedirs(os.path.dirname(GRENS_FILE), exist_ok=True)
        with open(GRENS_FILE, "w", encoding="utf-8") as f:
            json.dump(data, f)
    except Exception:
        pass
    return ""


def main(a):
    if not a:
        print(__doc__)
        return 2
    c = a[0]
    if c == "hook":
        r = hook(" ".join(a[1:]))
        print(r)
        return 0 if r.startswith("ok") else 1
    if c == "zie":
        answer = hook(" ".join(a))
        if not answer.startswith("ok zie "):
            print(answer)
            return 1
        for row in json.loads(answer[len("ok zie "):]):
            print(f"{row['if']}:{row['comp']} slot={row['slot']} type={row['type']} "
                  f"plek={row['x']},{row['y']} maat={row['w']}x{row['h']} item={row['item']} "
                  f"{row['itemName']} tekst={row['text']!r} opBase={row['opBase']!r} opties={', '.join(row['ops'])}")
        return 0
    if c == "stopjob":
        print(stopjob(a[1]))
        return 0
    if c == "cmd":
        print(cmd(" ".join(a[1:])))
    elif c == "state":
        print(cmd(f"teststate {a[1]}"))
    elif c == "events":
        s, lines = events(a[1], int(a[2]) if len(a) > 2 else 0)
        print(f"events={s}")
        print("\n".join(lines))
    elif c == "wait":
        since = int(a[4]) if len(a) > 4 else seq_now(a[1])
        ok, ln, _ = wait_event(a[1], a[2], float(a[3]), since)
        print(ln)
        return 0 if ok else 1
    elif c == "waitstate":
        ok, st = wait_state(a[1], a[2], float(a[3]))
        print(st)
        return 0 if ok else 1
    elif c == "run":
        stop = run_grens(a[1])
        if stop:
            print(stop)
            return 3
        return run(a[1], a[2:])
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
