"""Die kleine Basis (Grundriss "klein"): kompakt, alles Wichtige, ohne Silo, Schießstand, Raffinerie und Fabrik.

Aufbau (Plan-Koordinaten wie bei der großen Basis: x quer, z vom Tor nach hinten):

* vor dem Haupttor quer die Startbahn (177 x 15), von ihr eine Rollstraße zum Tor;
* das Haupttor 27 breit (ein Schiebetor), dahinter der Mittelgang bis zur Unterkunft;
* links und rechts am Mittelgang je ein Hangar (Öffnung zum Gang), links die Fahrzeughalle (3, mit Stufe 2 fünf
  Hallen, Tore zum Gang), rechts Gefechtsstand, Hubschrauberlandeplätze und Sanitätsstation;
* hinten quer die Unterkunft (Rekrutierung), hinten links der Versorgungshof (Lager, Werkstatt, Munition, Strom, Tankstelle);
* ein Zaun rundum mit Stacheldraht und HESCO, an jeder Ecke ein Bunker mit MG, zwei Wachtürme am Tor, die
  Torwache draußen vor dem Tor; Nahbereichsschutz (1 HPJ-11) und Flugabwehr (1 HPJ-11) als Ausbau.

Die Gebäude stammen aus gen_fob.py (dort gebaut, hier gedreht und verschoben). Ausgabe: data/masbw/fob_klein/.
"""
import gzip
import json
import os

import gen_fob as g
from gen_fob import Piece, M, ASPHALT, PAVE, PLATE, CONC, CONC_D, FLOOR, HESCO, SANDBAGS, WIRE, CHAIN, CHAIN_TOP, \
    POST, OLIVE, OLIVE_SLAB

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, '..', 'src', 'main', 'resources', 'data', 'masbw', 'fob_klein')

GX = 88                                  # Mitte von Tor und Mittelgang
GATE = (75, 101)                         # lichte Weite des Haupttors (27)
AISLE = (75, 101)                        # der Mittelgang
MOTOR_FRONT = (70, 125)                  # z-Bereich der Fahrzeughalle am Gang (die Buchten öffnen sich zum Gang)
FENCE = {'x0': 24, 'x1': 152, 'z0': 34, 'z1': 154}
RUNWAY = (0, 6, 176, 20)                 # x0, z0, x1, z1 (inklusive): 177 x 15
STAND = 27                               # hier steht der Spieler beim Vermessen (vor dem Tor, hinter der Bahn)
CORE = (-4, 1, 181, 160)                 # eingeebnet beim Gründen (Ende exklusiv)
BLEND = 15
HANGAR_W = (42, 74, 42, 67)              # x0, x1, z0, z1 der beiden Hangars (Öffnung zum Gang)
HANGAR_E = (102, 134, 42, 67)
YARD = (30, 127, 58, 149)                # Versorgungshof
CORNERS = [(FENCE['x0'], FENCE['z0'], -1, -1), (FENCE['x1'], FENCE['z0'], 1, -1),
           (FENCE['x0'], FENCE['z1'], -1, 1), (FENCE['x1'], FENCE['z1'], 1, 1)]
TOWERS = [((68, 36), 'south'), ((104, 36), 'south')]
ECP_BOOTH = (104, 26)                    # x0, z0 der Torwache draußen rechts vor dem Tor (4 x 4)
CRAM_SITE = (27, 41, 37, 51)             # vorn links hinter dem Zaun
SAM_SITE = (138, 136, 148, 146)          # hinten rechts
TOWER_H = 4                              # Geschütztürme der HPJ-11: das Geschütz steht 4 Blöcke über dem Boden
ARC = 110                                # Feuersektor der Eckbunker: so weit links und rechts der Diagonale nach außen

FACING_V = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
V_FACING = {v: k for k, v in FACING_V.items()}


# ------------------------------------------------------------------ drehen und verschieben
class T:
    """Eine Lage: k Vierteldrehungen im Uhrzeigersinn (von oben: Nord -> Ost), dann um (dx, dz) verschoben."""

    def __init__(self, k, dx, dz):
        self.k, self.dx, self.dz = k % 4, dx, dz

    def rot(self, x, z):
        for _ in range(self.k):
            x, z = -z, x
        return x, z

    def pt(self, x, z):
        x, z = self.rot(x, z)
        return x + self.dx, z + self.dz

    def vec(self, dx, dz):
        return self.rot(dx, dz)

    def rect(self, x0, z0, x1, z1):
        a, b = self.pt(x0, z0), self.pt(x1, z1)
        return [min(a[0], b[0]), min(a[1], b[1]), max(a[0], b[0]), max(a[1], b[1])]

    def facing(self, f):
        return V_FACING[self.vec(*FACING_V[f])]

    def props(self, props):
        pr = dict(props)
        if pr.get('facing') in FACING_V:
            pr['facing'] = self.facing(pr['facing'])
        if 'axis' in pr and pr['axis'] in ('x', 'z') and self.k % 2 == 1:
            pr['axis'] = 'z' if pr['axis'] == 'x' else 'x'
        if 'rotation' in pr:
            pr['rotation'] = str((int(pr['rotation']) + 4 * self.k) % 16)
        sides = [d for d in FACING_V if d in pr]
        if sides:
            old = {d: pr[d] for d in sides}
            for d in sides:
                del pr[d]
            for d, v in old.items():
                pr[self.facing(d)] = v
        return pr

    def spot(self, s):
        """Ein Fahrzeugplatz [x0, z0, x1, z1, dx, dz, Höhe, Art]."""
        r = self.rect(*s[:4])
        nx, nz = self.vec(s[4], s[5])
        return r + [nx, nz] + list(s[6:])


def place(dst, src, t, box=None):
    """Kopiert die Blöcke von src (nur die in box = x0, z0, x1, z1 inklusive) in der Lage t nach dst."""
    for (x, y, z), (name, props) in src.blocks.items():
        if box and not (box[0] <= x <= box[2] and box[1] <= z <= box[3]):
            continue
        nx, nz = t.pt(x, z)
        dst.set(nx, y, nz, name, t.props(props), src.nbt.get((x, y, z)))


def find(p, pred):
    return [(k, v) for k, v in sorted(p.blocks.items()) if pred(v[0], v[1])]


# ------------------------------------------------------------------ die Lagen der übernommenen Gebäude
# Hangar: in gen_fob.hangar() auf x 0..25, z 0..32 gebaut, Öffnung nach +z
T_HANGAR_W = T(3, 42, 67)                # Öffnung nach Osten (+x) -> x 42..74, z 42..67
T_HANGAR_E = T(1, 134, 42)               # Öffnung nach Westen -> x 102..134, z 42..67
# Fahrzeughalle (Halle mit Vorplatz x 37..89, z 14..32, Tore nach +z) -> Tore nach Osten, x 56..74, z 72..124
MOTOR_BOX = (37, 14, 89, 32)
T_MOTOR = T(3, 42, 161)
# Unterkunft (x 102..152, z 15..32, Eingang +z) -> Eingang nach vorn (-z), x 63..113, z 134..151
BARRACKS_BOX = (102, 15, 152, 32)
T_BARRACKS = T(2, 215, 166)
# Gefechtsstand (x 100..124, z 41..57, Tür nach Westen) -> x 103..127, z 71..87, Tür zum Gang
HQ_BOX = (99, 40, 125, 58)
T_HQ = T(0, 3, 30)
# Hubschrauberlandeplätze (x 129..152, z 40..78) -> x 104..127, z 90..128
HELI_BOX = (129, 40, 152, 78)
T_HELI = T(0, -25, 50)
# Sanitätsstation (x 99..129, z 61..70) -> längs, x 140..149, z 71..101
MED_BOX = (99, 61, 129, 70)
T_MED = T(1, 210, -28)


