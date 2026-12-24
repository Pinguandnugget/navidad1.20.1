#!/usr/bin/env python3
"""Genera los modelos 3D de la presentacion (elfo, trineo, reno) en assets/navidad/cine/.

Uso: python3 tools/modelos.py
Formato: huesos + cubos (8 esquinas ya rotadas, UV normalizadas) + animaciones.
"""
import base64, json, math, pathlib, random

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/navidad/cine"
FACES = ("north", "south", "east", "west", "up", "down")


def rotate(p, origin, rot):
    """Orden ZYX como Blockbench: primero X, luego Y, luego Z."""
    x, y, z = (p[i] - origin[i] for i in range(3))
    rx, ry, rz = (math.radians(a) for a in rot)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    return [x + origin[0], y + origin[1], z + origin[2]]


def corners(face, a, b):
    """Esquinas vistas desde fuera: arriba-izq, arriba-der, abajo-der, abajo-izq."""
    x1, y1, z1 = a
    x2, y2, z2 = b
    return {
        "north": [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        "south": [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        "east": [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        "west": [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        "up": [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down": [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }[face]


NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0),
          "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def quad(face, a, b, uv, origin, rot, turn=0):
    u1, v1, u2, v2 = uv
    uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
    k = (turn // 90) % 4
    uvs = uvs[-k:] + uvs[:-k] if k else uvs
    pts = []
    for p, (u, v) in zip(corners(face, a, b), uvs):
        q = rotate(p, origin, rot)
        pts.append([round(q[0], 4), round(q[1], 4), round(q[2], 4), round(u, 6), round(v, 6)])
    n = rotate(NORMAL[face], (0, 0, 0), rot)
    return {"n": [round(c, 4) for c in n], "v": pts}


def save(name, data):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.json").write_text(json.dumps(data, separators=(",", ":")))


# ---------------------------------------------------------------- elfo (desde el bbmodel)
def elfo():
    m = json.loads((ROOT / "tools/elfo_ayudante_santa.bbmodel").read_text())
    tex = m["textures"][0]
    (OUT / "elfo.png").write_bytes(base64.b64decode(tex["source"].split(",", 1)[1]))
    tw, th = tex.get("uv_width", 512), tex.get("uv_height", 512)
    bones, owner = [], {}

    def walk(node, parent):
        index = len(bones)
        bones.append({"name": node["name"], "parent": parent, "pivot": node.get("origin", [0, 0, 0]),
                      "rot": node.get("rotation", [0, 0, 0])})
        for child in node["children"]:
            if isinstance(child, dict):
                walk(child, index)
            else:
                owner[child] = index

    for node in m["outliner"]:
        walk(node, -1)
    quads = []
    for e in m["elements"]:
        g = e.get("inflate", 0)
        a = [c - g for c in e["from"]]
        b = [c + g for c in e["to"]]
        for face in FACES:
            f = e["faces"].get(face)
            if not f or f.get("texture") is None:
                continue
            u1, v1, u2, v2 = f["uv"]
            q = quad(face, a, b, (u1 / tw, v1 / th, u2 / tw, v2 / th),
                     e.get("origin", [0, 0, 0]), e.get("rotation", [0, 0, 0]), f.get("rotation", 0))
            q["b"] = owner[e["uuid"]]
            quads.append(q)
    anims = {}
    for an in m["animations"]:
        tracks = {}
        for animator in an["animators"].values():
            t = tracks.setdefault(animator["name"], {})
            for k in sorted(animator["keyframes"], key=lambda k: k["time"]):
                p = k["data_points"][0]
                t.setdefault(k["channel"], []).append(
                    [k["time"], float(p["x"]), float(p["y"]), float(p["z"]),
                     1 if k.get("interpolation") == "catmullrom" else 0])
        anims[an["name"].split(".")[-1]] = {"len": an["length"], "loop": an["loop"] == "loop", "tracks": tracks}
    save("elfo", {"bones": bones, "quads": quads, "anims": anims})


# ---------------------------------------------------------------- trineo y reno (generados)
COLORS = ["b3121f", "7d0c16", "f4c542", "b8860b", "f7f3e8", "6b4226", "8b5a33", "c9a27a",
          "1f7a3a", "2d5fb8", "ff2a2a", "1a1410", "e9d9bd", "7a3fa0", "3b2314", "d98c2b"]
RED, DRED, GOLD, DGOLD, WHITE, WOOD, FUR, TAN, GREEN, BLUE, NOSE, BLACK, CREAM, PURPLE, DWOOD, ORANGE = range(16)


def palette():
    """Un mosaico de 16x16 por color, con un poco de grano para que no se vea plano."""
    rnd = random.Random(24)
    im = Image.new("RGBA", (64, 64))
    for i, c in enumerate(COLORS):
        base = [int(c[j:j + 2], 16) for j in (0, 2, 4)]
        for x in range(16):
            for y in range(16):
                d = rnd.randint(-9, 9) + (10 if y < 2 else -12 if y > 13 else 0)
                im.putpixel((i % 4 * 16 + x, i // 4 * 16 + y), tuple(max(0, min(255, v + d)) for v in base) + (255,))
    im.save(OUT / "paleta.png")


class Builder:
    def __init__(self):
        self.bones = [{"name": "root", "parent": -1, "pivot": [0, 0, 0], "rot": [0, 0, 0]}]
        self.quads = []

    def bone(self, name, pivot, parent=0):
        self.bones.append({"name": name, "parent": parent, "pivot": list(pivot), "rot": [0, 0, 0]})
        return len(self.bones) - 1

    def box(self, x1, y1, z1, x2, y2, z2, color, bone=0, rot=(0, 0, 0), origin=None):
        origin = origin or ((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2)
        u, v = (color % 4 * 16 + 0.5) / 64, (color // 4 * 16 + 0.5) / 64
        uv = (u, v, u + 15 / 64, v + 15 / 64)
        for face in FACES:
            q = quad(face, (x1, y1, z1), (x2, y2, z2), uv, origin, rot)
            q["b"] = bone
            self.quads.append(q)

    def data(self, anims=None):
        return {"bones": self.bones, "quads": self.quads, "anims": anims or {}}


def trineo():
    s = Builder()
    for side in (-1, 1):
        x = side * 6.2
        # patines dorados con la punta enroscada
        s.box(x - 0.45, 0, -9, x + 0.45, 0.9, 10, GOLD)
        s.box(x - 0.45, 0.6, -11.2, x + 0.45, 1.5, -8.8, GOLD, rot=(35, 0, 0))
        s.box(x - 0.45, 2.0, -12.2, x + 0.45, 4.2, -11.3, GOLD)
        s.box(x - 0.45, 3.8, -11.6, x + 0.45, 4.7, -10.2, GOLD)
        for z in (-5, 5):
            s.box(x - 0.35, 0.8, z - 0.35, x + 0.35, 3, z + 0.35, DGOLD)
        # costados
        wx = side * 5.4
        s.box(wx - 0.5, 2.6, -8, wx + 0.5, 6.2, 8, RED)
        s.box(wx - 0.65, 6.2, -8, wx + 0.65, 6.9, 3, GOLD)
        s.box(wx - 0.5, 6.2, 3, wx + 0.5, 8.6, 8, RED)
        s.box(wx - 0.65, 8.6, 3, wx + 0.65, 9.3, 8.4, GOLD)
        s.box(wx - 0.5, 9.2, 6, wx + 0.5, 11, 8, RED)
        s.box(wx - 0.65, 11, 5.8, wx + 0.65, 11.7, 8.8, GOLD)
        s.box(wx - 0.65, 2.3, -8, wx + 0.65, 3.0, 8, GOLD)
        for z in (-4.5, 0.5):  # adornos
            s.box(wx + side * 0.45, 3.8, z, wx + side * 0.75, 5.2, z + 1.4, GOLD, rot=(45, 0, 0))
    s.box(-5.4, 2.2, -8, 5.4, 3.0, 8, DRED)
    # frente curvado
    s.box(-5.4, 2.6, -9, 5.4, 6.4, -8, RED, rot=(-14, 0, 0), origin=(0, 2.6, -8.5))
    s.box(-5.6, 6.2, -10.4, 5.6, 7.1, -9.0, GOLD)
    # respaldo y asiento
    s.box(-5.4, 2.6, 8, 5.4, 11.2, 9, DRED, rot=(10, 0, 0), origin=(0, 2.6, 8.5))
    s.box(-5.6, 11, 9.2, 5.6, 11.9, 10.8, GOLD)
    s.box(-4.9, 3.0, 2.2, 4.9, 4.4, 4.4, GREEN)
    # saco y regalos detras
    s.box(-4, 3, 4.6, 4, 10, 8, FUR)
    s.box(-3, 10, 5.2, 3, 11.6, 7.4, TAN)
    for x, y, z, w, c, ribbon, turn in ((-3.6, 10, 5, 3, GREEN, GOLD, 18), (0.8, 11.2, 5.4, 2.6, BLUE, WHITE, -22),
                                        (2.4, 9.4, 4.2, 2.4, PURPLE, GOLD, 9), (-1.4, 11.6, 5.8, 2.2, RED, WHITE, 35)):
        s.box(x, y, z, x + w, y + w, z + w, c, rot=(0, turn, 0))
        s.box(x + w / 2 - .3, y - .05, z - .1, x + w / 2 + .3, y + w + .1, z + w + .1, ribbon, rot=(0, turn, 0),
              origin=(x + w / 2, y + w / 2, z + w / 2))
    # farol
    for side in (-1, 1):
        s.box(side * 5.4 - .25, 7, -8, side * 5.4 + .25, 9, -7.5, DGOLD)
        s.box(side * 5.4 - .8, 9, -8.5, side * 5.4 + .8, 10.6, -7, ORANGE)
    # riendas hacia los renos (van en z = -21)
    for side in (-1, 1):
        s.box(side * 3.6 - .15, 7.9, -18, side * 3.6 + .15, 8.2, -8, DWOOD, rot=(6, 0, 0))
    save("trineo", s.data())


def reno():
    r = Builder()
    body = r.bone("cuerpo", (0, 8, 0))
    r.box(-2.4, 6, -4.5, 2.4, 10.5, 4.5, FUR, body)
    r.box(-1.8, 5.8, -3.5, 1.8, 6.2, 3.5, CREAM, body)
    r.box(-0.9, 9.5, 4.3, 0.9, 11.2, 5.4, CREAM, body)
    r.box(-2.6, 7.4, -1.2, 2.6, 10.7, 0.4, RED, body)
    r.box(-2.75, 8.2, -0.9, 2.75, 8.9, 0.1, GOLD, body)
    head = r.bone("cabeza", (0, 10, -3.8), body)
    r.box(-1.2, 9, -5.8, 1.2, 14, -3.4, FUR, head, rot=(-25, 0, 0), origin=(0, 9.5, -4.2))
    r.box(-1.7, 12.6, -9.2, 1.7, 15.8, -5.2, FUR, head)
    r.box(-1.1, 12.6, -11, 1.1, 14.4, -9.2, TAN, head)
    r.box(-0.7, 13.5, -11.7, 0.7, 14.8, -10.8, NOSE, head)
    r.box(-1.5, 9.8, -6.4, 1.5, 11, -4, GREEN, head)
    r.box(-0.6, 8.7, -6.9, 0.6, 9.9, -6.0, GOLD, head)
    for side in (-1, 1):
        r.box(side * 1.75 - .1, 14.3, -8, side * 1.75 + .1, 15.1, -7.2, BLACK, head)
        r.box(side * 2.3 - .8, 14.6, -6.2, side * 2.3 + .8, 15.6, -5.4, FUR, head, rot=(0, 0, side * 25))
        x = side * 1.1
        r.box(x - .35, 15.8, -6.6, x + .35, 19.6, -5.9, CREAM, head, rot=(0, 0, -side * 18), origin=(x, 15.8, -6.2))
        r.box(side * 2.0 - .3, 17.4, -8.4, side * 2.0 + .3, 18.0, -6.2, CREAM, head)
        r.box(side * 2.9 - .3, 18.2, -6.4, side * 2.9 + .3, 21, -5.8, CREAM, head, rot=(0, 0, -side * 28))
    legs = {}
    for name, x, z in (("pata_di", -1.5, -3.2), ("pata_dd", 1.5, -3.2), ("pata_ti", -1.5, 3.2), ("pata_td", 1.5, 3.2)):
        leg = r.bone(name, (x, 6.5, z))
        legs[name] = leg
        r.box(x - .75, 1.0, z - .75, x + .75, 6.5, z + .75, FUR, leg)
        r.box(x - .85, 0, z - .85, x + .85, 1.0, z + .85, DWOOD, leg)

    def swing(deg, phase):
        return {"rotation": [[i * 0.2, round(deg * math.sin(i * math.pi / 2 + phase), 2), 0, 0, 1] for i in range(5)]}

    fly = {"len": 0.8, "loop": True, "tracks": {
        "pata_di": swing(45, 0), "pata_dd": swing(45, 0.6), "pata_ti": swing(40, math.pi), "pata_td": swing(40, math.pi + 0.6),
        "cabeza": swing(5, 0)}}
    idle = {"len": 3.2, "loop": True, "tracks": {
        "cabeza": {"rotation": [[0, 0, 0, 0, 1], [0.8, 8, 10, 0, 1], [1.6, 0, 0, 0, 1], [2.4, -4, -10, 0, 1], [3.2, 0, 0, 0, 1]]}}}
    save("reno", r.data({"volar": fly, "idle": idle}))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    palette()
    elfo()
    trineo()
    reno()
    print("listo:", ", ".join(sorted(p.name for p in OUT.iterdir())))
