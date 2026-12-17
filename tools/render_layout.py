"""Draufsicht der voll ausgebauten Basis aus plan.json und den Gebäudestücken (data/masbw/fob).

Jede Spalte zeigt den obersten Block, eingefärbt mit der mittleren Farbe seiner Textur (Minecraft, Modern Arms SBW,
SBW) und nach Höhe schattiert. Darüber: Namen der Gebäude, die Fahrzeugplätze mit ihrer Größe, die Geschütze der
Verteidigung und das Silo. Ein zweites Bild zeigt die Reichweiten der Geschütze um die Basis.

    python3 tools/render_layout.py <client-extra.jar> <sbw.jar> <ausgabeordner>
"""
import gzip
import io
import json
import math
import os
import re
import sys
import zipfile

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
FOB = os.path.join(ROOT, 'data', 'masbw', os.environ.get('FOB_DIR', 'fob'))
LANG = json.load(open(os.path.join(ROOT, 'assets', 'masbw', 'lang', 'de_de.json'), encoding='utf-8'))

MC_JAR, SBW_JAR, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
mc = zipfile.ZipFile(MC_JAR)
sbw = zipfile.ZipFile(SBW_JAR)

FALLBACK = {'water': (63, 118, 228), 'lava': (207, 92, 20), 'grass_block': (110, 160, 70), 'air': None}
_cache = {}


def tex_colour(ns, name):
    """Mittlere Farbe der Textur eines Blocks (Oberseite, wenn es eine gibt)."""
    key = ns + ':' + name
    if key in _cache:
        return _cache[key]
    base = re.sub(r'_(stairs|slab|wall|fence_gate|fence|pressure_plate|button|trapdoor|door|pane|carpet)$', '', name)
    cands = []
    for n in (name, base, base + 's', base.replace('_brick', '_bricks'), base.replace('waxed_', '')):
        cands += [n + '_top', n, n + '_side', n + '_front', n + '_0']
    col = None
    for n in cands:
        for z, path in ((mc, f'assets/minecraft/textures/block/{n}.png'),
                        (sbw, f'assets/superbwarfare/textures/block/{n}.png')):
            if ns == 'masbw':
                p = os.path.join(ROOT, 'assets', 'masbw', 'textures', 'block', n + '.png')
                if os.path.exists(p):
                    col = avg(Image.open(p))
                    break
            if ns == 'superbwarfare' and z is mc:
                continue
            if ns == 'minecraft' and z is sbw:
                continue
            try:
                col = avg(Image.open(io.BytesIO(z.read(path))))
                break
            except KeyError:
                pass
        if col:
            break
    if col is None:
        col = FALLBACK.get(name, (150, 150, 150))
    if name == 'grass_block':
        col = (104, 150, 64)
    if 'leaves' in name or name in ('short_grass', 'tall_grass', 'fern', 'vine'):
        col = (70, 120, 45)
    _cache[key] = col
    return col


def avg(img):
    img = img.convert('RGBA').crop((0, 0, img.width, min(img.height, img.width)))
    px = [p for p in img.get_flattened_data() if p[3] > 40] if hasattr(img, 'get_flattened_data') else [p for p in img.getdata() if p[3] > 40]
    if not px:
        return None
    n = len(px)
    return tuple(sum(p[i] for p in px) // n for i in range(3))


SKIP = re.compile(r'^(air|light|barrier|structure_void|cave_air|short_grass|tall_grass|torch|wall_torch|lantern|'
                  r'.*_sign|.*_wall_sign|.*_button|tripwire.*|rail|redstone_wire|lever|.*_carpet|chain|iron_bars|'
                  r'lightning_rod|flower_pot|.*_banner|.*_wall_banner|candle.*)$')

plan = json.load(open(os.path.join(FOB, 'plan.json')))
W0, D0 = plan['size']
OFF = 16                                # Rand vor dem Plan: Vorfeld und Flanken (negative Planfelder)
W, D = W0 + 2 * OFF, D0 + OFF


def load(piece):
    d = json.load(gzip.open(os.path.join(FOB, piece + '.json.gz')))
    pal = d['palette']
    b = d['blocks']
    return [(b[i], b[i + 1], b[i + 2], pal[b[i + 3]]) for i in range(0, len(b), 4)]


# all pieces of a fully built base, in the order they would be built (later ones replace earlier blocks)
order = []
for st in plan['stages']['found']:
    order.append(st)
for b in plan['buildings']:
    for e in plan['stages'].get(b['id'], []):
        order.append(e.split('@')[0])
world = {}
bbox = {}
for piece in order:
    if not os.path.exists(os.path.join(FOB, piece + '.json.gz')):
        continue
    xs, zs = [], []
    for x, y, z, st in load(piece):
        world[(x, y, z)] = st
        if y >= 0 and not st.startswith('minecraft:air'):
            xs.append(x)
            zs.append(z)
    if xs:
        bbox[piece] = (min(xs), min(zs), max(xs), max(zs))

top = {}
for (x, y, z), st in world.items():
    name = st.split('[')[0]
    ns, n = name.split(':') if ':' in name else ('minecraft', name)
    if SKIP.match(n):
        continue
    if (x, z) not in top or y > top[(x, z)][0]:
        top[(x, z)] = (y, ns, n)

S = 4                                   # Pixel je Block
MX, MZ = 30, 70                         # Rand für Titel und Legende
img = Image.new('RGB', (W * S + 2 * MX + 330, D * S + MZ + 40), (34, 38, 32))
dr = ImageDraw.Draw(img)
try:
    F = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 13)
    FB = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 14)
    FT = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 22)
    FS = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 11)
