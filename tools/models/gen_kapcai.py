#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Generates the Kapcai 125 underbone bike model for Rempit!

Writes, into app/src/main/assets/data/:
  kapcaiBody.obj / kapcaiBody.mtl, kapcaiFrontWheel.obj, kapcaiRearWheel.obj (+ .mtl), kapcai.png

Coordinates match bikeBody.obj: +z forward, +y up, +x right. Front axle at (0, 0, 2.35),
rear axle at (0, 0.05, -2.4) in body space (the game places wheels itself). Wheels are
centred on their own origin and spin about the x axis. Flat shaded, colours come from a
small swatch texture. Livery 1 in the shader turns the blue swatch red, so the body is
painted blue here on purpose (a raw red would glow at night via the bike emissive pass).

Only numpy and the standard library are needed: python3 tools/models/gen_kapcai.py
"""
import math
import os
import struct
import sys
import zlib

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'data')

# ---------------------------------------------------------------- swatches
SWATCH = {  # name: (r, g, b) 0..1, 4x4 grid of 32 px cells in a 128 px texture
    'body': (0.12, 0.30, 0.86),      # livery 1 -> glossy red
    'black': (0.07, 0.07, 0.08),
    'plastic': (0.16, 0.16, 0.18),   # matte inner panels
    'seat': (0.10, 0.09, 0.09),
    'chrome': (0.62, 0.63, 0.66),
    'engine': (0.50, 0.51, 0.53),
    'stripe': (0.96, 0.80, 0.08),    # livery 1 -> racing yellow
    'lens': (0.95, 0.92, 0.70),      # headlight, kept off the white mask
    'tail': (0.85, 0.05, 0.05),
    'amber': (1.00, 0.55, 0.05),
    'tyre': (0.05, 0.05, 0.05),
    'rim': (0.86, 0.66, 0.12),       # gold mag rims
    'hub': (0.55, 0.56, 0.58),
    'disc': (0.40, 0.41, 0.43),
    'gauge': (0.20, 0.22, 0.26),
}
NAMES = list(SWATCH)
GRID = 4
CELL = 32


def swatch_uv(name):
    i = NAMES.index(name)
    cx, cy = i % GRID, i // GRID
    u = (cx + 0.5) / GRID
    v = (cy + 0.5) / GRID
    # The game loads OBJ with flipV, so store v as OpenGL style (bottom = 0).
    return u, 1.0 - v


def write_png(path):
    w = h = GRID * CELL
    rows = []
    for y in range(h):
        row = bytearray([0])
        for x in range(w):
            i = (y // CELL) * GRID + (x // CELL)
            c = SWATCH[NAMES[i]] if i < len(NAMES) else (1, 0, 1)
            row += bytes(int(round(255 * k)) for k in c)
        rows.append(bytes(row))
    raw = b''.join(rows)

    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
    png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    with open(path, 'wb') as f:
        f.write(png)


# ---------------------------------------------------------------- mesh
class Mesh:
    def __init__(self):
        self.tris = []  # (p0, p1, p2, colour, material)

    def tri(self, a, b, c, col, ref=None, mat='KapcaiPaint', both=False):
        a, b, c = np.asarray(a, float), np.asarray(b, float), np.asarray(c, float)
        n = np.cross(b - a, c - a)
        if np.linalg.norm(n) < 1e-9:
            return
        if both:
            self.tris.append((a, b, c, col, mat))
            self.tris.append((a, c, b, col, mat))
            return
        if ref is not None:
            centre = (a + b + c) / 3.0
            r = ref(centre) if callable(ref) else np.asarray(ref, float)
            if np.dot(n, centre - r) < 0:
                b, c = c, b
        self.tris.append((a, b, c, col, mat))

    def quad(self, a, b, c, d, col, ref=None, mat='KapcaiPaint', both=False):
        self.tri(a, b, c, col, ref, mat, both)
        self.tri(a, c, d, col, ref, mat, both)

    def extend(self, other):
        self.tris.extend(other.tris)

    def transformed(self, m):
        out = Mesh()
        for a, b, c, col, mat in self.tris:
            pts = [(m @ np.append(p, 1.0))[:3] for p in (a, b, c)]
            out.tris.append((pts[0], pts[1], pts[2], col, mat))
        return out


def loft(mesh, sections, col, mat='KapcaiPaint', cap=True, colfn=None):
    """sections: list of (N,3) closed loops with the same N. Closed, convex-ish slices."""
    sections = [np.asarray(s, float) for s in sections]
    n = len(sections[0])
    centres = [s.mean(0) for s in sections]

    def ref_between(i):
        return (centres[i] + centres[i + 1]) / 2.0
    for i in range(len(sections) - 1):
        A, B = sections[i], sections[i + 1]
        r = ref_between(i)
        for k in range(n):
            k2 = (k + 1) % n
            c = col
            if colfn:
                c = colfn(A[k], A[k2], B[k2], B[k], r)
            mesh.quad(A[k], A[k2], B[k2], B[k], c, ref=r, mat=mat)
    if cap:
        for idx, other in ((0, 1), (len(sections) - 1, len(sections) - 2)):
            S = sections[idx]
            c0 = centres[idx]
            inward = centres[other]
            for k in range(n):
                mesh.tri(c0, S[k], S[(k + 1) % n], col, ref=inward, mat=mat)


def rounded_rect(cx, cy, hw, hh, z, bevel=0.35, axis='z'):
    """8 point rounded rectangle in the x-y plane at depth z (axis='z')."""
    b = min(hw, hh) * bevel
    pts2 = [(hw - b, hh), (hw, hh - b), (hw, -hh + b), (hw - b, -hh),
            (-hw + b, -hh), (-hw, -hh + b), (-hw, hh - b), (-hw + b, hh)]
    return [(cx + x, cy + y, z) for x, y in pts2]


def box(mesh, lo, hi, col, mat='KapcaiPaint'):
    lo, hi = np.asarray(lo, float), np.asarray(hi, float)
    c = (lo + hi) / 2
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    P = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
         (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    for f in ((0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (3, 2, 6, 7), (0, 3, 7, 4), (1, 2, 6, 5)):
        mesh.quad(*[P[i] for i in f], col, ref=c, mat=mat)


def frame_for(d):
    d = d / np.linalg.norm(d)
    up = np.array([0, 1.0, 0]) if abs(d[1]) < 0.9 else np.array([1.0, 0, 0])
    u = np.cross(d, up)
    u /= np.linalg.norm(u)
    v = np.cross(u, d)
    return u, v


def tube(mesh, p0, p1, r, col, sides=8, mat='KapcaiPaint', r1=None):
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    r1 = r if r1 is None else r1
    u, v = frame_for(p1 - p0)
    ring0, ring1 = [], []
    for k in range(sides):
        a = 2 * math.pi * (k + 0.5) / sides
        o = math.cos(a) * u + math.sin(a) * v
        ring0.append(p0 + r * o)
        ring1.append(p1 + r1 * o)
    loft(mesh, [ring0, ring1], col, mat=mat)


def polyline_tube(mesh, pts, r, col, sides=8, mat='KapcaiPaint'):
    for a, b in zip(pts[:-1], pts[1:]):
        tube(mesh, a, b, r, col, sides, mat)
    # small joint balls are skipped; overlaps hide the seams at this size


def arc_shell(mesh, centre, radius, a0, a1, hw, thick, col, segs=12, mat='KapcaiPaint'):
    """Fender: a curved strip around the x axis. Angles in degrees from +z towards +y."""
    cy, cz = centre[1], centre[2]
    rows = []
    for i in range(segs + 1):
        a = math.radians(a0 + (a1 - a0) * i / segs)
        dz, dy = math.cos(a), math.sin(a)
        ro = radius + thick
        rows.append(((cy + dy * radius, cz + dz * radius), (cy + dy * ro, cz + dz * ro)))
    for i in range(segs):
        (yi0, zi0), (yo0, zo0) = rows[i]
        (yi1, zi1), (yo1, zo1) = rows[i + 1]
        # outer, inner, both sides: solid closed strip
        mesh.quad((-hw, yo0, zo0), (hw, yo0, zo0), (hw, yo1, zo1), (-hw, yo1, zo1), col, ref=(0, cy, cz), mat=mat)
        mesh.quad((-hw, yi0, zi0), (hw, yi0, zi0), (hw, yi1, zi1), (-hw, yi1, zi1), col,
                  ref=lambda c, cy=cy, cz=cz: (np.array([c[0], cy, cz]) + 2.0 * (c - np.array([c[0], cy, cz]))), mat=mat)
        for sx in (-hw, hw):
            mesh.quad((sx, yi0, zi0), (sx, yo0, zo0), (sx, yo1, zo1), (sx, yi1, zi1), col,
                      ref=(0, (yi0 + yo1) / 2, (zi0 + zo1) / 2), mat=mat)
    for (yi, zi), (yo, zo) in (rows[0], rows[-1]):
        pass


# ---------------------------------------------------------------- body
def build_body():
    m = Mesh()
    FA = np.array([0.0, 0.0, 2.35])
    rake = math.radians(25)
    fork_dir = np.array([0.0, math.cos(rake), -math.sin(rake)])
    head = FA + fork_dir * 1.95                      # top of the fork legs

    # Forks: chrome sliders, black upper tubes.
    for sx in (-0.21, 0.21):
        a = FA + np.array([sx, 0, 0])
        mid = a + fork_dir * 0.95
        tube(m, a + fork_dir * 0.05, mid, 0.085, 'black')
        tube(m, mid, head + np.array([sx, 0, 0]), 0.065, 'chrome', mat='KapcaiChrome')

    # Front fender close to the tyre.
    arc_shell(m, FA, 1.02, 10, 128, 0.16, 0.04, 'body')

    # Head cowl with headlight, speedo and handlebar.
    hz = head[2]
    hy = head[1]
    cowl = [rounded_rect(0, hy + 0.12, 0.30, 0.20, hz + 0.42, 0.45),
            rounded_rect(0, hy + 0.10, 0.40, 0.26, hz + 0.20, 0.40),
            rounded_rect(0, hy + 0.08, 0.42, 0.27, hz - 0.15, 0.40),
            rounded_rect(0, hy + 0.12, 0.30, 0.20, hz - 0.35, 0.45)]
    loft(m, cowl, 'body')
    # headlight lens on the slanted nose
    lz = hz + 0.43
    m.quad((-0.22, hy + 0.02, lz + 0.005), (0.22, hy + 0.02, lz + 0.005),
           (0.22, hy + 0.22, lz + 0.005), (-0.22, hy + 0.22, lz + 0.005), 'lens', ref=(0, hy + 0.12, hz))
    # front turn signals
    for sx in (-0.36, 0.36):
        box(m, (sx - 0.06, hy + 0.0, hz + 0.25), (sx + 0.06, hy + 0.09, hz + 0.40), 'amber')
    # speedo pod
    box(m, (-0.20, hy + 0.32, hz - 0.30), (0.20, hy + 0.40, hz + 0.02), 'gauge')
    # handlebar and grips (hands of the rider pose sit near x +-0.8, y 1.75, z 1.55)
    bar_y = hy + 0.18
    bar_z = hz - 0.12
    tube(m, (-0.62, bar_y, bar_z), (0.62, bar_y, bar_z), 0.04, 'black', sides=6)
    for sx in (-1, 1):
        tube(m, (sx * 0.60, bar_y, bar_z), (sx * 0.92, bar_y + 0.02, bar_z - 0.04), 0.065, 'black', sides=8)
        # mirrors
        tube(m, (sx * 0.38, bar_y + 0.05, bar_z), (sx * 0.52, bar_y + 0.62, bar_z - 0.02), 0.022, 'black', sides=5)
        box(m, (sx * 0.52 - 0.15, bar_y + 0.58, bar_z - 0.05), (sx * 0.52 + 0.15, bar_y + 0.76, bar_z + 0.01), 'black')

    # Leg shield: the panel in front of the rider's shins, typical of underbones.
    shield = []
    for y, zf, hw in ((0.15, 1.28, 0.36), (0.55, 1.42, 0.46), (0.95, 1.47, 0.50),
                      (1.35, 1.42, 0.48), (hy - 0.05, hz - 0.18, 0.40)):
        depth = 0.30
        pts = []
        for k in range(10):
            t = k / 9.0
            x = -hw + 2 * hw * t
            bulge = 0.10 * (1 - (2 * t - 1) ** 2)
            pts.append((x, y, zf + bulge))
        for k in range(10):
            t = 1 - k / 9.0
            x = -hw + 2 * hw * t
            pts.append((x * 0.92, y, zf - depth))
        shield.append(pts)

    def shield_col(a, b, c, d, r):
        n = np.cross(np.asarray(b) - a, np.asarray(d) - a)
        centre = (np.asarray(a) + b + c + d) / 4
        if np.dot(n, centre - r) < 0:
            n = -n
        return 'plastic' if n[2] < -0.5 else 'body'
    loft(m, shield, 'body', colfn=shield_col)

    # Centre tunnel over the underbone spine (the low step-through part).
    tunnel = []
    for z, yb, yt, hw in ((1.10, 0.10, 0.78, 0.26), (0.70, 0.15, 0.86, 0.27),
                          (0.30, 0.45, 0.92, 0.28), (0.05, 0.70, 1.05, 0.30)):
        tunnel.append(rounded_rect(0, (yb + yt) / 2, hw, (yt - yb) / 2, z, 0.45))
    loft(m, tunnel, 'plastic')

    # Engine: near-horizontal single with finned head pointing forward.
    box(m, (-0.30, -0.35, -0.55), (0.30, 0.45, 0.45), 'engine')            # crankcase
    box(m, (-0.34, -0.20, -0.40), (-0.30, 0.30, 0.25), 'plastic')         # left cover
    box(m, (0.30, -0.25, -0.30), (0.36, 0.25, 0.30), 'engine')            # clutch cover
    for i in range(6):                                                    # cylinder fins
        z0 = 0.45 + i * 0.11
        box(m, (-0.24, -0.05, z0), (0.24, 0.40, z0 + 0.06), 'engine')
        box(m, (-0.18, 0.0, z0 + 0.06), (0.18, 0.35, z0 + 0.11), 'black')
    box(m, (-0.20, 0.00, 1.10), (0.20, 0.34, 1.22), 'engine')             # head cover
    # carburettor / air box behind the cylinder, under the tunnel
    box(m, (-0.16, 0.45, 0.15), (0.16, 0.70, 0.55), 'black')

    # Rear body (side covers) under a long flat seat.
    secs = [(0.10, 0.80, 1.22, 0.32), (-0.25, 0.72, 1.30, 0.40), (-1.00, 0.72, 1.34, 0.42),
            (-1.80, 0.92, 1.38, 0.37), (-2.40, 1.12, 1.40, 0.27), (-2.80, 1.22, 1.38, 0.17)]
    loft(m, [rounded_rect(0, (yb + yt) / 2, hw, (yt - yb) / 2, z, 0.30) for z, yb, yt, hw in secs], 'body')
    # yellow side stripes
    for sx in (-1, 1):
        for (z0, yb0, yt0, hw0), (z1, yb1, yt1, hw1) in zip(secs[:-1], secs[1:]):
            if z0 < -2.45:
                continue
            ya0 = yb0 + (yt0 - yb0) * 0.45
            ya1 = yb1 + (yt1 - yb1) * 0.45
            x0 = sx * (hw0 + 0.02)
            x1 = sx * (hw1 + 0.02)
            m.quad((x0, ya0, z0), (x1, ya1, z1), (x1, ya1 + 0.09, z1), (x0, ya0 + 0.09, z0), 'stripe',
                   ref=(0, (ya0 + ya1) / 2, (z0 + z1) / 2))
    # seat
    seat = [(0.15, 1.20, 1.34, 0.26), (-0.20, 1.28, 1.52, 0.34), (-1.00, 1.32, 1.56, 0.36),
            (-1.80, 1.36, 1.58, 0.32), (-2.25, 1.38, 1.56, 0.24)]
    loft(m, [rounded_rect(0, (yb + yt) / 2, hw, (yt - yb) / 2, z, 0.55) for z, yb, yt, hw in seat], 'seat')
    # grab rail
    for sx in (-1, 1):
        polyline_tube(m, [(sx * 0.30, 1.42, -1.70), (sx * 0.34, 1.52, -2.30), (sx * 0.20, 1.52, -2.62)], 0.035, 'black', sides=6)
    # tail light and rear turn signals
    box(m, (-0.16, 1.24, -2.92), (0.16, 1.38, -2.78), 'tail')
    for sx in (-0.34, 0.34):
        box(m, (sx - 0.06, 1.20, -2.86), (sx + 0.06, 1.29, -2.70), 'amber')

    # Rear mudguard + plate holder.
    RA = np.array([0.0, 0.05, -2.4])
    arc_shell(m, RA, 1.14, 95, 165, 0.20, 0.04, 'black')
    box(m, (-0.28, 0.45, -3.62), (0.28, 0.82, -3.56), 'black')

    # Swing arm (black) and twin chrome shocks.
    for sx in (-0.30, 0.30):
        tube(m, (sx, 0.18, -0.45), (sx, 0.05, -2.40), 0.07, 'black', sides=6)
        tube(m, (sx * 1.12, 0.10, -2.15), (sx * 1.15, 0.62, -1.95), 0.075, 'chrome', mat='KapcaiChrome')
        tube(m, (sx * 1.15, 0.62, -1.95), (sx * 1.17, 1.02, -1.80), 0.055, 'black')
    # chain case on the left
    box(m, (-0.42, -0.08, -2.30), (-0.34, 0.24, -0.30), 'black')

    # Exhaust on the right: header under the engine, then an upswept muffler.
    polyline_tube(m, [(0.10, 0.05, 1.18), (0.14, -0.30, 1.05), (0.20, -0.42, 0.55),
                      (0.30, -0.40, -0.40), (0.42, -0.18, -1.00)], 0.06, 'chrome', mat='KapcaiChrome')
    tube(m, (0.43, -0.20, -0.98), (0.47, 0.22, -2.35), 0.15, 'chrome', sides=10, mat='KapcaiChrome', r1=0.12)
    box(m, (0.36, 0.08, -1.95), (0.60, 0.20, -1.20), 'black')               # heat shield
    tube(m, (0.47, 0.22, -2.35), (0.475, 0.235, -2.40), 0.07, 'black', sides=8)

    # Foot pegs (rider and pillion), side stand, kick start.
    for sx in (-1, 1):
        tube(m, (sx * 0.30, -0.05, -0.15), (sx * 0.62, -0.05, -0.15), 0.045, 'black', sides=6)
        tube(m, (sx * 0.30, 0.25, -1.45), (sx * 0.55, 0.25, -1.45), 0.035, 'black', sides=6)
    tube(m, (0.36, 0.10, -0.10), (0.50, 0.30, -0.45), 0.03, 'chrome', sides=5, mat='KapcaiChrome')
    return m


# ---------------------------------------------------------------- wheels
def ring_loft(mesh, profile, segs, col, mat='KapcaiPaint'):
    """Revolve a closed (x, r) profile around the x axis; faces oriented away from the tube centre."""
    prof = np.asarray(profile, float)
    pc = prof.mean(0)
    for i in range(segs):
        a0 = 2 * math.pi * i / segs
        a1 = 2 * math.pi * (i + 1) / segs
        for k in range(len(prof)):
            p, q = prof[k], prof[(k + 1) % len(prof)]

            def P(pt, a):
                return (pt[0], pt[1] * math.sin(a), pt[1] * math.cos(a))
            am = (a0 + a1) / 2
            ref = (pc[0], pc[1] * math.sin(am), pc[1] * math.cos(am))
            mesh.quad(P(p, a0), P(q, a0), P(q, a1), P(p, a1), col, ref=ref, mat=mat)


def build_wheel(radius, half_w, rear):
    m = Mesh()
    segs = 28
    tyre_h = 0.21
    rr = radius - tyre_h
    ring_loft(m, [(-half_w * 0.75, rr), (-half_w, rr + tyre_h * 0.45), (-half_w * 0.8, radius - 0.03),
                  (0.0, radius), (half_w * 0.8, radius - 0.03), (half_w, rr + tyre_h * 0.45),
                  (half_w * 0.75, rr)], segs, 'tyre')
    rim_w = half_w * 0.72
    ring_loft(m, [(-rim_w, rr - 0.07), (-rim_w, rr + 0.01), (rim_w, rr + 0.01), (rim_w, rr - 0.07)], segs, 'rim')
    # 5 spoke mag wheel
    hub_r = 0.30 if rear else 0.16
    for i in range(5):
        a = 2 * math.pi * i / 5
        d = np.array([0, math.sin(a), math.cos(a)])
        side = np.array([0, math.cos(a), -math.sin(a)])
        p0 = d * (hub_r * 0.8)
        p1 = d * (rr - 0.05)
        w0, w1 = 0.07, 0.045
        t = 0.05
        pts = []
        for xs in (-t, t):
            pts += [p0 + side * w0 + [xs, 0, 0], p0 - side * w0 + [xs, 0, 0],
                    p1 - side * w1 + [xs, 0, 0], p1 + side * w1 + [xs, 0, 0]]
        c = sum(pts) / 8.0
        for f in ((0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)):
            m.quad(*[pts[j] for j in f], 'rim', ref=c)
    # hub
    hub = Mesh()
    tube(hub, (-half_w * 0.9, 0, 0), (half_w * 0.9, 0, 0), hub_r, 'hub', sides=12)
    m.extend(hub)
    if rear:
        # sprocket on the left
        tube(m, (-half_w * 0.95 - 0.04, 0, 0), (-half_w * 0.95, 0, 0), 0.36, 'black', sides=16)
    else:
        # disc brake on the left
        tube(m, (-half_w * 0.9 - 0.03, 0, 0), (-half_w * 0.9, 0, 0), 0.46, 'disc', sides=16, mat='KapcaiChrome')
    return m


# ---------------------------------------------------------------- output
MTL = """# Rempit! Kapcai 125 (generated by tools/models/gen_kapcai.py)
newmtl KapcaiPaint
Ns 20
Ka 0.100000 0.100000 0.100000
Kd 0.900000 0.900000 0.900000
Ks 0.700000 0.700000 0.700000
Ni 1.000000
d 1.000000
illum 2
map_Kd kapcai.png