def hangar_piece(n):
    p = Piece('tmp_hangar', 11)
    g.hangar(p, 0, 0, 25, 32, n)
    return p


def charging(p, spots):
    for s in spots:
        x0, z0, x1, z1 = s[:4]
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        along_x = (x1 - x0) > (z1 - z0)
        n = max(1, round(max(x1 - x0, z1 - z0) / 14))
        for i in range(n):
            f = (i + 0.5) / n
            x = round(x0 + (x1 - x0) * f) if along_x else cx
            z = round(z0 + (z1 - z0) * f) if not along_x else cz
            p.set(x, -1, z, 'superbwarfare:charging_station', {'facing': 'north'})


# ------------------------------------------------------------------ Fahrzeugplätze
def spots():
    s = {}
    hall = [[38 + 1 + 10 * i, 16, 38 + 9 + 10 * i, 29, 0, 1, 59, 1] for i in range(5)]
    s['motor_pool_1'] = [T_MOTOR.spot(x) for x in hall[:3]]
    s['motor_pool_2'] = [T_MOTOR.spot(x) for x in hall]
    hs = [1, 1, 24, 32, 0, 1, g.HANGAR_H * 10, 3]
    s['airfield_1'] = [T_HANGAR_W.spot(hs), T_HANGAR_E.spot(hs)]
    s['helipads_1'] = [T_HELI.spot([a, b, c, d, 0, 1, 0, 2]) for (a, b, c, d) in g.HELIPADS]
    return s


# ------------------------------------------------------------------ Boden, Zaun, Verteidigung (Gründung)
def ground():
    """Startbahn mit Markierungen, Rollstraße zum Tor, der Mittelgang in Asphalt bis zum Platz vor der Unterkunft,
    Plattenwege rundum innen am Zaun und zu den Gebäuden, Laternen am Gang."""
    p = Piece('k_ground', 3)
    x0, z0, x1, z1 = RUNWAY
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            p.set(x, -1, z, ASPHALT)
        p.set(x, -1, z0 - 1, PAVE)
        p.set(x, -1, z1 + 1, PAVE)
    mz = (z0 + z1) // 2
    for x in range(x0 + 12, x1 - 12, 6):                  # Mittellinie gestrichelt
        for k in range(3):
            p.set(x + k, -1, mz, 'white_concrete')
    for xe in (x0 + 2, x1 - 6):                            # Schwellen an beiden Enden
        for z in range(z0 + 1, z1, 2):
            for k in range(4):
                p.set(xe + k, -1, z, 'white_concrete')
    for x in range(x0, x1 + 1, 12):                        # Randfeuer
        p.set(x, -1, z0, 'sea_lantern')
        p.set(x, -1, z1, 'sea_lantern')
    # Rollstraße von der Bahn zum Tor, der Mittelgang bis zum Platz vor der Unterkunft
    for z in range(z1 + 2, 134):
        for x in range(AISLE[0], AISLE[1] + 1):
            p.set(x, -1, z, ASPHALT)
        if z > z1 + 1:
            p.set(AISLE[0] - 1, -1, z, PAVE)
            p.set(AISLE[1] + 1, -1, z, PAVE)
    for z in range(z1 + 3, 126, 4):
        p.set(GX, -1, z, 'yellow_concrete')
        p.set(GX, -1, z + 1, 'yellow_concrete')
    # Platz vor der Unterkunft, quer
    for x in range(59, 118):
        for z in range(126, 134):
            if p.get(x, -1, z) is None:
                p.set(x, -1, z, PLATE)
    # Streife innen am Zaun
    f = FENCE
    for z in range(f['z0'] + 4, f['z1'] - 3):
        for x in (f['x0'] + 1, f['x0'] + 2, f['x1'] - 2, f['x1'] - 1):
            p.set(x, -1, z, PLATE)
    for x in range(f['x0'] + 1, f['x1']):
        if p.get(x, -1, f['z1'] - 2) is None:
            p.set(x, -1, f['z1'] - 2, PLATE)
            p.set(x, -1, f['z1'] - 1, PLATE)
    # Laternen am Gang
    for z in range(40, 124, 8):
        for x in (AISLE[0] - 1, AISLE[1] + 1):
            if p.get(x, 0, z) is None and not (HANGAR_W[2] <= z <= HANGAR_W[3] + 1) \
                    and not (x < GX and MOTOR_FRONT[0] <= z <= MOTOR_FRONT[1]):   # nicht vor die Hangar- und Hallentore
                for y in range(0, 5):
                    p.set(x, y, z, 'iron_bars')
                p.set(x, 5, z, 'lantern')
    for (x, z) in kitchen_paths():
        p.set(x, -1, z, PAVE)
    # was sonst frei bleibt, wird Rasen (sonst bleibt der Waldboden fleckig liegen)
    for x in range(f['x0'] + 1, f['x1']):
        for z in range(f['z0'] + 1, f['z1']):
            if p.get(x, -1, z) is None:
                p.set(x, -1, z, 'grass_block', {'snowy': 'false'})
    # Wege vom Gang zur Sanität und zum Versorgungshof
    for x in range(128, 140):
        for z in (84, 85):
            p.set(x, -1, z, PAVE)
    for x in range(59, 75):
        for z in (126, 127):
            p.set(x, -1, z, PLATE)
    return p


def corner_bunker(p, cx, cz, ox, oz):
    """Eckbunker 7 x 7 aus Beton: Schießscharten an den beiden Außenseiten (nach vorn und zu den Seiten), Tür nach
    innen, ein Sandsackring auf dem Dach. Der MG-Schütze steht in der Mitte und schießt nie in die Basis."""
    H = 3
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            for y in range(0, H + 3):
                p.set(x, y, z, 'air')
            p.set(x, -1, z, CONC_D)
            wall = abs(x - cx) == 3 or abs(z - cz) == 3
            for y in range(0, H):
                if wall:
                    p.set(x, y, z, CONC_D if y == 0 else CONC)
            p.set(x, H, z, CONC_D)
            if wall:
                p.set(x, H + 1, z, SANDBAGS)
    # Scharten: die ganze Außenseite in Augenhöhe offen, die Ecke zu
    for k in range(-2, 3):
        p.set(cx + 3 * ox, 1, cz + k, 'air')
        p.set(cx + k, 1, cz + 3 * oz, 'air')
    # Tür nach innen (in der Wand zur Basis hin, auf der Seite innerhalb des Zauns)
    steel_x, steel_z = cx - 2 * ox, cz - 3 * oz
    g.steel_door(p, steel_x, steel_z, V_FACING[(0, -oz)])
    p.set(cx, H - 1, cz, 'lantern', {'hanging': 'true'})
    p.set(cx - ox, 0, cz - oz, M('ammo_crate'), {'facing': V_FACING[(0, oz)]})


def mg_nest(p, cx, cz, ox, oz):
    g.mg_nest(p, cx, cz, ox, oz)


FRONT_NESTS = [(48, 28), (128, 28)]


