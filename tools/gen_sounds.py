#!/usr/bin/env python3
"""Procedurally generates the original horror sounds (no samples, nothing copied)."""
import os
import subprocess
import sys

import numpy as np
from scipy import signal

SR = 44100
OUT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/devadmins/sounds"
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(666)


def t_(sec):
    return np.arange(int(SR * sec)) / SR


def norm(x, peak):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def bp(x, lo, hi, order=2):
    sos = signal.butter(order, [lo, hi], btype="band", fs=SR, output="sos")
    return signal.sosfilt(sos, x)


def lp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, btype="low", fs=SR, output="sos"), x)


def hp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, btype="high", fs=SR, output="sos"), x)


def brown(n):
    x = np.cumsum(rng.standard_normal(n))
    x -= np.linspace(x[0], x[-1], n)
    return x


def fade(x, a=0.01, b=0.05):
    n = len(x)
    na, nb = int(SR * a), int(SR * b)
    env = np.ones(n)
    env[:na] = np.linspace(0, 1, na)
    env[-nb:] = np.linspace(1, 0, nb)
    return x * env


def save(name, x):
    x = np.clip(x, -1, 1)
    raw = (x * 32767).astype("<i2").tobytes()
    path = os.path.join(OUT, name + ".ogg")
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-",
         "-c:a", "libvorbis", "-q:a", "4", path],
        input=raw, check=True)
    print("wrote", path, round(len(x) / SR, 2), "s")


def loopable(x, xf=2.0):
    n = int(SR * xf)
    head, tail = x[:n].copy(), x[-n:].copy()
    w = np.linspace(0, 1, n)
    body = x[: len(x) - n].copy()
    body[:n] = head * w + tail * (1 - w)
    return body


# ---------- drone: dissonant, slowly breathing, very low ----------
def make_drone():
    dur = 36
    t = t_(dur)
    x = np.zeros_like(t)
    for f, a, rate in [(36.7, 1.0, 0.05), (38.9, 0.8, 0.07), (55.0, 0.5, 0.04), (58.3, 0.45, 0.09),
                       (82.4, 0.25, 0.03), (87.3, 0.22, 0.06), (123.5, 0.10, 0.05)]:
        lfo = 0.6 + 0.4 * np.sin(2 * np.pi * rate * t + rng.uniform(0, 6.28))
        x += a * lfo * np.sin(2 * np.pi * f * t + 0.8 * np.sin(2 * np.pi * 0.11 * t))
    wind = bp(brown(len(t)), 60, 420)
    wind *= 0.5 + 0.5 * np.sin(2 * np.pi * 0.08 * t + 1.3) ** 2
    x = x / np.max(np.abs(x)) * 0.6 + norm(wind, 0.5)
    # distant metallic scrape, rare, quiet
    for pos in (7.0, 19.5, 28.0):
        i = int(pos * SR)
        seg = bp(rng.standard_normal(int(SR * 2.4)), 900, 2400)
        seg *= np.hanning(len(seg)) ** 3
        x[i:i + len(seg)] += norm(seg, 0.08)
    x = loopable(x)
    return norm(x, 0.55)


# ---------- spike: ~60 ms very loud burst ----------
def make_spike():
    n = int(SR * 0.09)
    t = np.arange(n) / SR
    burst = rng.standard_normal(n) * 0.6
    burst += np.sin(2 * np.pi * (180 + 5000 * t) * t) * 0.8
    burst += np.sign(np.sin(2 * np.pi * 61 * t)) * 0.9
    env = np.ones(n)
    a = int(SR * 0.002)
    env[:a] = np.linspace(0, 1, a)
    r = int(SR * 0.03)
    env[-r:] = np.linspace(1, 0, r)
    y = np.tanh(burst * 2.2) * env
    return norm(y, 0.98)


# ---------- whispers ----------
def make_whispers():
    dur = 14
    t = t_(dur)
    n = len(t)
    x = np.zeros(n)
    for _ in range(9):
        start = rng.uniform(0.2, dur - 3)
        length = rng.uniform(1.2, 2.6)
        i0, i1 = int(start * SR), int(min(n, (start + length) * SR))
        seg = rng.standard_normal(i1 - i0)
        c = rng.uniform(900, 2600)
        seg = bp(seg, c * 0.7, c * 1.4)
        tt = np.arange(i1 - i0) / SR
        syl = (0.5 + 0.5 * np.sin(2 * np.pi * rng.uniform(3.5, 6.0) * tt)) ** 1.5
        seg *= syl * np.hanning(len(seg))
        x[i0:i1] += seg
    x = norm(x, 0.5)
    return fade(x, 0.3, 0.6)


