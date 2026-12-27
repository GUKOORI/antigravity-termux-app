#!/usr/bin/env python3
"""Generate a 192x192 dark glowing orbit icon using Python stdlib only."""
import math
import os
import struct
import zlib


def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    out_dir = os.path.join(script_dir, "..", "app", "res", "mipmap-xxxhdpi")
    os.makedirs(out_dir, exist_ok=True)
    out_path = os.path.join(out_dir, "ic_launcher.png")

    w = h = 192
    cx, cy = w / 2.0, h / 2.0
    rows = []

    for y in range(h):
        row = bytearray([0])
        for x in range(w):
            dx, dy = x - cx, y - cy
            ax, ay = abs(dx), abs(dy)
            bx, by = 88 - 38, 88 - 38
            qx, qy = max(ax - bx, 0), max(ay - by, 0)
            sd = math.hypot(qx, qy) - 38
            if sd > 1.0:
                row.extend((0, 0, 0, 0))
                continue
            alpha = int(max(0.0, min(1.0, 0.5 - sd)) * 255)

            t = (x + y) / (w + h)
            r = int(16 + 24 * t)
            g = int(20 + 28 * t)
            b = int(40 + 68 * t)

            dist = math.hypot(dx, dy)
            ring = math.exp(-((dist - 50.0) / 5.5) ** 2)
            star_val = math.exp(-((abs(dx) ** 0.6 + abs(dy) ** 0.6) / 7.5) ** 2)
            dot = math.exp(-(math.hypot(dx - 35.0, dy + 35.0) / 9.0) ** 2)

            r = min(255, int(r + ring * 90 + star_val * 220 + dot * 120))
            g = min(255, int(g + ring * 155 + star_val * 235 + dot * 200))
            b = min(255, int(b + ring * 255 + star_val * 255 + dot * 255))
            row.extend((r, g, b, alpha))
        rows.append(bytes(row))

    def chunk(tag, data):
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(b"".join(rows), 9))
    png += chunk(b"IEND", b"")

    with open(out_path, "wb") as f:
        f.write(png)
    print(f"Generated {out_path} ({len(png)} bytes)")


if __name__ == "__main__":
    main()
