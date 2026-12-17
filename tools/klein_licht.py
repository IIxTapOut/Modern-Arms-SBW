"""Licht für die kleine Basis (17.12.): rechnet aus, wo es nachts dunkel ist, und stellt dort Laternen,
Flutlichtmasten und Deckenlampen hin.

Das Licht wird wie in Minecraft gerechnet (Blocklicht, je Block eins weniger, feste Blöcke halten es auf) über die voll
ausgebaute Basis. Draußen kommt dahin, wo es dunkler als DRAUSSEN ist, eine Laterne (Eisenstange mit Laterne) neben
den Weg, auf freien Plätzen ein Flutlichtmast (wie die der Stromversorgung, aber immer an: der Scheinwerfer leuchtet
mit einem unsichtbaren Lichtblock vor sich). Nie auf Wege, Straßen, Fahrzeugplätze, Landeplätze oder vor Türen und Tore.
Drinnen wird dort, wo es dunkler als DRINNEN ist, ein Deckenfeld zur Leuchte (Seelaterne).
"""
from collections import deque

DRAUSSEN = 4          # so hell soll es draußen mindestens sein (Blocklicht an den Füßen)
DRINNEN = 8           # und drinnen
X0, X1, Z0, Z1 = -6, 188, -6, 168
Y0, Y1 = -1, 16

EMIT = {'minecraft:lantern': 15, 'minecraft:sea_lantern': 15, 'minecraft:glowstone': 15, 'minecraft:torch': 14,
        'minecraft:wall_torch': 14, 'minecraft:campfire': 15, 'minecraft:light': 15, 'minecraft:shroomlight': 15,
        'minecraft:redstone_lamp': 0, 'minecraft:end_rod': 14, 'minecraft:jack_o_lantern': 15}
SEE_THROUGH = ('air', 'glass', 'pane', 'bars', 'fence', 'chain', 'slab', 'stairs', 'sign', 'door', 'carpet',
               'leaves', 'torch', 'rail', 'button', 'pressure', '_wall', 'ladder', 'flower', 'fern', 'campfire',
               'water', 'wire', 'banner', 'bed', 'cauldron', 'anvil', 'grindstone', 'stonecutter', 'lectern',
               'chest', 'barrel_x', 'pot', 'head', 'skull', 'candle', 'scaffold', 'sandbag', 'net', 'crop', 'wheat',
               'carrots', 'potatoes', 'beetroots', 'sapling', 'hesco_x', 'sliding_gate', 'siren', 'loudspeaker',
               'floodlight', 'fuel_pump', 'charging')
GROUND_OK = ('minecraft:grass_block', 'minecraft:coarse_dirt', 'minecraft:dirt', 'minecraft:podzol', 'minecraft:smooth_stone')
PLAZA_OK = ('masbw:concrete_plate',)
DOORS = ('door', 'gate')


EXACT_SEE_THROUGH = ('minecraft:lantern', 'minecraft:light', 'minecraft:soul_lantern')


def opaque(name):
    if name is None:
        return False
    n = name.split('[')[0]
    return n not in EXACT_SEE_THROUGH and not any(k in n for k in SEE_THROUGH)


class Welt:
    """Die voll ausgebaute Basis: welcher Block wo steht und welches Stück ihn setzt."""

    def __init__(self, pieces, order):
        self.pieces = pieces
        self.order = order
        self.block = {}
        self.owner = {}
        self.users = {}
        for name in order:
            p = pieces[name]
            for k, (n, props) in p.blocks.items():
                self.block[k] = n
                self.owner[k] = name
                self.users.setdefault(k, set()).add(name)

    def name(self, x, y, z):
        return self.block.get((x, y, z))

    def free(self, x, y, z):
        n = self.block.get((x, y, z))
        return n is None or n == 'minecraft:air' or (not opaque(n) and not self.solid(n))

    @staticmethod
    def solid(n):
        n = n.split('[')[0]
        return n != 'minecraft:light' and not any(k in n for k in ('air', 'carpet', 'pressure', 'sign', 'torch',
                                                                   'button', 'rail', 'flower', 'fern', 'wire'))

    def walkable(self, x, z):
        return self.block.get((x, -1, z)) is not None and self.block.get((x, -1, z)) != 'minecraft:air' \
            and self.free(x, 0, z) and self.free(x, 1, z)

    def roof(self, x, z):
        """Höhe des ersten Blocks über dem Kopf (Dach, Glasdach, Plane; None: unter freiem Himmel)."""
        for y in range(2, Y1):
            n = self.block.get((x, y, z))
            if n not in (None, 'minecraft:air', 'minecraft:light'):
                return y
        return None

    def roof_at(self, x, y, z):
        for h in range(y + 2, y + 12):
            n = self.block.get((x, h, z))
            if n not in (None, 'minecraft:air', 'minecraft:light'):
                return h
        return None

    def set(self, piece, x, y, z, name, props=None):
        self.pieces[piece].set(x, y, z, name, props)
        full = name if ':' in name else 'minecraft:' + name
        self.block[(x, y, z)] = full
        self.owner[(x, y, z)] = piece
        self.users.setdefault((x, y, z), set()).add(piece)


