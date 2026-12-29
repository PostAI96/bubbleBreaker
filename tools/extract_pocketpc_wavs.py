#!/usr/bin/env python3
"""Extract or copy Pocket PC Bubble Breaker WAV assets into app/src/main/res/raw.

Supports:
  - Pure-Python PE32 .rsrc parser (extracts named WAVE/<RES_NAME>/<LANG> resources
    from Pocket PC bbcbres.dll.0409.mui / BubbleBreaker.exe with zero dependencies).
  - Conversion of 8-bit unsigned PCM WAVs to 16-bit signed mono PCM at 22050 Hz
    via linear interpolation for clean playback in Android SoundPool.
  - Fallback to pefile or raw RIFF/WAVE signature scanning.

Usage:
  python3 tools/extract_pocketpc_wavs.py --exe Standard_Games/BBCBRE~3.004 --out app/src/main/res/raw
  python3 tools/extract_pocketpc_wavs.py --dir /path/to/bb_wavs --out app/src/main/res/raw
"""

from pathlib import Path
import argparse
import io
import shutil
import struct
import sys
import wave

TARGET_SAMPLE_RATE = 22050

# Map lowercase resource/file names to one or more output WAV filenames.
NAME_MAP: dict[str, list[str]] = {
    "bbsel.wav": ["select.wav"],
    "select.wav": ["select.wav"],
    "bbpop.wav": ["pop.wav"],
    "pop.wav": ["pop.wav"],
    "wav_pop": ["select.wav", "pop.wav"],
    "wav_woopop": ["woopop.wav"],
    "bbwoopop.wav": ["woopop.wav"],
    "woopop.wav": ["woopop.wav"],
    "wav_undo": ["undo.wav"],
    "bbundo.wav": ["undo.wav"],
    "undo.wav": ["undo.wav"],
    "bbshift.wav": ["shift.wav"],
    "shift.wav": ["shift.wav"],
    "bbend.wav": ["gameover.wav"],
    "wav_end": ["gameover.wav"],
    "gameover.wav": ["gameover.wav"],
    "bbapplause.wav": ["clear.wav"],
    "wav_highscore": ["clear.wav"],
    "clear.wav": ["clear.wav"],
}


def convert_to_pcm16_mono_22050(raw_wav: bytes) -> bytes:
    """Convert an 8-bit or 16-bit PCM WAV stream to 16-bit mono PCM at 22050 Hz."""
    with wave.open(io.BytesIO(raw_wav), "rb") as reader:
        channels = reader.getnchannels()
        sampwidth = reader.getsampwidth()
        framerate = reader.getframerate()
        nframes = reader.getnframes()
        frames = reader.readframes(nframes)

    if sampwidth == 1:
        # 8-bit unsigned PCM -> normalized floats in [-1.0, 1.0]
        total_samples = len(frames)
        raw_samples = [(b - 128) / 128.0 for b in frames]
    elif sampwidth == 2:
        total_samples = len(frames) // 2
        ints = struct.unpack(f"<{total_samples}h", frames)
        raw_samples = [v / 32768.0 for v in ints]
    else:
        return raw_wav

    # Mix down to mono if multi-channel
    if channels > 1:
        mono: list[float] = []
        for i in range(0, len(raw_samples), channels):
            chunk = raw_samples[i : i + channels]
            mono.append(sum(chunk) / len(chunk))
    else:
        mono = raw_samples

    # Resample with linear interpolation to TARGET_SAMPLE_RATE
    if framerate != TARGET_SAMPLE_RATE and len(mono) > 1:
        ratio = framerate / TARGET_SAMPLE_RATE
        out_len = max(1, int(round(len(mono) / ratio)))
        resampled: list[float] = []
        max_idx = len(mono) - 1
        for i in range(out_len):
            pos = i * ratio
            idx = int(pos)
            frac = pos - idx
            if idx >= max_idx:
                resampled.append(mono[max_idx])
            else:
                resampled.append(mono[idx] * (1.0 - frac) + mono[idx + 1] * frac)
    else:
        resampled = mono

    pcm_bytes = bytearray()
    for s in resampled:
        clamped = max(-1.0, min(1.0, s))
        pcm_bytes.extend(struct.pack("<h", int(round(clamped * 32767.0))))

    buf = io.BytesIO()
    with wave.open(buf, "wb") as writer:
        writer.setnchannels(1)
        writer.setsampwidth(2)
        writer.setframerate(TARGET_SAMPLE_RATE)
        writer.writeframes(bytes(pcm_bytes))
    return buf.getvalue()