newmtl KapcaiChrome
Ns 60
Ka 0.150000 0.150000 0.150000
Kd 0.900000 0.900000 0.900000
Ks 1.000000 1.000000 1.000000
Ni 1.000000
d 1.000000
illum 2
map_Kd kapcai.png
"""


def write_obj(mesh, name, mtl_name):
    path = os.path.join(OUT, name + '.obj')
    lines = ['# Rempit! Kapcai 125 (generated by tools/models/gen_kapcai.py)', 'mtllib ' + mtl_name]
    vidx = {}
    verts = []
    for n in NAMES:
        u, v = swatch_uv(n)
        lines.append('vt %.6f %.6f' % (u, v))
    faces_by_mat = {}
    normals = []
    for a, b, c, col, mat in mesh.tris:
        ids = []
        for p in (a, b, c):
            key = tuple(np.round(p, 5))
            if key not in vidx:
                vidx[key] = len(verts) + 1
                verts.append(key)
            ids.append(vidx[key])
        n = np.cross(b - a, c - a)
        n = n / np.linalg.norm(n)
        normals.append(n)
        faces_by_mat.setdefault(mat, []).append((ids, NAMES.index(col) + 1, len(normals)))
    body = ['v %.5f %.5f %.5f' % v for v in verts]
    body += ['vn %.4f %.4f %.4f' % tuple(n) for n in normals]
    for mat, faces in faces_by_mat.items():
        # ObjLoaderEx keys materials by object, so each material needs its own 'o' block.
        body.append('o %s_%s' % (name, mat))
        body.append('usemtl ' + mat)
        body.append('s off')
        for ids, t, ni in faces:
            body.append('f ' + ' '.join('%d/%d/%d' % (i, t, ni) for i in ids))
    with open(path, 'w', newline='\n') as f:
        f.write('\n'.join(lines[:2] + body[:len(verts)] + lines[2:] + body[len(verts):]) + '\n')
    return len(mesh.tris)


def main():
    os.makedirs(OUT, exist_ok=True)
    write_png(os.path.join(OUT, 'kapcai.png'))
    with open(os.path.join(OUT, 'kapcai.mtl'), 'w', newline='\n') as f:
        f.write(MTL)
    counts = {
        'kapcaiBody': write_obj(build_body(), 'kapcaiBody', 'kapcai.mtl'),
        'kapcaiFrontWheel': write_obj(build_wheel(0.95, 0.12, False), 'kapcaiFrontWheel', 'kapcai.mtl'),
        'kapcaiRearWheel': write_obj(build_wheel(1.0, 0.15, True), 'kapcaiRearWheel', 'kapcai.mtl'),
    }
    for k, v in counts.items():
        print('%s: %d triangles' % (k, v))


if __name__ == '__main__':
    sys.exit(main())
