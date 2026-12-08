#!/usr/bin/env python3
# Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
# Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
# Licensed under the GNU General Public License v3.0 (see LICENSE).
"""Generates the Rempit! announcer voice lines (combo, superman, wheelie, wikang).

Speech comes from the eSpeak NG engine (pip package `espeakng-loader` ships the library and
voice data for Windows, macOS and Linux). Echo and compression are plain numpy, so no
ffmpeg is needed. Output: app/src/main/assets/data/announcer_<kind>_<n>.wav, mono 22.05 kHz
16-bit PCM. Combo lines get an exaggerated multi-tap echo, stunt lines a short slapback.

Setup:  pip install numpy espeakng-loader
Usage:  python tools/audio/synth_announcer.py [outdir]
"""
import ctypes
import os
import sys
import wave

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'data')
SR = 22050

# (text, espeak voice, pitch 0-99, speed wpm)
LINES = {
    'combo': [
        ('Combo!', 'en-us+m7', 28, 120),
        ('Combo!', 'en-us+m3', 42, 135),
        ('Big combo!', 'en-gb-x-rp+m4', 34, 130),
        ('Combo time!', 'en-us+m5', 24, 125),
    ],
    'superman': [
        ('Superman!', 'en-us+m7', 28, 125),
        ('Super man!', 'en-us+m3', 40, 120),
        ('Superman, yeah!', 'en-gb-x-rp+m4', 32, 140),
        ('Sooper maan!', 'en-us+m5', 22, 115),
    ],
    'wheelie': [
        ('Wheelie!', 'en-us+m7', 30, 125),
        ('Big wheelie!', 'en-us+m3', 42, 135),
        ('Whoa, wheelie!', 'en-gb-x-rp+m4', 34, 135),
        ('Wheelie time!', 'en-us+m5', 24, 125),
    ],
    'wikang': [
        ('Wikang!', 'en-us+m7', 28, 120),
        ('Wee kang!', 'en-us+m3', 40, 120),
        ('Wikang, yeah!', 'en-gb-x-rp+m4', 32, 135),
        ('Wikang style!', 'en-us+m5', 24, 125),
    ],
}

# (delay seconds, gain) taps
COMBO_TAPS = [(0.17, 0.70), (0.34, 0.55), (0.51, 0.42), (0.68, 0.32), (0.85, 0.22), (1.02, 0.14)]
STUNT_TAPS = [(0.075, 0.35), (0.15, 0.18)]

# ---------------------------------------------------------------- eSpeak
_CB = ctypes.CFUNCTYPE(ctypes.c_int, ctypes.POINTER(ctypes.c_short), ctypes.c_int, ctypes.c_void_p)
_chunks = []


def _collect(wav, n, events):
    if wav and n > 0:
        _chunks.append(np.ctypeslib.as_array(wav, shape=(n,)).copy())
    return 0


_cb = _CB(_collect)
_lib = None
_rate = SR


def _init():
    global _lib, _rate
    import espeakng_loader
    _lib = ctypes.CDLL(espeakng_loader.get_library_path())
    _lib.espeak_Initialize.restype = ctypes.c_int
    _lib.espeak_Initialize.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_char_p, ctypes.c_int]
    _lib.espeak_SetSynthCallback.argtypes = [_CB]
    _lib.espeak_SetVoiceByName.argtypes = [ctypes.c_char_p]
    _lib.espeak_SetParameter.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_int]
    _lib.espeak_Synth.argtypes = [ctypes.c_char_p, ctypes.c_size_t, ctypes.c_uint, ctypes.c_int,
                                  ctypes.c_uint, ctypes.c_uint, ctypes.c_void_p, ctypes.c_void_p]
    _rate = _lib.espeak_Initialize(2, 0, espeakng_loader.get_data_path().encode(), 0)  # SYNCHRONOUS
    if _rate <= 0:
        raise RuntimeError('espeak_Initialize failed')
    _lib.espeak_SetSynthCallback(_cb)


