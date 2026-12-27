"""Player portraits in pixel art, 150x150. Run: python3 avatars.py. Needs Pillow and numpy."""
from face import *
Y=1.5   # the body sits lower than the head
def sh(P):return [(q[0],q[1]+Y)+tuple(q[2:]) for q in P]
def torso(c,b,ink=True,P=None):
    t=poly(smooth(sh(P or [(0,121,1),(3,110),(17,101),(35,97),(44,96),(61,112),(80,95),(88,96),(106,100),(118,109),(121,121,1)])));c.ink(t);c.put(t,b);return t
def folds(c,t,s,L):
    for P in L:c.put(stroke(sh(P),2.2),s,t)
def hoodie(c,p):
    b,s,d,l=p['cloth'];t=torso(c,b)
    hood=poly(smooth(sh([(32,99),(42,90),(48,99),(61,111,1),(75,99),(82,89),(91,98),(89,109),(68,119),(61,121,1),(54,119),(35,110)])));c.ink(hood,d);c.put(hood,b)
    c.put(poly(smooth(sh([(44,95,1),(61,114,1),(80,94,1),(78,104),(61,118,1),(46,105)]))),s,hood)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)],[(30,111),(33,117),(31,121)],[(92,110),(90,116),(92,121)]])
    for x in(52,71):c.put(stroke(sh([(x,109),(x+(x-61)*.05,115),(x,120)]),1.7,taper=False),l)
def openjacket(c,p):
    b,s,d,l,u,us=p['cloth'];t=torso(c,b)
    v=poly(smooth(sh([(43,96,1),(50,104),(61,109),(73,104),(81,95,1),(77,121,1),(46,121,1)])));c.ink(v,d);c.put(v,u)
    c.put(stroke(sh([(44,99),(52,107),(61,111.5),(72,107),(80,98)]),1.4,taper=False),us,v)
    for P in([(53,114),(56,121)],[(70,113),(67,121)]):c.put(stroke(sh(P),1.6),us,v)
    for col in([(41,92,1),(33,97),(28,105,1),(38,112),(46,121,1),(50,121,1),(47,106),(45,98,1)],[(82,91,1),(90,96),(95,104,1),(86,112),(77,121,1),(73,121,1),(77,106),(79,97,1)]):
        k=poly(smooth(sh(col)));c.ink(k,d);c.put(k,l)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)],[(24,112),(29,117),(28,121)],[(99,111),(95,117),(97,121)]])
def turtleneck(c,p):
    b,s,d,l=p['cloth'];t=torso(c,b)
    k=poly(smooth(sh([(43,88,1),(61,96),(80,87,1),(83,99),(77,107),(61,110),(46,107),(40,100)])));c.ink(k,d);c.put(k,b)
    for x in(48,54,60,66,72,77):c.put(stroke(sh([(x,93+abs(61-x)*-.12+2),(x-.6,106-abs(61-x)*.12)]),1.1,taper=False),s,k)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)],[(36,108),(44,115),(60,118)],[(90,107),(80,115),(66,118)]])
def shirttie(c,p):
    b,s,d,l,u,us=p['cloth'];t=torso(c,b)
    v=poly(sh([(42,95),(80,94),(66,121),(56,121)]));c.ink(v,d);c.put(v,u)
    for K in([(43,90,1),(40,99,1),(51,109,1),(61,104,1)],[(80,89,1),(84,98,1),(73,109,1),(61,104,1)]):
        k=poly(sh([q[:2] for q in K]));c.ink(k,us);c.put(k,u)
    tie=poly(sh([(57.4,104),(65,104),(66.6,121),(56,121)]));c.ink(tie,d);c.put(tie,l);c.put(poly(sh([(57,108.6),(65.4,107.4),(65.6,109),(57.2,110)])),d)
    for L in([(41,95),(31,100),(35,106),(29,109),(52,121),(56,121),(48,108)],[(82,94),(92,99),(88,105),(95,108),(70,121),(66,121),(75,108)]):
        k=poly(sh(L));c.ink(k,d);c.put(k,b)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)]])