except OSError:
    F = FB = FT = FS = ImageFont.load_default()


def px(x, z):
    return MX + (x + OFF) * S, MZ + (z + OFF) * S


for (x, z), (y, ns, n) in top.items():
    if not (-OFF <= x < W - OFF and -OFF <= z < D - OFF):
        continue
    c = tex_colour(ns, n)
    if c is None:
        continue
    k = max(0.65, min(1.35, 1 + y * 0.035))
    c = tuple(max(0, min(255, int(v * k))) for v in c)
    a, b = px(x, z)
    dr.rectangle([a, b, a + S - 1, b + S - 1], fill=c)


def label(text, cx, cz, font=F, fill=(255, 255, 255)):
    x, y = px(cx, cz)
    w = dr.textlength(text, font=font)
    dr.rectangle([x - w / 2 - 3, y - 9, x + w / 2 + 3, y + 8], fill=(0, 0, 0, 150))
    dr.text((x - w / 2, y - 8), text, font=font, fill=fill)


# vehicle spots: outlines in the colour of their kind
KIND = {0: ((255, 200, 60), 'Abstellplatz'), 1: ((90, 200, 255), 'Hallenbucht'), 2: ((255, 120, 220), 'Landeplatz'),
        3: ((160, 255, 120), 'Hangar'), 4: ((255, 160, 80), 'Große Fläche'), 5: ((200, 170, 255), 'Fahrzeugpark')}
seen = set()
for stage in ('motor_pool_2', 'motor_pool_1', 'vehicle_park_1', 'helipads_1', 'airfield_2'):
    for s in plan['spots'].get(stage, []):
        key = tuple(s[:4])
        if key in seen:
            continue
        seen.add(key)
        x0, z0, x1, z1 = s[:4]
        col = KIND[s[7]][0]
        a, b = px(x0, z0)
        c, d = px(x1 + 1, z1 + 1)
        dr.rectangle([a, b, c - 1, d - 1], outline=col, width=2)

# buildings: names
NAMES = {'hq_1': 'Gefechtsstand', 'core_ecp': 'Haupttor'}
for b in plan['buildings']:
    pieces = plan['stages'].get(b['id'], [])
    if not pieces or b['id'].endswith('_2') or b['id'].startswith('defense'):
        continue
    bb = bbox.get(pieces[0].split('@')[0])
    if not bb:
        continue
    NAMES[pieces[0].split('@')[0]] = LANG.get('fob.masbw.building.' + b['name'], b['name'])
# where a label goes when the piece's outline does not tell (the east annex: three buildings share its ground)
AT = {'range_1': (222, 14), 'refinery_1': (238, 44), 'factory_1': (174, 68), 'power_1': (110, 80),
      'ammo_1': (48, 64), 'depot_1': (76, 50), 'silo_1': (275, 30)}
for piece, name in NAMES.items():
    if piece in AT:
        label(name, *AT[piece], FB)
    elif piece in bbox:
        x0, z0, x1, z1 = bbox[piece]
        label(name, (x0 + x1) / 2, (z0 + z1) / 2, FB)

# defences
ROLE = {'defense_mg': ((255, 70, 70), 'MG-Nest / Stellung', 60), 'defense_cram': ((255, 230, 40), 'HPJ-11', 256),
        'defense_sam': ((255, 230, 40), 'HPJ-11', 256), 'defense_at': ((180, 90, 255), 'Kornet (Torbunker)', 160)}
for df in plan['defenses']:
    col, name, rng = ROLE[df['type']]
    x, _, z = df['pos']
    a, b = px(x + 0.5, z + 0.5)
    dr.ellipse([a - 7, b - 7, a + 7, b + 7], fill=col, outline=(0, 0, 0), width=2)

