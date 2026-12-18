"""Draws the ingredient icons (see README.md in this folder).

  python draw.py              makes the icons that do not exist yet
  python draw.py okra besan   makes these again
  python draw.py all          makes all of them again

NEW INGREDIENT: add its id to recipes.json, then add  I['its-id'] = ...  below, above "MAKE THE FILES".
  - a Fluent emoji fits?  put its Color .svg in fluent/ and write  I['mango']=fl('mango')
  - a powder in a bowl    I['x']=bowl(powder(('#light','#middle','#dark')),WOOD)
  - dal, beans in a bowl  look at I['toor-dal'] or I['chickpeas']
  - a jar, leaves, seeds  look at I['ghee'], I['mint'], I['cumin-seeds']
Every drawing lives in a 100 x 100 square; the size is made equal for all icons at the end.
"""
import math,random,re,colorsys,os,json,sys,subprocess,tempfile
HERE=os.path.dirname(os.path.abspath(__file__)); ASSETS=os.path.join(HERE,'..','..','app','src','main','assets')
N=0
def uid():
    global N; N+=1; return f'g{N}'
def lin(stops,a=(0,0,1,1),units='objectBoundingBox'):
    i=uid(); s=''.join(f'<stop offset="{o}" stop-color="{c}"/>' for o,c in stops)
    return i,f'<linearGradient id="{i}" gradientUnits="{units}" x1="{a[0]}" y1="{a[1]}" x2="{a[2]}" y2="{a[3]}">{s}</linearGradient>'
def rad(c,op,cx,cy,r):
    i=uid(); return i,f'<radialGradient id="{i}" cx="{cx}" cy="{cy}" r="{r}"><stop offset="0" stop-color="{c}" stop-opacity="{op}"/><stop offset="1" stop-color="{c}" stop-opacity="0"/></radialGradient>'
SH='#7a2a6e'
def P(d,l,b,k,hl=.55,sh=.28,ang=(.2,0,.75,1)):
    'one glossy shape: light top-left, dark bottom-right, violet shadow'
    i,g=lin([(0,l),(.5,b),(1,k)],ang); j,h=rad('#ffffff',hl,.3,.2,.5); m,s=rad(SH,sh,.75,1.02,.6)
    return f'<defs>{g}{h}{s}</defs><path d="{d}" fill="url(#{i})"/><path d="{d}" fill="url(#{m})"/><path d="{d}" fill="url(#{j})"/>'
def E(cx,cy,rx,ry=None):
    ry=ry or rx; return f'M{cx-rx},{cy} a{rx},{ry} 0 1 0 {2*rx},0 a{rx},{ry} 0 1 0 {-2*rx},0 Z'
def T(s,x=0,y=0,r=0,k=1,px=0,py=0,kx=None):
    return f'<g transform="translate({x} {y}) rotate({r} {px} {py}) scale({kx or k} {k})">{s}</g>'
def line(d,c,w,op=1): return f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" opacity="{op}"/>'
def gl(d,w,op=.5): # blurred highlight stroke
    return f'<g filter="url(#blur)">{line(d,"#fff",w,op)}</g>'
def tube(d,l,b,k,w,ang=(0,0,0,1)):
    return line(d,k,w)+T(line(d,b,w*.8),-w*.04,-w*.06)+T(line(d,l,w*.35,.9),-w*.1,-w*.16)
def fl(name,f=None):
    s=open(os.path.join(HERE,'fluent',name+'.svg'),encoding='utf-8').read(); u=uid()
    s=re.sub(r'(id="|url\(#|href="#)([^")]+)',lambda m:m.group(1)+u+m.group(2),s)
    if f: s=re.sub(r'#[0-9A-Fa-f]{6}\b',lambda m:f(m.group(0)),s)
    s=re.sub(r'<svg[^>]*>','<svg width="100" height="100" viewBox="0 0 32 32" fill="none">',s,count=1)
    return s
def hls(c): return colorsys.rgb_to_hls(*[int(c[i:i+2],16)/255 for i in(1,3,5)])
def hexs(h,l,s): return '#%02x%02x%02x'%tuple(round(max(0,min(1,v))*255) for v in colorsys.hls_to_rgb(h%1,max(0,min(1,l)),max(0,min(1,s))))
def leafpath(L,W,teeth=0,amp=0,peak=.45):
    'leaf from (0,0) up to (0,-L)'
    pts=[];n=60
    for side in(1,-1):
        rng=range(n+1) if side==1 else range(n,-1,-1)
        for i in rng:
            t=i/n; e=t**(math.log(.5)/math.log(peak)); w=W/2*math.sin(math.pi*e)**.85
            if teeth: w+=amp*(((t*teeth)%1)-.5)*math.sin(math.pi*e)
            pts.append((side*w,-L*t))
    return 'M'+' L'.join(f'{x:.2f},{y:.2f}' for x,y in pts)+'Z'
def leaf(L,W,c,x,y,r,veins=4,teeth=0,amp=0,peak=.45,vein='#eaffc8',vop=.55):
    s=P(leafpath(L,W,teeth,amp,peak),*c,hl=.4,ang=(0,.2,1,.8))+line(f'M0,0 L0,{-L*.9}',vein,max(.9,W*.045),vop)
    for i in range(veins):
        t=.2+.6*i/max(1,veins-1); w=W*.33*math.sin(math.pi*t)
        s+=line(f'M0,{-L*t} Q{w*.6},{-L*t-L*.05} {w},{-L*t-L*.13} M0,{-L*t} Q{-w*.6},{-L*t-L*.05} {-w},{-L*t-L*.13}',vein,max(.6,W*.025),vop*.8)
    return T(s,x,y,r)
G1=('#a8e063','#56ab3f','#1f6b3a'); G2=('#8fdc6a','#3f9a44','#14573a'); G3=('#d8f08a','#93cc4a','#4c8f35')
WOOD=('#e8b27a','#b9713f','#74392c'); CER=('#ffffff','#d9d3ee','#948bbd'); BLUE=('#8fd0ff','#3f8ff0','#3b45c4'); TERRA=('#f2a06f','#c8623f','#7e2f35'); STEEL=('#ffffff','#bcc6d6','#6f7a99')
def bowl(content,c):
    i,g=lin([(0,c[2]),(1,c[1])],(0,0,0,1))
    back=f'<defs>{g}</defs><path d="{E(50,52,42,12)}" fill="url(#{i})"/>'
    d='M8,52 C10,56 28,64 50,64 C72,64 90,56 92,52 C93,76 76,92 50,92 C24,92 7,76 8,52Z'
    return back+content+P(d,*c,hl=.45)+gl('M14,62 C17,74 24,81 32,85',2.6,.65)
HEAP='M13,53 C20,34 36,21 50,21 C64,21 80,34 87,53 C80,64 66,66 50,66 C34,66 20,64 13,53Z'
def inheap(x,y):
    if y>60 or y<22: return False
    half=37*math.sqrt(max(0,1-((53-min(y,53))/32)**1.9)); return abs(x-50)<half
def powder(c,grains=150,size=.75,seed=1):
    R=random.Random(seed); s=P(HEAP,*c,hl=.5,sh=.22)
    for _ in range(grains*3):
        x,y=R.uniform(13,87),R.uniform(23,60)
        if inheap(x,y): s+=f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{R.uniform(.5,1)*size:.2f}" fill="{R.choice(["#ffffff",c[2],c[2]])}" opacity="{R.uniform(.25,.6):.2f}"/>'
    return s
def pile(item,step,seed=1,jit=.35):
    R=random.Random(seed); pts=[]
    y=25
    while y<62:
        x=14+R.uniform(0,step)
        while x<87:
            px,py=x+R.uniform(-jit,jit)*step,y+R.uniform(-jit,jit)*step*.6
            if inheap(px,py): pts.append((px,py))
            x+=step
        y+=step*.62
    return ''.join(T(item(R),x,y,R.uniform(0,360)) for x,y in sorted(pts,key=lambda p:p[1]))
I={}
keep=dict(potato='potato',brinjal='eggplant',tomato='tomato',carrot='carrot',capsicum='bell_pepper',cucumber='cucumber',ginger='ginger_root',garlic='garlic',lemon='lemon',rajma='beans',milk='glass_of_milk',butter='butter',egg='egg',peanuts='peanuts',salt='salt',water='droplet')
keep['green-peas']='pea_pod'; keep['rice']='cooked_rice'
for k,v in keep.items(): I[k]=fl(v)
def redonion(c):
    h,l,s=hls(c); return hexs(.93+(h-.08)*.5,l*.86,min(1,s*.75+.05))
I['onion']=fl('onion',redonion)
def greenchilli(c):
    h,l,s=hls(c); return hexs(.27+((h+.2)%1-.12)*.25,l*.95,s*.75) if (h>.8 or h<.06) else hexs(h+.03,l*.74,s*.72)
I['green-chilli']=fl('hot_pepper',greenchilli)
# --- vegetables
s=''
for x,r in((-1,-58),(-1,-28),(1,28),(1,58)): s+=leaf(62,34,G1,50,92,r,4)
cr=('#fffdf2','#f7e8c8','#d8b98c')
for x,y,r in((50,28,15),(34,33,13),(66,33,13),(24,46,12),(76,46,12),(42,44,14),(59,44,14),(33,57,12),(67,57,12),(50,58,15)): 
    s+=P(E(x,y,r),*cr,hl=.8,sh=.16)
    for a in range(0,360,72): s+=P(E(x+r*.52*math.cos(math.radians(a)),y+r*.5*math.sin(math.radians(a)),r*.42),*cr,hl=.7,sh=.1)
s+=leaf(52,30,G3,44,95,-50,4)+leaf(52,30,G3,56,95,50,4)+leaf(34,30,G3,50,96,0,3)
I['cauliflower']=s
pod='M0,-42 C7,-41 11,-30 10,-12 C9,10 4,30 0,42 C-4,30 -9,10 -10,-12 C-11,-30 -7,-41 0,-42Z'
def okra(x,y,r,k=1):
    q=P(pod,*G1,hl=.4)+line('M-3.6,-32 C-5,-10 -3,14 0,36',G1[0],1.6,.9)+line('M4,-32 C5.5,-10 3.4,14 .6,36','#1f6b3a',1.3,.55)
    q+=P('M-10,-30 C-10,-41 -6,-44 -2.6,-45 L-2.6,-53 C-2.6,-55 2.6,-55 2.6,-53 L2.6,-45 C6,-44 10,-41 10,-30 C6,-27 3,-31 0,-28 C-3,-31 -6,-27 -10,-30Z','#c9ec7c','#7fbf3e','#3d7d33')
    return T(q,x,y,r,k)