def stripes(c,p):
    b,s,d,l=p['cloth'];t=torso(c,b)
    for y in range(100,124,7):c.put(stroke(sh([(-2,y+6),(30,y+1),(61,y+5),(92,y+1),(123,y+6)]),2.6,taper=False),l,t)
    k=poly(smooth(sh([(41,94,1),(48,103),(61,109),(75,103),(83,93,1),(85,98),(76,108),(61,113.5),(46,108),(39,99)])));c.ink(k,d);c.put(k,b)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)]])
def scarfcoat(c,p):
    b,s,d,l,u,us=p['cloth'];t=torso(c,b)
    folds(c,t,s,[[(14,103),(11,112),(13,121)],[(108,103),(111,112),(109,121)],[(60,113),(60,121)]])
    e=poly(smooth(sh([(66,104),(80,106),(84,121,1),(68,121,1)])));c.ink(e,d);c.put(e,u);
    for x in(71,76,81):c.put(stroke(sh([(x,112),(x+1,121)]),1.3,taper=False),us,e)
    k=poly(smooth(sh([(36,90),(48,95),(61,98),(76,94),(87,88),(92,97),(84,108),(62,113),(40,109),(31,99)])));c.ink(k,d);c.put(k,u)
    for P in([(38,97),(56,105),(80,103),(89,97)],[(40,104),(58,110),(78,107)]):c.put(stroke(sh(P),1.6),us,k)
# --- hair -----------------------------------------------------------------
def sides(H,l=62,w=9):
    H.lock([(38,34),(34.5,48),(36.4,l)],w);H.lock([(84,32),(87.6,47),(85.4,l)],w)
def messy(c,p,m,back):
    H=Hair(c,p['hair'],m)
    if back:H.mass([(33,54),(31,36),(38,18),(54,9),(72,10),(87,20),(91,38),(89,56),(84,62),(38,62)],0);H.draw();return
    sides(H,64)
    H.mass([(33,44),(32,28),(40,14),(54,6.5),(70,6.5),(84,13),(91,28),(90,46),(80,32),(62,26),(44,32)])
    for P,w,k in(([(50,9),(36,18),(29,32),(27,42)],11,None),([(76,9),(90,18),(95,32),(97,40)],11,None),([(60,9),(45,5),(33,12),(27,21)],10,(.3,.55)),([(66,9),(80,4),(92,11),(98,19)],10,(.3,.55)),([(61,8),(55,2),(45,1)],7,None),
        ([(64,8),(82,14),(91,30),(90,48)],13,(.3,.55)),([(58,8),(42,14),(34,30),(35,50)],13,(.3,.55)),
        ([(65,8),(79,17),(85,33),(83,51)],12,(.33,.58)),([(58,8),(46,18),(40,34),(41,54)],12,(.33,.58)),
        ([(65,8),(75,20),(78,37),(75,53)],12,(.35,.6)),([(60,8),(52,20),(46.5,37),(48.5,57)],12,(.35,.6)),
        ([(64,8),(69,22),(70,38),(65.5,55)],11,(.35,.6)),([(62,8),(58,22),(54,38),(57,54)],11,(.35,.6))):H.lock(P,w,k,p=.85)
    H.draw()
def swept(c,p,m,back):
    """A tidy side parting swept to the right."""
    H=Hair(c,p['hair'],m)
    if back:H.mass([(34,56),(32,36),(39,19),(56,9),(74,10),(87,21),(90,40),(88,58),(84,62),(38,62)],0);H.draw();return
    sides(H,61,8)
    H.mass([(34,42),(32.5,27),(40,13),(55,6),(73,6.5),(86,16),(91,33),(89,44),(82,32),(66,24),(50,25),(41,36)])
    for P,w,k in(([(51,8),(38,14),(33,30),(35,48)],13,(.3,.55)),([(50,9),(41,18),(38,30),(40.5,42)],9,(.3,.55)),
        ([(50,7),(68,3),(84,10),(92,27)],13,(.35,.58)),([(50,8),(73,8),(88,22),(90,44)],14,(.35,.58)),([(49,10),(70,12),(84,26),(87,48)],13,(.35,.58)),([(49,12),(66,16),(79,29),(83,49)],12,(.35,.58)),([(48,15),(61,20),(72,31),(77,46)],10,(.35,.58)),([(56,6),(66,0.5),(77,2)],6,None)):H.lock(P,w,k,p=.8)
    H.draw()
