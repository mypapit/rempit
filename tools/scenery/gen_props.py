#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Generates the trackside scenery props for Rempit!

Writes, into app/src/main/assets/data/scenery/:
  prop_palm.obj    coconut palm (Jambatan Pesisir)
  prop_boat.obj    painted fishing boat, floats on the sea (Jambatan Pesisir)
  prop_flyover.obj flyover column and a deck span that runs beside the road (Flyover KL)
  prop_sign.obj    two-sided neon signboard on a pole (Flyover KL)
  prop.mtl         shared material
  prop_atlas.png   shared texture: shading ramps on top, sign panels below

Conventions match data/lamp.obj: +y up, the road runs along z, +x points toward the
road, and the game scales the model by 5. Props are drawn unlit (like the lamps), so
light is baked in: every face samples a horizontal ramp of its colour at a u that
comes from its normal, which gives cheap directional shading for free.
Fictional shop names only.

Needs numpy, Pillow and DejaVu Sans Bold: python3 tools/scenery/gen_props.py
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "data", "scenery")

ATLAS = 512
RAMP_H = 16
LIGHT = np.array([0.45, 0.80, 0.40])
LIGHT = LIGHT / np.linalg.norm(LIGHT)

# Colour ramps, one row each at the top of the atlas.
SWATCHES = [
    ("trunk", (0.55, 0.44, 0.32)),
    ("frond", (0.30, 0.62, 0.22)),
    ("frond_dark", (0.18, 0.42, 0.16)),
    ("coconut", (0.45, 0.36, 0.12)),
    ("hull_blue", (0.12, 0.38, 0.78)),
    ("hull_red", (0.82, 0.16, 0.14)),
    ("hull_yellow", (0.95, 0.78, 0.15)),
    ("hull_white", (0.92, 0.92, 0.88)),
    ("wood", (0.50, 0.34, 0.20)),
    ("concrete", (0.70, 0.69, 0.66)),
    ("concrete_dark", (0.48, 0.47, 0.45)),
    ("metal", (0.38, 0.40, 0.44)),
    ("frame", (0.10, 0.10, 0.12)),
    ("stripe", (0.95, 0.80, 0.10)),
]
SWATCH_ROW = {name: i for i, (name, _) in enumerate(SWATCHES)}

# Sign panels, below the ramps: (text lines, neon colour, background).
PANELS = [
    (["NASI LEMAK", "24 JAM"], (1.0, 0.25, 0.75), (0.08, 0.02, 0.10)),
    (["TEH TARIK", "TURBO"], (0.15, 0.95, 1.0), (0.02, 0.06, 0.10)),
    (["ROTI CANAI", "4X4"], (1.0, 0.58, 0.04), (0.11, 0.03, 0.01)),
    (["KAYA", "PAY LATER"], (0.20, 1.0, 0.43), (0.01, 0.08, 0.05)),
]
PANEL_TOP = 256
PANEL_H = 128