def parse_pe32_wave_resources(data: bytes) -> list[tuple[str, bytes]]:
    """Pure-Python PE32 .rsrc parser returning (resource_name, raw_riff_wave) pairs."""
    if data[:2] != b"MZ" or len(data) < 0x40:
        return []
    pe_off = struct.unpack_from("<I", data, 0x3C)[0]
    if pe_off + 24 > len(data) or data[pe_off : pe_off + 4] != b"PE\x00\x00":
        return []

    num_sec = struct.unpack_from("<H", data, pe_off + 6)[0]
    opt_size = struct.unpack_from("<H", data, pe_off + 20)[0]
    opt_off = pe_off + 24
    if opt_off + 120 > len(data):
        return []

    # DataDirectory[2] (IMAGE_DIRECTORY_ENTRY_RESOURCE) in PE32 optional header
    rsrc_rva, _rsrc_size = struct.unpack_from("<II", data, opt_off + 112)
    if rsrc_rva == 0:
        return []

    sec_off = opt_off + opt_size
    sections: list[tuple[int, int, int]] = []
    for i in range(num_sec):
        s = sec_off + i * 40
        if s + 40 > len(data):
            break
        vsize, va, rsize, roff = struct.unpack_from("<IIII", data, s + 8)
        sections.append((va, max(vsize, rsize), roff))

    def rva_to_off(rva: int) -> int | None:
        for va, sz, roff in sections:
            if va <= rva < va + sz:
                return roff + (rva - va)
        return None

    rsrc_base = rva_to_off(rsrc_rva)
    if rsrc_base is None:
        return []

    results: list[tuple[str, bytes]] = []

    def read_dir(off: int, path: list[str]) -> None:
        if off + 16 > len(data):
            return
        named, id_cnt = struct.unpack_from("<HH", data, off + 12)
        for i in range(named + id_cnt):
            e_off = off + 16 + i * 8
            if e_off + 8 > len(data):
                break
            name_or_id, data_or_sub = struct.unpack_from("<II", data, e_off)
            if name_or_id & 0x80000000:
                str_off = rsrc_base + (name_or_id & 0x7FFFFFFF)
                if str_off + 2 > len(data):
                    continue
                slen = struct.unpack_from("<H", data, str_off)[0]
                label = data[str_off + 2 : str_off + 2 + slen * 2].decode(
                    "utf-16le", errors="replace"
                )
            else:
                label = str(name_or_id)

            if data_or_sub & 0x80000000:
                read_dir(rsrc_base + (data_or_sub & 0x7FFFFFFF), path + [label])
            else:
                leaf = rsrc_base + data_or_sub
                if leaf + 8 > len(data):
                    continue
                drva, dsz = struct.unpack_from("<II", data, leaf)
                doff = rva_to_off(drva)
                if doff is None or doff + dsz > len(data):
                    continue
                raw = data[doff : doff + dsz]
                if raw[:4] == b"RIFF" and raw[8:12] == b"WAVE":
                    # path is typically [type, name], label is lang ID
                    res_name = path[1] if len(path) >= 2 else label
                    results.append((res_name.lower(), raw))

    read_dir(rsrc_base, [])
    return results


def copy_from_directory(src_dir: Path, out_dir: Path) -> int:
    out_dir.mkdir(parents=True, exist_ok=True)
    copied = 0
    for item in sorted(src_dir.iterdir()):
        if not item.is_file():
            continue
        targets = NAME_MAP.get(item.name.lower())
        if not targets:
            continue
        for target_name in targets:
            dst = out_dir / target_name
            shutil.copy2(item, dst)
            print(f"Copied {item.name} -> {dst}")
            copied += 1
    return copied


