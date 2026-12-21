#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Generates the scenery theme textures for Rempit!

Writes, into app/src/main/assets/data/scenery/, for each theme (pesisir, flyover):
  <theme>_sky_front.jpg, _sky_back.jpg, _sky_left.jpg, _sky_right.jpg, _sky_top.jpg
      Skybox faces. Each pixel is mapped back to a 3D view direction using the face
      geometry in data/skybox.obj, so the sky gradient, sun and clouds are seamless
      across faces.
  <theme>_hills.jpg     texture for the distant hills ring (data/hills.obj)
  <theme>_skyline.png   RGBA atlas for the skyline cylinder (data/buildings.obj),
                        8 cells, one per side of the cylinder
  <theme>_lights.png    RGB window light maps, including street_lights.png for Bandar Lama
  <theme>_ground.jpg    tiling ground texture under the track (data/tile.obj)
  <theme>_track.jpg     copy of data/track.jpg with the barrier band repainted:
                        Pesisir gets red and white kerb blocks, Flyover KL gets
                        new asphalt and white chevrons on black with a cyan reflector line

The Pesisir (coastal) ground is built from the original data/sea.png: it is made
seamless and tinted, so the long-unused asset finally gets used.

Deterministic: same script, same pixels. Needs numpy and Pillow:
  python3 tools/scenery/gen_scenery.py
"""
import math
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
DATA = os.path.join(ROOT, "app", "src", "main", "assets", "data")
OUT = os.path.join(DATA, "scenery")

SKY_SIZE = 512


# ---------------------------------------------------------------- noise helpers

def _hash3(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 144665) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h = h ^ (h >> 16)
    return (h & 0xFFFF) / 65535.0


def value_noise3(p, seed):
    """Trilinear value noise. p is (..., 3) float array. Returns values in [0, 1]."""
    pi = np.floor(p).astype(np.int64)
    pf = p - pi
    w = pf * pf * (3.0 - 2.0 * pf)
    out = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                h = _hash3(pi[..., 0] + dx, pi[..., 1] + dy, pi[..., 2] + dz, seed)
                wx = w[..., 0] if dx else 1.0 - w[..., 0]
                wy = w[..., 1] if dy else 1.0 - w[..., 1]
                wz = w[..., 2] if dz else 1.0 - w[..., 2]
                out = out + h * wx * wy * wz
    return out


def fbm3(p, seed, octaves=5, gain=0.5):
    total = 0.0
    amp = 1.0
    norm = 0.0
    for o in range(octaves):
        total = total + value_noise3(p * (2.0 ** o), seed + o * 31) * amp
        norm += amp
        amp *= gain
    return total / norm


def tile_noise2(size, period, seed, octaves=5, gain=0.5):
    """Seamlessly tiling 2D fBm on a size x size grid. period = lattice cells per tile."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float64)
    total = 0.0
    amp = 1.0
    norm = 0.0
    for o in range(octaves):
        cells = int(round(period * (2 ** o)))
        fx = x / size * cells
        fy = y / size * cells
        ix = np.floor(fx).astype(np.int64)
        iy = np.floor(fy).astype(np.int64)
        tx = fx - ix
        ty = fy - iy
        tx = tx * tx * (3 - 2 * tx)
        ty = ty * ty * (3 - 2 * ty)
        def h(a, b):
            return _hash3(a % cells, b % cells, np.zeros_like(a), seed + o * 31)
        v = (h(ix, iy) * (1 - tx) * (1 - ty) + h(ix + 1, iy) * tx * (1 - ty)
             + h(ix, iy + 1) * (1 - tx) * ty + h(ix + 1, iy + 1) * tx * ty)
        total = total + v * amp
        norm += amp
        amp *= gain
    return total / norm


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    t = np.asarray(t)[..., None] if np.ndim(t) else t
    return a * (1 - t) + b * t


def save_jpg(arr, name, quality=90):
    img = Image.fromarray(np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8), "RGB")
    img.save(os.path.join(OUT, name), quality=quality, optimize=True)


