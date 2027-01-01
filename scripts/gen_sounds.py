#!/usr/bin/env python3
"""Generate the synthesized sound effects for Dress Up Animals
(给小熊穿衣服) - pure Python stdlib, reproducible, no external files.

Outputs into app/src/main/res/raw/:
  pop.wav    - light bubble pop ("啵") when a garment is picked up
  ding.wav   - bright two-note chime ("叮") when a garment snaps on
  boing.wav  - springy bounce when a garment springs home (never scary)
  sparkle.wav- rising glitter arpeggio for the star rain
  fanfare.wav- four-note celebration for the big finale
  tap.wav    - tiny tick on menu taps

Voice lines are NOT here - they come from scripts/gen_voice.py (MiMo TTS).
"""
import math
import os
import struct
import wave

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def write_wav(name, samples):
    with wave.open(os.path.join(OUT, name), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(
            b"".join(
                struct.pack("<h", max(-32767, min(32767, int(s * 32767))))
                for s in samples
            )
        )


def _noise(dur, seed=0x0C11CA7E):
    """Deterministic white noise in [-1, 1]."""
    n = int(SR * dur)
    rnd = seed

    def nxt():
        nonlocal rnd
        rnd = (rnd * 1103515245 + 12345) & 0x7FFFFFFF
        return rnd / 0x3FFFFFFF - 1.0

    return [nxt() for _ in range(n)], n


def _tone(freq, dur, amp=0.6, decay=6.0, harmonics=((2, 0.25), (3, 0.08))):
    """Decaying sine tone with a couple of light harmonics."""
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = math.exp(-decay * t) * min(1.0, t / 0.004)
        s = math.sin(2 * math.pi * freq * t)
        for h, ha in harmonics:
            s += ha * math.sin(2 * math.pi * freq * h * t)
        out.append(amp * env * s)
    return out


def pop(dur=0.13):
    """Bubble pop: a quick upward sine chirp with a tiny noise tick."""
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        f = 620 + 520 * (t / dur)
        env = math.sin(math.pi * min(1.0, t / dur)) ** 1.2
        out.append(0.65 * env * math.sin(2 * math.pi * f * t))
    noise, nn = _noise(0.012, 0x51A0)
    for i in range(nn):
        out[i] += 0.25 * noise[i] * (1 - i / nn)
    return out


def ding():
    """Bright two-note chime (G5 -> C6)."""
    a = _tone(784, 0.22, amp=0.55, decay=9)
    b = _tone(1046.5, 0.42, amp=0.6, decay=6)
    out = a + [0.0] * int(SR * 0.02)
    out += b
    fade = int(SR * 0.02)
    for i in range(fade):
        out[-fade + i] *= 1 - i / fade
    return out


def boing(dur=0.32):
    """Springy bounce: wobbly pitch sweep down, rubbery vibrato."""
    n = int(SR * dur)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / SR
        f = 300 * math.exp(-2.2 * t) + 110
        f *= 1 + 0.12 * math.sin(2 * math.pi * 17 * t)
        phase += 2 * math.pi * f / SR
        env = math.sin(math.pi * min(1.0, t / dur)) ** 1.3
        out.append(0.5 * env * math.sin(phase))
    return out


def sparkle():
    """Rising glitter arpeggio for the star rain (C6 E6 G6 C7)."""
    notes = [1046.5, 1318.5, 1568, 2093]
    out = []
    step = int(SR * 0.09)
    for k, f in enumerate(notes):
        tone = _tone(f, 0.30, amp=0.42, decay=8, harmonics=((2, 0.18),))
        start = k * step
        total = start + len(tone)
        if len(out) < total:
            out += [0.0] * (total - len(out))
        for i, s in enumerate(tone):
            out[start + i] += s
    return out


def fanfare():
    """Four-note celebration (C6 E6 G6 C7), slightly longer notes."""
    notes = [(1046.5, 0.20), (1318.5, 0.20), (1568, 0.20), (2093, 0.55)]
    out = []
    for f, d in notes:
        tone = _tone(f, d + 0.12, amp=0.5, decay=5, harmonics=((2, 0.22), (3, 0.07)))
        gap = int(SR * 0.015)
        out += [0.0] * gap
        out += tone
    return out


def tap(dur=0.05):
    """Tiny UI tick: short shaped noise burst."""
    samples, n = _noise(dur, 0x7AB5)
    out = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        lp = 0.3 * samples[i] + 0.7 * lp
        env = math.exp(-38 * t)
        out.append(0.45 * env * lp)
    return out


def normalize(out, peak=0.85):
    m = max(abs(s) for s in out) or 1.0
    return [s / m * peak for s in out]


def main():
    os.makedirs(OUT, exist_ok=True)
    write_wav("pop.wav", normalize(pop()))
    write_wav("ding.wav", normalize(ding()))
    write_wav("boing.wav", normalize(boing()))
    write_wav("sparkle.wav", normalize(sparkle()))
    write_wav("fanfare.wav", normalize(fanfare()))
    write_wav("tap.wav", normalize(tap()))
    print("wrote 6 sound effects ->", os.path.relpath(OUT, os.path.dirname(__file__)))


if __name__ == "__main__":
    main()
