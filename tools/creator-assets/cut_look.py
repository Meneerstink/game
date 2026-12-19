#!/usr/bin/env python3
"""CHARCUST-SETS-1912: cut a Legendary look out of a real test-client photo (character on the flat empty-map mist), like the
Ankou thumbnails (make_looks_v31.cutout): alpha from the distance to the mist, largest connected piece, then cropped to the figure.
    python -I cut_look.py <photo.png> <out.png> [x0 y0 x1 y1]   (box = where the character stands; default the middle of 765x503)"""
import sys

from PIL import Image


def cut(photo, out, box=(250, 90, 430, 330)):
    im = Image.open(photo).convert("RGB").crop(box)
    w, h = im.size
    px = im.load()
    bg = Counter_mode([px[x, y] for x in range(w) for y in (0, 1, h - 2, h - 1)])
    mask = {(x, y) for y in range(h) for x in range(w) if sum(abs(a - b) for a, b in zip(px[x, y], bg)) > 22}
    best, seen = set(), set()
    for p0 in mask:
        if p0 in seen:
            continue
        comp, stack = set(), [p0]
        seen.add(p0)
        while stack:
            x, y = stack.pop()
            comp.add((x, y))
            for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1), (x + 1, y + 1), (x - 1, y - 1), (x + 1, y - 1), (x - 1, y + 1)):
                if q in mask and q not in seen:
                    seen.add(q)
                    stack.append(q)
        if len(comp) > len(best):
            best = comp
    img = Image.new("RGBA", (w, h))
    dst = img.load()
    for (x, y) in best:
        p = px[x, y]
        lb = max((c - b) / (255 - b) if c > b else (b - c) / max(1, b) for c, b in zip(p, bg))
        a = min(1.0, max(lb * 1.9, 0.35))
        col = tuple(max(0, min(255, int(b + (c - b) / a))) for c, b in zip(p, bg))
        dst[x, y] = col + (int(255 * a),)
    img = img.crop(img.getbbox())
    img.save(out)
    print(f"{out}: {img.size} bg={bg} pixels={len(best)}")


def Counter_mode(values):
    counts = {}
    for v in values:
        counts[v] = counts.get(v, 0) + 1
    return max(counts, key=counts.get)


if __name__ == "__main__":
    args = sys.argv[1:]
    cut(args[0], args[1], tuple(map(int, args[2:6])) if len(args) >= 6 else (250, 90, 430, 330))
