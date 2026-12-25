"""Single source for the 3D model: writes ForgottenModel.java, both textures and a preview image."""
import numpy as np, random
from PIL import Image, ImageDraw, ImageFilter
random.seed(3); np.random.seed(3)

# name, parent, pivot, base rotation, boxes (x,y,z,w,h,d). Units are model pixels, y points down.
P = [("body","root",(0,-1,0),(0.16,0,0.03),[(-2,-7,-1.5,4,7,3)]),
     ("chest","body",(0,-7,0),(0.30,0,-0.04),[(-3.5,-9,-2,7,5,4),(-2.5,-4,-1.5,5,4,3),(-0.5,-8,2,1,2,1),(-0.5,-5,2,1,2,1),(-0.5,-2,1.5,1,2,1)]),
     ("neck","chest",(0,-9,0),(0.38,0,0),[(-1,-5,-1,2,5,2)]),
     ("head","neck",(0,-4.5,0),(-0.80,0,0.2),[(-2.5,-7,-3,5,6,5),(-1.5,-1,-2.8,3,3,3)])]
for s, side, up, raise_ in (("r",-1,14,-8.0),("l",1,15,-7.0)):
    P += [(s+"_arm","chest",(4.5*side,raise_,0),(-0.14,0,-0.07*side),[(-1,-1,-1,2,up+1,2)]),
          (s+"_fore",s+"_arm",(0,up,0),(-0.22,0,0),[(-1,0,-1,2,14,2)]),
          (s+"_hand",s+"_fore",(0,14,0),(0,0,0),[(-1.5,0,-0.5,3,3,1)])]
    for i, (fx, ln) in enumerate(((-1,5),(0,7),(1,6))):
        P.append((f"{s}_finger{i}",s+"_hand",(fx,3,0),(-0.18,0,-0.05*fx),[(-0.5,0,-0.5,1,ln,1)]))
    P += [(s+"_leg","root",(2*side,-1,0),(-0.08,0,-0.02*side),[(-1,0,-1,2,12,2)]),
          (s+"_shin",s+"_leg",(0,12,0),(0.1,0,0),[(-1,0,-1,2,13,2),(-1.5,12,-4,3,1,5)])]

TW, TH, S = 128, 128, 4
uv = []; x = y = row = 0
for p in P:
    for b in p[4]:
        w, h, d = b[3], b[4], b[5]; fw, fh = 2*(w+d), h+d
        if x + fw > TW: x, y, row = 0, y+row+1, 0
        uv.append((x, y)); x += fw+1; row = max(row, fh)
assert y+row <= TH