def save_png(arr, name):
    mode = "RGBA" if arr.shape[-1] == 4 else "RGB"
    img = Image.fromarray(np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8), mode)
    img.save(os.path.join(OUT, name), optimize=True)


# ---------------------------------------------------------------- skybox geometry

def load_skybox_faces():
    """Returns {material: (origin, du, dv, (u0, v0))} so pos = origin + (u-u0)*du + (v-v0)*dv."""
    verts, uvs = [], []
    faces = {}
    mat = None
    with open(os.path.join(DATA, "skybox.obj")) as f:
        for line in f:
            t = line.split()
            if not t:
                continue
            if t[0] == "v":
                verts.append(np.array([float(c) for c in t[1:4]]))
            elif t[0] == "vt":
                uvs.append(np.array([float(c) for c in t[1:3]]))
            elif t[0] == "usemtl":
                mat = t[1]
            elif t[0] == "f" and mat not in faces:
                idx = [tuple(int(c) - 1 for c in s.split("/")[:2]) for s in t[1:4]]
                (p0, t0), (p1, t1), (p2, t2) = [(verts[a], uvs[b]) for a, b in idx]
                m = np.array([t1 - t0, t2 - t0])  # 2x2: rows are uv deltas
                inv = np.linalg.inv(m)
                dp = np.array([p1 - p0, p2 - p0])  # 2x3
                grad = inv @ dp  # row0 = d pos / du, row1 = d pos / dv
                faces[mat] = (p0, grad[0], grad[1], t0)
    return faces


def face_directions(face, size):
    origin, du, dv, (u0, v0) = face
    row, col = np.mgrid[0:size, 0:size].astype(np.float64)
    u = (col + 0.5) / size
    v = 1.0 - (row + 0.5) / size  # loader flips V: image row 0 is OBJ v = 1
    pos = origin + (u - u0)[..., None] * du + (v - v0)[..., None] * dv
    return pos / np.linalg.norm(pos, axis=-1, keepdims=True)


# ---------------------------------------------------------------- themes

THEMES = {
    "pesisir": dict(
        # Golden hour over the Straits: warm horizon, deep blue zenith, low sun.
        zenith=(0.16, 0.30, 0.62),
        mid=(0.46, 0.55, 0.78),
        horizon=(1.00, 0.72, 0.48),
        below=(0.93, 0.70, 0.55),
        sun_dir=(0.55, 0.17, 0.83),  # Match SkyBox.sunDirectionView and the +Z starting straight.
        sun_color=(1.00, 0.80, 0.50),
        sun_glow=0.58,  # Leave headroom for the real-time solar corona.
        cloud_lit=(1.00, 0.78, 0.62),
        cloud_shadow=(0.45, 0.40, 0.55),
        cloud_cover=0.52,
        cloud_seed=11,
    ),
    "flyover": dict(
        # Hazy KL afternoon (jerebu): pale yellow-grey horizon, washed blue zenith.
        zenith=(0.26, 0.42, 0.68),
        mid=(0.52, 0.60, 0.72),
        horizon=(0.84, 0.81, 0.72),
        below=(0.74, 0.72, 0.66),
        sun_dir=(-0.35, 0.55, -0.76),
        sun_color=(1.00, 0.95, 0.82),
        sun_glow=0.55,
        cloud_lit=(0.97, 0.96, 0.93),
        cloud_shadow=(0.58, 0.60, 0.66),
        cloud_cover=0.47,
        cloud_seed=23,
    ),
}

FACE_FILES = {"Front": "front", "Back": "back", "Left": "left", "Right": "right", "Top": "top"}


