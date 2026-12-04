"""Generate a short original ExambroDX intro SFX track using only Python stdlib.

The generated WAV is a build artifact under media/audio and is not committed.
No third-party samples, music, or external audio assets are used.
"""
from __future__ import annotations

import math
import random
import wave
from array import array
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "media" / "audio" / "exambrodx_intro_sfx.wav"
SAMPLE_RATE = 48_000
DURATION = 5.9
TOTAL = int(SAMPLE_RATE * DURATION)


def envelope(position: float, attack: float, decay: float) -> float:
    if position < 0 or position > decay:
        return 0.0
    if attack > 0 and position < attack:
        return position / attack
    return math.exp(-5.2 * (position - attack) / max(decay - attack, 1e-6))


def add_tone(buffer: list[float], start: float, length: float,
             start_hz: float, end_hz: float, amplitude: float,
             attack: float = 0.012, decay: float | None = None,
             harmonics: float = 0.18) -> None:
    first = max(0, int(start * SAMPLE_RATE))
    count = min(int(length * SAMPLE_RATE), TOTAL - first)
    if count <= 0:
        return
    decay = length if decay is None else decay
    phase = 0.0
    for offset in range(count):
        t = offset / SAMPLE_RATE
        progress = t / max(length, 1e-6)
        frequency = start_hz + (end_hz - start_hz) * progress
        phase += 2.0 * math.pi * frequency / SAMPLE_RATE
        gain = amplitude * envelope(t, attack, decay)
        sample = math.sin(phase) + harmonics * math.sin(phase * 2.01)
        buffer[first + offset] += gain * sample


def add_noise_sweep(buffer: list[float], start: float, length: float,
                    amplitude: float, seed: int) -> None:
    first = max(0, int(start * SAMPLE_RATE))
    count = min(int(length * SAMPLE_RATE), TOTAL - first)
    rng = random.Random(seed)
    for offset in range(count):
        t = offset / SAMPLE_RATE
        progress = t / max(length, 1e-6)
        # A soft rise and fall creates a short airy transition, not harsh static.
        gain = amplitude * math.sin(math.pi * progress) ** 1.5
        buffer[first + offset] += rng.uniform(-1.0, 1.0) * gain


def main() -> None:
    mix = [0.0] * TOTAL

    # Opening low, rounded impact and a rising airy sweep.
    add_tone(mix, 0.05, 0.72, 92, 48, 0.36, attack=0.008, decay=0.72)
    add_noise_sweep(mix, 0.02, 0.88, 0.075, seed=2204)

    # Small confirmation ticks for the orbit and title reveal.
    add_tone(mix, 1.28, 0.22, 920, 610, 0.13, attack=0.004, decay=0.22)
    add_tone(mix, 2.12, 0.18, 1320, 980, 0.095, attack=0.003, decay=0.18)

    # Warm logo shimmer and final resolving two-note signature.
    add_noise_sweep(mix, 2.85, 0.72, 0.045, seed=2205)
    add_tone(mix, 3.48, 0.46, 660, 990, 0.12, attack=0.02, decay=0.46)
    add_tone(mix, 4.12, 0.72, 523.25, 783.99, 0.16, attack=0.035, decay=0.72)
    add_tone(mix, 4.18, 0.68, 261.63, 392.00, 0.08, attack=0.035, decay=0.68)

    peak = max(max(mix), -min(mix), 1e-9)
    scale = 0.78 / peak
    pcm = array("h", (int(max(-1.0, min(1.0, sample * scale)) * 32767) for sample in mix))
    if pcm.itemsize != 2:
        raise RuntimeError("This Python build does not provide 16-bit array samples")

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUTPUT), "wb") as wav_file:
        wav_file.setnchannels(1)
        wav_file.setsampwidth(2)
        wav_file.setframerate(SAMPLE_RATE)
        wav_file.writeframes(pcm.tobytes())

    print(f"Generated {OUTPUT} ({DURATION:.1f}s, {SAMPLE_RATE} Hz, mono PCM16)")


if __name__ == "__main__":
    main()
