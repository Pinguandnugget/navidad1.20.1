#!/usr/bin/env python3
"""Dibuja la barra de jefe, el titulo con texturas y la cara pixelada de Krampus.

Uso: python3 tools/barra.py
Escribe en textures/gui/: barra_fondo, barra_vida, barra_llamas (4 cuadros), barra_icono y titulo_krampus.
"""
import json, math, pathlib, random

from PIL import Image, ImageDraw

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/navidad"
OUT = ASSETS / "textures/gui"
CLEAR = (0, 0, 0, 0)


def rgb(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


# ---------------------------------------------------------------- cara de Krampus desde su modelo
def matmul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def translate(x, y, z):
    return [[1, 0, 0, x], [0, 1, 0, y], [0, 0, 1, z], [0, 0, 0, 1]]


def rotation(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    m = translate(0, 0, 0)
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m[i][i], m[j][j], m[i][j], m[j][i] = c, c, -s, s
    return m


def head(width, height, hide=()):
    """Vista de frente de la cabeza (con cuernos) en la pose de reposo."""
    model = json.loads((ASSETS / "elfos/krampus.json").read_text())
    idle = model["anims"]["idle"]["bones"]
    skin = Image.open(ASSETS / "textures/entity/krampus.png").convert("RGBA")
    eyes = Image.open(ASSETS / "textures/entity/krampus_eyes.png").convert("RGBA")
    mats, faces, inside = [], [], []
    for index, bone in enumerate(model["bones"]):
        keys = idle.get(bone["name"], {})
        rot = keys["rotation"][0][1:4] if "rotation" in keys else [0, 0, 0]
        pos = keys["position"][0][1:4] if "position" in keys else [0, 0, 0]
        o = bone["origin"]
        m = translate((o[0] - pos[0]), (o[1] + pos[1]), (o[2] + pos[2]))
        for step in (rotation("z", rot[2]), rotation("y", -rot[1]), rotation("x", -rot[0]),
                     translate(-o[0], -o[1], -o[2])):
            m = matmul(m, step)
        parent = bone["parent"]
        mats.append(matmul(mats[parent], m) if parent >= 0 else m)
        inside.append(bone["name"] == "head" or (parent >= 0 and inside[parent]))
        if not inside[index] or bone["name"].startswith("fx_") or bone["name"] in hide:
            continue
        for q in bone["quads"]:
            points = []
            for v in range(4):
                x, y, z, u, w = q[3 + v * 5:8 + v * 5]
                p = [sum(mats[index][r][c] * (x, y, z, 1)[c] for c in range(4)) for r in range(3)]
                points.append((-p[0], -p[1], p[2], u, w))  # mirando hacia +Z
            faces.append(points)
    xs = [p[0] for f in faces for p in f]
    ys = [p[1] for f in faces for p in f]
    big = 6
    scale = min(width * big / (max(xs) - min(xs)), height * big / (max(ys) - min(ys)))
    ox = width * big / 2 - (min(xs) + max(xs)) / 2 * scale
    oy = height * big / 2 - (min(ys) + max(ys)) / 2 * scale
    image = Image.new("RGBA", (width * big, height * big), CLEAR)
    depth = {}
    for face in faces:
        pts = [(p[0] * scale + ox, p[1] * scale + oy, p[2], p[3], p[4]) for p in face]
        for a, b, c in ((pts[0], pts[1], pts[2]), (pts[0], pts[2], pts[3])):
            den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(den) < 1e-9:
                continue
            for y in range(max(0, int(min(a[1], b[1], c[1]))), min(image.height, int(max(a[1], b[1], c[1])) + 1)):
                for x in range(max(0, int(min(a[0], b[0], c[0]))), min(image.width, int(max(a[0], b[0], c[0])) + 1)):
                    l0 = ((b[1] - c[1]) * (x + .5 - c[0]) + (c[0] - b[0]) * (y + .5 - c[1])) / den
                    l1 = ((c[1] - a[1]) * (x + .5 - c[0]) + (a[0] - c[0]) * (y + .5 - c[1])) / den
                    l2 = 1 - l0 - l1
                    if min(l0, l1, l2) < -1e-4:
                        continue
                    z = l0 * a[2] + l1 * b[2] + l2 * c[2]
                    if z >= depth.get((x, y), 1e9):
                        continue
                    u = l0 * a[3] + l1 * b[3] + l2 * c[3]
                    v = l0 * a[4] + l1 * b[4] + l2 * c[4]
                    texel = skin.getpixel((min(skin.width - 1, int(u * skin.width)),
                                           min(skin.height - 1, int(v * skin.height))))
                    glow = eyes.getpixel((min(eyes.width - 1, int(u * eyes.width)),
                                          min(eyes.height - 1, int(v * eyes.height))))
                    if glow[3] > 25:
                        texel = glow
                    if texel[3] > 25:
                        depth[(x, y)] = z
                        image.putpixel((x, y), texel[:3] + (255,))
    small = image.resize((width, height), Image.NEAREST)
    return outline(small, rgb("120406"))


def outline(image, color):
    out = image.copy()
    for x in range(image.width):
        for y in range(image.height):
            if image.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < image.width and 0 <= ny < image.height and image.getpixel((nx, ny))[3]:
                    out.putpixel((x, y), color)
                    break
    return out


# ---------------------------------------------------------------- barra (256 x 48)
BAR_W, BAR_H = 256, 48
LEFT, RIGHT, TOP, BOTTOM = 6, 222, 17, 29  # hueco donde va la vida


def background():
    im = Image.new("RGBA", (BAR_W, BAR_H), CLEAR)
    d = ImageDraw.Draw(im)
    rnd = random.Random(5)
    # hojas de acebo, nieve y bayas colgando por debajo (donde la original tiene flores)
    for x in range(LEFT - 2, RIGHT):
        drop = rnd.randint(1, 4) + (2 if x % 11 < 4 else 0)
        if x > 150:
            drop = 1
        for y in range(BOTTOM + 1, BOTTOM + 2 + drop):
            d.point((x, y), rgb(rnd.choice(["14401f", "1d5a2b", "24703a"])))
    for x in range(LEFT + 4, 148, 13):
        y = BOTTOM + 3 + rnd.randint(0, 3)
        if (x // 13) % 2:
            for bx, by in ((0, 0), (3, 1), (1, 3)):
                d.rectangle((x + bx, y + by - 1, x + bx + 1, y + by), rgb("c8141c"))
                d.point((x + bx, y + by - 1), rgb("ff8a80"))
        else:
            for px, py in ((0, -2), (0, -1), (0, 1), (0, 2), (-2, 0), (-1, 0), (1, 0), (2, 0)):
                d.point((x + px, y + py), rgb("eef6ff"))
            d.point((x, y), rgb("9fd0ff"))
    d.rectangle((LEFT - 3, TOP - 3, RIGHT + 2, BOTTOM + 2), rgb("1a0608"))
    d.rectangle((LEFT - 2, TOP - 2, RIGHT + 1, BOTTOM + 1), rgb("b8892b"))
    d.line((LEFT - 2, TOP - 2, RIGHT + 1, TOP - 2), rgb("ffe59a"))
    d.rectangle((LEFT, TOP, RIGHT - 1, BOTTOM - 1), rgb("2a0a0e"))
    return im


def fill():
    im = Image.new("RGBA", (BAR_W, BAR_H), CLEAR)
    d = ImageDraw.Draw(im)
    shades = ["ff6a5a", "f2342c", "e0141c", "d80f18", "cf0c16", "c40a14", "b80812", "a80711",
              "95060f", "80050d", "6c040b", "5a0309"]
    rnd = random.Random(11)
    for i, y in enumerate(range(TOP, BOTTOM)):
        d.line((LEFT, y, RIGHT - 1, y), rgb(shades[i]))
    for _ in range(90):
        d.point((rnd.randint(LEFT, RIGHT - 1), rnd.randint(TOP + 2, BOTTOM - 3)), rgb("ff4a3a"))
    for n in range(1, 8):  # ocho tramos, como bastones de caramelo
        x = LEFT + n * (RIGHT - LEFT) // 8
        for y in range(TOP, BOTTOM):
            d.point((x, y), rgb("ffffff" if (y - TOP) // 3 % 2 == 0 else "ff9d96"))
    return im


def flames(frame):
    im = Image.new("RGBA", (BAR_W, BAR_H), CLEAR)
    rnd = random.Random(40 + frame)
    for x in range(LEFT, RIGHT):
        tall = rnd.choice([0, 0, 1, 1, 2, 3]) + (rnd.randint(2, 5) if (x + frame * 3) % 17 < 2 else 0)
        for k in range(tall):
            color = "ff3b1f" if k < 2 else "ff8a1f" if k < 4 else "ffd25a"
            im.putpixel((x, TOP - 4 - k), rgb(color, 255 - k * 22))
    return im


def icon():
    im = Image.new("RGBA", (BAR_W, BAR_H), CLEAR)
    d = ImageDraw.Draw(im)
    cx, cy = 232, 24
    rnd = random.Random(3)
    for a in range(0, 360, 5):  # fuego alrededor del medallon
        if 100 < a < 260:
            continue
        angle = math.radians(a - 90)
        for k in range(rnd.randint(0, 4)):
            x, y = int(cx + math.cos(angle) * (21 + k)), int(cy + math.sin(angle) * (21 + k) - k * .5)
            if 0 <= x < BAR_W and 0 <= y < BAR_H:
                im.putpixel((x, y), rgb("ff3b1f" if k < 2 else "ffa02a"))
    for radius, color in ((21, "1a0608"), (20, "ffe59a"), (19, "b8892b"), (17, "7d0c16"), (16, "26060a")):
        d.ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=rgb(color))
    d.ellipse((cx - 11, cy - 11, cx + 11, cy + 11), fill=rgb("4a0a10"))
    face = head(38, 40, hide=("beard",))
    im.alpha_composite(face, (cx - face.width // 2, cy - face.height // 2 - 1))
    return im


# ---------------------------------------------------------------- titulo (192 x 100)
LETTERS = {
    "K": ["XX...XX", "XX..XX.", "XX.XX..", "XXXX...", "XXX....", "XXXX...", "XX.XX..", "XX..XX.", "XX...XX"],
    "R": ["XXXXXX.", "XX...XX", "XX...XX", "XX...XX", "XXXXXX.", "XXXX...", "XX.XX..", "XX..XX.", "XX...XX"],
    "A": ["..XXX..", ".XX.XX.", "XX...XX", "XX...XX", "XXXXXXX", "XX...XX", "XX...XX", "XX...XX", "XX...XX"],
    "M": ["XX...XX", "XXX.XXX", "XXXXXXX", "XX.X.XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX"],
    "P": ["XXXXXX.", "XX...XX", "XX...XX", "XX...XX", "XXXXXX.", "XX.....", "XX.....", "XX.....", "XX....."],
    "U": ["XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XXX.XXX", ".XXXXX."],
    "S": [".XXXXXX", "XX.....", "XX.....", "XXX....", ".XXXXX.", "....XXX", ".....XX", ".....XX", "XXXXXX."],
}


def title():
    im = Image.new("RGBA", (192, 100), CLEAR)
    face = head(56, 60)
    im.alpha_composite(face, (96 - face.width // 2, 0))
    text = Image.new("RGBA", (192, 100), CLEAR)
    rnd = random.Random(12)
    size, x0, y0 = 3, 12, 58
    for n, letter in enumerate("KRAMPUS"):
        ox = x0 + n * 24
        for row, line in enumerate(LETTERS[letter]):
            for col, mark in enumerate(line):
                if mark != "X":
                    continue
                for dx in range(size):
                    for dy in range(size):
                        x, y = ox + col * size + dx, y0 + row * size + dy
                        level = (y - y0) / 27
                        base = "ff4a3c" if level < .3 else "d4111b" if level < .65 else "8a0610"
                        if rnd.random() < .12:
                            base = "b00a14"
                        text.putpixel((x, y), rgb(base))
    mask = text.copy()
    for x in range(192):
        column = [y for y in range(100) if mask.getpixel((x, y))[3]]
        if not column:
            continue
        for y in range(column[0], column[0] + 2 + (x * 7 % 5 == 0)):  # nieve encima
            text.putpixel((x, y), rgb("f4f9ff" if y == column[0] else "bcd8f5"))
        if x % 9 in (0, 1):  # sangre que gotea
            for k in range(1, 3 + (x * 13 % 8) - x % 9):
                if column[-1] + k < 100:
                    text.putpixel((x, column[-1] + k), rgb("8a0610"))
    text = outline(outline(outline(text, rgb("ffd45a")), rgb("1a0306")), rgb("000000"))
    im.alpha_composite(text)
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    background().save(OUT / "barra_fondo.png")
    fill().save(OUT / "barra_vida.png")
    sheet = Image.new("RGBA", (BAR_W, BAR_H * 4), CLEAR)
    for i in range(4):
        sheet.paste(flames(i), (0, BAR_H * i))
    sheet.save(OUT / "barra_llamas.png")
    icon().save(OUT / "barra_icono.png")
    title().save(OUT / "titulo_krampus.png")


if __name__ == "__main__":
    main()