def render_sky(theme, d):
    t = THEMES[theme]
    e = d[..., 1]
    zen = np.array(t["zenith"])
    mid = np.array(t["mid"])
    hor = np.array(t["horizon"])
    below = np.array(t["below"])
    col = mix(hor, mid, smoothstep(0.0, 0.25, e))
    col = mix(col, zen, smoothstep(0.2, 0.9, e))
    col = mix(below, col, smoothstep(-0.03, 0.01, e))

    sun = np.array(t["sun_dir"], dtype=np.float64)
    sun /= np.linalg.norm(sun)
    cs = np.clip((d * sun).sum(-1), 0.0, 1.0)
    sun_c = np.array(t["sun_color"])
    glow = (cs ** 8) * 0.35 * t["sun_glow"] + (cs ** 64) * 0.6 * t["sun_glow"]
    disc = smoothstep(0.9990, 0.9996, cs)
    col = col + sun_c * glow[..., None] * smoothstep(-0.05, 0.02, e)[..., None]
    col = mix(col, np.array([1.0, 0.97, 0.9]), disc * smoothstep(-0.01, 0.01, e))

    # Clouds on a flattened dome so they shrink toward the horizon.
    elev = np.clip(e, 0.02, 1.0)
    plane = np.stack([d[..., 0] / elev, d[..., 2] / elev], axis=-1) * 0.9
    p3 = np.stack([plane[..., 0], plane[..., 1], np.full(e.shape, 0.37)], axis=-1)
    n = fbm3(p3 * 1.6, t["cloud_seed"], octaves=6, gain=0.52)
    cover = t["cloud_cover"]
    dens = smoothstep(cover, cover + 0.22, n) * smoothstep(0.03, 0.16, e) * (1 - smoothstep(0.75, 0.98, e) * 0.6)
    light = np.clip(0.5 + 0.9 * (n - cover) + 0.6 * cs, 0, 1)
    ccol = mix(np.array(t["cloud_shadow"]), np.array(t["cloud_lit"]), light)
    ccol = ccol + sun_c * (cs ** 6)[..., None] * 0.35
    col = mix(col, ccol, dens * 0.92)
    return np.clip(col, 0, 1)


def gen_sky(theme, faces):
    for mat, name in FACE_FILES.items():
        d = face_directions(faces[mat], SKY_SIZE)
        save_jpg(render_sky(theme, d), "%s_sky_%s.jpg" % (theme, name))


# ---------------------------------------------------------------- hills ring

def gen_hills(theme):
    size = 512
    n = tile_noise2(size, 6.0, 101 if theme == "pesisir" else 202, octaves=6)
    n2 = tile_noise2(size, 24.0, 303, octaves=3)
    if theme == "pesisir":
        # Jungle-covered islands in sunset haze.
        a = np.array([0.10, 0.26, 0.16])
        b = np.array([0.28, 0.46, 0.26])
        haze = np.array([0.78, 0.60, 0.52])
        col = mix(a, b, smoothstep(0.3, 0.75, n))
        col = mix(col, haze, 0.34 + 0.12 * n2)
    else:
        # Titiwangsa range behind the city, blue-grey with haze.
        a = np.array([0.30, 0.36, 0.40])
        b = np.array([0.46, 0.53, 0.55])
        haze = np.array([0.72, 0.72, 0.68])
        col = mix(a, b, smoothstep(0.3, 0.75, n))
        col = mix(col, haze, 0.32 + 0.15 * n2)
    save_jpg(np.clip(col, 0, 1), "%s_hills.jpg" % theme)


# ---------------------------------------------------------------- skyline atlas

# Cells of data/buildings.png used by data/buildings.obj, as (u0, u1, v0, v1) in OBJ uv.
SKYLINE_CELLS = [
    (0.0, 0.5, 0.14, 0.351), (0.5, 1.0, 0.14, 0.351),
    (0.0, 0.5, 0.3575, 0.569), (0.5, 1.0, 0.3575, 0.569),
    (0.0, 0.5, 0.5725, 0.784), (0.5, 1.0, 0.5725, 0.784),
    (0.0, 0.5, 0.787, 0.998), (0.5, 1.0, 0.787, 0.998),
]


def _rng(seed):
    return np.random.default_rng(seed)


def _draw_rect(img, x0, x1, y0, y1, rgba):
    h, w = img.shape[:2]
    x0, x1 = max(0, int(x0)), min(w, int(x1))
    y0, y1 = max(0, int(y0)), min(h, int(y1))
    if x1 > x0 and y1 > y0:
        img[y0:y1, x0:x1] = rgba


