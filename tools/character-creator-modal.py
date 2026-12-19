#!/usr/bin/env python3
"""Re-layout the 1244 creator bake. Keep the order and IDs of every exported asset."""
import argparse
from collections import Counter, defaultdict
from pathlib import Path
from shutil import copytree

from PIL import Image, ImageDraw


WIDTH, HEIGHT = 512, 334
# Tones measured in the approved design (screens/INTRO-NIEUW/character-creator-goedgekeurd-2026-12-11.png, 1610x977).
INK = "#161d21"
EDGE = "#3d4f58"
SOFT_EDGE = "#5b6e76"
LIGHT = "#c3ced1"
BLUE = "#0a5cf0"
HEADER = "#819398"
TAB_BAR = "#a8b5b9"
BODY = "#97a6ac"
TILE = "#afbbbe"
GROUP = "#adb9bc"
PREVIEW = "#9cabb0"
FOOTER = "#849499"
BUTTON = "#a6b2b7"
GOLD = "#febe47"
ROW = "#85afcd"
FREE_TITLE = "#0c5a1c"
UNLOCK_TITLE = "#6b0a12"
MEMBER_TITLE = "#0b57c4"
SKIN_SWATCH = 19
BRAND = Path("C:/RSPS/tools/78-branding-approved/78-logo-definitief.png")
# Emblems of the approved design (cut out of the PNG) and the four Ankou thumbnails.
ASSETS = Path(__file__).resolve().parent / "creator-assets"
MEMBER_ORDER = (7, 2, 6, 8, 0, 1, 5, 3, 4, 9)
UNLOCK_ORDER = (4, 1, 3, 2, 0, 5)
# CHARCUST-SETS-1912: Legendary looks 4-8 (LegendaryLooks.LOOKS), thumbnails creator-assets/look_<index>.png
EXTRA_LOOKS = ("Mummy", "Pharaoh Mummy", "Ghost", "Ecto Ghost", "Shadow Ghost")
MEMBER_SKINS = (
    "Toxic Pink", "Toxic Green", "Toxic Yellow", "Electric Blue", "Void", "Aqua Spirit",
    "Royal Gold", "Ghost", "Hellfire", "Midnight",
)
UNLOCK_SKINS = ("Deadman Crimson", "Revenant", "Goblin", "Troll Stone", "Frost Giant", "Shadow")
# Same list and order as CharacterCreator.PLAIN_SKIN_NAMES (the client shows the option as hover name).
PLAIN_SKINS = (
    "Porcelain", "Fair", "Peach", "Warm tan", "Tan", "Honey",
    "Bronze", "Chestnut", "Umber", "Olive brown", "Espresso", "Ebony",
)
COLOUR_NAMES = {
    1194: ("Slate", "Blue Charcoal", "Dusty Mauve", "Plum", "Soft Black", "Warm Grey", "Steel Grey", "Dark Oxblood",
           "Stone Grey", "Pine Black", "Pewter", "Olive Grey", "Charcoal", "Smoky Violet", "Mushroom", "Black Plum"),
    1227: ("Chestnut", "Walnut", "Deep Mahogany", "Sandstone", "Dark Olive", "Dark Khaki", "Blue Slate", "Dark Indigo",
           "Juniper", "Iron Grey", "Dark Moss", "Black Cherry", "Taupe", "Olive Charcoal", "Umber", "Soot"),
    1260: ("Dark Auburn", "Crimson", "Copper Red", "Rosewood", "Honey Brown", "Golden Blond", "Ginger", "Chestnut",
           "Dark Brown", "Bronze", "Fern Green", "Emerald", "Dark Teal", "Indigo", "Teal", "Sky Blue"),
}


