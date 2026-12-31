"""Точечное название: 244x172, увеличивать ровно в целое число раз."""
from clip import *
for a,b in(('logo','pixel-logo'),('logo-end','pixel-logo-end')):
    c,al,_=pixlogo(HERE+f'../../{a}.png',240);h,w=al.shape;v=np.zeros((h+4,w+4,4),np.uint8);m=np.zeros((h+4,w+4),bool);m[2:-2,2:-2]=al
    v[2:-2,2:-2][al]=np.dstack([c,np.full((h,w),255,np.uint8)])[al];v[dil(m)&~m]=[12,10,24,255];Image.fromarray(v).save(f'out/{b}.png');print(v.shape,SXL+2,SYL+2)