def defenses_list():
    """Die Stellungen: die vier Eckbunker und zwei MG-Nester vorn (von Anfang an), C-RAM und Flugabwehr als Ausbau."""
    out = []
    for i, (cx, cz, ox, oz) in enumerate(CORNERS):
        out.append({'id': 'eck%d' % (i + 1), 'stage': 'defense_mg_1', 'type': 'defense_mg',
                    'pos': [cx, 0, cz], 'out': [ox, oz], 'arc': ARC})
    for i, (cx, cz) in enumerate(FRONT_NESTS):
        out.append({'id': 'mg%d' % (i + 1), 'stage': 'defense_mg_1', 'type': 'defense_mg',
                    'pos': [cx, 0, cz], 'out': [0, -1], 'arc': ARC})
    x0, z0, x1, z1 = CRAM_SITE
    out.append({'id': 'cram1', 'stage': 'defense_cram_1', 'type': 'defense_cram',
                'pos': [(x0 + x1) // 2, TOWER_H, (z0 + z1) // 2], 'out': [0, -1]})
    x0, z0, x1, z1 = SAM_SITE
    out.append({'id': 'sam1', 'stage': 'defense_sam_1', 'type': 'defense_sam',
                'pos': [(x0 + x1) // 2, TOWER_H, (z0 + z1) // 2], 'out': [0, 1]})
    return out


def perimeter():
    """Stacheldraht (zwei Rollen), der Maschendrahtzaun mit Überhang, HESCO hinter dem vorderen Zaun, das Schiebetor,
    die vier Eckbunker, zwei Wachtürme am Tor, zwei MG-Nester vorn, die Torwache draußen."""
    p = Piece('k_perimeter', 4)
    f = FENCE
    xa, xb, za, zb = f['x0'], f['x1'], f['z0'], f['z1']
    in_bunker = lambda x, z: any(abs(x - cx) <= 4 and abs(z - cz) <= 4 for (cx, cz, _, _) in CORNERS)
    gate = range(GATE[0] - 1, GATE[1] + 2)
    for x in range(xa - 3, xb + 4):
        for z in (za - 3, za - 2, zb + 2, zb + 3):
            if (z > zb or x not in gate) and not in_bunker(x, z) and not (z < za and ECP_BOOTH[0] - 1 <= x <= ECP_BOOTH[0] + 5):
                p.set(x, 0, z, WIRE)
    for z in range(za - 3, zb + 4):
        for x in (xa - 3, xa - 2, xb + 2, xb + 3):
            if not in_bunker(x, z):
                p.set(x, 0, z, WIRE)

    def fence_at(x, z):
        p.set(x, 0, z, CHAIN)
        p.set(x, 1, z, CHAIN)
        p.set(x, 2, z, CHAIN_TOP)
    for x in range(xa, xb + 1):
        if not (GATE[0] - 1 <= x <= GATE[1] + 1):
            fence_at(x, za)
        fence_at(x, zb)
    for z in range(za, zb + 1):
        fence_at(xa, z)
        fence_at(xb, z)
    # das Haupttor: ein Schiebetor, das aus dem rechten Pfosten über die ganze Breite läuft (offen)
    g.sliding_gate(p, GATE[1] + 1, za, 'west', 'true', posts=(GATE[0] - 1,))
    for x in range(GATE[0], GATE[1] + 1):
        for y in range(0, 4):
            p.set(x, y, za, 'air')
    # HESCO hinter dem vorderen Zaun
    for x in range(xa + 5, xb - 4):
        if not (GATE[0] - 8 <= x <= GATE[1] + 8):
            p.set(x, 0, za + 1, HESCO)
            p.set(x, 1, za + 1, HESCO)
    for (x, z), side in TOWERS:
        g.guard_tower(p, x, z, side)
    for (cx, cz, ox, oz) in CORNERS:
        corner_bunker(p, cx, cz, ox, oz)
    for (cx, cz) in FRONT_NESTS:
        mg_nest(p, cx, cz, 0, -1)
    # die Torwache draußen rechts vor dem Tor: Betonhäuschen, Sandsäcke zur Straße, Schilder
    bx0, bz0 = ECP_BOOTH
    g.concrete_building(p, bx0, bz0, bx0 + 3, bz0 + 3, 3)
    for z in (bz0 + 1, bz0 + 2):
        p.set(bx0, 1, z, 'glass_pane')
    p.set(bx0 + 1, 1, bz0, 'glass_pane')
    p.set(bx0 + 2, 1, bz0, 'glass_pane')
    g.steel_door(p, bx0 + 3, bz0 + 2, 'east')
    p.set(bx0 + 1, 0, bz0 + 1, 'spruce_stairs', {'facing': 'east'})
    p.set(bx0 + 1, 2, bz0 + 2, 'lantern', {'hanging': 'true'})
    for z in range(bz0 - 1, bz0 + 5):
        p.set(bx0 - 1, 0, z, SANDBAGS)
    for x, txt in ((GATE[0] - 3, ['HALT', 'STOP']), (GATE[1] + 7, ['Ausweis', 'zeigen'])):
        p.set(x, 0, za - 5, 'spruce_sign', {'rotation': '8'}, g.sign_nbt(txt, 'red'))
    g.sign_wall(p, GATE[0] - 2, 1, za - 1, 'north', ['VORPOSTEN', '', 'Haupttor'])
    return p


def hq_piece():
    p = Piece('k_hq', 12)
    place(p, g.hq(), T_HQ, HQ_BOX)
    return p


def barracks_piece(level):
    p = Piece('barracks_%d' % level if level > 1 else 'k_barracks', 13)
    place(p, g.barracks(level), T_BARRACKS, BARRACKS_BOX)
    return p


# ------------------------------------------------------------------ Ausbauten
def airfield():
    """Die beiden Hangars am Gang, je mit Terminal; Ladesäulen im Boden."""
    p = Piece('airfield_1', 21)
    place(p, hangar_piece(1), T_HANGAR_W)
    place(p, hangar_piece(2), T_HANGAR_E)
    charging(p, spots()['airfield_1'])
    return p


def motor(level):
    p = Piece('motor_pool_%d' % level, 31)
    place(p, g.motor_pool(level), T_MOTOR, MOTOR_BOX)
    charging(p, spots()['motor_pool_%d' % level])
    return p


def heli():
    p = Piece('helipads_1', 41)
    place(p, g.helipads(1), T_HELI, HELI_BOX)
    charging(p, spots()['helipads_1'])
    return p


def medical():
    p = Piece('medical_1', 51)
    place(p, g.medical(), T_MED, MED_BOX)
    return p


WAREHOUSE = (32, 130, 46, 141)           # Lagerhalle mit Werkstatt
WAREHOUSE_GATE = 38                      # x des Tors in der Nordwand (4 breit)
AMMO_HUT = (49, 130, 57, 137)            # Munitionsbunker
FUEL = (49, 141, 57, 149)                # Tankstelle und Strom


def depot():
    """Versorgungshof: eine Lagerhalle mit der Werkstatt (sie legt von selbst Baumaterial in ihre Kisten, siehe
    FobWorkshop), Regale mit Kisten und Fässern, ein Munitionsbunker voller Munitionskisten, zwei Generatoren und eine
    Zapfsäule. Er ersetzt in der kleinen Basis Lager, Munitionslager, Raffinerie, Fabrik und Stromversorgung."""
    p = Piece('depot_1', 61)
    x0, z0, x1, z1 = YARD
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            p.set(x, -1, z, PLATE)
            for y in range(0, 8):
                p.set(x, y, z, 'air')
    # die Lagerhalle, Tor nach Norden in die Basis (weg vom Munitionsbunker)
    wx0, wz0, wx1, wz1 = WAREHOUSE
    g.concrete_building(p, wx0, wz0, wx1, wz1, 5, [(wx0, 2, z) for z in range(wz0 + 2, wz1 - 1, 3)],
                        [((wx0 + wx1) // 2, z) for z in range(wz0 + 2, wz1, 4)])
    gx = WAREHOUSE_GATE
    for x in range(gx, gx + 4):                            # breites Tor
        for y in range(0, 3):
            p.set(x, y, wz0, 'air')
    g.door_sign(p, None, (gx + 1, 1, wz0), 'north', ['VERSORGUNG', 'Lager', 'Werkstatt'])
    chests = []
    for z in range(wz0 + 2, wz1 - 1):                      # Regal an der Ostwand: Kisten unten, darüber frei, ein Brett
        p.set(wx1 - 1, 0, z, 'chest', {'facing': 'west'})
        chests.append([wx1 - 1, 0, z])
        p.set(wx1 - 1, 2, z, 'spruce_slab', {'type': 'bottom'})
    for x in range(wx0 + 2, gx - 1):                       # Fässer an der Nordwand links vom Tor
        p.set(x, 0, wz0 + 1, 'barrel', {'facing': 'up'})
    for x in range(wx0 + 2, wx0 + 8):                      # Werkstatt an der Südwand
        p.set(x, 0, wz1 - 1, ['crafting_table', 'smithing_table', 'anvil', 'blast_furnace', 'grindstone',
                                'stonecutter'][x - wx0 - 2],
              {'facing': 'north'} if x - wx0 - 2 in (2, 3, 5) else ({'face': 'floor', 'facing': 'north'} if x - wx0 - 2 == 4 else None))
    for x in range(wx0 + 9, wx1 - 1):
        p.set(x, 0, wz1 - 1, 'chest', {'facing': 'north'})
        chests.append([x, 0, wz1 - 1])
    for z in (wz0 + 4, wz0 + 7):                           # Paletten neben dem Gang vom Tor
        for x in (wx0 + 2, wx0 + 3, wx1 - 4, wx1 - 3):
            p.set(x, 0, z, 'barrel', {'facing': 'up'})
    p.set(wx1 - 1, 4, wz0 + 1, 'lantern', {'hanging': 'true'})
    # Schornstein der Werkstatt
    sx, sz = wx0 + 1, wz1 - 1
    for y in range(5, 8):
        p.set(sx, y, sz, 'bricks')
    # Munitionsbunker
    ax0, az0, ax1, az1 = AMMO_HUT
    g.concrete_building(p, ax0, az0, ax1, az1, 3)
    for z in range(az0 + 1, az1):
        p.set(ax0 + 1, 0, z, M('ammo_crate'), {'facing': 'east'})
        p.set(ax1 - 1, 0, z, M('ammo_crate'), {'facing': 'west'})
    g.steel_door(p, (ax0 + ax1) // 2, az1, 'south')
    g.door_sign(p, None, ((ax0 + ax1) // 2, 0, az1), 'south', ['MUNITION', '', 'Rauchen', 'verboten'], 'red')
    # Tankstelle und Strom
    fx0, fz0, fx1, fz1 = FUEL
    gens = [(fx0 + 1, 0, fz1 - 2), (fx0 + 4, 0, fz1 - 2)]
    for (x, y, z) in gens:
        p.set(x, 0, z, M('generator'), {'facing': 'north', 'lit': 'false'})
        p.set(x + 1, 0, z, OLIVE)
        p.set(x, 0, z + 1, OLIVE)
        p.set(x + 1, 0, z + 1, OLIVE)
        p.set(x + 1, 1, z + 1, 'iron_bars')
        p.set(x + 1, 2, z + 1, 'iron_bars')
        p.set(x, 1, z, OLIVE_SLAB)
        p.set(x + 1, 1, z, OLIVE_SLAB)
        p.set(x, 1, z + 1, OLIVE_SLAB)
    for x in range(fx1 - 3, fx1 + 1):                      # Tank auf seinem Sattel
        for z in (fz1 - 1, fz1):
            p.set(x, 0, z, 'polished_andesite')
            p.set(x, 1, z, OLIVE)
    p.set(fx1 - 1, 0, fz0 + 1, M('fuel_pump'), {'facing': 'north'})
    p.set(fx1 - 4, 0, fz0 + 1, M('fuel_pump'), {'facing': 'north'})
    for x in range(fx0, fx1 + 1):                          # Dach über den Säulen
        p.set(x, 4, fz0 + 1, OLIVE_SLAB)
    for x in (fx0, fx1):
        for y in range(0, 4):
            p.set(x, y, fz0 + 1, 'iron_bars')
    p.set(fx0 + 1, 0, fz0 + 3, 'spruce_sign', {'rotation': '8'}, g.sign_nbt(['STROM', 'Tankstelle', '', 'Lebensgefahr!'], 'red'))
    # Weg vom Tor der Halle durch den Hof zum Platz (dort mündet auch der Weg von der Küche)
    for x in range(gx, x1 + 1):
        for z in (z0 + 1, z0 + 2):
            p.set(x, -1, z, PAVE)
    for x in range(gx, gx + 4):
        p.set(x, -1, z0, PAVE)
    # Zaun um den Hof, zum Platz hin offen (Zaun erst ab dem Munitionsbunker)
    for z in range(z0 + 7, z1 + 1):
        p.set(x1, 0, z, CHAIN)
        p.set(x1, 1, z, CHAIN)
    return p, chests, gens, [sx, 8, sz]




WORKSHOP2 = (129, 104, 149, 132)         # Werkstatt Stufe 2: Fläche hinter den Landeplätzen
WORKSHOP2_HALL = (131, 107, 147, 122)


def workshop2():
    """Werkstatt Stufe 2: eine zweite Werkhalle hinter den Landeplätzen, das breite Tor nach Süden zum Platz. Innen eine
    Reihe Kisten an der Nordwand (dort legt die Werkstatt ihre Lieferung ab), Öfen, Amboss und Werkbänke an der Ostwand,
    Werktische in der Mitte, zwei Schornsteine mit Rauch; draußen Holzstapel und Metallbarren. Mit ihr ist jede
    Lieferung der Werkstatt doppelt so groß."""
    p = Piece('depot_2', 81)
    x0, z0, x1, z1 = WORKSHOP2
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            p.set(x, -1, z, PLATE)
            for y in range(0, 9):
                p.set(x, y, z, 'air')
    hx0, hz0, hx1, hz1 = WORKSHOP2_HALL
    g.concrete_building(p, hx0, hz0, hx1, hz1, 6, [(hx0, 2, z) for z in range(hz0 + 2, hz1 - 1, 3)] +
                        [(hx1, 2, z) for z in (hz0 + 2, hz1 - 2)], [(x, z) for x in (hx0 + 4, hx1 - 4) for z in (hz0 + 4, hz1 - 4)])
    gx = (hx0 + hx1) // 2
    for x in range(gx - 2, gx + 2):                        # breites Tor nach Süden
        for y in range(0, 3):
            p.set(x, y, hz1, 'air')
    g.door_sign(p, None, (gx - 1, 1, hz1), 'south', ['WERKSTATT', 'Halle 2'])     # über dem Tor
    chests = []
    for x in range(hx0 + 2, hx1 - 1):                      # Kistenreihe an der Nordwand (darüber frei, sonst gehen sie nicht auf)
        p.set(x, 0, hz0 + 1, 'chest', {'facing': 'south'})
        chests.append([x, 0, hz0 + 1])
    for z in range(hz0 + 3, hz0 + 7):                      # Fässer an der Westwand
        p.set(hx0 + 1, 0, z, 'barrel', {'facing': 'up'})
    machines = [('blast_furnace', {'facing': 'west', 'lit': 'false'}), ('furnace', {'facing': 'west', 'lit': 'false'}),
                ('smoker', {'facing': 'west', 'lit': 'false'}), ('anvil', {'facing': 'north'}),
                ('smithing_table', None), ('grindstone', {'face': 'floor', 'facing': 'west'}),
                ('stonecutter', {'facing': 'west'}), ('blast_furnace', {'facing': 'west', 'lit': 'false'})]
    for i, (name, props) in enumerate(machines):
        p.set(hx1 - 1, 0, hz0 + 3 + i, name, props)
    for x in range(gx - 3, gx + 3):                        # Werktische in der Mitte
        p.set(x, 0, (hz0 + hz1) // 2, 'crafting_table' if x % 2 else 'spruce_slab', None if x % 2 else {'type': 'top'})
    for x in (hx0 + 4, hx1 - 4):
        p.set(x, 5, (hz0 + hz1) // 2, 'lantern', {'hanging': 'true'})
    for sx in (hx1 - 2, hx1 - 5):                         # Schornsteine mit Rauch
        for y in range(6, 9):
            p.set(sx, y, hz0 + 2, 'bricks')
        p.set(sx, 9, hz0 + 2, 'campfire', {'lit': 'true', 'signal_fire': 'false', 'facing': 'north', 'waterlogged': 'false'})
    # draußen: Holzstapel und Metall an der Ostseite
    for z in range(hz0 + 2, hz0 + 8):
        for y in range(0, 2):
            p.set(hx1 + 2, y, z, 'spruce_log', {'axis': 'z'})
    for z in range(hz0 + 10, hz0 + 13):
        p.set(hx1 + 2, 0, z, 'iron_block')
        p.set(hx1 + 2, 1, z, 'copper_block' if z % 2 else 'iron_block')
    # Weg vom Tor zum Platz vor der Unterkunft
    for z in range(hz1 + 1, z1 + 1):
        for x in range(gx - 2, gx + 2):
            p.set(x, -1, z, PAVE)
    for x in range(118, x0):
        for z in (126, 127):
            p.set(x, -1, z, PAVE)
    return p, chests


KITCHEN_AREA = (27, 72, 53, 124)          # hinter der Fahrzeughalle
GREENHOUSE = (29, 75, 46, 96)
KITCHEN = (30, 102, 44, 113)
MESS_TENT = (47, 100, 53, 116)


def kitchen():
    """Feldküche mit Gewächshaus hinter der Fahrzeughalle: ein Gewächshaus aus Glas mit Beeten (Weizen, Karotten,
    Kartoffeln, Rote Bete) und Wassergräben, die Küche (Räucherofen, Öfen, Kessel, Vorratskisten: dort legt sie alle
    5 Minuten Essen ab), daneben ein Speisezelt mit Tischen; ein Weg zum Mittelgang und zum Platz."""
    p = Piece('kitchen_1', 91)
    x0, z0, x1, z1 = KITCHEN_AREA
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(0, 9):
                p.set(x, y, z, 'air')
    # Gewächshaus: Rahmen aus Eisen, Wände und Dach aus Glas, Tür nach Süden zur Küche
    gx0, gz0, gx1, gz1 = GREENHOUSE
    H = 5
    for x in range(gx0, gx1 + 1):
        for z in range(gz0, gz1 + 1):
            p.set(x, -1, z, 'smooth_stone' if x in (gx0, gx1) or z in (gz0, gz1) else 'farmland', None if x in (gx0, gx1) or z in (gz0, gz1) else {'moisture': '7'})
            edge = x in (gx0, gx1) or z in (gz0, gz1)
            corner = x in (gx0, gx1) and z in (gz0, gz1)
            for y in range(0, H):
                if edge:
                    p.set(x, y, z, 'iron_block' if corner or (y == 0) else ('glass' if (x + z) % 4 else 'iron_bars'))
            p.set(x, H, z, 'glass' if (x - gx0) % 4 else 'iron_block')
    crops = [('wheat', 7), ('carrots', 7), ('potatoes', 7), ('beetroots', 3)]
    for x in range(gx0 + 1, gx1):
        water = (x - gx0) % 6 == 3
        for z in range(gz0 + 1, gz1):
            if water:
                p.set(x, -1, z, 'water', {'level': '0'})
                continue
            if z in (gz0 + 1, gz1 - 1):                     # Gang an den Stirnseiten
                p.set(x, -1, z, 'coarse_dirt')
                continue
            name, age = crops[((x - gx0) // 6 + (z - gz0) // 5) % len(crops)]
            p.set(x, 0, z, name, {'age': str(age)})
    for x in (gx0 + 3, gx0 + 9, gx0 + 15):                 # Stege über die Gräben an den Stirnseiten
        if x < gx1:
            for z in (gz0 + 1, gz1 - 1):
                p.set(x, -1, z, 'spruce_slab', {'type': 'top'})
    dx = (gx0 + gx1) // 2
    p.set(dx, 0, gz1, 'spruce_door', {'half': 'lower', 'facing': 'south', 'hinge': 'left'})
    p.set(dx, 1, gz1, 'spruce_door', {'half': 'upper', 'facing': 'south', 'hinge': 'left'})
    for y in range(2, H):
        p.set(dx, y, gz1, 'glass')
    p.set(gx0 + 1, 0, gz1 - 1, 'composter', {'level': '4'})
    p.set(gx0 + 2, 0, gz1 - 1, 'barrel', {'facing': 'up'})
    p.set(dx, H - 1, (gz0 + gz1) // 2, 'lantern', {'hanging': 'true'})
    # Küche: Betonbau, Tür nach Osten zum Speisezelt, Fenster
    kx0, kz0, kx1, kz1 = KITCHEN
    g.concrete_building(p, kx0, kz0, kx1, kz1, 4, [(kx0, 1, z) for z in range(kz0 + 2, kz1 - 1, 3)] +
                        [(x, 1, kz0) for x in range(kx0 + 3, kx1 - 1, 4)], [((kx0 + kx1) // 2, (kz0 + kz1) // 2)])
    g.steel_door(p, kx1, (kz0 + kz1) // 2, 'east')
    g.door_sign(p, None, (kx1, 0, (kz0 + kz1) // 2), 'east', ['FELDKÜCHE', '', 'Essen alle', '5 Minuten'])
    chests = []
    for x in range(kx0 + 1, kx1):                          # Herdzeile an der Südwand, Vorräte an der Nordwand
        name = ['smoker', 'furnace', 'smoker', 'water_cauldron', 'crafting_table', 'smoker', 'furnace', 'barrel',
                'smoker', 'furnace', 'water_cauldron', 'barrel', 'smoker'][(x - kx0 - 1) % 13]
        props = {'facing': 'north', 'lit': 'false'} if name in ('smoker', 'furnace') else (
            {'level': '3'} if name == 'water_cauldron' else ({'facing': 'up'} if name == 'barrel' else None))
        p.set(x, 0, kz1 - 1, name, props)
        p.set(x, 0, kz0 + 1, 'chest', {'facing': 'south'})
        chests.append([x, 0, kz0 + 1])
    for x in range(kx0 + 3, kx1 - 2):                      # Anrichte in der Mitte
        p.set(x, 0, (kz0 + kz1) // 2, 'smooth_stone_slab', {'type': 'top'})
    for (cx, cz) in ((kx0 + 2, kz1 + 1), (kx0 + 5, kz1 + 1)):     # Abzug über dem Herd: Schornsteine mit Rauch
        for y in range(4, 7):
            p.set(cx, y, cz - 1, 'bricks')
        p.set(cx, 7, cz - 1, 'campfire', {'lit': 'true', 'signal_fire': 'false', 'facing': 'north', 'waterlogged': 'false'})
    # Speisezelt: weiße Plane auf Stangen, Tische mit Bänken
    tx0, tz0, tx1, tz1 = MESS_TENT
    for x in range(tx0, tx1 + 1):
        for z in range(tz0, tz1 + 1):
            p.set(x, -1, z, 'spruce_planks')
            p.set(x, 4, z, 'white_wool' if x in (tx0, tx1) else 'white_carpet' if False else 'white_wool')
    for (x, z) in ((tx0, tz0), (tx1, tz0), (tx0, tz1), (tx1, tz1), (tx0, (tz0 + tz1) // 2), (tx1, (tz0 + tz1) // 2)):
        for y in range(0, 4):
            p.set(x, y, z, 'spruce_fence')
    for z in range(tz0 + 2, tz1 - 1, 4):                   # Tische quer, Bänke links und rechts
        for x in range(tx0 + 1, tx1):
            p.set(x, 0, z, 'spruce_slab', {'type': 'top'} if x != tx0 + 1 else {'type': 'top'})
        for x in range(tx0 + 1, tx1):
            p.set(x, 0, z - 1, 'spruce_stairs', {'facing': 'north'})
            p.set(x, 0, z + 1, 'spruce_stairs', {'facing': 'south'})
    p.set((tx0 + tx1) // 2, 3, (tz0 + tz1) // 2, 'lantern', {'hanging': 'true'})
    # Wege: von der Küche durchs Zelt nach Süden zum Platz, nach Norden zum Gang zwischen Hangar und Halle
    for z in range(tz1 + 1, z1 + 1):
        for x in (50, 51):
            p.set(x, -1, z, PAVE)
    for z in range(68, tz0):
        for x in (50, 51):
            if z >= z0:
                p.set(x, -1, z, PAVE)
    for x in range(kx1 + 1, tx0):
        for z in ((kz0 + kz1) // 2, (kz0 + kz1) // 2 + 1):
            p.set(x, -1, z, PAVE)
    for x in range(dx - 1, dx + 2):
        for z in range(gz1 + 1, kz0 - 1):
            p.set(x, -1, z, PAVE)
    return p, chests


def kitchen_paths():
    """Teil des Bodens (bei der Gründung): der Weg zwischen Hangar 1 und Fahrzeughalle vom Gang nach Westen."""
    out = []
    for x in range(50, AISLE[0]):
        for z in (68, 69, 70):
            out.append((x, z))
    for x in (50, 51):
        for z in range(125, 127):
            out.append((x, z))
    return out


def aa(stage, site, k):
    """Eine Flugabwehrstellung (wie in der großen Basis), mit dem Zugang zur Basis hin. In der Mitte steht das HPJ-11
    auf einem Geschützturm (5 x 5, TOWER_H hoch): gerade so hoch, dass es über den Zaun (3 hoch, 8 bis 12 Blöcke weg)
    hinweg schießt, und rundum frei. Der Radarmast ist dafür kürzer, damit er nicht in der Schusslinie steht."""
    tmp = Piece('tmp_aa', 71)
    x0, z0, x1, z1 = site
    w, d = x1 - x0, z1 - z0
    g.aa_site(tmp, stage, 0, 0, w, d)        # Zugang bei z = d
    gun_tower(tmp, w // 2, d // 2)
    mx, mz = w - 1, d - 1                    # Radarmast der Stellung (g.aa_site) kürzen: Spitze unter dem Geschütz
    for y in range(0, 7):
        tmp.set(mx, y, mz, 'air')
    for dx in (-1, 1):
        tmp.set(mx + dx, 5, mz, 'air')
    for y in range(0, TOWER_H - 1):
        tmp.set(mx, y, mz, 'iron_bars')
    tmp.set(mx, TOWER_H - 1, mz, 'lightning_rod', {'facing': 'up'})
    for dx in (-1, 1):
        tmp.set(mx + dx, TOWER_H - 2, mz, 'iron_trapdoor', {'facing': 'north', 'half': 'top', 'open': 'true'})
    p = Piece(stage, 72)
    # k = 2: Zugang nach vorn (-z); k = 0: nach hinten
    t = T(k, x0 + (w if k == 2 else 0), z0 + (d if k == 2 else 0))
    place(p, tmp, t)
    return p


def gun_tower(p, cx, cz):
    """Geschützturm für das HPJ-11: 5 x 5, Seiten aus HESCO, oben eine glatte Betondecke ohne Brüstung (nichts im Weg,
    auch nicht steil nach unten), Leiter auf der Zugangsseite (+z). Das Geschütz steht auf y = TOWER_H."""
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            ring = abs(x - cx) == 2 or abs(z - cz) == 2
            for y in range(0, TOWER_H - 1):
                p.set(x, y, z, HESCO if ring else CONC_D)
            p.set(x, TOWER_H - 1, z, CONC_D)
            for y in range(TOWER_H, TOWER_H + 4):
                p.set(x, y, z, 'air')
    for y in range(0, TOWER_H):
        p.set(cx, y, cz + 3, 'ladder', {'facing': 'south'})
    for y in range(TOWER_H, TOWER_H + 2):
        p.set(cx, y, cz + 3, 'air')


def defense_mg_empty():
    return Piece('defense_mg_1')


# ------------------------------------------------------------------ Gebäude im Lagetisch
BUILDINGS = [
    {'id': 'airfield_1', 'name': 'k_airfield', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 384, 'minecraft:iron_ingot': 48, 'minecraft:coal': 32, 'minecraft:glass': 16,
              'minecraft:glowstone_dust': 16, 'minecraft:redstone': 8}},
    {'id': 'motor_pool_1', 'name': 'motor_pool', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 256, 'minecraft:iron_ingot': 48, 'minecraft:glass': 16, 'minecraft:redstone': 8}},
    {'id': 'motor_pool_2', 'name': 'motor_pool_2', 'requires': ['motor_pool_1'],
     'cost': {'minecraft:cobblestone': 320, 'minecraft:iron_ingot': 64, 'minecraft:iron_block': 4,
              'minecraft:glass': 16, 'minecraft:redstone': 16, 'minecraft:yellow_dye': 4}},
    {'id': 'helipads_1', 'name': 'helipads', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 160, 'minecraft:iron_ingot': 16, 'minecraft:white_dye': 8,
              'minecraft:yellow_dye': 8, 'minecraft:glowstone_dust': 16, 'minecraft:glass': 8}},
    {'id': 'depot_1', 'name': 'k_supply', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 256, 'minecraft:iron_ingot': 40, 'minecraft:chest': 8, 'minecraft:barrel': 8,
              'minecraft:glass': 8, 'minecraft:redstone': 8}},
    {'id': 'depot_2', 'name': 'k_workshop_2', 'requires': ['depot_1'],
     'cost': {'minecraft:cobblestone': 256, 'minecraft:iron_ingot': 48, 'minecraft:chest': 12, 'minecraft:blast_furnace': 2,
              'minecraft:anvil': 1, 'minecraft:bricks': 16, 'minecraft:glass': 8}},
    {'id': 'kitchen_1', 'name': 'k_kitchen', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 160, 'minecraft:glass': 48, 'minecraft:iron_ingot': 24, 'minecraft:wheat_seeds': 8,
              'minecraft:carrot': 4, 'minecraft:potato': 4, 'minecraft:smoker': 2, 'minecraft:white_wool': 16}},
    {'id': 'medical_1', 'name': 'medical', 'requires': ['found'],
     'cost': {'minecraft:cobblestone': 128, 'minecraft:white_wool': 12, 'minecraft:red_dye': 8, 'minecraft:glass': 12,
              'minecraft:glistering_melon_slice': 2}},
    {'id': 'barracks_2', 'name': 'barracks_2', 'requires': ['barracks_1'],
     'cost': {'minecraft:cobblestone': 192, 'minecraft:iron_ingot': 16, 'minecraft:glass': 24,
              'minecraft:green_wool': 12, 'minecraft:oak_planks': 32, 'minecraft:emerald': 8}},
    {'id': 'defense_cram_1', 'name': 'k_defense_cram', 'requires': ['depot_1'],
     'cost': {'minecraft:iron_ingot': 24, 'minecraft:cobblestone': 32, 'minecraft:redstone': 12, 'minecraft:quartz': 6}},
    {'id': 'defense_sam_1', 'name': 'k_defense_sam', 'requires': ['depot_1'],
     'cost': {'minecraft:iron_ingot': 24, 'minecraft:cobblestone': 32, 'minecraft:redstone': 12,
              'minecraft:gunpowder': 12, 'minecraft:spyglass': 1}},
]


# ------------------------------------------------------------------ Leben in der Basis
def life(barracks1, barracks2, motors):
    out = {'beds': [], 'seats': [], 'work': [], 'range': [], 'muster': [], 'doors': []}
    for st, b in (('barracks_1', barracks1), ('barracks_2', barracks2)):
        for (x, y, z), (name, props) in sorted(b.blocks.items()):
            if name.endswith('green_bed') and props.get('part') == 'head':
                out['beds'].append({'stage': st, 'pos': [x, y, z]})
    for (x, y, z), (name, props) in sorted(barracks1.blocks.items()):
        if name.endswith('iron_door') and props.get('half') == 'lower':
            out['doors'].append({'stage': 'barracks_1', 'pos': [x, y, z]})
    # Sitzplätze im Aufenthaltsraum (wie in der großen Basis: Stufen östlich der Werkbank), gedreht
    for (x, y, z), (name, props) in sorted(g.barracks(1).blocks.items()):
        if name.endswith('spruce_stairs') and y == 0 and x > 130 and BARRACKS_BOX[1] <= z <= BARRACKS_BOX[3]:
            dx, dz = FACING_V[props['facing']]
            px, pz = T_BARRACKS.pt(x, z)
            lx, lz = T_BARRACKS.pt(x - dx, z - dz)
            out['seats'].append({'stage': 'barracks_1', 'pos': [px, y, pz], 'look': [lx, y, lz]})
    for st, m in motors:
        for (x, y, z), (name, props) in sorted(m.blocks.items()):
            if y == 0 and name.split(':')[-1] in ('crafting_table', 'smithing_table', 'anvil', 'grindstone',
                                                  'blast_furnace', 'stonecutter'):
                for dx, dz in FACING_V.values():
                    b = m.blocks.get((x + dx, 0, z + dz))
                    if b is None or b[0].endswith(':air'):
                        out['work'].append({'stage': st, 'pos': [x + dx, 0, z + dz], 'look': [x, 0, z]})
                        break
    # Antreten auf dem Platz vor der Unterkunft, mit Blick zu ihr
    for x in range(80, 97, 2):
        for z in (128, 130, 132):
            out['muster'].append({'stage': 'barracks_1', 'pos': [x, 0, z], 'look': [x, 1, 140]})
    return out


STAGE_OF = {'k_ground': 'found', 'k_perimeter': 'found', 'k_hq': 'found', 'k_barracks': 'found'}
ORDER = ['k_ground', 'k_perimeter', 'k_hq', 'k_barracks', 'barracks_2', 'airfield_1', 'motor_pool_1', 'motor_pool_2',
         'helipads_1', 'medical_1', 'depot_1', 'depot_2', 'kitchen_1', 'defense_cram_1', 'defense_sam_1']


def light(pieces, sp):
    """Laternen, Flutlichtmasten und Deckenleuchten dahin, wo es nachts dunkel ist (tools/klein_licht.py)."""
    import klein_licht
    by = {p.name: p for p in pieces}
    keep = [RUNWAY, (AISLE[0], RUNWAY[3], AISLE[1], 133), (ECP_BOOTH[0] - 2, ECP_BOOTH[1] - 2, ECP_BOOTH[0] + 6, ECP_BOOTH[1] + 6)]
    for lst in sp.values():
        for s in lst:
            keep.append((min(s[0], s[2]) - 1, min(s[1], s[3]) - 1, max(s[0], s[2]) + 1, max(s[1], s[3]) + 1))
    for d in defenses_list():
        x, _, z = d['pos']
        r = 12 if d['type'] in ('defense_cram', 'defense_sam') else 3  # HPJ-11: keine Laternenmasten in der Schusslinie
        keep.append((x - r, z - r, x + r, z + r))
    for (x, z) in [(AISLE[0] - 2, 38), (AISLE[1] + 2, 38), (AISLE[0] - 2, 122), (AISLE[1] + 2, 122), (60, 140)]:
        keep.append((x - 2, z - 2, x + 2, z + 2))          # Masten der Stromversorgung
    f = FENCE
    for z in (70, 110):                                    # Alarmstationen
        keep.append((f['x0'] + 2, z - 1, f['x0'] + 4, z + 1))
        keep.append((f['x1'] - 4, z - 1, f['x1'] - 2, z + 1))
    keep.append((HANGAR_W[0], HANGAR_W[2], HANGAR_E[1], HANGAR_W[3] + 2))
    x0, z0, x1, z1 = YARD                                  # vor den Zapfsäulen
    keep.append((FUEL[0], FUEL[1] - 6, FUEL[2], FUEL[1]))
    masts = [(AISLE[0] - 2, 38), (AISLE[1] + 2, 38), (AISLE[0] - 2, 122), (AISLE[1] + 2, 122), (60, 140)]
    return klein_licht.light_up(by, ORDER, (f['x0'] + 1, f['z0'] + 1, f['x1'] - 1, f['z1'] - 1), keep, masts)


ALT = os.path.join(HERE, 'fob_klein_alt')      # Stand 0.26.0, Grundlage von Nachbesserung 1
ALT2 = os.path.join(HERE, 'fob_klein_alt2')    # Stand 0.26.1, Grundlage von Nachbesserung 2 (keine Laternen vor der Fahrzeughalle)
ALT3 = os.path.join(HERE, 'fob_klein_alt3')    # Stand 0.28.1, Grundlage von Nachbesserung 3 (Geschütztürme der HPJ-11)


def retrofit(pieces, stage, alt):
    """Nachbesserung (fix_1 ab 0.26.0, fix_2 ab 0.26.1, fix_3 ab 0.28.2) für schon gebaute kleine Basen: was sich an den Stücken gegenüber dem Stand
    in tools/fob_klein_alt geändert hat (Lagertor, Kisten frei, Schild, Zaun, Wege, Rasen, Licht), als eigene Stücke
    fix_1_<stück>, je nur dort gelegt, wo das Gebäude steht. Ein Feld, das auch ein anderes Stück setzt, bleibt aus
    (sonst überschriebe der Rasen des Bodens den Boden eines Gebäudes)."""
    users = {}
    for p in pieces:
        for k in p.blocks:
            users.setdefault(k, set()).add(p.name)

    def load(path):
        d = json.load(gzip.open(path))
        out = {}
        for i in range(0, len(d['blocks']), 4):
            x, y, z, k = d['blocks'][i:i + 4]
            out[(x, y, z)] = (d['palette'][k], d['nbt'].get(str(i // 4)))
        return out

    entries = []
    for p in pieces:
        path = os.path.join(alt, p.name + '.json.gz')
        if not os.path.exists(path):
            continue
        old = load(path)
        new = load(os.path.join(DATA, p.name + '.json.gz'))
        fx = Piece(stage + '_' + p.name)
        for k in set(old) | set(new):
            if old.get(k) == new.get(k) or users.get(k, {p.name}) != {p.name}:
                continue
            state, nbt = new.get(k, ('minecraft:air', None))
            name, props = state, {}
            if '[' in state:
                name, rest = state[:-1].split('[')
                props = dict(kv.split('=') for kv in rest.split(','))
            fx.blocks[k] = (name, props)
            if nbt:
                fx.nbt[k] = nbt
        if fx.blocks:
            fx.connect = lambda: None                       # Zustände stehen schon fertig drin
            print(fx.name, fx.save(), 'blocks')
            entries.append('%s_%s@%s' % (stage, p.name, STAGE_OF.get(p.name, p.name)))
    return entries


def bbox(p, pred=lambda n: True):
    xs = [k[0] for k, v in p.blocks.items() if pred(v[0]) and not v[0].endswith(':air')]
    zs = [k[2] for k, v in p.blocks.items() if pred(v[0]) and not v[0].endswith(':air')]
    return [min(xs), min(zs), max(xs), max(zs)]


def flat(rects):
    return [v for r in rects for v in r[:4]]


def main():
    g.DATA = DATA
    os.makedirs(DATA, exist_ok=True)
    for f in os.listdir(DATA):
        if f.endswith('.json.gz'):
            os.remove(os.path.join(DATA, f))
    gr, per, hq, bar1 = ground(), perimeter(), hq_piece(), barracks_piece(1)
    bar2 = barracks_piece(2)
    bar2.name = 'barracks_2'
    af, m1, m2, he, med = airfield(), motor(1), motor(2), heli(), medical()
    dep, chests, gens, stack = depot()
    ws2, chests2 = workshop2()
    kit, kchests = kitchen()
    cram = aa('defense_cram_1', CRAM_SITE, 2)
    sam = aa('defense_sam_1', SAM_SITE, 0)
    pieces = [gr, per, hq, bar1, bar2, af, m1, m2, he, med, dep, ws2, kit, cram, sam]
    sp = spots()
    lamps = light(pieces, sp)
    print('Licht: %d Laternen, %d Flutlichtmasten, %d Deckenleuchten' % lamps)
    for pc in pieces:
        print(pc.name, pc.save(), 'blocks')
    fix1 = retrofit(pieces, 'fix_1', ALT)
    fix2 = retrofit(pieces, 'fix_2', ALT2)
    fix3 = retrofit(pieces, 'fix_3', ALT3)
    stages = {
        'found': ['k_ground', 'k_perimeter', 'k_hq', 'k_barracks'],
        'barracks_1': [], 'defense_mg_1': [],
        'barracks_2': ['barracks_2'],
        'airfield_1': ['airfield_1'], 'motor_pool_1': ['motor_pool_1'], 'motor_pool_2': ['motor_pool_2'],
        'helipads_1': ['helipads_1'], 'medical_1': ['medical_1'], 'depot_1': ['depot_1'], 'depot_2': ['depot_2'], 'kitchen_1': ['kitchen_1'],
        'defense_cram_1': ['defense_cram_1'], 'defense_sam_1': ['defense_sam_1'],
        'fix_1': fix1, 'fix_2': fix2, 'fix_3': fix3,
    }
    hw, he_ = HANGAR_W, HANGAR_E
    motor_area = T_MOTOR.rect(*MOTOR_BOX)
    heli_area = T_HELI.rect(*HELI_BOX)
    facilities = {
        'motor': {'stages': ['motor_pool_1', 'motor_pool_2'], 'kind': 'ground', 'area': motor_area},
        'heli': {'stages': ['helipads_1'], 'kind': 'rotor', 'area': heli_area},
        'air': {'stages': ['airfield_1'], 'kind': 'fixed',
                'area': [hw[0], hw[2], hw[1], hw[3], he_[0], he_[2], he_[1], he_[3]]},
    }
    fx0, fz0, fx1, fz1 = FUEL
    services = [
        {'stage': 'motor_pool_1', 'does': ['repair', 'fuel', 'arm'], 'area': flat(sp['motor_pool_1'])},
        {'stage': 'motor_pool_2', 'does': ['repair', 'fuel', 'arm'], 'area': flat(sp['motor_pool_2'][3:])},
        {'stage': 'airfield_1', 'does': ['repair', 'fuel', 'arm'], 'area': flat(sp['airfield_1'])},
        {'stage': 'helipads_1', 'does': ['repair', 'fuel', 'arm'], 'area': flat(sp['helipads_1'])},
        {'stage': 'depot_1', 'does': ['fuel', 'arm'], 'area': [fx0, fz0 - 6, fx1, fz0]},
        {'stage': 'medical_1', 'does': ['heal'], 'area': bbox(med)},
    ]
    posts = [{'id': 'ecp', 'stage': 'found', 'kind': 'ecp', 'pos': [ECP_BOOTH[0] + 2, 0, ECP_BOOTH[1] + 1]}]
    for i, ((x, z), side) in enumerate(TOWERS):
        posts.append({'id': 'tower%d' % (i + 1), 'stage': 'found', 'kind': 'tower', 'pos': [x + 3, 6, z + 1]})
    siren = [c for (k, v) in hq.blocks.items() if v[0] == M('siren') for c in k]
    stations = [[FENCE['x0'] + 3, 0, z] for z in (70, 110)] + [[FENCE['x1'] - 3, 0, z] for z in (70, 110)] + \
               [[x, 0, FENCE['z0'] + 4] for x in (GATE[0] - 3, GATE[1] + 3)]
    masts = [(AISLE[0] - 2, 38, 'east', 'found'), (AISLE[1] + 2, 38, 'west', 'found'),
             (AISLE[0] - 2, 122, 'east', 'found'), (AISLE[1] + 2, 122, 'west', 'found'),
             (60, 140, 'west', 'depot_1')]
    out = {
        'size': [182, 162], 'blend': BLEND, 'gate': [GX, 0], 'stand': STAND, 'facilities': facilities,
        'zones': {'core': list(CORE)},
        'plots': {'hq': T_HQ.rect(100, 41, 124, 57), 'medical': bbox(med, lambda n: 'bed' in n) if any(
            'bed' in v[0] for v in med.blocks.values()) else bbox(med),
                  'barracks': T_BARRACKS.rect(*BARRACKS_BOX), 'motor_pool': motor_area, 'helipads': heli_area,
                  'depot': list(YARD)},
        'stages': stages, 'buildings': BUILDINGS, 'spots': sp,
        'with_found': ['barracks_1', 'defense_mg_1', 'fix_1', 'fix_2', 'fix_3'], 'fixes': ['fix_1', 'fix_2', 'fix_3'], 'services': services, 'posts': posts,
        'ecp': {'gate': [GATE[1] + 1, 0, FENCE['z0']], 'watch': 32}, 'life': life(bar1, bar2, [('motor_pool_1', m1),
                                                                                               ('motor_pool_2', m2)]),
        'alarm': {'siren': siren, 'lights': [[GATE[1] + 1, 3, FENCE['z0']]], 'stations': stations},
        'fuel': {'stage': 'depot_1', 'feeds': [], 'flares': []},
        'factory': {'stage': 'depot_1', 'feeds': chests[:4], 'stack': stack},
        'kitchen': {'stage': 'kitchen_1', 'chests': kchests},
        'runway': {'stage': 'found', 'rect': list(RUNWAY)},
        'workshop': {'stage': 'depot_1', 'chests': chests[4:], 'stage2': 'depot_2', 'chests2': chests2},
        'defenses': defenses_list(),
        'power': {'stage': 'depot_1', 'generators': [list(x) for x in gens],
                  'masts': [{'id': 'mast%d' % (i + 1), 'stage': st, 'pos': [x, z], 'facing': f}
                            for i, (x, z, f, st) in enumerate(masts)]},
    }
    with open(os.path.join(DATA, 'plan.json'), 'w') as f:
        json.dump(out, f, indent=1)
    return pieces, out


if __name__ == '__main__':
    main()
