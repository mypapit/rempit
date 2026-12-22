#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Synthesizes the engine loops and backfires of all three bikes (GPL-3.0, part of Rempit!).

Signal path: combustion pulse train -> exhaust pipe resonances -> asymmetric overdrive -> EQ.
The overdrive fills 500 Hz to 4 kHz, the range a phone speaker can actually play.

Six files per bike (<bike> = kapcai, sport250, superbike):
  <bike>IdleSound      idle, always played at pitch 1
  <bike>ExhaustSound   on throttle, low revs       (recorded at the reference rpm)
  <bike>HighSound      on throttle, near redline   (recorded at HIGH_RATIO x reference)
  <bike>OverrunSound   throttle closed, with pops  (recorded at OVERRUN_RATIO x reference)
  <bike>CrankSound     intake honk and gear whine  (recorded at the reference rpm)
  <bike>BackfireSound  one-shot

HIGH_RATIO and OVERRUN_RATIO must match the constants in MotorcycleSFX.java.
All loop processing is circular and each loop holds whole engine cycles, so loops are seamless.

Usage: python3 tools/audio/synth_engines.py [output_dir]
"""
import sys
import wave
import zlib

import numpy as np

SR = 32000
OS = 4                 # oversampling, keeps overdrive harmonics from aliasing
HIGH_RATIO = 2.0
OVERRUN_RATIO = 1.5

# fires: (crank degrees, strength) within one engine cycle of cycle_deg.
# formants: (Hz, Q, gain) exhaust pipe and silencer resonances.
BIKES = {
    # Two-stroke single on an expansion chamber: thin, ringing and nasal.
    'kapcai': dict(
        rpm=7500, idle_rpm=1700, cycle_deg=360, fires=((0, 1.0),),
        formants=((190, 2.0, 1.0), (720, 3.5, 2.0), (1450, 4.0, 2.4), (2600, 4.0, 1.5)),
        attack=0.00012, decay=0.0011, noise=0.24, drive=3.6, sub=0.8, tilt=0.4, cutoff=6500, presence=(2100, 5.0),
        whine=9.0, pop_hz=1500),
    # 180 degree four-stroke twin: uneven double beat, throaty mid-range.
    'sport250': dict(
        rpm=6000, idle_rpm=1400, cycle_deg=720, fires=((0, 1.0), (180, 0.86)),
        formants=((115, 1.6, 1.2), (430, 2.5, 2.2), (980, 3.0, 1.5), (2300, 3.0, 0.4)),
        attack=0.00018, decay=0.0019, noise=0.12, drive=2.6, sub=1.0, tilt=0.3, cutoff=4200, presence=(900, 3.0),
        whine=11.0, pop_hz=900),
    # Inline four through a race can: firing-order howl over a half-order growl.
    'superbike': dict(
        rpm=5730, idle_rpm=1250, cycle_deg=720,
        fires=((0, 1.0), (180, 0.74), (360, 0.92), (540, 0.66)),
        formants=((105, 1.5, 2.0), (330, 2.0, 2.2), (820, 2.5, 2.0), (1900, 2.5, 0.7)),
        attack=0.00015, decay=0.0016, noise=0.10, drive=2.8, sub=1.4, tilt=0.5, cutoff=4500, presence=(850, 3.0),
        whine=13.0, pop_hz=700),
}


def noise(rng, n, rate, lo, hi):
    """Unit-RMS band-limited noise. FFT noise is periodic, so it loops."""
    f = np.fft.rfftfreq(n, 1.0 / rate)
    spec = np.fft.rfft(rng.standard_normal(n)) * ((f >= lo) & (f <= hi))
    x = np.fft.irfft(spec, n)
    return x / np.sqrt(np.mean(x * x))


def peak(f, hz, q):
    """Resonance magnitude and phase, 1.0 at the centre frequency."""
    r = np.maximum(f, 1e-3) / hz
    return 1.0 / (1.0 + 1j * q * (r - 1.0 / r))


def apply(x, h):
    return np.fft.irfft(np.fft.rfft(x) * h, len(x))


def firing_train(rng, b, rpm, seconds, amp_var, time_var):
    """Circular pulse train, plus the same train used as an envelope for exhaust turbulence."""
    cycle_s = b['cycle_deg'] / 360.0 * 60.0 / rpm
    cycles = max(1, int(round(seconds / cycle_s)))
    n = int(round(cycles * cycle_s * SR)) * OS
    rate = SR * OS
    period = n / cycles
    x = np.zeros(n)
    k = np.arange(int(min(period * 1.5, rate * 0.03)))
    t = k / rate
    p = (1 - np.exp(-t / b['attack'])) * np.exp(-t / b['decay'])
    p /= p.max()
    # the rarefaction that follows the blow-down gives the bark its edge
    p -= 0.45 * np.exp(-((t - 3.2 * b['decay']) / (1.3 * b['decay'])) ** 2)
    for c in range(cycles):
        for deg, amp in b['fires']:
            at = (c + deg / b['cycle_deg'] + rng.normal(0, time_var)) * period
            idx = (int(round(at)) + k) % n
            np.add.at(x, idx, p * amp * (1 + np.clip(rng.normal(0, amp_var), -0.5, 0.5)))
    return x, rate, cycles


def tilt(f, slope):
    """Shelving tilt between 120 Hz and 4 kHz, in dB per octave."""
    return 10 ** (slope * np.log2(np.clip(f, 120, 4000) / 120) / 20)


def exhaust(rng, b, rpm, seconds, drive, amp_var, time_var, noise_amt, bright=1.0, pops=0, sub=1.0, low_cut=30):
    x, rate, _ = firing_train(rng, b, rpm, seconds, amp_var, time_var)
    n = len(x)
    f = np.fft.rfftfreq(n, 1.0 / rate)
    x = x + np.maximum(x, 0) * noise(rng, n, rate, 500, 9000) * noise_amt
    for _ in range(pops):
        at = int(rng.integers(n))
        k = np.arange(int(rate * 0.05))
        pop = np.exp(-k / (rate * rng.uniform(0.004, 0.010))) * rng.normal(0, 1, len(k))
        x[(at + k) % n] += pop * rng.uniform(0.6, 1.3)
    h = 0.5 + sum(g * peak(f, hz, q) for hz, q, g in b['formants'])
    x = apply(x, h * tilt(f, 2.0 * bright) * (f > 25))
    x /= np.sqrt(np.mean(x * x))
    bias = 0.35                                    # asymmetric, so even harmonics too
    x = np.tanh(x * drive * 0.5 + bias) - np.tanh(bias)
    hz, db = b['presence']
    eq = 1 + (10 ** (db * bright / 20) - 1) * peak(f, hz, 0.9)
    eq = eq * (1 + sub * b['sub'] * peak(f, 95, 0.9))
    eq = eq * tilt(f, b['tilt'] * bright)
    eq = eq / (1 + (f / (b['cutoff'] * bright)) ** 4) / (1 + (low_cut / np.maximum(f, 1)) ** 2)
    return decimate(apply(x, eq))


def decimate(x):
    n = len(x) // OS
    return np.fft.irfft(np.fft.rfft(x)[:n // 2 + 1], n) / OS


def crank(rng, b, seconds):
    x, rate, cycles = firing_train(rng, b, b['rpm'], seconds, 0.12, 0.002)
    n = len(x)
    f = np.fft.rfftfreq(n, 1.0 / rate)
    honk = apply(x, peak(f, 520, 2.2) + 0.7 * peak(f, 1150, 3.0))
    honk /= np.sqrt(np.mean(honk * honk))
    revs = cycles * b['cycle_deg'] / 360.0
    ph = 2 * np.pi * np.arange(n) / n
    order = round(b['whine'] * revs)
    gear = np.sin(order * ph) + 0.4 * np.sin(2 * order * ph + 0.7)
    gear *= 0.7 + 0.3 * np.sin(revs * ph)
    mix = np.tanh(honk * 1.6) + 0.22 * gear + 0.10 * noise(rng, n, rate, 1500, 7000)
    return decimate(mix)


def backfire(rng, b):
    n = int(SR * 0.42)
    t = np.arange(n) / SR
    out = np.zeros(n)
    f = np.fft.rfftfreq(n, 1.0 / SR)
    for start, amp in ((0.0, 1.0), (0.055, 0.55), (0.125, 0.35)):
        u = np.maximum(t - start, 0)
        on = t >= start
        crack = apply(rng.standard_normal(n), 0.35 + 2.5 * peak(f, b['pop_hz'], 1.2))
        out += on * amp * crack * np.exp(-u / 0.012)
        out += on * amp * 1.8 * np.sin(2 * np.pi * (75 * u + 1.6 * (1 - np.exp(-u / 0.012)))) * np.exp(-u / 0.045)
    out = np.tanh(out * 1.8)
    out[-int(SR * 0.05):] *= np.linspace(1, 0, int(SR * 0.05))
    return out


def level(x, rms, ceiling=0.92):
    """Set loudness, then soft-limit. Memoryless, so loops stay seamless."""
    x = x - np.mean(x)
    x = x * rms / np.sqrt(np.mean(x * x))
    knee = 0.6
    a = np.abs(x)
    soft = knee + (ceiling - knee) * np.tanh((a - knee) / (ceiling - knee))
    return np.where(a > knee, np.sign(x) * soft, x)


def write(path, x):
    pcm = np.round(x * 32767).astype('<i2')
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    print(path, round(len(pcm) / SR, 3), 's')


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'app/src/main/assets/data'
    for name, b in BIKES.items():
        rng = np.random.default_rng(zlib.crc32(name.encode()))
        d, nz = b['drive'], b['noise']

        def save(kind, x, rms):
            write('%s/%s%sSound.wav' % (out, name, kind), level(x, rms))

        save('Idle', exhaust(rng, b, b['idle_rpm'], 2.4, d * 0.55, 0.20, 0.008, nz * 0.7, 0.8), 0.20)
        save('Exhaust', exhaust(rng, b, b['rpm'], 1.6, d, 0.14, 0.0025, nz), 0.32)
        save('High', exhaust(rng, b, b['rpm'] * HIGH_RATIO, 1.6, d * 1.25, 0.10, 0.0025, nz, 1.1, sub=0.2, low_cut=150), 0.34)
        save('Overrun', exhaust(rng, b, b['rpm'] * OVERRUN_RATIO, 2.4, d * 0.5, 0.30, 0.006, nz * 0.8, 0.7, pops=9), 0.24)
        save('Crank', crank(rng, b, 1.2), 0.20)
        save('Backfire', backfire(rng, b), 0.24)


if __name__ == '__main__':
    main()
