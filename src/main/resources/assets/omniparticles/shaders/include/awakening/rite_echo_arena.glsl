// 全息离散, main world. The ground opens into a mirror that shows the dusk of the other world.
// One figure is five in it: every movement returns after 0.12 s, 0.24 s, 0.36 s, 0.48 s.
// Flakes of the common batches:
//      0 four selves 5120, in the finale the last way in and the rays of the strike
//   5120 dial behind the player 1536 | 6656 threads 512
//   7168 pool 10368: ten cuts 5120 and the curtain of the old body 3456, later the wheel
//  17536 rings on the water 1024 | 18560 motes 2176
// A target draw shows the cuts and the blindfold of the mob it belongs to.
const float BEAT=.12;
void openRoute(){}
// While the player changes place the grains do not leave together.
float riteRow(vec3 rest,vec4 h){
    float late=5.*step(.09,tTwo)*step(tTwo,.30)+9.*step(.60,hold)*step(hold,.8999);
    return max(336.,vmRow-floor(late*h.w+.5));
}
float ruin(){return max(0.,after);}
float leaving(){return ramp(.42,.95,tOut);}
vec3 rootAt(float back){return score3(max(336.,vmRow-back),60.,32.);}
vec3 heartAt(){return rootAt(0.)+vec3(0.,.46,0.);}
vec3 pointAt(){return goal+vec3(0.,1.25,0.);}
// What the player leaves behind when they change places stands where they stood.
vec3 wreckAt(){return (actionId()==2.?mark3:vec3(0.))+vec3(0.,.72,0.);}
float wreckWay(){return ease(.24,.86,tTwo-.10);}
// The mirror. 0: under the player, over the whole field in the finale. 1: the one that was left
// behind and carries the old body to the prey.
void mirrorPool(float which,out vec2 c,out float R){
    if(dryView()){c=vec2(0.);R=0.;return;}
    if(which>.5){
        c=mix(wreckAt().xz,goal.xz,wreckWay());
        R=tTwo<.10?0.:3.1*(1.-.22*bump(0.,.86,tTwo-.10))*(1.-ramp(1.45,1.80,tTwo));
        return;
    }
    vec2 feet=rootAt(0.).xz;
    c=feet;
    R=3.45*(tTwo>.10?outCubic(ramp(.10,.62,tTwo)):outCubic(ramp(.02,.80,tLive)));
    float wide=step(0.,tEnd)*ease(.02,.44,hold)*(1.-ease(.80,1.55,after));
    c=mix(c,vec2(goal.x,goal.z-4.1),wide);
    R=mix(R,12.8,wide)*(1.-ease(.30,.95,tOut));
}
// Forward and back of a self that repeats the cut: `t` counts from its own cue.
float lunge(float t){return ease(-.05,.09,t)*(1.-ease(.26,.60,t));}
// Where self k stands. They slide out of the player one beat apart, twice they strike, after the
// jump they unfold anew, in the end all of them walk back into one.
vec3 selfRoot(float k,out float on){
    float side=mod(k,2.)<.5?-1.:1.,far=step(1.5,k),q=k+1.;
    float first=tLive-.10-BEAT*k,again=tTwo-.30-BEAT*k,last=after-.62-BEAT*k,open;
    if(tTwo<.10){open=outCubic(ramp(0.,.50,first));on=ramp(0.,.20,first)*(1.-ramp(.02,.10,tTwo));}
    else if(after<=0.){open=outCubic(ramp(0.,.50,again));on=ramp(0.,.20,again)*(1.-ramp(.04+.05*k,.28+.05*k,tEnd));}
    else{open=outCubic(ramp(0.,.55,last))*(1.-ease(.04+.05*k,.42+.05*k,tOut));on=ramp(0.,.20,last)*(1.-ramp(.34+.05*k,.48+.05*k,tOut));}
    vec3 off=vec3(side*mix(1.36,2.52,far),0.,mix(.20,.92,far));
    if(Info.z>=4.)off=anchor(k);
    off.y+=.07+.045*sin(vmT*1.5+k*1.7);
    float go=lunge(tOne-.12-BEAT*q)+lunge(tOne-.74-BEAT*q);
    off.z+=1.45*go;
    off.x*=1.-.16*go;
    return rootAt(0.)*vec3(1.,0.,1.)+off*open;
}
// The cut flies as an arc. striker 0 is the player, 1 to 4 the selves; two rounds.
float cueOf(float r,float c){return (r<.5?.12:.74)+BEAT*c;}
float tiltOf(float r,float c){return (r<.5?-.16:1.25)+(c<.5?0.:(mod(c,2.)<.5?1.:-1.)*(c<2.5?.62:1.18));}
vec3 preyOf(float c){return goal+vec3(0.,1.10,0.);}
void cutFrame(float r,float c,float t,out vec3 ctr,out vec3 u,out vec3 dir,out float s,out float R){
    float on;
    vec3 from=(c<.5?rootAt(0.):selfRoot(c-1.,on)+vec3(0.,rootAt(0.).y,0.))+vec3(0.,.42,.55),to=preyOf(c);
    dir=normalize(to-from);
    vec3 x=normalize(cross(vec3(0.,1.,0.),dir)),y=cross(dir,x);
    float a=tiltOf(r,c);
    u=x*cos(a)+y*sin(a);
    s=outCubic(ramp(0.,.30,t));
    ctr=mix(from,to,s)+dir*(.9*ramp(.24,.62,t));
    R=mix(.75,1.70,s);
}
// The wheel stands on the horizon behind the prey and turns to everybody who looks at it, as a
// rainbow does. Half of it is in the sky, the other half is its image in the water.
void wheelFrame(out vec3 C,out vec3 X,out vec3 W){
    vec2 v=goal.xz-eye.xz;
    float l=length(v);
    v=l>.6?v/l:vec2(0.,1.);
    W=vec3(v.x,0.,v.y);
    X=vec3(-v.y,0.,v.x);
    C=vec3(goal.x,0.,goal.z)+W*1.45;
}
vec3 riteLamp(vec3 p,vec3 n){
    vec3 l=goal+vec3(0.,1.9,1.2)-p;
    float sun=max(0.,dot(normalize(l),n)*.75+.25)*smoothstep(.05,.45,tEnd)*(1.-leaving())/(1.+dot(l,l)*.012);
    // The mirror throws the dusk back from below.
    return vec3(1.,.90,.80)*.26*max(0.,.4-.6*n.z)*smoothstep(.1,.5,tLive)*(1.-leaving())+vec3(.95,.62,.52)*.22*max(0.,-n.y*.7+.3)*smoothstep(.1,.7,tLive)*(1.-leaving())+vec3(1.,.80,.62)*sun*1.3;
}
// Limbs become glass. On the move the grains draw out into a stream along the way.
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    float jump=bump(.09,.34,tTwo)*step(.09,tTwo)*step(tTwo,.34),rush=ramp(.58,.66,hold)*(1.-ramp(.84,.90,hold));
    vec3 n=normalize(h.xyz-.5+.0001);
    pos+=n*(.55*jump*h.x+.34*rush*h.y)+qrot(q,away)*k*.010*(1.+sin(vmT*2.+h.x*TAU));
    fill=mix(fill,.97,k)*(1.-.55*max(jump,rush)*(.5+.5*h.z));
    heat=max(jump,rush);
}
#ifdef VM_FLAKE
vec4 hs;
// 1 while a grain is drawn as its image in the water, and the mirror it is looked for in.
float flip,poolR;
vec2 poolC;
vec3 seenFrom(){return flip>.5?vec3(eye.x,-eye.y,eye.z):eye;}
bool toImage(inout vec3 p,inout vec3 along,inout float size){
    if(p.y<.02||eye.y<.35)return false;
    if(length(mix(eye.xz,p.xz,eye.y/(eye.y+p.y))-poolC)>poolR*.985)return false;
    // Small waves carry the image sideways, the more the higher the thing stands.
    p.x+=.014*min(p.y,3.)*sin(p.y*6.5-vmT*3.1+p.x*.8);
    float s=eye.y/(eye.y+p.y),rise=min(eye.y*.5,.05+.6*size*s+.6*abs(along.y)*s),t=(eye.y-rise)/(eye.y+p.y);
    p=eye+(vec3(p.x,-p.y,p.z)-eye)*t;
    along=vec3(along.x,-along.y,along.z)*t;
    size*=t;
    return true;
}
// Film colours in display values: rose, champagne, aqua, lilac, pale gold.
vec3 filmInk(float x){
    x=fract(x)*5.;
    float f=fract(x);
    f=f*f*(3.-2.*f);
    vec3 a=vec3(.96,.56,.62),b=vec3(1.,.86,.72),c=vec3(.36,.80,.84),d=vec3(.62,.58,.94),e=vec3(1.,.74,.44);
    return x<1.?mix(a,b,f):x<2.?mix(b,c,f):x<3.?mix(c,d,f):x<4.?mix(d,e,f):mix(e,a,f);
}
// tone 0 slate, .35 mauve, .7 full film colour, 1 pearl.
vec3 mirrorInk(float tone,float hue){
    vec3 slate=vec3(.070,.090,.160),mauve=vec3(.30,.29,.43),pearl=vec3(1.,.965,.92),f=filmInk(hue);
    tone=clamp(tone,0.,1.);
    return tone<.35?mix(slate,mix(mauve,f*.62,.55),tone/.35):tone<.70?mix(mix(mauve,f*.62,.55),f,(tone-.35)/.35):mix(f,pearl,(tone-.70)/.30);
}
// One splinter. `along` is half its length. alive: how directly it throws the light at the eye.
void splinter(vec3 p,float size,vec3 along,float tone,float hue,float alive,vec2 dg){
    float g=glint(hs.w,.55,.30),hot=sat(alive);
    vec3 ink=mirrorInk(tone+(hs.y-.5)*.13+.28*hot,hue+(hs.z-.5)*.08);
    ink=mix(ink,vec3(1.,.98,.95),g*.85);
    size*=1.+.5*g;
    float power=1.+hot*hot+2.*g;
    if(flip>.5){
        if(skipMirror()||!toImage(p,along,size))return;
        ink=mix(ink*.80,vec3(.30,.24,.30),.22);
        power=1.+.4*hot*hot;
    }
    flake(p,size,.92,along,ink,power,fract(hue),dg);
}
// Light that sweeps over a set of turning mirrors: narrow, bright, twice per turn.
float sweep(float a,float sharp){return pow(.5+.5*cos(a),sharp);}
// A surface is paved with rhombi. Neighbouring columns are shifted by half a grain, so that they
// close up like scales. x and y run over 0..1; a grain is 1/cols wide and 1/rows long.
void pave(float e,float cols,float rows,out float x,out float y){
    float c=floor(e/rows);
    x=(c+.5)/cols;
    y=(e-rows*c+(mod(c,2.)<.5?.25:.75))/rows;
}
// A blade with two facets that meet in a ridge: kite-shaped, `L` long and `w` wide to each side.
// o: place across and outwards, d: direction, side: which facet, rim: 0 ridge, 1 edge.
void bladeCell(float e,float rows,float cols,float w,float L,out vec2 o,out vec2 d,out float size,out float len,out float side,out float rim,out float y){
    float x,belly=.34;
    pave(e,cols,rows,x,y);
    x=x*2.-1.;
    float wide=y<belly?mix(.34,1.,smoothstep(0.,belly,y)):pow((1.-y)/(1.-belly),.90),slope=y<belly?.66/belly:-1./(1.-belly);
    side=x<0.?-1.:1.;
    rim=abs(x);
    o=vec2(x*w*wide,y*L);
    d=normalize(vec2(x*w*slope,L));
    size=max(w*wide,.07*w)*2./cols;
    len=L/rows*.47;
}
// Tone of a facet under a light that travels round the wheel at angle `sun`.
float facetTone(float a,float side,float rim,float sun,out float lit){
    lit=.5+.5*cos(a+side*1.15-sun);
    lit*=lit;
    return .10+.66*lit+.30*smoothstep(.62,1.,rim)+.12*(1.-smoothstep(0.,.35,rim));
}
// Once round a limb of half extents h, q 0..1. The corners are taken off.
vec2 limbRing(float q,vec2 h,out vec2 n){
    float a=.5*h.x/(h.x+h.y),g=q<.5?1.:-1.;
    q=mod(q,.5);
    vec2 c;
    if(q<a){float x=q/a*2.-1.;n=vec2(x*x*x*.8,1.);c=vec2(x*h.x,h.y);}
    else{float z=1.-(q-a)/(.5-a)*2.;n=vec2(1.,z*z*z*.8);c=vec2(h.x,z*h.y);}
    vec2 u=abs(c)/h;
    c*=1.-.13*pow(min(u.x,u.y),4.);
    n*=g;
    return c*g;
}
// A self wears scales of mirror: dark glass where the form faces the eye, light where it turns
// away. A nimbus, a long cape that follows the shoulders a little late, no face.
void selfFlake(float i,vec2 dg){
    float k=floor(i/1280.),m=i-1280.*k,on,b=9.,hue=.02+.23*k,tone,alive=0.,size,len;
    if(m>=880.){m=floor((m-880.)*2.2);flip=1.;}
    hs=h14(1280.*k+m+3.);
    vec3 at=selfRoot(k,on);
    if(on<=0.)return;
    float row=max(336.,vmRow-7.2*(k+1.));
    if(tTwo>.10&&tTwo<.10+BEAT*(k+1.))row=vmRow;
    vec3 l,dir,p,old=score3(row,60.,32.),lift=vec3(at.x,old.y+at.y,at.z)-old,n;
    vec4 q;
    float struck=exp(-abs(tOne-.12-BEAT*(k+1.))*13.)+exp(-abs(tOne-.74-BEAT*(k+1.))*13.);
    if(m<640.){
        float e,S=24.,J=2.,x,y;
        vec3 c=vec3(0.,-3.,0.),h=vec3(1.62,3.,1.62);
        if(m<96.){e=m;S=32.;J=3.;c=vec3(0.,3.75,0.);h=vec3(3.35,3.75,3.35);}
        else if(m<256.){b=4.;e=m-96.;S=32.;J=5.;c=vec3(0.,6.,0.);h=vec3(3.6,6.,1.75);}
        else if(m<448.){e=m-256.;b=5.+floor(e/48.);e-=48.*(b-5.);if(b==5.||b==7.)c.y=-1.6;h.xz=vec2(1.42);}
        else{e=m-448.;b=floor(e/48.);e-=48.*b;}
        pave(e,S,J,x,y);
        float v=y*2.-1.;
        bool lower=b==1.||b==3.||b==6.||b==8.;
        float slim=b==4.?mix(.72,1.,smoothstep(-1.,.5,v)):b>8.5?1.-.16*v*v*v*v:lower?mix(.62,.92,y):1.;
        vec2 n2,ring=limbRing(x,h.xz*slim,n2);
        l=c+vec3(ring.x,v*h.y,ring.y);
        joint(row,b,p,q);
        p+=qrot(q,l*BODY_PIXEL)+lift;
        n=qrot(q,normalize(vec3(n2.x,b>8.5?.8*v*v*v:0.,n2.y)));
        float face=dot(n,normalize(seenFrom()-p));
        if(face<-.12)return;
        float rim=1.-abs(face);
        rim*=rim;
        // The light climbs the figure once in four beats.
        float high=b>8.5?1.8+.2*v:b==4.?1.1+.35*v:b>4.5?1.1+(lower?-.5:0.)+.2*v:(lower?.25:.65)+.2*v;
        float climb=sweep((high*1.1-vmT*1.55-k*.25)*TAU*.5,14.);
        size=4.*(h.x+h.z)*slim/S*BODY_PIXEL*.97;
        len=h.y/J*BODY_PIXEL*.94;
        tone=.12+.11*hs.w+.16*max(0.,n.y)+.80*rim+.34*climb+.25*struck;
        alive=.70*climb*(.35+.65*rim)+.6*struck*rim+.22*rim;
        hue+=.07*high+.10*rim+.03*hs.y;
        // Here and there a scale is missing, more of them towards the feet.
        float bare=b<3.5?.10+.50*((lower?.5:0.)+.5*(1.-y)):b==6.||b==8.?.12+.10*(1.-y):.07;
        if(hs.x<bare)return;
        dir=qrot(q,vec3(0.,1.,0.))*len;
    }else if(m<832.){
        float x,y,then;
        pave(m-640.,24.,8.,x,y);
        x=x*2.-1.;
        then=max(336.,row-floor(y*11.));
        joint(then,4.,p,q);
        vec3 r0=score3(then,60.,32.);
        // Folds run down from the collar and open towards the hem.
        float fold=cos(x*8.4+k*1.3+.8*sin(vmT*1.2+y*2.)),sway=sin(vmT*2.3-y*3.6+k*1.7+x*1.1),wide=mix(3.3,6.3,pow(y,.9));
        l=vec3(x*wide,11.7-18.6*y*(1.+.03*fold),-2.35-(.9+2.6*y)*y-(.25+.75*y)*fold*.8-1.9*y*sway*.55-abs(x)*-.9*(1.-y));
        p+=qrot(q,l*BODY_PIXEL)+vec3(at.x,r0.y+at.y,at.z)-r0;
        p.x+=.05*y*y*sin(vmT*1.7+k*2.);
        dir=qrot(q,normalize(vec3(x*.17,-1.,-.18-.25*y)))*(18.6/8.*.5*BODY_PIXEL*.98);
        size=2.*wide/24.*BODY_PIXEL*1.02;
        float lit=.5+.5*fold,edge2=smoothstep(.80,1.,abs(x));
        tone=.10+.62*lit*lit*(1.-.30*y)+.34*edge2+.42*exp(-y*13.)+.12*struck;
        alive=.42*lit*lit*sweep(y*3.4-vmT*2.6+k*1.6,5.)+.30*edge2+.4*exp(-y*13.)+.3*struck;
        hue+=.05+y*.17+.03*x;
        // The hem comes apart into single splinters.
        float worn=smoothstep(.58,1.05,y);
        if(hs.x<worn*.80)return;
        p+=(hs.yzw-.5)*vec3(.16,.10,.16)*worn;
        size*=1.-.45*worn;
    }else{
        float e=m-832.,a=(e+.5)*TAU/48.+vmT*.30*(mod(k,2.)*2.-1.),bead=step(mod(e,6.),.5);
        vec3 r3=vec3(cos(a),sin(a),0.);
        joint(row,9.,p,q);
        l=vec3(0.,4.4,-4.4)+r3*8.3;
        p+=qrot(q,l*BODY_PIXEL)+lift;
        dir=qrot(q,vec3(-r3.y,r3.x,0.))*(TAU*8.3/48.*.5*BODY_PIXEL)*(1.-bead);
        size=.019+.016*bead;
        tone=.78+.2*bead;
        alive=.30+.70*sweep(a*2.-vmT*2.4,8.)+.5*struck;
        hue+=a*.08;
    }
    // Arriving and leaving, a scale is drawn out along the way it takes.
    float loose=1.-on;
    p+=(vec3(rootAt(0.).x,p.y,rootAt(0.).z)-p)*loose*loose*(.4+.6*hs.x)+(hs.xyz-.5)*loose*.7;
    dir=mix(dir,vec3((rootAt(0.).x-at.x)*.05+.02,0.,0.),loose);
    if(length(p-eye)<.6)return;
    splinter(p,size*(1.-.6*loose),dir,tone,hue,alive,dg);
}
// The half wheel that rises behind the player's shoulders: eleven blades under an arc of
// ninety-six marks, of which one passes with every beat, and four stones, one for each self.
// A stone lights when its self strikes. The other half is in the water.
void dialFlake(float i,vec2 dg){
    float on=ramp(.05,.60,tLive)*(1.-leaving())*(1.-ramp(.04,.10,tTwo)*(1.-ramp(.22,.60,tTwo)))*(1.-ramp(.02,.20,tEnd)*(1.-ramp(.62,1.15,after)));
    if(on<=0.||ownEyes())return;
    if(i>=1344.){i=floor((i-1344.)*2.75);flip=1.;hs=h14(i+5123.);}
    vec3 c;
    vec4 q;
    joint(max(336.,vmRow-3.),4.,c,q);
    vec3 Z=normalize(qrot(q,vec3(0.,0.,-1.))*vec3(1.,.35,1.)+vec3(0.,.05,-.9)),X=normalize(cross(vec3(0.,1.,0.),Z)),Y=cross(Z,X);
    c+=vec3(0.,.56,0.)+Z*.36;
    float beat=tock(vmT/BEAT),r,a,len,size,tone,hue,alive,grow=outBack(on),sun=vmT*1.5,fan=outCubic(ramp(0.,.9,on));
    vec2 d;
    if(i<528.){
        float j=floor(i/48.),e=i-48.*j,odd=mod(j,2.),side,rim,y,lit;
        vec2 o;
        bladeCell(e,4.,12.,mix(.150,.112,odd),mix(.40,.62,1.-odd)*(1.+.22*step(4.5,j)*step(j,5.5))*grow,o,d,size,len,side,rim,y);
        float base=PI*.5+(j-5.)*PI*.0835*fan;
        r=1.10+o.y;
        a=base+o.x/r;
        tone=facetTone(base*2.,side,rim,sun,lit)*(.55+.45*y)*(side*cos(base)>0.?1.:.55);
        alive=lit*(.30+.70*rim)*.9;
        hue=.02+j*.085+y*.40;
        c+=Z*(.035*odd);
    }else if(i<1008.){
        float m=i-528.,j=floor(m/5.),e=m-5.*j,big=step(mod(j,8.),.5),w=mod(j+.5+beat,96.);
        a=w*PI/96.;
        if(e<3.){r=1.000+.030*e;a+=(mod(e,2.)-.5)*PI/96.*.5;d=vec2(1.,0.);len=PI*r/96.*.56;size=e<.5?.021:e<1.5?.019:.014;tone=e<.5?.92:e<1.5?.42:.70;}
        else{r=.955-.026*big-.020*(e-3.);d=vec2(0.,1.);len=mix(.012,.036,big);size=mix(.0085,.0180,big);tone=mix(.45,.96,big);}
        size*=smoothstep(0.,4.,w)*smoothstep(0.,4.,96.-w);
        alive=.12+.80*sweep(a*2.-sun,5.);
        hue=.18+a*.45;
    }else if(i<1200.){
        float m=i-1008.,n=floor(m/48.),e=m-48.*n,lit=exp(-abs(tOne-.12-BEAT*(n+1.))*7.)+exp(-abs(tOne-.74-BEAT*(n+1.))*7.);
        float b=PI*(n<.5?.334:n<1.5?.666:n<2.5?.05:.95);
        // A stone in a pointed frame: 16 grains of body, 32 around it.
        vec2 o,g=vec2(0.);
        if(e<16.){
            float x=mod(e,4.)-1.5,y=floor(e/4.)-1.5;
            o=vec2(x-y,x+y)*.0235;
            tone=.44+.14*(x+y)*.5+.30*step(0.,x);
            size=.0245;
        }else{
            float s=(e-15.5)/32.*4.,f=fract(s),w=floor(s);
            vec2 p0=w<1.?vec2(0.,1.):w<2.?vec2(1.,0.):w<3.?vec2(0.,-1.):vec2(-1.,0.),p1=vec2(p0.y,-p0.x);
            o=mix(p0,p1,f)*vec2(.115,.150);
            g=normalize((p1-p0)*vec2(.115,.150))*.017;
            size=.0115;
            tone=.92;
        }
        vec2 at=vec2(cos(b),sin(b))*1.045*grow+o*(1.+.35*lit);
        splinter(c+X*at.x+Y*at.y-Z*.03,size*on*(1.+.35*lit),X*g.x+Y*g.y,tone+.3*lit,.02+.23*n+.05*o.y,.25+.75*lit,dg);
        return;
    }else{
        float m=i-1200.,n=floor(m/6.),e=(m-6.*n+.5)/6.,big=step(mod(n,2.),.5);
        a=PI*.5+(n-11.5)*PI*.0385;
        float L=(.10+.20*big)*(.86+.14*sin(vmT*1.7+n));
        r=1.62+.10*big+L*e;
        d=vec2(0.,1.);
        len=L*.095;
        size=(.0100+.0085*big)*(1.-.75*e);
        tone=.92-.45*e;
        alive=(1.-e)*.75*sweep(a*2.-sun,5.);
        hue=.18+a*.45+e*.4;
    }
    vec3 R3=X*cos(a)+Y*sin(a),T3=Y*cos(a)-X*sin(a);
    splinter(c+R3*r*(.35+.65*grow),size*on,(T3*d.x+R3*d.y)*len*on,tone,hue,alive,dg);
}
// What still connects them: two threads wound round each other from heart to heart, and a pulse
// that runs out to the self whose turn it is.
void threadFlake(float i,vec2 dg){
    float k=floor(i/128.),n=i-128.*k,strand=mod(n,2.),e=(floor(n*.5)+hs.y)/64.,on;
    vec3 a=heartAt(),b=selfRoot(k,on);
    if(on<=0.05)return;
    b.y+=a.y;
    vec3 p=mix(a,b,e);
    float sag=sin(PI*e),w=e*15.-vmT*2.4+strand*PI;
    p+=vec3(0.,(.20*sin(vmT*1.1+k)-.12)*sag,.16*sag*cos(vmT*.9+k*2.));
    p+=vec3(0.,cos(w),sin(w))*.055*sag;
    float bead=step(mod(n,16.),.5),run=comet(e-vmT*1.05+k*.25,7.);
    splinter(p,(.0095+.016*bead+.012*run)*on,(b-a)*.0075*(1.-bead),.50+.34*bead+.3*run,.02+.23*k+e*.3,run*.9+.3*bead,dg);
}
void cutFlake(float i,vec2 dg){
    float r=floor(i/2560.),c=floor((i-2560.*r)/512.),m=i-2560.*r-512.*c,t=tOne-cueOf(r,c);
    if(t<0.||t>.66)return;
    // Two earlier exposures of the same arc stay behind it.
    float ghost=hs.w<.72?0.:hs.w<.88?1.:2.,late=t-.055*ghost;
    if(late<0.)return;
    vec3 ctr,u,dir;
    float s,R;
    cutFrame(r,c,late,ctr,u,dir,s,R);
    float a=(m+hs.y)/256.-1.,ang=a*1.30,body=pow(max(0.,1.-a*a),.9),w=pow(hs.x,1.5);
    float gone=ramp(.30,.62,t+.10*hs.z-.02);
    vec3 out3=u*sin(ang)+dir*cos(ang)*.75;
    vec3 p=ctr+u*sin(ang)*R+dir*(cos(ang)-1.)*R*.72-out3*w*.60*body*(.5+.5*s);
    vec3 along=normalize(u*cos(ang)-dir*sin(ang)*.72-out3*.34*w)*mix(.19,.085,w)*(.55+.9*hs.z)*(.30+.70*body);
    p+=gone*gone*(out3*.7*hs.y+(hs.zxy-.5)*.9);
    float size=mix(.036,.0135,w)*(.35+.65*body)*(1.-gone)*(1.-.30*ghost),edge2=exp(-w*8.);
    splinter(p,size,along*(1.-.6*gone),mix(.70-.60*w,.98,edge2)-.20*ghost,.02+.23*(c-1.)+w*.60+a*.08,edge2*(1.-.45*ghost)*exp(-t*2.6)+.30*sweep(a*5.-t*20.,8.),dg);
}
// The body that was left behind hangs in the air as a curtain of upright splinters, drifts to the
// prey and closes round it: an aurora of mirrors, brightest at its hem.
void curtainFlake(float i,vec2 dg){
    float t=tTwo-.10;
    if(t<0.||t>1.90)return;
    if(i>=2304.){i=2.*(i-2304.);flip=1.;mirrorPool(1.,poolC,poolR);}
    hs=h14(i*1.3+77.);
    float c=floor(i/16.),e=(i-16.*c+hs.y)/16.,u=(c+.5)/144.,s=wreckWay(),ring=u*TAU;
    vec4 g=h14(c*3.7+11.);
    vec3 from=wreckAt(),centre=mix(vec3(from.x,0.,from.z),goal,s);
    float life=1.-ramp(1.42,1.86,t+.16*g.w),birth=outCubic(ramp(0.,.16+.24*g.x,t));
    float spin=ring+2.1*t+.35*sin(t*2.),wave=.17*sin(3.*ring+vmT*1.3)+.08*sin(7.*ring-vmT*2.1);
    float r=mix(.42+.9*bump(.02,.62,t),2.35,s)*(1.+wave),tall=mix(1.75,mix(1.05,2.75,.5+.5*sin(5.*ring-vmT*1.1+g.y*1.5)),s);
    float up=pow(e,1.18);
    vec3 p=centre+vec3(cos(spin)*r,.10+.14*(.5+.5*sin(4.*ring+vmT*1.9))+tall*up,sin(spin)*r);
    p.xz+=vec2(cos(spin),sin(spin))*.16*sin(up*3.+vmT*1.6+ring*2.)*up;
    vec3 was=from+vec3((g.x-.5)*.56,(e-.40)*1.86,(g.z-.5)*.30);
    p=mix(was,p,birth);
    // Two lamps go round the curtain; a splinter shows its colour when one of them meets it.
    float lamp=max(sweep(ring-vmT*1.9,5.),sweep(ring*2.+vmT*1.2,9.)*.8),hem=exp(-e*5.5);
    float tone=.16+.20*g.y+.58*lamp*(1.-.55*e)+.62*hem;
    if(hs.w<.65*e*e)return;
    splinter(p,(.0125+.0125*g.w)*(1.-.45*e)*life*(.45+.55*birth)*(1.+.25*s),vec3(.012*sin(ring*3.),1.,0.)*(.075+.075*hs.z)*life*(.5+.5*birth),tone,.40+e*.62+ring*.16+vmT*.04,.85*lamp*(1.-e)+.55*hem,dg);
}
// The wheel: three crowns of blades, thirteen, seventeen and twenty-five, opened like a fan from
// one upright ray. They sink into the water on one side and rise from it on the other.
void wheelFlake(float i,vec2 dg){
    if(i>=5184.){i-=5184.;flip=1.;}
    hs=h14(i*1.3+7.);
    vec3 C,X,W,P=pointAt();
    wheelFrame(C,X,W);
    float u=ramp(.57,.885,hold),fall=u*u*u,a,r,size,len,tone,alive,hue,deep=0.,open;
    vec2 d;
    if(i<4536.){
        float layer=i<832.?0.:i<2736.?1.:2.,m=i-(layer<.5?0.:layer<1.5?832.:2736.);
        float per=layer<.5?64.:layer<1.5?112.:72.,N=layer<.5?13.:layer<1.5?17.:25.,cols=layer<.5?8.:layer<1.5?14.:12.;
        float j=floor(m/per),e=m-per*j,odd=mod(j,2.),side,rim,y,lit,pitch=PI/(N-1.),turn3=layer==1.?-1.:1.;
        open=outCubic(ramp(.05+.10*layer,.36+.10*layer,hold));
        float L=(layer<.5?2.35:layer<1.5?3.45:4.30)*mix(1.,.74,odd),w=layer<.5?.33:layer<1.5?.55:.63;
        vec2 o;
        bladeCell(e,per/cols,cols,w,L*(.35+.65*open),o,d,size,len,side,rim,y);
        float base=mod((j+.5)*pitch+turn3*(.045*vmT+pitch*.25*tock(hold/BEAT)),N*pitch)-pitch*.5;
        base=PI*.5+(base-PI*.5)*open;
        r=(layer<.5?1.02:layer<1.5?2.75:5.30)+o.y;
        a=base+o.x/max(.6,r);
        tone=facetTone(base*2.+layer*1.3,side,rim,vmT*2.1,lit)*(.50+.50*smoothstep(0.,.55,y));
        alive=lit*(.25+.75*rim)*(.35+.65*y);
        hue=.06+layer*.30+y*.36+base*.24-vmT*.05;
        deep=layer*.24+.10*odd;
    }else{
        float m=i-4536.;
        open=outCubic(ramp(.20,.55,hold));
        if(m<96.){
            // The sun itself, a disc of close-set stones.
            r=1.02*sqrt((m+.5)/96.);a=mod(m*2.39996,PI);d=vec2(0.);len=0.;size=.088;tone=.98-.22*r;alive=.75-.4*r;hue=.80;
        }else if(m<432.){
            float e=m-96.,arc=step(168.,e),n=floor(mod(e,168.)/2.),row=mod(e,2.),bead=row*step(mod(n,7.),.5);
            a=(n+.5)*PI/84.;
            r=mix(2.80,5.36,arc)+row*mix(.085,.12,arc);
            d=vec2(1.,0.);
            len=bead>.5?0.:r*PI/84.*.46;
            size=mix(.026,.036,arc)*(1.-.35*row)*(1.+1.5*bead);
            tone=mix(.94,.50,row)+.4*bead;
            alive=.25+.7*sweep(a*2.-vmT*2.1,5.);
            hue=.75+a*.2;
            deep=-.10;
        }else{
            float e=m-432.,n=floor(e/2.),row=mod(e,2.),big=step(mod(n,9.),.5);
            a=(n+.5)*PI/108.;
            r=9.85+.26*row+.16*big;
            d=vec2(0.,1.);
            len=mix(.060,.17,big)*(1.-.4*row);
            size=mix(.026,.046,big)*(1.-.35*row);
            tone=mix(.62,.95,big);
            alive=.2+.7*sweep(a*2.-vmT*2.1,5.);
            hue=.35+a*.24;
            deep=.5;
        }
        a=PI*.5+(a-PI*.5)*open;
        size*=open;
    }
    if(open<=0.)return;
    a+=1.7*fall*(1.-.08*r);
    vec3 R3=X*cos(a)+vec3(0.,1.,0.)*sin(a),T3=vec3(0.,1.,0.)*cos(a)-X*sin(a),p=C+R3*r+W*deep,along=(T3*d.x+R3*d.y)*len;
    if(p.y<-.03&&u<=0.)return;
    alive=alive*.85+.5*exp(-abs(hold-.36)*8.)*step(.5,tone)+.5*u;
    if(u>0.){
        vec3 way=P-p;
        p+=way*fall;
        along=mix(along,normalize(way+.0001)*(len+.06+.85*u*u*(1.-fall)),ease(.05,.55,u));
        size*=1.-.45*fall;
        if(p.y<0.)return;
    }
    splinter(p,size,along,tone,hue,alive,dg);
}
// The strike is a strobe picture: four exposures of the same burst, one beat apart, each wider
// than the last. They stand still for a moment, then their splinters come loose and fall.
void burstFlake(float i,vec2 dg){
    float b=ruin();
    if(i>=6912.){i=2.*(i-6912.);flip=1.;}
    hs=h14(i*1.7+31.);
    float n=floor(i/1728.),m=i-1728.*n,j=floor(m/18.),e=m-18.*j,t=b-BEAT*n;
    if(t<=0.||n>3.5)return;
    vec4 g=h14(j*2.3+n*97.);
    float life=1.05+.75*hs.z-.12*n;
    if(t>life)return;
    float big=step(mod(j+2.*n,8.),.5),minor=step(mod(j,2.),.5),side,rim,y,lit,size,len;
    float L=(1.35+.62*n)*(.55+.30*minor+.75*big+.30*g.y),r0=.45+1.95*n+.35*g.z,w=(.060+.035*n)*(1.+.7*big);
    vec2 o,d;
    bladeCell(e,3.,6.,w,L,o,d,size,len,side,rim,y);
    float a=(j+.5*mod(n,2.))*TAU/96.+.030*(g.x-.5),loose=max(0.,t-.14-.16*hs.x),r=r0+o.y+.9*(1.-exp(-t*7.));
    a+=o.x/max(.5,r);
    vec3 C,X,W;
    wheelFrame(C,X,W);
    vec3 R3=X*cos(a)+vec3(0.,1.,0.)*sin(a),T3=vec3(0.,1.,0.)*cos(a)-X*sin(a);
    vec3 p=pointAt()+R3*r+W*((g.w-.5)*1.1*r);
    float spin=loose*(5.+7.*hs.x)+hs.y*TAU;
    p+=R3*loose*(1.1+1.2*hs.y)+vec3(sin(spin)*.10,-1.9*loose*loose*(.5+hs.z),cos(spin)*.10)*step(.0001,loose);
    vec3 along=(T3*d.x+R3*d.y)*len;
    along=mix(along,vec3(cos(spin),sin(spin*1.3),sin(spin))*len*.55,sat(loose*4.));
    float flash=sweep(spin*2.,12.)*sat(loose*4.),tone=facetTone(a*3.,side,rim,n*1.7,lit);
    if(p.y<.03&&flip<.5){p.y=.03;along.y=0.;}
    splinter(p,size*(1.-pow(t/life,3.))*(1.-.35*sat(loose*3.)),along,mix(tone+.55*exp(-t*7.),.26+.6*flash,sat(loose*3.)),.10+.24*n+y*.4+a*.12,exp(-t*5.)*(.4+.6*rim)+flash,dg);
}
// The last way in: every splinter on the field runs to the same point. Then long rays.
void rushFlake(float i,vec2 dg){
    float b=ruin();
    vec3 P=pointAt();
    if(b>0.){
        if(i>=2048.)return;
        float n=floor(i/16.),e=(i-16.*n+.5)/16.,a=n*TAU/128.+.024*sin(n*7.),big=step(mod(n,8.),.5),minor=step(mod(n,4.),.5);
        float L=(2.2+2.2*minor+5.2*big+1.6*h11(n*1.7))*(1.-exp(-b*10.)),off=.3+2.4*(1.-exp(-b*3.4)),gone=ramp(.16,.56,b+.12*e);
        if(gone>=1.)return;
        vec3 C,X,W;
        wheelFrame(C,X,W);
        vec3 d=X*cos(a)+vec3(0.,1.,0.)*sin(a),p=P+d*(off+L*e)-W*.4;
        if(p.y<.04)return;
        splinter(p,(.034-.024*e)*(.55+.6*big+.2*minor)*(1.-gone),d*L*.036,.96-.45*e,n*.055+e*.35,(1.-.6*e)*exp(-b*3.4),dg);
        return;
    }
    float t=hold-.48-.14*hs.x;
    if(t<=0.||i>=3072.)return;
    vec4 g=h14(i*1.9+71.);
    float u=min(1.,t/(.885-.48-.14*hs.x));
    if(u>=1.)return;
    float a=g.x*TAU,r0=5.+8.*g.y,s=u*u*u;
    vec3 from=vec3(goal.x+cos(a)*r0,.1+5.5*g.z*g.z,goal.z-1.+sin(a)*r0),way=P-from;
    vec3 side=normalize(cross(way,vec3(0.,1.,0.)));
    vec3 p=from+way*s+side*sin(PI*s)*1.5*(g.w-.5);
    if(length(p-eye)<1.6)return;
    splinter(p,(.012+.016*hs.z*hs.z)*smoothstep(0.,.25,u)*(1.-.4*s),normalize(way)*(.05+.80*u*u*(1.-s)),.45+.35*u,g.x+u*.3,.2+.6*u*step(.5,g.w),dg);
}
// Rings on the water. Their radii grow with the square root of their number, as the rings
// between a lens and a glass plate do; the last two are the rim of the mirror.
void ringFlake(float i,vec2 dg){
    float n=floor(i/128.),j=i-128.*n,b=ruin(),r,on,alive,tone,size,a=(j+hs.x*.6)*TAU/128.;
    vec2 c=poolC;
    if(n>5.5){
        r=poolR*(n<6.5?1.:.955);
        on=smoothstep(.2,1.2,poolR);
        a+=(n<6.5?1.:-1.)*.10*vmT;
        size=mix(.030,.015,n-6.)*(.5+.7*hs.z);
        tone=.62+.3*hs.y;
        alive=.15+.75*sweep(a*2.-vmT*1.3+n,7.);
    }else if(b>0.&&b<1.7){
        c=pointAt().xz;
        r=2.1*sqrt(n+.45)*(1.-exp(-b*3.4))+.35*b;
        on=ramp(0.,.06,b)*(1.-ramp(.9,1.65,b+.03*n));
        size=.026;
        tone=.70;
        alive=exp(-b*2.4)+.5*sweep(a*3.-vmT*2.+n,10.);
    }else{
        // One ring leaves the player's feet with every fourth beat.
        float life=fract(vmT/(BEAT*24.)+n/6.);
        r=mix(.35,min(3.2,poolR*.93),sqrt(life));
        on=smoothstep(0.,.12,life)*(1.-life)*smoothstep(.1,.6,tLive)*(1.-leaving())*step(rootAt(0.).y,1.1)*(1.-ramp(.02,.3,tEnd)*(1.-ramp(1.6,1.9,b)));
        c=rootAt(0.).xz;
        size=.0135;
        tone=.55;
        alive=.65*sweep(a*2.-vmT*1.9+n,9.);
    }
    if(on<=0.||hs.w>.86)return;
    vec3 p=vec3(c.x+cos(a)*r,.052,c.y+sin(a)*r);
    float len=r*TAU/128.*(.30+.45*hs.y);
    if(length(p-eye)<.9)return;
    splinter(p,size*on,vec3(-sin(a),0.,cos(a))*len*on,tone,n*.2+a*.10,alive,dg);
}
// Splinters that rise from the water, seen only when they turn into the light. After the strike
// what is left comes down as rain.
void moteFlake(float i,vec2 dg){
    if(i>=1408.){i-=1408.;flip=1.;}
    hs=h14(i*1.1+501.);
    vec4 g=h14(i*1.7+913.);
    float b=ruin(),turn3=vmT*(1.5+3.*g.w)+hs.x*TAU,flash=sweep(turn3,14.);
    vec3 dir=normalize(vec3(cos(turn3*.7),1.3+sin(turn3*.9)*.5,sin(turn3*.7))),p;
    if(b>0.){
        float t=b-.25-.9*hs.x;
        if(t<=0.||t>1.9)return;
        float u=t/1.9;
        p=vec3(goal.x+(g.x-.5)*17.,.06+6.8*(1.-u*u*.6-u*.4)*(.30+.70*g.z),goal.z+(g.y-.62)*18.)+vec3(sin(turn3),0.,cos(turn3))*.14;
        splinter(p,(.011+.018*hs.y*hs.y)*sin(PI*sqrt(u)),dir*(.035+.055*hs.z),.28+.5*flash,g.x*2.+.1*t,flash,dg);
        return;
    }
    if(i>190.||tEnd>.45)return;
    float life=fract(g.x+vmT*(.10+.12*g.y)),a=g.z*TAU,on=smoothstep(.1,.6,tLive-.3*hs.w)*(1.-leaving())*(1.-ramp(.2,.45,tEnd))*sin(PI*life);
    p=vec3(poolC.x,.05+2.7*life*(.35+.65*g.w),poolC.y)+vec3(cos(a),0.,sin(a))*poolR*(.25+.72*sqrt(hs.z));
    p.xz+=.12*vec2(sin(vmT+g.x*9.),cos(vmT*.8+g.y*9.));
    if(length(p-eye)<.9||length(p.xz-rootAt(0.).xz)<.55)return;
    splinter(p,(.0075+.012*hs.y*hs.y)*on,dir*(.020+.040*hs.z),.26+.5*flash,g.x*2.,flash*.9,dg);
}
void preyFlake(float i,vec2 dg){
    float id=markIndex,b=ruin();
    vec3 body=mark3+vec3(0.,1.10,0.);
    if(i<1280.){
        // Ten cuts. A line opens from its middle, stands for a moment and falls into splinters.
        float r=floor(i/640.),c=floor((i-640.*r)/128.),m=i-640.*r-128.*c,t=tOne-cueOf(r,c)-.20-.012*id;
        if(t<=0.||t>.60)return;
        float a=(m+hs.y)/64.-1.,tilt=tiltOf(r,c),open=1.-exp(-t*34.),gone=ramp(.10,.55,t+.12*hs.z);
        vec3 u=vec3(cos(tilt),sin(tilt),0.),n=vec3(-u.y,u.x,0.);
        float L=1.35*open,w=(hs.x-.5)*.10*(1.-a*a);
        vec3 p=body+u*a*L+n*(w+gone*gone*(hs.z-.5)*2.2)+vec3(0.,0.,-.32-.2*hs.w)-vec3(0.,.7*gone*gone*hs.w,0.);
        splinter(p,(.030*(1.-a*a)+.007)*(1.-gone)*(1.-4.8*abs(w)),u*.10*(1.-.6*gone)*(1.1-abs(a)*.5),.95-5.*abs(w),.02+.23*(c-1.)+a*.2+w*4.,exp(-t*7.)+.2,dg);
        return;
    }
    if(i<1664.){
        // The blindfold: a slow band of mirrors before the eyes.
        float m=i-1280.,row=mod(m,3.),t=tTwo-.62-.05*id,on=ramp(0.,.22,t)*(1.-ramp(.42,.60,tEnd));
        if(on<=0.)return;
        float a=(m+hs.x)*TAU/384.+vmT*2.6,flash=sweep(a-1.6+hs.y*.6,10.),tail=step(.90,hs.w);
        vec3 p=mark3+vec3(cos(a)*(.43+.04*row*hs.z),1.70+.075*(row-1.)+.02*sin(a*3.+vmT*4.)-.30*tail*hs.z,sin(a)*(.43+.04*row*hs.z));
        splinter(p,(.017+.008*hs.y)*on,vec3(-sin(a),0.,cos(a))*(.030+.02*hs.z)*on,.30+.55*flash,.2*id+a*.12+row*.1,flash,dg);
        return;
    }
    if(i>=2048.||b>0.)return;
    // What the point takes with it.
    float t=hold-.50-.20*hs.x;
    if(tEnd<.45||t<=0.)return;
    float u=min(1.,t/(.885-.50-.20*hs.x)),s=u*u;
    if(u>=1.)return;
    vec3 from=mark3+vec3((hs.y-.5)*.6,.1+1.75*hs.z,(hs.w-.5)*.4),way=pointAt()-from;
    splinter(from+way*s,(.014+.012*hs.y)*ramp(0.,.1,t),normalize(way)*(.05+.30*u*(1.-s)),.60+.3*u,hs.w+.3*u,.3+.5*u,dg);
}
void riteFlake(float s,vec2 dg){
    hs=h14(s+3.);
    flip=0.;
    if(vmBatch==7.){
        // A stored crossing point recoils towards the final centre with the four selves.
        if(s>=384.||after>0.)return;
        float k=floor(s/64.),word=pointWord(k);
        if(word<.5)return;
        float a=s*TAU/64.+vmT*(1.+.18*k),b=ramp(.18+.12*hs.w,.9,hold);
        vec3 d=vec3(cos(a),.40*sin(3.*a),sin(a));
        vec3 start=unpackPoint(word)+vec3(0.,1.1,0.);
        vec3 p=mix(start,pointAt(),b*b)+(.24+.07*sin(7.*vmT+k))*(1.-b)*d;
        splinter(p,.020+.01*hs.z,(pointAt()-start)*(.038*b),.68,.25*k,.46+.38*sin(a),dg);
        return;
    }
    if(forTarget()){preyFlake(s,dg);return;}
    mirrorPool(0.,poolC,poolR);
    if(s<5120.){
        if(tEnd>.47&&after<.60)rushFlake(s,dg);
        else selfFlake(s,dg);
    }
    else if(s<6656.)dialFlake(s-5120.,dg);
    else if(s<7168.)threadFlake(s-6656.,dg);
    else if(s<17536.){
        s-=7168.;
        if(after>0.)burstFlake(s,dg);
        else if(tEnd>.03)wheelFlake(s,dg);
        else if(s<5120.)cutFlake(s,dg);
        else if(s<8576.)curtainFlake(s-5120.,dg);
    }
    else if(s<18560.){if(!dryView())ringFlake(s-17536.,dg);}
    else moteFlake(s-18560.,dg);
}
#endif
#ifdef VM_SHADE
// The mirrors. The fragment stage needs the place on the ground, turned so that the prey lies
// ahead, and the ray of the eye in the same frame.
void riteShade(float slot,vec2 dg){
    if(slot>1.5)return;
    vec2 c,v=goal.xz-eye.xz;
    float R;
    mirrorPool(1.-slot,c,R);
    if(R<.05)return;
    v=length(v)>.6?normalize(v):vec2(0.,1.);
    vec2 d=dg*(R*1.02+.05);
    vec3 p=vec3(c.x+d.x,.028+.004*slot,c.y+d.y),ray=p-eye;
    gl_Position=clipOf(p);
    float sun=step(0.,tEnd)*ramp(.03,.40,hold)*(1.-.8*ramp(.62,.89,hold))*(1.-step(.0001,after))+step(.0001,after)*exp(-ruin()*2.6)*1.5+.16*(1.-step(0.,tEnd));
    vQuad=vec4(d.x*v.y-d.y*v.x,dot(d,v),R,sun);
    vRGB=vec4(ray.x*v.y-ray.z*v.x,ray.y,dot(ray.xz,v),slot);
}
#endif
#ifdef VM_LIGHT
const vec3 GLOW_SUN=vec3(1.,.80,.60),GLOW_PEARL=vec3(1.,.95,.90),GLOW_ROSE=vec3(.95,.55,.58),GLOW_AQUA=vec3(.40,.80,.84);
void beam(vec3 a,vec3 b,float w,vec3 color,float power,float shape,vec2 dg){
    tube(a,b,w,color,power*clearOf(a,b,3.),shape,dg);
}
vec3 tintOf(float k){return k<.5?GLOW_ROSE:k<1.5?GLOW_AQUA:k<2.5?vec3(.62,.58,.94):GLOW_SUN;}
void riteLight(float s,vec2 dg){
    float b=ruin(),S=hold,up=step(.0001,tEnd),live3=smoothstep(.05,.5,tLive)*(1.-leaving()),on;
    if(vmBatch==7.){
        if(s<4.&&pointWord(s)>.5&&hold<.4)
            glow(unpackPoint(pointWord(s))+vec3(0.,1.1,0.),.7,GLOW_AQUA,.42+.20*sin(vmT*6.+s),3.,dg);
        return;
    }
    if(forTarget()){
        // A star where a cut lands.
        if(s<10.){
            float r=floor(s/5.),c=s-5.*r,t=tOne-cueOf(r,c)-.20-.012*markIndex;
            if(t>0.&&t<.4)glow(mark3+vec3(0.,1.1,-.7),.95,GLOW_PEARL,.75*exp(-t*13.),3.,dg);
        }
        return;
    }
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    float gone=ramp(.04,.10,tTwo)*(1.-ramp(.22,.5,tTwo));
    if(s<1.){if(!ownEyes())glow(behind(heartAt()+vec3(0.,.2,0.),1.),2.1,GLOW_SUN,live3*.22*(1.-gone)*(1.-ramp(.52,.62,S)*(1.-ramp(.60,1.,b))),0.,dg);return;}
    if(s<5.){
        float k=s-1.;
        vec3 p=selfRoot(k,on);
        glow(behind(p+vec3(0.,rootAt(0.).y+.35,0.),.7),1.35,tintOf(k),on*(.16+.35*(exp(-abs(tOne-.12-BEAT*(k+1.))*11.)+exp(-abs(tOne-.74-BEAT*(k+1.))*11.))),0.,dg);
        return;
    }
    if(s<7.){
        // Light along the shore of the mirrors.
        vec2 c;
        float R;
        mirrorPool(s-5.,c,R);
        if(R>.1)pool(vec3(c.x,.046,c.y),R/.88,s<6.?GLOW_SUN:GLOW_AQUA,.26*live3*smoothstep(.2,1.5,R),8.,dg);
        return;
    }
    s-=9.;
    if(s<0.)return;
    if(s<10.){
        // The cuts give light on their way.
        float r=floor(s/5.),c=s-5.*r,t=tOne-cueOf(r,c),q,R;
        if(t<0.||t>.5)return;
        vec3 ctr,u,dir;
        cutFrame(r,c,t,ctr,u,dir,q,R);
        beam(ctr-u*R*.95-dir*R*.4,ctr+u*R*.95-dir*R*.4,.42,c<.5?GLOW_PEARL:tintOf(c-1.),.26*wideShare()*2.*exp(-t*3.4),5.,dg);
        return;
    }
    s-=10.;
    vec3 C,X,W;
    wheelFrame(C,X,W);
    float sun=ramp(.03,.40,S)*up*(1.-ramp(.0,.55,b));
    if(s<3.){
        // The low sun at the hub, half of it below the water line.
        glow(C+W*.9+vec3(0.,.25,0.),s<1.?10.5:s<2.?5.2:2.0,s<1.?vec3(.62,.36,.34):s<2.?GLOW_SUN:GLOW_PEARL,sun*(s<1.?.60:s<2.?.70:.95)*(1.-.75*ramp(.60,.885,S)),0.,dg);
        return;
    }
    if(s<5.){
        // The water line, and the first upright ray the fan opens from.
        float w=ramp(.02,.30,S)*9.5*(1.-ramp(.60,.885,S));
        if(s<4.)beam(C-X*w+vec3(0.,.06,0.),C+X*w+vec3(0.,.06,0.),.07,GLOW_PEARL,sun*.9,5.,dg);
        else beam(C+vec3(0.,.1,0.),C+vec3(0.,.1+9.8*outCubic(ramp(.01,.16,S)),0.),.16,GLOW_PEARL,up*ramp(.01,.05,S)*(1.-ramp(.14,.40,S))*.9,5.,dg);
        return;
    }
    s-=5.;
    if(s<44.){
        // Stars on the points of the blades where the light passes.
        float outer=step(20.,s),a=outer>.5?(s-20.+.5)*PI/24.:(s+.5)*PI/20.,r=outer>.5?9.5:6.1,lite=pow(.5+.5*cos(a*4.-vmT*2.1),12.);
        if(S<.30||S>.62||up<.5)return;
        glow(C+X*cos(a)*r+vec3(0.,sin(a)*r,0.)-W*.3,(.45+.75*h.z*h.z),h.w<.5?GLOW_PEARL:h.w<.75?GLOW_SUN:GLOW_AQUA,lite*(.45+.5*h.z)*ramp(.30,.40,S)*(1.-ramp(.54,.62,S)),3.,dg);
        return;
    }
    s-=44.;
    if(s<4.){
        // The point: it gathers, then it is everywhere.
        vec3 P=pointAt();
        float in3=ramp(.60,.90,S)*(1.-step(.0001,b));
        if(up<.5)return;
        if(s<1.)glow(P,.6+1.8*in3,GLOW_PEARL,in3*in3*.95+step(.0001,b)*exp(-b*8.),3.,dg);
        else if(s<2.)glow(P,1.6+3.*step(.0001,b),GLOW_SUN,in3*in3*.8+step(.0001,b)*.9*exp(-b*6.),0.,dg);
        else if(s<3.)glow(P,5.5+9.*b,GLOW_SUN,step(.0001,b)*.75*exp(-b*5.),0.,dg);
        else beam(P-X*7.5,P+X*7.5,.09,GLOW_PEARL,in3*in3*.55+step(.0001,b)*exp(-b*9.),5.,dg);
        return;
    }
    s-=4.;
    if(s<7.){
        // Newton's rings, light between the lens and the plate.
        if(b<=0.)return;
        float r=2.1*sqrt(s+.45)*(1.-exp(-b*3.4))+.35*b;
        pool(pointAt()-vec3(0.,1.205,0.),r/.88,mod(s,3.)<.5?GLOW_SUN:mod(s,3.)<1.5?GLOW_ROSE:GLOW_AQUA,.40*(1.-ramp(.5,1.6,b))*(1.-.09*s),7.,dg);
        return;
    }
    s-=7.;
    if(s<90.){
        // Points of light above the water.
        vec2 c;
        float R;
        mirrorPool(0.,c,R);
        float life=fract(g.x+vmT*(.08+.10*g.y)),pulse=pow(.5+.5*sin(vmT*(1.4+2.*h.w)+h.x*TAU),3.),a=g.z*TAU;
        vec3 p=vec3(c.x,.1+2.6*life,c.y)+vec3(cos(a),0.,sin(a))*min(R,8.)*(.2+.8*sqrt(g.w));
        if(length(p-eye)<1.2)return;
        glow(p,.018+.034*h.w*h.w,h.y<.4?GLOW_PEARL:tintOf(floor(h.y*4.)),live3*sin(PI*life)*pulse*.85,0.,dg);
    }
}
#endif
