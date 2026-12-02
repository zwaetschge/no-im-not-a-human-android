#!/usr/bin/env python3
"""Original launcher icon (eerie amber/green door peephole eye) for all mipmap densities.
Pure Python (zero external deps). usage: make_icon.py <res dir>"""
import math, os, struct, sys, zlib

def write_png(path, w, h, rgba):
    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data) & 0xFFFFFFFF)
    raw = bytearray()
    row = w * 4
    for y in range(h):
        raw.append(0)
        raw.extend(rgba[y * row:(y + 1) * row])
    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
    png += chunk(b'IEND', b'')
    os.makedirs(os.path.dirname(path) or '.', exist_ok=True)
    with open(path, 'wb') as f:
        f.write(png)

def render(size):
    out = bytearray(size * size * 4)
    cx = cy = size * 0.5
    s = size / 512.0
    for y in range(size):
        for x in range(size):
            px, py = (x + 0.5) / s, (y + 0.5) / s
            # Rounded square clip (radius 108, margin 16)
            bx = max(16 + 108 - px, px - (496 - 108), 0.0)
            by = max(16 + 108 - py, py - (496 - 108), 0.0)
            if bx * bx + by * by > 108 * 108:
                continue
            r, g, b, a = 20, 26, 22, 255
            # Subtle wood planks
            for plank in (110, 210, 310, 410):
                if abs(px - plank) < 2.2:
                    r, g, b = 28, 36, 30
            dx, dy = px - 256.0, py - 256.0
            dist = math.hypot(dx, dy)
            if dist <= 160.0:
                if dist > 150.0:
                    r, g, b = 140, 118, 68
                elif dist > 130.0:
                    r, g, b = 92, 76, 44
                else:
                    r, g, b = 14, 18, 15
                    # Almond eye shape inside peephole
                    ex, ey = dx / 112.0, dy / 82.0
                    if ex * ex + ey * ey < 1.0 and abs(dy) < 76.0 * (1.0 - 0.55 * ex * ex):
                        r, g, b = 198, 182, 112
                        if dist < 58.0:
                            r, g, b = 64, 96, 62
                        if dist < 30.0:
                            r, g, b = 12, 14, 12
                        if math.hypot(px - 244.0, py - 240.0) < 9.0:
                            r, g, b = 245, 242, 210
            idx = (y * size + x) * 4
            out[idx:idx + 4] = bytes((r, g, b, a))
    return out

def main():
    res = sys.argv[1]
    sizes = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
    for k, sz in sizes.items():
        write_png(f'{res}/mipmap-{k}/ic_launcher.png', sz, sz, render(sz))
    write_png('docs/icon_512.png', 512, 512, render(512))

if __name__ == '__main__':
    main()
