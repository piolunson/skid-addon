"""Build the Skid icon, HUD logo and full banner from the exact logo files.

The source files are S.png (small logo) and Main.png (full logo) in the repo root.
Both have a flat dark background. This script removes that background so the
logo is transparent on capes, in the HUD and in the README.

Cape textures are 1024x512 (64x32 texels at 16 px each). The cape face is
160x256 px at (16, 16) and the elytra face is centered at (656, 192).
scripts/cape_template.png holds the exact opaque shape of the cape and elytra.
"""
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "skid/src/main/resources/assets/skid"
TEMPLATE = ROOT / "scripts" / "cape_template.png"

BG = np.array([27, 28, 31], dtype=np.float32)
WHITE = np.array([244, 245, 246], dtype=np.float32)
GRAY = np.array([98, 102, 109], dtype=np.float32)
PLATE = (30, 34, 39, 255)

# Cape face: 160x256 at (16, 16). Elytra face: 160x320 at (576, 32).
CAPE_FACE = (16, 16, 160, 256)
ELYTRA_FACE = (576, 32, 160, 320)
LOGO_SIZE = 144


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

# Capes: keep the exact opaque shape of the template, paint the whole shape
# with the flat plate color, then center the logo on the cape and elytra faces.
shape = np.asarray(Image.open(TEMPLATE).convert("RGBA"))[..., 3] > 0
logo = S.resize((LOGO_SIZE, LOGO_SIZE), Image.LANCZOS)


def draw_face(base: Image.Image, face: tuple[int, int, int, int]) -> None:
    x, y, w, h = face
    base.alpha_composite(logo, (x + (w - LOGO_SIZE) // 2, y + (h - LOGO_SIZE) // 2))


for name in ("cape.png", "cape_dev.png"):
    pixels = np.zeros((512, 1024, 4), dtype=np.uint8)
    pixels[shape] = PLATE
    cape = Image.fromarray(pixels, "RGBA")
    draw_face(cape, CAPE_FACE)
    draw_face(cape, ELYTRA_FACE)
    cape.save(RES / "textures" / name)