WARM = [(1., .58, .24), (1., .78, .45), (1., .90, .70)]
OFFICE = [(.53, .80, 1.), (.76, .92, 1.), (.86, .87, 1.)]


def gen_street_lights():
    """Place apartment windows inside the original white, blue and teal walls."""
    rgba = np.asarray(Image.open(os.path.join(DATA, "buildings.png")).convert("RGBA"))
    r, g, b, alpha = rgba.astype(float).transpose(2, 0, 1)
    wall = (alpha > 235) & ((b > 175) | ((r == g) & (g == b) & (r >= 115)) | ((b > 90) & (g > 120) & (r < 90)))
    lights = np.zeros((*wall.shape, 3))
    rng = _rng(1977)
    for y in range(3, wall.shape[0] - 4, 8):
        for x in range(2, wall.shape[1] - 5, 7):
            # Leave space around the window so it cannot cross a roof, tree or gap.
            if not wall[y:y+4, x:x+4].all() or rng.random() > .54:
                continue
            palette = WARM if rng.random() < .89 else OFFICE
            lights[y:y+4, x:x+4] = rng.choice(palette) * rng.uniform(.54, 1.)
    # The gold landmark has its own soft architectural floodlighting.
    tower = (alpha > 235) & (r > 145) & (g > 125) & (b < .55 * g)
    lights[tower] = (.82, .47, .09)
    save_png(lights, "street_lights.png")


def _tower(img, rng, x, w, top, base, facade, lit_windows, lights, night, city):
    """Use an independent random stream for lights to preserve the daytime skyline."""
    _draw_rect(lights, x, x + w, top, base, (0, 0, 0))
    office = city and night.random() < .64
    palette = OFFICE if office else WARM
    tint = night.choice(palette)
    _draw_rect(img, x, x + w, top, base, facade + (1.0,))
    win = np.array(facade) * 0.55 + np.array([0.20, 0.24, 0.30]) * 0.45
    step_x = max(3, int(w / max(2, int(w / 6))))
    for wy in range(int(top) + 4, int(base) - 3, 5):
        # Offices light up in groups of floors, apartments room by room.
        occupancy = (.82 if night.random() < .58 else .15) if office else (.48 if city else .32)
        for wx in range(int(x) + 2, int(x + w) - 2, step_x):
            c = win if rng.random() > 0.25 else np.array(lit_windows)
            end = wx + max(1, step_x - 2)
            _draw_rect(img, wx, end, wy, wy + 3, tuple(c) + (1.0,))
            if night.random() < occupancy:
                color = tint if office else night.choice(palette)
                _draw_rect(lights, wx, end, wy, wy + 3, color * night.uniform(.65, 1.))
    if city and base - top > 125:
        trim = (.15, .78, 1.) if office else (1., .62, .22)
        _draw_rect(lights, x + 1, x + w - 1, top + 1, top + 3, trim)


