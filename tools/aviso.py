#!/usr/bin/env python3
"""Genera las texturas del regalo de avisos (python3 tools/aviso.py)."""
import math, os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/navidad/textures/gui/aviso')
os.makedirs(OUT, exist_ok=True)
EDGE = (70, 4, 12, 255)

def new(w, h):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)

def save(im, name):
    im.save(os.path.join(OUT, name + '.png'))

def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)

def shaded(d, x0, y0, x1, y1, light, mid, dark):
    """Rectangulo con volumen: luz a la izquierda, sombra a la derecha."""
    for x in range(x0, x1):
        t = (x - x0) / max(1, x1 - x0 - 1)
        c = mix(light, mid, t / 0.35) if t < 0.35 else mix(mid, dark, (t - 0.35) / 0.65)
        d.line([(x, y0), (x, y1 - 1)], fill=c)

RED = ((255, 92, 92), (214, 30, 46), (128, 8, 30))
GOLD = ((255, 250, 190), (255, 203, 52), (190, 122, 10))

# cuerpo de la caja, 64x46
im, d = new(64, 46)
shaded(d, 0, 0, 64, 46, *RED)
for y in range(5, 46, 11):                     # puntitos de nieve del papel
    for x in range(6 + (y // 11 % 2) * 6, 64, 13):
        d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=(255, 170, 170, 255))
shaded(d, 25, 0, 39, 46, *GOLD)
d.line([(27, 0), (27, 45)], fill=(255, 255, 225, 255))
for i in range(4):                             # sombra bajo la tapa
    d.line([(1, i), (62, i)], fill=(40, 0, 10, 0))
shade = new(64, 46)
for i in range(6):
    shade[1].line([(0, i), (63, i)], fill=(40, 0, 10, 150 - i * 25))
shaded(d, 25, 0, 39, 4, *GOLD)
im.alpha_composite(shade[0])
d = ImageDraw.Draw(im)
d.rectangle([0, 0, 63, 45], outline=EDGE)
d.line([(1, 44), (62, 44)], fill=(96, 4, 24, 255))
save(im, 'caja')

# tapa, 74x18
im, d = new(74, 18)
shaded(d, 0, 0, 74, 18, (255, 120, 112), (232, 40, 54), (140, 10, 34))
shaded(d, 29, 0, 45, 18, *GOLD)
d.line([(1, 1), (72, 1)], fill=(255, 190, 180, 255))
d.line([(1, 16), (72, 16)], fill=(100, 4, 24, 255))
d.rectangle([0, 0, 73, 17], outline=EDGE)
for x, y in [(0, 0), (73, 0), (0, 17), (73, 17)]:
    im.putpixel((x, y), (0, 0, 0, 0))
save(im, 'tapa')

# lazo, 48x26
im, d = new(48, 26)
brown = (120, 70, 0, 255)
for s in (1, -1):
    def p(x, y): return (24 + s * x - (0 if s > 0 else 1), y)
    d.polygon([p(2, 19), p(9, 3), p(17, 0), p(22, 5), p(22, 14), p(16, 20)], fill=(255, 203, 52, 255), outline=brown)
    d.polygon([p(7, 16), p(11, 7), p(17, 5), p(18, 11), p(14, 16)], fill=(186, 116, 8, 255), outline=brown)
    d.line([p(9, 4), p(16, 2)], fill=(255, 250, 200, 255), width=2)
    d.polygon([p(3, 20), p(11, 21), p(16, 25), p(10, 25), p(9, 23), p(5, 25)], fill=(240, 176, 30, 255), outline=brown)
d.rounded_rectangle([18, 13, 29, 23], 3, fill=(255, 214, 70, 255), outline=brown)
d.line([(21, 15), (25, 15)], fill=(255, 252, 215, 255), width=2)
save(im, 'lazo')

# botita, 18x14 (mira hacia la izquierda, que es hacia donde corre)
im, d = new(18, 14)
d.rounded_rectangle([7, 0, 15, 10], 2, fill=(30, 140, 70, 255), outline=(8, 55, 28, 255))
d.rounded_rectangle([1, 5, 15, 12], 3, fill=(36, 160, 80, 255), outline=(8, 55, 28, 255))
d.rectangle([8, 1, 14, 3], fill=(245, 245, 245, 255))
d.line([(3, 7), (7, 7)], fill=(140, 230, 160, 255))
d.line([(2, 13), (14, 13)], fill=(40, 24, 12, 255))
save(im, 'bota')

# brillo de fondo (blanco, se tiñe en el juego)
N = 128
im = Image.new('RGBA', (N, N))
for y in range(N):
    for x in range(N):
        r = math.hypot(x - 63.5, y - 63.5) / 63.5
        im.putpixel((x, y), (255, 255, 255, int(255 * max(0, 1 - r) ** 1.8)))
save(im, 'brillo')

# rayos de luz
N = 256
im = Image.new('RGBA', (N, N))
for y in range(N):
    for x in range(N):
        dx, dy = x - 127.5, y - 127.5
        r = math.hypot(dx, dy) / 127.5
        a = math.atan2(dy, dx)
        beam = max(0.0, math.cos(a * 12)) ** 3 * 0.85 + max(0.0, math.cos(a * 7 + 1)) ** 8 * 0.5
        im.putpixel((x, y), (255, 255, 255, int(255 * min(1, beam) * max(0, 1 - r) ** 1.1)))
save(im, 'rayos')

# destello en forma de estrella
N = 17
im = Image.new('RGBA', (N, N))
for y in range(N):
    for x in range(N):
        dx, dy = abs(x - 8) / 8, abs(y - 8) / 8
        v = max(0, 1 - (dx ** 0.5 + dy ** 0.5)) * 2.2
        im.putpixel((x, y), (255, 255, 255, int(255 * min(1, v))))
save(im, 'destello')

# hoja de papel (gris claro, se tiñe con el color del aviso), 96x116
im, d = new(96, 116)
d.polygon([(0, 0), (79, 0), (95, 16), (95, 115), (0, 115)], fill=(240, 240, 240, 255))
for y in range(116):                            # degradado suave
    for x in range(96):
        if im.getpixel((x, y))[3]:
            v = int(255 - 34 * (y / 115) - 10 * (x / 95))
            im.putpixel((x, y), (v, v, v, 255))
d = ImageDraw.Draw(im)
d.polygon([(79, 0), (79, 16), (95, 16)], fill=(170, 170, 170, 255), outline=(90, 90, 90, 255))
d.line([(0, 0), (79, 0), (95, 16), (95, 115), (0, 115), (0, 0)], fill=(90, 90, 90, 255), width=2)
d.rectangle([6, 6, 73, 6], fill=(205, 205, 205, 255))
for y in (86, 96, 106):
    d.line([(14, y), (81 if y < 106 else 60, y)], fill=(160, 160, 160, 255), width=2)
save(im, 'hoja')

# iconos 16x16 en fila: malo, anuncio, mision, drop, ciudad, mercader, evento, premios, reglas
W, K = (255, 255, 255, 255), (0, 0, 0, 0)
sheet, _ = new(16 * 9, 16)
def icon(i, paint):
    im, d = new(16, 16)
    paint(d)
    base = new(16, 16)[0]                        # borde oscuro alrededor
    a = im.getchannel('A')
    dark = Image.new('RGBA', (16, 16), (30, 20, 30, 255))
    for ox in (-1, 0, 1):
        for oy in (-1, 0, 1):
            m = Image.new('L', (16, 16)); m.paste(a, (ox, oy))
            base.paste(dark, (0, 0), m)
    base.alpha_composite(im)
    sheet.paste(base, (i * 16, 0))
icon(0, lambda d: (d.polygon([(8, 1), (14, 13), (1, 13)], fill=W), d.rectangle([7, 5, 8, 9], fill=K), d.rectangle([7, 11, 8, 12], fill=K)))
icon(1, lambda d: (d.polygon([(2, 6), (5, 6), (12, 2), (12, 12), (5, 9), (2, 9)], fill=W), d.rectangle([4, 10, 6, 14], fill=W), d.line([(14, 5), (14, 9)], fill=W)))
icon(2, lambda d: (d.rectangle([3, 1, 4, 14], fill=W), d.polygon([(5, 2), (14, 4), (10, 6), (14, 9), (5, 9)], fill=W)))
icon(3, lambda d: (d.rectangle([2, 6, 13, 13], fill=W), d.rectangle([1, 3, 14, 5], fill=W), d.rectangle([7, 3, 8, 13], fill=K), d.line([(4, 1), (7, 2)], fill=W), d.line([(11, 1), (8, 2)], fill=W)))
icon(4, lambda d: (d.polygon([(8, 1), (15, 7), (1, 7)], fill=W), d.rectangle([3, 8, 12, 14], fill=W), d.rectangle([7, 10, 8, 14], fill=K)))
icon(5, lambda d: (d.polygon([(8, 1), (13, 6), (8, 14), (3, 6)], fill=W), d.line([(5, 6), (11, 6)], fill=(170, 170, 170, 255))))
icon(6, lambda d: d.polygon([(8, 0), (10, 5), (15, 6), (11, 9), (13, 15), (8, 11), (3, 15), (5, 9), (1, 6), (6, 5)], fill=W))
icon(7, lambda d: (d.pieslice([3, -4, 12, 9], 0, 180, fill=W), d.arc([1, 2, 5, 7], 90, 270, fill=W), d.arc([10, 2, 14, 7], 270, 90, fill=W), d.rectangle([7, 9, 8, 12], fill=W), d.rectangle([4, 13, 11, 14], fill=W)))
icon(8, lambda d: (d.rectangle([3, 1, 13, 14], fill=W), d.line([(5, 1), (5, 14)], fill=K), d.line([(7, 5), (11, 5)], fill=K), d.line([(7, 8), (11, 8)], fill=K)))
save(sheet, 'iconos')
print('listo')