pent='M'+' L'.join(f'{(19+1.7*math.cos(5*math.radians(a)))*math.sin(math.radians(a)):.2f},{-(19+1.7*math.cos(5*math.radians(a)))*math.cos(math.radians(a)):.2f}' for a in range(0,360,6))+'Z'
sl=P(pent,*G1)+T(P(pent,'#f6ffd8','#dff0a6','#b5d473',sh=.08),0,0,0,.82)
for a in range(0,360,72): sl+=T(P('M0,-13.5 C4.6,-13.5 5,-6 0,-3.5 C-5,-6 -4.6,-13.5 0,-13.5Z','#8fbf52','#79ad42','#5c9036',hl=.1,sh=0)+P(E(0,-9,2.7,3.1),'#fffef2','#f5edc9','#d6c48c'),0,0,a)
I['okra']=okra(36,46,38)+okra(60,44,16)+T(sl,66,72)
I['bottle-gourd']=T(P('M-5,-40 C-5,-47 -3,-50 1,-54 L5,-51 C3,-47 5,-45 5,-40Z','#b9a15a','#8a7a3c','#57502e')+P('M-8,-38 C-8,-45 8,-45 8,-38 C8.5,-22 12,-15 18,-4 C28,14 22,44 0,44 C-22,44 -28,14 -18,-4 C-12,-15 -8.5,-22 -8,-38Z','#e9f8ae','#a9d766','#5a9c46')+gl('M-5,-34 C-5,-18 -12,-8 -15,6 C-18,18 -15,28 -10,34',4.5,.6),53,52,32)
s=leaf(64,46,G1,48,94,-52,5)+leaf(64,46,G1,52,94,52,5)+P(E(50,50,36,36),'#e9fbb4','#a6d860','#4f9a44')
def cab(d,v,c=('#dcf7a0','#93cf56','#458f41')): return P(d,*c)+line(v,'#f6ffdc',1.7,.8)
s+=cab('M52,15 C78,14 92,40 84,68 C74,70 58,52 52,15Z','M56,24 C62,44 72,58 83,66 M60,36 C66,36 72,34 77,30 M66,48 C73,48 80,46 85,42')
s+=cab('M46,15 C22,14 8,40 15,70 C30,70 46,50 46,15Z','M43,24 C38,44 28,58 17,67 M40,36 C34,37 28,35 23,31 M34,49 C27,50 20,48 15,44')
s+=cab('M14,62 C26,50 46,52 58,64 C66,73 68,84 64,92 C44,98 18,88 14,62Z','M19,66 C34,66 50,76 60,90 M32,69 C38,65 44,63 50,63 M32,69 C32,76 34,82 38,88 M46,77 C52,75 57,74 62,75',G3)
s+=cab('M86,62 C76,50 62,56 54,68 C48,78 50,88 54,93 C72,96 86,84 86,62Z','M81,66 C70,70 62,80 57,91 M72,73 C66,70 62,69 58,70 M72,73 C74,79 73,84 70,89',G3)
I['cabbage']=s
def bean(d): return line(d,'#1f6b3a',12.5)+T(line(d,'#58ad3f',10.2),-.5,-.8)+T(line(d,'#b7e66e',3.6,.95),-1.6,-2.4)
def bn(r,x,y): return T(line('M-38,-6 L-44,-10','#8fc24a',3.4)+bean('M-36,-4 C-18,12 16,14 36,-2')+line('M38,-4 L45,-10','#3d8f3c',3.4)+''.join(f'<ellipse cx="{a}" cy="{b}" rx="4" ry="2.6" fill="#d4f59a" opacity=".5"/>' for a,b in((-20,3.5),(-6,7.5),(9,7.6),(23,3.6))),x,y,r)
I['green-beans']=bn(-62,32,50)+bn(-40,52,50)+bn(-18,60,68)
s=''
for a,x in((-24,-4),(22,4),(0,0)): s+=T(line('M0,0 L0,-34','#c2185b',4.6)+line('M-1,0 L-1,-34','#ff7fb0',1.4,.8)+leaf(34,22,G1,0,-18,0,4,vein='#ff8fbc',vop=.9),50+x,44,a)
s+=P('M50,38 C74,34 88,50 82,68 C76,82 58,84 53,95 C52,98 49,98 48,95 C43,84 24,82 18,68 C12,50 26,34 50,38Z','#f468a4','#b81e62','#5a0f45',sh=.35)+gl('M24,54 C24,48 30,44 37,44',5,.55)+line('M30,74 C36,78 42,80 46,84','#7d1450',1.4,.5)
I['beetroot']=T(s,0,2)
# --- herbs
def spin(x,y,r,L,W,c): return T(line('M0,14 L0,-10','#8fcf5a',4.4),x,y,r)+leaf(L,W,c,x,y,r,5,peak=.4)
I['spinach']=spin(50,74,-42,56,34,G2)+spin(50,74,42,56,34,G2)+spin(50,78,0,70,42,('#8fdc6a','#3c9c45','#176039'))+P('M41,80 C44,77 56,77 59,80 L58,87 C55,90 45,90 42,87Z','#ffc27a','#e0803c','#a24a2c')
I['mint']=line('M50,94 C50,74 50,60 50,40','#4aa86a',3.6)+leaf(46,34,('#86ecaa','#2fb57a','#0c6b58'),50,70,-74,5,9,3)+leaf(46,34,('#86ecaa','#2fb57a','#0c6b58'),50,70,74,5,9,3)+leaf(40,30,('#a6f5bd','#45c78a','#14806a'),50,50,-40,4,8,2.6)+leaf(40,30,('#a6f5bd','#45c78a','#14806a'),50,50,40,4,8,2.6)+leaf(42,28,('#c4ffd0','#62d89b','#1f9578'),50,50,0,4,8,2.4)
def cor(R):
    p=[]
    for a in range(-128,129,3):
        t=math.radians(a); r=R*(.68+.22*abs(math.cos(1.45*t))+.09*math.cos(9.5*t)); p.append((r*math.sin(t),-r*math.cos(t)-R*.2))
    return 'M0,0 L'+' L'.join(f'{x:.2f},{y:.2f}' for x,y in p)+'Z'
def corl(x,y,r,R,c=('#a5ea5f','#4db544','#167244')):
    v=''.join(f'M0,0 L{R*.75*math.sin(math.radians(a)):.1f},{-R*.75*math.cos(math.radians(a))-R*.2:.1f} ' for a in(-62,-30,0,30,62))
    return T(P(cor(R),*c,hl=.45)+line(v,'#e6ffc0',1.1,.6),x,y,r)
s=''
for x,y in((22,44),(78,44),(50,30),(36,52),(65,52)): s+=line(f'M50,95 Q50,72 {x},{y}','#5cb84a',3)
I['coriander-leaves']=s+corl(23,46,-38,23)+corl(77,46,38,23)+corl(50,34,0,25)+corl(36,60,-14,19,('#c6f57f','#6cc94e','#27854a'))+corl(65,60,14,19,('#c6f57f','#6cc94e','#27854a'))
def tref(x,y,r,k=1,c=G1):
    o=''
    for a in(-72,72,0): o+=leaf(27,21,c,0,0,a,3,peak=.62)
    return T(o,x,y,r,k)
s=line('M50,95 C50,70 50,60 50,44 M50,76 Q36,70 26,60 M50,70 Q64,66 75,56','#6bb84a',3.2)
I['methi']=s+tref(25,60,-30)+tref(76,57,30)+tref(50,44,0,1.22,('#c3f07a','#6dbf45','#2a7d3f'))
cl=('#7ed06a','#2f8f47','#0c4f3a'); s=line('M50,97 C50,70 50,40 50,24','#7fae4a',3)
for i,(y,L) in enumerate(((84,30),(67,35),(50,35),(35,29))): s+=leaf(L,14.5,cl,50,y,-62+i*5,3)+leaf(L,14.5,cl,50,y-4,62-i*5,3)
I['curry-leaves']=s+leaf(28,14.5,('#a4e37a','#4dab52','#1b6b43'),50,30,0,3)
bl=('#d7dc9a','#9aa75c','#5c6a3c'); I['bay-leaf']=leaf(84,32,bl,30,92,14,6,vein='#f3f3cf',vop=.8)+leaf(84,32,('#e3e5a8','#adb768','#6b7743'),64,94,-30,6,vein='#fbfadb',vop=.85)
# --- dals, grains
def disc(r,c): return lambda R: P(E(0,0,r,r*.8),*c,hl=.6,sh=.15)+line(f'M{-r*.5},{r*.1} A{r*.6},{r*.45} 0 0 0 {r*.5},{r*.1}',c[2],.6,.5)
I['toor-dal']=bowl(P(HEAP,'#f7b733','#e08a1c','#a85418')+pile(disc(5.6,('#ffe18a','#f9b233','#c9741a')),8.4,3),BLUE)
mg=('#b8e07a','#5f9e3c','#2c5f30')
def moongb(x,y,r): return T(P(E(0,0,7,5.4),*mg)+line('M-2.6,-1.6 L2.6,-1.6','#f4ffdc',1.5,.9),x,y,r)
I['moong-dal']=bowl(P(HEAP,'#fff0a0','#f0cf55','#b98f2f')+pile(lambda R:P(E(0,0,4.4,2.7),'#fffbd0','#ffe679','#d6ab3a',hl=.5,sh=.1),5.6,5),TERRA)+moongb(74,88,-20)+moongb(87,83,30)+moongb(62,92,10)
ck=('#fff0cf','#eac48a','#b07f4d')
def chana(k=1): return P('M0,-8 C3,-11 5,-9 5,-7 C10,-4 10,6 4,9 C0,11 -6,10 -8,5 C-11,-2 -6,-8 0,-8Z',*ck)+line('M1,-6 C0,-1 0,3 1,7','#b98a55',1,.6)
I['chickpeas']=bowl(P(HEAP,'#e6bd82','#c7965c','#8f6238')+pile(lambda R:T(chana(),0,0,0,.95),12.5,8,.2),STEEL)
wh=('#ffe08a','#eab040','#a8681f')
def ear(x,y,r,k):
    o=line('M0,40 L0,-20','#c98a2e',2.6)
    for i in range(5):
        for s_ in(-1,1): o+=T(P('M0,0 C6,-4 6,-12 0,-16 C-5,-12 -5,-4 0,0Z',*wh),s_*2,12-i*9,s_*32)+line(f'M{s_*8},{-2-i*9} L{s_*15},{-16-i*9}','#d9a440',.9)
    return T(o+T(P('M0,0 C5,-4 5,-12 0,-16 C-5,-12 -5,-4 0,0Z',*wh),0,-30),x,y,r,k)
I['wheat-flour']=bowl(powder(('#fffaf0','#f1e2c9','#cdb08a'),70,.6,2),WOOD)+ear(80,66,24,.82)
I['besan']=bowl(powder(('#fff3b0','#f6d364','#c9962f'),90,.6,3),STEEL)+T(chana(),70,86,10,.95)+T(chana(),85,81,-40,.95)
I['rava']=bowl(powder(('#fffbe6','#f7e7b5','#cfb06a'),420,1.25,4),BLUE)
I['poha']=bowl(P(HEAP,'#f7f0e2','#dfd2ba','#a8977c')+pile(lambda R:T(P('M-6,0 C-5,-4 4,-5 6.4,-1 C6,3.6 -4,4.4 -6,0Z','#ffffff','#f8f1e2','#cdbb9c',hl=.6,sh=.1),0,0,0,R.uniform(.85,1.2)),7.4,9),TERRA)
def sevs(seed=4):
    R=random.Random(seed); o=P(HEAP,'#f5b52e','#d98a18','#9c5412')
    for _ in range(95):
        x,y=R.uniform(16,84),R.uniform(26,58)
        if not inheap(x,y): continue
        a=R.uniform(-60,60); L=R.uniform(8,13); b=R.uniform(-7,7)
        d=f'M{-L},0 Q{-L/2},{b} 0,0 T{L},0'; o+=T(line(d,'#a85d10',3.3)+line(d,'#ffc52e',2.5)+T(line(d,'#fff0a0',.9,.9),-.3,-.5),x,y,a)
    return o