class Mesh:
    def __init__(self):
        self.v, self.vt, self.vn, self.f = [], [], [], []

    def _uv_for(self, swatch, n):
        shade = 0.30 + 0.70 * max(0.0, float(np.dot(n, LIGHT)))
        # Faces pointing down still get some bounce light.
        shade = max(shade, 0.22)
        row = SWATCH_ROW[swatch]
        v_img = (row + 0.5) * RAMP_H / ATLAS
        return (min(0.98, max(0.02, shade)), 1.0 - v_img)

    def tri(self, a, b, c, swatch=None, uvs=None, double=False):
        a, b, c = (np.asarray(p, dtype=np.float64) for p in (a, b, c))
        n = np.cross(b - a, c - a)
        ln = np.linalg.norm(n)
        if ln < 1e-12:
            return
        n = n / ln
        self._emit(a, b, c, n, swatch, uvs)
        if double:
            self._emit(a, c, b, -n, swatch, None if uvs is None else (uvs[0], uvs[2], uvs[1]))

    def _emit(self, a, b, c, n, swatch, uvs):
        base = len(self.v)
        self.v += [a, b, c]
        self.vn.append(n)
        ni = len(self.vn)
        if uvs is None:
            uv = self._uv_for(swatch, n)
            self.vt.append(uv)
            t = len(self.vt)
            self.f.append([(base + 1, t, ni), (base + 2, t, ni), (base + 3, t, ni)])
        else:
            t0 = len(self.vt)
            self.vt += list(uvs)
            self.f.append([(base + 1, t0 + 1, ni), (base + 2, t0 + 2, ni), (base + 3, t0 + 3, ni)])

    def quad(self, a, b, c, d, swatch=None, uvs=None, double=False):
        """Counter-clockwise a, b, c, d seen from the front."""
        if uvs is None:
            self.tri(a, b, c, swatch, double=double)
            self.tri(a, c, d, swatch, double=double)
        else:
            self.tri(a, b, c, uvs=(uvs[0], uvs[1], uvs[2]), double=double)
            self.tri(a, c, d, uvs=(uvs[0], uvs[2], uvs[3]), double=double)

    def box(self, center, size, swatch):
        cx, cy, cz = center
        hx, hy, hz = (s / 2 for s in size)
        p = [np.array([cx + sx * hx, cy + sy * hy, cz + sz * hz]) for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
        # index = (sx>0)*4 + (sy>0)*2 + (sz>0)
        faces = [(4, 6, 7, 5), (0, 1, 3, 2), (2, 3, 7, 6), (0, 4, 5, 1), (1, 5, 7, 3), (0, 2, 6, 4)]
        for a, b, c, d in faces:
            self.quad(p[a], p[b], p[c], p[d], swatch)

    def tube(self, path, radii, swatch, sides=7):
        """Prism along a polyline with a radius per point."""
        rings = []
        for i, (pt, r) in enumerate(zip(path, radii)):
            pt = np.asarray(pt, dtype=np.float64)
            nxt = np.asarray(path[min(i + 1, len(path) - 1)], dtype=np.float64)
            prv = np.asarray(path[max(i - 1, 0)], dtype=np.float64)
            t = nxt - prv
            t /= np.linalg.norm(t)
            up = np.array([1.0, 0, 0]) if abs(t[0]) < 0.9 else np.array([0, 0, 1.0])
            u = np.cross(t, up)
            u /= np.linalg.norm(u)
            w = np.cross(t, u)
            rings.append([pt + r * (math.cos(2 * math.pi * k / sides) * u + math.sin(2 * math.pi * k / sides) * w) for k in range(sides)])
        for i in range(len(rings) - 1):
            for k in range(sides):
                a = rings[i][k]
                b = rings[i][(k + 1) % sides]
                c = rings[i + 1][(k + 1) % sides]
                d = rings[i + 1][k]
                # (u, w, t) is right-handed, so a, b, c, d winds outward.
                self.quad(a, b, c, d, swatch)

    def write(self, name):
        path = os.path.join(OUT, name + ".obj")
        with open(path, "w", newline="\n") as fh:
            fh.write("# Generated by tools/scenery/gen_props.py\nmtllib prop.mtl\no %s\n" % name)
            for p in self.v:
                fh.write("v %.4f %.4f %.4f\n" % tuple(p))
            for t in self.vt:
                fh.write("vt %.5f %.5f\n" % tuple(t))
            for n in self.vn:
                fh.write("vn %.4f %.4f %.4f\n" % tuple(n))
            fh.write("usemtl Prop\ns off\n")
            for f in self.f:
                fh.write("f " + " ".join("%d/%d/%d" % c for c in f) + "\n")
        print("wrote %s (%d tris)" % (name, len(self.f)))


# ---------------------------------------------------------------- models

def palm():
    m = Mesh()
    # Trunk leans toward the road and curves back up, like shoreline coconut palms.
    path, radii = [], []
    for i in range(9):
        t = i / 8
        path.append((0.55 * math.sin(t * 1.9) - 0.1, t * 4.0, 0.0))
        radii.append(0.16 - 0.06 * t)
    m.tube(path, radii, "trunk", sides=6)
    top = np.array(path[-1])
    # Fronds: drooping strips with a midrib fold.
    for k in range(9):
        ang = 2 * math.pi * k / 9 + 0.3
        d = np.array([math.cos(ang), 0, math.sin(ang)])
        side = np.cross(d, [0, 1, 0])
        length = 1.9 + 0.3 * ((k * 7) % 3) / 2
        pts = []
        for s in range(6):
            t = s / 5
            pts.append(top + d * length * t + np.array([0, 0.35 * t - 1.1 * t * t, 0]))
        sw = "frond" if k % 2 == 0 else "frond_dark"
        for s in range(5):
            w0 = 0.32 * math.sin(math.pi * (s / 5) * 0.9 + 0.15)
            w1 = 0.32 * math.sin(math.pi * ((s + 1) / 5) * 0.9 + 0.15)
            a, b = pts[s], pts[s + 1]
            lift = np.array([0, 0.06, 0])
            m.quad(a + lift, b + lift, b + side * w1, a + side * w0, sw, double=True)
            m.quad(a + lift, a - side * w0, b - side * w1, b + lift, sw, double=True)
    for k in range(4):
        ang = 2 * math.pi * k / 4
        m.box(top + np.array([0.18 * math.cos(ang), -0.25, 0.18 * math.sin(ang)]), (0.2, 0.2, 0.2), "coconut")
    m.write("prop_palm")


def boat():
    m = Mesh()
    # Hull: tapered box, pointed bow (+z), squared stern. Waterline at y = -0.2 (sea level).
    y0, y1 = -0.35, 0.15
    stations = [(-1.6, 0.55), (-0.8, 0.62), (0.4, 0.58), (1.2, 0.38), (1.8, 0.02)]
    for i in range(len(stations) - 1):
        z0, w0 = stations[i]
        z1, w1 = stations[i + 1]
        for s in (-1, 1):
            a = (s * w0 * 0.75, y0, z0)
            b = (s * w1 * 0.75, y0, z1)
            c = (s * w1, y1, z1)
            d = (s * w0, y1, z0)
            m.quad(a, b, c, d, "hull_blue", double=True)
            # Painted stripe along the gunwale.
            e = (s * w0 * 1.01, y1 - 0.08, z0)
            f = (s * w1 * 1.01, y1 - 0.08, z1)
            g = (s * w1 * 1.01, y1, z1)
            h = (s * w0 * 1.01, y1, z0)
            m.quad(e, f, g, h, "hull_red", double=True)
        m.quad((-w0, y1 - 0.05, z0), (w0, y1 - 0.05, z0), (w1, y1 - 0.05, z1), (-w1, y1 - 0.05, z1), "wood", double=True)
    m.quad((-0.55, y1, -1.6), (-0.41, y0, -1.6), (0.41, y0, -1.6), (0.55, y1, -1.6), "hull_yellow", double=True)
    # Wheelhouse and mast.
    m.box((0, 0.45, -0.6), (0.7, 0.6, 0.8), "hull_white")
    m.box((0, 0.78, -0.6), (0.8, 0.06, 0.9), "hull_red")
    m.tube([(0, 0.1, 0.5), (0, 1.6, 0.5)], [0.04, 0.03], "wood", sides=5)
    m.write("prop_boat")


def flyover():
    m = Mesh()
    # Column 8 model units out from its anchor, deck spanning one track segment (16 units)
    # with overlap so neighbouring spans meet on gentle curves.
    m.box((0, 2.4, 0), (1.0, 4.8, 1.0), "concrete")
    m.box((0, 4.95, 0), (3.6, 0.5, 1.2), "concrete_dark")
    m.box((0, 5.45, 0), (3.4, 0.5, 17.6), "concrete")
    # Parapets with a yellow line so the deck reads at speed.
    for s in (-1, 1):
        m.box((s * 1.6, 5.9, 0), (0.2, 0.4, 17.6), "concrete_dark")
        m.box((s * 1.71, 5.75, 0), (0.02, 0.08, 17.6), "stripe")
    m.write("prop_flyover")


def sign():
    m = Mesh()
    m.tube([(0, 0, 0), (0, 5.0, 0)], [0.12, 0.10], "metal", sides=6)
    m.box((0, 5.0, 0), (0.25, 0.25, 0.25), "metal")
    # Board faces +x (toward the road) and -x. Panel uv rects from the atlas.
    w, h = 3.2, 1.6
    cy = 5.9
    # Both faces use tile zero. TrackProps offsets each instance in the vertex shader.
    for side in (1, -1):
        x = side * 0.09
        top_v = 1.0 - (PANEL_TOP + 1) / ATLAS
        bot_v = 1.0 - (PANEL_TOP + PANEL_H - 1) / ATLAS
        # Seen from +x the right edge is -z; seen from -x it is +z.
        zl, zr = (w / 2, -w / 2) if side > 0 else (-w / 2, w / 2)
        a = (x, cy - h / 2, zl)
        b = (x, cy - h / 2, zr)
        c = (x, cy + h / 2, zr)
        d = (x, cy + h / 2, zl)
        left, right = 1 / ATLAS, 0.5 - 1 / ATLAS
        uvs = ((left, bot_v), (right, bot_v), (right, top_v), (left, top_v))
        # Front face must point along +x for side 1 and -x for side -1.
        n = np.cross(np.subtract(b, a), np.subtract(c, a))
        if n[0] * side > 0:
            m.quad(a, b, c, d, uvs=uvs)
        else:
            m.quad(a, d, c, b, uvs=(uvs[0], uvs[3], uvs[2], uvs[1]))
    m.box((0, cy, 0), (0.16, h + 0.2, w + 0.2), "frame")
    m.write("prop_sign")


# ---------------------------------------------------------------- atlas and material

def atlas():
    img = np.zeros((ATLAS, ATLAS, 3))
    u = np.linspace(0, 1, ATLAS)
    for i, (_, col) in enumerate(SWATCHES):
        ramp = (0.15 + 0.95 * u)[:, None] * np.array(col)[None, :]
        img[i * RAMP_H:(i + 1) * RAMP_H, :, :] = np.clip(ramp, 0, 1)[None, :, :]
    pil = Image.fromarray((img * 255).astype(np.uint8), "RGB")
    draw = ImageDraw.Draw(pil)
    for p, (lines, neon, bg) in enumerate(PANELS):
        x0 = (p % 2) * (ATLAS // 2)
        y0 = PANEL_TOP + (p // 2) * PANEL_H
        box = (x0, y0, x0 + ATLAS // 2 - 1, y0 + PANEL_H - 1)
        bgc = tuple(int(c * 255) for c in bg)
        nc = tuple(int(c * 255) for c in neon)
        draw.rectangle(box, fill=bgc)
        draw.rectangle((box[0] + 4, box[1] + 4, box[2] - 4, box[3] - 4), outline=nc, width=4)
        for li, text in enumerate(lines):
            for size in range(46, 22, -1):
                font = ImageFont.truetype("DejaVuSans-Bold.ttf", size)
                l, t, r, b = font.getbbox(text)
                if r - l <= 224:
                    break
            tx = x0 + (ATLAS // 2 - l - r) // 2
            ty = y0 + 39 + li * 50 - (t + b) // 2
            # Soft glow under the letters, then the bright core.
            glow = tuple(int(c * 0.5) for c in nc)
            for dx, dy in ((-2, 0), (2, 0), (0, -2), (0, 2)):
                draw.text((tx + dx, ty + dy), text, font=font, fill=glow)
            draw.text((tx, ty), text, font=font, fill=tuple(min(255, int(c * 0.6 + 110)) for c in nc))
    pil.save(os.path.join(OUT, "prop_atlas.png"), optimize=True)
    with open(os.path.join(OUT, "prop.mtl"), "w", newline="\n") as fh:
        fh.write("# Generated by tools/scenery/gen_props.py\nnewmtl Prop\nNs 100\nKa 1 1 1\nKd 0 0 0\nKs 0 0 0\nd 1\nillum 2\nmap_Kd prop_atlas.png\n")


def main():
    os.makedirs(OUT, exist_ok=True)
    atlas()
    palm()
    boat()
    flyover()
    sign()


if __name__ == "__main__":
    main()
