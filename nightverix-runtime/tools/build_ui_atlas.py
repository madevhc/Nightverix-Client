"""Genera el atlas de la interfaz del juego (letra Inter, iconos Lucide y logotipo).

Uso: python build_ui_atlas.py <carpeta-inter-otf> <carpeta-lucide-svg> <logo.png> <carpeta-salida>
Requiere: pillow numpy scipy cairosvg
"""
import gzip
import io
import struct
import sys
from pathlib import Path

import cairosvg
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import distance_transform_edt

EM = 48
SPREAD = 6
OVERSAMPLE = 4
ATLAS_WIDTH = 1024
ICON_SIZE = 56
LOGO_SIZE = 192
FONTS = ["Inter-Medium.otf", "Inter-Bold.otf"]
CHARACTERS = (
    [chr(c) for c in range(0x20, 0x7F)]
    + [chr(c) for c in range(0xA1, 0x180) if c != 0xAD]
    + list("–—…·•‘’“”←→↑↓∞×°")
)
ICONS = """
layout-grid monitor gamepad-2 eye check search settings-2 x arrow-left move rotate-ccw palette
gauge map-pin globe trees memory-stick wifi mouse-pointer-click calendar-days clock timer swords
shield flask-conical crown list-ordered message-square keyboard box tag zoom-in crosshair heart-pulse
heart bug sun chart-line activity triangle-alert moon plug skull hammer hand sparkles compass
hard-hat shirt footprints sliders-horizontal lock circle-check power chevron-right
""".split()


def signed_distance(mask):
    inside = distance_transform_edt(mask)
    outside = distance_transform_edt(~mask)
    distance = (inside - outside) / OVERSAMPLE
    height, width = distance.shape
    pooled = distance.reshape(height // OVERSAMPLE, OVERSAMPLE, width // OVERSAMPLE, OVERSAMPLE).mean((1, 3))
    return np.clip(np.rint((pooled / (2 * SPREAD) + 0.5) * 255), 0, 255).astype(np.uint8)


def glyph(font, character):
    left, top, right, bottom = font.getbbox(character, anchor="ls")
    advance = font.getlength(character) / OVERSAMPLE / EM
    if right <= left or bottom <= top:
        return None, 0, 0, advance
    pad = SPREAD * OVERSAMPLE
    left = (left // OVERSAMPLE) * OVERSAMPLE
    top = (top // OVERSAMPLE) * OVERSAMPLE
    width = -(-(right - left + 2 * pad) // OVERSAMPLE) * OVERSAMPLE
    height = -(-(bottom - top + 2 * pad) // OVERSAMPLE) * OVERSAMPLE
    image = Image.new("L", (width, height))
    ImageDraw.Draw(image).text((pad - left, pad - top), character, fill=255, font=font, anchor="ls")
    field = signed_distance(np.asarray(image) > 127)
    return field, (left - pad) / OVERSAMPLE / EM, (top - pad) / OVERSAMPLE / EM, advance


def icon(path):
    inner = (ICON_SIZE - 2 * SPREAD) * OVERSAMPLE
    svg = path.read_text().replace("currentColor", "#fff")
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=inner, output_height=inner)
    alpha = Image.open(io.BytesIO(png)).convert("RGBA").getchannel("A")
    canvas = Image.new("L", (ICON_SIZE * OVERSAMPLE,) * 2)
    canvas.paste(alpha, (SPREAD * OVERSAMPLE,) * 2)
    return signed_distance(np.asarray(canvas) > 127)


def main(font_dir, icon_dir, logo, output):
    glyphs, icons = [], []
    for index, name in enumerate(FONTS):
        font = ImageFont.truetype(str(Path(font_dir) / name), EM * OVERSAMPLE)
        for character in CHARACTERS:
            glyphs.append((index, ord(character), *glyph(font, character)))
    for name in ICONS:
        icons.append((name, icon(Path(icon_dir) / f"{name}.svg")))

    fields = [g[2] for g in glyphs if g[2] is not None] + [i[1] for i in icons]
    places, x, y, row = {}, 0, 0, 0
    for field in sorted(fields, key=lambda f: -f.shape[0]):
        height, width = field.shape
        if x + width + 1 > ATLAS_WIDTH:
            x, y, row = 0, y + row + 1, 0
        places[id(field)] = (x, y)
        x, row = x + width + 1, max(row, height)
    atlas_height = -(-(y + row) // 4) * 4
    atlas = np.zeros((atlas_height, ATLAS_WIDTH), np.uint8)
    for field in fields:
        px, py = places[id(field)]
        atlas[py : py + field.shape[0], px : px + field.shape[1]] = field

    data = io.BytesIO()
    data.write(struct.pack(">IIffI", ATLAS_WIDTH, atlas_height, EM, SPREAD, len(glyphs)))
    for index, code, field, offset_x, offset_y, advance in glyphs:
        px, py = places[id(field)] if field is not None else (0, 0)
        height, width = field.shape if field is not None else (0, 0)
        data.write(struct.pack(">BHHHHHfff", index, code, px, py, width, height, offset_x, offset_y, advance))
    data.write(struct.pack(">I", len(icons)))
    for name, field in icons:
        encoded = name.encode()
        px, py = places[id(field)]
        data.write(struct.pack(">H", len(encoded)) + encoded + struct.pack(">HHH", px, py, field.shape[0]))
    data.write(atlas.tobytes())

    picture = Image.open(logo).convert("RGBA")
    picture.thumbnail((LOGO_SIZE, LOGO_SIZE), Image.LANCZOS)
    square = Image.new("RGBA", (LOGO_SIZE, LOGO_SIZE))
    square.paste(picture, ((LOGO_SIZE - picture.width) // 2, (LOGO_SIZE - picture.height) // 2))
    data.write(struct.pack(">I", LOGO_SIZE) + square.tobytes())

    target = Path(output) / "ui-atlas.bin"
    target.write_bytes(gzip.compress(data.getvalue(), 9, mtime=0))
    print(f"{target}: {ATLAS_WIDTH}x{atlas_height}, {target.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main(*sys.argv[1:5])
