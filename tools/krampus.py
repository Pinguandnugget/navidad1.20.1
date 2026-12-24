#!/usr/bin/env python3
"""Convierte tools/krampus.bbmodel al formato que lee ElfModel.

Uso: python3 tools/krampus.py
Escribe elfos/krampus.json, textures/entity/krampus.png y krampus_eyes.png (ojos que brillan).
"""
import base64, io, json, pathlib

from PIL import Image

from modelos import NORMAL, corners, rotate

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/navidad"
FACES = ("north", "south", "east", "west", "up", "down")


def main():
    m = json.loads((ROOT / "tools/krampus.bbmodel").read_text())
    raw = base64.b64decode(m["textures"][0]["source"].split(",", 1)[1])
    (ASSETS / "textures/entity/krampus.png").write_bytes(raw)
    tex = Image.open(io.BytesIO(raw)).convert("RGBA")
    tw, th = tex.size
    glow = Image.new("RGBA", tex.size, (0, 0, 0, 0))
    elements = {e["uuid"]: e for e in m["elements"]}
    bones = []

    def walk(node, parent):
        index = len(bones)
        bone = {"name": node["name"], "parent": parent, "origin": node["origin"], "rot": [0, 0, 0], "quads": []}
        bones.append(bone)
        for child in node["children"]:
            if isinstance(child, dict):
                walk(child, index)
                continue
            e = elements[child]
            rot, origin = e.get("rotation", [0, 0, 0]), e["origin"]
            for face in FACES:
                u1, v1, u2, v2 = e["faces"][face]["uv"]
                if e["name"].startswith("ojo"):
                    box = (u1, v1, u2, v2)
                    glow.paste(tex.crop(box), box)
                uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
                quad = [round(c, 3) for c in rotate(NORMAL[face], (0, 0, 0), rot)]
                for p, (u, v) in zip(corners(face, e["from"], e["to"]), uvs):
                    quad += [round(c, 3) for c in rotate(p, origin, rot)]
                    quad += [round(u / tw, 6), round(v / th, 6)]
                bone["quads"].append(quad)

    for node in m["outliner"]:
        walk(node, -1)

    anims = {}
    for a in m["animations"]:
        per_bone = {}
        for animator in a["animators"].values():
            channels = per_bone.setdefault(animator["name"], {})
            for k in sorted(animator["keyframes"], key=lambda k: k["time"]):
                d = k["data_points"][0]
                # 0 = interpolacion lineal: las claves ya vienen muy juntas
                channels.setdefault(k["channel"], []).append(
                    [round(float(v), 3) for v in (k["time"], d["x"], d["y"], d["z"])] + [0])
        anims[a["name"].rsplit(".", 1)[1]] = {"length": a["length"], "loop": a["loop"], "bones": per_bone}

    (ASSETS / "elfos/krampus.json").write_text(json.dumps({"bones": bones, "anims": anims}, separators=(",", ":")))
    glow.save(ASSETS / "textures/entity/krampus_eyes.png")
    print("huesos", len(bones), "caras", sum(len(b["quads"]) for b in bones), "animaciones", sorted(anims))


if __name__ == "__main__":
    main()