I['sev']=bowl(sevs(),STEEL)
# --- dairy and jars
def cube(x,y,a,h,top,left,right):
    w=a*.866; t=f'M{x},{y} L{x+w},{y+a/2} L{x},{y+a} L{x-w},{y+a/2}Z'
    return f'<g stroke-linejoin="round" stroke-width="2.4">'+''.join(f'<defs>{lin([(0,c[0]),(1,c[1])],(0,0,1,1))[1]}</defs><path d="{d}" fill="url(#g{N})" stroke="url(#g{N})"/>' for d,c in((f'M{x-w},{y+a/2} L{x},{y+a} L{x},{y+a+h} L{x-w},{y+a/2+h}Z',left),(f'M{x+w},{y+a/2} L{x},{y+a} L{x},{y+a+h} L{x+w},{y+a/2+h}Z',right),(t,top)))+'</g>'+gl(f'M{x-w*.7},{y+a*.48} L{x-w*.1},{y+a*.16}',2,.9)
pn=(('#ffffff','#fff4d8'),('#fbeccb','#e9cfa4'),('#e6cba8','#b98fa0'))
I['paneer']=cube(50,10,30,24,*pn)+cube(26,38,28,22,*pn)+cube(73,40,28,22,*pn)
pot='M24,38 C6,50 8,92 50,92 C92,92 94,50 76,38Z'
I['curd']=P(pot,*TERRA)+gl('M19,56 C16,66 19,76 26,83',3.4,.5)+P('M18,30 C18,22 82,22 82,30 L80,40 C70,46 30,46 20,40Z','#ffb98c','#d8744c','#93413c')+P(E(50,29,30,7.6),'#ffffff','#fbf6ee','#d9cfe0',sh=.1)+P('M30,28 C34,18 46,22 50,14 C56,20 68,19 70,28 C64,33 36,33 30,28Z','#ffffff','#fdf9f2','#d8cfe2',sh=.12)+line('M38,27 C44,22 52,25 60,23','#d9cfe0',1.6,.9)
I['cream']=bowl(P('M11,52 C14,40 26,40 30,34 C34,26 44,30 48,20 C51,12 58,14 56,20 C66,22 66,32 72,35 C80,38 86,44 89,52 C82,64 18,64 11,52Z','#ffffff','#fff8ea','#e3d3d8',sh=.12)+line('M26,48 C38,52 58,50 68,42 M36,39 C46,43 56,40 61,33','#dccbd2',2.2,.85),BLUE)
def jar(fill,lid,level=40):
    o=P('M22,34 C22,28 26,26 32,26 L68,26 C74,26 78,28 78,34 L78,82 C78,90 74,94 66,94 L34,94 C26,94 22,90 22,82Z','#f2fbff','#cfe8f7','#9db9dd',sh=.12)
    o+=P(f'M27,{level} C36,{level-3} 64,{level+3} 73,{level} L73,81 C73,87 70,89.500 65,89.500 L35,89.500 C30,89.500 27,87 27,81Z',*fill)
    return o+gl('M32,34 L32,78',4,.8)+P('M26,12 C26,9 28,8 31,8 L69,8 C72,8 74,9 74,12 L74,22 C74,25 72,26 69,26 L31,26 C28,26 26,25 26,22Z',*lid)
I['ghee']=jar(('#fff09a','#ffc62e','#d98412'),('#ffd98a','#e09a3a','#93552c'),42)+f'<ellipse cx="50" cy="42" rx="23" ry="2.6" fill="#fff6b8" opacity=".8"/>'
I['oil']=P('M41,10 L59,10 L59,28 C59,36 76,40 76,54 L76,86 C76,92 72,95 66,95 L34,95 C28,95 24,92 24,86 L24,54 C24,40 41,36 41,28Z','#fffbe0','#ffe88a','#e6b347',sh=.1)+P('M28.500,52 C36,50 64,54 71.500,52 L71.500,85 C71.500,89 69,91 65,91 L35,91 C31,91 28.500,89 28.500,85Z','#ffe25e','#f9b61e','#d47c10')+P('M39,4 L61,4 C62.500,4 63,5 63,6 L63,14 L37,14 L37,6 C37,5 37.500,4 39,4Z','#b6ea7a','#58ad3f','#2a7040')+T(P('M0,-12 C7,-3 9,1 9,5 A9,9 0 0 1 -9,5 C-9,1 -7,-3 0,-12Z','#fff8c8','#ffe06a','#f2b01e'),50,72)+gl('M33,50 C32,62 32,72 33,82',3.6,.8)
# --- masala powders with their plant in front
I['turmeric']=bowl(powder(('#ffe45c','#ffb51c','#d9740c'),110,.7,11),WOOD)+T(fl('ginger_root',lambda c:(lambda h,l,s:hexs(.085,l*.93,min(1,s*1.1)))(*hls(c))),52,56,0,.44)
I['red-chilli-powder']=bowl(powder(('#ff7a4a','#e2321e','#93151f'),110,.7,12),WOOD)+T(fl('hot_pepper'),52,53,0,.46)
def dh(x,y,r=8): return T(P(E(0,0,r),'#f3dca0','#c99c56','#85572f')+''.join(line(f'M0,{-r*.9} Q{q*r},0 0,{r*.9}','#8a5c30',.8,.6) for q in(-1.3,-.5,.5,1.3))+line(f'M0,{-r} L0,{-r-2.6}','#8a5c30',1.6),x,y,12)
I['coriander-powder']=bowl(powder(('#e8c896','#bb8b52','#7c5230'),150,.8,13),WOOD)+dh(66,86)+dh(82,78)+dh(84,92,6.5)
def anise(x,y,k): return T(''.join(T(P('M0,-3 C6,-8 5,-18 0,-23 C-5,-18 -6,-8 0,-3Z','#d08a58','#8d4a2c','#4c2322')+P(E(0,-12,2,3),'#f7b27c','#b5602f','#6d2f22'),0,0,a) for a in range(0,360,45))+P(E(0,0,3.4),'#d08a58','#7d4028','#4c2322'),x,y,0,k)
def stick(x,y,r,L=40,w=10):
    return T(P(f'M{-L},{-w/2} L{L},{-w/2} C{L+4},{-w/2} {L+4},{w/2} {L},{w/2} L{-L},{w/2} C{-L-4},{w/2} {-L-4},{-w/2} {-L},{-w/2}Z','#e9a56a','#b5642f','#6f3021',ang=(0,0,0,1))+line(f'M{-L+4},{.4} L{L-6},{-.4}','#7d3a22',1.1,.6)+P(E(L+.5,0,3.600,w/2),'#f6c491','#c77a42','#7a3a24')+line(f'M{L-.8},{-w*.18} a2,{w*.16} 0 1 1 1.200,{w*.34}','#6f3021',1.3),x,y,r)
I['garam-masala']=bowl(powder(('#c98a5a','#8d4c2b','#4d2420'),150,.8,14),CER)+anise(76,78,.86)
I['amchur']=bowl(powder(('#f3dcb0','#d2a873','#946c48'),130,.7,15),CER)+T(fl('mango',lambda c:(lambda h,l,s:hexs(.24+(h if h<.5 else h-1)*.18,l*.93,s*.8))(*hls(c))),54,54,0,.44)
def resin(x,y,r,k): return T(P('M-9,-2 L-4,-9 L5,-8 L10,0 L5,8 L-5,8Z','#ffe0a0','#e79a3a','#9c5320')+line('M-4,-9 L-1,-1 L5,-8 M-1,-1 L-5,8','#fff1cc',1,.6),x,y,r,k)
I['hing']=jar(('#fff8c4','#f7dd72','#cfa038'),('#ffe25e','#f2b01e','#b9781a'),50)+resin(70,86,10,1.1)+resin(86,80,-30,.9)+resin(84,92,50,.75)
def crumb(R): return P(leafpath(R.uniform(8,12),R.uniform(5,7.500)),*R.choice([('#b9c46e','#7a8a3c','#434f28'),('#a3b35c','#66793a','#374526'),('#cfd28a','#95964a','#57552e')]),hl=.3)
I['kasuri-methi']=bowl(P(HEAP,'#7a8a3c','#56682f','#333f22')+pile(crumb,6.4,21),WOOD)+tref(78,90,14,.72)
def paste():
    return P('M11,52 C16,42 28,42 32,36 C38,28 46,34 52,26 C58,22 62,30 68,34 C78,36 86,44 89,52 C82,64 18,64 11,52Z','#fffbe0','#f5e3a8','#c9a566',sh=.14)+line('M26,48 C38,52 56,50 66,42 M38,41 C46,44 54,41 58,35','#cfae70',2.2,.8)
I['ginger-garlic-paste']=bowl(paste(),CER)+T(fl('ginger_root'),56,50,0,.42)+T(fl('garlic'),6,54,0,.42)
# --- whole spices, drawn big
def seed(L,W,c,x,y,r,n=3):
    o=P(leafpath(L,W),*c)
    for i in range(n):
        q=(i-(n-1)/2)/n*1.25*W/1; o+=line(f'M0,{-L*.06} Q{q},{-L*.5} 0,{-L*.94}',c[0],max(.8,W*.06),.8)
    return T(o+line(f'M0,{-L} L{W*.08},{-L-L*.1}',c[2],1.2),x,y,r)
cu=('#e6bf82','#a8763f','#5c3a24')
I['cumin-seeds']=''.join(seed(42,13,cu,*p,n=4) for p in((20,58,18),(44,48,-32),(62,52,24),(90,62,-38),(20,92,52),(58,94,-8),(70,96,44),(38,84,-50)))
aj=('#d9cf94','#9c8a4c','#5a4b2c')
I['ajwain']=''.join(seed(23,16,aj,*p,n=4) for p in((24,34,10),(47,28,-30),(70,36,20),(90,52,-20),(16,62,40),(42,58,0),(64,64,-35),(82,80,15),(28,88,-15),(54,92,30)))
def ball(x,y,r,c): return P(E(x,y,r),*c,hl=.6)
ms=('#a8626a','#5a2a35','#26121f')
I['mustard-seeds']=''.join(ball(x,y,r,ms) for x,y,r in((50,24,10),(33,34,10.5),(66,36,11),(20,50,10),(48,46,11),(82,54,10.5),(34,62,11.5),(64,60,11),(16,74,10),(48,78,11.5),(76,76,11),(32,86,9.5),(62,91,8)))
def pep(x,y,r,a):
    k=('#8d8078','#4a3c3a','#1d1519'); o=P(E(0,0,r),*k,hl=.45)
    for q in range(0,360,60): o+=line(f'M0,0 Q{r*.5*math.cos(math.radians(q+25)):.1f},{r*.5*math.sin(math.radians(q+25)):.1f} {r*.86*math.cos(math.radians(q)):.1f},{r*.86*math.sin(math.radians(q)):.1f}','#17100f',1.5,.6)
    return T(o+T(line(f'M0,0 L{r*.6},{-r*.35}','#cabdb2',1,.5),-1,-1),x,y,a)
I['black-pepper']=''.join(pep(*p) for p in((48,25,14.5,0),(24,46,14.5,30),(72,44,15,70),(47,57,15.5,15),(22,77,13.5,50),(75,75,15,100),(49,85,12,20)))
def clove(x,y,r,k):
    c=('#c98a66','#7d4230','#3f1d20')
    o=P('M-4.5,-12 C-5,10 -3,30 0,38 C3,30 5,10 4.500,-12Z',*c)
    for a in(-62,62,-24,24): o+=T(P('M-3.600,0 C-5,-8 -2,-13 0,-16 C2,-13 5,-8 3.600,0Z',*c),a*.06,-12,a)
    return T(o+P(E(0,-22,9),'#e8b088','#a8624a','#5d2d2c')+line('M-5,-24 Q0,-29 5,-24','#f6cfae',1.4,.7),x,y,r,k)