def build(base, output, logo=BRAND):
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

    def shrink(image, size):
        """Scale with premultiplied alpha, so transparent pixels do not darken the rim."""
        return image.convert("RGBa").resize(size, Image.Resampling.LANCZOS).convert("RGBA")

    def crisp(image, height):
        """ACCOUNT-CUSTOM-LOWQ-1812 ontwerp A: BOX to 4x, then LANCZOS, then a hard alpha edge = sharp at true pixel size."""
        width = round(image.width * height / image.height)
        big = image.convert("RGBa").resize((width * 4, height * 4), Image.Resampling.BOX)
        small = big.resize((width, height), Image.Resampling.LANCZOS).convert("RGBA")
        small.putalpha(small.getchannel("A").point(lambda v: 255 if v > 110 else 0))
        return small

    def emblem(name, size):
        with Image.open(ASSETS / f"{name}.png") as source:
            scale = min(size[0] / source.width, size[1] / source.height)
            return shrink(source, (round(source.width * scale), round(source.height * scale)))

    def centred(target, art, cx, cy):
        x, y = round(cx - art.width / 2), round(cy - art.height / 2)
        if target.mode == "RGBA":
            target.alpha_composite(art, (x, y))
        else:
            target.paste(art, (x, y), art)

    def gradient(size, top, bottom):
        column = Image.new("RGB", (1, size[1]))
        first, last = (tuple(int(value[i:i + 2], 16) for i in (1, 3, 5)) for value in (top, bottom))
        for y in range(size[1]):
            t = y / max(1, size[1] - 1)
            column.putpixel((0, y), tuple(round(p + (q - p) * t) for p, q in zip(first, last)))
        return column.resize(size)

    def panel(image, box, fill=TILE, edge=EDGE, *, bottom=None, radius=3, light=LIGHT):
        x, y, right, low = box
        size = (right - x + 1, low - y + 1)
        mask = Image.new("L", size)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, fill=255)
        art = gradient(size, fill, bottom or fill)
        pen = ImageDraw.Draw(art)
        if light:
            pen.line((radius, 1, size[0] - 1 - radius, 1), fill=light)
        pen.rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, outline=edge)
        image.paste(art, (x, y), mask)

    def ring(size, width, radius):
        """A blue rounded selection border, transparent inside."""
        big = Image.new("RGBA", (size[0] * 4, size[1] * 4))
        ImageDraw.Draw(big).rounded_rectangle((0, 0, big.width - 1, big.height - 1), radius * 4, outline=BLUE, width=width * 4)
        return shrink(big, size)

    def disc(colour, diameter, ground):
        """Anti-aliased colour swatch on its own panel colour; the corners stay transparent."""
        big = Image.new("RGB", (diameter * 8,) * 2, ground)
        art = ImageDraw.Draw(big)
        art.ellipse((0, 0, diameter * 8 - 1, diameter * 8 - 1), fill="#33424a")
        art.ellipse((8, 8, diameter * 8 - 9, diameter * 8 - 9), fill=colour)
        small = big.resize((diameter, diameter), Image.Resampling.BOX).convert("RGBA")
        mask = Image.new("L", (diameter * 8,) * 2)
        ImageDraw.Draw(mask).ellipse((0, 0, diameter * 8 - 1, diameter * 8 - 1), fill=255)
        small.putalpha(mask.resize((diameter, diameter), Image.Resampling.BOX).point(lambda a: 255 if a else 0))
        if diameter >= 15:
            # ACCOUNT-CUSTOM-LOWQ-1812 ontwerp A: round instead of flat - light top-left, shadow bottom-right, inside the disc only.
            centre, radius = (diameter - 1) / 2, diameter / 2 - 1.6
            for py in range(diameter):
                for px in range(diameter):
                    dx, dy = px - centre, py - centre
                    if dx * dx + dy * dy > radius * radius:
                        continue
                    *rgb, alpha = small.getpixel((px, py))
                    t = max(0.0, (dx + dy) / (2 * radius))
                    glow = max(0.0, 1 - ((dx + 3) ** 2 + (dy + 3.5) ** 2) / 9.0) * 0.55
                    rgb = [round(c * (1 - t * 0.38)) for c in rgb]
                    rgb = [round(c + (255 - c) * glow) for c in rgb]
                    small.putpixel((px, py), (*rgb, alpha))
        return small

    def selection_mark(diameter):
        """Blue ring around a swatch plus the small check badge of the design."""
        size = diameter + 2
        big = Image.new("RGBA", (size * 8,) * 2)
        art = ImageDraw.Draw(big)
        art.ellipse((0, 0, size * 8 - 1, size * 8 - 1), outline=BLUE, width=14)
        mark = shrink(big, (size, size))
        badge = Image.new("RGBA", (64, 64))
        art = ImageDraw.Draw(badge)
        art.ellipse((0, 0, 63, 63), fill=INK)
        art.line((16, 33, 28, 45, 49, 20), fill="#ffffff", width=11, joint="curve")
        mark.alpha_composite(shrink(badge, (8, 8)), (size - 8, size - 8))
        return mark

    frame = Image.new("RGB", (WIDTH, HEIGHT), BODY)
    draw = ImageDraw.Draw(frame)
    frame.paste(gradient((WIDTH, 25), "#7b8c92", "#869a9f"), (0, 0))
    draw.line((0, 25, 511, 25), fill=EDGE)
    panel(frame, (2, 26, 509, 47), "#acb9bc", SOFT_EDGE, bottom=TAB_BAR, radius=2)
    panel(frame, (8, 53, 159, 290), "#b2bec1", bottom="#acb8bb")
    panel(frame, (165, 53, 336, 290), PREVIEW, light="#aab7bb")
    panel(frame, (342, 53, 504, 290), "#b2bec1", bottom="#acb8bb")
    panel(frame, (2, 296, 509, 331), "#8a9a9f", SOFT_EDGE, bottom=FOOTER, light="#9dabaf")
    panel(frame, (34, 302, 135, 323), "#b0bcc0", bottom="#9fabb0", light="#cbd4d7")
    panel(frame, (353, 302, 487, 323), "#ffc95a", "#6e5a2c", bottom="#fbb535", light="#ffe1a0")
    # CHARCUST-TERUGKNOP-1812: Undo between Randomise and Enter (same grey button as Randomise)
    panel(frame, (145, 302, 225, 323), "#b0bcc0", bottom="#9fabb0", light="#cbd4d7")
    draw.rectangle((0, 0, 511, 333), outline="#43545c")
    draw.line((1, 1, 510, 1), fill="#9eadb1")
    draw.line((15, 137, 152, 137), fill=EDGE)
    draw.line((111, 5, 111, 20), fill=INK)
    with Image.open(logo) as source:
        brand = source.convert("RGBA")
    # ACCOUNT-CUSTOM-LOWQ-1812 ontwerp A (eigenaar 19-12 'optie a'): only the shield with the skull, sharp at 20 px (the ring text
    # LEGACY/DEADMAN was unreadable at 22 px); OSRS-style bevels on the two buttons; a shadow line inside the three boxes.
    with Image.open(ASSETS / "shield.png") as source:
        shield = source.convert("RGBA")
    title_logo = crisp(shield, 20)
    frame.paste(title_logo, (21 - title_logo.width // 2, 3), title_logo)

    def bevel(box, light, shade):
        x0, y0, x1, y1 = box
        draw.line((x0 + 2, y0 + 1, x1 - 2, y0 + 1), fill=light)
        draw.line((x0 + 1, y0 + 2, x0 + 1, y1 - 2), fill=light)
        draw.line((x0 + 2, y1 - 1, x1 - 2, y1 - 1), fill=shade)
        draw.line((x1 - 1, y0 + 2, x1 - 1, y1 - 2), fill=shade)
        draw.line((x0 + 2, y1 + 1, x1 + 1, y1 + 1), fill="#1f282c")
        draw.line((x1 + 1, y0 + 2, x1 + 1, y1 + 1), fill="#1f282c")

    bevel((34, 302, 135, 323), "#d6dee0", "#7f8e93")
    bevel((353, 302, 487, 323), "#ffe7b0", "#c98a1a")
    bevel((145, 302, 225, 323), "#d6dee0", "#7f8e93")
    for x0, y0, x1, y1 in ((8, 53, 159, 290), (165, 53, 336, 290), (342, 53, 504, 290)):
        draw.line((x0 + 3, y1 - 1, x1 - 3, y1 - 1), fill="#8b9aa0")
        draw.line((x1 - 1, y0 + 3, x1 - 1, y1 - 3), fill="#8b9aa0")

    place(2, 0, 0, WIDTH, HEIGHT, repos=1, block=1)
    place(3, 0, 0, WIDTH, HEIGHT)
    place(4, 0, 0, WIDTH, HEIGHT)
    for index in (1, *range(5, 10)):
        hide(index)

    # The server still toggles these IDs for each skin/look. They no longer draw a backdrop.
    for index in range(10, 32):
        place(index, 0, 0, 0, 0, "layer", hidden=True)
    place(32, 166, 54, 170, 235, originY=101)
    place(33, 0, 5, WIDTH, 15, text="Create your character", col=INK[1:], ax=1, shadow=0)
    place(34, 37, 5, 74, 15, text="78 Legacy", col=INK[1:], ax=0, shadow=0)

    parts = (
        ("skin", 35, 40, 41), ("hair", 42, 43, 44), ("beard", 45, 46, 47),
        ("top", 48, 49, 50), ("arms", 51, 52, 53), ("hands", 54, 55, 56),
        ("legs", 57, 62, 63),
    )
    panel(frame, (20, 144, 150, 271), TILE, SOFT_EDGE)
    for index, (name, selected, regular, caption) in enumerate(parts):
        y = 145 + index * 18
        if index:
            draw.line((21, y - 1, 149, y - 1), fill="#8d9ca2")
        icon = emblem(name, (18, 15))
        for state, component in (("on", selected), ("off", regular)):
            children = original_children[component]
            sprite = children[0] if children else component
            art = Image.new("RGBA", (129, 17), ROW if state == "on" else (0, 0, 0, 0))
            if state == "on":
                ImageDraw.Draw(art).rectangle((0, 0, 2, 16), fill=BLUE)
            centred(art, icon, 22, 8.5)
            picture(sprite, art)
            place(component, 21, y, 129, 17)
            if children:
                place(sprite, 0, 0, 129, 17)
                for child in children[1:]:
                    hide(child)
        place(caption, 64, y + 2, 80, 14, ax=0, col=INK[1:], shadow=0)
        place(1390 + index, 21, y, 129, 17)
    for index in (64, 67):
        hide(index)
    place(70, 486, 3, 24, 20, "text", hidden=False, font="b12", col=INK[1:], ax=1, ay=1, text="X", shadow=0)
    place(1397, 486, 3, 24, 20, hidden=False, ops="Close")

    hide(71)
    for x, head, first, last, radio, label, action, npc, yaw, zoom, dx in (
        (23, 72, 73, 89, 90, 92, 1398, 3915, 1800, 4430, 8),
        (91, 93, 94, 119, 120, 122, 1399, 250, 200, 4250, 0),
    ):
        panel(frame, (x, 64, x + 56, 129), "#a6b3b7", EDGE, bottom=GROUP)
        draw.line((x + 3, 127, x + 53, 127), fill="#8d9ca2")  # ACCOUNT-CUSTOM-LOWQ-1812: depth under the portraits
        place(head, x + dx, 69, 53, 48, "model", npcHead=npc, yaw=yaw, zoom=zoom)
        for index in range(first, last + 1):
            hide(index)
        picture(radio, ring((57, 66), 2, 3))
        place(radio, x, 64, 57, 66)
        place(radio + 1, x, 64, 0, 0, "layer")
        place(label, x, 114, 57, 14, font="p11", ax=1, col=INK[1:], shadow=0)
        place(action, x, 64, 57, 66)
    place(123, 11, 30, 75, 16, text="Appearance", col=INK[1:], shadow=0)
    place(124, 90, 30, 65, 16, text="78 Member", col=INK[1:], shadow=0)
    dice = Image.new("RGBA", (13, 12))
    centred(dice, emblem("dice", (13, 12)), 6.5, 6)
    picture(125, dice)
    place(125, 39, 307, 13, 12)
    place(126, 56, 307, 78, 14, font="p11", text="Randomise look", col=INK[1:], ax=0, shadow=0)
    place(1400, 34, 302, 102, 22)
    place(127, 11, 45, 75, 3, "rect", col=BLUE[1:])
    place(128, 90, 45, 65, 3, "rect", col=BLUE[1:], hidden=True)
    hide(129)
    place(1401, 8, 26, 80, 22, ops="Appearance")
    place(1402, 88, 26, 69, 22, ops="78 Member")
    for index in (130, 131, 132):
        hide(index)

    def swatch(index, x, y, diameter, ground, *, selected=False):
        with Image.open(base / "export" / (extras(index)["piece"] + ".png")) as original:
            pixels = original.convert("RGBA").get_flattened_data()
            pixels = [pixels[py * original.width + px]
                      for py in range(4, original.height - 4) for px in range(4, original.width - 4)]
            colour = Counter(pixel[:3] for pixel in pixels if pixel[3] > 127).most_common(1)[0][0]
        image = disc(colour, diameter, ground)
        if not selected:
            picture(index, image)
            place(index, x, y, diameter, diameter)
            return
        framed = Image.new("RGBA", (diameter + 2,) * 2)
        framed.alpha_composite(image, (1, 1))
        framed.alpha_composite(selection_mark(diameter))
        picture(index, framed)
        place(index, x - 1, y - 1, diameter + 2, diameter + 2)

    # Keep logical component IDs in palette order. Only their positions change.
    indicator = extras(168)
    picture(168, selection_mark(SKIN_SWATCH))

    def mark(index, x, y):
        place(index, x - 1, y - 1, SKIN_SWATCH + 2, SKIN_SWATCH + 2, "graphic", sprite=indicator["sprite"], piece=indicator["piece"])

    def skin_position(column, y):
        return 351 + column * 21, y

    place(133, 0, 0, WIDTH, HEIGHT)
    skin_panel = frame.copy()
    for top, low in ((76, 139), (145, 188), (194, 260), (265, 284)):
        panel(skin_panel, (347, top, 499, low), GROUP, SOFT_EDGE, light="#bcc7ca")
    centred(skin_panel, disc("#3fae4b", 8, GROUP), 403, 85)
    # The retired arrow sprite is reserved to this interface; reuse its export slot for the panel.
    place(134, 346, 75, 155, 211, "graphic", sprite=9590, piece="arrow_left")
    picture(134, skin_panel.crop((346, 75, 501, 286)))
    place(135, 343, 56, 161, 15, text="Skin colour", font="b12", col=INK[1:], ax=1, shadow=0)
    place(166, 413, 77, 40, 14, text="Free", col=FREE_TITLE[1:], font="b12", ax=0, shadow=0)
    for index in range(14):
        x, y = skin_position(index % 7, 94 + (index // 7) * 21)
        swatch(136 + index * 2, x, y, SKIN_SWATCH, GROUP, selected=True)
        swatch(137 + index * 2, x, y, SKIN_SWATCH, GROUP)
        name = PLAIN_SKINS[index] if index < 12 else ("Periwinkle", "Bubblegum")[index - 12]
        place(1403 + index, x, y, SKIN_SWATCH, SKIN_SWATCH, ops=f"Select {name}")

    member_icon = Image.new("RGBA", (14, 14))  # ACCOUNT-CUSTOM-LOWQ-1812: the same sharp shield, 14 px
    small_shield = crisp(shield, 14)
    member_icon.alpha_composite(small_shield, (7 - small_shield.width // 2, 0))
    picture(164, member_icon)
    place(164, 377, 196, 14, 14)
    place(165, 395, 195, 80, 14, text="78 member", col=MEMBER_TITLE[1:], font="b12", ax=0, shadow=0)
    for index, name in enumerate(MEMBER_SKINS):
        slot = MEMBER_ORDER.index(index)
        x, y = skin_position(slot % 5, 213 + (slot // 5) * 22)
        swatch(167 + index * 2, x, y, SKIN_SWATCH, GROUP)
        mark(168 + index * 2, x, y)
        place(1417 + index, x, y, SKIN_SWATCH, SKIN_SWATCH, ops=f"Try on {name}")

    skull = emblem("skull", (13, 13))
    picture(187, skull)
    place(187, 358, 148, *skull.size)
    place(188, 375, 146, 120, 16, text="Deadman unlocks", col=UNLOCK_TITLE[1:], font="b12", ax=0, shadow=0)
    hide(189)
    for index, name in enumerate(UNLOCK_SKINS):
        x, y = skin_position(UNLOCK_ORDER.index(index), 164)
        swatch(190 + index * 2, x, y, SKIN_SWATCH, GROUP)
        mark(191 + index * 2, x, y)
        place(1427 + index, x, y, SKIN_SWATCH, SKIN_SWATCH, ops=f"Try on {name}")
    hide(202)
    place(203, 348, 268, 151, 14, font="p11", ax=1, col=INK[1:], shadow=0)
    for index in (204, 205, 206, 1382, 1385, 1386):
        hide(index)

    place(1298, 0, 0, WIDTH, HEIGHT, parent=2, hidden=True)
    hide(1299)
    place(1300, 343, 56, 161, 15, text="Legendary looks", font="b12", col=INK[1:], ax=1, shadow=0)
    # CHARCUST-SETS-1912: 9 looks in a 3x3 grid (Ankou x4, Mummy x2, Ghost x3). Tiles 0-3 keep their components; tiles 4-8
    # reuse the hidden sprite pieces of the old Ankou tiles (figure, marker, label, click layer - in that id order, so the
    # marker and the label draw over the figure). Same ids as CharacterCreatorUi.LOOK_SEL/LOOK_TEXT/LOOK_CLICK.
    tile_w, tile_h = 49, 58
    old_tiles = [(None, 1320, 1321, 1481, 1301), (None, 1340, 1341, 1482, 1322),
                 (None, 1360, 1361, 1483, 1342), (None, 1380, 1381, 1484, 1362)]
    spare = [*range(1303, 1320), *range(1324, 1340)]
    new_tiles = [tuple(spare[i * 4:i * 4 + 4]) + (None,) for i in range(len(EXTRA_LOOKS))]
    for index, (figure, marker, label, click, tile) in enumerate(old_tiles + new_tiles):
        x, y = 347 + (index % 3) * (tile_w + 3), 76 + (index // 3) * (tile_h + 3)
        art = Image.new("RGBA", (tile_w, tile_h))
        panel(art, (0, 0, tile_w - 1, tile_h - 1), "#a3b0b5", SOFT_EDGE, bottom=GROUP, light="#b5c1c5")
        centred(art, emblem(f"look_{index}" if index >= 4 else f"ankou_{index}", (44, 43)), tile_w / 2, 23)
        if tile is not None:
            for child in original_children[tile]:
                hide(child)
            figure = original_children[tile][0]
            place(tile, x, y, tile_w, tile_h)
            place(figure, 0, 0, tile_w, tile_h, hidden=False)
            name = extras(label)["text"]
        else:
            name = EXTRA_LOOKS[index - 4]
            sprite = extras(figure)
            place(figure, x, y, tile_w, tile_h, "graphic", parent=1298, hidden=False, sprite=sprite["sprite"], piece=sprite["piece"])
            place(marker, x, y, tile_w, tile_h, "graphic", parent=1298, hidden=True, sprite=extras(1320)["sprite"],
                  piece=extras(1320)["piece"])
            place(label, x, y + tile_h - 14, tile_w, 14, "text", parent=1298, hidden=False, font="p11", col=INK[1:], ax=1, ay=0,
                  shadow=0, text=name.split(" ")[0])
            place(click, x, y, tile_w, tile_h, "layer", parent=1298, hidden=False, ops=f"Try on {name}")
        picture(figure, art)
        if index == 0:
            picture(marker, ring((tile_w, tile_h), 2, 3))
        place(marker, x, y, tile_w, tile_h)
        place(label, x, y + tile_h - 14, tile_w, 14, ax=1, col=INK[1:], shadow=0, text=name.split(" ")[0])
        place(click, x, y, tile_w, tile_h, ops=f"Try on {name}")
    place(1383, 343, 259, 161, 14, font="p11", ax=1, col=INK[1:], shadow=0)
    place(1384, 343, 272, 161, 14, font="p11", ax=1, col=INK[1:], shadow=0)

    place(207, 0, 0, WIDTH, HEIGHT)
    place(208, 343, 56, 161, 15, col=INK[1:], ax=1, shadow=0)
    list_panel = frame.copy()
    panel(list_panel, (347, 75, 499, 210), GROUP, SOFT_EDGE, light=None)
    panel(list_panel, (347, 263, 499, 287), GROUP, SOFT_EDGE, light="#bcc7ca")
    picture(209, list_panel.crop((346, 74, 501, 289)))
    place(209, 346, 74, 155, 215)
    # Style rows: an open circle, and the blue ring with the check badge for the chosen style.
    for piece, selected in (("list_radio_0_off", False), ("list_radio_0_on", True)):
        button = Image.new("RGBA", (17, 17))
        button.alpha_composite(disc("#c5cfd2", 11, GROUP), (3, 3))
        if selected:
            button.alpha_composite(selection_mark(11), (2, 2))
        button.save(export / f"{piece}.png")
    for panel_id in (210, 349, 479, 609, 754, 791, 825, 865, 905, 963, 1060):
        place(panel_id, 348, 76, 151, 134)
        names = {int(rows[index][4]) - 1: extras(index)["text"] for index in original_children[panel_id]
                 if rows[index][2] == "text"}
        for index in original_children[panel_id]:
            _, _, kind, x, y, w, h, _, _ = rows[index]
            if kind == "text":
                place(index, int(x), int(y), 126, int(h), font="p11", col=INK[1:], shadow=0)
            elif kind == "layer":
                place(index, int(x), int(y), 151 - int(x), int(h), ops=f"Choose {names[int(y)]}")
    place(1193, 343, 212, 161, 14, font="p11", ax=1, col=INK[1:], shadow=0)
    for panel_id, first_click in ((1194, 1433), (1227, 1449), (1260, 1465)):
        place(panel_id, 0, 0, WIDTH, HEIGHT)
        for index, name in enumerate(COLOUR_NAMES[panel_id]):
            x, y = 350 + (index % 8) * 19, 226 + (index // 8) * 18
            swatch(panel_id + 1 + index * 2, x, y, 15, TILE, selected=True)
            swatch(panel_id + 2 + index * 2, x, y, 15, TILE)
            place(first_click + index, x, y, 15, 15, ops=f"Select {name}")
    hide(1293)
    place(1294, 348, 263, 151, 12, font="p11", ax=1, col=INK[1:], shadow=0)
    place(1295, 348, 274, 151, 12, font="p11", ax=1, col=INK[1:], shadow=0)
    # CHARCUST-TERUGKNOP-1812: the unused list info lines become the Undo button (CharacterCreatorUi.UNDO_TEXT / CLICK_UNDO)
    place(1296, 145, 307, 81, 14, parent=2, hidden=False, font="p11", text="Undo", col=INK[1:], ax=1, ay=0, shadow=0)
    place(1297, 145, 302, 81, 22, "layer", parent=2, hidden=False, ops="Undo")
    place(1387, 353, 305, 135, 16, text="Enter 78 Deadman", col=INK[1:], shadow=0)
    place(1388, 353, 301, 135, 12, font="p11", col=INK[1:], shadow=0)
    place(1389, 353, 311, 135, 12, font="p11", col=INK[1:], shadow=0)
    place(1485, 353, 302, 135, 22, ops="Enter 78 Deadman")

    picture(4, frame)
    (output / "layout.tsv").write_text("".join("\t".join(row) + "\n" for row in rows), encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base", type=Path, help="directory with the original 1244 bake")
    parser.add_argument("output", type=Path)
    parser.add_argument("--logo", type=Path, default=BRAND)
    args = parser.parse_args()
    build(args.base, args.output, args.logo)
