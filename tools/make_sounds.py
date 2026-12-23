#!/usr/bin/env python3
"""Makes the alarm sounds of M3 Clock, all written for it. Needs numpy and ffmpeg.

Usage: tools/make_sounds.py
"""
import math
import pathlib
import subprocess

import numpy as np

RATE = 44_100
SILENCE = 0.0001
PEAK = 0.9
OUTPUT = pathlib.Path(__file__).parent.parent / "app/src/main/res/raw"

# length (s), wave, attack (s), level, notes: [start (s), MIDI note, length (s)]
TUNES = {
    "daybreak": (7, "sine", 0.5, 0.34, [
        [0, 57, 4], [0.8, 64, 3.6], [1.6, 69, 3.4], [2.4, 73, 3.2], [3.6, 76, 3], [4.6, 71, 2.4]]),
    "music_box": (4.8, "triangle", 0.004, 0.34, [
        [0, 79, 1.2], [0.3, 83, 1.2], [0.6, 86, 1.2], [1.2, 84, 1.2], [1.5, 81, 1.2], [1.8, 86, 1.4],
        [2.4, 88, 1.2], [2.7, 83, 1.2], [3, 81, 1.2], [3.6, 79, 1.2]]),
    "marimba": (3.2, "sine", 0.003, 0.34, [
        [0, 60, 0.5], [0.2, 67, 0.5], [0.4, 72, 0.5], [0.8, 69, 0.5], [1, 72, 0.5], [1.2, 76, 0.5],
        [1.6, 65, 0.5], [1.8, 72, 0.5], [2, 77, 0.5], [2.4, 74, 0.5]]),
    "piano": (6.4, "triangle", 0.006, 0.34, [
        [0, 53, 2.6], [0, 69, 2], [0.8, 72, 2], [1.6, 55, 2.6], [1.6, 71, 2], [2.4, 74, 2],
        [3.2, 57, 2.6], [3.2, 72, 2], [4, 76, 2], [4.8, 52, 2.2], [4.8, 71, 2]]),
    "pulse": (2, "sawtooth", 0.004, 0.5, [
        [i * 0.25, note, 0.16] for i, note in enumerate([57, 57, 60, 57, 64, 57, 62, 60])]),
    "lift_off": (2.4, "square", 0.004, 0.5, [
        [0, 60, 0.2], [0.15, 64, 0.2], [0.3, 67, 0.2], [0.45, 72, 0.3],
        [0.9, 62, 0.2], [1.05, 65, 0.2], [1.2, 69, 0.2], [1.35, 74, 0.5]]),
    "old_clock": (2, "triangle", 0.001, 0.5, [[i * 0.07, 93 if i % 2 else 90, 0.14] for i in range(20)]),
    "digital": (1.2, "square", 0.002, 0.5, [[i * 0.16, 84, 0.09] for i in range(4)]),
}

BIRDSONG = 4, [
    [0, 2700], [0.16, 3100], [0.32, 2900], [1.3, 3500], [1.42, 3300], [1.54, 3700], [1.66, 3400],
    [2.7, 2500], [2.95, 2900]]

TIDE = 6


def wave(kind, phase, frequency):
    """A wave without the harmonics that are too high for the sampling rate."""
    if kind == "sine":
        return np.sin(phase)
    total = np.zeros_like(phase)
    for n in range(1, int(RATE / 2 / frequency) + 1):
        if kind == "sawtooth":
            total += np.sin(n * phase) * 2 / math.pi * (-1) ** (n + 1) / n
        elif n % 2 and kind == "square":
            total += np.sin(n * phase) * 4 / math.pi / n
        elif n % 2 and kind == "triangle":
            total += np.sin(n * phase) * 8 / math.pi ** 2 * (-1) ** (n // 2) / n ** 2
    return total


def envelope(time, length, level, attack):
    fall = level * (SILENCE / level) ** (np.maximum(time - attack, 0) / (length - attack))
    return np.where(time < attack, SILENCE + (level - SILENCE) * time / attack, fall)


def add(sound, start, voice):
    """The end of the last notes goes over the first ones, as the sound plays in a loop."""
    places = (int(start * RATE) + np.arange(len(voice))) % len(sound)
    np.add.at(sound, places, voice)


def make_tune(length, kind, attack, level, notes):
    sound = np.zeros(int(length * RATE))
    for start, note, duration in notes:
        frequency = 440 * 2 ** ((note - 69) / 12)
        time = np.arange(int(duration * RATE)) / RATE
        voice = wave(kind, 2 * math.pi * frequency * time, frequency)
        add(sound, start, voice * envelope(time, duration, level, attack))
        if kind in ("sine", "triangle"):
            time = time[: len(time) // 2]
            octave = np.sin(4 * math.pi * frequency * time)
            add(sound, start, octave * envelope(time, duration / 2, level / 4, attack))
    return sound


def make_birdsong(length, chirps):
    sound = np.zeros(int(length * RATE))
    time = np.arange(int(0.13 * RATE)) / RATE
    for start, pitch in chirps:
        up = pitch * 1.35 ** (time / 0.05)
        down = pitch * 1.35 * (0.9 / 1.35) ** (np.minimum(time - 0.05, 0.07) / 0.07)
        phase = 2 * math.pi * np.cumsum(np.where(time < 0.05, up, down)) / RATE
        add(sound, start, np.sin(phase) * envelope(time, 0.13, 0.75, 0.015))
    return sound


def make_tide(length):
    """Noise through a filter that opens then closes."""
    count = int(length * RATE)
    noise = np.random.default_rng(1).uniform(-1, 1, count)
    swell = np.interp(np.arange(count) / count, [0, 0.45, 1], [0, 1, 0])
    angle = 2 * math.pi * (350 + 1150 * swell) / RATE
    cosine, alpha = np.cos(angle), np.sin(angle) / (2 * 10 ** (1 / 20))
    sound = np.zeros(count)
    x1 = x2 = y1 = y2 = 0.0
    for i in range(count):
        c, a, x = cosine[i], alpha[i], noise[i]
        y = ((1 - c) / 2 * (x + 2 * x1 + x2) + 2 * c * y1 - (1 - a) * y2) / (1 + a)
        x1, x2, y1, y2 = x, x1, y, y1
        sound[i] = y
    return sound * (0.08 + 0.82 * swell)


def save(name, sound):
    samples = (sound / np.abs(sound).max() * PEAK).astype("<f4").tobytes()
    command = ["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-"]
    command += ["-c:a", "libvorbis", "-q:a", "4", "-fflags", "+bitexact", "-flags:a", "+bitexact"]
    subprocess.run([*command, str(OUTPUT / f"sound_{name}.ogg")], input=samples, check=True)


if __name__ == "__main__":
    for tune, score in TUNES.items():
        save(tune, make_tune(*score))
    save("birdsong", make_birdsong(*BIRDSONG))
    save("tide", make_tide(TIDE))
