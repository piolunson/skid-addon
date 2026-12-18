"""Build the Skid icon, HUD logo and full banner from the exact logo files.

The source files are S.png (small logo) and Main.png (full logo) in the repo root.
Both have a flat dark background. This script removes that background so the
logo is transparent on capes, in the HUD and in the README.
"""
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "skid/src/main/resources/assets/skid"

BG = np.array([27, 28, 31], dtype=np.float32)
WHITE = np.array([244, 245, 246], dtype=np.float32)
GRAY = np.array([98, 102, 109], dtype=np.float32)


def remove_background(im: Image.Image) -> Image.Image:
    a = np.asarray(im.convert("RGB"), dtype=np.float32)
    best_alpha = np.zeros(a.shape[:2], dtype=np.float32)
    best_err = np.full(a.shape[:2], np.inf, dtype=np.float32)
    best_fg = np.zeros_like(a)

    for fg in (WHITE, GRAY):
        d = fg - BG
        alpha = np.clip(((a - BG) @ d) / (d @ d), 0.0, 1.0)
        err = np.linalg.norm(a - (BG + alpha[..., None] * d), axis=2)
        better = err < best_err
        best_err = np.where(better, err, best_err)
        best_alpha = np.where(better, alpha, best_alpha)
        best_fg = np.where(better[..., None], fg, best_fg)

    out = np.dstack([best_fg, best_alpha * 255.0]).round().astype(np.uint8)
    return Image.fromarray(out, "RGBA")


S = remove_background(Image.open(ROOT / "S.png"))
M = remove_background(Image.open(ROOT / "Main.png"))

S.resize((64, 64), Image.LANCZOS).save(RES / "icon.png")
S.resize((1024, 1024), Image.LANCZOS).save(RES / "skid512.png")
M.save(RES / "skid-full.png")

# Cape plates: (x, y) top-left of each 170x170 dark plate.
# Fill each plate with its flat color first, then add the transparent logo.
PLATE = (30, 34, 39, 255)
for name in ("cape.png", "cape_dev.png"):
    cape = Image.open(RES / "textures" / name).convert("RGBA")
    for x, y in ((11, 59), (571, 106)):
        cape.paste(PLATE, (x, y, x + 170, y + 170))
        cape.alpha_composite(S.resize((170, 170), Image.LANCZOS), (x, y))
    cape.save(RES / "textures" / name)