def undercut(c,p,m,back):
    H=Hair(c,p['hair'],m);d,s,b,h=p['hair']
    if back:H.mass([(35,58),(34,38),(42,20),(80,20),(88,38),(86,58),(82,62),(40,62)],0);H.draw();return
    f=poly(smooth([(36.4,60,1),(35,42),(40,24),(82,24),(87,40),(85.4,59,1),(82.4,55),(81,42),(76,30),(48,30),(41.4,42),(40.2,57)]),m);c.ink(f);c.put(f,p.get('fade',s))
    yy,xx=np.mgrid[0:N,0:N];c.put(f&((xx+yy)%2==0),p.get('fade2',s))
    H.mass([(35,38),(32,24),(41,10),(57,4),(74,5),(88,14),(92,28),(86,33),(76,26),(62,26),(48,32)])
    for P,w,k in(([(80,12),(90,16),(95,27),(91,38)],10,None),([(76,9),(88,4),(98,9)],8,None),([(74,8),(62,0),(46,1),(35,9)],12,(.3,.55)),
        ([(79,11),(58,3),(38,10),(26,30)],14,(.35,.6)),([(80,12),(60,8),(42,18),(32,42)],14,(.35,.6)),([(81,14),(64,12),(48,24),(41,46)],13,(.35,.6)),([(82,16),(69,17),(56,29),(51.5,50)],12,(.35,.6)),([(83,18),(75,22),(66,33),(64,48)],10,(.35,.6)),([(84,20),(80,25),(76,33),(76,42)],7,None)):H.lock(P,w,k,p=.82)
    H.draw()
def tied(c,p,m,back):
    """Long hair gathered behind, two loose strands in front."""
    H=Hair(c,p['hair'],m)
    if back:
        H.mass([(33,56),(32,36),(39,18),(55,9),(73,10),(87,21),(90,40),(89,60),(84,70),(38,66)],0)
        H.lock([(80,60),(94,74),(92,92),(99,108)],15,(.2,.5));H.lock([(80,64),(88,80),(86,96),(90,112)],11);H.draw();return
    H.mass([(34,56),(32.5,34),(40,16),(56,8),(73,9),(87,20),(91,38),(89,56),(84,44),(78,32),(63,24),(47,31),(40,44)])
    for P,w,k in(([(60,10),(40,16),(34,52)],14,(.3,.55)),([(61,12),(46,22),(37.5,50)],12,(.3,.55)),([(62,11),(82,17),(90,52)],14,(.3,.55)),([(62,13),(77,23),(86.5,50)],12,(.3,.55)),([(61,14),(54,20),(45,34)],8,None),([(62,14),(69,21),(79,35)],8,None)):H.lock(P,w,k)
    H.lock([(60,13),(45,34),(41,56),(43.5,74)],7,(.35,.55),p=.55);H.lock([(63,13),(80,36),(83,58),(80.5,78)],7,(.35,.55),p=.55);H.draw()
def curly(c,p,m,back):
    H=Hair(c,p['hair'],m);d,s,b,h=p['hair']
    if back:H.mass([(33,58),(30,40),(36,20),(53,8),(72,8),(89,20),(93,40),(90,58),(84,64),(38,64)],0);H.draw();return
    R=np.random.RandomState(11);B=[]
    for y in np.arange(5,60,5.6):
        for x in np.arange(26,100,6.4):
            x1=x+R.uniform(-2.2,2.2)+(3.2 if int(y/5.6)%2 else 0);y1=y+R.uniform(-1.6,1.6)
            if ((x1-61.5)/33)**2+((y1-34)/31)**2>1:continue
            edge=39+max(0,abs(x1-61.5)-17)*2.6-3*np.cos((x1-61.5)*.5)
            if y1>edge:continue
            B.append((x1,y1,R.uniform(3.9,5.6)))
    B.sort(key=lambda q:-abs(q[1]-20)-abs(q[0]-61)*.2)
    disc=lambda x,y,q,f=0:poly([(x+q*np.cos(a)*(1+.13*np.sin(2*a+f)),y+q*np.sin(a)*(1+.1*np.cos(3*a+f))) for a in np.linspace(0,6.28,30)],m)
    for x,y,q in B:H.mask|=disc(x,y,q,x)
    c.ink(H.mask);c.put(H.mask,s)
    for x,y,q in B:
        a=disc(x,y,q,x);c.put(a,s);r0=R.uniform(0,6.28)
        arc=lambda r1,a0,a1:[(x+r1*np.cos(t),y+r1*np.sin(t)) for t in np.linspace(a0,a1,6)]
        c.put(disc(x-q*.2,y-q*.22,q*.74,x),b,a)
        c.put(stroke(arc(q*.95,.1,2.7),1.2,m),d,H.mask);c.put(stroke(arc(q*.42,r0,r0+2.6),1,m),s,a)
        if y<33 and R.rand()<.62:c.put(stroke(arc(q*.62,3.3,4.7),1.4,m),h,a)