class Licht:
    def __init__(self, w):
        self.w = w
        self.level = {}
        for k, n in w.block.items():
            e = EMIT.get(n.split('[')[0], 0)
            if e:
                self.spread(k, e)

    def spread(self, start, e):
        q = deque([(start, e)])
        if self.level.get(start, 0) >= e:
            return
        self.level[start] = e
        while q:
            (x, y, z), l = q.popleft()
            if l <= 1:
                continue
            for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                k = (x + dx, y + dy, z + dz)
                if not (X0 <= k[0] <= X1 and Y0 <= k[1] <= Y1 and Z0 <= k[2] <= Z1):
                    continue
                if opaque(self.w.block.get(k)):
                    continue
                if self.level.get(k, 0) >= l - 1:
                    continue
                self.level[k] = l - 1
                q.append((k, l - 1))

    def at(self, x, z):
        return self.level.get((x, 0, z), 0)


def light_up(pieces, order, area, keep_out, mast_spots=(), plaza_keep_out=()):
    """Stellt Licht auf. area = (x0, z0, x1, z1) innerhalb des Zauns; keep_out = Rechtecke (x0, z0, x1, z1), in denen
    nichts hingestellt wird (Fahrzeugplätze, Landeplätze, Startbahn, Gang, Geschütze, Masten). Gibt zurück, wie viele
    Laternen, Masten und Deckenlampen dazugekommen sind."""
    w = Welt(pieces, order)
    li = Licht(w)
    ax0, az0, ax1, az1 = area

    def kept_out(x, z, rects=keep_out):
        return any(r[0] <= x <= r[2] and r[1] <= z <= r[3] for r in rects)

    cells = [(x, z) for x in range(ax0, ax1 + 1) for z in range(az0, az1 + 1) if w.walkable(x, z)]
    roofs = {c: w.roof(*c) for c in cells}
    outside = [c for c in cells if roofs[c] is None]
    inside = [c for c in cells if roofs[c] is not None]
    out_set = set(outside)

    # Öffnungen (Tür, Tor: ein Feld unter Dach neben einem Feld draußen) und Türen: davor bleibt frei
    blocked = set()
    for (x, z) in inside:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, z + dz) in out_set:
                for ex in range(-2, 3):
                    for ez in range(-2, 3):
                        blocked.add((x + ex, z + ez))
    for (x, y, z), n in w.block.items():
        if y == 0 and any(k in n for k in DOORS):
            for ex in range(-2, 3):
                for ez in range(-2, 3):
                    blocked.add((x + ex, z + ez))

    def only_mine(piece, x, z, ys):
        return all(w.users.get((x, y, z), {piece}) <= {piece} for y in ys)

    def lamp_ok(x, z):
        if (x, z) not in out_set or (x, z) in blocked or kept_out(x, z):
            return None
        floor = w.name(x, -1, z).split('[')[0]
        piece = w.owner[(x, -1, z)]
        if not only_mine(piece, x, z, range(-1, 8)):
            return None
        for y in range(0, 8):
            if not (w.name(x, y, z) in (None, 'minecraft:air')):
                return None
        open_ = all((x + ex, z + ez) in out_set and not kept_out(x + ex, z + ez)
                    for ex in range(-3, 4) for ez in range(-3, 4))
        # Abstand zu den anderen Laternen und Masten
        for (lx, lz, mast) in posts:
            if max(abs(lx - x), abs(lz - z)) < (11 if mast or open_ else 7):
                return None
        if floor in GROUND_OK:
            return piece, open_
        if floor in PLAZA_OK and open_ and not kept_out(x, z, plaza_keep_out):
            return piece, True
        return None

    lamps = masts = ceil = 0
    posts = [(x, z, False) for (x, y, z), n in w.block.items() if y in (4, 5) and n.startswith('minecraft:lantern')]
    posts += [(x, z, True) for (x, z) in mast_spots]
    # draußen
    skip = set()
    while True:
        dark = [c for c in outside if li.at(*c) < DRAUSSEN and c not in skip]
        if not dark:
            break
        dark.sort(key=lambda c: (li.at(*c), c[1], c[0]))
        t = dark[0]
        dark_set = set(dark)
        best = None
        for r in range(0, 7):
            for x in range(t[0] - r, t[0] + r + 1):
                for z in range(t[1] - r, t[1] + r + 1):
                    if max(abs(x - t[0]), abs(z - t[1])) != r:
                        continue
                    ok = lamp_ok(x, z)
                    if not ok:
                        continue
                    reach = 15 - 4 - DRAUSSEN if not ok[1] else 15 - 1 - DRAUSSEN
                    gain = sum(1 for (cx, cz) in dark_set if abs(cx - x) + abs(cz - z) <= reach)
                    if best is None or gain > best[0]:
                        best = (gain, x, z, ok)
            if best and r >= 2:
                break
        if best is None or best[0] < 10:
            skip.add(t)
            continue
        skip.add(t)                                        # bleibt es dort trotzdem dunkel (Ecke, Mauer), nicht noch eine
        _, x, z, (piece, open_) = best
        if open_:
            # Flutlichtmast: Fuß, Pfosten, Scheinwerfer zur dunkelsten Seite, davor das Licht
            sides = {'east': (1, 0), 'west': (-1, 0), 'south': (0, 1), 'north': (0, -1)}
            face = max(sides, key=lambda f: (sum(1 for (cx, cz) in dark_set
                                                 if 0 < (cx - x) * sides[f][0] + (cz - z) * sides[f][1] <= 10
                                                 and abs((cx - x) * sides[f][1] + (cz - z) * sides[f][0]) <= 6), f))
            dx, dz = sides[face]
            gx, gz = x + 3 * dx, z + 3 * dz
            if (gx, gz) in out_set and w.name(gx, 1, gz) in (None, 'minecraft:air') and only_mine(piece, gx, gz, (1,)):
                w.set(piece, x, 0, z, 'polished_andesite')
                for y in range(1, 6):
                    w.set(piece, x, y, z, 'andesite_wall')
                w.set(piece, x, 6, z, 'masbw:floodlight', {'facing': face, 'lit': 'true'})
                w.set(piece, gx, 1, gz, 'light', {'level': '15', 'waterlogged': 'false'})
                li.spread((gx, 1, gz), 15)
                posts.append((x, z, True))
                masts += 1
                continue
        for y in range(0, 4):
            w.set(piece, x, y, z, 'iron_bars')
        w.set(piece, x, 4, z, 'lantern', {'hanging': 'false', 'waterlogged': 'false'})
        li.spread((x, 4, z), 15)
        posts.append((x, z, False))
        lamps += 1

    # drinnen: Deckenleuchten, auf jedem Stockwerk
    floors = []
    for y in range(0, 12):
        for x in range(ax0, ax1 + 1):
            for z in range(az0, az1 + 1):
                below = w.name(x, y - 1, z)
                if below in (None, 'minecraft:air') or not w.free(x, y, z) or not w.free(x, y + 1, z):
                    continue
                if y > 0 and not opaque(below):
                    continue
                for h in range(y + 2, y + 12):
                    n = w.name(x, h, z)
                    if n not in (None, 'minecraft:air', 'minecraft:light'):
                        floors.append((y, x, z, h))
                        break
    for (y, x, z, h) in sorted(floors):
        if y == 0 and (x, z) in out_set:
            continue
        want = min(DRINNEN, 13 - (h - y))
        if want <= 0 or li.level.get((x, y, z), 0) >= want:
            continue
        if (w.name(x, h, z) or '') != 'minecraft:smooth_stone':
            continue
        if any(w.roof_at(x + dx, y, z + dz) is None for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            continue                                       # nicht im Türsturz
        if any(EMIT.get((w.name(x + ex, h, z + ez) or '').split('[')[0], 0)
               for ex in range(-3, 4) for ez in range(-3, 4)):
            continue                                       # Abstand zu den anderen Leuchten der Decke
        piece = w.owner[(x, h, z)]
        if not only_mine(piece, x, z, (h,)):
            continue
        w.set(piece, x, h, z, 'sea_lantern')
        li.spread((x, h, z), 15)
        ceil += 1
    return lamps, masts, ceil