I['cloves']=clove(34,42,-28,1.16)+clove(70,46,24,1.16)+clove(50,60,4,.96)
I['cinnamon']=stick(48,34,-24,36,13)+stick(54,56,-24,36,14)+stick(50,74,20,36,14)
# --- sweet
cb=(('#ffffff','#ffffff'),('#eef3ff','#cdd6f2'),('#cdd2f0','#9f9fd2'))
I['sugar']=bowl(powder(('#ffffff','#f3f5ff','#c3c8e8'),380,1.2,16),TERRA)+cube(66,66,15,13,*cb)+cube(84,71,13,11,*cb)
jg=(('#ffd27a','#eda03c'),('#d98427','#a85a1c'),('#a8561f','#6d2f22'))
j=cube(48,12,42,32,*jg); R=random.Random(5)
for _ in range(46):
    x=R.uniform(16,82); y=R.uniform(28,74); j+=f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{R.uniform(.6,1.700):.1f}" fill="{R.choice(["#ffe2a0","#7d3a1c"])}" opacity="{R.uniform(.25,.6):.2f}"/>' if abs(x-48)/36+abs(y-33)/21<1 or (y>38+abs(x-48)*-.58+16 and y<66+ (36-abs(x-48))*.5) else ''
I['jaggery']=j+cube(78,66,15,12,*jg)+cube(22,74,12,9,*jg)

# ================================================================ SESSION 11: the big recipe catalogue (95 ingredients)
for k,v in {'coconut':'coconut','banana':'banana','sweet-corn':'ear_of_corn','prawns':'shrimp','fish':'fish','chicken':'poultry_leg','mutton':'meat_on_bone','pork':'cut_of_meat','bread':'bread','sweet-potato':'roasted_sweet_potato','leafy-greens':'leafy_green','noodles':'steaming_bowl','mango':'mango'}.items(): I[k]=fl(v)
def hue(f): return lambda c: hexs(*f(*hls(c)))
I['raw-mango']=fl('mango',hue(lambda h,l,s:(.24+(h if h<.5 else h-1)*.18,l*.93,s*.8)))
# --- vegetables
def nana(a,c=('#c6ec7a','#6fb543','#2f7136')):
    d='M16,10 C4,48 34,90 80,84 C87,83 87,77 81,75 C54,70 36,46 30,10 C28,5 18,5 16,10Z'
    return T(P(d,*c,hl=.45)+line('M22,14 C20,46 44,74 76,79',c[2],1.4,.4)+P('M15,12 C15,4 17,-2 21,-3 C26,-3 29,4 31,12 C26,15 20,15 15,12Z','#b9cf72','#7a8f43','#454f2c')+P(E(82,79.5,4.5),'#7d6a45','#54452f','#2f2620'),0,0,a,1,23,0)
I['raw-banana']=T(nana(-34)+nana(-14)+nana(7),-2,2,12,.86,50,50)
def gourd(d,c,ridges,x=50,y=50,r=40,k=1,stem=True,w=1.6):
    s=P('M-3.5,-40 C-4,-47 -2,-52 3,-55 L7,-52 C4,-48 4,-44 4,-40Z','#b6c86a','#75913f','#42592f') if stem else ''
    return T(s+P(d,*c,hl=.45)+''.join(line(q,c[2],w,.6)+T(line(q,c[0],w*.7,.8),w*.8,0) for q in ridges),x,y,r,k)
RG='M0,-43 C7,-43 10,-34 11,-18 C13,4 17,20 13,34 C10,44 -10,44 -13,34 C-17,20 -13,4 -11,-18 C-10,-34 -7,-43 0,-43Z'
RR=['M-4,-40 C-7,-14 -11,14 -8,39','M0,-42 C0,-14 -1,14 0,42','M4,-40 C7,-14 11,14 8,39']
I['ridge-gourd']=gourd(RG,G1,RR,38,50,34,1.02)+gourd(RG,G1,RR,66,52,14,.95)
def bitter(x,y,r,k):
    c=('#b4ea70','#5fae40','#1f6b35'); R=random.Random(3)
    o=P('M0,-44 C8,-40 15,-22 15,0 C15,22 8,40 0,47 C-8,40 -15,22 -15,0 C-15,-22 -8,-40 0,-44Z',*c)+line('M1,-44 C1,-50 4,-54 8,-56','#7fa13f',3.6)
    for row in range(-34,38,8):
        w=14*math.cos(row/47*1.45)
        for q in(-.85,-.3,.3,.85): o+=T(P(E(0,0,3,4.2),'#d2f794','#77c24a','#2f7d3b',hl=.7,sh=.1),q*w+R.uniform(-.8,.8),row+R.uniform(-1.5,1.5)+(4 if q in(-.3,.85) else 0))
    return T(o,x,y,r,k)
I['bitter-gourd']=bitter(36,50,30,1)+bitter(68,50,8,.94)
PG='M0,-30 C11,-26 17,-12 17,2 C17,16 10,28 0,32 C-10,28 -17,16 -17,2 C-17,-12 -11,-26 0,-30Z'
def stripe(x): return f'M{x*.25},-27 C{x},-12 {x*1.1},12 {x*.3},29'
def parwal(x,y,r,k,c=('#a9dc6a','#4f9a3e','#1d5a31')): return T(line('M0,-29 L2,-38','#7f9a45',3.4)+P(PG,*c)+''.join(line(stripe(q),'#dff5ad',2,.75) for q in(-12,-4,4,12)),x,y,r,k)
I['pointed-gourd']=parwal(30,40,-28,1.02)+parwal(70,38,24,1.02)+parwal(50,64,70,1.06)
IG='M0,-30 C8,-30 12,-22 12,-10 L12,12 C12,24 8,31 0,31 C-8,31 -12,24 -12,12 L-12,-10 C-12,-22 -8,-30 0,-30Z'
def tind(x,y,r,k): return T(line('M0,-29 L1,-36','#86a349',3)+P(IG,'#a6e070','#4ba344','#176038')+''.join(line(f'M{q*.6},-24 C{q},-10 {q},8 {q*.7},24','#e4fac0',1.5,.7) for q in(-8,-2.5,3,8)),x,y,r,k)
tc=P(E(0,0,17,16),'#9ad867','#4a9f42','#1c6638')+P(E(0,0,14,13),'#f4ffdc','#d5efa9','#a3cf74',sh=.08)+''.join(T(P(E(0,-7,2.6,3.6),'#fffef0','#eaf2c2','#b8cf86',sh=.05),0,0,a) for a in range(0,360,60))
I['ivy-gourd']=tind(30,38,-32,1.1)+tind(62,34,16,1.1)+T(tc,68,74,-12)+tind(34,70,66,.95)
I['ash-gourd']=T(P('M-6,-41 C-6,-48 -3,-52 2,-54 L6,-51 C3,-47 5,-44 6,-40Z','#b9c47a','#7f9450','#4b5c35')+P('M0,-42 C26,-42 37,-18 37,6 C37,32 20,46 0,46 C-20,46 -37,32 -37,6 C-37,-18 -26,-42 0,-42Z','#eef7e2','#a9cba0','#5d8f74')+''.join(f'<ellipse cx="{x}" cy="{y}" rx="{a}" ry="{b}" fill="#fff" opacity=".35"/>' for x,y,a,b in((-14,-16,9,6),(12,-24,7,4),(16,6,10,6),(-18,14,8,6),(2,28,11,5))),40,48,-22)+T(P(E(0,0,25,23),'#c4dcb4','#86b587','#4f8468')+P(E(0,-.5,21.5,19.5),'#ffffff','#f2f8ea','#cfe0cc',sh=.08)+P(E(0,0,9,8),'#f8fbea','#dfecc9','#b5cda5',sh=.05)+''.join(f'<ellipse cx="{6*math.cos(math.radians(a)):.1f}" cy="{5*math.sin(math.radians(a)):.1f}" rx="1.7" ry="1.1" fill="#b9a774"/>' for a in range(0,360,60)),72,72)
pk=('#ffc25a','#f48a20','#b3471f'); s=''
for x,w in((-30,15),(30,15),(-16,18),(16,18),(0,17)): s+=P(E(x,0,w,30 if abs(x)>20 else 33 if x else 34),*pk,hl=.42,sh=.2)
I['pumpkin']=T(s,50,60)+P('M42,30 C44,22 40,14 46,9 L55,8 C53,15 56,23 59,30 C54,34 46,34 42,30Z','#b4d46a','#6f9c3e','#3d6430')
def dpod(x,y,r,L): return T(tube(f'M0,{-L} C6,{-L/3} -5,{L/3} 2,{L}','#c8ec86','#6ba846','#2d6a3a',8.5,(0,0,1,0))+line(f'M-2.5,{-L+3} C3,{-L/3} -8,{L/3} -1,{L-3}','#2d6a3a',1,.55),x,y,r)
def dcut(x,y,r): return T(tube('M-11,0 L11,0','#c8ec86','#6ba846','#2d6a3a',12)+P(E(12.5,0,4,6),'#f6ffd8','#d6eaa6','#97bb64',sh=.05)+P(E(12.5,0,1.7,2.6),'#fffef0','#eae3b4','#b9a56a',sh=0),x,y,r)
I['drumstick']=dpod(36,50,28,46)+dpod(50,48,10,47)+dpod(63,50,-12,45)+dcut(70,84,-12)+dcut(40,90,14)
def cpod(a,L,c=G1): return T(line(f'M0,0 C{L*.08},{-L*.4} {-L*.05},{-L*.7} {L*.02},{-L}',c[2],6.5)+line(f'M-.4,0 C{L*.08-.4},{-L*.4} {-L*.05-.4},{-L*.7} {L*.02-.4},{-L}',c[1],5)+line(f'M-1.2,-6 C{L*.08-1.2},{-L*.4} {-L*.05-1.2},{-L*.7} {L*.02-1.2},{-L+4}',c[0],1.6,.9)+line(f'M{L*.02},{-L} l1,-5',c[2],1.5),50,90,a)
I['cluster-beans']=''.join(cpod(a,L) for a,L in((-42,70),(42,70),(-28,78),(28,78),(-14,82),(14,82),(0,84)))+P('M42,84 C46,80 54,80 58,84 L56,96 C53,99 47,99 44,96Z','#c5dd82','#83a34a','#4a6532')
def fpod(x,y,r,k=1):
    d='M-40,-4 C-30,-16 14,-20 38,-6 C44,-2 42,3 37,5 C14,18 -28,16 -40,-4Z'
    return T(line('M-39,-4 L-47,-8','#7fa13f',3.4)+P(d,'#cdf08c','#82c152','#3b8040',hl=.4)+''.join(P(E(a,b,7.5,6),'#def7a6','#93cf5e','#5fa64b',hl=.5,sh=.06) for a,b in((-22,-1),(-5,-1.5),(12,-1.5),(27,-1)))+line('M-36,-6 C-26,-15 14,-18 37,-7','#e9fbc0',1.3,.8),x,y,r,k)
