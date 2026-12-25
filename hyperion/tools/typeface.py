"""Build static OFL UI cuts from the installed Noto Sans SC variable typeface."""
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
import json, os

root = Path(__file__).resolve().parent.parent
directory = root/'src/main/resources/assets/hyperion/ui'
source = os.getenv('PANEL_FONT', 'C:/Windows/Fonts/NotoSansSC-VF.ttf')
# GB2312, Latin, common symbols and all localized labels used by the mod.
chars = {chr(cp) for cp in range(0x20,0x250)}
for cp in range(0x4e00,0xa000):
    try:
        chr(cp).encode('gb2312')
        chars.add(chr(cp))
    except UnicodeEncodeError:
        pass
chars.update(chr(i) for a,b in [(0x2000,0x206f),(0x2100,0x22ff),(0x3000,0x30ff),(0xff00,0xffef)] for i in range(a,b+1))
for f in (root/'src/main/java').rglob('*.java'):
    chars.update(f.read_text('utf8'))
chars.update(chr(i) for i in range(0x400,0x500))
for path in (directory.parent/'lang').glob('*.json'):
    chars.update(''.join(json.loads(path.read_text('utf8')).values()))
for name,weight in [('book',450),('semibold',620)]:
    font = TTFont(source)
    options = subset.Options()
    options.name_IDs = ['*']
    options.name_languages = ['*']
    options.layout_features = ['kern','liga','clig','ccmp','mark','mkmk']
    s = subset.Subsetter(options)
    s.populate(text=''.join(sorted(chars)))
    s.subset(font)
    instantiateVariableFont(font,{'wght':weight},inplace=True)
    # Noto Sans SC uses a full em for U+2019. Keep the outline, tighten its
    # trailing space for contractions in French and English.
    apostrophe=font.getBestCmap()[0x2019]
    width,bearing=font['hmtx'][apostrophe]
    font['hmtx'][apostrophe]=(min(width,round(font['head'].unitsPerEm*.28)),bearing)
    for record in font['name'].names:
        if record.nameID in [1,2,3,4,6,16,17]:
            val = {1:'Hyperion Sans '+name,2:'Regular',3:'HyperionSans-'+name,4:'Hyperion Sans '+name,
                   6:'HyperionSans-'+name,16:'Hyperion Sans',17:name}[record.nameID]
            record.string = val.encode(record.getEncoding())
    font.save(directory/(name+'.ttf'))
    print(name,len(font.getBestCmap()), flush=True)
