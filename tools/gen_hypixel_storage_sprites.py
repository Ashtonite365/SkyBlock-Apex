# theme-1122: the Hypixel storage viewer sprites: plain vanilla chest / inventory art (generated, original).
from PIL import Image
import json, os
FACE=(0xC6,0xC6,0xC6,255); LIGHT=(255,255,255,255); DARK=(0x55,0x55,0x55,255); OUT=(0,0,0,255)
SLOT=(0x8B,0x8B,0x8B,255); SLOT_D=(0x37,0x37,0x37,255); T=(0,0,0,0)
def panel(w,h):
    im=Image.new('RGBA',(w,h),T); p=im.load()
    for x in range(w):
        for y in range(h):
            corner=(x in (0,w-1)) and (y in (0,h-1))
            if corner: continue
            if x==0 or y==0 or x==w-1 or y==h-1: p[x,y]=OUT; continue
            p[x,y]=FACE
    for x in range(1,w-3):
        for y in (1,2): p[x,y]=LIGHT
    for y in range(1,h-3):
        for x in (1,2): p[x,y]=LIGHT
    for x in range(3,w-1):
        for y in (h-3,h-2): p[x,y]=DARK
    for y in range(3,h-1):
        for x in (w-3,w-2): p[x,y]=DARK
    return im
def slot(im,x0,y0):
    p=im.load()
    for x in range(18):
        for y in range(18):
            c=SLOT
            if y==0 and x<17: c=SLOT_D
            elif x==0 and y<17: c=SLOT_D
            elif y==17 and x>0: c=LIGHT
            elif x==17 and y>0: c=LIGHT
            p[x0+x,y0+y]=c
def meta(path, scaling):
    json.dump({"gui":{"scaling":scaling}}, open(path+'.mcmeta','w'), indent='\t'); open(path+'.mcmeta','a').write('\n')
os.makedirs('hypixel',exist_ok=True)
im=panel(176,222); im.save('hypixel/upper_background.png'); meta('hypixel/upper_background.png',{"type":"nine_slice","width":176,"height":222,"border":10})
im=panel(91,184); im.save('hypixel/storage_controls.png'); meta('hypixel/storage_controls.png',{"type":"nine_slice","width":91,"height":184,"border":7})
im=panel(32,32); im.save('hypixel/page_background.png'); meta('hypixel/page_background.png',{"type":"nine_slice","width":32,"height":32,"border":4})
im=Image.new('RGBA',(162,18),T)
for i in range(9): slot(im,i*18,0)
im.save('hypixel/storage_row.png'); meta('hypixel/storage_row.png',{"type":"tile","width":162,"height":18})
im=panel(184,91)
for r in range(3):
    for i in range(9): slot(im,11+i*18,8+r*18)
for i in range(9): slot(im,11+i*18,66)
im.save('hypixel/player_inventory.png')
# scroll track: a sunken well; knob: a raised vanilla button face
im=Image.new('RGBA',(17,18),SLOT); p=im.load()
for x in range(17): p[x,0]=SLOT_D; p[x,17]=LIGHT
for y in range(18): p[0,y]=SLOT_D; p[16,y]=LIGHT
im.save('hypixel/scroll_bar_background.png'); meta('hypixel/scroll_bar_background.png',{"type":"nine_slice","width":17,"height":18,"border":2})
im=Image.new('RGBA',(8,16),FACE); p=im.load()
for x in range(8): p[x,0]=LIGHT; p[x,15]=DARK
for y in range(16): p[0,y]=LIGHT; p[7,y]=DARK
p[7,0]=FACE; p[0,15]=FACE
im.save('hypixel/scroll_bar_knob.png')
print('done')