def scan_riff_wavs(data: bytes) -> list[tuple[str, bytes]]:
    """Pure-Python RIFF/WAVE stream scanner (no external dependencies)."""
    found: list[tuple[str, bytes]] = []
    pos = 0
    idx = 0
    while True:
        start = data.find(b"RIFF", pos)
        if start == -1 or start + 12 > len(data):
            break
        riff_size = struct.unpack_from("<I", data, start + 4)[0]
        wave_tag = data[start + 8 : start + 12]
        total_size = riff_size + 8
        if wave_tag == b"WAVE" and 44 <= total_size <= len(data) - start:
            found.append((f"extracted_{idx:02d}.wav", data[start : start + total_size]))
            idx += 1
            pos = start + total_size
        else:
            pos = start + 4
    return found


def extract_with_pefile(exe_path: Path) -> list[tuple[str, bytes]]:
    import pefile  # type: ignore

    pe = pefile.PE(str(exe_path))
    results: list[tuple[str, bytes]] = []
    if not hasattr(pe, "DIRECTORY_ENTRY_RESOURCE"):
        return results

    for entry in pe.DIRECTORY_ENTRY_RESOURCE.entries:
        if not hasattr(entry, "directory"):
            continue
        for sub in entry.directory.entries:
            sub_name = str(sub.name) if sub.name else str(sub.id)
            if not hasattr(sub, "directory"):
                continue
            for leaf in sub.directory.entries:
                data_rva = leaf.data.struct.OffsetToData
                size = leaf.data.struct.Size
                raw = pe.get_data(data_rva, size)
                if raw[:4] == b"RIFF" and raw[8:12] == b"WAVE":
                    results.append((sub_name.lower(), raw))
    return results


def extract_from_exe(exe_path: Path, out_dir: Path) -> int:
    out_dir.mkdir(parents=True, exist_ok=True)
    data = exe_path.read_bytes()

    extracted = parse_pe32_wave_resources(data)
    if extracted:
        print(f"Found {len(extracted)} WAVE resources via pure-Python PE32 .rsrc parser.")
    else:
        try:
            extracted = extract_with_pefile(exe_path)
            if extracted:
                print(f"Found {len(extracted)} WAVE resources via pefile.")
        except ImportError:
            pass
        except Exception as exc:
            print(f"pefile extraction failed ({exc}); falling back to RIFF/WAVE scanner.")

    if not extracted:
        extracted = scan_riff_wavs(data)
        print(f"Found {len(extracted)} embedded RIFF/WAVE streams via signature scan.")

    saved = 0
    for name, payload in extracted:
        lower = name.lower()
        converted = convert_to_pcm16_mono_22050(payload)
        targets = NAME_MAP.get(lower, [f"{lower}.wav" if not lower.endswith(".wav") else lower])
        for target_name in targets:
            dst = out_dir / target_name
            dst.write_bytes(converted)
            with wave.open(io.BytesIO(converted), "rb") as w:
                dur = w.getnframes() / w.getframerate()
            print(
                f"Extracted {name} -> {dst} "
                f"({len(payload)}B orig -> {len(converted)}B 16-bit/{TARGET_SAMPLE_RATE}Hz, {dur:.3f}s)"
            )
            saved += 1
    return saved


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Extract or map original Pocket PC Bubble Breaker WAV assets."
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--exe", type=Path, help="Path to BubbleBreaker.exe or companion DLL/MUI")
    group.add_argument("--dir", type=Path, help="Folder containing extracted bb*.wav files")
    parser.add_argument(
        "--out",
        type=Path,
        default=Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw",
        help="Destination directory for mapped WAV files",
    )
    args = parser.parse_args()

    if args.dir is not None:
        if not args.dir.is_dir():
            print(f"Error: directory not found: {args.dir}", file=sys.stderr)
            return 1
        count = copy_from_directory(args.dir, args.out)
        print(f"Done. Copied {count} file(s).")
        return 0

    if not args.exe.is_file():
        print(f"Error: file not found: {args.exe}", file=sys.stderr)
        return 1
    count = extract_from_exe(args.exe, args.out)
    print(f"Done. Wrote {count} file(s).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
