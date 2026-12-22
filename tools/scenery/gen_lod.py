"""Run with python3 (Pillow, numpy, Blender on PATH or BLENDER set).
Bake world-unit triangles, directional shading, contact patches and a padded emissive atlas.
"""
import json
import math
import os
import random
import struct
import subprocess
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont
import gen_props as base

out = Path(base.OUT)
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp)/'crowns.json'
    subprocess.run([os.getenv('BLENDER', 'blender'), '-b', '-t', '4', '--python-exit-code', '1',
                    '-P', str(Path(__file__).with_name('canopies.py')), '--', str(path)], check=True)
    crowns = json.loads(path.read_text())

# Each tile has an eight-pixel extruded gutter. Alpha stores emitted light, not coverage.
atlas = Image.new('RGBA', (2048, 1024))
rng = random.Random(228309)
colors = ['#bdb8ab','#565765','#e1c680','#28465a','#647957','#356e47','#974730','#562f25',
          '#e1e2d8','#ab3430','#2f6c91','#292733','#f1ac3c','#828995','#ff2718','#164d46']

ads = Image.open(out/'prop_atlas.png').convert('RGBA')
for i in range(64):
    tile = Image.new('RGBA',(240,112))
    d = ImageDraw.Draw(tile)
    if i < 16:
        d.rectangle((0,0,239,111),fill=colors[i])
        tile.putalpha(255 if i == 14 else 0)
    elif i < 24:
        d.rectangle((0,0,239,111),fill=('#7c909f','#bdaba1','#cdc6ad','#9ea7ad')[i%4])
        tile.putalpha(0)
        for y in range(3,110,13):
            for x in range(3,233,15):
                lit = rng.random() < .42
                v = int(34 + (112-y)*.43 + 20*math.sin(x*.06))
                d.rectangle((x,y,x+11,y+8),fill=(v+24,v+42,v+53,235) if lit else (v,v+31,v+51,0))

    elif i < 28:
        tile = ads.crop(((i%2)*256,256+(i%4//2)*128,(i%2+1)*256,384+(i%4//2)*128)).resize(tile.size)
        tile.putalpha(tile.convert('L').point(lambda x:min(255, x*2)))
    elif i < 32:
        d.rectangle((0,0,239,111),fill=['#761d21','#0b534d','#244682','#066444'][i-28])
        tile.putalpha(32)
        d.rounded_rectangle((5,5,234,106),6,outline=(255,232,177,220),width=3)
        for j,line in enumerate([('KEDAI','MAMAK'),('BENGKEL','JAYA'),('KEDAI RUNCIT','SERI'),('KELUAR ↗','KL Sentral')][i-28]):
            d.text((120,32+46*j),line,font=ImageFont.truetype('DejaVuSans-Bold.ttf',26 if len(line)>10 else 33),
                   anchor='mm',fill=(255,248,211,255))
    elif i < 32+len(base.SWATCHES):
        tile.paste(tuple(int(c*255) for c in base.SWATCHES[i-32][1])+(0,), (0,0,240,112))
    elif i == 46:
        for y in range(112):
            for x in range(240):
                a = max(0,1-((x-120)/120)**2-((y-56)/56)**2)
                tile.putpixel((x,y),(12,16,22,int(255*a*a)))
    elif i == 47:
        for y in range(112):
            for x in range(240):
                v = rng.randrange(12) + int(32*math.exp(-y/19))
                tile.putpixel((x,y),(224-v,202-v,152-v,0))
    elif i == 48:
        for y in range(112):
            for x in range(240):
                v = int(20*math.sin(x*.42)) - 28*(y%14<2)
                tile.putpixel((x,y),(163+v,72+v,50+v,0))
    elif i == 49:
        for y in range(112):
            d.line((0,y,239,y),fill=(191,40,34,0) if y//14%2==0 else (245,239,219,0))
        d.rectangle((0,0,110,58),fill=(27,43,91,0))
        d.ellipse((33,7,75,49),fill=(255,213,47,0))
        d.ellipse((44,6,82,46),fill=(27,43,91,0))
    elif 50 <= i < 54:
        d.rectangle((0,0,239,111),fill=(216,188,145,0))
        for x in (22,96,170):
            d.rectangle((x-5,7,x+51,106),fill=(242,219,177,0))
            d.rectangle((x,12,x+46,99),fill=(60,84,89,226 if rng.random()<.65 else 0))
            d.line((x+23,12,x+23,99),fill=(51,46,40,0),width=4)
            d.line((x,43,x+46,43),fill=(51,46,40,0),width=4)
    elif i==54:
        tile.paste((255,198,114,255),(0,0,240,112))
    atlas.paste(Image.fromarray(np.pad(np.array(tile),((8,8),(8,8),(0,0)),mode='edge')), (i%8*256,i//8*128))
atlas.save(out/'district.png')

# Effects correspond to scenery.vertex. All dimensions include a one-unit drop to tile height.
def face(points, tile, effect=0, shade=1):
    p = np.array(points,dtype=float)
    n = np.cross(p[1]-p[0],p[2]-p[0])
    n /= max(1.e-8,np.linalg.norm(n))
    shade *= .64+.36*max(0,np.dot(n,base.LIGHT))
    for index in ([0,1,2,0,2,3] if len(points)==4 else [0,1,2]):
        x,y,z = points[index]
        u,v = [(0,1),(1,1),(1,0),(0,0)][index]
        # Ambient occlusion at the base and underneath ledges.
        ao = .72+.28*min(1,max(0,y/5))
        vertices.append((x,y,z,(tile%8*256+9+238*u)/2048,(tile//8*128+9+110*v)/1024,
                         shade*ao,effect))

def box(x,y,z,w,h,l,t,e=0):
    a,b,c = w/2,h/2,l/2
    p = [(x+i*a,y+j*b,z+k*c) for i in (-1,1) for j in (-1,1) for k in (-1,1)]
    for side in ((5,4,6,7),(0,1,3,2),(1,5,7,3),(4,0,2,6),(3,7,6,2),(0,4,5,1)):
        face([p[i] for i in side],t,e)

def beam(start,end,width,t):
    m = base.Mesh()
    m.tube([start,end],[width,width],'wood',sides=4)
    for j in range(0,len(m.v),3):
        face(m.v[j:j+3],t)

def crown(x,y,z,w,h,l,t):
    for tri in crowns[min(1,lod)]:
        face([(x+w*a,y+h*b,z+l*c) for a,b,c in tri],t)

def panel(x,y,z,w,h,t,e=0):
    face([(x,y,z+w),(x,y,z-w),(x,y+h,z-w),(x,y+h,z+w)],t,e)

def roof(x,y,z,w,l):
    for s in (-1,1):
        face([(x+w*s,y,z+l),(x+w*s,y,z-l),(x,y+4,z-l),(x,y+4,z+l)],48)
        face([(x-w,y,z+s*l),(x+w,y,z+s*l),(x,y+4,z+s*l)],6)

def shadow(r):
    face([(-r,-.85,r),(r,-.85,r),(r,-.85,-r),(-r,-.85,-r)],46,5)

def original(name, effect):
    # Reuse the original authoring geometry and swatches without rewriting the OBJ files.
    saved = base.Mesh.write
    def collect(m, _):
        for f in m.f:
            tile = 32+int((1-m.vt[f[0][1]-1][1])*32)
            face([m.v[v-1]*5 for v,_,_ in f],tile,effect)
    try:
        base.Mesh.write = collect
        getattr(base,name)()
    finally:
        base.Mesh.write = saved

def model(name):
    near = lod==0
    mid = lod<2
    if name not in ('BOAT','SHIP','ISLAND','VILLAGE'):
        shadow(dict(SHOP=18,BLOCK=24,OFFICE=24,SPIRE=27,TREE=8,PALM=6).get(name,4))
    if name=='PALM':
        if near:
            original('palm',1)
        else:
            beam((0,0,0),(2,20,0),.75,7)
            for i in range(7 if mid else 5):
                a = i*math.tau/(7 if mid else 5)
                c,s = math.cos(a),math.sin(a)
                face([(2,20,0),(2+5*c-2*s,20,5*s+2*c),(2+10*c,16,10*s),
                      (2+5*c+2*s,20,5*s-2*c)],5 if i%2 else 4,1)
        box(0,-.35,0,2,1.3,2,7)
    elif name=='BOAT':
        if near: original('boat',2)
        else:
            box(0,-.5,0,5,2.5,16,10,2)
            box(0,2,-3,4,3,5,8,2)
            if mid: box(0,4,3,.45,8,.45,7,2)
    elif name=='PYLON':
        for s in (-1,1):
            box(s*6,32,0,3,66,4,8)
            box(s*6,66,0,2,2,2,14,4)
            box(s*6,53,0,3.3,1.4,4.3,54)
            for d in ([9,18,27,39] if near else [20,39] if mid else [39]):
                for k in (-1,1):
                    beam((s*6,61,0),(s*6,6,k*d),.37,13)
            box(s*6,5,0,2,2,79,0)
        for y in (13,53): box(0,y,0,12,3,3,0)
    elif name=='VILLAGE':
        box(0,1,0,35,3,49,7)
        box(23,1,0,20,2,5,7)
        for z in (-15,0,15):
            box(-4,7,z,17,10,13,47)
            roof(-4,12,z,10,7)
            if mid: panel(4.6,4,z,5,6,50,11)
        if mid:
            for z in (-2,2): box(31,1,z,.8,5,.8,7)
    elif name=='SHIP':
        box(0,2,0,18,7,88,9)
        box(0,11,-29,14,14,13,8)
        box(0,19,-29,2,2,2,54)
        for i in range(4): box(0,9,i*14-12,15,7,13,[10,6,15,2][i])
    elif name=='ISLAND':
        crown(0,-4,0,55,37,95,15)
        crown(-4,0,33,41,43,44,4)
    elif name=='SHOP':
        for i,z in enumerate((-11,11)):
            h = 17+i*8
            box(-3,4,z,21,10,21.9,47)
            box(0,(h+9)/2,z,27,h-9,21.9,47)
            for floor in range(i+1): panel(13.6,10+8*floor,z,10,6,50,11)
            panel(13.8,7,z,10,5,28,7+i)
            roof(0,h,z,15,11)
            if mid:
                box(7.6,3,z,1,8,19,3)
                for k in (-10,10): box(13,4,z+k,1,10,1,0)
                box(11,-.4,z,9,1.2,22,0)
            if near:
                box(10,7,z,10,.6,22,6+i)
                for k in range(-8,9,4): box(8.2,3,z+k,.5,7,.4,1)
                box(13.8,h-1,z,.8,.8,22,8)
    elif name=='TREE':
        box(0,6,0,2,14,2,7)
        crown(0,15,0,10,9,10,5)
        if mid: crown(3,14,3,6,6,6,4)
    elif name=='STOP':
        box(-3,4,0,.7,10,17,10)
        box(0,9,0,9,1,20,12)
        if mid:
            box(0,2,0,3,1,15,0)
            for z in (-8,8): box(3,4,z,.6,10,.6,1)
    elif name=='POLE':
        box(0,10,0,1,22,1,7)
        box(0,19,0,8,.6,.6,7)
        panel(0,14,3,3,3,49,3)
    elif name=='TANK':
        for s in (-6,6):
            for k in (-6,6): box(s,15,k,1.6,32,1.6,0)
        box(0,34,0,18,10,18,10)
        box(0,39,0,18,.8,18,8)
    elif name in ('BLOCK','OFFICE','SPIRE'):
        h = dict(BLOCK=65,OFFICE=132,SPIRE=165)[name]
        w = 42 if name!='SPIRE' else 32
        floors = (4 if mid else 1) if name!='BLOCK' else (2 if mid else 1)
        for i in range(floors):
            box(0,h*(i+.5)/floors,0,w,h/floors,46,16,6)
            if near: box(0,h*(i+1)/floors,0,w+1,1.5,47,13)
        box(0,-.5,0,w,1,46,1)
        if mid: box(0,h+3,0,16,6,19,1)
        if name=='SPIRE':
            box(0,h+12,0,21,24,25,10)
            box(0,h+33,0,2,26,2,8)
            h += 46
        if name!='BLOCK': box(0,h+(7 if mid and name=='OFFICE' else 1),0,2,2,2,14,4)
    elif name in ('MAST','CRANE'):
        mast = name=='MAST'
        h = 108 if mast else 85
        box(0,h/2-1,0,3,h+2,3,8 if mast else 12)
        box(0,h-9,0,9,5,9,9)
        if not mast:
            box(0,h-5,10,3,3,50,12)
            beam((0,h-6,32),(0,h-30,32),.4,1)
        box(0,h+1,0,2,2,2,14,4)
    elif name in ('AD','EXIT'):
        ad = name=='AD'
        y = 25 if ad else 14
        box(0,y/2-1,0,1,y+2,1,1)
        if not ad: box(0,y,0,2,1,29,13)
        panel(0,y,0,8 if ad else 14,8,24 if ad else 31,9 if ad else 10)
    elif name in ('DECK','MRT'):
        w = 16 if name=='DECK' else 12
        box(0,12,0,5,26,5,0)
        box(0,24,0,w,3,6,13)
        box(0,26,0,w,2,84,0)
        for s in (-1,1):
            box(s*(w/2-1),28,0,1,2,84,1)
            if mid: box(s*(w/2-.4),28,0,.3,.5,84,12 if w==16 else 10)
            if near: beam((0,17,0),(s*6,24,0),1.5,0)
    else: raise ValueError(name)

with (out/'district.bin').open('wb') as f:
    for name in 'PALM BOAT PYLON VILLAGE SHIP ISLAND SHOP TREE STOP POLE TANK BLOCK OFFICE SPIRE MAST CRANE AD EXIT DECK MRT'.split():
        f.write(struct.pack('>H',len(name))+name.encode())
        for lod in range(3):
            vertices = []
            model(name)
            f.write(struct.pack('>I',len(vertices)))
            for v in vertices: f.write(struct.pack('>7f',*v))
