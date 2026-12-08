#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Synthesizes the turbo spool whine loop and the blow-off valve one-shot (GPL-3.0, Rempit!).

turboWhineSound.wav: seamless 1.0 s loop. Compressor whistle (~1.9 kHz at pitch 1.0, with
blade-pass harmonics and a slow beat) over hissing intake air. The game raises its pitch
and volume with boost.
turboBlowOffSound.wav: 0.7 s "pssh-tutu" release, played when the rider lifts off the
throttle with boost built up.

Usage: python3 tools/audio/synth_turbo.py [output_dir]
"""
import sys
import wave

import numpy as np

SR = 22050
RNG = np.random.default_rng(2026)


def shaped_noise(n, lo, hi, tilt=0.0):
    spec = np.fft.rfft(RNG.standard_normal(n))
    f = np.fft.rfftfreq(n, 1.0 / SR)
    spec[(f < lo) | (f > hi)] = 0
    if tilt:
        spec *= np.where(f > 0, (np.maximum(f, 1) / 1000.0) ** tilt, 0)
    out = np.fft.irfft(spec, n)   # FFT noise is periodic, so it loops cleanly
    return out / (np.max(np.abs(out)) + 1e-9)


def loop_hz(hz, n):
    return round(hz * n / SR) * SR / n


def whine(seconds=1.0):
    n = int(SR * seconds)
    t = np.arange(n) / SR
    f0 = loop_hz(1900, n)
    beat = loop_hz(3, n)
    # integer-cycle carrier keeps the loop seamless; wobble is tiny and also periodic
    tone = (np.sin(2 * np.pi * f0 * t) * 0.8
            + np.sin(2 * np.pi * 2 * f0 * t + 0.4) * 0.22
            + np.sin(2 * np.pi * loop_hz(f0 * 1.5, n) * t + 1.1) * 0.10)
    tone *= 0.85 + 0.15 * np.sin(2 * np.pi * beat * t)
    air = shaped_noise(n, 1200, 7000, tilt=0.5) * 0.35
    return tone + air


def blow_off(seconds=0.7):
    n = int(SR * seconds)
    t = np.arange(n) / SR
    env = np.minimum(1.0, t / 0.006) * np.exp(-t / 0.16)
    hiss = shaped_noise(n, 900, 7000, tilt=0.3)
    # sweep the hiss down: crossfade a bright and a darker band
    dark = shaped_noise(n, 300, 2500)
    mix = np.clip(t / seconds * 1.6, 0, 1)
    body = hiss * (1 - mix) + dark * mix * 0.8
    # compressor surge flutter "tu-tu-tu": amplitude chops at ~22 Hz fading in after the pssh
    flutter = 1.0 - 0.55 * np.clip((t - 0.08) / 0.15, 0, 1) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 22 * t)))
    return body * env * flutter


def write(path, x, rms_target, peak_limit=0.85, fade_ms=0):
    x = x - np.mean(x)
    x = x * (rms_target / (np.sqrt(np.mean(x * x)) + 1e-9))
    peak = np.max(np.abs(x))
    if peak > peak_limit:
        x = np.tanh(x / peak_limit) * peak_limit
    if fade_ms:
        k = int(SR * fade_ms / 1000)
        x[-k:] *= np.linspace(1, 0, k)
    pcm = np.clip(x * 32767, -32768, 32767).astype('<i2')
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    print(path, round(len(pcm) / SR, 3), 's')


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/assets/data'
    write(out + '/turboWhineSound.wav', whine(), 0.20)
    write(out + '/turboBlowOffSound.wav', blow_off(), 0.22, fade_ms=40)


if __name__ == '__main__':
    main()
