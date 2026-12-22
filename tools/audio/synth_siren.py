#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Synthesizes the police siren loop for Outlaw (GPL-3.0, part of Rempit!).

A slow wail between 600 and 1200 Hz with weak harmonics. Nearly all the energy stays below
2 kHz, so it is easy to pick out next to the engines without being piercing.
The loop holds one sweep and a whole number of cycles, so it is seamless.

Usage: python3 tools/audio/synth_siren.py [output_dir]
"""
import sys
import wave

import numpy as np

SR = 22050
SECONDS = 2.8
RISE = 0.4             # share of the sweep spent rising
LOW, HIGH = 600.0, 1200.0
HARMONICS = ((1, 1.0), (2, 0.16), (3, 0.09))
RMS = 0.22


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/assets/data'
    n = int(SR * SECONDS)
    t = np.arange(n) / n
    sweep = np.where(t < RISE, t / RISE, 1 - (t - RISE) / (1 - RISE))
    sweep = 0.5 - 0.5 * np.cos(np.pi * sweep)
    hz = LOW * (HIGH / LOW) ** sweep
    hz *= round(hz.sum() / SR) / (hz.sum() / SR)
    phase = 2 * np.pi * np.cumsum(hz) / SR
    x = sum(a * np.sin(k * phase) for k, a in HARMONICS)
    x *= 1 - 0.25 * sweep          # the ear is more sensitive at the top of the sweep
    x *= RMS / np.sqrt(np.mean(x * x))
    path = out + '/policeSirenSound.wav'
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(np.round(x * 32767).astype('<i2').tobytes())
    print(path, round(n / SR, 3), 's, peak', round(float(np.abs(x).max()), 3))


if __name__ == '__main__':
    main()
