"""Synthesises every sound as mono OGG (mono is required for positional audio in Minecraft)."""
import numpy as np, subprocess, json, os, wave
rng = np.random.default_rng(11); SR = 44100
OUT = "src/main/resources/assets/theforgotten/"
t = lambda s: np.arange(int(s*SR))/SR
def band(x, lo, hi):
    f = np.fft.rfft(x); q = np.fft.rfftfreq(len(x), 1/SR)
    f *= 1/(1+(lo/(q+1e-6))**4) / (1+(q/hi)**4)
    return np.fft.irfft(f, len(x))
noise = lambda s: rng.standard_normal(int(s*SR))
def env(n, a, r):
    e = np.ones(n); A, R = int(a*SR), int(r*SR)
    e[:A] = np.linspace(0,1,A)**2; e[-R:] *= np.linspace(1,0,R)**2
    return e
def put(dst, src, at, gain=1):
    i = int(at*SR); n = min(len(src), len(dst)-i); dst[i:i+n] += src[:n]*gain
def room(x, tail, mix):
    ir = noise(tail)*np.exp(-t(tail)*(5/tail)); ir = band(ir, 100, 2500)
    n = len(x)+len(ir); wet = np.fft.irfft(np.fft.rfft(x,n)*np.fft.rfft(ir,n), n)
    wet /= np.abs(wet).max()+1e-9; out = wet*mix*np.abs(x).max()
    out[:len(x)] += x*(1-mix); return out

def norm(x): return x/(np.abs(x).max()+1e-9)
def formant(src, spec): return sum(g*band(src, f*.86, f*1.16) for f, g in spec)
def click(freq, decay=600, dur=.02):
    s = t(dur); return norm(np.sin(2*np.pi*freq*s)*np.exp(-s*decay) + .5*noise(dur)*np.exp(-s*decay*1.6))
def creak(dur, r0, r1, body):
    """A train of tiny irregular clicks: vocal fry, tendons, wet throat."""
    x = np.zeros(int(dur*SR)); at = 0.0
    while at < dur-.03:
        put(x, click(body*rng.uniform(.8,1.25), 450), at, rng.uniform(.4,1))
        at += 1/(np.interp(at,[0,dur],[r0,r1])*rng.uniform(.7,1.35))
    return x
def breath():
    x = np.zeros(int(4.6*SR))
    d = 1.4   # thin, snagging inhale that rises
    n = noise(d); g = t(d)/d
    inh = formant(n, ((900,.8),(2100,.5)))*(1-g) + formant(n, ((1500,.9),(3100,.6)))*g
    inh *= env(len(inh), .7, .25)*(1+.8*np.clip(band(noise(d),4,14)*9,-1,1))
    put(x, norm(inh), .1, .45)
    d = 2.3   # long wet exhale out of a chest that is too big
    ex = norm(formant(noise(d), ((230,1),(620,.7),(1100,.25))))
    ex *= .6+.4*norm(band(noise(d),8,30))
    put(x, ex*env(len(ex), .35, 1.2), 2.0, .9)
    put(x, creak(1.5, 34, 11, 190)*env(int(1.5*SR),.2,.7), 2.5, .5)
    return room(x, .35, .08)
def step(lo, hi, thud, crunch):
    """Bare heel, then the long toes settle one after another."""
    x = np.zeros(int(.8*SR)); s = t(.35)
    put(x, np.sin(2*np.pi*thud*s*(1-s*.8))*np.exp(-s*17), .02, 1.0)
    put(x, norm(band(noise(.3), lo, hi)*np.exp(-t(.3)*18)), .025, .5)
    for k in range(3):
        put(x, norm(band(noise(.05), lo, hi*1.3)*np.exp(-t(.05)*90)), .11+k*rng.uniform(.03,.06), .22-k*.04)
    for _ in range(crunch*2):
        put(x, norm(band(noise(.014), 1100, 7000)*np.exp(-t(.014)*300)), rng.uniform(.02,.4), rng.uniform(.04,.25))
    if rng.random() < .5: put(x, click(rng.uniform(1600,2400), 500), rng.uniform(.2,.5), .12)  # a joint
    return x
def branch():
    x = np.zeros(int(.9*SR))
    put(x, creak(.16, 30, 140, 700)*np.linspace(.1,.7,int(.16*SR))**2, .0, .5)  # the wood bends first
    for at, g in ((.17,1.0),(rng.uniform(.2,.25),.55),(rng.uniform(.33,.5),.2)):
        c = band(noise(.11), 350, 8000)*np.exp(-t(.11)*55)
        c = norm(c) + .7*np.sin(2*np.pi*rng.uniform(300,800)*t(.11))*np.exp(-t(.11)*40)
        put(x, norm(c), at, g)
    return room(x, .8, .22)
def throat(dur, f0, spec, rough, sub=.5):
    s = t(dur); f = np.interp(s, np.linspace(0,dur,len(f0)), f0)
    f = f*(1 + .03*np.sin(2*np.pi*5.5*s) + rough*norm(band(noise(dur),2,40)))
    ph = np.cumsum(f)/SR
    src = (2*(ph % 1)-1) + sub*(2*((ph*.5) % 1)-1) + .8*(2*((ph*1.018) % 1)-1)
    src *= 1 - .7*rough*(np.sin(2*np.pi*31*s) > .3)   # the voice breaks
    src += 2.5*rough*noise(dur)
    return norm(formant(src, spec))