I['flat-beans']=fpod(48,26,-14)+fpod(52,50,8)+fpod(48,76,-10)
I['radish']=T(''.join(leaf(L,17,c,0,-8,a,4,6,4) for a,L,c in((-44,40,G1),(44,40,G1),(-20,50,G2),(20,50,G2),(0,52,G3)))+P('M-15,-10 C-10,-17 10,-17 15,-10 C20,4 12,30 5,46 C2,54 -1,60 -3,61 C-4,56 -3,52 -5,46 C-12,30 -20,4 -15,-10Z','#ffffff','#f3eef6','#b9aed2',sh=.22)+''.join(line(q,'#b9aed2',1.2,.8) for q in('M-12,6 L-4,7','M3,18 L10,17','M-8,30 L-2,31')),56,40,28,.94)
I['yam']=P('M10,52 C6,30 26,14 50,14 C76,14 94,30 91,52 C90,74 72,90 48,89 C26,89 12,74 10,52Z','#b98a68','#7d5440','#432b2c')+''.join(line(q,'#3c2727',1.6,.5) for q in('M18,36 l7,-3','M30,22 l8,1','M16,56 l6,4','M24,74 l7,3','M44,17 l7,-1'))+''.join(P(E(x,y,r),'#c79c7a','#8a5f48','#50353a',sh=.1) for x,y,r in((22,27,5),(15,66,4.5),(36,86,4)))+P('M46,30 C66,24 88,36 87,54 C86,73 68,85 50,80 C34,75 30,36 46,30Z','#ffd6b8','#eaa27e','#b8625a',sh=.14)+''.join(line(q,'#ffe9d6',1.5,.7) for q in('M50,40 C62,36 76,42 78,52','M46,54 C58,50 72,56 74,66','M50,68 C56,66 62,68 64,73'))
d='M0,10 C-8,-4 -30,-12 -38,-4 C-46,10 -34,34 0,62 C34,34 46,10 38,-4 C30,-12 8,-4 0,10Z'
I['colocasia-leaves']=line('M50,34 C49,18 52,8 60,2','#8d4a78',5)+T(P(d,'#8fd877','#3c9149','#0f4c38')+line('M0,10 L0,56 M0,12 C-12,10 -26,8 -33,4 M0,12 C12,10 26,8 33,4 M0,22 C-10,24 -22,26 -30,22 M0,22 C10,24 22,26 30,22 M0,36 C-6,39 -13,41 -18,40 M0,36 C6,39 13,41 18,40','#e3fbc0',1.7,.75),50,28,0,1.06)
def yflow(x,y,k=1): return T(''.join(T(P(E(0,-5,3.8,4.6),'#fff39a','#ffd22e','#e09a12',sh=.1),0,0,a) for a in range(0,360,90))+P(E(0,0,2.4),'#f2d23a','#c99a18','#8c6a12',sh=0),x,y,15,k)
I['mustard-greens']=spin(50,82,-36,60,36,G2)+spin(50,82,36,60,36,G2)+line('M50,90 C50,60 50,40 50,16 M50,44 L38,26 M50,40 L63,24','#6fb04a',3)+leaf(44,32,G1,50,90,0,4,7,3)+yflow(50,14,1.2)+yflow(37,24)+yflow(64,22)+yflow(45,31,.8)+yflow(57,33,.8)
def sorrel(x,y,r,k): # gongura: three wide rounded lobes on a red stem
    o=line('M0,34 C1,20 0,10 0,0','#d6335f',4.2)
    for a,L,w in((-58,32,25),(58,32,25),(0,44,30)): o+=leaf(L,w,('#a6e070','#4fa347','#1c6038'),0,6,a,3,6,1.4,peak=.6,vein='#ff8fa8',vop=.85)
    return T(o,x,y,r,k)
I['gongura']=sorrel(28,46,-24,1)+sorrel(73,46,24,1)+sorrel(50,62,0,1.12)
pp='M0,-44 C10,-44 14,-30 22,-12 C32,12 24,44 0,44 C-24,44 -32,12 -22,-12 C-14,-30 -10,-44 0,-44Z'
I['raw-papaya']=T(line('M0,-42 L-2,-52','#8a9a4a',5)+P(pp,'#c2ec7e','#63b04a','#22693a')+gl('M-8,-26 C-14,-8 -20,6 -16,24',4,.6),34,50,14)+T(P(pp,'#9bd765','#4f9f45','#226538')+T(P(pp,'#fbffe6','#e4f3b8','#b5d583',sh=.08),0,0,0,.87)+P('M0,-22 C7,-16 12,2 10,14 C8,26 -8,26 -10,14 C-12,2 -7,-16 0,-22Z','#e9f2c0','#c2d78e','#8fae62',sh=.06)+''.join(P(E(x,y,3.2),'#ffffff','#f3f0da','#bdb58e',sh=.06) for x,y in((-3,-9),(4,-4),(-5,1),(2,7),(-3,13),(5,15))),68,56,-10,.9)
def lot(x,y,k): return T(P(E(0,0,24,22),'#d9b48a','#b08560','#6d4a44')+P(E(-.5,-.8,21.5,19.5),'#fffaf0','#f3e4cd','#cfae98',sh=.08)+P(E(0,0,4,3.7),'#c9a98e','#8f6a5c','#5d4047',hl=.1,sh=0)+''.join(P(E(12.5*math.cos(math.radians(a)),11.3*math.sin(math.radians(a)),4.3,3.7),'#c9a98e','#8f6a5c','#5d4047',hl=.1,sh=0) for a in range(0,360,51)),x,y,-8,k)
I['lotus-stem']=T(tube('M-32,0 L32,0','#f6dcc0','#d8ad86','#8d6254',22),50,24,-14)+lot(32,66,1)+lot(72,70,.95)
def bam(x,y,r,k):
    o=P('M0,-46 C14,-22 24,10 24,40 C16,48 -16,48 -24,40 C-24,10 -14,-22 0,-46Z','#f6e7ae','#d1ab62','#85603f')
    for d,c in (('M24,40 C22,20 8,4 -14,0 C-22,14 -24,28 -24,40 C-16,48 16,48 24,40Z',('#e9cf8c','#b98a4c','#704b3a')),('M-24,40 C-20,26 -4,14 18,14 C23,24 24,32 24,40 C16,48 -16,48 -24,40Z',('#fbeeb8','#d7b56c','#8c6845')),('M-9,-26 C-2,-18 8,-12 17,-8 C12,-24 6,-36 0,-46 C-4,-40 -7,-32 -9,-26Z',('#d9e79a','#92ab55','#566a3a'))): o+=P(d,*c,hl=.35)
    return T(o+line('M-12,4 C4,8 16,20 21,36 M-18,38 C-10,28 4,20 16,18','#8f6b40',1,.55),x,y,r,k)
I['bamboo-shoots']=bam(34,52,-14,.96)+bam(68,56,16,.88)
bf=('#d0558a','#8c2456','#471436')
I['banana-flower']=T(line('M0,-40 C0,-48 4,-52 8,-54','#8fae4c',6)+P('M0,-42 C22,-32 32,-4 24,20 C18,36 8,46 0,50 C-8,46 -18,36 -24,20 C-32,-4 -22,-32 0,-42Z',*bf)+P('M0,-42 C14,-26 18,2 8,28 C5,38 2,46 0,50 C-12,40 -22,16 -18,-10 C-15,-26 -8,-36 0,-42Z','#e67aa6','#a6326a','#5a1b45',hl=.4)+''.join(line(q,'#f7b4ce',1.1,.5) for q in('M-2,-34 C-12,-14 -13,12 -3,40','M2,-32 C8,-12 8,12 1,38'))+P('M22,-18 C40,-16 50,2 44,20 C36,14 28,6 24,-2Z','#f49bbd','#b8457c','#6b234e')+''.join(T(P(E(0,0,2.6,8),'#fffbe0','#f5dd9a','#cf9c50',sh=.05),x,y,r) for x,y,r in((27,14,-30),(30,20,-42),(24,22,-20))),48,52,10)
def oval(x,y,r,a,b,c,extra=''): return T(P(E(0,0,a,b),*c,hl=.6)+extra,x,y,r)
jc=('#f6dfba','#d3a877','#8c5f4a')
I['jackfruit-seeds']=''.join(oval(*p,21,14,jc,line('M-14,4 C-6,10 8,10 15,3','#a77c58',1.3,.6)+P('M-21,0 C-20,-9 -12,-12 -7,-12 C-11,-5 -11,5 -7,12 C-14,11 -20,7 -21,0Z','#fff6e4','#eed6b2','#c9a27a',sh=.05)) for p in((32,30,-20),(70,34,30),(50,55,4),(26,74,34),(74,74,-24)))
tb=('#b98264','#7d4b3c','#43272c')
I['tapioca']=T(P('M-44,0 C-40,-12 -10,-17 20,-15 C32,-14 36,-8 36,0 C36,8 32,14 20,15 C-10,17 -40,11 -44,0Z',*tb)+''.join(line(q,'#3f2529',1.2,.5) for q in('M-26,-8 l8,-2','M-10,9 l9,1','M4,-11 l8,0','M-30,5 l6,2')),46,28,-16)+T(P('M-40,0 C-36,-12 -8,-18 22,-16 C34,-14 38,-8 38,0 C38,8 34,14 22,16 C-8,18 -36,12 -40,0Z',*tb)+P(E(27,0,11,16),'#ffffff','#faf3e6','#d7c4bb',sh=.08)+line('M24,-4 C27,-8 31,-4 30,1 C29,6 25,6 24,2','#dccbb8',1.3)+line('M-24,-9 l8,-1 M-12,10 l9,1 M-30,5 l6,1','#3f2529',1.2,.5),46,66,12)
R=random.Random(2); s=P(HEAP,'#8a6a3c','#5f4728','#33261c')
for _ in range(46):
    x,y=R.uniform(18,82),R.uniform(27,58)
    if inheap(x,y): s+=T(line('M-11,0 Q0,%.1f 11,0'%R.uniform(-5,5),'#3b2a1c',3.6)+T(line('M-11,0 Q0,0 11,0',R.choice(['#b08a4e','#8f6d3a','#77803e']),2),-.2,-.6),x,y,R.uniform(-60,60))