def gen_skyline(theme):
    size = 1024
    img = np.zeros((size, size, 4))
    lights = np.zeros((size, size, 3))
    night = _rng(901 if theme == "flyover" else 902)
    rng = _rng(7 if theme == "pesisir" else 9)
    for ci, (u0, u1, v0, v1) in enumerate(SKYLINE_CELLS):
        x0, x1 = u0 * size, u1 * size
        top_row = (1 - v1) * size  # image row of the cell top
        base = (1 - v0) * size  # image row of the cell bottom (ground line)
        cell_h = base - top_row
        if theme == "pesisir":
            # Low waterfront town, a bridge tower now and then, mostly open sea.
            x = x0 + rng.uniform(0, 40)
            while x < x1 - 10:
                if rng.random() < 0.6:
                    w = rng.uniform(14, 34)
                    h = cell_h * rng.uniform(0.10, 0.32)
                    facade = tuple(np.array([0.62, 0.55, 0.55]) * rng.uniform(0.8, 1.05))
                    _tower(img, rng, x, w, base - h, base, facade, (0.95, 0.85, 0.6), lights, night, False)
                    x += w + rng.uniform(0, 4)
                else:
                    x += rng.uniform(10, 45)
            if ci % 3 == 1:
                # Cable-stayed bridge pylon with stays, far away.
                px = x0 + (x1 - x0) * rng.uniform(0.3, 0.7)
                ph = cell_h * 0.55
                c = (0.55, 0.50, 0.55, 1.0)
                _draw_rect(img, px - 3, px + 3, base - ph, base, c)
                for k in range(1, 7):
                    for s in (-1, 1):
                        ex = px + s * k * 16
                        ey = base - cell_h * 0.08
                        for t in np.linspace(0, 1, 60):
                            yy = (base - ph + 6) * (1 - t) + ey * t
                            xx = px * (1 - t) + ex * t
                            _draw_rect(img, xx, xx + 1, yy, yy + 1, c)
                _draw_rect(img, x0, x1, base - cell_h * 0.08, base - cell_h * 0.06, c)
        else:
            # Dense KL skyline: towers of mixed height, a few with spires.
            x = x0
            while x < x1 - 6:
                w = rng.uniform(14, 40)
                tall = rng.random() < 0.18
                h = cell_h * (rng.uniform(0.6, 0.92) if tall else rng.uniform(0.18, 0.55))
                tone = rng.uniform(0.75, 1.0)
                facade = tuple(np.array(rng.choice([[0.70, 0.74, 0.80], [0.78, 0.76, 0.70], [0.58, 0.66, 0.74]])) * tone)
                _tower(img, rng, x, w, base - h, base, facade, (1.0, 0.86, 0.55), lights, night, True)
                if tall and rng.random() < 0.6:
                    sx = x + w / 2
                    tip = base - h - cell_h * 0.08
                    _draw_rect(lights, sx - 1, sx + 1, tip, tip + 4, (1., .05, .025))
                    _draw_rect(img, sx - 1, sx + 1, base - h - cell_h * 0.08, base - h, facade + (1.0,))
                x += w + rng.uniform(-4, 3)
    save_png(img, "%s_skyline.png" % theme)
    lights[img[..., 3] == 0] = 0
    save_png(lights, "%s_lights.png" % theme)


# ---------------------------------------------------------------- ground

