import os, math
from PIL import Image, ImageDraw, ImageFont
import matplotlib

FONT = os.path.join(os.path.dirname(matplotlib.__file__), 'mpl-data', 'fonts', 'ttf', 'DejaVuSans-Bold.ttf')

BG = (30, 34, 39, 255)
GRAY = (91, 97, 105, 255)
WHITE = (245, 246, 247, 255)


def bar(d, p1, p2, w, fill):
    d.line([p1, p2], fill=fill, width=int(w))
    r = w / 2
    for p in (p1, p2):
        d.ellipse((p[0]-r, p[1]-r, p[0]+r, p[1]+r), fill=fill)


def draw_s(d, cx, cy, size, fill):
    font = ImageFont.truetype(FONT, size)
    bbox = d.textbbox((0, 0), "S", font=font)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    d.text((cx - tw/2 - bbox[0], cy - th/2 - bbox[1]), "S", font=font, fill=fill)


def make_small(S=1024):
    im = Image.new('RGBA', (S, S), BG)
    d = ImageDraw.Draw(im)
    cx, cy = 522, 539
    cr = 369
    d.ellipse((cx-cr, cy-cr, cx+cr, cy+cr), fill=WHITE)
    d.polygon([(518, 96), (756, 266), (518, 436), (280, 266)], fill=WHITE)
    bar(d, (247, 296), (378, 392), 36, GRAY)
    bar(d, (789, 296), (658, 392), 36, GRAY)
    ro = 261
    w = 38
    d.ellipse((cx-ro, cy-ro, cx+ro, cy+ro), outline=GRAY, width=w)
    k = math.sqrt(0.5)
    bar(d, (cx + (ro-2)*k, cy + (ro-2)*k), (cx + 360*k, cy + 360*k), 36, GRAY)
    draw_s(d, cx, cy + 2, 352, GRAY)
    return im


def make_full(W=1600, H=1200):
    im = Image.new('RGBA', (W, H), BG)
    d = ImageDraw.Draw(im)
    cx, cy = 492, 690
    cr = 390
    d.rounded_rectangle((760, 475, 1420, 875), radius=200, fill=WHITE)
    d.ellipse((cx-cr, cy-cr, cx+cr, cy+cr), fill=WHITE)
    d.polygon([(488, 112), (760, 362), (488, 612), (216, 362)], fill=WHITE)
    bar(d, (176, 393), (318, 500), 38, GRAY)
    bar(d, (800, 393), (658, 500), 38, GRAY)
    ro, w = 282, 41
    d.ellipse((cx-ro, cy-ro, cx+ro, cy+ro), outline=GRAY, width=w)
    k = math.sqrt(0.5)
    bar(d, (cx + (ro-2)*k, cy + (ro-2)*k), (cx + (cr-8)*k, cy + (cr-8)*k), 38, GRAY)
    draw_s(d, cx, cy + 2, 380, GRAY)
    font = ImageFont.truetype(FONT, 360)
    tmp = Image.new('RGBA', (1000, 600), (0, 0, 0, 0))
    td = ImageDraw.Draw(tmp)
    bb = td.textbbox((0, 0), "KID", font=font)
    tw, th = bb[2]-bb[0], bb[3]-bb[1]
    td.text((-bb[0], -bb[1]), "KID", font=font, fill=GRAY)
    txt = tmp.crop((0, 0, tw, th))
    target_w, target_h = 505, 268
    txt = txt.resize((target_w, target_h), Image.LANCZOS)
    im.alpha_composite(txt, (840, 672 - target_h//2))
    # thin gray arc inside the right rounded end
    d.arc((1040, 485, 1410, 855), start=-52, end=52, fill=GRAY, width=12)
    # dark diagonal slash cutting the right end
    bar(d, (1440, 430), (1330, 920), 44, BG)
    return im


if __name__ == '__main__':
    make_small(1024).save('/tmp/skid512.png')
    make_small(1024).resize((64, 64), Image.LANCZOS).save('/tmp/icon.png')
    make_full().save('/tmp/skid-full.png')
    print('ok')
