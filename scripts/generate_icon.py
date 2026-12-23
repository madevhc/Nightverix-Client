"""
Genera el icono fuente de Nightverix Client (1024x1024) a partir de los
mismos valores que definen la identidad visual en `src/styles/tokens.css`:
fondo casi negro (--bg) + un único acento índigo (--accent, hsl(234 100% 67%)).

La marca es un trazo geométrico abstracto -dos barras diagonales redondeadas
que sugieren una "N" / un gesto de lanzamiento ("launch")- con el mismo
resplandor de acento ("ambient glow") que ya usa el Sidebar como elemento
de firma del sistema visual. No reproduce ningún logo, personaje ni asset
de terceros: es un diseño original construido a partir de primitivas
geométricas.
"""

from PIL import Image, ImageDraw, ImageFilter

SIZE = 1024
BG = (10, 10, 11, 255)  # --bg: #0a0a0b
ACCENT_TOP = (124, 121, 255, 255)  # --accent-hover aproximado, más claro arriba
ACCENT_BOTTOM = (94, 90, 240, 255)  # --accent aproximado, más oscuro abajo


def rounded_square(size: int, radius_ratio: float, fill):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    radius = int(size * radius_ratio)
    draw.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=fill)
    return img


def diagonal_bar(canvas_size, length, thickness, gradient_top, gradient_bottom):
    """Barra vertical con esquinas redondeadas y degradado vertical, para
    rotarla después en diagonal."""
    bar = Image.new("RGBA", (thickness, length), (0, 0, 0, 0))
    draw = ImageDraw.Draw(bar)
    draw.rounded_rectangle(
        [0, 0, thickness - 1, length - 1], radius=thickness // 2, fill=(255, 255, 255, 255)
    )

    gradient = Image.new("RGBA", (thickness, length), (0, 0, 0, 0))
    for y in range(length):
        t = y / max(length - 1, 1)
        r = int(gradient_top[0] + (gradient_bottom[0] - gradient_top[0]) * t)
        g = int(gradient_top[1] + (gradient_bottom[1] - gradient_top[1]) * t)
        b = int(gradient_top[2] + (gradient_bottom[2] - gradient_top[2]) * t)
        for x in range(thickness):
            gradient.putpixel((x, y), (r, g, b, 255))

    gradient.putalpha(bar.split()[3])
    return gradient


def build_icon() -> Image.Image:
    base = rounded_square(SIZE, 0.225, BG)

    # Tres trazos diagonales paralelos, de longitud creciente: un gesto
    # abstracto de "ascenso / lanzamiento" -coherente con un launcher-
    # sin representar ningún símbolo, letra o logo de terceros.
    thickness = int(SIZE * 0.082)
    gap = int(SIZE * 0.058)
    lengths = [SIZE * 0.30, SIZE * 0.46, SIZE * 0.64]

    angle = -38
    mark = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    # Centro del grupo de barras antes de rotar: las apilamos en horizontal
    # separadas por `gap`, luego rotamos el lienzo completo en bloque para
    # que mantengan el mismo ángulo y queden perfectamente paralelas.
    group_w = thickness * 3 + gap * 2
    group_h = int(max(lengths))
    group = Image.new("RGBA", (group_w, group_h), (0, 0, 0, 0))

    for i, length in enumerate(lengths):
        bar = diagonal_bar((SIZE, SIZE), int(length), thickness, ACCENT_TOP, ACCENT_BOTTOM)
        x = i * (thickness + gap)
        y = group_h - int(length)  # alineados por la base
        group.alpha_composite(bar, (x, y))

    rotated = group.rotate(angle, expand=True, resample=Image.BICUBIC)
    offset_x = (SIZE - rotated.width) // 2
    offset_y = (SIZE - rotated.height) // 2 + int(SIZE * 0.02)
    mark.alpha_composite(rotated, (offset_x, offset_y))

    # Resplandor de acento suave detrás del trazo (mismo lenguaje visual
    # que el glow del item activo en el Sidebar).
    glow = mark.split()[3].filter(ImageFilter.GaussianBlur(SIZE * 0.05))
    glow_layer = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    glow_color = Image.new("RGBA", (SIZE, SIZE), (94, 90, 240, 140))
    glow_layer = Image.composite(glow_color, glow_layer, glow)

    composed = base.copy()
    composed.alpha_composite(glow_layer)
    composed.alpha_composite(mark)

    return composed


if __name__ == "__main__":
    icon = build_icon()
    icon.save("icon-source-1024.png")
    print("Icono generado.")
