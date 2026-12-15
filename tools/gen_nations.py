"""Uniformen der Großmächte aus der Vorlage der eigenen Soldaten (soldier_rifleman.png): Tarnmuster in den Farben der
Armee, Helm statt Haar (Offiziere: Barett), Ärmelabzeichen in der Farbe der Nation. Schreibt
textures/entity/nation_<id>.png und nation_<id>_officer.png. Aufruf: python3 tools/gen_nations.py"""
import os
import random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'masbw', 'textures', 'entity')

# Tarnfarben dunkel bis hell, Helm, Barett, Abzeichen
NATIONS = {
    # Westallianz: Coyote/Multicam, sandfarbener Helm, blaues Abzeichen
    'west': ([(78, 66, 48), (118, 100, 72), (156, 136, 98), (190, 172, 130)], (142, 122, 86), (40, 60, 120), (59, 111, 182)),
    # Ostblock: grünes Flecktarn, dunkelgrüner Helm, rotes Abzeichen
    'east': ([(44, 54, 34), (70, 84, 50), (100, 110, 68), (134, 138, 94)], (64, 76, 50), (120, 30, 30), (176, 58, 46)),
    # Volksrepublik: blaugrünes Digitaltarn, graugrüner Helm, gelbes Abzeichen
    'peoples': ([(42, 58, 62), (66, 88, 84), (94, 114, 98), (128, 138, 116)], (76, 94, 86), (110, 24, 28), (212, 160, 23)),
}


def skin(p):
    r, g, b = p[:3]
    return r > 120 and r - b > 45 and r >= g


def lum(p):
    return 0.3 * p[0] + 0.59 * p[1] + 0.11 * p[2]


def make(nation, officer):
    camo, helmet, beret, patch = NATIONS[nation]
    src = Image.open(os.path.join(TEX, 'soldier_rifleman.png')).convert('RGBA')
    out = src.copy()
    rnd = random.Random(nation + ('o' if officer else ''))
    w, h = src.size
    # Helligkeiten der Kleidung (für die Zuordnung zu den Tarnfarben nach Quantilen)
    cloth = sorted(lum(src.getpixel((x, y))) for y in range(16, 32) for x in range(64)
                   if src.getpixel((x, y))[3] > 0 and not skin(src.getpixel((x, y))) and lum(src.getpixel((x, y))) > 45)
    q = [cloth[int(len(cloth) * f)] for f in (0.25, 0.5, 0.75)]
    for y in range(h):
        for x in range(w):
            p = src.getpixel((x, y))
            if p[3] == 0:
                continue
            if y < 16 and x >= 32:
                # Helmschicht über dem Kopf: Truppe in Helmfarbe (Schattierung aus der Vorlage), Offizier ohne
                if officer:
                    out.putpixel((x, y), (0, 0, 0, 0))
                else:
                    f = lum(p) / 100.0
                    out.putpixel((x, y), tuple(max(0, min(255, int(c * f))) for c in helmet) + (p[3],))
                continue
            if y < 16 and x < 32:
                # Kopf: Haut und Augen bleiben, Haar wird Helm (Offizier: Barett oben, Haar an den Seiten bleibt)
                if skin(p) or lum(p) > 150:
                    continue
                face_row = y % 8
                if officer and face_row > 2 and not (y < 8):
                    continue
                base = beret if officer else helmet
                j = rnd.randint(-8, 8)
                out.putpixel((x, y), tuple(max(0, min(255, c + j)) for c in base) + (255,))
                continue
            if y < 16:
                continue
            l = lum(p)
            # Abzeichen: die kräftig gefärbten Pixel am Ärmel (in der Vorlage die Flagge)
            r, g, b = p[:3]
            if max(r, g, b) - min(r, g, b) > 90:
                out.putpixel((x, y), patch + (255,))
                continue
            if l <= 45:
                # Ausrüstung, Stiefel, Gürtel: dunkel, leicht in Richtung der dunkelsten Tarnfarbe
                d = camo[0]
                out.putpixel((x, y), tuple(int(c * 0.45 + dc * 0.25) for c, dc in zip(p[:3], d)) + (255,))
                continue
            i = 0 if l < q[0] else 1 if l < q[1] else 2 if l < q[2] else 3
            c = camo[i]
            j = rnd.randint(-5, 5)
            out.putpixel((x, y), tuple(max(0, min(255, v + j)) for v in c) + (255,))
    name = 'nation_%s%s.png' % (nation, '_officer' if officer else '')
    out.save(os.path.join(TEX, name))
    return name


if __name__ == '__main__':
    for n in NATIONS:
        for o in (False, True):
            print(make(n, o))
