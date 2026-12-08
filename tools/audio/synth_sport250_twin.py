#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Synthesizes the Sport 250 parallel-twin engine loops (GPL-3.0, part of Rempit!).

A 180 degree crank four-stroke twin fires twice in quick succession and then rests for
540 degrees, which gives the uneven "brap-brap ... brap-brap" beat that separates it from
the inline-four (engineSound*.wav) and the two-stroke Kapcai (kapcai*.wav).

Each loop is a whole number of 720 degree engine cycles, so it repeats without a click.
The game shifts pitch at runtime; pitch 1.0 of the exhaust loop equals ~6000 rpm.

Usage: python3 tools/audio/synth_sport250_twin.py [output_dir]
"""
import sys
import wave

import numpy as np

SR = 22050
RNG = np.random.default_rng(250)


def bandpass_noise(n, lo, hi):
    spec = np.fft.rfft(RNG.standard_normal(n))
    f = np.fft.rfftfreq(n, 1.0 / SR)
    spec[(f < lo) | (f > hi)] = 0
    out = np.fft.irfft(spec, n)
    return out / (np.max(np.abs(out)) + 1e-9)


def pulse(length, body_hz, ring_hz, decay, noise_amt):
    t = np.arange(length) / SR
    env = np.exp(-t / decay)
    attack = np.minimum(1.0, t / 0.0008)
    thump = np.sin(2 * np.pi * body_hz * t) * env
    ring = np.sin(2 * np.pi * ring_hz * t + 0.6) * np.exp(-t / (decay * 0.6))
    noise = bandpass_noise(length, 250, 3200) * env
    return attack * (thump * 0.75 + ring * 0.35 + noise * noise_amt)


def twin_loop(rpm, cycles, body_hz, ring_hz, decay, noise_amt, jitter):
    rev = SR * 60.0 / rpm                # samples per crank revolution
    cycle = int(round(rev * 2))          # 720 degrees
    n = cycle * cycles
    out = np.zeros(n)
    plen = int(cycle * 0.9)
    for c in range(cycles):
        base = c * cycle
        for fire_deg, amp in ((0, 1.0), (180, 0.86)):
            pos = base + int(round(fire_deg / 360.0 * rev)) + int(RNG.integers(-jitter, jitter + 1))
            a = amp * (1.0 + RNG.uniform(-0.12, 0.12))
            p = pulse(plen, body_hz * RNG.uniform(0.97, 1.03), ring_hz, decay, noise_amt) * a
            idx = (pos + np.arange(plen)) % n   # wrap tails so the loop is seamless
            np.add.at(out, idx, p)
    return out


def mech_loop(rpm, cycles):
    """Valve train and cam chain ticking plus gear whine for the crankshaft layer."""
    rev = SR * 60.0 / rpm
    cycle = int(round(rev * 2))
    n = cycle * cycles
    t = np.arange(n) / SR
    whine_hz = round(rpm / 60.0 * 4 * n / SR) * SR / n   # integer cycles per loop
    mod_hz = round(whine_hz / 8 * n / SR) * SR / n
    out = 0.35 * np.sin(2 * np.pi * whine_hz * t) * (0.6 + 0.4 * np.sin(2 * np.pi * mod_hz * t))
    tick_len = int(SR * 0.004)
    for c in range(cycles * 4):
        pos = int(round(c * cycle / 4.0)) % n
        tk = bandpass_noise(tick_len, 2500, 7000) * np.exp(-np.arange(tick_len) / (SR * 0.0012))
        idx = (pos + np.arange(tick_len)) % n
        np.add.at(out, idx, tk * 0.5)
    out += 0.15 * bandpass_noise(n, 800, 4000)
    return out


def lowpass(x, cutoff):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1.0 / SR)
    spec *= 1.0 / (1.0 + (f / cutoff) ** 4)
    return np.fft.irfft(spec, len(x))


def write(path, x, rms_target, peak_limit=0.85):
    x = x - np.mean(x)
    x = x * (rms_target / (np.sqrt(np.mean(x * x)) + 1e-9))
    peak = np.max(np.abs(x))
    if peak > peak_limit:
        x = np.tanh(x / peak_limit) * peak_limit   # soft clip, keeps the loop seamless
    pcm = np.clip(x * 32767, -32768, 32767).astype('<i2')
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    print(path, len(pcm) / SR, 's')


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/assets/data'
    # Exhaust: 6000 rpm, 80 cycles = 1.6 s.
    ex = twin_loop(6000, 80, body_hz=95, ring_hz=410, decay=0.0065, noise_amt=0.45, jitter=3)
    write(out + '/sport250ExhaustSound.wav', lowpass(ex, 2600), 0.24)
    # Idle: 1300 rpm, lumpy, 26 cycles = 2.4 s.
    idle = twin_loop(1300, 26, body_hz=62, ring_hz=240, decay=0.022, noise_amt=0.3, jitter=40)
    write(out + '/sport250IdleSound.wav', lowpass(idle, 1400), 0.13)
    # Crankshaft / mechanical layer at the exhaust reference rpm, 60 cycles = 1.2 s.
    write(out + '/sport250CrankSound.wav', mech_loop(6000, 60), 0.16)


if __name__ == '__main__':
    main()
