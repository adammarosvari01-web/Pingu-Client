from PIL import Image, ImageDraw, ImageFilter
import os, sys
out = sys.argv[1]
SS = 4  # supersample

def new(w, h): return Image.new("RGBA", (w*SS, h*SS), (0,0,0,0))
def fin(im, w, h, name, blur=0.0):
    im = im.resize((w, h), Image.LANCZOS)
    if blur: im = im.filter(ImageFilter.GaussianBlur(blur))
    im.save(os.path.join(out, name))

def ell(d, cx, cy, rx, ry, fill):
    d.ellipse([(cx-rx)*SS, (cy-ry)*SS, (cx+rx)*SS, (cy+ry)*SS], fill=fill)

W = (245,245,245,255); K = (36,36,36,255); G = (205,205,205,255); DG=(60,60,60,255)

# circle / inverse circle masks (white), 128x128
c = new(128,128); d = ImageDraw.Draw(c); ell(d,64,64,64,64,(255,255,255,255)); fin(c,128,128,"circle.png")
inv = Image.new("RGBA",(128*SS,128*SS),(255,255,255,255)); d = ImageDraw.Draw(inv)
d.ellipse([0,0,128*SS-1,128*SS-1], fill=(0,0,0,0)); fin(inv,128,128,"circle_inv.png")

# body 128x160: sticker outline (white), black egg, white belly + face, beak
b = new(128,160); d = ImageDraw.Draw(b)
ell(d,64,90,58,68,W)                  # outline
ell(d,64,90,52,62,K)                  # body
ell(d,64,108,33,42,W)                 # belly
ell(d,64,64,36,26,W)                  # face patch
ell(d,64,64,34,24,(236,236,236,255))
# beak
d.polygon([(54*SS,74*SS),(74*SS,74*SS),(64*SS,88*SS)], fill=G)
ell(d,64,75,10,4,G)
# cheeks
ell(d,44,78,6,4,(200,200,200,255)); ell(d,84,78,6,4,(200,200,200,255))
fin(b,128,160,"body.png",0.35)

# eye 24x24
e = new(24,24); d = ImageDraw.Draw(e)
ell(d,12,12,11,11,K); ell(d,12,12,8,8,W); ell(d,14,13,5,5,K); ell(d,15.5,10.5,2,2,W)
fin(e,24,24,"eye.png",0.25)

# flipper 40x80 (pivot top centre ~ (20,10))
f = new(40,80); d = ImageDraw.Draw(f)
ell(d,20,40,17,37,W); ell(d,20,40,14,34,K)
fin(f,40,80,"flipper.png",0.3)

# foot 48x24
t = new(48,24); d = ImageDraw.Draw(t)
ell(d,24,13,22,9,DG); ell(d,24,12,21,8,(222,222,222,255))
for x in (12,24,36): ell(d,x,19,6,3.5,(222,222,222,255))
fin(t,48,24,"foot.png",0.25)