title = 'Modern Arms SBW – Basis, voll ausgebaut (Draufsicht, 1 Block = %d px)' % S
dr.text((MX, 18), title, font=FT, fill=(240, 240, 220))
dr.text((MX, 46), 'Haupttor oben Mitte, Flugfeld unten, Ostbereich rechts (Schießstand, Raffinerie, Munitionsfabrik, Silo)',
        font=F, fill=(200, 200, 190))

# legend
lx, ly = MX + W * S + 30, MZ
dr.text((lx, ly), 'Fahrzeugplätze', font=FB, fill=(255, 255, 255))
ly += 22
for k, (col, name) in KIND.items():
    dr.rectangle([lx, ly + 2, lx + 18, ly + 14], outline=col, width=2)
    dr.text((lx + 26, ly), name, font=F, fill=(230, 230, 230))
    ly += 20
sizes = ['Hallenbucht 14 x 9, 5,9 hoch', 'Fahrzeugpark 14 x 6, 5,8 hoch', 'Abstellplatz 24 lang (FH-77)',
         'Landeplätze 15 x 16 und 15 x 22, Rotor +4 je Seite', 'Hangar 24 x 32, 9 hoch',
         'Große Fläche 51 x 32, B-52-Fläche 66 x 52']
for t in sizes:
    dr.text((lx + 4, ly), t, font=FS, fill=(190, 190, 180))
    ly += 16
ly += 14
dr.text((lx, ly), 'Verteidigung (SBW)', font=FB, fill=(255, 255, 255))
ly += 22
for (col, name, rng) in ({v[1]: v for v in ROLE.values()}).values():
    dr.ellipse([lx + 2, ly + 2, lx + 16, ly + 16], fill=col, outline=(0, 0, 0), width=2)
    dr.text((lx + 26, ly + 1), '%s  (%d Blöcke)' % (name, rng), font=F, fill=(230, 230, 230))
    ly += 22
ly += 14
dr.text((lx, ly), 'Unter jedem Platz liegt eine', font=FS, fill=(190, 190, 180))
dr.text((lx, ly + 15), 'SBW-Ladestation im Boden.', font=FS, fill=(190, 190, 180))
os.makedirs(OUT, exist_ok=True)
img.save(os.path.join(OUT, 'basis_layout.png'))

# ---------------------------------------------------------------- coverage
R = 300                                  # blocks round the base shown
S2 = 1.6
cw, ch = int((W + 2 * R) * S2), int((D + 2 * R) * S2)
cov = Image.new('RGB', (cw + 330, ch + 70), (28, 32, 28))
small = img.crop((MX, MZ, MX + W * S, MZ + D * S)).resize((int(W * S2), int(D * S2)))
cov.paste(small, (int(R * S2), 60 + int(R * S2)))
over = Image.new('RGBA', cov.size, (0, 0, 0, 0))
od = ImageDraw.Draw(over)
for df in plan['defenses']:
    col, name, rng = ROLE[df['type']]
    x, _, z = df['pos']
    cx, cz = (x + OFF + R) * S2, 60 + (z + OFF + R) * S2
    r = rng * S2
    big = rng > 200
    od.ellipse([cx - r, cz - r, cx + r, cz + r], fill=col + ((6,) if big else (22,)), outline=col + ((110,) if big else (170,)),
               width=3 if big else 2)
    od.ellipse([cx - 4, cz - 4, cx + 4, cz + 4], fill=col + (255,))
cov = Image.alpha_composite(cov.convert('RGBA'), over).convert('RGB')
cd = ImageDraw.Draw(cov)
cd.text((20, 16), 'Reichweite der Geschütze um die Basis (300 Blöcke Umgebung)', font=FT, fill=(240, 240, 220))
lx, ly = cw + 20, 80
for (col, name, rng) in ({v[1]: v for v in ROLE.values()}).values():
    cd.ellipse([lx, ly, lx + 16, ly + 16], fill=col)
    cd.text((lx + 26, ly), '%s: %d Blöcke' % (name, rng), font=F, fill=(230, 230, 230))
    ly += 26
for t in ['MG-Stellung: ein MG-Schütze,', '  gegen Söldner und Monster', 'HPJ-11: Granaten, Raketen,', '  Hubschrauber, Fahrzeuge',
          'Panzerabwehr: gelenkte Flug-', '  körper gegen Fahrzeuge', '', 'HPJ-11 und Panzerabwehr zielen', 'selbst, sobald ein Gegner in', 'Sicht ist.']:
    cd.text((lx, ly), t, font=FS, fill=(190, 190, 180))
    ly += 16
# a scale bar of 100 blocks
cd.line([20, ch + 50, 20 + 100 * S2, ch + 50], fill=(230, 230, 230), width=3)
cd.text((24 + 100 * S2, ch + 42), '100 Blöcke', font=F, fill=(230, 230, 230))
cov.save(os.path.join(OUT, 'basis_reichweiten.png'))
print('ok', len(top), 'columns')