def noise(w, h, cell):
    a = np.random.rand(h//cell+2, w//cell+2)
    return np.array(Image.fromarray((a*255).astype(np.uint8)).resize((w,h), Image.BICUBIC), float)/255 - .5
S = 8
W, H = TW*S, TH*S
# pallid skin: broad mottling, bruised blue-violet patches, sallow patches, pores
tone = 1 + .17*noise(W,H,40) + .11*noise(W,H,13) + .09*noise(W,H,4) + .07*noise(W,H,2)
rgb = np.array([172,170,165])*tone[...,None]
for colour, cell, limit in (((112,104,128),28,.14), ((150,140,112),36,.18), ((96,98,104),11,.27)):
    m = np.clip((noise(W,H,cell)-limit)*3.2, 0, .75)[...,None]
    rgb = rgb*(1-m) + np.array(colour)*m
skin = Image.fromarray(np.clip(rgb,0,255).astype(np.uint8)).convert("RGBA")
def layer(): return Image.new("RGBA", (W,H), (0,0,0,0))
veins = layer(); d = ImageDraw.Draw(veins)
def vein(px, py, length, width, alpha):
    for k in range(length):
        nx, ny = px+random.randint(-5,5), py+random.randint(1,7)
        d.line((px,py,nx,ny), fill=(66,76,104,alpha), width=max(1,round(width*(1-k/length))))
        if k > 2 and width > 1 and random.random() < .2: vein(nx, ny, length//2, width-1, alpha-20)
        px, py = nx, ny
for _ in range(650): vein(random.randrange(W), random.randrange(H), random.randint(5,18), random.choice((1,2,2,3)), random.randint(70,135))
skin = Image.alpha_composite(skin, veins.filter(ImageFilter.GaussianBlur(.7)))

shade, light, eyes = layer(), layer(), layer()
sh, li, e = ImageDraw.Draw(shade), ImageDraw.Draw(light), ImageDraw.Draw(eyes)
dots = []
i = 0
for p_ in P:
    name = p_[0]
    for b in p_[4]:
        u, v = uv[i]; i += 1; w, h, dp = b[3], b[4], b[5]
        faces = [(u+dp,v,w,dp),(u+dp+w,v,w,dp),(u,v+dp,dp,h),(u+dp,v+dp,w,h),(u+dp+w,v+dp,dp,h),(u+2*dp+w,v+dp,w,h)]
        for n, (fx,fy,fw,fh) in enumerate(faces):
            X, Y, FW, FH = int(fx*S), int(fy*S), int(fw*S), int(fh*S)
            # sunken edges and dark joints
            sh.rectangle((X,Y,X+FW-1,Y+FH-1), outline=(30,24,34,105), width=4)
            if n >= 2 and h > 5 and name != "head":
                for k in range(14):
                    al = int(115*(1-k/14))
                    sh.line((X,Y+k,X+FW,Y+k), fill=(40,30,42,al)); sh.line((X,Y+FH-1-k,X+FW,Y+FH-1-k), fill=(40,30,42,al))
                li.line((X+FW//2,Y+14,X+FW//2,Y+FH-14), fill=(225,222,212,70), width=max(2,FW//5))  # bone under skin
            if "finger" in name and n >= 2:
                for k in range(FH//2): sh.line((X,Y+FH-1-k,X+FW,Y+FH-1-k), fill=(22,16,20,int(235*(1-k/(FH/2)))))
            if name.endswith("shin") and n >= 2:
                for k in range(FH//3): sh.line((X,Y+FH-1-k,X+FW,Y+FH-1-k), fill=(48,38,28,int(190*(1-k/(FH/3)))))
            if name == "chest" and h == 5 and n == 3:  # ribs and sternum
                for r in range(4):
                    yy = Y+7+r*9
                    for x0, x1, a0, a1 in ((X+2,X+FW//2-2,190,340),(X+FW//2+2,X+FW-2,200,350)):
                        li.arc((x0,yy,x1,yy+14), a0, a1, fill=(228,224,214,150), width=3)
                        sh.arc((x0,yy+4,x1,yy+18), a0, a1, fill=(44,34,48,170), width=3)
                sh.line((X+FW//2,Y+4,X+FW//2,Y+FH), fill=(50,40,52,150), width=3)
            if name == "body" and n == 3:  # hollow belly
                sh.ellipse((X+4,Y+6,X+FW-4,Y+FH-6), fill=(46,38,52,110))
            if name == "head" and h == 6:
                face = skin.crop((X,Y,X+FW,Y+FH)).filter(ImageFilter.GaussianBlur(3.5)); skin.paste(face,(X,Y))
                if n == 3:  # no mouth, no nose: only two deep hollows with a point of light
                    for ex, ey in ((11,26),(29,28)):
                        sh.ellipse((X+ex-6,Y+ey-4,X+ex+6,Y+ey+6), fill=(18,14,22,215))
                        dots.append((X+ex,Y+ey))
skin = Image.alpha_composite(skin, light.filter(ImageFilter.GaussianBlur(1.6)))
skin = Image.alpha_composite(skin, shade.filter(ImageFilter.GaussianBlur(2.2)))
# fine grain so the skin does not look smeared up close
grain = np.array(skin, float); grain[...,:3] *= 1 + .16*noise(W,H,2)[...,None] + .08*(np.random.rand(H,W,1)-.5)
skin = Image.fromarray(np.clip(grain,0,255).astype(np.uint8), "RGBA")
for x, y in dots:
    ImageDraw.Draw(skin).ellipse((x-1,y-1,x+1,y+1), fill=(250,252,255,255))
    e.ellipse((x-1,y-1,x+1,y+1), fill=(248,252,255,255))
base = "src/main/resources/assets/theforgotten/textures/entity/"
skin.save(base+"forgotten.png"); eyes.save(base+"forgotten_eyes.png")

# ---------------- Java ----------------
f = lambda n: f"{float(n)}f"
parts, i = [], 0
for name, parent, pv, rot, boxes in P:
    b = "ModelPartBuilder.create()"
    for bx in boxes:
        b += f".uv({uv[i][0]}, {uv[i][1]}).cuboid({', '.join(f(q) for q in bx)})"; i += 1
    parts.append(f'        ModelPartData {name} = {parent}.addChild("{name}", {b},\n'
                 f'                ModelTransform.of({", ".join(f(q) for q in pv+rot)}));')
fields = "\n".join(f"    private final ModelPart {p[0]};" for p in P)
getter = {p[0]: p[1] for p in P}
binds = "\n".join(f'        this.{n} = {"root" if par=="root" else "this."+par}.getChild("{n}");' for n,par in getter.items())
template = open("tools/ForgottenModel.template").read()
open("src/client/java/dev/forgotten/client/ForgottenModel.java","w").write(
    template.replace("//FIELDS",fields).replace("//BINDS",binds).replace("//PARTS","\n".join(parts)))

# ---------------- preview ----------------
def rot(r):
    a,b,c = r
    X=np.array([[1,0,0],[0,np.cos(a),-np.sin(a)],[0,np.sin(a),np.cos(a)]])
    Y=np.array([[np.cos(b),0,np.sin(b)],[0,1,0],[-np.sin(b),0,np.cos(b)]])
    Z=np.array([[np.cos(c),-np.sin(c),0],[np.sin(c),np.cos(c),0],[0,0,1]])
    return Z@Y@X
K = 2
cw, ch = 900*K, 640*K
canvas = np.zeros((ch,cw,3)) + (14,18,22)
zbuf = np.full((ch,cw), 1e9)
tx = np.array(skin.convert("RGB"), float); glow = np.array(eyes, float)
for view, ox in ((0.0,170),(0.6,450),(2.6,730)):
    T = {"root":(np.eye(3),np.zeros(3))}; i = 0
    for name,parent,pv,r,boxes in P:
        R,t = T[parent]; t = t+R@np.array(pv,float); R = R@rot(r); T[name]=(R,t)
        for x0,y0,z0,w,h,dp in boxes:
            u,v = uv[i]; i += 1; x1,y1,z1 = x0+w,y0+h,z0+dp
            # origin, edge along u, edge along v, uv rectangle
            faces = [((x0,y0,z0),(w,0,0),(0,h,0),(u+dp,v+dp,w,h)), ((x1,y0,z1),(-w,0,0),(0,h,0),(u+2*dp+w,v+dp,w,h)),
                     ((x0,y0,z1),(0,0,-dp),(0,h,0),(u,v+dp,dp,h)), ((x1,y0,z0),(0,0,dp),(0,h,0),(u+dp+w,v+dp,dp,h)),
                     ((x0,y0,z1),(w,0,0),(0,0,-dp),(u+dp,v,w,dp)), ((x0,y1,z1),(w,0,0),(0,0,-dp),(u+dp+w,v,w,dp))]
            for o,du,dv,(fu,fv,fw,fh) in faces:
                V = rot((0,view,0))
                o = V@(R@np.array(o,float)+t); du = V@(R@np.array(du,float)); dv = V@(R@np.array(dv,float))
                M = np.array([[du[0],dv[0]],[du[1],dv[1]]])*11*K
                if abs(np.linalg.det(M)) < 1: continue
                org = np.array([(ox+o[0]*11)*K,(330+o[1]*11)*K])
                c = np.array([org, org+M[:,0], org+M[:,1], org+M.sum(1)])
                lo = np.maximum(c.min(0).astype(int),0); hi = np.minimum(c.max(0).astype(int)+2,[cw,ch])
                gx,gy = np.meshgrid(np.arange(lo[0],hi[0]),np.arange(lo[1],hi[1]))
                a,b_ = np.einsum("ij,jyx->iyx", np.linalg.inv(M), np.stack([gx+.5-org[0],gy+.5-org[1]]))
                depth = o[2]+a*du[2]+b_*dv[2]
                m = (a>=0)&(a<1)&(b_>=0)&(b_<1)&(depth<zbuf[gy,gx])
                sx = ((fu+a[m]*fw)*S).astype(int); sy = ((fv+b_[m]*fh)*S).astype(int)
                n = np.cross(du,dv); n /= np.linalg.norm(n)+1e-9
                lit = .42 + .5*abs(n[2]) + .12*abs(n[1])
                col = tx[sy,sx]*lit
                al = glow[sy,sx,3:4]/255
                col = col*(1-al) + glow[sy,sx,:3]*al
                canvas[gy[m],gx[m]] = col; zbuf[gy[m],gx[m]] = depth[m]
Image.fromarray(np.clip(canvas,0,255).astype(np.uint8)).resize((900,640), Image.LANCZOS).save("preview.png")
# close-up of head and chest
Image.fromarray(np.clip(canvas,0,255).astype(np.uint8)).crop((100*K,20*K,240*K,230*K)).resize((560,840), Image.LANCZOS).save("closeup.png")
