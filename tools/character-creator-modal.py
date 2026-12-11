#!/usr/bin/env python3
"""Re-layout the 1244 creator bake. Keep the order and IDs of every exported asset."""
import argparse
from collections import Counter, defaultdict
from pathlib import Path
from shutil import copytree

from PIL import Image, ImageDraw, ImageOps


WIDTH, HEIGHT = 512, 334
INK = "#21170e"
GOLD = "#d9a74b"
TILE = "#503923"
SWATCH_SIZE = 19
ANKOU_COLOURS = ("#81a34a", "#77b5d3", "#ac4942", "#d0a444")
MEMBER_SKINS = (
    "Toxic Pink", "Toxic Green", "Toxic Yellow", "Electric Blue", "Void", "Aqua Spirit",
    "Royal Gold", "Ghost", "Hellfire", "Midnight",
)
UNLOCK_SKINS = ("Deadman Crimson", "Revenant", "Goblin", "Troll Stone", "Frost Giant", "Shadow")
COLOUR_NAMES = {
    1194: ("Slate", "Blue Charcoal", "Dusty Mauve", "Plum", "Soft Black", "Warm Grey", "Steel Grey", "Dark Oxblood",
           "Stone Grey", "Pine Black", "Pewter", "Olive Grey", "Charcoal", "Smoky Violet", "Mushroom", "Black Plum"),
    1227: ("Chestnut", "Walnut", "Deep Mahogany", "Sandstone", "Dark Olive", "Dark Khaki", "Blue Slate", "Dark Indigo",
           "Juniper", "Iron Grey", "Dark Moss", "Black Cherry", "Taupe", "Olive Charcoal", "Umber", "Soot"),
    1260: ("Dark Auburn", "Crimson", "Copper Red", "Rosewood", "Honey Brown", "Golden Blond", "Ginger", "Chestnut",
           "Dark Brown", "Bronze", "Fern Green", "Emerald", "Dark Teal", "Indigo", "Teal", "Sky Blue"),
}


