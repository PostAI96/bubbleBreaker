#!/usr/bin/env python3
"""Generate clean placeholder 16-bit 22050Hz mono PCM WAV sound effects for Bubble Breaker.

Creates:
  - Base game sounds in app/src/main/res/raw/
    (select.wav, nav.wav, pop.wav, woopop.wav, undo.wav, gameover.wav, clear.wav)
  - Themed system sound placeholders in app/src/main/assets/sounds/{ppc2003,wm5,wm6}/
    (Default.wav, notify.wav, MenuPop.wav, hwandsw.wav, msgbox.wav)
"""

from pathlib import Path
import math
import struct
import wave

SAMPLE_RATE = 22050
MAX_AMP = 0.65


def write_wav(path: Path, samples: list[float]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for s in samples:
            clamped = max(-1.0, min(1.0, s))
            frames.extend(struct.pack("<h", int(clamped * 32767)))
        wf.writeframes(bytes(frames))


def sine_sweep(f_start: float, f_end: float, duration_s: float, amp: float = MAX_AMP) -> list[float]:
    n = int(SAMPLE_RATE * duration_s)
    out: list[float] = []
    phase = 0.0
    for i in range(n):
        t = i / max(1, n - 1)
        freq = f_start + (f_end - f_start) * t
        phase += 2.0 * math.pi * freq / SAMPLE_RATE
        env = min(1.0, i / 80.0) * math.exp(-3.5 * t)
        out.append(math.sin(phase) * env * amp)
    return out


def tone_sequence(notes: list[tuple[float, float]], amp: float = MAX_AMP) -> list[float]:
    out: list[float] = []
    for freq, dur in notes:
        n = int(SAMPLE_RATE * dur)
        phase = 0.0
        for i in range(n):
            t = i / max(1, n - 1)
            phase += 2.0 * math.pi * freq / SAMPLE_RATE
            env = min(1.0, i / 120.0) * min(1.0, (n - 1 - i) / 240.0) * (0.55 + 0.45 * (1.0 - t))
            val = (math.sin(phase) + 0.25 * math.sin(2.0 * phase)) * env * amp
            out.append(val)
    return out


def generate_select() -> list[float]:
    return sine_sweep(620.0, 980.0, 0.045, amp=0.55)


def generate_nav() -> list[float]:
    return sine_sweep(480.0, 560.0, 0.025, amp=0.45)


def generate_pop() -> list[float]:
    first = sine_sweep(780.0, 320.0, 0.045, amp=0.6)
    second = sine_sweep(340.0, 1180.0, 0.065, amp=0.7)
    return first + second


def generate_woopop() -> list[float]:
    return tone_sequence([(440.0, 0.07), (587.33, 0.07), (880.0, 0.14)], amp=0.65)


def generate_undo() -> list[float]:
    return sine_sweep(660.0, 330.0, 0.12, amp=0.5)


def generate_gameover() -> list[float]:
    return tone_sequence([(392.0, 0.14), (329.63, 0.14), (261.63, 0.17)], amp=0.55)


def generate_clear() -> list[float]:
    return tone_sequence(
        [(523.25, 0.11), (659.25, 0.11), (783.99, 0.11), (1046.5, 0.27)],
        amp=0.6,
    )


def generate_theme_sounds(pitch_scale: float) -> dict[str, list[float]]:
    return {
        "Default.wav": sine_sweep(190.0 * pitch_scale, 115.0 * pitch_scale, 0.08, amp=0.45),
        "notify.wav": tone_sequence([(520.0 * pitch_scale, 0.06), (660.0 * pitch_scale, 0.09)], amp=0.45),
        "MenuPop.wav": sine_sweep(540.0 * pitch_scale, 760.0 * pitch_scale, 0.03, amp=0.4),
        "hwandsw.wav": sine_sweep(700.0 * pitch_scale, 520.0 * pitch_scale, 0.025, amp=0.4),
        "msgbox.wav": tone_sequence([(440.0 * pitch_scale, 0.09), (330.0 * pitch_scale, 0.12)], amp=0.5),
    }


def main() -> None:
    repo_root = Path(__file__).resolve().parent.parent
    raw_dir = repo_root / "app" / "src" / "main" / "res" / "raw"
    assets_sounds_dir = repo_root / "app" / "src" / "main" / "assets" / "sounds"

    base_effects = {
        "select.wav": generate_select(),
        "nav.wav": generate_nav(),
        "pop.wav": generate_pop(),
        "woopop.wav": generate_woopop(),
        "undo.wav": generate_undo(),
        "gameover.wav": generate_gameover(),
        "clear.wav": generate_clear(),
    }
    for name, samples in base_effects.items():
        target = raw_dir / name
        write_wav(target, samples)
        print(f"Wrote {target} ({len(samples)} samples, {target.stat().st_size} bytes)")

    for folder, scale in (("ppc2003", 1.0), ("wm5", 1.12), ("wm6", 1.25)):
        theme_dir = assets_sounds_dir / folder
        for name, samples in generate_theme_sounds(scale).items():
            target = theme_dir / name
            write_wav(target, samples)
            print(f"Wrote {target} ({len(samples)} samples, {target.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
