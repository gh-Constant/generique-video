#!/usr/bin/env python3
"""Dessine l'icône de l'application (style macOS, minimaliste) : src/main/resources/fr/constant/generique/icon-*.png

Grille Apple : image 1024 × 1024, « squircle » de 824 px centré (marge de 100 px), coins arrondis à ~22 %,
ombre portée douce. Motif : fond blanc, quatre lignes de générique en perspective (de plus en plus étroites et
claires vers le haut), une seule couleur foncée + une ligne d'accent jaune.
Usage : python3 scripts/make-icon.py   (nécessite Pillow : pip install pillow)
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

S = 1024
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/fr/constant/generique"
INK = (28, 33, 43)        # gris anthracite
ACCENT = (245, 184, 0)    # jaune « générique »


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def main():
    box = (100, 100, 924, 924)
    radius = 185
    icon = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    # 1. Ombre portée douce (squircle flouté, légèrement décalé vers le bas)
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((100, 114, 924, 938), radius=radius, fill=(0, 0, 0, 70))
    icon.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(20)))

    # 2. Fond blanc avec un dégradé très léger (blanc → gris perle) pour le relief
    bg = Image.new("RGBA", (S, S))
    d = ImageDraw.Draw(bg)
    for y in range(S):
        d.line([(0, y), (S, y)], fill=lerp((255, 255, 255, 255), (236, 238, 242, 255), y / S))

    # 3. Les lignes du générique en perspective : (y du centre, largeur, épaisseur, couleur, opacité)
    center = S / 2
    rows = [(660, 520, 44, ACCENT, 255),
            (565, 400, 34, INK, 235),
            (487, 300, 26, INK, 160),
            (425, 220, 20, INK, 95)]
    for y, w, h, color, alpha in rows:
        d.rounded_rectangle((center - w / 2, y - h / 2, center + w / 2, y + h / 2), radius=h / 2,
                            fill=color + (alpha,))

    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle(box, radius=radius, fill=255)
    icon.paste(bg, (0, 0), mask)
    # 4. Liseré gris très fin : sépare l'icône blanche d'un fond blanc (Dock clair)
    ImageDraw.Draw(icon).rounded_rectangle(box, radius=radius, outline=(0, 0, 0, 28), width=3)

    OUT.mkdir(parents=True, exist_ok=True)
    for size in (16, 32, 64, 128, 256, 512, 1024):
        icon.resize((size, size), Image.LANCZOS).save(OUT / f"icon-{size}.png")
    print("Icônes écrites dans", OUT)


if __name__ == "__main__":
    main()
