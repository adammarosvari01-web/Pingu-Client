from PIL import Image, ImageDraw, ImageFilter
import sys, os
out = sys.argv[1]
S = 6
im = Image.new("RGBA", (128*S, 100*S), (0,0,0,0)); d = ImageDraw.Draw(im)
RED=(214,36,48,255); DRED=(168,24,36,255); W=(250,250,250,255)
# cone (curls to the right)
d.polygon([(18*S,76*S),(112*S,76*S),(104*S,48*S),(92*S,30*S),(74*S,22*S),(52*S,24*S),(34*S,44*S)], fill=RED)
# shade along the left edge
d.polygon([(18*S,76*S),(34*S,44*S),(52*S,24*S),(60*S,28*S),(46*S,48*S),(36*S,76*S)], fill=DRED)
# pom-pom
d.ellipse([(76-15)*S,(20-15)*S,(76+15)*S,(20+15)*S], fill=W)
# trim
d.rounded_rectangle([6*S,66*S,122*S,92*S], radius=13*S, fill=W)
d.rounded_rectangle([10*S,84*S,118*S,92*S], radius=4*S, fill=(226,226,230,255))
im = im.resize((128,100), Image.LANCZOS).filter(ImageFilter.GaussianBlur(0.3))
im.save(os.path.join(out, "hat.png"))
