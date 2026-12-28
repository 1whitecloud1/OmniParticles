// 全息离散, virtual world. One gesture on a mirror of still water. Every 0.12 s it leaves an
// exposure of glass prisms in the air; the two raised arms leave a half wheel of 18 rings and 96
// marks, 1,728 grains, one for each of the player's own. The water completes the circle. The wheel
// falls into one point, the hand meets its reflection, and the grains leave as Newton's rings.
// Score cues  aux0 wheel open, wheel falling, angle of the light blade
//             aux1 seconds since the toe touched the water, seconds since contact, ticking time
//             aux2 first exposure row, rows between exposures (both /4), number of exposures
//             aux3 the same for the arms alone      aux4 where the toe touched
//             aux5 the point everything falls into
#moj_import <omniparticles:awakening/rite_nacre.glsl>
#moj_import <omniparticles:awakening/rite_type.glsl>
vec3 cueA,cueB,cueC,cueD,cueE,cueF;
const float PX=.05859375,RINGS=18.,MARKS=96.,WHEEL=1728.,HUB=1.9,RIM=7.8;
#define RITE_HEAD .30
void openRoute(){
    // 0 and 1 survive the 16-bit packing exactly.
    cueA=score3(vmRow,16.,128.);
    cueA.xy=clamp((cueA.xy-.002)*1.005,0.,1.);
    cueB=score3(vmRow,18.,128.);
    cueC=score3(vmRow,62.,128.);
    cueD=score3(vmRow,64.,128.);
    cueE=score3(vmRow,66.,128.);
    cueF=score3(vmRow,68.,128.);
}
float takeStart(){return vmRow<255.5?0.:vmRow<335.5?256.:336.;}
float riteRow(vec3 rest,vec4 h){return vmRow;}
// Movement law of this route: nothing glides. A grain snaps to its next place and holds.
float hop2(float x){return .38*outQuint(sat(x*2.3))+.62*outQuint(sat((x-.44)/.56));}
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    // Awakened grains stand off the arm in two layers, as a film does from its glass.
    pos+=qrot(q,away)*k*(.005+.020*step(.62,h.x)*(.6+.4*sin(vmT*4.+rest.y*.8)));
    fill=mix(fill,.88,k);
    heat=smoothstep(.35,1.,cueA.y)*(cueB.y<0.?1.:exp(-cueB.y*6.));
}
vec3 riteLamp(vec3 p,vec3 n){
    vec3 l=cueF-p;
    float core=smoothstep(.30,1.,cueA.y)*(cueB.y<0.?1.:exp(-cueB.y*5.));
    core*=max(0.,dot(normalize(l+.0001),n)*.7+.3)/(dot(l,l)*2.4+.14);
    return mix(ECHO_GOLD,ECHO_PEARL,.55)*min(core,3.2);
}
// -- the wheel -------------------------------------------------------------------------------
// i: grain, open/fall: progress of the wheel, tick: seconds of ticking, contact: seconds since.
void wheelAt(float i,float open,float fall,float tick,float contact,out vec3 at,out vec4 q,out vec3 half3,out float flash){
    float b=floor(i/RINGS),a=i-RINGS*b,way=mod(a,2.)*2.-1.;
    vec4 h=h14(i+37.);
    at=vec3(0.);
    q=vec4(0.,0.,0.,1.);
    half3=vec3(0.);
    flash=0.;
    if(contact>0.){
        // Newton's rings: twelve of them, ring n at the square root of n, every grain equally far
        // from the next. The circle is drawn by small grains that skip over the water.
        float n12=floor(pow((i+.5)/WHEEL,.6666667)*12.),s0=WHEEL*pow(n12/12.,1.5),s1=WHEEL*pow((n12+1.)/12.,1.5);
        float ph=TAU*(i+.5-s0)/(s1-s0)+n12*2.4,wait=.10+.030*n12,x=sat(contact/wait);
        float r=5.6*sqrt((n12+.35)/12.)*outCubic(x)*(1.+.10*contact);
        at=vec3(cueF.x+sin(ph)*r,.022+.20*sin(PI*x)*(.2+.8*h.x*h.x),cueF.z+cos(ph)*r);
        q=qmul(qaxis(vec3(0.,1.,0.),ph),qaxis(vec3(1.,0.,0.),(1.-x)*(3.+4.*h.z)));
        half3=vec3(.030,.013,.017)*(.55+.9*h.y)*smoothstep(0.,.12,x)*(1.-ease(.34+.12*h.w,.52,contact));
        flash=.35+(1.-x)*.5+.8*exp(-abs(contact-wait)*20.);
        return;
    }
    float tk=max(0.,tick-.012*a)/.12,n=floor(tk);
    float m=mod(b+.5+way*(n+outQuint(sat((tk-n)*1.8)))+MARKS*8.,MARKS),th=PI*m/MARKS;
    float up=1.-abs(2.*m/MARKS-1.);             // 0 at the water, 1 overhead
    float r=HUB*pow(RIM/HUB,(a+.5)/RINGS);
    float x=ramp(.60*up+.0045*a,.60*up+.0045*a+.25,open);
    if(x<=0.)return;
    float e=hop2(x),u=ramp(.017*a+.14*h.x,.60+.0105*a+.14*h.x,fall);
    if(u>=1.)return;
    float f=u*u*u;
    th+=way*f*.9;
    vec3 dir=vec3(cos(th),sin(th),0.);
    float dish=1.15-.031*r*r+.10*sin(r*1.5-vmT*3.4);
    at=mix(vec3(dir.x*.62,1.28+dir.y*.62,.05),vec3(dir.x*r,dir.y*r,dish),e);
    at=mix(at,cueF,f);
    // A blade of light goes round once. Where it passes, the prisms turn over like dominoes.
    float ang=th-cueA.z,blade=exp(-ang*ang*26.);
    float roll=(1.-e)*(5.+3.*h.y)+.20*sin(r*1.15-vmT*4.2)+1.4*blade*sin(cueA.z*3.+r)+f*7.*(h.z-.3);
    q=qmul(qaxis(vec3(0.,0.,1.),th-PI*.5),qmul(qaxis(vec3(1.,0.,0.),-atan(.062*r)),qaxis(vec3(0.,1.,0.),roll)));
    half3=vec3(r*PI/MARKS*.33,r*.0325,.030+.0125*r)*mix(.42,1.,e)*(1.-.93*f);
    // Once it stands, light runs through the wheel in slow rings.
    float ring=pow(.5+.5*sin(r*1.7-vmT*7.),4.)*smoothstep(.75,1.,open);
    flash=(1.-sat(x*1.3))*.55+.16*e+.22*ring+1.25*blade*step(.5,open)+f*(1.-f)*1.6;
}
void wheelNow(float i,out vec3 at,out vec4 q,out vec3 half3,out float flash){
    wheelAt(i,cueA.x,cueA.y,cueB.z,cueB.y,at,q,half3,flash);
}
// Everything below the water line is drawn from the mirrored eye.
void mirrorWorld(){eye.y=-eye.y;flipY=-1.;}
#ifdef VM_SOLID
void glassBox(vec3 at,vec4 q,vec3 half3,float k,vec2 dg,float phase,float film,float flash,float seed){
    vec3 nor,local;
    boxFace(at,q,half3,k,dg,vPos.xyz,nor,local);
    vPos.w=1./(540.*focal);
    vView=vec4(eye-vPos.xyz,flash);
    vLocal=vec4(local,seed);
    vNor=vec4(nor,k);
    vHalf=vec4(half3,phase);
    vTan=qrot(q,k<.5?vec3(0.,1.,0.):vec3(1.,0.,0.));
    vTint=vec4(film,0.,0.,0.);
    vLit=vec3(0.);
    gl_Position=clipOf(vPos.xyz);
}
// A quarter of the player's grains, one of four interlocking lattices: 432 for a figure.
void phaseCell(float n,float phase,out float part,out vec3 rest){
    vec3 centre,hs;
    float cell;
    bodyCell(4.*n,centre,hs,part,cell);
    rest=vec3(centre.xy,-centre.z);
    rest.x+=mod(phase-floor(rest.x+40.)-2.*floor(rest.y)-floor(rest.z+8.)+400.,4.);
}
// Six exposures of the leap, then nine of the arms alone. They have no face: a figure is only the
// volume the light went through.
void exposureBox(float m,float k,vec2 dg){
    float part,j,row,share,late=max(0.,cueA.x),i=floor(m/432.),n=m-432.*i;
    vec3 rest,d,p;
    vec4 q,h=h14(m+5.);
    bool arms=i>5.5;
    if(arms){
        m-=2592.;
        i=floor(m/96.);
        n=208.+m-96.*i;
        if(i>=cueD.z-.01)return;
        row=takeStart()+floor(4.*(cueD.x+i*cueD.y)+.5);
        share=(i+1.)/cueD.z;
    }else{
        if(i>=cueC.z-.01)return;
        row=takeStart()+floor(4.*(cueC.x+i*cueC.y)+.5);
        share=(i+1.)/cueC.z;
    }
    float age=vmRow-row;
    if(age<.5)return;
    phaseCell(n,mod(i,4.),part,rest);
    bone(part,rest,j,d);
    joint(row,j,p,q);
    vec3 at=p+qrot(q,d);
    // The older the exposure, the finer its grains.
    float size=mix(.36,.74,share)*mix(1.25,1.,sat(age*.2)),flash=.10+exp(-age*.20)*.9;
    if(arms){
        size*=1.-ease(.02,.30,cueA.y);
        at+=qrot(q,vec3(0.,0.,.004*i));
    }else if(late>0.){
        // When the arms rise, every grain of the leap goes to its place in the wheel.
        vec3 goal,half2;
        vec4 q2;
        float fl,go=ramp(.30*h.y,.34+.30*h.y,late);
        wheelAt(mod(m*.6667,WHEEL),1.,0.,0.,-1.,goal,q2,half2,fl);
        at=mix(at,goal,go*go*(3.-2.*go));
        size*=1.-go;
        flash+=go*(1.-go)*2.;
        q=qmul(q,qaxis(normalize(h.xyz-.5),go*4.));
    }
    if(size<.01)return;
    // A hair of space between grains, so that each one shows its own piece of sky.
    glassBox(at,q,vec3(PX*size),k,dg,share*.66+rest.y*.010,.80,flash,h.y);
}
void riteSolid(float n,float k,vec2 dg){
    float set=floor(n/3456.),m=n-3456.*set;
    if(set<1.5){
        if(set>.5)mirrorWorld();
        exposureBox(m,k,dg);
        return;
    }
    if(m>=WHEEL){m-=WHEEL;mirrorWorld();}
    vec3 at,half3;
    vec4 q;
    float flash,a=mod(m,RINGS);
    wheelNow(m,at,q,half3,flash);
    if(half3.x<.0004)return;
    glassBox(at,q,half3,k,dg,a*.075+m*.00058,.72,flash,h11(m+3.));
}
#endif
#ifdef VM_SKY
void riteSky(){
    // Blade azimuth can be negative. The water switch has its own channel.
    vEye.w=UV_ANIM.w;
    vCue=vec4(cueE.x,cueE.z,cueB.x,cueB.y);
    vMark=vec4(cueF,cueA.y);
}
#endif
#ifdef VM_LIGHT
void echoSprite(vec3 p,float size,vec3 color,float power,float shape,float angle,float aperture,vec2 dg){
    float a=spritePoint(p,size,dg,angle,aperture)*power;
    if(a<.004){gl_Position=vec4(3.,3.,2.,1.);return;}
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*a,0.);
}
void echoLine(vec3 a,vec3 b,float w,vec3 color,float power,vec2 dg){
    if(power<.004)return;
    spriteLine(a,b,w,dg);
    vQuad=vec4(dg,2.,0.);
    vRGB=vec4(color*power,0.);
}
void riteLight(float s,vec2 dg){
    vec3 rose=vec3(1.,.70,.72),pearl=vec3(1.,.95,.88),aqua=vec3(.62,.93,.95),gold=vec3(1.,.86,.62),at,half3;
    vec4 q;
    float flash;
    if(s<WHEEL*4.){
        // Fire of the wheel: a star on a few prisms at a time, and the streak of a falling grain.
        float kind=floor(s/WHEEL),i=s-WHEEL*kind;
        float dim=1.;
        if(mod(kind,2.)>.5){mirrorWorld();dim=.6;}
        vec4 h=h14(i+411.);
        wheelNow(i,at,q,half3,flash);
        if(half3.x<.0004)return;
        vec3 tone=h.w<.34?rose:h.w<.52?aqua:h.w<.7?gold:pearl;
        if(kind<1.5){
            float beat=floor(vmT/.12+h.z),lit=step(.965,h21(vec2(i,beat)));
            float p=lit*.75*(1.-fract(vmT/.12+h.z))*step(.9,cueA.x)*(1.-cueA.y)+flash*step(.55,h.x)*.8;
            echoSprite(at,(.10+.26*h.y*h.y)*(.4+half3.y*2.6),mix(tone,pearl,.45),p*dim,3.,0.,0.,dg);
        }else{
            if(cueB.y>0.){
                if(cueB.y>.42)return;
                vec3 away=normalize(at-vec3(cueF.x,.0,cueF.z)+vec3(.0001));
                echoLine(at-away*.55*exp(-cueB.y*7.),at,.013,tone,.55*exp(-cueB.y*6.)*dim*step(.4,h.x),dg);
                return;
            }
            // A grain that sinks at one end of the wheel and rises at the other leaves no streak.
            if(cueA.x>=1.&&cueA.y<=0.)return;
            vec3 was,h2,past=score3(max(takeStart(),vmRow-2.),16.,128.);
            vec4 q2;
            float f2;
            wheelAt(i,clamp((past.x-.002)*1.005,0.,1.),clamp((past.y-.002)*1.005,0.,1.),cueB.z,-1.,was,q2,h2,f2);
            float run=length(at-was);
            if(h2.x<.0004||run<.05)return;
            echoLine(was,at,half3.x*.8+.004,mix(tone,pearl,.4),min(.62,run*.9)*dim*step(.25,h.x),dg);
        }
        return;
    }
    s-=WHEEL*4.;
    if(s<388.){
        // Graduation of the rim: 96 marks, every eighth longer.
        float two=floor(s/194.),i=s-194.*two,line=floor(i/97.);
        i-=97.*line;
        if(two>.5)mirrorWorld();
        float on=sat((cueA.x-.62*(1.-abs(i/48.-1.))-.20)*9.)*(1.-ease(0.,.22,cueA.y));
        float th=PI*i/96.,long8=1.-step(.5,mod(i,8.)),r=line<.5?RIM*1.055:RIM*1.055+.10+.20*long8;
        vec3 dir=vec3(cos(th),sin(th),0.);
        if(line<.5)echoLine(dir*(RIM*1.04)+vec3(0.,0.,-.92),dir*(RIM*1.055+.06+.24*long8)+vec3(0.,0.,-.95),.011,pearl,on*(.42+.4*long8)*(two>.5?.5:1.),dg);
        else if(long8>.5)echoSprite(dir*(RIM*1.055+.46)+vec3(0.,0.,-.97),.045,gold,on*(two>.5?.4:.85),1.,.785,0.,dg);
        return;
    }
    s-=388.;
    if(s<480.){
        // Under each exposure, the hundredths of a second at which it was taken: 00 12 24 36 ...
        float two=floor(s/240.),j=s-240.*two,i=floor(j/30.);
        j-=30.*i;
        if(i>=cueC.z-.01)return;
        float row=takeStart()+floor(4.*(cueC.x+i*cueC.y)+.5),age=vmRow-row,side=floor(j/15.),dot3=j-15.*side;
        if(age<.5)return;
        float value=i*12.,digit=side<.5?floor(value*.1+.001):mod(value,10.);
        if(digitDot(digit,dot3)<.5)return;
        if(two>.5)mirrorWorld();
        vec3 root=score3(row,60.,32.);
        vec2 c=digitAt(dot3)*.021;
        float show=min(1.,age*.34)*(1.-ease(.0,.25,cueA.x));
        at=vec3(root.x-(side-.5)*.092-c.x,.085+c.y,-.42);
        echoSprite(at,.0088,i<.5?gold:pearl,show*(two>.5?.4:.92),1.,0.,0.,dg);
        return;
    }
    s-=480.;
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    if(s<420.){
        // Sparse motes in the backlight.
        vec3 cell=vec3(15.,8.,15.),p=mod(h.xyz*cell-eye+cell*.5,cell)-cell*.5+eye;
        p.y=abs(p.y)+.04*sin(vmT*1.3+h.w*TAU);
        echoSprite(p,.006+.014*g.x*g.x,mix(gold,g.y>.7?aqua:pearl,g.z),.12+.42*pow(.5+.5*sin(vmT*3.+g.w*TAU),6.),1.,.785,.020,dg);
        return;
    }
    s-=420.;
    if(s<160.){
        // Beads thrown up by the toe.
        float age=cueB.x;
        if(age<=0.||age>.62)return;
        float a=(floor(h.x*24.)+.5)/24.*TAU,v=.35+.75*h.y;
        at=vec3(cueE.x+sin(a)*v*age*1.5,max(.01,(1.1+1.1*h.z)*age-4.6*age*age),cueE.z+cos(a)*v*age*1.5);
        echoSprite(at,.010+.012*g.x,g.y>.6?gold:pearl,.9*(1.-age/.62),1.,.785,0.,dg);
        return;
    }
    s-=160.;
    if(s<7.){
        // The point: a small star and its veil.
        float k=smoothstep(.12,1.,cueA.y)*(cueB.y>0.?exp(-cueB.y*9.):1.);
        if(k<.01)return;
        float size=s<1.?.95:s<2.?.40:s<3.?.15:s<4.?.55:.0;
        echoSprite(cueF,size*k,s<1.?gold:s<2.?rose:pearl,k*(s<1.?.30:s<2.?.42:1.),s<2.5?0.:3.,s<4.?0.:.4,0.,dg);
    }
}
#endif
