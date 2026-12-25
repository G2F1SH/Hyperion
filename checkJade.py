"""Confirm effective panel opacity on both sides of NovaJade's 1440 x 900 sky scene."""
from pathlib import Path
import sys
import numpy as np
from PIL import Image

root=Path(sys.argv[1])
def read(name):
    with Image.open(root/(name+'.png')) as im:
        assert im.size==(1440,900),im.size
        return np.array(im.convert('RGB'),dtype=np.float64)

def opacity(img,x,y,pad=12):
    # Compare the plate over a narrow strip of sky to sky just outside it.
    foreground=np.median(img[y-3:y+4,x-2:x+3],axis=(0,1))
    background=np.median(img[y-3:y+4,x-pad-2:x-pad+3],axis=(0,1))
    assert np.min(background)>32,(foreground,background)
    return float(np.median((background-foreground)/(background-16)))

for frame,target in [('transparent',.28),('jade',.78),('opaque',1.),('chest',.78)]:
    im=read(frame)
    y=120 if frame=='chest' else 38
    jade=opacity(im,624,y)
    hud=opacity(im,18,280,11)
    assert abs(jade-target)<.035 and abs(hud-target)<.035 and abs(jade-hud)<.025,(frame,jade,hud,target)
    # Verify a rounded top corner and a thin, lighter outer stroke.
    top=87 if frame=='chest' else 0
    assert im[top,618].mean()>im[top+10,624].mean()+8,frame
    assert im[y,618].mean()>im[y,624].mean()+6,frame
    print(f'{frame} target={target:.3f} jade={jade:.3f} hud={hud:.3f}')

theme=read('original')
assert abs(opacity(theme,624,38)-.78)>.04
assert abs(opacity(theme,18,280,11)-.78)<.035
print('HYPERION_JADE_PIXELS_OK')