kb=('#c3c46a','#8a8a3c','#4e4a28')
for x,y in((30,44),(46,32),(62,42),(50,52),(74,52)): s+=ball(x,y,5.5,kb)
I['ker-sangri']=bowl(s,TERRA)+ball(72,86,7,kb)+ball(86,80,6,kb)
# --- fruits and nuts
am=('#f3ffb4','#bfe05e','#7da53a')
def amla(x,y,r): return T(P(E(0,0,r),*am,hl=.7)+''.join(line(f'M0,{-r*.82} C{q*r*1.2},{-r*.4} {q*r*1.2},{r*.4} 0,{r*.9}','#8fb045',1.3,.7) for q in(-.95,-.4,.4,.95))+P(E(0,-r*.82,3.4,2),'#a38a4c','#75602f','#4a3d22',sh=0),x,y,(x-50)*.5)
I['amla']=leaf(34,15,G1,44,30,-58,3)+leaf(34,15,G1,52,28,44,3)+amla(50,36,21)+amla(30,66,22)+amla(70,68,22)
pr=('#ff7a6a','#d42a3c','#7c1230'); crown=P('M-11,-30 L-14,-44 L-6,-38 L0,-47 L6,-38 L14,-44 L11,-30 C5,-26 -5,-26 -11,-30Z','#ff9a78','#cf3a3c','#7c1a30')
R=random.Random(4); ar=''
for y in range(-20,24,7):
    for x in range(-24,26,7):
        q=x+(3.5 if (y//7)%2 else 0)
        if q*q/24**2+y*y/22**2<1: ar+=P(E(q+R.uniform(-.8,.8),y+R.uniform(-.8,.8),3.9,3.5),'#ff8da0','#e01f48','#8c0f34',hl=.8,sh=.1)
I['pomegranate']=T(crown+P('M0,-33 C24,-33 36,-16 36,4 C36,26 20,38 0,38 C-20,38 -36,26 -36,4 C-36,-16 -24,-33 0,-33Z',*pr),38,44,-12)+T(P(E(0,0,30,28),*pr)+P(E(0,0,26.5,24.5),'#fff6d8','#f3d9a6','#cf9d72',sh=.05)+ar,68,68)
dt=('#b5673a','#713018','#371410')
I['dates']=''.join(oval(*p,25,12.5,dt,line('M-19,-4 C-8,-8 8,-8 18,-4 M-18,5 C-6,8 8,8 19,4','#d99a66',1.1,.45)+P('M-25,0 C-28,-5 -22,-7 -19,-5 C-18,-2 -18,2 -19,5 C-22,7 -28,5 -25,0Z','#e9c98e','#b58a4e','#704e30',sh=.05)) for p in((38,26,-16),(64,46,22),(34,60,10),(60,80,-12)))
def raisin(x,y,r,c): return T(P('M-15,1 C-16,-7 -8,-11 0,-10 C9,-11 16,-6 15,1 C15,8 8,11 0,10 C-9,11 -15,8 -15,1Z',*c,hl=.6)+line('M-10,-3 C-4,-6 2,-1 9,-4 M-9,3 C-3,1 3,6 10,3',c[2],1.5,.6)+line('M-9,-4.5 C-4,-7 2,-3 8,-5.5',c[0],1,.8),x,y,r)
rg,rd=('#f7cf7a','#c98a34','#774620'),('#9a5a6a','#5c2a3e','#2c1424')
I['raisins']=raisin(34,26,-20,rg)+raisin(66,28,24,rd)+raisin(22,50,40,rd)+raisin(50,48,-6,rg)+raisin(78,52,-30,rg)+raisin(36,72,14,rg)+raisin(64,74,-18,rd)
def cashew(x,y,r,k): return T(P('M-26,-10 C-26,-22 -10,-22 -8,-12 C-5,-2 5,-2 8,-12 C10,-22 26,-22 26,-10 C26,10 14,20 0,20 C-14,20 -26,10 -26,-10Z','#fffae6','#f2d9a8','#c89a68',sh=.2)+line('M-18,0 C-10,9 10,9 18,0','#dcb780',1.2,.7),x,y,r,k)
I['cashews']=cashew(38,28,-24,1.02)+cashew(66,54,30,1.02)+cashew(34,74,8,1.02)
ad=('#dc9a62','#a35a2e','#5c2a20')
I['almonds']=seed(52,30,ad,28,66,-18,4)+seed(52,30,ad,74,62,20,4)+seed(52,31,ad,50,96,4,4)
def mak(x,y,r,s_):
    R=random.Random(s_); o=''
    for i in range(6): a=i*60+R.uniform(-12,12); o+=P(E(r*.42*math.cos(math.radians(a)),r*.4*math.sin(math.radians(a)),r*.62),'#ffffff','#fbf4e6','#d9c9c6',sh=.1)
    o+=P(E(0,0,r*.66),'#ffffff','#fdf8ee','#e4d7cf',sh=.06)
    for i in range(5): a=R.uniform(0,360); q=R.uniform(.3,.85)*r; o+=f'<ellipse cx="{q*math.cos(a):.1f}" cy="{q*math.sin(a):.1f}" rx="{R.uniform(.9,2):.1f}" ry="1" fill="#a8684a" opacity=".75"/>'
    return T(o,x,y,R.uniform(0,90))
I['makhana']=''.join(mak(*p) for p in((34,28,17,1),(68,30,17,2),(50,50,18,3),(22,62,16,4),(78,62,17,5),(50,80,17,6)))
# --- dals and beans in a bowl
def legume(rx,ry,c,extra=''): return lambda R: P(E(0,0,rx,ry),*c,hl=.6,sh=.14)+extra
def dalbowl(base,item,step,b,seed_=3,jit=.35,front=''): return bowl(P(HEAP,*base)+pile(item,step,seed_,jit),b)+front
ud=('#ffffff','#f7f0df','#cdbfb0'); I['urad-dal']=dalbowl(('#f1e9d8','#d8cbb4','#9c8c7c'),legume(4.5,3,ud),6.2,WOOD)
bu=('#7a7482','#2f2b38','#120f19'); eye=line('M-2,-2.2 L2,-2.2','#ffffff',1.3,.95); bu1=legume(8,6,bu,T(eye,0,-1,0,1.5))(0)
I['black-urad']=dalbowl(('#4a4550','#26222c','#120f19'),legume(5.6,4.3,bu,eye),8,TERRA,4,.35,T(bu1,70,87,-15)+T(bu1,86,81,25))
cd=('#fff0a0','#f5bd3f','#bf7a24'); split=lambda k: P(f'M{-6*k},{1.5*k} C{-6*k},{-5*k} {6*k},{-5*k} {6*k},{1.5*k} C{4*k},{4*k} {-4*k},{4*k} {-6*k},{1.5*k}Z',*cd,hl=.6,sh=.12)+line(f'M{-4*k},{1.8*k} L{4*k},{1.8*k}','#c98a2c',.8*k,.6)
I['chana-dal']=dalbowl(('#f0b840','#cf8a26','#8f5420'),lambda R:split(1.05),8.8,STEEL,5,.35,T(split(1.5),70,87,-12)+T(split(1.5),86,80,24))
I['masoor-dal']=dalbowl(('#f58a4a','#d25a2a','#8f3322'),disc(4.8,('#ffc79a','#fb8a4c','#c9502c')),6.8,CER)
def moongk(k): return P(E(0,0,5.6*k,4.5*k),*mg,hl=.65,sh=.14)+line(f'M{-2*k},{-1.6*k} L{2*k},{-1.6*k}','#f4ffdc',1.2*k,.9)
I['whole-moong']=dalbowl(('#6f9a44','#4a7a34','#264e2a'),lambda R:moongk(1),8,CER,6,.35,T(moongk(1.45),70,87,-14)+T(moongk(1.45),86,80,24))
def sprout(k=1): return line(f'M{3*k},{1*k} C{10*k},{-1*k} {13*k},{5*k} {18*k},{1*k}','#c9d6b4',3.6*k)+T(line(f'M{3*k},{1*k} C{10*k},{-1*k} {13*k},{5*k} {18*k},{1*k}','#ffffff',2.6*k),-.3,-.5)+moongk(k*1.1)
I['sprouts']=dalbowl(('#e6efd0','#b9cf96','#7d9a62'),lambda R:sprout(.9),11.5,BLUE,9,.3,T(sprout(1.25),64,88,-10)+T(sprout(1.15),82,76,30))
mt=('#dba874','#9c6238','#5a3226'); I['moth-beans']=dalbowl(('#a8744a','#7d4f30','#4a2c22'),legume(4.6,2.9,mt,line('M-1.5,-1.2 L1.5,-1.2','#ffe9cf',.9,.8)),6.2,CER,7)
bck=('#b07a52','#6b3f2a','#34201e')
def bchana(k=1): return T(P('M0,-8 C3,-11 5,-9 5,-7 C10,-4 10,6 4,9 C0,11 -6,10 -8,5 C-11,-2 -6,-8 0,-8Z',*bck)+line('M1,-6 C0,-1 0,3 1,7','#3a2420',1,.6),0,0,0,k)
I['black-chickpeas']=bowl(P(HEAP,'#7d5038','#54311f','#2c1a19')+pile(lambda R:bchana(.85),11.5,8,.2),BLUE)+T(bchana(1.05),68,87,10)+T(bchana(1.05),85,80,-40)
wp=('#fffbe4','#f3dfae','#c09c68'); I['white-peas']=dalbowl(('#ecd6a4','#cdb07a','#8f7250'),lambda R:P(E(0,0,5.8),*wp,hl=.7,sh=.14),10,BLUE,8,.22,ball(68,87,8,wp)+ball(85,80,7.5,wp))
def lobia(k): return P(f'M{-8*k},0 C{-8*k},{-7*k} {8*k},{-7*k} {8*k},0 C{8*k},{6*k} {3*k},{5.5*k} 0,{4.2*k} C{-3*k},{5.5*k} {-8*k},{6*k} {-8*k},0Z','#fffbe8','#f2e0ba','#c2a078',sh=.14)+P(E(0,1.5*k,2.7*k,2.1*k),'#6b5a62','#2a2028','#120c12',hl=.2,sh=0)+P(E(0,1.5*k,1,.8),'#fffffb','#f2e0ba','#cbb08a',hl=0,sh=0)
I['black-eyed-peas']=dalbowl(('#ecd9b0','#cdb284','#92765a'),lambda R:lobia(.85),11,WOOD,8,.28,T(lobia(1.2),66,88,-10)+T(lobia(1.2),85,80,26))
hg=('#d98a62','#9a4a30','#54241f'); I['horse-gram']=dalbowl(('#a35a3c','#743826','#3f1e1c'),legume(5.2,3.5,hg),7,STEEL,10)
# --- flours and grains
def grains(c,pts,rx,ry): return ''.join(T(P(E(0,0,rx,ry),*c,hl=.65),x,y,r) for x,y,r in pts)
I['ragi-flour']=bowl(powder(('#d9b09c','#a8705f','#6b4046'),130,.75,21),CER)+''.join(ball(x,y,4.6,('#c4604a','#8a3326','#4a1a1c')) for x,y in((62,90),(72,84),(82,90),(88,80),(78,76),(92,90)))
I['jowar-flour']=bowl(powder(('#fffdf2','#eee3cc','#c4ac90'),90,.65,22),TERRA)+''.join(ball(x,y,6,('#fffef2','#efe2bc','#bd9f70')) for x,y in((63,89),(76,82),(88,89),(88,74)))
I['bajra-flour']=bowl(powder(('#dcdcc4','#b0ae94','#73705f'),150,.75,23),WOOD)+grains(('#c9cfae','#8a9272','#4f5646'),((62,90,-60),(72,84,-30),(83,90,20),(88,79,60),(77,76,-80)),5.6,4)
I['maize-flour']=bowl(powder(('#fff2a8','#ffd24a','#dc9a22'),130,.75,24),CER)+T(fl('ear_of_corn'),56,50,0,.46)
rcg=('#ffffff','#f7f4ec','#c9c3cf')
I['rice-flour']=bowl(powder(('#ffffff','#f7f6f4','#cfcbd8'),60,.5,25),BLUE)+grains(rcg,((60,90,-20),(72,84,25),(84,90,-8),(88,78,50),(76,74,-40),(94,87,70)),7,2.8)
def rpin(x,y,r): return T(P('M-40,-3 C-44,-3 -44,3 -40,3 L-28,3 L-28,-3Z','#e8b27a','#b9713f','#74392c')+P('M40,-3 C44,-3 44,3 40,3 L28,3 L28,-3Z','#e8b27a','#b9713f','#74392c')+P('M-27,-7.5 L27,-7.5 C30,-7.5 30,7.5 27,7.5 L-27,7.5 C-30,7.5 -30,-7.5 -27,-7.5Z','#ffd9a6','#dd9c5c','#935233',ang=(0,0,0,1)),x,y,r)
I['maida']=bowl(powder(('#ffffff','#fbf9f5','#d5cfd8'),30,.4,26),TERRA)+rpin(58,84,-12)
def broken(c): return lambda R: P(f'M{-R.uniform(2.6,4)},0 L-1,{-R.uniform(1.8,3)} L{R.uniform(2,4)},-1 L{R.uniform(1.5,3)},2 L-2,2.4Z',*R.choice(c),hl=.5,sh=.1)
I['dalia']=bowl(P(HEAP,'#d99a52','#b06c30','#6d3c24')+pile(broken([('#ffe0a6','#e0a356','#a0622e'),('#f7cb8a','#cc863f','#8a5027'),('#fff0cc','#ecc07e','#b07c44')]),4.7,11),BLUE)+ear(82,64,24,.78)
sb=('#ffffff','#f4f2fa','#b9b4d4'); I['sabudana']=dalbowl(('#e9e6f2','#c8c4da','#8f8ab0'),lambda R:P(E(0,0,4.6),*sb,hl=.95,sh=.14),7.6,TERRA,12,.22,ball(68,88,6.5,sb)+ball(82,84,6,sb)+ball(90,74,5.5,sb))
def nest(c,seed_=1,n=60,w=1.7):
    R=random.Random(seed_); o=P('M8,58 C8,34 28,22 50,22 C72,22 92,34 92,58 C92,78 72,86 50,86 C28,86 8,78 8,58Z',c[1],c[2],c[3])
    for i in range(n):
        rx=R.uniform(12,38); ry=rx*R.uniform(.55,.72); cx,cy=50+R.uniform(-3,3),52+R.uniform(-3,5); a0=R.uniform(0,360); sp=R.uniform(110,230)
        p0=(cx+rx*math.cos(math.radians(a0)),cy+ry*math.sin(math.radians(a0))); p1=(cx+rx*math.cos(math.radians(a0+sp)),cy+ry*math.sin(math.radians(a0+sp)))
        d=f'M{p0[0]:.1f},{p0[1]:.1f} A{rx:.1f},{ry:.1f} 0 {1 if sp>180 else 0} 1 {p1[0]:.1f},{p1[1]:.1f}'
        o+=line(d,c[3],w+1)+line(d,c[1],w)+T(line(d,c[0],w*.35,.85),-.3,-.5)
    return o
I['vermicelli']=nest(('#ffe6a6','#f0b45a','#b9742e','#8a4f24'),3)
I['rice-vermicelli']=nest(('#ffffff','#f6f2ea','#cfc6cc','#a9a0b8'),5)
def puff(R): return P('M-6,0 C-7,-4 -2,-5.5 0,-4.5 C3,-6 7,-3 6.4,.5 C6,4.5 1,4.5 -1,4 C-4,5 -6,3 -6,0Z','#ffffff','#fdf6e8','#d3bfa8',hl=.6,sh=.1)
I['puffed-rice']=bowl(P(HEAP,'#f3e6d0','#dcc6a6','#a98f78')+pile(puff,8.6,13),STEEL)+T(puff(0),68,88,-20,1.2)+T(puff(0),86,80,30,1.2)
def bun(x,y,k=1): return T(P('M-24,12 C-26,-12 -14,-20 0,-20 C14,-20 26,-12 24,12 C20,18 -20,18 -24,12Z','#ffd08a','#d9873c','#8a4424')+P('M-23,10 C-18,15 18,15 23,10 C23,18 18,20 14,20 L-14,20 C-18,20 -23,18 -23,10Z','#fff2d4','#f0d2a0','#c79a6a',sh=.08)+gl('M-14,-6 C-10,-13 -2,-14 4,-14',4,.65),x,y,0,k)
I['pav']=bun(30,36,.96)+bun(70,36,.96)+bun(30,68,1)+bun(70,68,1)
R=random.Random(8); s=P('M50,8 C66,6 82,18 89,34 C97,52 90,74 76,85 C60,96 36,94 22,82 C8,70 4,48 12,32 C19,17 34,9 50,8Z','#fff0c4','#f3cf8a','#c48a4a',sh=.2)
for _ in range(34):
    a,q=R.uniform(0,360),38*math.sqrt(R.random()); x,y=50+q*math.cos(math.radians(a)),50+q*math.sin(math.radians(a)); r=R.uniform(1.8,4.6)
    s+=f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r:.1f}" fill="#fff8de" opacity=".75"/><path d="M{x-r*.8:.1f},{y+r*.5:.1f} A{r:.1f},{r:.1f} 0 0 0 {x+r*.9:.1f},{y+r*.2:.1f}" fill="none" stroke="#c98f4c" stroke-width="1" opacity=".7"/>'
for _ in range(26):
    a,q=R.uniform(0,360),38*math.sqrt(R.random()); s+=f'<ellipse cx="{50+q*math.cos(a):.1f}" cy="{50+q*math.sin(a):.1f}" rx="1.5" ry="1" fill="#4a3428" opacity=".8"/>'
I['papad']=s
bd=('#ffe68a','#f9ae24','#b9661a'); I['boondi']=dalbowl(('#e89a24','#bf6e18','#7d4216'),lambda R:P(E(0,0,5.2),*bd,hl=.7,sh=.14),8.6,BLUE,14,.25,ball(68,88,7,bd)+ball(84,82,6.5,bd))
def puri(x,y,k,r=0): return T(P(E(0,0,28,25),'#ffd98a','#e09a3a','#99551f')+''.join(P(E(a,b,q,q*.8),'#ffeab0','#f0b558','#c07a32',sh=.08) for a,b,q in((-12,-8,7),(8,-11,6),(0,4,7),(14,6,6),(-12,10,5),(3,16,4)))+''.join(f'<circle cx="{a}" cy="{b}" r="1.1" fill="#7d4420" opacity=".7"/>' for a,b in((-3,-15),(18,-4),(-20,2),(10,16),(-4,12))),x,y,r,k)
I['papdi']=puri(34,32,.92)+puri(68,42,.92,40)+puri(44,70,1,-30)
def flake(R): return P('M-7,0 C-7,-5 0,-6 4,-4.5 C8,-3 8,3 4,4.5 C-1,6 -7,4.5 -7,0Z',*R.choice([('#fff6dc','#ecd2a0','#b8925e'),('#fffaea','#f3e0ba','#c8a878')]),hl=.5,sh=.12)+line('M-4.5,0 L5,0','#c09a64',.9,.6)
I['oats']=bowl(P(HEAP,'#e6cb9a','#c6a46e','#8c6c4a')+pile(flake,8.4,15),WOOD)+T(flake(R),66,88,-10,1.2)+T(flake(R),84,82,26,1.2)
I['sattu']=bowl(powder(('#f7e2b8','#d9b57e','#9c7448'),120,.65,27),STEEL)+T(bchana(1.05),68,87,10)+T(bchana(1.05),85,80,-40)
kh=(('#fffaea','#f5e2be'),('#ecd0a2','#cfa572'),('#d0a67c','#966a5c'))
I['khoya']=cube(48,16,38,24,*kh)+cube(76,58,16,12,*kh)+''.join(P(f'M{x-5},{y+2} L{x-2},{y-4} L{x+4},{y-3} L{x+5},{y+2} L{x},{y+5}Z','#fff4dc','#ecd0a2','#b98a6a') for x,y in((20,76),(34,84),(50,88),(60,80)))
# --- spices
I['dry-red-chilli']=T(fl('hot_pepper',hue(lambda h,l,s:(h if .15<h<.5 else .985,l*.66,s*.82))),2,-2,-14,.82,50,50)+T(fl('hot_pepper',hue(lambda h,l,s:(h if .15<h<.5 else .99,l*.76,s*.85))),26,24,14,.74,50,50)
def cardm(x,y,r,k):
    c=('#d7eea0','#8fbf5e','#47803f'); return T(P('M0,-30 C10,-24 16,-10 15,4 C14,20 6,30 0,34 C-6,30 -14,20 -15,4 C-16,-10 -10,-24 0,-30Z',*c)+''.join(line(q,c[2],1.4,.65)+T(line(q,c[0],1,.8),1.2,0) for q in('M-2,-27 C-9,-10 -9,14 -2,31','M1,-28 C3,-10 3,14 1,32','M4,-25 C11,-8 11,12 4,28'))+line('M0,-29 L0,-36','#a9b56e',3),x,y,r,k)
I['cardamom']=cardm(30,40,-26,1)+cardm(68,38,22,1)+cardm(50,64,64,1)+''.join(ball(x,y,3.6,('#8a6a5a','#4d3630','#221618')) for x,y in((82,82),(90,76),(88,88)))
fs=('#e4efa0','#a3b85a','#5f7a3a'); I['fennel-seeds']=''.join(seed(40,12.5,fs,*p,n=4) for p in((22,56,20),(46,46,-30),(64,50,22),(90,60,-34),(22,92,48),(56,92,-6),(70,96,46),(40,84,-54)))
def feg(x,y,r,k=1): return T(P('M-9,-6 C-5,-9 6,-9 9,-5 C11,0 10,6 6,8 C0,10 -7,9 -9,5 C-11,1 -11,-3 -9,-6Z','#f3cf7a','#c48a36','#7a4c22')+line('M-3,-8 C0,-2 -1,4 -8,7','#7a4c22',1.7,.7),x,y,r,k)
I['fenugreek-seeds']=''.join(feg(*p,1.15) for p in((50,22,10),(28,36,60),(72,36,-20),(48,46,120),(20,58,20),(72,60,80),(46,70,-30),(24,82,150),(70,84,30)))
ss=('#fffdf0','#f4e3bc','#c9a67a')
def ses(x,y,r,k=1): return T(P(leafpath(22,13,peak=.36),*ss,hl=.6,sh=.16),x,y,r,k)
I['sesame-seeds']=''.join(ses(*p,1.15) for p in((26,38,16),(50,30,-30),(72,42,24),(92,34,-20),(20,66,50),(42,60,4),(62,66,-36),(86,72,18),(26,92,-14),(52,94,34),(78,96,-12)))
I['poppy-seeds']=bowl(P(HEAP,'#f0eae0','#cfc5ba','#8d8390')+pile(lambda R:P(E(0,0,2,1.7),'#ffffff','#eee8de','#a9a0a6',hl=.5,sh=.12),3.1,16),BLUE)
R=random.Random(6); s=''
for i in range(17):
    a=-80+i*10; L=R.uniform(34,44); b=R.uniform(-12,12); x,y=50+R.uniform(-7,7),60+R.uniform(-9,9)
    d=f'M0,12 C{b*.4:.1f},0 {b:.1f},{-L*.5:.1f} {b*.3:.1f},{-L:.1f}'
    s+=T(line(d,'#8c1020',4.6)+line(d,'#e8301f',3.2)+T(line(d,'#ff8a5a',1,.9),-.5,0)+line('M0,14 L0,4','#ffb52e',3.2)+line(f'M{b*.3:.1f},{-L:.1f} l-3,-5 M{b*.3:.1f},{-L:.1f} l3,-5','#d8201f',2.3),x,y+6,a)
I['saffron']=s
def nig(x,y,r,k): return T(P('M0,-9 C5,-6 8,2 6,8 C2,11 -4,10 -7,6 C-7,-1 -4,-7 0,-9Z','#6f6a7a','#2c2734','#0f0c16',hl=.5)+line('M0,-7 C1,0 0,5 -1,9','#8d889a',.9,.6),x,y,r,k)
I['nigella-seeds']=''.join(nig(*p) for p in((50,22,10,1),(30,32,50,1.05),(70,34,-30,1),(18,52,-10,1),(48,44,100,1.05),(82,54,40,1.05),(34,62,20,1),(62,62,-50,1.05),(20,78,70,1),(48,82,0,1),(76,80,-20,1.05)))
I['panch-phoron']=seed(36,12,cu,24,46,14,4)+feg(50,26,20,1.2)+seed(36,12,fs,74,52,18,4)+ball(42,48,7,ms)+nig(90,38,20,.95)+feg(58,58,100,1.2)+ball(20,60,7.5,ms)+seed(36,12,fs,40,88,-28,4)+nig(62,78,60,1)+seed(36,12,cu,90,90,-14,4)+ball(50,92,7,ms)+nig(22,86,-20,1)+ball(84,60,6.5,ms)
I['goda-masala']=bowl(powder(('#a87656','#6b3f30','#38211f'),160,.8,28),TERRA)+stick(70,84,-16,17,9)+clove(92,78,18,.5)
I['sambar-powder']=bowl(powder(('#f7a860','#cf6a2a','#86391f'),150,.8,29),STEEL)+T(leaf(34,14,cl,0,0,-40,3)+leaf(34,14,cl,0,0,36,3)+leaf(34,14,cl,0,0,-2,3),74,98,14,.9)
I['chaat-masala']=bowl(powder(('#dcb694','#a8805e','#664638'),190,.95,30),BLUE)+T(fl('lemon'),56,52,0,.44)
I['dry-ginger']=bowl(powder(('#fbe9c2','#e3c48c','#a98656'),110,.65,31),TERRA)+T(fl('ginger_root',hue(lambda h,l,s:(.1,min(1,l*1.08),s*.5))),52,56,0,.44)
nt=('#c99a72','#8a5a3e','#4a2c28')
I['nutmeg']=T(P('M0,-34 C19,-34 28,-16 28,4 C28,24 16,34 0,34 C-16,34 -28,24 -28,4 C-28,-16 -19,-34 0,-34Z',*nt)+''.join(line(f'M{x},{-26+abs(x)*.5} C{x*1.4},{-8} {x*1.4},{10} {x*.9},{26-abs(x)*.5}','#4f302a',1.3,.45) for x in(-18,-9,0,9,18)),36,40,-20)+T(P(E(0,0,25,28),*nt)+P(E(0,0,21.5,24.5),'#f6dfbe','#d9ae82','#9c6c50',sh=.08)+''.join(line(q,'#7d4632',2.6,.75) for q in('M-12,-14 C-6,-8 -10,0 -14,6','M0,-20 C2,-10 -4,-2 0,6','M12,-12 C6,-6 12,2 8,10','M-8,12 C-2,8 2,16 8,18')),70,64,14)
tmk=('#c48a5c','#85502f','#43251e')
def tam(x,y,r,k=1): return T(line('M-40,-2 L-48,-8','#6b4428',3.4)+P('M-41,-3 C-38,-13 -28,-14 -22,-9 C-16,-15 -4,-14 1,-8 C7,-13 18,-12 22,-5 C30,-8 41,-2 41,6 C40,15 30,18 22,14 C16,20 4,20 -2,14 C-9,18 -21,16 -25,10 C-34,12 -42,6 -41,-3Z',*tmk)+line('M-22,-8 C-20,-2 -22,4 -25,9 M1,-7 C3,0 1,8 -2,13 M22,-4 C24,2 24,8 22,13','#43251e',1.4,.6),x,y,r,k)
I['tamarind']=tam(48,26,-12)+tam(54,52,10)+T(P('M-30,0 C-28,-13 -8,-15 0,-9 C10,-15 28,-12 30,0 C28,13 10,14 0,9 C-10,14 -28,12 -30,0Z','#a85a3a','#662a20','#2f1216',hl=.6)+P(E(-14,0,7,5.5),'#8a3f30','#46191a','#210c12',sh=0)+P(E(14,0,7,5.5),'#8a3f30','#46191a','#210c12',sh=0),50,80,-6)
def kok(x,y,r,k): return T(P('M-24,0 C-26,-14 -10,-20 2,-17 C16,-18 27,-8 24,4 C22,16 6,19 -6,16 C-18,17 -24,10 -24,0Z','#a8446a','#5c1638','#260a1c',hl=.5)+P('M-15,0 C-15,-9 -4,-12 4,-9 C13,-8 17,-2 14,4 C10,10 -2,10 -8,8 C-14,7 -15,4 -15,0Z','#6d1c3e','#3c0c26','#1c0614',hl=.15,sh=0)+gl('M-18,-6 C-14,-13 -4,-15 4,-14',2.6,.55),x,y,r,k)
I['kokum']=kok(34,30,-14,1)+kok(70,40,30,1)+kok(30,64,20,1)+kok(62,74,-16,1.08)
# --- meat
R=random.Random(12); s=P(HEAP,'#e86a6a','#c03a48','#7a1c34')
for _ in range(60):
    x,y=R.uniform(17,83),R.uniform(26,58)
    if not inheap(x,y): continue
    L=R.uniform(6,10); b=R.uniform(-8,8); d=f'M{-L:.1f},0 Q{-L/2:.1f},{b:.1f} 0,0 T{L:.1f},0'
    s+=T(line(d,'#8c1f38',6.6)+line(d,R.choice(['#e8586a','#d8465c','#f07a80']),5.2)+T(line(d,'#ffc0bc',1.4,.8),-.5,-1.1),x,y,R.uniform(-50,50))
I['minced-meat']=bowl(s,STEEL)
hoof=('#8a7470','#4f3c40','#261a22')
def trot(x,y,r,k): return T(P('M-13,-42 C-6,-48 8,-48 14,-42 C12,-26 9,-12 10,2 C11,12 15,18 16,26 L-15,26 C-14,16 -10,12 -10,0 C-9,-14 -12,-28 -13,-42Z','#ffe9d6','#eebb9c','#b5705e')+P(E(.5,-42,13.5,6),'#ff9a94','#d84a5a','#8c2038',sh=.08)+P(E(.5,-42,6,3.2),'#ffffff','#f7eadb','#cfb4a6',sh=0)+line('M-9,-4 C-3,-1 5,-1 10,-4','#c98a74',1.5,.6)+P('M-16,24 C-10,20 -4,21 -1,25 L-2,44 C-8,47 -18,46 -20,42 C-21,36 -19,29 -16,24Z',*hoof)+P('M17,24 C11,20 5,21 2,25 L3,44 C9,47 19,46 21,42 C22,36 20,29 17,24Z',*hoof),x,y,r,k)
I['trotters']=trot(34,50,-12,.96)+trot(68,52,12,.96)
# --- others
def bottle(full,low,cap):
    return P('M41,10 L59,10 L59,28 C59,36 76,40 76,54 L76,86 C76,92 72,95 66,95 L34,95 C28,95 24,92 24,86 L24,54 C24,40 41,36 41,28Z',*full,sh=.1)+P('M28.5,52 C36,50 64,54 71.5,52 L71.5,85 C71.5,89 69,91 65,91 L35,91 C31,91 28.5,89 28.5,85Z',*low)+P('M39,4 L61,4 C62.5,4 63,5 63,6 L63,14 L37,14 L37,6 C37,5 37.5,4 39,4Z',*cap)+gl('M33,50 C32,62 32,72 33,82',3.6,.8)
I['mustard-oil']=T(bottle(('#fff6cc','#f4cf6a','#c08a2e'),('#ffc23a','#d9820f','#8f4a0c'),('#ffe25e','#f2b01e','#a8681a')),-8,0)+yflow(70,66,1.5)+yflow(88,80,1.2)+yflow(68,88,1.1)
I['coconut-oil']=T(jar(('#ffffff','#f6f3ea','#cfc8d6'),('#a5d86a','#5a9f45','#2a6a3c'),38),-8,0)+T(fl('coconut'),50,50,0,.5)
I['coconut-milk']=T(fl('glass_of_milk'),-8,0,0,.9)+T(fl('coconut'),46,42,0,.56)
I['baking-soda']=P('M18,24 L26,12 L80,12 L74,24Z','#ffe9b0','#f5b93a','#b97a1c')+P('M18,24 L74,24 L74,88 C74,91 72,92 70,92 L22,92 C20,92 18,91 18,88Z','#ffb45a','#f0792a','#b0401f')+P('M74,24 L80,12 L84,84 L74,91Z','#d9652a','#a83c20','#6b2022',hl=.1)+P(E(46,54,20,18),'#ffffff','#fdf6ea','#e0cfc4',sh=.06)+T(P(HEAP,'#ffffff','#f4f3fa','#bcb8d6',sh=.14),30,36,0,.33)+T(P('M20,6 C20,-12 -28,-14 -30,4 C-30,20 14,22 20,10 L48,8 C52,8 52,3 48,3Z','#ffffff','#bcc6d6','#6f7a99')+P('M-27,2 C-22,-13 12,-12 17,2 C10,10 -20,10 -27,2Z','#ffffff','#fbfaff','#c9c5de',sh=.1),60,82,-8,.82)
I['custard-powder']=bowl(powder(('#fffbd6','#ffe78f','#dcae4e'),90,.6,32),BLUE)+T(fl('custard'),52,50,0,.48)

# ---------------------------------------------------------------- MAKE THE FILES
# Edge (it comes with Windows) draws each icon on a see-through page; Pillow cuts it to 192 x 192.
from PIL import Image
EDGE=r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
OUT=os.path.join(ASSETS,'pictures','ingredients'); C=512; COLS=8
ids=[i['id'] for i in json.load(open(os.path.join(ASSETS,'recipes.json'),encoding='utf-8'))['ingredients']]
undrawn=[i for i in ids if i not in I and not os.path.exists(os.path.join(OUT,i+'.webp'))]
if undrawn: print('NO DRAWING YET for:',', '.join(undrawn))
want=sys.argv[1:] or [i for i in ids if not os.path.exists(os.path.join(OUT,i+'.webp'))]
if want==['all']: want=ids
want=[i for i in want if i in I]
if not want: sys.exit('Nothing to draw.')
BLUR='<svg width="0" height="0" style="position:absolute"><defs><filter id="blur" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="1.3"/></filter></defs></svg>'
cells=''.join(f'<svg width="{C}" height="{C}" viewBox="-20 -20 140 140">{I[i]}</svg>' for i in want)
with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
    page,shot=os.path.join(tmp,'page.html'),os.path.join(tmp,'shot.png')
    open(page,'w',encoding='utf-8').write(f'<!doctype html><meta charset=utf-8><body style="margin:0;overflow:hidden;background:transparent">{BLUR}<div style="display:grid;grid-template-columns:repeat({COLS},{C}px)">{cells}</div>')
    rows=(len(want)+COLS-1)//COLS
    subprocess.run([EDGE,'--headless','--disable-gpu','--default-background-color=00000000','--force-device-scale-factor=1','--user-data-dir='+os.path.join(tmp,'edge'),f'--window-size={C*COLS+200},{C*rows+300}','--screenshot='+shot,'file:///'+page.replace(os.sep,'/')],check=True,capture_output=True)
    sheet=Image.open(shot).convert('RGBA')
for n,i in enumerate(want):
    x,y=n%COLS*C,n//COLS*C; c=sheet.crop((x,y,x+C,y+C))
    c=c.crop(c.getchannel('A').point(lambda v:255 if v>12 else 0).getbbox()); k=186/max(c.size)
    c=c.resize((round(c.width*k),round(c.height*k)),Image.LANCZOS)
    icon=Image.new('RGBA',(192,192),(0,0,0,0)); icon.paste(c,((192-c.width)//2,(192-c.height)//2))
    icon.save(os.path.join(OUT,i+'.webp'),quality=90,method=6)
print('made',len(want),'icons:',', '.join(want))