def speak(text, voice, pitch, wpm):
    _chunks.clear()
    if _lib.espeak_SetVoiceByName(voice.encode()) != 0:
        raise RuntimeError('unknown voice ' + voice)
    _lib.espeak_SetParameter(1, wpm, 0)    # espeakRATE
    _lib.espeak_SetParameter(2, 190 // 2, 0)  # espeakVOLUME
    _lib.espeak_SetParameter(3, pitch, 0)  # espeakPITCH
    data = text.encode('utf-8') + b'\0'
    _lib.espeak_Synth(data, len(data), 0, 0, 0, 1, None, None)  # espeakCHARS_UTF8 = 1
    if not _chunks:
        raise RuntimeError('no audio for ' + text)
    return np.concatenate(_chunks).astype(np.float64) / 32768.0


# ---------------------------------------------------------------- DSP
def resample(x, src, dst):
    if src == dst:
        return x
    n = int(round(len(x) * dst / src))
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def biquad_hp_lp(x, hp=140.0, lp=7000.0, sr=SR):
    # Simple one-pole filters are enough for voice clean-up.
    a_hp = np.exp(-2 * np.pi * hp / sr)
    y = np.empty_like(x)
    prev_x = prev_y = 0.0
    for i, v in enumerate(x):
        prev_y = a_hp * (prev_y + v - prev_x)
        prev_x = v
        y[i] = prev_y
    a_lp = np.exp(-2 * np.pi * lp / sr)
    out = np.empty_like(y)
    s = 0.0
    for i, v in enumerate(y):
        s = (1 - a_lp) * v + a_lp * s
        out[i] = s
    return out


def compress(x, thresh=0.12, ratio=5.0):
    mag = np.abs(x)
    over = mag > thresh
    g = np.ones_like(x)
    g[over] = (thresh + (mag[over] - thresh) / ratio) / mag[over]
    # smooth gain to avoid clicks
    k = int(0.004 * SR)
    g = np.convolve(g, np.ones(k) / k, mode='same')
    return x * g


def echo(x, taps, tail):
    n = len(x) + int(tail * SR)
    y = np.zeros(n)
    y[:len(x)] += x
    for delay, gain in taps:
        d = int(delay * SR)
        if d < n:
            m = min(len(x), n - d)
            y[d:d + m] += x[:m] * gain
    return y


def render(kind, text, voice, pitch, wpm):
    x = resample(speak(text, voice, pitch, wpm), _rate, SR)
    x = x / max(1e-6, np.max(np.abs(x)))
    x = biquad_hp_lp(x)
    x = compress(x)
    x = np.concatenate([x, np.zeros(int(0.05 * SR))])
    if kind == 'combo':
        y = echo(x, COMBO_TAPS, 1.1)
    else:
        y = echo(x, STUNT_TAPS, 0.25)
    # trim trailing near-silence, then fade out
    idx = np.nonzero(np.abs(y) > 0.003)[0]
    y = y[:idx[-1] + 1] if len(idx) else y
    fade = int(0.04 * SR)
    y[-fade:] *= np.linspace(1, 0, fade)
    y = y / max(1e-6, np.max(np.abs(y))) * 0.9
    return y


def write_wav(path, y):
    pcm = np.clip(y * 32767, -32768, 32767).astype('<i2')
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def main():
    os.makedirs(OUT, exist_ok=True)
    _init()
    for kind, rows in LINES.items():
        for i, (text, voice, pitch, wpm) in enumerate(rows, start=1):
            y = render(kind, text, voice, pitch, wpm)
            path = os.path.join(OUT, 'announcer_%s_%d.wav' % (kind, i))
            write_wav(path, y)
            print('%s  %.2fs  %d bytes' % (os.path.basename(path), len(y) / SR, os.path.getsize(path)))


if __name__ == '__main__':
    main()
