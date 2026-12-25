"""Compare live client screenshots. Requires Python, Pillow and numpy."""
from pathlib import Path
from PIL import Image
import numpy as np
import sys
root=Path(sys.argv[1])
def read(name):
    with Image.open(root/(name+'.png')) as im:
        return np.array(im.convert('RGB'))
def diff(a,b):
    return np.any(a!=b,axis=2)
def rect(mask):
    y,x=np.nonzero(mask)
    return int(x.min()),int(y.min()),int(x.max()+1),int(y.max()+1)
static=read('static1')
assert np.array_equal(static,read('static2')), 'disabled flow changed pixels'
base=read('zero')
left,top,right,bottom=rect(diff(static,base))
assert right-left>95 and bottom-top>110
changed=diff(read('active1'),read('active2'))
assert 600<changed.sum() and not changed[top+10:bottom-10,left+10:right-10].any(), 'body flicker or stalled'
outside=changed.copy()
outside[top:bottom,left:right]=False
assert not outside.any(), 'pixels outside rim changed'
assert diff(read('rarity1'),read('rarity2')).sum()>800, 'rarity gradient stalled'
row=(bottom+top)//2
weights=[]
for name in ['thin','one','two','four']:
    arr=read(name)
    span=(np.abs(arr[row,left:left+15].astype(float)-base[row,left:left+15]).mean(axis=1)>28).sum()
    weights.append(int(span))
assert 0<weights[0]<weights[1]<weights[2]<weights[3]<=14,('Stroke coverage',weights)
assert len(list(root.glob("frame-*.png")))==44
prev=read('frame-00')
bounds=rect(diff(prev,read('frame-17')))
assert bounds[2]-bounds[0]>500
for i in [3,9,15,28,34,41]:
    current=read(f'frame-{i:02d}')
    assert diff(prev,current).sum()>1500
    prev=current
print('HYPERION_RIM_PIXELS_OK changed=%d text=0 outside=0 widths=%s'%(changed.sum(),weights))