def crop(c,p,m,back):
    """A short office cut combed back, grey at the temples."""
    H=Hair(c,p['hair'],m);d,s,b,h=p['hair']
    if back:H.mass([(36,56),(35,38),(42,20),(80,20),(87,38),(85,56),(82,60),(40,60)],0);H.draw();return
    f=poly(smooth([(36.5,60,1),(35,42),(39,24),(83,24),(87,42),(85.4,59,1),(82.4,54),(81,40),(77,30),(46,30),(41.5,41),(40.4,56)]),m);c.ink(f);c.put(f,p['temple'][0])
    for k in range(7):
        for x0,g in((36.6,1),(85,-1)):c.put(stroke([(x0+g*(k%2)*2,30+k*4),(x0+g*(k%2)*2+g*.5,33.4+k*4)],1.1,m),p['temple'][1],f)
    H.mass([(37.4,35),(36.4,27),(41,17),(50,11.5),(55,9.6,1),(58,10.6,1),(65,8.2),(76,11),(84,18),(86.6,28),(85.2,35),(81.4,32.5,1),(77,30),(70,29.6,1),(62,27),(53,29.6,1),(46,30),(41,33,1)]);H.draw()
    for i,x in enumerate(np.linspace(41,83,13)):
        u=(x-62)/21;top=12.5+7*u*u+(i%3)*1.4;c.put(stroke([(x,31.5+abs(u)*1.5),(x+u*1.6-1,22),(62+(x-62)*.86+3,top)],1.2,m),(d,s)[i%2],H.mask)
    for i,x in enumerate(np.linspace(46,79,9)):
        u=(x-62)/21;c.put(stroke([(x+u*1.2-.6,24-1.5*(i%2)),(x+u*.8,20),(x-u*1.5+1.4,16+3*u*u)],1.7,m),h if abs(u)<.62 else p['temple'][0],H.mask)
    pass
def buzz(c,p,m,back):
    d,s,b,h=p['hair']
    if back:return
    f=poly(smooth([(36.6,58,1),(35,42),(37.6,27),(46,15.5),(62,10.8),(78,15.5),(86,27),(87,42),(85.4,57,1),(83,52),(82,41),(76,34.5),(62,33),(47,34.5),(41,42),(40.4,55)]),m);c.ink(f);c.put(f,b)
    yy,xx=np.mgrid[0:N,0:N];c.put(f&((xx*2+yy)%4==0),s);c.put(poly(smooth([(46,25),(56,18),(70,18),(78,25),(68,23),(56,23)]),m)&((xx+yy)%2==0),h,f)
def beanie(c,p,m,back):
    if back:swept(c,p,m,True);return
    H=Hair(c,p['hair'],m);sides(H,66,9)
    for P,w,k in(([(48,28),(41,38),(41,52)],11,None),([(53,28),(47,40),(48,56)],12,(.3,.6)),([(60,28),(57,42),(60,55)],11,(.3,.6)),([(74,28),(82,38),(82,52)],12,(.3,.6)),([(68,28),(72,40),(70,53)],11,(.3,.6))):H.lock(P,w,k)
    H.draw();b,s,d,l=p['hat']
    k=poly(smooth([(33,34),(34,18),(45,6),(62,1.5),(78,5),(88,17),(90,33),(76,28),(61,27),(46,29)]),m);c.ink(k);c.put(k,b)
    for x in(44,52,60,68,76,83):c.put(stroke([(61+(x-61)*.25,3.5),(61+(x-61)*.85,13),(x,29)],1.3,m,taper=False),s,k)
    r_=poly(smooth([(31.5,32),(46,26.5),(61,25),(77,26),(91.5,31.5),(91.5,40),(77,35),(61,34),(46,35.5),(31.5,41)]),m);c.ink(r_,d);c.put(r_,b)
    for i in range(14):
        x=34+i*4.2;y=26+abs(x-61)**2*.0062;c.put(stroke([(x,y+1),(x+.2,y+7.6)],1.2,m,taper=False),s,r_)