def build(base, output):
    rows = [line.split("\t", 8) for line in (base / "layout.tsv").read_text(encoding="utf-8").splitlines()]
    export = output / "export"
    copytree(base / "export", export, dirs_exist_ok=True)
    original_children = defaultdict(list)
    for row in rows:
        original_children[int(row[1])].append(int(row[0]))

    def extras(index):
        extra, marker, label = rows[index][8].partition("text=")
        values = dict(part.split("=", 1) for part in extra.split(";") if part)
        if marker:
            values["text"] = label
        return values

    def place(index, x, y, w, h, kind=None, parent=None, hidden=None, **extra):
        row = rows[index]
        row[3:7] = map(str, (x, y, w, h))
        if parent is not None:
            row[1] = str(parent)
        if hidden is not None:
            row[7] = str(int(hidden))
        values = extras(index) if kind is None else {}
        if kind is not None:
            row[2] = kind
        values.update({key: str(value) for key, value in extra.items()})
        label = values.pop("text", None)
        pairs = [f"{key}={value}" for key, value in values.items()]
        if label is not None:
            pairs.append(f"text={label}")
        row[8] = ";".join(pairs)

    def hide(index):
        rows[index][7] = "1"

    def picture(index, image):
        assert image.mode in ("RGB", "RGBA")
        # A JS5 sprite may contain 255 visible RGB entries. The old part emblems
        # were sometimes split across several sprites to fit this limit.
        alpha = image.getchannel("A") if image.mode == "RGBA" else None
        if image.convert("RGB").getcolors(255) is None:
            image = image.convert("RGB").quantize(colors=200).convert("RGB")
            if alpha is not None:
                image.putalpha(alpha)
        image.save(export / (extras(index)["piece"] + ".png"))

    def outline(index, x, y, w, h):
        place(index, x, y, w, h, "rect", col="D9A74B", fill=0)

    frame = Image.new("RGB", (WIDTH, HEIGHT), "#372819")
    draw = ImageDraw.Draw(frame)

    def bevel(box, fill=TILE, *, recessed=False):
        x, y, right, bottom = box
        light, dark = ("#21170e", "#8b6943") if recessed else ("#9b7952", "#21170e")
        draw.rectangle(box, fill=fill, outline=INK)
        draw.line((x + 1, bottom - 1, x + 1, y + 1, right - 1, y + 1), fill=light)
        draw.line((right - 1, y + 1, right - 1, bottom - 1, x + 1, bottom - 1), fill=dark)

    bevel((0, 0, 511, 333), "#463322")
    bevel((5, 5, 506, 29), "#64482d")
    for box in ((5, 33, 134, 328), (137, 33, 286, 328), (289, 33, 506, 328)):
        bevel(box, "#3b2b1d", recessed=True)
    bevel((141, 73, 282, 293), "#36251a", recessed=True)
    draw.ellipse((154, 263, 269, 286), fill="#302215", outline="#67482e")
    draw.ellipse((157, 265, 266, 283), outline="#765334")
    bevel((13, 294, 126, 324), "#79522d")
    bevel((295, 294, 500, 324), "#79522d")
    bevel((141, 298, 166, 323))
    bevel((257, 298, 282, 323))

    place(2, 0, 0, WIDTH, HEIGHT, repos=1, block=1)
    place(3, 0, 0, WIDTH, HEIGHT)
    place(4, 0, 0, WIDTH, HEIGHT)
    for index in (1, *range(5, 10)):
        hide(index)

    # Keep the draft's skin/Ankou background accents confined to the model stage.
    for index in range(10, 32):
        with Image.open(base / "export" / (extras(index)["piece"] + ".png")) as source:
            stage = ImageOps.fit(source.convert("RGB"), (138, 216))
            stage = stage.quantize(colors=150).convert("RGB")
        picture(index, stage)
        place(index, 143, 75, 138, 216)
    place(32, 142, 75, 140, 216, originY=82)
    place(33, 7, 9, 498, 16)
    place(34, 13, 38, 113, 15, text="Choose a part")

    parts = (
        ("skin", 35, 40, 41), ("hair", 42, 43, 44), ("beard", 45, 46, 47),
        ("top", 48, 49, 50), ("arms", 51, 52, 53), ("hands", 54, 55, 56),
        ("legs", 57, 62, 63),
    )
    for index, (name, selected, regular, caption) in enumerate(parts):
        x = 10 + (index % 4) * 30 + (15 if index >= 4 else 0)
        y = 55 + (index // 4) * 49
        bevel((x, y, x + 28, y + 29), "#59402b")
        for state, component in (("on", selected), ("off", regular)):
            children = original_children[component]
            sprite = children[0] if children else component
            with Image.open(base / "sprites" / f"part_{name}_{state}.png") as source:
                # The original artwork has its own frame. Keep the centre emblem.
                emblem = source.convert("RGBA").crop((15, 5, 41, 33))
            if state == "on":
                ImageDraw.Draw(emblem).rectangle((0, 0, 25, 27), outline=GOLD)
            picture(sprite, emblem)
            place(component, x + 1, y + 1, 26, 28)
            if children:
                place(sprite, 0, 0, 26, 28)
                for child in children[1:]:
                    hide(child)
        place(caption, x, y + 31, 29, 13)
        place(1390 + index, x, y, 29, 44)
    for index in (64, 67):
        hide(index)
    place(70, 483, 7, 21, 21, "text", hidden=True, font="b12", col="E7BD87", ax=1, ay=1, text="X")
    place(1397, 483, 7, 21, 21, hidden=True, ops="Close")

    place(71, 13, 155, 113, 16)
    for x, head, first, last, radio, label, action, npc, yaw, zoom in (
        (13, 72, 73, 89, 90, 92, 1398, 3915, 1800, 4000),
        (71, 93, 94, 119, 120, 122, 1399, 250, 200, 4100),
    ):
        bevel((x, 173, x + 54, 250), "#463323", recessed=True)
        place(head, x + 2, 176, 51, 55, "model", npcHead=npc, yaw=yaw, zoom=zoom)
        for index in range(first, last + 1):
            hide(index)
        place(radio, x + 2, 231, 17, 17)
        place(radio + 1, x + 2, 231, 17, 17)
        place(label, x + 19, 232, 34, 16, font="p11")
        place(action, x, 173, 55, 78)
    place(123, 10, 259, 120, 14, text="Let fate decide")
    place(124, 10, 274, 120, 14, text="A new look every time")
    place(125, 22, 303, 11, 12)
    place(126, 16, 300, 107, 18)
    place(1400, 13, 294, 114, 31)
    place(127, 145, 303, 18, 17)
    place(128, 261, 303, 18, 17)
    place(129, 167, 301, 90, 17, text="Drag to rotate")
    place(1401, 141, 298, 26, 26)
    place(1402, 257, 298, 26, 26)
    place(130, 138, 39, 147, 16)
    place(131, 138, 57, 147, 14)
    place(132, 138, 60, 9, 10)

    def swatch(index, x, y, *, selected=False):
        with Image.open(base / "export" / (extras(index)["piece"] + ".png")) as original:
            pixels = original.convert("RGBA").get_flattened_data()
            pixels = [pixels[y * original.width + x]
                      for y in range(4, original.height - 4) for x in range(4, original.width - 4)]
            colour = Counter(pixel[:3] for pixel in pixels if pixel[3] > 127).most_common(1)[0][0]
        image = Image.new("RGB", (SWATCH_SIZE, SWATCH_SIZE), INK)
        art = ImageDraw.Draw(image)
        art.rectangle((2, 2, 16, 16), fill=colour)
        art.line((2, 16, 2, 2, 16, 2), fill=tuple(value + (255 - value) // 3 for value in colour))
        art.line((16, 3, 16, 16, 3, 16), fill=tuple(value * 3 // 5 for value in colour))
        if selected:
            art.rectangle((1, 1, 17, 17), outline=GOLD)
        picture(index, image)
        place(index, x, y, SWATCH_SIZE, SWATCH_SIZE)

    place(133, 0, 0, WIDTH, HEIGHT)
    place(134, 296, 38, 95, 15)
    place(135, 391, 39, 100, 14)
    for index in range(14):
        x, y = 296 + (index % 7) * 29, 54 + (index // 7) * 21
        swatch(136 + index * 2, x, y, selected=True)
        swatch(137 + index * 2, x, y)
        name = f"Skin {index + 1}" if index < 12 else ("Periwinkle", "Bubblegum")[index - 12]
        place(1403 + index, x, y, SWATCH_SIZE, SWATCH_SIZE, ops=f"Select {name}")

    place(164, 296, 100, 9, 10)
    place(165, 309, 97, 91, 16)
    place(166, 403, 98, 91, 14)
    for index, name in enumerate(MEMBER_SKINS):
        x, y = 296 + index * 20, 115
        swatch(167 + index * 2, x, y)
        outline(168 + index * 2, x + 1, y + 1, 17, 17)
        place(1417 + index, x, y, SWATCH_SIZE, SWATCH_SIZE, ops=f"Try on {name}")

    place(1298, 0, 0, WIDTH, HEIGHT, parent=133, hidden=False)
    place(1299, 296, 137, 201, 15, text="Legendary looks", font="p11")
    hide(1300)
    for index, (tile, marker, label) in enumerate(((1301, 1320, 1321), (1322, 1340, 1341),
                                                  (1342, 1360, 1361), (1362, 1380, 1381))):
        x, y = 296 + (index % 2) * 103, 152 + (index // 2) * 20
        place(tile, x, y, 99, 18, "rect", col="503923")
        for child in original_children[tile]:
            hide(child)
        # A small inset in the same colour as that look's podium.
        chip = original_children[tile][0]
        place(chip, x + 4, y + 5, 7, 7, "rect", parent=1298, hidden=False, col=ANKOU_COLOURS[index][1:])
        outline(marker, x + 1, y + 1, 97, 16)
        name = extras(label)["text"]
        place(label, x + 14, y, 84, 16, ax=0)
        place(1481 + index, x, y, 99, 18, ops=f"Try on {name}")
    for index in range(1382, 1387):
        hide(index)

    place(187, 296, 197, 9, 9)
    place(188, 309, 194, 110, 16)
    place(189, 421, 195, 72, 14)
    for index, name in enumerate(UNLOCK_SKINS):
        x, y = 296 + index * 29, 211
        swatch(190 + index * 2, x, y)
        outline(191 + index * 2, x + 1, y + 1, 17, 17)
        place(1427 + index, x, y, SWATCH_SIZE, SWATCH_SIZE, ops=f"Try on {name}")
    place(202, 296, 235, 202, 1, "rect", col="80603D")
    place(203, 296, 237, 202, 16, font="b12", ax=1)
    for index, y in ((204, 254), (205, 267), (206, 280)):
        place(index, 296, y, 202, 14, font="p11", ax=1)

    place(207, 0, 0, WIDTH, HEIGHT)
    place(208, 296, 38, 202, 16)
    list_box = Image.new("RGB", (203, 137), "#342519")
    ImageDraw.Draw(list_box).rectangle((0, 0, 202, 136), outline="#82603e")
    picture(209, list_box)
    place(209, 296, 54, 203, 137)
    for panel in (210, 349, 479, 609, 754, 791, 825, 865, 905, 963, 1060):
        place(panel, 297, 55, 201, 134)
        names = {int(rows[index][4]) - 1: extras(index)["text"] for index in original_children[panel]
                 if rows[index][2] == "text"}
        for index in original_children[panel]:
            _, _, kind, x, y, w, h, _, _ = rows[index]
            if kind == "text":
                place(index, int(x), int(y), 163, int(h))
            elif kind == "layer":
                place(index, int(x), int(y), 185, int(h), ops=f"Choose {names[int(y)]}")
    place(1193, 296, 191, 202, 16)
    for panel, first_click in ((1194, 1433), (1227, 1449), (1260, 1465)):
        place(panel, 0, 0, WIDTH, HEIGHT)
        for index, name in enumerate(COLOUR_NAMES[panel]):
            x, y = 296 + (index % 8) * 25, 206 + (index // 8) * 21
            swatch(panel + 1 + index * 2, x, y, selected=True)
            swatch(panel + 2 + index * 2, x, y)
            place(first_click + index, x, y, SWATCH_SIZE, SWATCH_SIZE, ops=f"Select {name}")
    place(1293, 296, 247, 202, 1, "rect", col="80603D")
    for index, y in ((1294, 249), (1295, 260), (1296, 271), (1297, 282)):
        place(index, 296, y, 202, 14, font="p11")
    place(1387, 295, 301, 206, 18)
    place(1388, 295, 295, 206, 16)
    place(1389, 295, 309, 206, 14)
    place(1485, 295, 294, 206, 31)

    picture(4, frame)
    (output / "layout.tsv").write_text("".join("\t".join(row) + "\n" for row in rows), encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base", type=Path, help="directory with the original 1244 bake")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    build(args.base, args.output)
