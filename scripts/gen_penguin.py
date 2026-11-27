"""Cleans the supplied penguin picture (removes the stock watermark + white background) and writes LOD sprites."""
import sys, os, json
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as ndi

src, out = sys.argv[1], sys.argv[2]
im = np.asarray(Image.open(src).convert("RGB")).astype(np.float32)
H, W, _ = im.shape
r, g, b = im[..., 0], im[..., 1], im[..., 2]
mx, mn = im.max(2), im.min(2)
chroma = (mx - mn) > 38                       # orange beak/feet + pink cheeks
lum = im.mean(2)

# --- remove watermark: remap grey levels (watermark sits at ~60..90 on black and ~225..245 on white)
v = np.clip((lum - 75.0) / (215.0 - 75.0), 0, 1)
grey = np.stack([v * 255] * 3, 2)
# chroma pixels: keep colour, lift near-white watermark haze
col = np.where(chroma[..., None], im, grey)
black = np.array([20, 20, 20], np.float32)
col = np.where(chroma[..., None], col, black + (255 - black) * v[..., None])

# --- background = white region connected to the border
whiteish = (mn > 200)
lab, n = ndi.label(whiteish)
border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
bg = np.isin(lab, list(border))
bgd = ndi.binary_dilation(bg, iterations=3)   # includes anti-aliased edge pixels

# --- matte against white
ink = np.clip((255.0 - im.min(2)) / (255.0 - 90.0), 0, 1)
alpha = np.where(bgd, ink, 1.0)
alpha = np.where(bg & ~ndi.binary_dilation(~bg, iterations=1), 0.0, alpha)
a_safe = np.maximum(alpha, 1e-3)[..., None]
colm = np.where(bgd[..., None], np.clip((col - 255.0 * (1 - a_safe)) / a_safe, 0, 255), col)

# --- erase the eyes (re-drawn as separate blinking sprites): fill with face white
EYES = [(184, 153), (303, 153)]
ER = 17
yy, xx = np.mgrid[0:H, 0:W]
for ex, ey in EYES:
    m = (xx - ex) ** 2 + (yy - ey) ** 2 <= (ER + 3) ** 2
    colm[m] = 255.0
    alpha[m] = 1.0

rgba = np.dstack([colm, alpha * 255]).clip(0, 255).astype(np.uint8)
img = Image.fromarray(rgba, "RGBA")
bbox = img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()
pad = 6
bbox = (max(0, bbox[0] - pad), max(0, bbox[1] - pad), min(W, bbox[2] + pad), min(H, bbox[3] + pad))
img = img.crop(bbox)
cw, ch = img.size
info = {
    "aspect": cw / ch,
    "eyes": [[(ex - bbox[0]) / cw, (ey - bbox[1]) / ch] for ex, ey in EYES],
    "eye_r": ER / ch,
}
for name, th in (("penguin_s", 80), ("penguin_m", 160), ("penguin_l", 320)):
    tw = round(th * cw / ch)
    img.resize((tw, th), Image.LANCZOS).save(os.path.join(out, name + ".png"))
    info[name] = [tw, th]

# eye sprite: soft black disc with tiny highlight-free finish
S = 4
e = Image.new("RGBA", (32 * S, 32 * S), (0, 0, 0, 0))
ImageDraw.Draw(e).ellipse([2 * S, 2 * S, 30 * S, 30 * S], fill=(14, 14, 14, 255))
e.resize((32, 32), Image.LANCZOS).save(os.path.join(out, "eye.png"))
json.dump(info, open(os.path.join(out, "..", "..", "..", "..", "..", "..", "..", "scripts", "penguin_info.json"), "w"), indent=1)
print(info)
