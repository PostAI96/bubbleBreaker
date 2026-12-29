#!/usr/bin/env python3
"""Extract authentic Pocket PC Bubble Breaker color & grayscale sprites from 0bbcbres.003.

Uses only the Python standard library (struct, zlib, collections).
Outputs 20x20 RGBA PNGs to app/src/main/assets/sprites/{color,grayscale}/:
  - {blue,green,purple,red,yellow}.png         (rows 0..19 of spritesheet)
  - burst_{blue,green,purple,red,yellow}.png   (rows 20..39 of spritesheet)

Verified tile order in BUBBLESET_COLOR and BUBBLESET_GRAY (100x74):
  0 -> blue, 1 -> purple, 2 -> green, 3 -> red, 4 -> yellow
"""
import argparse
import collections
import os
from pathlib import Path
import struct
import zlib

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_DLL_PATH = REPO_ROOT / "Standard_Games" / "0bbcbres.003"
DEFAULT_OUT_ROOT = REPO_ROOT / "app" / "src" / "main" / "assets" / "sprites"
TILE_NAMES = ["blue", "purple", "green", "red", "yellow"]
TILE_SIZE = 20
WHITE_THRESHOLD = 248


def parse_rsrc_bitmaps(path, wanted):
    data = open(path, "rb").read()
    pe = struct.unpack_from("<I", data, 0x3C)[0]
    nsects = struct.unpack_from("<H", data, pe + 6)[0]
    opt_sz = struct.unpack_from("<H", data, pe + 20)[0]
    sect_off = pe + 24 + opt_sz

    va0 = roff0 = None
    for i in range(nsects):
        off = sect_off + i * 40
        if data[off : off + 8].rstrip(b"\x00") == b".rsrc":
            va0 = struct.unpack_from("<I", data, off + 12)[0]
            roff0 = struct.unpack_from("<I", data, off + 20)[0]
            break
    if va0 is None:
        raise RuntimeError(".rsrc section not found")

    def read_name(n):
        if n & 0x80000000:
            o = roff0 + (n & 0x7FFFFFFF)
            ln = struct.unpack_from("<H", data, o)[0]
            return data[o + 2 : o + 2 + ln * 2].decode("utf-16le")
        return n

    out = {}

    def walk(dir_off, parts):
        named, idd = struct.unpack_from("<HH", data, dir_off + 12)
        for i in range(named + idd):
            n, d = struct.unpack_from("<II", data, dir_off + 16 + i * 8)
            nm = read_name(n)
            if d & 0x80000000:
                walk(roff0 + (d & 0x7FFFFFFF), parts + [nm])
            else:
                dva, dsz = struct.unpack_from("<II", data, roff0 + d)
                f_off = roff0 + (dva - va0)
                if len(parts) >= 1 and parts[-1] in wanted:
                    out[parts[-1]] = data[f_off : f_off + dsz]

    walk(roff0, [])
    return out


