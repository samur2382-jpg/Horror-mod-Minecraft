"""Renders poses dumped from the real ForgottenModel class (see README) into an animated GIF."""
import sys, re
exec(open("tools/gen_model.py").read().split("K = 2")[0])
frames = {}
for l in open(sys.argv[1]):
    q = l.split()
    if q[0] == "F": cur = frames.setdefault((int(q[1]),int(q[2])), {})
    else: cur[q[1]] = list(map(float,q[2:]))
tx = np.array(skin.convert("RGB"), float); glow = np.array(eyes, float)
CW, CH, Z = 300, 400, 6.4
def draw(pose, label):
    can = np.zeros((CH,CW,3)) + (14,18,22); zb = np.full((CH,CW),1e9)
    V = rot((0,0.75,0)); T = {"root":(np.eye(3),np.zeros(3))}; i = 0
    for name,parent,pv,r,boxes in P:
        ox,oy,oz,pi,ya,ro,sx_,sy_,sz_ = pose[name]
        M_,t = T[parent]; t = t+M_@np.array([ox,oy,oz]); M_ = M_@rot((pi,ya,ro))@np.diag([sx_,sy_,sz_]); T[name]=(M_,t)
        for x0,y0,z0,w,h,dp in boxes:
            u,v = uv[i]; i += 1; x1,y1,z1 = x0+w,y0+h,z0+dp
            for o,du,dv,(fu,fv,fw,fh) in [((x0,y0,z0),(w,0,0),(0,h,0),(u+dp,v+dp,w,h)),((x1,y0,z1),(-w,0,0),(0,h,0),(u+2*dp+w,v+dp,w,h)),
                    ((x0,y0,z1),(0,0,-dp),(0,h,0),(u,v+dp,dp,h)),((x1,y0,z0),(0,0,dp),(0,h,0),(u+dp+w,v+dp,dp,h)),
                    ((x0,y0,z1),(w,0,0),(0,0,-dp),(u+dp,v,w,dp)),((x0,y1,z1),(w,0,0),(0,0,-dp),(u+dp+w,v,w,dp))]:
                o=V@(M_@np.array(o,float)+t); du=V@(M_@np.array(du,float)); dv=V@(M_@np.array(dv,float))
                A = np.array([[du[0],dv[0]],[du[1],dv[1]]])*Z
                if abs(np.linalg.det(A)) < 1: continue
                org = np.array([CW/2+o[0]*Z, 215+o[1]*Z]); c = np.array([org,org+A[:,0],org+A[:,1],org+A.sum(1)])
                lo = np.maximum(c.min(0).astype(int),0); hi = np.minimum(c.max(0).astype(int)+2,[CW,CH])
                if (hi <= lo).any(): continue
                gx,gy = np.meshgrid(np.arange(lo[0],hi[0]),np.arange(lo[1],hi[1]))
                a,b = np.einsum("ij,jyx->iyx",np.linalg.inv(A),np.stack([gx+.5-org[0],gy+.5-org[1]]))
                depth = o[2]+a*du[2]+b*dv[2]; m = (a>=0)&(a<1)&(b>=0)&(b<1)&(depth<zb[gy,gx])
                px = ((fu+a[m]*fw)*S).astype(int); py = ((fv+b[m]*fh)*S).astype(int)
                n = np.cross(du,dv); n /= np.linalg.norm(n)+1e-9
                col = tx[py,px]*(.5+.5*abs(n[2])+.12*abs(n[1])); al = glow[py,px,3:4]/255
                can[gy[m],gx[m]] = col*(1-al)+glow[py,px,:3]*al; zb[gy[m],gx[m]] = depth[m]
    im = Image.fromarray(np.clip(can,0,255).astype(np.uint8)); ImageDraw.Draw(im).text((10,10),label,fill=(200,200,200))
    return im
labels = ["Anstarren","Gehen","Aufbaeumen + Sprint","Angriff","Verschwinden","Stillstehen"]
out = []
for f in range(48):
    sheet = Image.new("RGB",(CW*3,CH*2))
    for k in range(6): sheet.paste(draw(frames[(f,k)], labels[k]), (CW*(k%3), CH*(k//3)))
    out.append(sheet)
out[0].save(sys.argv[2], save_all=True, append_images=out[1:], duration=60, loop=0)
sheet = Image.new("RGB",(CW*3*1, CH*2)); 
for k,f in enumerate((40,8,8,14,24,40)): sheet.paste(draw(frames[(f,k)], labels[k]), (CW*(k%3), CH*(k//3)))
sheet.save("/tmp/sheet.png")