def make_seamless(arr):
    """Cross-fades the image with a half-offset copy so it tiles without visible seams."""
    h, w = arr.shape[:2]
    shifted = np.roll(np.roll(arr, h // 2, axis=0), w // 2, axis=1)
    y, x = np.mgrid[0:h, 0:w].astype(np.float64)
    dx = np.abs(x / (w - 1) - 0.5) * 2
    dy = np.abs(y / (h - 1) - 0.5) * 2
    m = smoothstep(0.55, 1.0, np.maximum(dx, dy))
    return arr * (1 - m[..., None]) + shifted * m[..., None]


def gen_ground(theme):
    if theme == "pesisir":
        sea = np.asarray(Image.open(os.path.join(DATA, "sea.png")).convert("RGB")).astype(np.float64) / 255
        sea = make_seamless(sea)
        # Shift toward the green-teal of the Straits of Malacca and add a sun sparkle.
        luma = sea.mean(-1, keepdims=True)
        teal = mix(np.array([0.04, 0.20, 0.24]), np.array([0.22, 0.55, 0.56]), np.clip(luma[..., 0] * 1.3 - 0.1, 0, 1))
        n = tile_noise2(sea.shape[0], 40.0, 404, octaves=2)
        sparkle = smoothstep(0.80, 0.95, n) * 0.18
        out = np.clip(teal + sparkle[..., None], 0, 1)
        save_jpg(out, "pesisir_ground.jpg")
    else:
        size = 512
        n = tile_noise2(size, 10.0, 505, octaves=6)
        stains = tile_noise2(size, 3.0, 606, octaves=3)
        base = mix(np.array([0.36, 0.36, 0.35]), np.array([0.52, 0.51, 0.49]), n)
        base = base * (1 - 0.25 * smoothstep(0.55, 0.8, stains))[..., None]
        # Concrete slab joints every quarter tile.
        y, x = np.mgrid[0:size, 0:size]
        joint = ((x % 128) < 2) | ((y % 128) < 2)
        base[joint] *= 0.55
        save_jpg(np.clip(base, 0, 1), "flyover_ground.jpg")


# Barrier band of data/track.jpg as sampled by data/track.obj (image pixels, x0, x1, y0, y1).
BARRIER = (24, 586, 722, 1003)


def flyover_asphalt(out):
    # Road UV rectangle in track.obj. Repeat lengthwise, with a padded edge for filtering.
    y, x = np.mgrid[18:668, 37:686]
    u, v = (x - 47.43) / 628.34, (y - 28.23) / 628.34
    rng = np.random.default_rng(125)
    grain = rng.normal(0, .035, (628, 649))[(y - 28) % 628, x - 37]
    phase = 2 * np.pi * v
    rolling = value_noise3(np.stack((u*14, np.sin(phase)*2, np.cos(phase)*2), -1), 87)
    lane = np.abs((u * 3 + .5) % 1 - .5)
    wheel_paths = np.exp(-((lane - .26) / .072)**2)
    tone = .30 + grain + .045 * (rolling - .5) - .024 * wheel_paths
    pavement = tone[..., None] * np.array([.94, .98, 1.04])
    # Three lanes with dashed paint, solid shoulders and amber reflective studs.
    divider = (lane < .014) & (u > .1) & (u < .9)
    edge = abs(abs(u - .5) - .461) < .005
    paint = edge | (divider & ((v * 8 + .25) % 1 < .48))
    pavement[paint] = (.91 + grain[paint, None]) * np.array([1, 1, .97])
    studs = divider & (abs((v * 8 + .25) % 1 - .74) < .023)
    pavement[studs] = (1, .72, .19)
    shade = .56 + .44 * smoothstep(0, .09, np.minimum(u, 1-u))
    out[18:668, 37:686] = np.clip(pavement * shade[..., None], 0, 1)


def gen_barrier(theme):
    src = np.asarray(Image.open(os.path.join(DATA, "track.jpg")).convert("RGB")).astype(np.float64) / 255
    out = src.copy()
    x0, x1, y0, y1 = BARRIER
    band = src[y0:y1, x0:x1]
    # Original chevrons: yellow on black. Their brightness per row gives the barrier's
    # top-to-bottom shading, which the new patterns reuse.
    # Hue test rather than brightness, so the dim lower half still counts as stripe.
    yellow = (band[..., 0] > 0.06) & (band[..., 0] - band[..., 2] > 0.5 * band[..., 0])
    peak = np.where(yellow, band.max(-1), 0).max(1)
    shade = peak / max(1e-6, peak.max())
    for i in range(1, len(shade)):  # rows without stripes inherit the row above
        if shade[i] < 0.05:
            shade[i] = shade[i - 1]
    shade = shade[:, None, None]
    h, w = band.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    if theme == "pesisir":
        # Red and white kerb blocks, the classic coastal road and bridge marking.
        white = ((xx // 32) % 2) == 0
        col = np.where(white[..., None], np.array([0.95, 0.95, 0.92]), np.array([0.82, 0.10, 0.10]))
        edge = (xx % 32) < 2
        col = np.where(edge[..., None], col * 0.6, col)
    else:
        flyover_asphalt(out)
        # Black and white chevrons (JKR flyover style) plus a cyan reflector line.
        stripe = yellow
        col = np.where(stripe[..., None], np.array([0.94, 0.95, 0.96]), np.array([0.05, 0.05, 0.06]))
        line = np.abs(yy - int(h * 0.18)) < 3
        col = np.where(line[..., None], np.array([0.10, 0.90, 1.00]), col)
    out[y0:y1, x0:x1] = np.clip(col * shade, 0, 1)
    save_jpg(out, "%s_track.jpg" % theme, quality=92)


def main():
    os.makedirs(OUT, exist_ok=True)
    gen_street_lights()
    faces = load_skybox_faces()
    for theme in ("pesisir", "flyover"):
        gen_sky(theme, faces)
        gen_hills(theme)
        gen_skyline(theme)
        gen_ground(theme)
        gen_barrier(theme)
        print("wrote", theme)


if __name__ == "__main__":
    sys.exit(main())
