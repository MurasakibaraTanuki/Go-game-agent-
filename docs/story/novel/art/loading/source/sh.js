const FS=`#version 300 es
precision highp float;precision highp int;out vec4 O;
uniform vec2 R;uniform float T,SEED,WINTER;uniform int SPP;uniform sampler2D S;
#define PI 3.14159265
float h1(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
vec2 h2(vec2 p){return vec2(h1(p),h1(p+71.7));}
float ns(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h1(i),h1(i+vec2(1,0)),f.x),mix(h1(i+vec2(0,1)),h1(i+1.),f.x),f.y);}
float fbm(vec2 p){float a=.5,s=0.;for(int i=0;i<5;i++){s+=a*ns(p);p=p*2.03+vec2(3.1,1.7);a*=.5;}return s;}
// кленовый лист, радиус около 1. >0 внутри
float fat=1.35;float maple(vec2 p){float r=length(p),a=atan(p.x,p.y);float k=a/(2.*PI)*8.;float id=round(k);float f=abs(k-id)*2.;
 if(abs(id)>3.5){float st=.045-abs(p.x);return (p.y<0.&&p.y>-1.15)?st:-.2;}
 float len=abs(id)<.5?1.:abs(id)<1.5?.95:abs(id)<2.5?.78:.5;float tip=pow(1.-f,fat);
 float saw=.03*abs(fract(r*7.)-.5);return mix(.24,len,tip)-r+saw;}
vec3 leafCol(float h){return h<.45?mix(vec3(.62,.05,.02),vec3(.95,.16,.03),h/.45):h<.8?mix(vec3(.95,.16,.03),vec3(1.,.42,.05),(h-.45)/.35):vec3(1.,.47,.07);}
// слой листвы: rgb, a
vec4 layer(vec2 p,float dens,float soft,float sd){vec4 c=vec4(0);vec2 g=floor(p);for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){vec2 i=g+vec2(x,y);float h=h1(i+sd);
  float cl=smoothstep(.38,.62,fbm(i*.16+sd));if(h>dens*cl)continue;vec2 o=h2(i+sd+9.)-.5;vec2 q=p-i-.5-o*.8;float a=h1(i+sd+4.)*6.28;q=mat2(cos(a),-sin(a),sin(a),cos(a))*q/(.5+.25*h1(i+3.));
  float m=smoothstep(-soft,soft+.02,maple(q));vec3 k=leafCol(h1(i+sd+2.))*(.55+.6*h1(i+sd+8.));k*=1.-.35*smoothstep(.05,.0,abs(q.x))*step(0.,q.y);c=mix(c,vec4(k,1),m);}return c;}
vec3 env(vec3 rd){ // небо, крона, ствол
 float up=rd.y;vec2 az=vec2(atan(rd.x,-rd.z),up);
 vec3 sky=mix(vec3(.34,.08,.06),vec3(.07,.045,.15),smoothstep(0.,.42,up));sky=mix(sky,vec3(.03,.035,.12),smoothstep(.3,.9,up));
 // дальние клёны в дымке
 float n=fbm(az*vec2(3.,5.)+4.);float hill=smoothstep(.0,.07,.2+.28*n-up);vec3 far=mix(vec3(.07,.02,.05),vec3(.3,.05,.035),smoothstep(.3,.7,fbm(az*11.)));sky=mix(sky,far,hill*.9);
 // боке
 for(int l=0;l<3;l++){float s=7.+float(l)*4.;vec2 q=az*s+float(l)*13.;vec2 i=floor(q);vec2 o=h2(i)*.5+.25;float d=length(fract(q)-o);float on=step(.6,h1(i+5.))*smoothstep(.75,.1,up);
  sky+=.6*smoothstep(-.1,.12,up)*on*smoothstep(.24,.2,d)*(.65+.35*smoothstep(.1,.22,d))*mix(vec3(1.,.3,.08),vec3(1.,.75,.35),h1(i+2.))*.3;}
 sky+=vec3(1.,.45,.14)*.62*exp(-6.5*length((az-vec2(-.34,.1))*vec2(1.,1.3)));
 if(rd.y>.02){ // листва над доской
  vec4 c;vec2 b=rd.xz/rd.y;
  c=layer(b*5.5+20.,.75,.16,3.);sky=mix(sky,c.rgb*.3,c.a*.9*smoothstep(.1,.3,up));
  c=layer(b*3.6+7.,.72,.07,11.);sky=mix(sky,c.rgb*.5,c.a*smoothstep(.12,.28,up));
 }
 // ствол и ветви в угловых координатах
 float tx=.52+.09*sin(up*5.)-.05*up;float w=.105+.06*exp(-9.*max(up+.2,0.))+.008*ns(vec2(up*30.,1.));float d=abs(az.x-tx);
 float bw=0.;vec2 q=az-vec2(tx-.02,.42);bw=max(bw,smoothstep(.028,.02,abs(q.y-.35*(-q.x)-.1*sin(q.x*5.))+.012*max(-q.x,0.)*2.)*step(q.x,0.)*step(-.95,q.x));
 q=az-vec2(tx,.6);bw=max(bw,smoothstep(.02,.013,abs(q.y+.55*q.x-.05*sin(q.x*9.))+.008)*step(q.x,0.)*step(-.8,q.x));
 float tr=max(smoothstep(w,w-.012,d),bw)*step(-.6,up)*step(rd.z,0.);
 vec3 bark=mix(vec3(.07,.035,.04),vec3(.2,.1,.08),fbm(az*vec2(60.,9.)));bark+=vec3(1.,.36,.1)*.4*smoothstep(.02,.1,(tx-az.x)+ .02)*smoothstep(.13,.06,(tx-az.x))*fbm(az*vec2(40.,14.));
 sky=mix(sky,bark,tr);
 if(rd.y>.05){vec2 b=rd.xz/rd.y;vec4 c=layer(b*2.2+31.,.62,.03,23.);sky=mix(sky,c.rgb*.75,c.a*smoothstep(.16,.3,up));}
 return sky;}
const float HX=10.4,HZ=11.1;
const float TOUCH=1.7;const vec2 LP=vec2(0.);
float ring(float d,float t){if(t<=0.)return 0.;float fr=t*6.;float e=smoothstep(fr+.4,fr-.8,d)*smoothstep(fr-15.,fr-1.,d)*exp(-d*.07)*exp(-max(t-2.4,0.)*.3);return sin((d-fr)*1.75)*e;}
vec3 nrm(vec2 p){float t=T-TOUCH;float d=length(p-LP);float e=.03;float g=(ring(d+e,t)-ring(d-e,t))/(2.*e);vec2 dir=(p-LP)/max(d,.001);return normalize(vec3(-dir.x*g*.075,1.,-dir.y*g*.075));}
float wet(vec2 p){float t=T-TOUCH;if(t<=0.)return 0.;return smoothstep(0.,2.5,t*6.-length(p-LP));}
vec3 wood(vec2 p){float g=fbm(vec2(p.x*2.6+.5*sin(p.y*.22),p.y*.13));float f=fbm(vec2(p.x*22.,p.y*.7));vec3 c=mix(vec3(.60,.33,.12),vec3(.86,.55,.23),g);c*=.88+.2*f;return c;}
float gridl(vec2 p){vec2 a=abs(fract(p+.5)-.5);float w=.034;float l=0.;if(max(abs(p.x),abs(p.y))<9.04){l=max(smoothstep(w+.02,w-.01,a.x),smoothstep(w+.02,w-.01,a.y));vec2 s=abs(abs(p)-6.);vec2 z=min(s,abs(p));if(max(z.x,z.y)<.2)l=max(l,smoothstep(.17,.13,length(z)));}return l;}
// лист: положение
void leaf(out vec3 c,out mat3 m){float t=T;float u=clamp(t/TOUCH,0.,1.);float fall=1.-u;float y=.36+7.5*pow(fall,1.15);float dr=smoothstep(.3,3.4,t-TOUCH);c=vec3(LP.x+3.2*sin(fall*4.)*fall-3.6*dr,y-.12*dr,LP.y-1.*fall+4.1*dr);
 float a=.7+fall*2.4+dr*1.3,b=fall*1.1*cos(fall*5.)+.05,g=fall*.9*sin(fall*6.);if(t>TOUCH)c.y+=.03*sin((t-TOUCH)*5.)*exp(-(t-TOUCH));
 mat3 ry=mat3(cos(a),0,-sin(a),0,1,0,sin(a),0,cos(a)),rx=mat3(1,0,0,0,cos(b),sin(b),0,-sin(b),cos(b)),rz=mat3(cos(g),sin(g),0,-sin(g),cos(g),0,0,0,1);m=ry*rx*rz;}
float hitLeaf(vec3 ro,vec3 rd,out vec2 uv,float mx){vec3 c;mat3 m;leaf(c,m);vec3 o=(ro-c)*m,d=rd*m;const float K=.05;float A=K*dot(d.xz,d.xz),B=2.*K*dot(o.xz,d.xz)-d.y,C=K*dot(o.xz,o.xz)-o.y;float D=B*B-4.*A*C;if(D<0.)return -1.;D=sqrt(D);float qq=-.5*(B+(B<0.?-D:D));float t1=qq/A,t2=C/qq;if(t1>t2){float z=t1;t1=t2;t2=z;}
 for(int i=0;i<2;i++){float t=i==0?t1:t2;if(t<.01||t>mx)continue;uv=(o+d*t).xz/2.7;fat=.95;float mm=maple(vec2(uv.x,-uv.y));fat=1.35;if(mm>0.)return t;}return -1.;}
vec3 leafShade(vec2 u){u.y=-u.y;float r=length(u),a=atan(u.x,u.y)/(2.*PI)*8.;float v=abs(a-round(a))*r;vec3 c=mix(vec3(1.,.2,.03),vec3(.8,.035,.015),smoothstep(.1,.9,r+.25*fbm(u*4.)));c=mix(c,vec3(1.,.66,.25),smoothstep(.018,.0,v)*.55);return c*1.05;}
float stoneHit(vec3 ro,vec3 rd,out vec3 n,out float col,float mx){col=0.;float g=smoothstep(.45,1.1,T-TOUCH);if(g<=0.)return -1.;vec3 c=vec3(0,.2*g,0);vec3 k=vec3(.52,.22*g+.001,.52);vec3 o=(ro-c)/k,d=rd/k;float a=dot(d,d),b=dot(o,d),q=dot(o,o)-1.,D=b*b-a*q;if(D<0.)return -1.;float t=(-b-sqrt(D))/a;if(t<.01||t>mx)return -1.;n=normalize((o+d*t)/k);return t;}
const vec3 L=normalize(vec3(-.55,.62,-.42));
float shade(vec3 p){vec3 n;float c;vec2 u;float s=1.;if(stoneHit(p+vec3(0,.02,0),L,n,c,50.)>0.)s*=.25;if(hitLeaf(p,L,u,50.)>0.)s*=.45;
 s*=mix(.42,1.,smoothstep(.42,.62,fbm(p.xz*.23+L.xz*2.+5.)));return s;}
vec3 trace(vec3 ro,vec3 rd){
 vec3 col=env(rd);float best=1e5;
 // земля
 if(rd.y<0.){float t=(-5.2-ro.y)/rd.y;vec3 p=ro+rd*t;if(t>0.){best=t;vec3 g=mix(vec3(.02,.025,.02),vec3(.07,.06,.03),fbm(p.xz*.4));g*=.5+.8*fbm(p.xz*2.5);vec4 c=layer(p.xz*.42,.75,.05,41.);g=mix(g,c.rgb*.4,c.a);c=layer(p.xz*.36+9.,.5,.05,57.);g=mix(g,c.rgb*.62,c.a);
  float sh=smoothstep(-.5,5.,max(abs(p.x-2.)-HX,abs(p.z-1.)-HZ));g*=mix(.3,1.,sh);g*=.55+.75*smoothstep(.35,.65,fbm(p.xz*.12+3.));float f=1.-exp(-max(t-26.,0.)*.02);g+=vec3(1.,.45,.14)*.35*exp(-.075*length(p.xz-vec2(-14.,-22.)));vec3 fog=env(rd);col=mix(g,fog,clamp(f*1.1,0.,1.));}}
 // доска
 vec3 bc=vec3(0,-2.1,0),bh=vec3(HX,2.1,HZ);vec3 iv=1./rd,a=(bc-bh-ro)*iv,b=(bc+bh-ro)*iv;vec3 mn=min(a,b),mxx=max(a,b);float tn=max(max(mn.x,mn.y),mn.z),tf=min(min(mxx.x,mxx.y),mxx.z);
 bool board=tn<tf&&tn>0.&&tn<best;
 if(board){best=tn;vec3 p=ro+rd*tn;
  if(p.y>-.001){vec3 n=nrm(p.xz);float w=wet(p.xz);vec2 q=p.xz+n.xz*1.6;vec3 c=wood(q);c=mix(c,vec3(.09,.045,.02),gridl(q)*.9);float s=shade(p);
   vec3 sun=vec3(1.2,.62,.27);c=c*(sun*max(dot(n,L),0.)*s*1.25+vec3(.12,.11,.24));c*=1.-.72*w;
   vec3 r=reflect(rd,n);r.y=abs(r.y);float fr=mix(.045,1.,pow(1.-max(dot(-rd,n),0.),5.));vec3 e=env(normalize(r));vec2 u;if(hitLeaf(p+vec3(0,.02,0),r,u,40.)>0.)e=leafShade(u)*.9;vec3 sn;float sc;if(stoneHit(p+vec3(0,.01,0),r,sn,sc,6.)>0.)e=sc>.5?vec3(.75,.7,.62):vec3(.03);
   float k=mix(.05+.35*fr,.5+.5*fr,w);c=mix(c,e,k);c+=vec3(1.,.8,.5)*pow(max(dot(r,L),0.),mix(40.,220.,w))*mix(.15,1.2,w)*s;
   float d=length(p.xz-LP);float g=ring(d,T-TOUCH);c+=vec3(1.,.72,.36)*smoothstep(.35,1.,g/max(exp(-max(T-TOUCH-2.4,0.)*.3)*exp(-d*.07),.05))*.3*exp(-d*.05);col=c;}
  else{vec3 n=abs(p.x)>HX-.01?vec3(sign(p.x),0,0):vec3(0,0,sign(p.z));vec2 q=n.x!=0.?p.zy:p.xy;vec3 c=mix(vec3(.38,.19,.07),vec3(.62,.35,.14),fbm(vec2(q.x*.16,q.y*4.)));col=c*(vec3(.2,.13,.2)+max(dot(n,L),0.)*vec3(.8,.45,.2))*(.55+.45*smoothstep(-4.2,-.2,p.y));}}
 vec3 n;float sc;float ts=stoneHit(ro,rd,n,sc,best);
 if(ts>0.){best=ts;vec3 p=ro+rd*ts;float s=shade(p+n*.05);vec3 r=reflect(rd,n);vec3 e=env(normalize(vec3(r.x,abs(r.y),r.z)));float f=mix(.04,1.,pow(1.-max(dot(-rd,n),0.),5.));vec3 base=sc>.5?vec3(.9,.85,.76)*(.96+.05*sin(p.x*26.)):vec3(.028,.03,.04);col=base*(vec3(1.3,.8,.45)*max(dot(n,L),0.)*s+vec3(.3,.25,.4));col=mix(col,e,sc>.5?.07+f*.3:.09+f*.5);col+=vec3(1.,.85,.62)*pow(max(dot(r,L),0.),50.)*(sc>.5?.4:.75)*s;}
 vec2 u;float tl=hitLeaf(ro,rd,u,best);if(tl>0.){col=leafShade(u)*(.62+.55*smoothstep(0.,1.,T/TOUCH*.5+.4));}
 return col;}
void main(){vec3 acc=vec3(0);vec2 fc=gl_FragCoord.xy;bool wide=R.x>R.y;
 vec3 ro=wide?vec3(-3.,11.5,18.5):vec3(-1.6,15.5,19.);vec3 ta=wide?vec3(-4.8,.6,-4.):vec3(-1.75,1.5,-5.);
 vec3 f=normalize(ta-ro),r=normalize(cross(f,vec3(0,1,0))),up=cross(r,f);float zoom=wide?1.75:1.62;float foc=length(vec3(LP.x,.3,LP.y)-ro);
 for(int i=0;i<SPP;i++){vec2 j=h2(fc+float(i)*17.3+SEED);vec2 uv=(2.*(fc+j-.5)-R)/(wide?R.y:R.x*1.)*(wide?1.:.95);vec3 rd=normalize(f*zoom+r*uv.x+up*uv.y);
  float a=6.283*h1(fc+float(i)*3.1+SEED+5.),q=sqrt(h1(fc+float(i)*7.7+SEED+2.))*.16;vec3 pf=ro+rd*(foc/dot(rd,f));vec3 o=ro+r*cos(a)*q+up*sin(a)*q;acc+=min(trace(o,normalize(pf-o)),vec3(4.));}
 vec3 c=acc/float(SPP)*.8;vec2 v=fc/R-.5;c*=1.-.55*dot(v,v)*1.6;c=c*(2.51*c+.03)/(c*(2.43*c+.59)+.14);c=pow(clamp(c,0.,1.),vec3(1./1.9));O=vec4(c,1);}`;