def glasses(c,p,m):
    col=p.get('frame','#241a22');y=61.5
    for x,w in((49.3,8.2),(72.6,8.8)):
        o=[(x+w*np.sign(np.cos(a))*abs(np.cos(a))**.62,y+6.8*np.sign(np.sin(a))*abs(np.sin(a))**.62) for a in np.linspace(0,6.283,50)]
        for i in range(len(o)-1):c.put(stroke([o[i],((o[i][0]+o[i+1][0])/2,(o[i][1]+o[i+1][1])/2),o[i+1]],1.1,m,False,2),col)
        c.put(stroke([(x-w*.62,y+1.6),(x-w*.2,y-3.4)],1,m),'#ffffff')
    c.put(stroke([(57.6,y-1),(60.6,y-2),(63.8,y-1)],1.1,m,False),col);c.put(stroke([(81.4,y-1),(86,y-2)],1.1,m,False),col);c.put(stroke([(41,y-1),(37,y-1.4)],1.1,m,False),col)
def stubble(c,p,m):
    sk=SKIN[p['skin']];f=p['_face'];z=poly(smooth([(39,72,1),(47,79),(54,81.5),(61,80),(69,81.5),(76,79),(83.6,71,1),(80,86),(66,97),(56,97),(42,86)]),m)&f
    mouth=poly(smooth([(53,83.5),(61,82.5),(70,82),(68,88),(61,89.5),(55,88)]),m);yy,xx=np.mgrid[0:N,0:N];c.put(z&~mouth&((xx+yy)%2==0)&(c.a==np.array(hexc(sk[0]))).all(2),p.get('beard',sk[1]))
def beard(c,p,m):
    d,s,b,h=p['hair'];f=p['_face'];z=poly(smooth([(38.6,64,1),(42,74),(48,79.5),(55,79),(61,78),(68,79),(75,79),(80,73),(84,63,1),(82,82),(67,98),(55,98),(41,82)]),m)&(f|grow(f))
    mouth=poly(smooth([(52.4,84),(61,82.6),(70.6,82),(69,87.4),(61,89.4),(54,88)]),m)
    k=z&~mouth;c.ink(k&f,s);c.put(k,b);c.put(mouth&f,SKIN[p['skin']][0]);
    for x in range(44,82,4):c.put(stroke([(x,84+(.02*(x-61)**2)*-1+6),(x+(61-x)*.06,90-(.02*(x-61)**2)+3)],.9,m),s,k)
    my=61+23.6;c.put(stroke([(54.6,my-.6),(60,my+1),(64,my+1),(69,my-1.4)],1.2,m),SKIN[p['skin']][2]);c.put(stroke([(59,my+4),(63.6,my+3.8)],1,m),SKIN[p['skin']][1])
def phones(c,p,m):
    b,s,d,l=p['phones']
    for K in([(29,96),(38,92),(47,99),(49,111),(41,117),(31,112)],[(77,97),(86,91),(95,95),(94,110),(84,117),(76,110)]):
        k=poly(smooth(sh(K)));c.ink(k);c.put(k,b);q=poly(smooth(sh([(61+(a-61)*.99+(1.6 if a<61 else -1.6),yy+1.4) for a,yy in K])));c.put(q&poly(sh([(0,99),(120,99),(120,108),(0,108)])),l,k)