def scream():
    """Almost a woman calling, then the voice sinks far lower than a person can."""
    d = 3.2
    y = throat(d, [390,720,760,640,690,300,95], ((800,1),(1350,.8),(2600,.35)), .09)
    y *= env(len(y), .5, 1.1)
    x = np.zeros(int(4.2*SR)); put(x, y, .05); put(x, y, .62, .28)  # it comes back off the trees
    return band(room(x, 2.8, .7), 130, 2300)
def syllable(d):
    vowels = (((700,1),(1200,.7)), ((400,.8),(2200,1)), ((350,1),(800,.6)), ((550,1),(1800,.8)))
    v = vowels[rng.integers(4)]
    y = norm(formant(noise(d), v)) + .35*norm(band(noise(d), 3500, 8000))*(t(d) < .04)
    return y*env(len(y), d*.3, d*.4)
def whisper():
    """Something that has learned the rhythm of speech, but no words."""
    x = np.zeros(int(2.6*SR)); at = .7
    for phrase in range(2):
        for _ in range(rng.integers(3,6)):
            d = rng.uniform(.11,.23); put(x, syllable(d), at, rng.uniform(.6,1)); at += d*.85
        at += .22
    swell = room(x[::-1], 1.0, .9)[::-1][-len(x):]   # reverb that arrives before the voice
    out = norm(x) + .45*norm(swell)
    put(out, creak(.5, 40, 14, 260), 2.0, .25)
    return room(out, .5, .15)
def observe():
    """A pressure you feel before you hear it, with a neck clicking somewhere."""
    d = 4.5; s = t(d)
    drone = sum(np.sin(2*np.pi*f*s + rng.uniform(0,6))*g for f, g in ((41,1),(43.7,1),(61.5,.5),(87,.35),(174.9,.12)))
    drone = norm(drone)*(.7+.3*np.sin(2*np.pi*.6*s))*env(len(s), 2.2, 1.6)
    ring = norm(np.sin(2*np.pi*3120*s)+np.sin(2*np.pi*3137*s))*env(len(s), 3.0, 1.0)*.035
    x = drone*.8 + ring
    put(x, creak(.6, 9, 26, 900)*env(int(.6*SR),.1,.2), rng.uniform(1.6,2.4), .45)
    return x
def vanish():
    d = 1.3; g = t(d)/d
    n = noise(d)
    y = norm(formant(n, ((300,1),(700,.5))))*(1-g) + norm(formant(n, ((1400,1),(2600,.6))))*g
    y *= g**2.5
    y += .6*np.sin(2*np.pi*np.cumsum(30+90*g**3)/SR)*g**2
    y[-int(.015*SR):] *= np.linspace(1,0,int(.015*SR))   # then sudden silence
    x = np.zeros(int(1.6*SR)); put(x, y, 0); put(x, click(120, 60, .15), 1.38, .35); return x
def attack():
    y = throat(1.0, [110,310,240,70], ((500,1),(1150,.8),(2400,.3)), .25, sub=.9)
    y = norm(np.tanh(2.2*y))*env(len(y), .12, .45)
    put(y, np.sin(2*np.pi*52*t(.3))*np.exp(-t(.3)*12), .13, 1.3)
    put(y, norm(band(noise(.12), 200, 2500)*np.exp(-t(.12)*40)), .13, .7)
    return room(y, .4, .1)

defs = {  # name: (generator, variants, attenuation distance, peak)
 "breath":(breath,3,16,.6), "step_soft":(lambda:step(150,1400,62,5),4,24,.6),
 "step_hard":(lambda:step(400,3500,85,2),3,24,.55), "step_wood":(lambda:step(120,900,120,1),3,24,.6),
 "run":(lambda:step(150,2600,55,9),4,40,.85), "branch":(branch,4,32,.7),
 "scream_far":(scream,2,48,.6), "whisper":(whisper,3,12,.45), "observe":(observe,2,48,.5),
 "vanish":(vanish,2,24,.5), "attack":(attack,2,16,.8)}
os.makedirs(OUT+"sounds", exist_ok=True); index = {}
for name, (gen, count, dist, peak) in defs.items():
    files = []
    for i in range(1, count+1):
        y = gen(); y = y/np.abs(y).max()*peak; y[-200:] *= np.linspace(1,0,200)
        with wave.open("/tmp/s.wav","wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((y*32767).astype(np.int16).tobytes())
        subprocess.run(["ffmpeg","-y","-loglevel","error","-i","/tmp/s.wav","-c:a","libvorbis","-q:a","5",
                        f"{OUT}sounds/{name}{i}.ogg"], check=True)
        files.append({"name": f"theforgotten:{name}{i}", "attenuation_distance": dist})
    index[name] = {"subtitle": "subtitles.theforgotten."+name, "sounds": files}
json.dump(index, open(OUT+"sounds.json","w"), indent=2)

names = {"breath":("Heavy breathing","Schweres Atmen"),"step_soft":("Footsteps","Schritte"),
 "step_hard":("Footsteps","Schritte"),"step_wood":("Creaking footsteps","Knarrende Schritte"),
 "run":("Something runs","Etwas rennt"),"branch":("Branch snaps","Ast bricht"),
 "scream_far":("Distant scream","Ferner Schrei"),"whisper":("Whispering","Flüstern"),
 "observe":("Something is near","Etwas ist in der Nähe"),"vanish":("Air rushes","Luft zieht"),"attack":("Attack","Angriff")}
for i, (lang, ent) in enumerate((("en_us","The Forgotten"),("de_de","Der Vergessene"))):
    d = {"entity.theforgotten.forgotten": ent, **{"subtitles.theforgotten."+k: v[i] for k, v in names.items()}}
    json.dump(d, open(OUT+f"lang/{lang}.json","w"), indent=2, ensure_ascii=False)