def decode_dib_to_rgba(dib):
    bi_size, w, h, planes, bpp, comp, _img_sz, _xp, _yp, clr_used, _clr_imp = struct.unpack_from(
        "<IiiHHIIiiII", dib, 0
    )
    if comp != 0:
        raise RuntimeError(f"Unsupported BMP compression: {comp}")
    height = abs(h)
    top_down = h < 0
    stride = ((w * bpp + 31) // 32) * 4

    pal = []
    if bpp <= 8:
        n_colors = clr_used if clr_used else (1 << bpp)
        for i in range(n_colors):
            b, g, r, _ = struct.unpack_from("<BBBB", dib, bi_size + i * 4)
            pal.append((r, g, b))
        pix_off = bi_size + n_colors * 4
    else:
        pix_off = bi_size

    rows = []
    for y in range(height):
        ry = y if top_down else (height - 1 - y)
        row = []
        base = pix_off + ry * stride
        for x in range(w):
            if bpp == 24:
                b, g, r = dib[base + x * 3], dib[base + x * 3 + 1], dib[base + x * 3 + 2]
            elif bpp == 8:
                r, g, b = pal[dib[base + x]]
            elif bpp == 4:
                byte = dib[base + x // 2]
                idx = (byte >> 4) if (x % 2 == 0) else (byte & 0x0F)
                r, g, b = pal[idx]
            else:
                raise RuntimeError(f"Unsupported bpp: {bpp}")
            row.append((r, g, b, 255))
        rows.append(row)
    return w, height, rows


def is_near_white(px):
    r, g, b, _ = px
    return r >= WHITE_THRESHOLD and g >= WHITE_THRESHOLD and b >= WHITE_THRESHOLD


def crop_tile(sheet, x0, y0, size=TILE_SIZE):
    return [[sheet[y0 + dy][x0 + dx] for dx in range(size)] for dy in range(size)]


def clear_exterior_white(tile):
    """BFS flood-fill from tile borders to remove exterior white while keeping interior white."""
    h = len(tile)
    w = len(tile[0])
    out = [row[:] for row in tile]
    visited = [[False] * w for _ in range(h)]
    q = collections.deque()

    for x in range(w):
        for y in (0, h - 1):
            if is_near_white(out[y][x]) and not visited[y][x]:
                visited[y][x] = True
                q.append((x, y))
    for y in range(h):
        for x in (0, w - 1):
            if is_near_white(out[y][x]) and not visited[y][x]:
                visited[y][x] = True
                q.append((x, y))

    while q:
        x, y = q.popleft()
        out[y][x] = (0, 0, 0, 0)
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and not visited[ny][nx] and is_near_white(out[ny][nx]):
                visited[ny][nx] = True
                q.append((nx, ny))
    return out


def clear_all_white(tile):
    """Remove all near-white pixels (used for pop burst sprites)."""
    return [
        [(0, 0, 0, 0) if is_near_white(px) else px for px in row]
        for row in tile
    ]


def write_png_rgba(path, tile):
    h = len(tile)
    w = len(tile[0])
    raw = bytearray()
    for row in tile:
        raw.append(0)  # filter type 0 (None)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(ctype, payload):
        crc = zlib.crc32(ctype + payload) & 0xFFFFFFFF
        return struct.pack(">I", len(payload)) + ctype + payload + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=9)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def main():
    parser = argparse.ArgumentParser(
        description="Extract Pocket PC Bubble Breaker color & grayscale sprites from 0bbcbres.003 / bbcbres.dll."
    )
    parser.add_argument(
        "--dll",
        type=Path,
        default=DEFAULT_DLL_PATH,
        help="Path to Pocket PC bbcbres.dll (e.g. Standard_Games/0bbcbres.003)",
    )
    parser.add_argument(
        "--out",
        type=Path,
        default=DEFAULT_OUT_ROOT,
        help="Output directory for color/ and grayscale/ sprite PNGs",
    )
    args = parser.parse_args()

    bitmaps = parse_rsrc_bitmaps(str(args.dll), {"BUBBLESET_COLOR", "BUBBLESET_GRAY"})
    mapping = [
        ("BUBBLESET_COLOR", args.out / "color"),
        ("BUBBLESET_GRAY", args.out / "grayscale"),
    ]
    for res_name, out_dir in mapping:
        os.makedirs(out_dir, exist_ok=True)
        w, h, sheet = decode_dib_to_rgba(bitmaps[res_name])
        print(f"{res_name}: {w}x{h} -> {out_dir}")
        for idx, color_name in enumerate(TILE_NAMES):
            x0 = idx * TILE_SIZE
            bubble = clear_exterior_white(crop_tile(sheet, x0, 0))
            burst = clear_all_white(crop_tile(sheet, x0, TILE_SIZE))
            write_png_rgba(str(out_dir / f"{color_name}.png"), bubble)
            write_png_rgba(str(out_dir / f"burst_{color_name}.png"), burst)
    print("Extracted 20 sprite PNGs successfully.")


if __name__ == "__main__":
    main()