CAST=[
dict(id='hoodie',name='В толстовке',bg='#2b6c69',skin='light',a=4,iris=('#8a5a34','#4d2c1c'),browc='#3a2019',hair=('#2a1514','#54281f','#7d3f2b','#c07a4c'),cloth=('#3f5088','#2d396b','#1a2142','#f3ead8'),clothes=hoodie,hairf=messy,mouth='smile'),
dict(id='glasses',name='В очках',bg='#bd5745',skin='light',a=-3,iris=('#4f6f7d','#25343f'),browc='#17151f',hair=('#0f0e16','#1f2030','#33354b','#656b8c'),cloth=('#8d8f96','#6b6d78','#3b3c47','#a7a8ac','#f4eee2','#d3c8b8'),clothes=openjacket,hairf=swept,mouth='calm',extra=glasses),
dict(id='headphones',name='С наушниками',bg='#3f4289',skin='tan',a=6,iris=('#7a8b4a','#3c4a24'),browc='#5a3a20',hair=('#5b3a1e','#a06a30','#dba24e','#f6d98d'),fade='#7c5229',fade2='#96672f',cloth=('#d99b33','#ab7022','#5c3812','#efb956','#f6efe2','#d8c9b4'),clothes=openjacket,hairf=undercut,mouth='grin',brow=.8,extra=phones,phones=('#2c2f3d','#1c1e29','#0f1017','#d9564a')),
dict(id='ponytail',name='С хвостом',bg='#c97a2b',skin='light',a=-5,iris=('#5a4a86','#2c2348'),browc='#1b1524',hair=('#120f1a','#272238','#3e3757','#7a6fa3'),cloth=('#4c5a3e','#37432e','#1c2318','#617150'),clothes=turtleneck,hairf=tied,mouth='smirk',brow=.6,extra=stubble),
dict(id='curls',name='Кудрявый',bg='#2f6b4f',skin='light',a=3,iris=('#4f8a5b','#28492f'),browc='#6b2d18',hair=('#4a1a12','#8a3820','#bd5a2e','#ec9a5a'),cloth=('#f1e6d2','#d2c1a6','#5a4a3c','#3c5b86'),clothes=stripes,hairf=curly,mouth='open',freckles=True),
dict(id='tie',name='После работы',bg='#6a4468',skin='tan',a=-2,iris=('#6d4a30','#36231a'),browc='#2c262b',hair=('#1d191f','#39343c','#575059','#a9a2a6'),temple=('#958f94','#6b666c'),cloth=('#39445c','#283046','#141927','#a63f3d','#f3eee6','#cfc6bd'),clothes=shirttie,hairf=crop,mouth='smile',extra=beard),
dict(id='buzz',name='Коротко стриженный',bg='#d0a23c',skin='deep',a=5,iris=('#5c3824','#2c1a12'),browc='#1a1114',hair=('#140e12','#241a1e','#382a2c','#6a5048'),cloth=('#4a7391','#345570','#182c3d','#6892ae','#f4efe6','#d2cabd'),clothes=openjacket,hairf=buzz,mouth='grin'),
dict(id='beanie',name='В шапке',bg='#7a93a8',skin='light',a=-4,iris=('#5f7f96','#2c4152'),browc='#4a3426',hair=('#33211a','#5e4030','#866047','#bb9270'),hat=('#b5443d','#8b2e30','#4a1519','#d46a58'),cloth=('#3a3d52','#2a2c3e','#141521','#4c5069','#e2b04a','#b5822c'),clothes=scarfcoat,hairf=beanie,mouth='calm',blush=True),
]
def portrait(p):
    c=Canvas(p['bg']);m=M(p.get('a',4),60,94,p.get('dx',0),p.get('dy',0))
    p['hairf'](c,p,m,True);body(c,p,m);head(c,p,m)
    features(c,p,m)
    # the shadow of the fringe falls on the face
    H=Canvas('#000000');before=c.a.copy();p['hairf'](c,p,m,False);hair=(c.a!=before).any(2);c.a[:]=before
    sh=np.zeros_like(hair);sh[4:]=hair[:-4];sk=np.array(hexc(SKIN[p['skin']][0]));c.put(sh&~hair&p['_face']&(before==sk).all(2),SKIN[p['skin']][1])
    p['hairf'](c,p,m,False)
    if p.get('extra'):p['extra'](c,p,m)
    return c
if __name__=='__main__':
    from pathlib import Path
    import json
    OUT=Path(__file__).resolve().parent.parent;atlas=Image.new('RGB',(N*4,N*2))
    for i,p in enumerate(CAST):
        im=portrait(dict(p)).img(1);assert im.size==(N,N);im.quantize(64,dither=Image.Dither.NONE).save(OUT/f"{p['id']}.png",optimize=True);atlas.paste(im,(i%4*N,i//4*N))
    atlas.save(OUT/'atlas.png',optimize=True)
    (OUT/'avatars.json').write_text(json.dumps([dict(id=p['id'],name=p['name'],slot=i) for i,p in enumerate(CAST)],ensure_ascii=False,indent=2)+'\n')
