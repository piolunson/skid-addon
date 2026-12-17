"""Build the Skid icon, HUD logo and full banner from the exact logo files.

The source files are S.png (small logo) and Main.png (full logo) in the repo root.
"""
from PIL import Image
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "skid/src/main/resources/assets/skid"
S = Image.open(ROOT / "S.png").convert("RGBA")
M = Image.open(ROOT / "Main.png").convert("RGBA")

S.resize((64, 64), Image.LANCZOS).save(RES / "icon.png")
S.resize((1024, 1024), Image.LANCZOS).save(RES / "skid512.png")
M.save(RES / "skid-full.png")

# Cape plates: (x, y) top-left of each 170x170 plate.
for name in ("cape.png", "cape_dev.png"):
    cape = Image.open(RES / "textures" / name).convert("RGBA")
    r = S.resize((170, 170), Image.LANCZOS)
    cape.paste(r, (11, 59))
    cape.paste(r, (571, 106))
    cape.save(RES / "textures" / name)
