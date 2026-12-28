// 创元构界, main world. 累丝点翠: gold filigree with kingfisher inlay, laid one grain at a time.
// Everything is made of the same three things: a band with body, broad grains on its spine and dust
// on its fringe; a field of inlay in rows like feathers; and a small cube for a jewel. Grains move
// along x, y or z only and stop dead.
// Flakes of the common batches:
//      0 halo 2400      |  2400 gimbals 936     |  3336 inner cube 384 |  3720 middle cube 1536
//   5256 great cube 7944| 13200 screen 1200     | 15808 ground 1500    | 17308 streams 3428
// The other batches print what the server has placed: cores, slabs, caught arrows and bolts.
// A target draw hangs one palace lantern of 2,496 flakes around the mob it belongs to.
const float HALF=3.8;
vec3 core;
void openRoute(){
    core=mark3+vec3(0.,1.70,0.);
    if(vmBatch>3.5)return;
    // Without a core there is nothing to print, and one that stands goes on turning.
    if(charge()<.5&&actionId()!=3.)tOne=-8.;
    else if(actionId()!=1.||vmBatch>=2.)tOne=vmT+1.5;
}
float riteRow(vec3 rest,vec4 h){return vmRow;}
vec3 rootAt(){return score3(vmRow,60.,32.);}
// Seconds the finale has been falling apart. Zero before and during the hit stop.
float ruin(){return max(0.,after);}
vec3 skyAt(){
    float fall=ramp(.74,.90,hold);
    return goal+vec3(0.,mix(7.7,HALF,fall*fall),0.);
}
// Height of the plane of light that prints the great cube, in half sides.
float plane(){return mix(-1.15,1.15,ramp(.10,.58,hold));}
vec3 riteLamp(vec3 p,vec3 n){
    // Heat of the cannon, later of the cube.
    vec3 l=(tEnd<.1?core:skyAt())-p;
    float r2=dot(l,l),k=tEnd<.1?smoothstep(0.,.25,tOne)*1.8:12.*exp(-ruin()*3.);
    return vec3(1.,.62,.24)*min(1.5,k*max(0.,dot(normalize(l),n)*.75+.25)/(r2+1.2));
}
// Limbs change into printed courses. Every third row stands proud as a gold band and the bands
// climb the limb one row at a time.
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    vec3 a=abs(away);
    vec3 dir=a.x>a.y&&a.x>a.z?vec3(sign(away.x),0.,0.):a.y>a.z?vec3(0.,1.,0.):vec3(0.,0.,sign(away.z));
    float tick=vmT*4.,row=floor(rest.y)-floor(tick);
    float band=step(mod(row,3.),.5),next=step(mod(row-1.,3.),.5);
    pos+=qrot(q,dir)*k*(.007+.020*mix(band,next,outQuint(fract(tick))));
    fill=mix(fill,.93,k);
    heat=k*mix(.15,1.,band);
}
// Orientation of the two inner cubes. They stand on a corner and turn by quarter steps; the lock
// brings them square with the great cube.
float locked(){return outBack(ramp(.56,.68,hold));}
vec4 innerTurn(){
    float k=1.-locked();
    return qmul(qaxis(vec3(0.,1.,0.),-(tock(tOne*2.4)*PI*.5+.5)*k),qmul(qaxis(vec3(1.,0.,0.),.6155*k),qaxis(vec3(0.,0.,1.),.7854*k)));
}
vec4 middleTurn(){
    float k=1.-locked();
    return qmul(qaxis(vec3(0.,1.,0.),(tock(tOne*1.7+.4)*PI*.5+.2)*k),qmul(qaxis(vec3(1.,0.,0.),-.6155*k),qaxis(vec3(0.,0.,1.),.7854*k)));
}
// The cannon core and, later, the heart of the great cube are the same two cubes.
void heart(out vec3 at,out float big){
    float S=max(0.,hold),go=ease(.02,.26,S);
    at=tEnd<0.?core:mix(core,skyAt(),vec3(ease(.10,.26,S),ease(0.,.20,S),ease(.10,.26,S)));
    big=mix(.36,2.15,go)*smoothstep(0.,.10,tOne);
}
// Centre of the linked halo behind the shoulders, and how far the finale has lifted it.
vec3 haloAt(){return rootAt()+vec3(0.,1.06,-.42);}
float haloSize(){return .90*(1.+.28*ease(.1,.5,tEnd)*(1.-ease(.25,.9,after)));}
vec2 haloShift(float sg){
    // The two frames close on one another when the cannon is printed and when the cube is raised.
    float shot=bump(0.,.34,tOne)+ease(.02,.30,tEnd)*(1.-ease(.25,.9,after));
    return vec2(sg*(.42+.016*sin(vmT*1.9))*(1.-shot),0.);
}
vec3 haloPoint(vec2 c,float z){return haloAt()+qrot(qaxis(vec3(1.,0.,0.),-.12),vec3(c,z));}
#ifdef VM_FLAKE
// Umber, sienna, amber, gold, champagne, pearl.
vec3 goldInk(float t){
    t=clamp(t,0.,1.)*5.;
    return t<1.?mix(vec3(.21,.085,.025),vec3(.50,.215,.045),t):t<2.?mix(vec3(.50,.215,.045),vec3(.83,.455,.09),t-1.)
          :t<3.?mix(vec3(.83,.455,.09),vec3(.97,.70,.23),t-2.):t<4.?mix(vec3(.97,.70,.23),vec3(1.,.875,.57),t-3.)
          :mix(vec3(1.,.875,.57),vec3(1.,.97,.88),t-4.);
}
// Kingfisher feather, from the shadow of the barb to its edge.
vec3 tealInk(float t){
    t=clamp(t,0.,1.)*4.;
    return t<1.?mix(vec3(.02,.13,.20),vec3(.035,.33,.42),t):t<2.?mix(vec3(.035,.33,.42),vec3(.10,.60,.67),t-1.)
          :t<3.?mix(vec3(.10,.60,.67),vec3(.44,.85,.83),t-2.):mix(vec3(.44,.85,.83),vec3(.88,.99,.95),t-3.);
}
vec4 hs;
// One grain of the work. kind: 0 gold, 1 inlay, 2 pearl. heat: 0 cold, 1 just laid.
void gem(vec3 p,float size,vec3 along,float tone,float kind,float heat,vec2 dg){
    float g=glint(hs.w,.8,.30),hot=sat(heat);
    // Seven or eight tones live side by side in every shape.
    float t=tone+(hs.y-.5)*.52;
    vec3 ink=kind<.5?goldInk(t):kind<1.5?tealInk(t):mix(vec3(1.,.90,.70),vec3(1.,.98,.93),hs.y);
    if(kind>.5&&kind<1.5&&hs.z>.94)ink=goldInk(.66);
    float power=(kind>1.5?1.15:1.)*(1.+1.1*hot*hot*hot+2.2*g);
    ink=mix(ink,mix(vec3(1.,.72,.32),vec3(1.,.95,.82),hot),hot*.88);
    ink=mix(ink,vec3(1.,.98,.93),g*.85);
    flake(p,size*(1.+.6*g),.92,along,ink,power,0.,dg);
}
// Body of a band: place across it in -1..1, and what that does to a grain.
float spine(inout float size,inout float tone){
    float a=hs.x*2.-1.,w=abs(a);
    size*=mix(1.30,.42,w)*(.70+.75*hs.z*hs.z);
    tone+=.16-.42*w;
    return a*(.45+.55*w);
}
// Arrival of a grain, u from 0 to 1: it shoots in along one axis and stops dead.
void lay(float born,vec3 dir,float reach,inout vec3 at,inout vec3 along,inout float size,inout float heat){
    float u=sat(born),v=1.-u;
    at+=dir*reach*v*v;
    along+=dir*reach*v*.42*step(.001,v);
    size*=smoothstep(0.,.25,u);
    heat=max(heat,1.-ramp(.6,3.4,born));
}
// A line of beads round a square. Side q, place u in 0..1; a standing square has its corners on the axes.
vec2 onDiamond(float q,float u){return turn(vec2(1.-u,u),q*PI*.5);}
vec2 onSquare(float q,float u){return turn(vec2(u*2.-1.,-1.),q*PI*.5);}
struct Bead{vec3 p,n,ray;float size,tone,kind,run;};
// The great cube with its corners at ±1, sizes in half sides: twelve edges of 144 grains (1,728 in
// all, the player's own number), a diamond on every face, inlay between, a jewel on every corner.
Bead greatBead(float i){
    Bead b;
    b.ray=vec3(0.);
    if(i<1728.){
        float e=floor(i/144.),j=i-144.*e,u=(j+hs.y)/72.-1.,a=floor(e*.25);
        vec2 s=vec2(mod(e,2.),mod(floor(e*.5),2.))*2.-1.;
        vec3 B=unit3(mod(a+1.,3.))*s.x,C=unit3(mod(a+2.,3.))*s.y;
        // Thick on the arris, thinning out over both faces.
        float in2=hs.x*hs.x;
        b.p=unit3(a)*u+B+C-(mod(j,2.)<.5?B:C)*in2*.105;
        b.n=normalize(B+C);
        b.size=mix(.0245,.0085,sqrt(in2))*(.65+.8*hs.z*hs.z);
        b.tone=mix(.88,.30,sqrt(in2));
        b.kind=in2<.05&&hs.w>.55?2.:0.;
        b.run=u*.5+fract(e*.37);
        return b;
    }
    i-=1728.;
    float f,q;
    vec2 c;
    if(i<1440.){
        f=floor(i/240.);
        float j=i-240.*f;
        q=floor(j/60.);
        float u=(j-60.*q+hs.y)/60.;
        b.size=.0165;
        b.tone=.58;
        c=onDiamond(q,u)*(.925+.045*spine(b.size,b.tone));
        b.kind=0.;
        b.run=(q+u)*.25+f*.31;
    }else if(i<6000.){
        i-=1440.;
        float t=floor(i/190.),m=i-190.*t;
        f=floor(t*.25);
        q=t-4.*f;
        float r=floor((sqrt(8.*m+1.)-1.)*.5+.0001),k=m-r*(r+1.)*.5,d=(r+.7)/19.4,a=d*(k+.5)/(r+1.);
        c=turn(1.-.075-vec2(a,d-a)*.84,q*PI*.5);
        b.size=.0085+.0125*hs.x*hs.x+.003*d;
        // Barbs run from shadow at the corner to a pale edge; every fifth row is a gold wire.
        float wire=step(mod(r+.5,5.),1.);
        b.tone=wire>.5?.50:.14+.46*d*d+.12*mod(r,2.);
        b.kind=1.-wire;
        b.run=d+q*.25+f*.17;
    }else{
        // A jewel: a small cube of its own, 27 grains.
        i-=6000.;
        float k=floor(i/27.),j=i-27.*k;
        vec3 s=vec3(mod(k,2.),mod(floor(k*.5),2.),floor(k*.25))*2.-1.,w=vec3(mod(j,3.),mod(floor(j/3.),3.),floor(j/9.))-1.;
        b.p=s+w*.036;
        b.n=normalize(w+s*.1);
        b.size=.0225;
        b.tone=.62+.24*w.y;
        b.kind=dot(abs(w),vec3(1.))>2.5?2.:w.y<-.5?1.:0.;
        b.run=0.;
        return b;
    }
    float a=floor(f*.5);
    vec3 N=unit3(a)*(mod(f,2.)*2.-1.);
    b.p=N+unit3(mod(a+1.,3.))*c.x+unit3(mod(a+2.,3.))*c.y;
    b.n=N;
    return b;
}
// Stacked squares on every face, 256 grains: a square, a diamond in it, a square in that.
vec2 stacked(float j,out float size,out float tone,out float kind,out float run){
    float q,u;
    size=1.;
    kind=0.;
    if(j<112.){q=floor(j/28.);u=(j-28.*q+hs.y)/28.;tone=.56;run=(q+u)*.25;return onSquare(q,u)*(.92+.060*spine(size,tone));}
    if(j<192.){j-=112.;q=floor(j/20.);u=(j-20.*q+hs.y)/20.;tone=.48;run=(q+u)*.25+.5;kind=1.;return onDiamond(q,u)*(.86+.065*spine(size,tone));}
    j-=192.;q=floor(j/16.);u=(j-16.*q+hs.y)/16.;tone=.66;run=(q+u)*.25;return onSquare(q,u)*(.38+.055*spine(size,tone));
}
// Shade of a place inside a cube: lit from above and the left, dark on the far side.
float lie(vec3 n,vec3 p){
    float front=dot(n,normalize(eye-p));
    return .17*dot(n,vec3(-.42,.76,-.50))-.24*(1.-smoothstep(-.25,.15,front));
}
// The burst: every grain leaves on the axis it is farthest out on, drawn into a thread, turns
// over and comes down as gold leaf.
void burst(vec3 off,vec3 centre,float b,inout vec3 p,inout vec3 along,inout float size,inout float tone,inout float heat){
    vec3 w=abs(off)*(.75+.5*hs.xyz);
    vec3 dir=w.x>w.y&&w.x>w.z?vec3(sign(off.x),0.,0.):w.y>w.z?vec3(0.,sign(off.y+.4),0.):vec3(0.,0.,sign(off.z));
    float wait=.10*hs.z*hs.z,t=max(0.,b-wait),speed=5.+22.*hs.y*hs.y,drag=5.5,gone=exp(-t*drag);
    p+=dir*speed*(1.-gone)/drag;
    p.y=max(.05,p.y-1.9*t*t*(.5+hs.x));
    along=dir*max(0.,speed*gone*.050-.02);
    size*=(1.-ramp(.55+.5*hs.w,1.05+.5*hs.w,b))*mix(1.,abs(cos(t*(5.+7.*hs.z)+hs.w*TAU)),ramp(.15,.5,t));
    heat=max(heat,.72*exp(-t*7.)*(.3+.7*hs.w));
    tone=mix(tone,.56+.3*hs.y,ramp(0.,.3,t));
}
void cubeFlake(float i,vec2 dg){
    float S=hold,b=ruin();
    if(tEnd<.08||b>1.6)return;
    Bead g=greatBead(i);
    vec3 centre=skyAt(),off=g.p*HALF,along=g.ray*HALF;
    float fall=ramp(.74,.90,S)*step(S,.8995),size=g.size*HALF,heat=0.,tone=g.tone;
    // Printed from below by a plane of light. Every grain comes straight up to its place.
    float born=(plane()-g.p.y*.96-.03*hs.z)*7.;
    if(born<=0.)return;
    vec3 p=centre+off;
    tone+=lie(g.n,p);
    lay(born,vec3(0.,-1.,0.),2.6,p,along,size,heat);
    // Light runs round the edges, and round all of them at once when the cube locks.
    float lock=bump(.58,.76,S);
    float jade=step(.5,g.kind)*step(g.kind,1.5);
    heat=max(heat*.8,.72*comet(g.run-vmT*.55,9.)*(1.-jade));
    heat=max(heat,lock*mix(.62,0.,jade));
    tone+=jade*(.34*comet(g.run*.8-vmT*.7,5.)+.30*lock);
    along+=vec3(0.,.55,0.)*fall*fall*(.4+hs.y);
    heat=max(heat,fall*.45*(1.-.6*jade));
    if(b>0.)burst(off,centre,b,p,along,size,tone,heat);
    gem(p,size,along,tone,g.kind,heat,dg);
}
void heartFlake(float i,vec2 dg){
    float b=ruin();
    if(tOne<0.||b>1.2)return;
    vec3 at,along=vec3(0.),p,n;
    float big,heat=0.,size,tone,run,kind;
    heart(at,big);
    vec4 q;
    if(i<384.){
        // The seed: a solid little cube, lit from inside, with a pearl on every face.
        float f=floor(i/64.),j=i-64.*f,a=floor(f*.5);
        vec2 c=(vec2(mod(j,8.),floor(j/8.))+.5+(hs.xz-.5)*.5)*.25-1.;
        q=innerTurn();
        n=unit3(a)*(mod(f,2.)*2.-1.);
        p=(n+unit3(mod(a+1.,3.))*c.x+unit3(mod(a+2.,3.))*c.y)*big*.44;
        float m=max(abs(c.x),abs(c.y));
        size=big*(.036+.034*hs.x*hs.x);
        kind=m<.26?2.:0.;
        tone=.44+.30*step(.76,m);
        run=m*.5;
        heat=.30*(.5+.5*sin(vmT*6.-m*5.))+.6*bump(.0,.3,tOne);
    }else{
        i-=384.;
        float f=floor(i/256.),a=floor(f*.5);
        vec2 c=stacked(i-256.*f,size,tone,kind,run);
        q=middleTurn();
        n=unit3(a)*(mod(f,2.)*2.-1.);
        p=(n+unit3(mod(a+1.,3.))*c.x+unit3(mod(a+2.,3.))*c.y)*big;
        size*=big*.036;
        run+=f*.17;
        heat=.75*comet(run-vmT*.9,8.)*(1.-kind);
        tone+=kind*.4*comet(run-vmT*.9,5.);
    }
    n=qrot(q,n);
    p=qrot(q,p);
    vec3 off=p;
    p+=at;
    tone+=lie(n,p)*1.4;
    float born=(tOne-.03-.10*hs.x)*14.;
    lay(born,unit3(floor(hs.z*2.99))*(hs.w<.5?-1.:1.),.9,p,along,size,heat);
    // Lifted into the sky it draws a tail.
    along+=vec3(0.,.5,0.)*bump(0.,.20,hold)*step(0.,tEnd)*hs.y;
    heat=max(heat,bump(.58,.78,hold)*.6*(1.-.7*step(.5,kind)*step(kind,1.5)));
    if(b>0.)burst(off,at,b,p,along,size,tone,heat);
    else along+=vec3(0.,.5,0.)*pow(ramp(.74,.90,hold),2.)*hs.y*step(hold,.8995);
    gem(p,size,along,tone,kind,heat,dg);
}
// Three square frames round the cannon core, each on its own axis, turning by quarter steps.
void gimbalFlake(float i,vec2 dg){
    float open=ramp(0.,.26,tEnd);
    if(tOne<.04||open>=1.)return;
    float j=floor(i/312.),m=i-312.*j,q=floor(m/78.),k=m-78.*q,u=(k+hs.y)/78.;
    float R=(j<.5?1.00:j<1.5?.77:.56)*(1.+open*1.4),size=.0245,tone=.55,heat=0.;
    float off=spine(size,tone),kind=abs(off)<.22?1.:0.;
    // Heavier towards the corners, like the arms of a clasp.
    float corner=smoothstep(.55,1.,abs(u*2.-1.));
    vec2 c=onSquare(q,u)*(R+off*(.034+.040*corner));
    size*=.85+.5*corner;
    if(corner>.94&&abs(off)<.4)kind=2.;
    vec4 r=qaxis(vec3(0.,1.,0.),PI*.25*tock(tOne*1.9+.3)+.5);
    r=qmul(r,qaxis(vec3(1.,0.,0.),j<.5?.35:.62+PI*.5*tock(tOne*2.4)));
    if(j>1.5)r=qmul(r,qaxis(vec3(0.,1.,0.),.74+PI*.5*tock(tOne*3.2)));
    vec3 p=core+qrot(r,vec3(c,0.)),along=vec3(0.);
    lay((tOne-.05-.05*j-u*.05)*13.,qrot(r,vec3(0.,0.,1.))*(hs.w<.5?-1.:1.),.7,p,along,size,heat);
    float w=comet((q+u)*.25*(j>.5&&j<1.5?-1.:1.)-tOne*.9+j*.3,7.);
    heat=max(heat*.8,.75*w*step(kind,.5));
    gem(p,size*(1.-open),along,tone+.4*w,kind,heat,dg);
}
// Behind the shoulders: two diamond frames, linked like the fangsheng of old brocade. Kingfisher
// runs down the middle of each gold band, small cubes hang free at the corners and turn by quarter
// steps, four strings of beads sway below.
void haloFlake(float i,vec2 dg){
    if(ownEyes())return;
    float R=haloSize(),shut=ramp(.10,.42,tOut),late=0.,heat=0.,run=0.,size,tone,kind=0.,sg;
    if(shut>=1.)return;
    float raised=ease(.05,.4,tEnd)*(1.-ease(.2,.8,after));
    vec3 p,along=vec3(0.);
    if(i<1536.){
        // A broad band and, inside it, a fine wire.
        float wire=step(1152.,i),per=wire>.5?48.:144.,m=i-1152.*wire,j=floor(m/(4.*per));
        m-=4.*per*j;
        float q=floor(m/per),u=(m-per*q+hs.y)/per;
        sg=j*2.-1.;
        size=wire>.5?.0150:.0300;
        tone=.54;
        float off=spine(size,tone),mid=1.-abs(u*2.-1.);
        // Broad in the middle of a side, drawn out thin where the frames pass through each other.
        vec2 c=onDiamond(q,u)*(wire>.5?.70+off*.02:.95+off*(.050+.095*mid));
        kind=abs(off)<.40&&wire<.5?1.:0.;
        tone=kind>.5?.22+.42*mid+.2*hs.z:tone;
        run=(q+u)*.25;
        late=abs(u-.5)*.16+q*.04;
        float w=comet(run*sg-vmT*.42,10.);
        heat=.8*w*(1.-kind);
        tone+=.45*w*kind;
        p=haloPoint(c*R+haloShift(sg),sg*.055*sat(c.y*9.)*2.-sg*.055);
    }else if(i<2304.){
        // The jewels: eight cubes of 96 grains.
        i-=1536.;
        float k=floor(i/96.),m=i-96.*k,j=floor(k*.25),q=k-4.*j,f=floor(m/16.),e=m-16.*f,a=floor(f*.5);
        sg=j*2.-1.;
        vec2 c=turn(vec2(1.10+.03*sin(vmT*1.9+k*1.7),0.),q*PI*.5)*R+haloShift(sg);
        vec2 w=(vec2(mod(e,4.),floor(e*.25))+.5)*.5-1.;
        vec3 n=unit3(a)*(mod(f,2.)*2.-1.),o=n+unit3(mod(a+1.,3.))*w.x+unit3(mod(a+2.,3.))*w.y;
        vec4 r=qmul(qaxis(vec3(1.,0.,0.),.5),qaxis(vec3(0.,1.,0.),.78+PI*.5*tock(vmT*.55+k*.37)*(mod(k,2.)*2.-1.)));
        float big=(q==1.||q==3.?.088:.074)*(1.+.25*raised);
        n=qrot(r,n);
        p=haloPoint(c,0.)+qrot(r,o)*big;
        // Three tones, as a cube is drawn: champagne on top, amber to the left, kingfisher to the right.
        float right=dot(n,axisX);
        size=.0215+.006*hs.x;
        kind=n.y<.55&&right>.12?1.:0.;
        tone=n.y>.55?.74:kind>.5?.30:.42;
        late=.16+.02*k;
        heat=.25*raised;
    }else{
        // Strings of beads: jade between gold, a brush of threads at the end.
        i-=2304.;
        float s=floor(i/24.),l=i-24.*s,sway=sin(vmT*1.7-l*.16+s*2.)*.0004*l*l;
        sg=s<1.5?-1.:1.;
        vec2 c=(mod(s,2.)<.5?vec2(0.,-1.20):vec2(sg*1.16,-.10))*R+haloShift(sg);
        c+=vec2(sway,-.02-min(l,17.)*.024);
        size=mod(l,4.)<.5?.021:.012;
        kind=mod(l,4.)<.5?1.:0.;
        tone=.66;
        if(l>17.5){
            float w=(l-20.5)*.05;
            c+=vec2(w*.35,-.09);
            along=vec3(w*.4+sway*.4,-.08,0.)*R;
            size=.0085;
            kind=1.;
            tone=.55;
        }
        late=.28+.012*l;
        p=haloPoint(c,0.);
    }
    lay((tLive-.08-late)*8.,vec3(0.,1.,0.)*(hs.z<.5?-1.:1.),.55,p,along,size,heat);
    heat=max(heat*.85,raised*.35*step(kind,.5));
    gem(p,size*(1.-shut),along,tone,kind,max(heat,bump(0.,1.,shut)),dg);
}
// A folding screen of three lattice windows, waist high, printed from below.
void screenFlake(float i,vec2 dg){
    float leaf=floor(i/400.),m=i-400.*leaf;
    vec2 c;
    float size=1.,tone,kind=0.,run=0.;
    if(m<176.){
        float q=floor(m/44.),u=(m-44.*q+hs.y)/44.;
        tone=.55;
        c=onSquare(q,u)*(.95+.055*spine(size,tone));
        size*=.0255;
        run=(q+u)*.25;
    }else if(m<320.){
        float k=m-176.,l=floor(k/48.);
        k-=48.*l;
        float q=floor(k/12.),u=(k-12.*q+hs.y)/12.;
        tone=.62-.08*l;
        c=onDiamond(q,u)*(.80-.28*l+.05*spine(size,tone));
        size*=.021;
        kind=l>.5&&l<1.5?1.:0.;
        run=(q+u)*.25+l*.3;
    }else{
        float k=m-320.,q=floor(k/20.);
        k-=20.*q;
        float r=floor((sqrt(8.*k+1.)-1.)*.5+.0001),e=k-r*(r+1.)*.5,d=(r+.8)/6.4,a=d*(e+.5)/(r+1.);
        c=turn(1.-.15-vec2(a,d-a)*.84,q*PI*.5);
        size=.013+.013*hs.x;
        kind=1.;
        tone=.22+.5*d;
    }
    float down=ramp(.02,.16,tEnd-.04*(1.-c.y)),born=(tOne-.16-(c.y+1.)*.10-abs(leaf-1.)*.07)*9.;
    if(born<=0.||down>=1.)return;
    // Leaves hinge on the middle one.
    float fold=(leaf-1.)*.62,heat=0.,w=comet(run-vmT*.5,9.);
    vec3 at=vec3(c.x*.55,0.,0.),hinge=vec3(sign(leaf-1.)*.57,0.,0.),along=vec3(0.);
    vec4 q=qaxis(vec3(0.,1.,0.),fold);
    at=leaf<.5||leaf>1.5?hinge+qrot(q,at+hinge):at;
    vec3 p=vec3(goal.x*.2,.66+c.y*.60,1.85)+at;
    if(vmBatch>=2.){
        vec3 anchor=core-vec3(0.,.7,0.);
        float u=((leaf-1.)+c.x*.5)/3.+.5;
        p=mix(anchor,goal+vec3(0.,1.,0.),u)+vec3(0.,c.y*.92,0.);
        size*=min(1.6,1.+length(goal-core)*.05);
    }
    lay(born,vec3(0.,-1.,0.),.8,p,along,size,heat);
    p.y+=1.2*down*down;
    along.y+=.3*down;
    heat=max(max(heat*.8,down),.6*w*step(kind,.5));
    gem(p,size*(1.-down),along,tone+.35*w*kind,kind,heat,dg);
}
// The printing bed, drawn on the meadow as running thunder pattern. The strike throws it outwards.
void groundFlake(float i,vec2 dg){
    float ring=i<480.?0.:i<864.?1.:i<1168.?2.:i<1376.?3.:4.,m=i-(ring<.5?0.:ring<1.5?480.:ring<2.5?864.:ring<3.5?1168.:1376.);
    float per=ring<.5?120.:ring<1.5?96.:ring<2.5?76.:ring<3.5?52.:31.,q=floor(m/per),k=m-per*q,b=ruin();
    float S=hold,R=4.35-.80*ring,born=(S-.01-.045*ring-abs(k/per-.5)*.10)*9.;
    if(tEnd<=0.||born<=0.||b>1.25)return;
    float w=mod(k,8.),x=floor(k*.125)*4.+(w<2.5?0.:w<3.5?1.:w<6.5?2.:3.),y=w<2.5?w:w<4.5?2.:w<5.5?1.:0.;
    vec2 c=vec2(((x+.5)/(ceil(per*.125)*4.)*2.-1.)*R,-R+(y-1.)*.13)+(hs.xz-.5)*.05;
    float heat=.7*comet(k/per+S*1.6+ring*.2,6.),size=.018+.030*hs.x*hs.x,shock=0.;
    vec3 along=vec3(0.),p;
    if(b>0.){
        // Five square waves, the outermost first.
        float t=max(0.,b-.05*ring),run=1.-exp(-t*3.6);
        c*=1.+run*(10.5-1.6*ring)/R*(.80+.4*hs.x);
        shock=t;
        size*=1.5*(1.-ramp(.45+.4*hs.y,.80+.45*hs.y,b));
        heat=exp(-t*2.6);
    }
    c=turn(c,q*PI*.5);
    p=vec3(goal.x+c.x,.05,goal.z+c.y);
    if(b>0.){
        vec2 out2=turn(vec2(0.,-1.),q*PI*.5);
        p.y+=(.5+1.3*hs.z*hs.z)*sin(PI*ramp(0.,.75+.3*hs.y,shock));
        along=vec3(out2.x,.25,out2.y)*exp(-shock*4.)*.42;
    }
    lay(born,vec3(0.,-1.,0.),.3,p,along,size,heat);
    gem(p,size,along,.46,mod(ring,2.)>.5?1.:0.,heat,dg);
}
// Loose grains. While the cube is printed they feed it along paths with right angles; before that
// a few of them keep the player company, and at the end all of them come down as gold leaf.
void streamFlake(float i,vec2 dg){
    float b=ruin();
    vec4 g=h14(i*1.7+913.);
    vec3 p,along=vec3(0.);
    if(b>0.){
        float t=b-.45-1.0*hs.x;
        if(t<=0.||t>1.5||i>3400.)return;
        float u=t/1.5,turnover=cos(vmT*(4.+6.*g.z)+g.w*TAU);
        p=vec3(goal.x+(g.x-.5)*21.,0.,goal.z*.52+(g.y-.5)*24.);
        p.y=7.5*(1.-u)*(.45+.55*g.z)+.06;
        p.x+=.45*outQuint(ramp(.30+.3*hs.y,.55+.3*hs.y,u))*(hs.z<.5?-1.:1.);
        float face=abs(turnover);
        hs.w=g.w;
        flake(p,(.030+.050*hs.y*hs.y)*sin(PI*sqrt(u)),.20+.80*face,vec3(0.),mix(goldInk(.34+.5*face),vec3(1.,.98,.92),pow(face,14.)),1.+2.2*pow(face,14.),0.,dg);
        return;
    }
    if(tEnd<=0.){
        if(i>520.)return;
        // Three square orbits round the player, walked in quarter steps.
        float ring=mod(i,3.),k=floor(i/3.)/173.,walk=fract(k+tock(vmT*.8+ring*.33)*.25*(ring>.5&&ring<1.5?-1.:1.));
        float q=floor(walk*4.),u=fract(walk*4.),R=1.05+.42*ring+.24*(hs.x-.5);
        vec2 c=turn(vec2(u*2.-1.,-1.)*R,q*PI*.5);
        p=rootAt()+vec3(c.x,-.45+.62*ring+.34*(hs.y-.5)+.05*sin(vmT*2.+hs.z*TAU),c.y);
        float on=smoothstep(.12,.55,tLive-.2*hs.w)*(1.-ramp(.1,.7,tOut));
        vec2 v=turn(vec2(1.,0.),q*PI*.5);
        along=vec3(v.x,0.,v.y)*.10*(1.-ramp(0.,.4,fract(vmT*.8+ring*.33)))*step(.0,tLive);
        if(ownEyes()&&length(p-eye)<.8)return;
        gem(p,(.010+.022*hs.x*hs.x)*on,along,.70,hs.z>.62?1.:0.,.25*step(.8,hs.y),dg);
        return;
    }
    float S=hold,life=S*1.75+g.x*1.0,cycle=floor(life),u=fract(life);
    if(cycle<.5&&life<g.x+.001)return;
    if(S>.70)return;
    vec4 e=h14(i*2.3+cycle*131.);
    // The place in the bed it is bound for sits on the grid of the great cube.
    vec2 home=(floor(e.xy*17.)-8.)/8.*HALF,far=(e.zw-.5)*vec2(20.,20.);
    if(cycle<.5)u=fract(life);
    float top=skyAt().y+plane()*HALF,low=.15+1.1*g.y;
    // Up, along x, along z, and up into the plane of light.
    float l1=low,l2=abs(far.x-home.x+goal.x*0.),l3=abs(far.y-home.y),l4=max(.5,top-low),all=l1+l2+l3+l4,s=u*u*(3.-2.*u)*all;
    vec3 a=vec3(goal.x+far.x,.05,goal.z+far.y);
    if(s<l1){p=a+vec3(0.,s,0.);along=vec3(0.,1.,0.);}
    else if(s<l1+l2){p=a+vec3((s-l1)*sign(home.x-far.x),l1,0.);along=vec3(1.,0.,0.);}
    else if(s<l1+l2+l3){p=a+vec3(home.x-far.x,l1,(s-l1-l2)*sign(home.y-far.y));along=vec3(0.,0.,1.);}
    else{p=a+vec3(home.x-far.x,l1+s-l1-l2-l3,home.y-far.y);along=vec3(0.,1.,0.);}
    float fast=6.*u*(1.-u)*all*.020;
    float edge2=smoothstep(0.,.10,u)*(1.-smoothstep(.93,1.,u));
    gem(p,(.012+.034*g.z*g.z)*edge2,along*fast,.34+.4*u,g.w>.76?1.:0.,.12+.45*u*u,dg);
}
// Around a mob: a palace lantern. Posts and beams, three stacked windows on every side, a hollow
// roof tiled in kingfisher, a jewel on top and beads on the eaves. 2,496 grains.
void lanternFlake(float i,vec2 dg){
    if(tTwo<0.||i>=2496.)return;
    float t=tTwo-.10-markIndex*.07,b=ruin();
    if(b>.8)return;
    const float W=.60,H=2.12;
    vec3 c,n=vec3(0.),along=vec3(0.);
    float size=1.,tone=.55,kind=0.,run=0.,late=0.,heat=0.;
    if(i<320.){
        float e=floor(i/80.),j=i-80.*e,u=(j+hs.y)/80.,in2=hs.x*hs.x;
        vec2 s=vec2(mod(e,2.),floor(e*.5))*2.-1.;
        c=vec3(s.x*W,u*H,s.y*W)-(mod(j,2.)<.5?vec3(s.x,0.,0.):vec3(0.,0.,s.y))*in2*.13;
        size=mix(.034,.012,sqrt(in2))*(.65+.8*hs.z*hs.z);
        tone=mix(.80,.24,sqrt(in2));
        run=u;
        n=vec3(s.x,0.,s.y)*.707;
    }else if(i<704.){
        float j=i-320.,e=floor(j/48.),u=(j-48.*e+hs.y)/48.,q=mod(e,4.),up=floor(e*.25);
        vec2 d=turn(vec2(u*2.-1.,-1.),q*PI*.5)*W;
        c=vec3(d.x,up*H+.05*spine(size,tone)*(1.+up),d.y);
        size*=.028;
        run=(q+u)*.25;
        d=turn(vec2(0.,-1.),q*PI*.5);
        n=vec3(d.x,0.,d.y);
    }else if(i<1728.){
        float j=i-704.,q=floor(j/256.);
        vec2 e=stacked(j-256.*q,size,tone,kind,run);
        size*=.024;
        vec2 d=turn(vec2(e.x*.88*W,-W),q*PI*.5);
        c=vec3(d.x,H*(.5+.485*e.y),d.y);
        run+=q*.25;
        d=turn(vec2(0.,-1.),q*PI*.5);
        n=vec3(d.x,0.,d.y);
        late=.02;
    }else if(i<2208.){
        // Rows of tiles on four hollow slopes.
        float j=i-1728.,q=floor(j/120.),m=j-120.*q,r=floor((sqrt(8.*m+1.)-1.)*.5+.0001),k=m-r*(r+1.)*.5;
        float u=1.-(r+.6)/15.2,x=((k+.5)/(r+1.)*2.-1.)*W*1.27*(1.-u);
        vec2 d=turn(vec2(x,-W*1.27*(1.-u)),q*PI*.5);
        c=vec3(d.x,H+.05+.60*u*u+.10*exp(-u*7.)*pow(abs(x)/(W*1.27),2.),d.y);
        size=.017+.017*hs.x*hs.x;
        kind=step(.5,mod(r,4.));
        tone=.26+.34*(1.-u)+.10*mod(r,2.);
        n=normalize(vec3(turn(vec2(0.,-1.),q*PI*.5),1.).xzy);
        late=.10+.08*u;
        run=u;
    }else if(i<2304.){
        float j=i-2208.,e=floor(j/24.),u=(j-24.*e+hs.y)/24.,r=W*1.32*(1.-u);
        vec2 s=vec2(mod(e,2.),floor(e*.5))*2.-1.;
        c=vec3(s.x*r,H+.07+.60*u*u+.16*exp(-u*7.),s.y*r);
        size=.019+.014*hs.z;
        tone=.74;
        late=.10+.08*u;
        run=u;
    }else if(i<2400.){
        // The jewel.
        float m=i-2304.,f=floor(m/16.),e=m-16.*f,a=floor(f*.5);
        vec2 w=(vec2(mod(e,4.),floor(e*.25))+.5)*.5-1.;
        n=unit3(a)*(mod(f,2.)*2.-1.);
        vec4 r=qmul(qaxis(vec3(0.,1.,0.),PI*.5*tock(vmT*.7+markIndex*.3)),qmul(qaxis(vec3(1.,0.,0.),.6155),qaxis(vec3(0.,0.,1.),.7854)));
        c=vec3(0.,H+.92,0.)+qrot(r,n+unit3(mod(a+1.,3.))*w.x+unit3(mod(a+2.,3.))*w.y)*.115;
        n=qrot(r,n);
        size=.028+.008*hs.x;
        kind=n.y<.5&&dot(n,axisX)>.12?1.:0.;
        tone=n.y>.5?.72:kind>.5?.34:.46;
        late=.22;
    }else{
        float j=i-2400.,e=floor(j/24.),l=j-24.*e;
        vec2 s=vec2(mod(e,2.),floor(e*.5))*2.-1.;
        c=vec3(s.x*W*1.33,H+.20-.026*l,s.y*W*1.33);
        c.x+=sin(vmT*2.1+e-l*.12)*.0016*l;
        size=mod(l,5.)<.5?.026:.013;
        kind=mod(l,5.)<.5?1.:0.;
        tone=.66;
        late=.20+.004*l;
    }
    vec3 p=mark3+c;
    tone+=lie(n,p)*1.2;
    lay((t-c.y*.15-late-.02*hs.z)*11.,vec3(0.,-1.,0.),1.3,p,along,size,heat);
    // Light climbs through the windows when the roof closes.
    float w=comet(run-vmT*.6,8.);
    heat=max(heat*.8,.75*exp(-abs(t-.62-c.y*.05)*13.));
    heat=max(heat,.6*w*step(kind,.5));
    tone+=kind*.35*w;
    if(b>0.)burst(c-vec3(0.,1.,0.),mark3,b,p,along,size,tone,heat);
    gem(p,size,along,tone,kind,heat,dg);
}
#moj_import <omniparticles:awakening/rite_forge.glsl>
void riteFlake(float s,vec2 dg){
    hs=h14(s+3.);
    if(vmBatch>=2.&&vmBatch<8.){printedFlake(s,dg);return;}
    if(forTarget()){lanternFlake(s,dg);return;}
    if(s<2400.)haloFlake(s,dg);
    else if(s<3336.)gimbalFlake(s-2400.,dg);
    else if(s<5256.)heartFlake(s-3336.,dg);
    else if(s<13200.)cubeFlake(s-5256.,dg);
    else if(s<14400.)screenFlake(s-13200.,dg);
    else if(s<15808.)return;
    else if(s<17308.)groundFlake(s-15808.,dg);
    else streamFlake(s-17308.,dg);
}
#endif
#ifdef VM_SHADE
// The square shadow of what is about to come down: it tightens and darkens as the cube falls.
void riteShade(float slot,vec2 dg){
    if(slot>.5||tEnd<.2)return;
    float low=ramp(.62,.90,hold),b=ruin(),R=mix(6.2,4.1,low);
    float a=ramp(.24,.60,hold)*mix(.45,.80,low)*(1.-ease(.05,.55,b));
    if(a<.004)return;
    groundQuad(vec3(goal.x,.035,goal.z),vec2(R/.80),0.,dg);
    vQuad=vec4(dg,0.,mix(.55,.22,low));
    vRGB=vec4(vec3(.16,.12,.10),a);
}
#endif
#ifdef VM_LIGHT
const vec3 GLOW_GOLD=vec3(1.,.66,.26),GLOW_HOT=vec3(1.,.90,.68),GLOW_AMBER=vec3(.92,.43,.10),GLOW_TEAL=vec3(.16,.72,.78);
void beam(vec3 a,vec3 b,float w,vec3 color,float power,float shape,vec2 dg){
    tube(a,b,w,color,power*(shape>4.5?wideShare():1.),shape,dg);
}
void floorLight(vec3 p,vec2 half2,vec3 color,float power,float frame,vec2 dg){
    if(power<.004)return;
    groundQuad(p,half2,0.,dg);
    vQuad=vec4(dg,4.,frame);
    vRGB=vec4(color*power,0.);
}
void riteLight(float s,vec2 dg){
    if(vmBatch>=2.&&vmBatch<8.){
        if(vmBatch<3.5){
            if(s<1.){
                if(markIndex>=0.)glow(core,1.7,GLOW_AMBER,.48*(1.-ramp(.0,.24,tEnd)),0.,0.,dg);
            }else if(s<2.&&tEnd<.0)beam(core,goal+vec3(0.,1.7,0.),.09,GLOW_GOLD,.40,2.,dg);
        }else if(vmBatch<5.5){
            if(s<1.&&tEnd<.9)floorLight(mark3+vec3(0.,.015,0.),vec2(2.22),GLOW_GOLD,
                markIndex>5.?.35:.45+.30*sin(10.*vmT),.94,dg);
        }else if(s<6.&&pointWord(s)>.5&&hold<.26){
            glow(unpackPoint(pointWord(s)),.55,GLOW_HOT,vmBatch>6.5?.85:.2,3.,0.,dg);
        }
        return;
    }
    if(forTarget()){
        float t=tTwo-.10-markIndex*.07,b=ruin(),shut=smoothstep(.1,.5,t)*exp(-b*7.),flash=exp(-abs(t-.70)*9.);
        if(t<=0.)return;
        if(s<1.)pool(mark3+vec3(0.,.04,0.),1.7,GLOW_AMBER,shut*.34,0.,dg);
        else if(s<2.)glow(behind(mark3+vec3(0.,1.05,0.),.75),1.8,GLOW_GOLD,shut*(.30+.35*flash),0.,0.,dg);
        else if(s<3.)glow(mark3+vec3(0.,2.95,0.),.95,GLOW_HOT,shut*(.25+1.2*flash),3.,0.,dg);
        else if(s<7.){
            vec2 c=vec2(mod(s-3.,2.),floor((s-3.)*.5))*2.-1.;
            beam(mark3+vec3(c.x*.60,0.,c.y*.60),mark3+vec3(c.x*.60,2.12*ramp(0.,.32,t),c.y*.60),.16,GLOW_GOLD,shut*(.10+.35*flash),5.,dg);
        }
        return;
    }
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    float S=hold,b=ruin(),fire=smoothstep(.02,.16,tOne)*(1.-ramp(.10,.40,tEnd)),up=step(.0001,tEnd);
    vec3 sky=skyAt();
    float mass=up*ramp(.10,.55,S),lock=up*bump(.58,.78,S),fall=up*ramp(.74,.90,S)*exp(-b*5.);
    if(s<2.){
        vec3 at;
        float big;
        heart(at,big);
        float k=smoothstep(0.,.2,tOne)*exp(-b*6.)*(1.+.12*sin(vmT*9.));
        glow(at,s<1.?big*4.2:big*1.5,s<1.?GLOW_AMBER:GLOW_HOT,k*(s<1.?.30:.34)*(1.+lock),0.,0.,dg);
        return;
    }
    if(s<4.){glow(sky,s<3.?9.5:5.4,s<3.?GLOW_AMBER:GLOW_GOLD,mass*(s<3.?.20:.16)*exp(-b*4.)+.5*lock*exp(-b*4.)+.55*fall,0.,0.,dg);return;}
    if(s<5.){pool(vec3(core.x,.04,core.z),3.4,GLOW_AMBER,fire*.20*(1.+.8*pow(.5+.5*cos((tOne-.34)*TAU/.105),6.)*step(.3,tOne)*step(tOne,1.2)),0.,dg);return;}
    if(s<10.){
        // The printing bed: squares inside squares, drawn on the meadow.
        float i=s-5.,on=ramp(.02+.05*i,.12+.05*i,S)*up*(1.-ease(.0,.35,b));
        floorLight(vec3(goal.x,.045+.002*i,goal.z),vec2((4.35-.80*i)/.90),GLOW_GOLD,on*(.46-.05*i),.85,dg);
        return;
    }
    if(s<14.){
        // Square waves of the shock.
        float i=s-10.,x=ramp(.05*i,.62+.10*i,b);
        if(b<=0.||x>=1.)return;
        floorLight(vec3(goal.x,.05,goal.z),vec2((4.2+(8.4-1.4*i)*outCubic(x))/.90),i<.5?GLOW_HOT:i<1.5?GLOW_GOLD:i<2.5?GLOW_TEAL:GLOW_AMBER,(1.-x)*(1.-x)*.95,1.,dg);
        return;
    }
    if(s<16.){
        // The plane of light that prints the cube.
        float on=up*ramp(.08,.14,S)*(1.-ramp(.56,.62,S)),y=sky.y+plane()*HALF;
        floorLight(vec3(sky.x,y,sky.z),vec2(HALF*(s<15.?1.:1.25)/.90),s<15.?GLOW_HOT:s<15.?GLOW_HOT:GLOW_GOLD,on*(s<15.?.85:.20),s<15.?.90:0.,dg);
        return;
    }
    if(s<20.){
        // Shaft between the bed and the plane.
        float i=s-16.,on=up*ramp(.04,.20,S)*(1.-ramp(.58,.70,S)),y=sky.y+plane()*HALF;
        beam(vec3(goal.x,0.,goal.z),vec3(goal.x,mix(y,sky.y+HALF,step(2.5,i)),goal.z),i<.5?3.9:i<1.5?2.4:i<2.5?1.1:.32,i<1.5?GLOW_AMBER:GLOW_GOLD,on*(i<.5?.13:i<1.5?.13:i<2.5?.16:.34),5.,dg);
        return;
    }
    if(s<44.){
        // A soft tube along every edge that has been printed: the glow others see without any bloom.
        float e=s-20.,wide=step(12.,e);
        e-=12.*wide;
        vec3 a,c;
        edgeOf(e,a,c);
        float y=plane();
        if(tEnd<.08||min(a.y,c.y)>y||b>.5)return;
        a.y=min(a.y,y);c.y=min(c.y,y);
        float hot=exp(-max(0.,y-max(a.y,c.y))*7.);
        beam(sky+a*HALF,sky+c*HALF,wide>.5?.62:.17,wide>.5?GLOW_AMBER:GLOW_GOLD,((wide>.5?.13:.26)*(1.+hot)+(wide>.5?.30:.60)*lock+.45*fall)*exp(-b*9.),5.,dg);
        return;
    }
    if(s<52.){
        // Stars on the corners of the cube.
        float i=s-44.;
        vec3 c=vec3(mod(i,2.),mod(floor(i*.5),2.),floor(i*.25))*2.-1.;
        float on=up*ramp(-.02,.06,plane()-c.y)*exp(-b*7.),beat=.55+.45*sin(vmT*3.7+i*2.1);
        glow(sky+c*HALF,1.25+1.5*lock+fall,GLOW_HOT,on*(.55*beat+.9*lock+.6*fall),3.,0.,dg);
        return;
    }
    if(s<62.){
        // The linked halo: a breath of light behind it and a star on every corner.
        float i=s-52.,R=haloSize(),on=smoothstep(.12,.5,tLive)*(1.-ramp(.1,.45,tOut));
        if(ownEyes())return;
        if(i<2.){glow(behind(haloPoint(haloShift(i*2.-1.),0.),1.5),R*1.7,i<.5?GLOW_AMBER:GLOW_TEAL,on*(i<.5?.13:.09)*(1.+.8*bump(0.,.4,tOne)),0.,0.,dg);return;}
        i-=2.;
        float j=floor(i*.25),q=i-4.*j;
        vec2 c=turn(vec2(1.10,0.),q*PI*.5)*R+haloShift(j*2.-1.);
        float beat=pow(.5+.5*sin(vmT*2.3-q*1.57+j*3.1),6.);
        glow(haloPoint(c,-.10),.16+.40*beat,GLOW_HOT,on*(.12+.80*beat),3.,0.,dg);
        return;
    }
    s-=62.;
    if(s<3.){
        // The strike itself.
        if(b<=0.||b>.7)return;
        if(s<1.)glow(goal+vec3(0.,1.2,0.),9.+14.*b,GLOW_HOT,1.05*exp(-b*8.),0.,0.,dg);
        else if(s<2.)glow(goal+vec3(0.,2.2,0.),13.,GLOW_HOT,1.1*exp(-b*7.),3.,0.,dg);
        else beam(goal,goal+vec3(0.,24.,0.),1.5*(1.+b),GLOW_GOLD,.8*exp(-b*6.),5.,dg);
        return;
    }
    s-=3.;
    if(s<420.){
        // Dust with a light of its own drifts between the lines, one notch along an axis per beat.
        float beat=vmT*(.55+.5*h.w)+h.z*7.,cycle=floor(beat),part=outQuint(ramp(.0,.45,fract(beat))),way=mod(cycle+floor(g.x*3.),3.);
        vec3 dir=unit3(way);
        vec3 p=s<150.?rootAt()+vec3((h.x-.5)*3.2,(h.y-.45)*2.2,(h.z-.5)*3.2):goal*vec3(1.,0.,.62)+vec3((h.x-.5)*13.,.1+4.8*h.y*h.y,(h.z-.5)*15.);
        p+=dir*(part-.5)*(.25+.8*g.y)*(h.w>.5?1.:-1.);
        float spark=pow(.5+.5*sin(vmT*(2.+5.*g.z)+g.w*TAU),8.),on=smoothstep(.1,.5,tLive)*(1.-ramp(.1,.7,tOut));
        glow(p,spark>.6&&g.y>.6?.11:.018+.03*g.x*g.x,g.z>.8?GLOW_TEAL:mix(GLOW_AMBER,GLOW_HOT,.35*g.y+.6*spark),on*(.22+.9*spark),spark>.6&&g.y>.6?3.:0.,0.,dg);
    }
}
#endif
