"""Draw original panel graphics and pack a bilinear-filtered UI atlas.
Run only when editing the artwork. The Fabric build uses the finished sprites.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageColor, ImageChops
from fontTools.ttLib import TTFont
import math, os, random, string, zipfile, json
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
ASSET = ROOT/'src/main/resources/assets/hyperion'
UI = ASSET/'ui'
TEX = ASSET/'textures'
fontfile = os.getenv('PANEL_FONT','C:/Windows/Fonts/NotoSansSC-VF.ttf')
PT = os.getenv('PRIME_JAR','prime-pt-0.1.1.jar')
if not Path(PT).is_file() and Path(PT+'.disabled').is_file():
    PT+='.disabled'
TEX.mkdir(exist_ok=True)
UI.mkdir(exist_ok=True)
S=2
sprites={}
def rgba(c):
    if type(c)==str: return ImageColor.getcolor('#'+c.lstrip('#'),'RGBA')
    return tuple(c)+(255,)*(4-len(c))
def tint(mask,c):
    im=Image.new('RGBA',mask.size,rgba(c))
    if rgba(c)[3]!=255:mask=mask.point(lambda v:round(v*rgba(c)[3]/255))
    im.putalpha(mask)
    return im
def mask(w,h,r,pad=0,inset=0,k=S):
    # Integrate the curved contour over a design pixel before final GUI scaling.
    W,H=w*k,h*k
    a=(pad+inset)*k
    radius=max(0,min((r-inset)*k,W/2-a,H/2-a))
    im=Image.new('L',(W,H))
    ImageDraw.Draw(im).rectangle((round(a),round(a),W-round(a)-1,H-round(a)-1),fill=255)
    if radius<=0:return im
    n=min(W//2,H//2,math.ceil(a+radius+k))
    u=np.arange(n,dtype=np.float32)+.5
    d=np.maximum(0,a+radius-u)
    sdf=np.hypot(d[:,None],d[None,:])-radius
    coverage=np.clip(.5-sdf/max(1,k*.88),0,1)
    tile=Image.fromarray(np.rint(coverage*255).astype('uint8'))
    im.paste(tile,(0,0))
    im.paste(tile.transpose(Image.Transpose.FLIP_LEFT_RIGHT),(W-n,0))
    im.paste(tile.transpose(Image.Transpose.FLIP_TOP_BOTTOM),(0,H-n))
    im.paste(tile.transpose(Image.Transpose.ROTATE_180),(W-n,H-n))
    return im
def gradient(m,top,btm,horiz=False):
    w,h=m.size
    if top==btm:return tint(m,top)
    ln=w if horiz else h
    A=np.linspace(rgba(top),rgba(btm),ln).astype(np.uint8)
    im=Image.fromarray(A.reshape(1,ln,4) if horiz else A.reshape(ln,1,4)).resize(m.size)
    im.putalpha(ImageChops.multiply(im.getchannel('A'),m))
    return im
def halo(wh,x,y,rx,ry,c):
    w,h=wh
    xx=np.arange(w,dtype=np.float32)[None,:]
    yy=np.arange(h,dtype=np.float32)[:,None]
    t=((xx-x)/rx)**2+((yy-y)/ry)**2
    return tint(Image.fromarray((np.exp(-t)*255).astype(np.uint8)),c)
def add(name,im,mono=False,advance=0):
    if name in sprites:raise RuntimeError('Duplicate sprite '+name)
    if mono:im=tint(im.getchannel('A'),'ffffff')
    sprites[name]=(im,advance)
def plate(name,w,h,r,top='ffffff',bottom=None,line=None,shadow=None,pad=0,horiz=False,outline=False):
    w+=2*pad; h+=2*pad
    m=mask(w,h,r,pad)
    out=Image.new('RGBA',m.size)
    if shadow:
        blur,offset,col=shadow
        off=Image.new('L',m.size)
        off.paste(m,(0,round(offset*S)))
        out.alpha_composite(tint(off.filter(ImageFilter.GaussianBlur(blur*S)),col))
    if outline:
        out=tint(ImageChops.subtract(m,mask(w,h,r,pad,1)),'ffffff')
    else:
        out.alpha_composite(gradient(m,top,bottom or top,horiz))
        if line:
            out.alpha_composite(tint(ImageChops.subtract(m,mask(w,h,r,pad,1)),line))
    add(name,out,outline or (not shadow and not line and top=='ffffff' and bottom is None))
    return out

# Main shell. The unlit ink border and the glancing inner edge are independent.
def shell():
    w,h=1000,596
    base=mask(w,h,22)
    back=gradient(base,'202020','161616')
    back.alpha_composite(halo(base.size,1200,-80,950,335,'e7e7e712'))
    side=Image.new('RGBA',base.size)
    left=gradient(Image.new('L',(215*S,h*S),255),'292929','202020')
    side.alpha_composite(left)
    back.alpha_composite(side)
    shine=Image.new('RGBA',base.size)
    d=ImageDraw.Draw(shine)
    def line(x,y,xx,yy,c):
        d.line((x*S,y*S,xx*S,yy*S),fill=rgba(c),width=S)
    line(215,0,215,h,'ffffff13')
    line(24,85,191,85,'ffffff14')
    line(245,532,970,532,'ffffff17')
    back.alpha_composite(shine)
    back.putalpha(base)
    back.alpha_composite(tint(ImageChops.subtract(base,mask(w,h,22,inset=1)),'ffffff2a'))
    # Bake the broad, soft contact shadow into a smaller separate layer.
    sz=mask(1100,696,22,pad=50,k=1)
    out=Image.new('RGBA',sz.size)
    for b,o,c in [(19,12,'0000008e'),(6,4,'02020265')]:
        out.alpha_composite(tint(sz.filter(ImageFilter.GaussianBlur(b)),c),(0,o))
    out.putalpha(ImageChops.subtract(out.getchannel('A'),sz))
    add('shadow',out)
    back.save(TEX/'panel.png')
def glaze(w,h,r,card=False):
    # The rim catches light at opposite corners. Preserve the centre's alpha.
    m=mask(w,h,r)
    W,H=m.size
    light=gradient(m,'ffffff0d' if card else 'ffffff08','ffffff02')
    for x,y,rx,ry,c in [(0,0,.50,.61,'ffffff11'),(.95,1,.45,.55,'ffffff0c')]:
        light.alpha_composite(halo(m.size,W*x,H*y,W*rx,H*ry,c))
    for i,a in [(7,9),(3,12),(1,19)]:
        edge=ImageChops.subtract(m,mask(w,h,r,inset=i))
        light.alpha_composite(gradient(edge,(255,255,255,a),(220,220,220,a//2)))
    edge=ImageChops.subtract(m,mask(w,h,r,inset=1))
    rim=gradient(edge,'ffffff28','ffffff0d')
    for x,y,rx,ry,c in [(.02,0,.36,.43,'ffffff65'),(.9,1,.29,.56,'ffffff4a'),(1,0,.17,.19,'ffffff20')]:
        rim.alpha_composite(halo(m.size,W*x,H*y,W*rx,H*ry,c))
    rim.putalpha(ImageChops.multiply(rim.getchannel('A'),edge))
    light.alpha_composite(rim)
    light.putalpha(ImageChops.multiply(m,light.getchannel('A')))
    return light
shell()
glaze(1000,596,22).save(TEX/'glaze.png')
add('cardGlass',glaze(355,126,15,True))
def legibility():
    m=mask(500,298,11,k=1)
    layer=Image.new('L',m.size)
    d=ImageDraw.Draw(layer)
    d.rectangle((0,0,103,298),fill=248)
    d.rectangle((83,0,500,38),fill=208)
    d.rectangle((83,267,500,298),fill=215)
    layer=layer.filter(ImageFilter.GaussianBlur(10))
    add('legibility',tint(ImageChops.multiply(m,layer),'ffffff'),True)
legibility()
add('streak',halo((512,6),256,2,99,1.7,'fffffffa'),True)
add('sheen',halo((388,248),194,2,89,133,'ffffffa6'),True)
plate('card',355,126,15,'323232','282828','ffffff18',(3,2,'00000033'),7)
plate('surface',355,126,15)
plate('focus',355,126,15,outline=True)
plate('nav',179,45,11,'ebebeb','ffffff',None,(7,4,'ffffff55'),16,True)
plate('navShine',179,45,11,'ffffff18','ffffff00','ffffff46')
plate('navHover',179,45,11)
plate('searchField',242,42,12,'161616','191919','ffffff21')
plate('searchFocus',242,42,12,'ffffff0d','ffffff0d','ffffffed',(4,0,'ffffff23'),9)
plate('done',112,40,11,'ffffff','ededed',None,(6,3,'ffffff4c'),14)
plate('doneShine',112,40,11,'ffffff1c','ffffff00','ffffff49')
plate('button',112,40,11)
plate('close',40,40,11)
plate('key',22,22,6)
plate('tile',34,34,10)
plate('track',50,28,14)
plate('trackShine',50,28,14,'ffffff1a','ffffff00','ffffff42')
plate('ring',42,42,21,outline=True)
plate('swatch',42,42,21,'ffffff','e0e0e0')
plate('swatchRim',42,42,21,'ffffff30','ffffff00','ffffff6a')
plate('knob',22,22,11,'ffffff','f7f7f7',None,(2,1,'00000057'),5)
plate('halo',42,42,21)
plate('numberBg',64,25,8)
plate('dot',8,8,4)
plate('step',28,28,8)
plate('hudBg',136,30,7)
plate('toolRail',478,58,16,'272727','181818','ffffff42',(6,3,'00000060'),14)
plate('slot',94,82,15,'313131','242424','ffffff30',(5,3,'00000075'),12)
plate('slotFocus',94,82,15,outline=True)
plate('slotMask',94,82,15)
plate('dockButton',44,40,10)
plate('mapTile',40,40,10)
plate('mapEdge',40,40,10,outline=True)
plate('mapCircle',72,72,36)
plate('mapCircleEdge',72,72,36,outline=True)
plate('editorBadge',218,52,13)
plate('inspector',288,48,12)
plate('wheelCore',150,150,75,'282828','191919','ffffff40',(6,3,'00000077'),14)
plate('wheelRing',360,360,180,outline=True)
plate('editFrame',184,40,9,outline=True)
plate('smallTabs',215,36,10)
plate('smallTab',68,30,8)
plate('island',372,68,34,'151515','070707','ffffff22',(5,3,'0000006a'),12)
plate('islandRim',372,68,34,outline=True)
plate('albumTile',48,48,15)
plate('albumRim',48,48,15,outline=True)
plate('starDot',30,30,9)
plate('hudRim',136,30,7,outline=True)
plate('circle',20,20,10)
plate('seg',315,38,10,'191919','1e1e1e','ffffff1d')
plate('segment',153,32,8,'ffffff','e8e8e8',None,(2,1,'00000044'),4)
plate('segmentShine',153,32,8,'ffffff19','ffffff00','ffffff52')
plate('half',154,32,8)
plate('menu',315,198,14,'333333','292929','ffffff42',(9,5,'000000b2'),21)
plate('menuItem',301,36,8)
plate('dialog',430,224,19,'323232','232323','ffffff40',(16,8,'000000b0'),36)
plate('shade',1000//2,596//2,11)
plate('rail',6,6,3)
plate('flat',4,4,0)
plate('bar',6,70,3)
plate('alert',48,48,14)
plate('hint',380,140,12,'363636','282828','ffffff39',(8,5,'00000090'),18)
plate('eyeHint',164,38,10,'333333','242424','ffffff33',(5,3,'00000090'),10)


# Wireframe light field fading into the lower navigation rail.
def waves():
    s=5
    im=Image.new('RGBA',(214*s,144*s))
    bl=ImageDraw.Draw(im)
    for i in reversed(range(21)):
        pts=[]
        for x in range(-4,218):
            y=61+i*2.7 + (21-i*.68)*math.sin((x+i*1.8)/41-.76) + 6*math.cos(x/23+i*.1)+ i*.008*x
            pts.append((x*s,round(y*s)))
        bl.line(pts,fill=(105+i,145+int(1.1*i),255,int(126-3.4*i)),width=3)
    im.alpha_composite(halo(im.size,162*s,54*s,60*s,33*s,'5487ff22'))
    add('waves',im.resize((428,288),Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(.52)),True)
waves()
def logo():
    # brand.cjs alone owns icon.png. The first 48 design units of the
    # 350 x 72 wordmark contain the H, optically centred at (24, 36).
    with Image.open(TEX/'wordmark.png') as mark:
        if mark.size != (1050,216):
            raise ValueError('Run tools/brand.cjs to refresh the 3x wordmark')
        glyph=mark.convert('RGBA').crop((0,36,144,180))
        add('logo',tint(glyph.getchannel('A'),'ffffff'),True)
logo()

def icon(name):
    k=8
    im=Image.new('L',(24*k,24*k))
    d=ImageDraw.Draw(im)
    def p(x,y):return (round(x*k),round(y*k))
    def circle(x,y,r,t=1.8):
        d.ellipse([p(x-r,y-r),p(x+r,y+r)],fill=255 if not t else None,outline=255,width=round(t*k))
    def poly(*points,t=1.85):
        pts=[p(*pt) for pt in points]
        d.line(pts,255,round(t*k),joint='curve')
        for a,b in points:circle(a,b,t/2,0)
    def box(a,b,c,e,r=2,t=1.8):d.rounded_rectangle([p(a,b),p(c,e)],r*k,outline=255,width=round(t*k))
    def arc(a,b,r,start,end,t=1.8):d.arc([p(a-r,b-r),p(a+r,b+r)],start,end,255,round(t*k))
    def sun(x,y,r):
        circle(x,y,r)
        for i in range(8):
            c=math.cos(i*math.pi/4);s=math.sin(i*math.pi/4)
            poly((x+(r+2)*c,y+(r+2)*s),(x+(r+4)*c,y+(r+4)*s))
    def star(x,y,r):
        pts=[]
        for i in range(8):
            a=i*math.pi/4
            rr=r*(1 if i%2==0 else .37)
            pts.append(p(x+rr*math.cos(a),y+rr*math.sin(a)))
        d.polygon(pts,255)
    if name=='home':
        for x in (2.5,13.5):
            for y in (2.5,13.5):box(x,y,x+8,y+8,2)
    elif name=='rays':
        poly((2,20),(12,3),(22,20),(2,20))
        poly((12,4),(12,15),(3,20));poly((12,15),(21,20))
    elif name=='fast':
        arc(12,14,10,146,394,2);poly((4,20),(20,20))
        poly((11,15),(16,9));circle(11,15,2,0)
    elif name=='sun':sun(12,12,5.5)
    elif name=='palette':
        poly((13,21),(9,21),(5,19),(3,16),(2.5,11),(4,7),(7,4),(11,2.5),(16,3),(20,6),(21.5,10),(20,13),(17,14),(14,14),(12.5,15.5),(14.3,19),(13,21))
        for x,y in [(7,12),(10,8),(15,7.5)]:circle(x,y,1.3,0)
    elif name=='camera':
        poly((4,6.5),(7,6.5),(9,3.5),(15,3.5),(17,6.5),(20,6.5),(22,8),(22,18),(20,20),(4,20),(2,18),(2,8),(4,6.5));circle(12,13,4.6)
    elif name=='chip':
        box(4.5,4.5,19.5,19.5,3);box(8,8,16,16,1.2)
        for a in (8,12,16):
            for b,c in [(2,4),(20,22)]:poly((a,b),(a,c));poly((b,a),(c,a))
    elif name=='cube':
        poly((12,2),(21,7),(21,17),(12,22),(3,17),(3,7),(12,2))
        poly((3.4,7),(12,12),(20.6,7));poly((12,12),(12,21));poly((7.5,4.7),(16.5,9.3))
    elif name=='view':
        box(2,3,22,18,3);poly((12,18),(12,21));poly((7,21),(17,21))
    elif name=='stars':
        star(9.5,13.5,10);star(18,5.5,5.5);star(19,17,3.6)
    elif name=='layers':
        poly((2,7),(12,2),(22,7),(12,12),(2,7));poly((2,12),(12,17),(22,12));poly((2,17),(12,22),(22,17))
    elif name=='bounce':
        poly((2,6),(10,18.5),(19,4.5));poly((12,6),(19,4.5),(20,11));poly((4,21),(20,21))
    elif name=='exposure':
        circle(12,12,10.2)
        d.pieslice([p(2.2,2.2),p(21.8,21.8)],90,270,fill=255)
    elif name=='split':
        poly((12,21),(12,13),(5,6));poly((12,13),(19,6))
        poly((4,10),(4,5),(9,5));poly((15,5),(20,5),(20,10))
    elif name=='eye':
        poly((1.5,12),(5.5,7),(9,5),(15,5),(18.5,7),(22.5,12),(18.5,17),(15,19),(9,19),(5.5,17),(1.5,12))
        circle(12,12,4)
    elif name=='fog':
        for a,b,y in [(5,20,5),(2,16,10),(7,22,15),(3,17,20)]:poly((a,y),(b,y))
    elif name=='orbit':
        circle(12,12,8)
        pts=[(12+11*math.cos(i*.1)*.87+3*math.sin(i*.1)*.5,12-11*math.cos(i*.1)*.5+3*math.sin(i*.1)*.87) for i in range(64)]
        poly(*pts,t=1.5)
    elif name=='sliders':
        for a,b in ((6,8),(12,16),(18,10)):
            poly((3,a),(b-3,a));circle(b,a,2.6);poly((b+3,a),(21,a))
    elif name=='pause':box(4,3,10,21);box(14,3,20,21)
    elif name=='x':poly((6,6),(18,18));poly((18,6),(6,18))
    elif name=='search':circle(10.5,10.5,7.2,2);poly((15.5,15.5),(21,21),t=2)
    elif name=='reset':
        arc(12,12.5,9,210,515,2);poly((3.3,3.5),(3.3,9),(9,9))
    elif name=='check':poly((4,12),(9,17),(20,6),t=2.2)
    elif name=='checked':circle(12,12,10);poly((7.5,12),(10.5,15),(16.5,9),t=1.9)
    elif name=='chev':poly((5.5,9),(12,15.5),(18.5,9),t=2.2)
    elif name=='plus':poly((5,12),(19,12),t=2.1);poly((12,5),(12,19),t=2.1)
    elif name=='minus':poly((5,12),(19,12),t=2.1)
    elif name=='mouse':
        box(5,1.5,19,22.5,7,1.9)
        poly((5,11),(19,11));poly((12,2),(12,10))
        d.rounded_rectangle([p(13.5,4.5),p(16.5,9)],k,fill=255)
    elif name=='slant':poly((9,19),(15,5))
    elif name=='info':circle(12,12,10);poly((12,11),(12,16));circle(12,7.6,1.25,0)
    else:raise ValueError(name)
    add(name,tint(im.resize((56,56),Image.Resampling.LANCZOS),'ffffff'),True)
for key in 'home rays fast sun palette camera chip cube view stars layers bounce exposure split eye fog orbit sliders pause checked mouse slant info'.split():icon(key)
for path in sorted((ROOT/'tools/icons').glob('*.png')):
    if path.stem in {'map','north','target','dotAim','lineWidth','rotate','zoom','expand','activity'}: continue
    with Image.open(path) as png:
        add(path.stem,png.convert('RGBA').resize((56,56),Image.Resampling.LANCZOS),True)

def font_table():
    # The texture stores only rendered glyphs. No operating-system font is required at runtime.
    chars=set(string.digits+string.ascii_letters+string.punctuation+' …°·−×→。！？％（）“”')
    for java in (ROOT/'src/main/java').rglob('*.java'):
        chars.update(c for c in java.read_text('utf8') if ord(c)>=128)
    for path in (ASSET/'lang').glob('*.json'):
        labels=json.loads(path.read_text('utf8'))
        chars.update(''.join(v for k,v in labels.items() if k.startswith(('hyperion.','key.hyperion.'))))
    chars.update(chr(i) for i in range(0x410,0x450))
    chars.update('Ёё')
    with TTFont(fontfile) as font:
        supported=font.getBestCmap().keys()
    chars.update("∞迅捷鹦鹉螺息冰冻飘浮水下呼吸速度缓慢急迫挖掘疲劳力量瞬间治疗伤害跳跃提升反胃生命恢复抗性防火水肺隐身失明夜视饥饿虚弱中毒凋零生命提升伤害吸收饱和发光漂浮幸运霉运缓降潮涌能量海豚的恩惠不祥之兆村庄英雄黑暗试炼袭击蓄风盘丝渗浆寄生生命北南东西未知左右键小鼠标侧滚轮空格退输入法")
    if Path(PT).is_file():
        with zipfile.ZipFile(PT) as z:
            lang=json.loads(z.read(next(n for n in z.namelist() if n.endswith('/zh_cn.json'))))
            chars.update(''.join(v for key,v in lang.items() if key.startswith('primept.settings.')))
    for face,weight in [('m',450),('b',610)]:
        ft=ImageFont.truetype(fontfile,36)
        ft.set_variation_by_axes([weight])
        for ch in sorted(chars):
            if not ch.isprintable() or ord(ch) not in supported or ord(ch)>65535:continue
            im=Image.new('L',(48,50))
            ImageDraw.Draw(im).text((4,24),ch,font=ft,fill=255,anchor='lm')
            advance=min(ft.getlength(ch),ft.size*.28) if ch=='’' else ft.getlength(ch)
            add(face+str(ord(ch)),tint(im.filter(ImageFilter.GaussianBlur(.52)),'ffffff'),True,round(advance*100))
font_table()
def pack():
    size=2048
    sheets=[]
    lines=[]
    for name,(im,advance) in sorted(sprites.items(),key=lambda kv:-kv[1][0].height):
        # Each row has a fixed height. Keep transparent gutters around the sprites.
        w,h=im.size
        target=None
        for si,(sheet,rows) in enumerate(sheets):
            for row in rows:
                if row[2]+w+2<=size and h<=row[1]:
                    target=si,sheet,row
                    break
            if target:break
            y=rows[-1][0]+rows[-1][1]+4
            if y+h+2<=size:
                rows.append([y,h,2]);target=si,sheet,rows[-1];break
        if target is None:
            sheet=Image.new('RGBA',(size,size))
            row=[2,h,2];target=len(sheets),sheet,row
            sheets.append((sheet,[row]))
        si,sheet,row=target
        x,y=row[2],row[0]
        sheet.paste(im,(x,y))
        row[2]+=w+4
        lines.append(f'{name} {si} {x} {y} {w} {h} {advance}')
    heights=[]
    for i,(sheet,rows) in enumerate(sheets):
        height=rows[-1][0]+rows[-1][1]+2
        heights.append(height)
        sheet.crop((0,0,size,height)).save(TEX/f'ui{i}.png')
    lines=[line+' '+str(heights[int(line.split()[1])]) for line in lines]
    for path in TEX.glob('*.png'):
        Path(str(path)+'.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n','utf8')
    (UI/'atlas.txt').write_text('\n'.join(lines)+'\n','utf8')
    print('Packed',len(lines),'sprites into',len(sheets),'sheets')
pack()
