#!/usr/bin/env python3
"""Fabrique les icônes de l'application à partir du logo (packaging/logo-source.webp).

- logo.png       : le logo SANS fond blanc (transparent), pour l'intérieur de l'appli (fond clair ou sombre).
- icon-NN.png    : l'icône d'application façon macOS (carré arrondi blanc + ombre légère), 16 à 1024 px.
- Generique.icns : la même, au format Mac, pour le paquet .app (scripts/package-mac.sh).

Usage : python3 scripts/make-icons.py   (nécessite Pillow : pip install pillow)
"""
import subprocess, shutil, tempfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/fr/constant/generique"
# Le logo fourni a déjà un fond transparent (canal alpha) : on le garde tel quel.
logo = Image.open(ROOT / "packaging/logo-source.webp").convert("RGBA")
# On coupe les marges vides (pixels quasi transparents ignorés pour trouver le cadre).
mask = logo.getchannel("A").point(lambda v: 255 if v > 128 else 0)
logo = logo.crop(mask.getbbox())
logo.thumbnail((512, 512), Image.LANCZOS)
logo.save(RES / "logo.png")

# 2) Icône macOS : carré arrondi 824/1024 (gabarit Apple), fond blanc, ombre portée douce.
def app_icon(size=1024):
    S = 1024
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    box = (100, 100, 924, 924)
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((100, 112, 924, 936), 185, fill=(0, 0, 0, 70))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(14)))
    ImageDraw.Draw(img).rounded_rectangle(box, 185, fill=(255, 255, 255, 255))
    l = logo.copy()
    l.thumbnail((560, 560), Image.LANCZOS)
    img.alpha_composite(l, ((S - l.width) // 2, (S - l.height) // 2 + 8))
    return img.resize((size, size), Image.LANCZOS) if size != S else img

big = app_icon()
for s in (16, 32, 64, 128, 256, 512, 1024):
    (big if s == 1024 else big.resize((s, s), Image.LANCZOS)).save(RES / f"icon-{s}.png")

# 3) .icns (outil iconutil de macOS) : un dossier .iconset avec les tailles 1x et 2x.
if shutil.which("iconutil"):
    with tempfile.TemporaryDirectory() as tmp:
        iconset = Path(tmp) / "Generique.iconset"
        iconset.mkdir()
        for s in (16, 32, 128, 256, 512):
            big.resize((s, s), Image.LANCZOS).save(iconset / f"icon_{s}x{s}.png")
            big.resize((2 * s, 2 * s), Image.LANCZOS).save(iconset / f"icon_{s}x{s}@2x.png")
        subprocess.run(["iconutil", "-c", "icns", str(iconset), "-o", str(ROOT / "packaging/Generique.icns")],
                       check=True)
print("Icônes écrites dans", RES, "et packaging/Generique.icns")