# ---------- inhuman scream ----------
def make_scream():
    dur = 5.5
    t = t_(dur)
    n = len(t)
    mix = np.zeros(n)
    for k, base in enumerate((330, 523, 247)):
        glide = base * (1 + 0.8 * np.sin(np.pi * t / dur * (1 + 0.3 * k))) * (1 + 0.05 * np.sin(2 * np.pi * (6 + k) * t))
        glide *= np.exp(0.35 * np.sin(2 * np.pi * 0.37 * t + k))
        phase = 2 * np.pi * np.cumsum(glide) / SR
        src = signal.sawtooth(phase) + 0.4 * signal.square(phase * 1.01)
        v = bp(src, 500, 900) + 0.8 * bp(src, 1400, 2300) + 0.5 * bp(src, 2800, 3600)
        v += 0.35 * bp(rng.standard_normal(n), 3000, 9000)
        env = np.clip(np.sin(np.pi * t / dur), 0, 1) ** 0.6
        mix += v * env * (0.9 - 0.2 * k)
    mix = np.tanh(norm(mix, 1.0) * 3.0)
    return fade(norm(mix, 0.9), 0.05, 0.4)


# ---------- heartbeat ----------
def thump(freq, dur, amp):
    n = int(SR * dur)
    t = np.arange(n) / SR
    return amp * np.sin(2 * np.pi * (freq - 40 * t / dur) * t) * np.exp(-t * 28)


def make_heartbeat():
    dur = 8.0
    x = np.zeros(int(SR * dur))
    beat = 60 / 52
    pos = 0.1
    while pos < dur - 1:
        for off, f, a in ((0.0, 62, 1.0), (0.32, 52, 0.7)):
            s = thump(f, 0.35, a)
            i = int((pos + off) * SR)
            x[i:i + len(s)] += s[: len(x) - i]
        pos += beat
    return norm(lp(x, 160), 0.8)


# ---------- knocks ----------
def make_knock():
    x = np.zeros(int(SR * 3.2))
    for pos in (0.2, 0.75, 1.3):
        n = int(SR * 0.25)
        t = np.arange(n) / SR
        s = (np.sin(2 * np.pi * 95 * t) + 0.5 * bp(rng.standard_normal(n), 120, 700)) * np.exp(-t * 20)
        i = int(pos * SR)
        x[i:i + n] += s
    return norm(x, 0.85)


# ---------- digital glitch / static ----------
def make_static():
    dur = 2.4
    n = int(SR * dur)
    x = np.zeros(n)
    pos = 0
    while pos < n:
        ln = int(SR * rng.uniform(0.01, 0.12))
        kind = rng.integers(0, 3)
        if kind == 0:
            seg = rng.standard_normal(ln) * 0.5
        elif kind == 1:
            seg = np.sign(np.sin(2 * np.pi * rng.uniform(80, 2500) * np.arange(ln) / SR)) * 0.5
        else:
            seg = np.zeros(ln)
        x[pos:pos + ln] = seg[: n - pos]
        pos += ln
    x = hp(x, 120)
    x *= np.exp(-np.arange(n) / SR * 0.5)
    return norm(x, 0.6)


# ---------- entity appear: swell + low tone ----------
def make_appear():
    dur = 3.5
    t = t_(dur)
    sweep = np.sin(2 * np.pi * (45 + 18 * t) * t)
    shim = bp(rng.standard_normal(len(t)), 2000, 6000) * (t / dur) ** 3
    env = (t / dur) ** 2 * np.exp(-((t - dur) ** 2))
    x = (sweep * 0.9 + shim * 0.5) * env
    return fade(norm(np.tanh(x * 2), 0.8), 0.05, 0.5)


def main():
    save("drone", make_drone())
    save("spike", make_spike())
    save("whispers", make_whispers())
    save("scream", make_scream())
    save("heartbeat", make_heartbeat())
    save("knock", make_knock())
    save("static", make_static())
    save("appear", make_appear())


main()
