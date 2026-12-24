#!/usr/bin/env python3
"""Genera las texturas del regalo de avisos (python3 tools/aviso.py)."""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/navidad/textures/gui/aviso')
os.makedirs(OUT, exist_ok=True)

def save(im, name):
    im.save(os.path.join(OUT, name + '.png'))
    with open(os.path.join(OUT, name + '.png.mcmeta'), 'w') as f:   # filtrado suave
        f.write('{"texture":{"blur":true,"clamp":true}}\n')

def clamp(v):
    return max(0, min(255, int(v)))

def surface(w, h, fn):
    im = Image.new('RGBA', (w, h))
    im.putdata([fn(x, y) for y in range(h) for x in range(w)])
    return im

rnd = random.Random(24)

def red(x, y):
    """Papel de regalo rojo con brillo diagonal."""
    k = 1.0 - 0.16 * (y / 127) + 0.09 * math.exp(-((x + y * 0.6 - 50) / 22) ** 2) + rnd.uniform(-0.015, 0.015)
    return (clamp(222 * k), clamp(28 * k), clamp(46 * k), 255)

def gold(t):
    """Color de cinta satinada segun la posicion a lo ancho (0..1)."""
    k = 0.72 + 0.28 * math.sin(t * math.pi) + 0.34 * math.exp(-((t - 0.3) / 0.09) ** 2)
    return (clamp(255 * k), clamp(196 * k), clamp(52 * k + 90 * max(0, k - 1)), 255)

def flakes(im, count, size):
    d = ImageDraw.Draw(im, 'RGBA')
    step = im.width / count
    for row in range(int(im.height / step) + 1):
        for col in range(count + 1):
            x, y = col * step + (row % 2) * step / 2, row * step + step / 3
            for a in range(3):
                dx, dy = math.cos(a * math.pi / 3) * size, math.sin(a * math.pi / 3) * size
                d.line([(x - dx, y - dy), (x + dx, y + dy)], fill=(255, 214, 190, 120), width=2)

def band(im, x0, x1, vertical=True):
    for i in range(x0, x1):
        c = gold((i - x0) / (x1 - x0 - 1))
        d = ImageDraw.Draw(im)
        d.line([(i, 0), (i, im.height - 1)] if vertical else [(0, i), (im.width - 1, i)], fill=c)

def edges(im, width=3):
    """Aristas redondeadas: un filo de luz y un borde mas oscuro."""
    over = Image.new('RGBA', im.size)
    d = ImageDraw.Draw(over)
    w, h = im.size
    d.rectangle([0, 0, w - 1, h - 1], outline=(70, 0, 10, 130), width=width)
    d.rectangle([width, width, w - 1 - width, h - 1 - width], outline=(255, 235, 215, 80), width=2)
    im.alpha_composite(over)
    return im

side = surface(128, 104, red); flakes(side, 4, 6); band(side, 50, 78)
shade = surface(128, 104, lambda x, y: (40, 0, 10, clamp(120 - y * 9)))  # sombra de la tapa
side.alpha_composite(shade)
save(edges(side), 'lado')

top = surface(128, 128, red); flakes(top, 4, 6)
band(top, 50, 78, False); band(top, 50, 78, True)
save(edges(top), 'arriba')

lid = surface(144, 32, red); band(lid, 57, 87)
save(edges(lid), 'borde')

save(surface(64, 64, lambda x, y: (clamp(120 - y), 10, 22, 255)), 'dentro')
save(surface(64, 32, lambda x, y: gold(y / 31)), 'cinta')
save(surface(32, 32, lambda x, y: (clamp(48 - y), clamp(170 - y * 2), clamp(92 - y), 255)), 'bota')
save(surface(8, 8, lambda x, y: (255, 255, 255, 255)), 'blanco')

# hoja: solo lineas (gris claro, se tiñe con el color del aviso)
W, H = 192, 248
paper = surface(W, H, lambda x, y: (clamp(255 - 26 * y / H - 10 * x / W + rnd.uniform(-3, 3)),) * 3 + (255,))
d = ImageDraw.Draw(paper)
for i, y in enumerate(range(44, 220, 29)):
    end = W - 26 if i < 5 else W - 80
    d.line([(26, y), (end, y)], fill=(150, 150, 150, 255), width=6)
    d.ellipse([23, y - 3, 29, y + 3], fill=(150, 150, 150, 255))
    d.ellipse([end - 3, y - 3, end + 3, y + 3], fill=(150, 150, 150, 255))
d.rectangle([0, 0, W - 1, H - 1], outline=(185, 185, 185, 255), width=3)
save(paper, 'hoja')

# brillo, rayos, destello y sombra
def radial(n, fn):
    c = (n - 1) / 2
    return surface(n, n, lambda x, y: (255, 255, 255, clamp(255 * fn((x - c) / c, (y - c) / c))))

save(radial(128, lambda x, y: max(0, 1 - math.hypot(x, y)) ** 1.8), 'brillo')

def rays(x, y):
    r, a = math.hypot(x, y), math.atan2(y, x)
    beam = max(0, math.cos(a * 12)) ** 3 * 0.85 + max(0, math.cos(a * 7 + 1)) ** 8 * 0.5
    return min(1, beam) * max(0, 1 - r) ** 1.1

save(radial(256, rays), 'rayos')
save(radial(32, lambda x, y: min(1, max(0, 1 - (abs(x) ** 0.5 + abs(y) ** 0.5)) * 2.2)), 'destello')

# iconos para los botones de color del menu (16x16 en fila)
if not os.path.exists(os.path.join(OUT, 'iconos.png')):
    raise SystemExit('falta iconos.png')
print('listo')
