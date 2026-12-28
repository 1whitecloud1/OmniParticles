// 溟胞增殖, virtual world. One cell between the player's hands cleaves until it covers them,
// climbs as eight ribbons and opens into a bell of 3,456 cells that finally closes on the lens.
// Score cues  aux0 bell centre                      aux1 growth of ribbons, bell, strands
//             aux2 seconds since beat, since contact, ribbons let go
//             aux3 tilt, radius, lip angle          aux4 cleavage 0..6, coat, embryo size
//             aux5 embryo centre
vec3 cueA,cueB,cueC,cueD,cueE,cueF;
const float BELL=3456.,GOLDEN=2.39996323;
void openRoute(){
    cueA=score3(vmRow,16.,128.);
    cueB=max(vec3(0.),score3(vmRow,18.,128.)-.002);
    cueC=score3(vmRow,62.,128.);
    cueD=score3(vmRow,64.,128.);
    cueE=max(vec3(0.),score3(vmRow,66.,128.)-.002);
    cueF=score3(vmRow,68.,128.);
}
// First row of the take that is playing. Nothing may look back past a cut.
float takeStart(){return vmRow<255.5?0.:vmRow<335.5?256.:336.;}
// Quaternion that carries +y onto y and +x as close to x as it can.
vec4 qframe(vec3 y,vec3 x){
    vec4 q=qup(y);
    vec3 e=qrot(q,vec3(1.,0.,0.));
    return qmul(qaxis(y,atan(dot(cross(e,x),y),dot(e,x))),q);
}
float beatWave(float u){
    float d=cueC.x*1.75-u;
    return exp(-d*d*34.)*exp(-cueC.x*.7);
}
// The bell. u runs from the crown to the lip, phi around it. Eight lobes, sixteen canals.
void bellAt(float u,float phi,vec3 centre,vec3 shape,out vec3 p,out vec3 n,out vec3 t){
    float age=cueC.x-u*.36;
    float squeeze=.17*exp(-max(0.,age)*3.4)*sat(age*7.);
    float a=u*shape.z,ca=cos(a),sa=sin(a),open=smoothstep(.45,1.,u);
    float ear=cos(phi*8.);
    float r=shape.y*(1.-squeeze*(.35+.65*u))*(1.+.075*ear*open);
    vec3 d=vec3(cos(phi),0.,sin(phi));
    p=d*sa*r+vec3(0.,ca*r*.86-.07*ear*open*r,0.);
    n=normalize(d*sa*.86+vec3(0.,ca,0.));
    t=normalize(d*ca-vec3(0.,sa*.86,0.));
    vec4 q=qaxis(vec3(1.,0.,0.),shape.x);
    p=centre+qrot(q,p);
    n=qrot(q,n);
    t=qrot(q,t);
}
vec3 riteLamp(vec3 p,vec3 n){
    // The embryo lights the player from the front, the wave in the bell from above.
    vec3 l=cueF-p;
    float r2=dot(l,l),pulse=.55+.9*exp(-cueC.x*5.);
    float near=max(0.,dot(normalize(l),n)*.7+.3)*.050*cueE.z*7./(r2+.03)*(1.-smoothstep(3.,6.,cueE.x));
    float above=smoothstep(.2,.9,cueB.y)*(.5+.5*n.y)*(.10+.55*exp(-pow(cueC.x-.35,2.)*18.));
    return (vec3(1.,.50,.22)*.75+vec3(.05,.55,.33))*min(near,2.6)*pulse+vec3(.10,.95,.62)*above;
}
// Limbs turn into living tissue: grains swell with the heartbeat and lean with the current.
float riteRow(vec3 rest,vec4 h){return vmRow;}
void riteGrain(float part,vec3 rest,vec4 h,float shell,float ion,vec3 away,inout vec3 pos,inout vec4 q,inout float fill,inout float heat){
    float k=smoothstep(.12,.62,ion)*shell;
    float wave=exp(-pow(cueC.x*2.6-h.x*.25-abs(rest.y-18.)*.045,2.)*22.);
    float sway=sin(vmT*3.4-rest.y*.42+h.y*1.3);
    pos+=qrot(q,away)*k*(.010+.030*wave+.008*sway)+vec3(sway,0.,cos(vmT*2.7+rest.y*.5))*.004*k;
    fill=mix(fill,.98+.24*wave,k);
    heat=k*(wave+.12);
}
#if defined(VM_SOLID)||defined(VM_LIGHT)
// Marginal strands hang from the lip and trail behind every turn of the bell.
vec3 strandAt(float j,float s,vec3 centre,vec3 shape,float grow){
    vec3 lip,n,t;
    float phi=(j+.5)*TAU/24.;
    bellAt(1.,phi,centre,shape,lip,n,t);
    vec4 q=qaxis(vec3(1.,0.,0.),shape.x);
    vec3 down3=qrot(q,vec3(0.,-1.,0.)),out3=qrot(q,vec3(cos(phi),0.,sin(phi))),side=cross(out3,down3);
    float long2=(5.2+3.4*h11(j*7.+3.))*grow*(.45+.55*shape.y*.125);
    float curl=(1.-exp(-3.2*s))*.31;
    float w=vmT*2.4-s*6.4+j*1.7,amp=s*(.35+.55*s)*(.6+.4*shape.y*.125);
    return lip+t*long2*curl+down3*long2*(s-curl*.6)
        +side*amp*(sin(w)+.35*sin(w*2.3+j))*.62+out3*amp*cos(w*.8+j*2.1)*.5;
}
// Six frilled ribbons wind from below the player up to the crown.
vec3 ribbonAt(float j,float lane,float s,out vec3 side){
    vec3 foot=score3(vmRow,60.,32.)-vec3(0.,1.1,0.);
    vec3 top=cueA+qrot(qaxis(vec3(1.,0.,0.),cueD.x),vec3(0.,cueD.y*.60,0.));
    vec3 along=normalize(top-foot);
    vec3 e=normalize(cross(along,vec3(.31,.02,.95))),f=cross(along,e);
    float phi=j*TAU/6.+s*4.2+.28*vmT;
    float ring=(1.55-.35*sin(s*PI)-.85*s*s*s)*(1.+.45*exp(-s*s*40.))*(.55+.45*cueD.y*.15);
    float frill=sin(s*34.-vmT*5.+j*2.1);
    side=normalize(e*cos(phi+1.2)+f*sin(phi+1.2));
    vec3 radial=e*cos(phi)+f*sin(phi);
    return mix(foot,top,s)+radial*(ring+.10*frill*(lane-.5))+side*(lane-.5)*(.20+.05*frill);
}
#endif
#ifdef VM_SOLID
float cellDim=1.;
void drawCell(vec3 c,vec4 q,vec3 h,float split,float glow,float young,float warm,float alive,float seed,float k,vec2 dg){
    // alive above 0 is light at rest; the bell also passes a dimmer through cellDim.
    // A cell that brushes the lens would fill the picture. Let it pass as a small one.
    h*=smoothstep(.16,.95,length(c-eye));
    if(h.x<.0004||dot(c-eye,axisZ)<-.2)return;
    split*=h.y;
    vec3 nor,local;
    boxFace(c,q,h+vec3(0.,split,0.),k,dg,vPos.xyz,nor,local);
    vPos.w=split;
    vView=vec4(eye-vPos.xyz,glow);
    vLocal=vec4(local,seed);
    vNor=vec4(nor,young);
    vHalf=vec4(h,k);
    vTan=qrot(q,k<.5?vec3(0.,1.,0.):vec3(1.,0.,0.));
    vTint=vec4(warm,1./(540.*focal),alive,cellDim);
    vLit=vec3(0.);
    gl_Position=clipOf(vPos.xyz);
}
void bellCell(float n,float k,vec2 dg){
    // Sunflower order: every cell buds from its neighbour thirteen places earlier.
    float u=acos(1.-1.3233*(n+.5)/BELL)/1.9;
    float born=ramp(0.,.13,cueB.y*1.14-u);
    if(born<=0.)return;
    float phi=mod(n*GOLDEN,TAU);
    vec4 h=h14(n+19.);
    vec3 p,up3,along;
    bellAt(u,phi,cueA,cueD,p,up3,along);
    float s=cueD.y*sqrt((1.-cos(cueD.z))*6.2831853/BELL)*.5;
    float canal=smoothstep(.80,1.,cos(phi*16.))*smoothstep(.12,.3,u);
    float wave=beatWave(u);
    vec3 size=vec3(s*(.86+.07*h.x),s*(.60+.34*h.y+.45*canal),s*(.86+.07*h.x))*(1.+.20*wave);
    size*=mix(.55,1.,born)*(1.-.45*smoothstep(.93,1.,u));
    float split=0.;
    vec4 q=qframe(up3,along);
    if(born<1.&&n>13.){
        float m=n-13.,v=acos(1.-1.3233*(m+.5)/BELL)/1.9;
        vec3 p2,n2,t2;
        bellAt(v,mod(m*GOLDEN,TAU),cueA,cueD,p2,n2,t2);
        p=mix(p2,p,outCubic(born));
    }
    p+=up3*size.y;
    float young=(1.-born)*(.5+.5*h.z)+.30*smoothstep(.93,1.,u);
    // The inside of the bell catches the light of the ribbons and of the player.
    float inside=step(dot(eye-p,up3),0.);
    float alive=.20+.34*u*u+.42*canal+.16*step(.86,h.z)+inside*(.10+.55*exp(-cueC.x*3.))*(1.-.5*u);
    cellDim=mix(1.,.16,ramp(.08,.40,cueC.y));
    drawCell(p,q,size,split,wave*(.75+.5*h.z),young,.10+.45*h.w*h.w+.75*canal,alive,h.x,k,dg);
}
void strandCell(float n,float k,vec2 dg){
    float j=floor(n/72.),i=n-72.*j,s=i/71.;
    if(cueB.z*1.25-s<=0.)return;
    float row=max(takeStart(),vmRow-floor(s*17.));
    vec3 centre=score3(row,16.,128.),shape=score3(row,64.,128.);
    vec3 a=strandAt(j,s,centre,shape,cueB.z),b=strandAt(j,s+.012,centre,shape,cueB.z);
    vec4 h=h14(n+4400.);
    cellDim=mix(1.,.30,ramp(.10,.44,cueC.y));
    float bead=1.-step(.5,mod(i+floor(h11(j)*9.),9.));
    float r=.088*(1.-.72*s)*(1.+.75*bead)*(.35+.65*shape.y*.125)*(1.+.25*sin(vmT*7.-i*.5));
    float wave=beatWave(1.+s*.9)*1.5;
    vec3 dir=normalize(b-a);
    vec3 side=normalize(cross(dir,vec3(.13,.21,.97)));
    drawCell(a,qframe(dir,side),vec3(r,r*(bead>.5?1.:1.18),r),0.,wave+.16*bead,.10*(1.-s),mix(.10,1.,bead),.42+.4*bead,h.x,k,dg);
}
void ribbonCell(float n,float k,vec2 dg){
    float j=floor(n/288.),i=n-288.*j,lane=floor(i/144.);
    i-=144.*lane;
    float s=(i+.5*lane)/144.;
    float born=ramp(0.,.10,cueB.x*1.1-s)*ramp(0.,.08,s+.08-cueC.z*1.1);
    if(born<=0.)return;
    vec3 side,skip,a=ribbonAt(j,lane,s,side),b=ribbonAt(j,lane,s+.006,skip);
    vec4 h=h14(n+9100.);
    float r=.058*(.75+.5*h.x)*(1.-.25*s)*(.6+.4*cueD.y*.125)*born;
    float wave=exp(-pow(cueC.x*2.4-s*.8,2.)*30.)*exp(-cueC.x*.6);
    vec3 dir=normalize(b-a);
    drawCell(a,qframe(normalize(cross(dir,side)),dir),vec3(r*1.12,r*.62,r*1.12)*(1.+.3*wave),0.,wave,(1.-born)*.8+.05,.25+.6*h.y*h.y,.5,h.z,k,dg);
}
// A point on the player's surface, chosen by number. The face stays free.
void skinPoint(float id,out vec3 p,out vec3 n){
    vec3 centre,hs;
    float part,cell;
    bodyCell(id,centre,hs,part,cell);
    vec3 rest=vec3(centre.xy,-centre.z);
    vec3 mid=vec3(part<1.5?0.:part<2.5?6.:part<3.5?-6.:part<4.5?2.:-2.,part<.5?28.:part<3.5?18.:6.,0.);
    vec3 box=vec3(part<1.5?4.:2.,part<.5?4.:6.,part<.5?4.:2.);
    vec3 in3=box-abs(rest-mid),s=sign(rest-mid+vec3(.001));
    vec3 away=in3.x<=in3.y&&in3.x<=in3.z?vec3(s.x,0.,0.):in3.y<=in3.z?vec3(0.,s.y,0.):vec3(0.,0.,s.z);
    if(part<.5)away=vec3(0.,1.,0.);
    rest+=away*dot(in3,abs(away));
    float j;
    vec3 d,o;
    vec4 q;
    bone(part,rest,j,d);
    joint(vmRow,j,o,q);
    p=o+qrot(q,d);
    n=qrot(q,away);
}
// Cleavage: the first cell halves again and again while the whole keeps its volume.
void embryoCell(float n,float k,vec2 dg){
    float g=min(cueE.x,5.999),level=floor(g),f=ease(.12,.92,g-level),w=exp2(level);
    if(n>=2.*w)return;
    bool late=n>=w;
    if(late&&f<.93)return;
    vec3 p=vec3(0.),dir=vec3(0.,1.,0.);
    float r=cueE.z,b2=1.;
    vec4 h=h14(n+610.);
    for(int b=0;b<6;b++){
        float lv=float(b);
        if(lv>level)break;
        float way=mod(lv,3.);
        vec3 ax=normalize((way<.5?vec3(1.,.15,0.):way<1.5?vec3(.1,1.,.2):vec3(-.1,.2,1.))+(h13(lv*17.+mod(n,b2)*3.+5.)-.5)*.7);
        float rc=r*.80,on=lv<level?1.:f;
        float bit=mod(floor(n/b2),2.)*2.-1.;
        if(lv<level||f>=.93)p+=ax*bit*rc*.98*(lv<level?outBack(ramp(0.,.8,g-lv-.6)*.4+.6):on);
        if(lv>=level)dir=ax;
        r=mix(r,rc,on);
        b2*=2.;
    }
    float split=f<.93?f*.98:0.;
    float squash=.5+.5*sin(vmT*9.+n);
    vec3 at=cueF+p,up3=dir;
    float coat=ease(.0,1.,ramp(h.x*.4,.6+h.x*.4,cueE.y));
    if(coat>0.){
        vec3 goal,nn;
        skinPoint(floor(h.y*1727.),goal,nn);
        at=mix(at,goal+nn*r*.5,coat)+vec3(0.,.35*sin(coat*PI),0.)*(h.z-.3);
        r*=mix(1.,.62,coat);
        r*=1.-smoothstep(.9,1.,cueE.y)*.4;
    }
    float beat=exp(-cueC.x*6.);
    vec3 size=vec3(r)*(1.+.07*beat+.02*squash);
    drawCell(at,qframe(up3,normalize(cross(up3,vec3(.3,.2,.93)))),size,split,.10+.55*beat,.10+.35*bump(0.,1.,f),1.,1.,h.w,k,dg);
}
// Colonies that settle on the shoulders, arms, back and legs.
void coatCell(float n,float k,vec2 dg){
    vec4 h=h14(n+2050.);
    float born=ramp(h.w*.7,h.w*.7+.3,cueE.y);
    if(born<=0.)return;
    // Patches, not dust: twelve centres, every cell keeps to one of them.
    float patch2=floor(h.x*12.),limb=mod(patch2,4.);
    float id=limb<.5?1024.+floor(h.y*191.):limb<1.5?832.+floor(h.y*191.):limb<2.5?floor(h.y*383.):384.+floor(h.y*447.);
    vec3 p,nn;
    skinPoint(id,p,nn);
    float wave=exp(-pow(cueC.x*2.6-h.z*.3,2.)*22.);
    float r=(.013+.024*h.z*h.z)*outBack(born)*(1.+.25*wave);
    vec3 side=normalize(cross(nn,vec3(.21,.33,.92)));
    drawCell(p+nn*r*(.7+.5*sin(vmT*3.+h.x*9.)*.3),qframe(nn,side),vec3(r,r*1.1,r),0.,wave,.35*(1.-born)+.05,.7*step(.6,h.y)+.2,.8,h.w,k,dg);
}
void riteSolid(float n,float k,vec2 dg){
    if(n<3456.)bellCell(n,k,dg);
    else if(n<5184.)strandCell(n-3456.,k,dg);
    else if(n<6912.)ribbonCell(n-5184.,k,dg);
    else if(n<6976.)embryoCell(n-6912.,k,dg);
    else if(n<7676.)coatCell(n-6976.,k,dg);
}
#endif
#ifdef VM_SKY
void riteSky(){
    vMark=vec4(0.);
    vEye.w=cueB.y;
    vCue=vec4(cueC.x,cueC.y,cueD.x,cueE.x);
}
#endif
#ifdef VM_LIGHT
void bioSprite(vec3 p,float size,vec3 color,float power,float shape,float angle,float aperture,vec2 dg){
    float a=spritePoint(p,size,dg,angle,aperture)*power;
    if(a<.004){gl_Position=vec4(3.,3.,2.,1.);return;}
    vQuad=vec4(dg,shape,0.);
    vRGB=vec4(color*a,0.);
}
void riteLight(float s,vec2 dg){
    vec4 h=h14(s+71.),g=h14(s*1.7+913.);
    vec3 teal=vec3(.10,.86,.62),mint=vec3(.74,1.,.88),seed=vec3(1.,.66,.42);
    float beat=exp(-cueC.x*5.5),burst=max(0.,cueC.y);
    if(s<3.){
        // Breath of the embryo: a warm heart in a wide green halo.
        float k=(1.-smoothstep(.55,1.,cueE.y))*(.45+.8*beat);
        float size=s<1.?cueE.z*7.5:s<2.?cueE.z*3.4:cueE.z*1.3;
        bioSprite(cueF,size,s<1.?teal:s<2.?seed:mint,k*(s<1.?.42:s<2.?.34:.10),0.,0.,0.,dg);
        return;
    }
    s-=3.;
    if(s<2600.){
        // Marine snow sinks and drifts. Near flakes are far out of focus.
        vec3 cell=vec3(26.,18.,26.);
        vec3 p=h.xyz*cell+vec3(sin(vmT*.5+g.x*TAU)*.35,-vmT*(.10+.25*g.y),cos(vmT*.4+g.z*TAU)*.35);
        p=mod(p-eye+cell*.5,cell)-cell*.5+eye;
        float d=length(p-eye),fade=1.-smoothstep(9.,13.,d);
        float warm=step(.90,g.w);
        bioSprite(p,.007+.020*g.x*g.x,mix(mix(teal,mint,g.y*.5),seed,warm),fade*(.55+.6*g.z)*(.6+.4*beat),0.,0.,.030,dg);
        return;
    }
    s-=2600.;
    if(s<3000.){
        // Bioluminescence: cells of the bell flash as the contraction passes them.
        float n=floor(h.x*BELL),u=acos(1.-1.3233*(n+.5)/BELL)/1.9;
        if(cueB.y*1.14-u<.10)return;
        vec3 p,up3,along;
        bellAt(u,mod(n*GOLDEN,TAU),cueA,cueD,p,up3,along);
        float wave=beatWave(u+.02*g.x),idle=pow(.5+.5*sin(vmT*(1.+3.*g.y)+g.z*TAU),14.)*.25;
        float r=cueD.y*.0155*(1.+1.6*g.w*g.w);
        bioSprite(p+up3*r*2.*(dot(eye-p,up3)>0.?1.:-.4),r,mix(teal,g.w>.93?seed:mint,.20+.55*wave),(wave*.85+idle)*(1.-.85*sat(burst*3.)),0.,0.,0.,dg);
        return;
    }
    s-=3000.;
    if(s<240.){
        // A lamp at every node of the strands.
        float j=floor(s/10.),t=(mod(s,10.)+.6)/10.4;
        if(cueB.z*1.25-t<=0.)return;
        float row=max(takeStart(),vmRow-floor(t*17.));
        vec3 centre=score3(row,16.,128.),shape=score3(row,64.,128.);
        vec3 p=strandAt(j,t,centre,shape,cueB.z);
        float k=.20+.8*beatWave(1.+t*.9)+.10*sin(vmT*4.+s);
        bioSprite(p,.30*(1.-.5*t)*(.35+.65*shape.y*.125),mix(teal,seed,step(.7,h.x)),k,0.,0.,0.,dg);
        return;
    }
    s-=240.;
    if(s<1100.){
        // Spores ride the ribbons upwards, later the stream runs into the reaching hand.
        float t=fract(h.x+vmT*(.22+.30*h.y)),j=floor(h.z*6.);
        if(cueB.x<t||cueC.z*1.1>t)return;
        vec3 side,p=ribbonAt(j,.5,t,side)+(g.xyz-.5)*.34;
        bioSprite(p,.010+.022*g.w*g.w,mix(teal,mint,g.x),(.4+.6*g.y)*sin(PI*t)*(1.-sat(burst*3.)),0.,0.,.01,dg);
        return;
    }
    s-=1100.;
    if(s<1500.&&burst>.004){
        // Contact: spores leave on curls, slow down in the water and go on drifting.
        vec3 dir=normalize(h13(s+77.)-.5);
        float reach=(.5+7.*h.x*h.x)*(1.-exp(-burst*5.2));
        vec3 side=normalize(cross(dir,vec3(.2,.9,.4)));
        vec3 p=cueA+vec3(0.,0.,-1.6)+dir*reach+side*sin(reach*1.6+h.y*TAU)*.35*reach*.3;
        vec3 p2=p-(dir+side*.4)*(.05+1.1*exp(-burst*8.))*(.3+h.x);
        spriteLine(p2,p,.012+.02*g.y,dg);
        vQuad=vec4(dg,2.,0.);
        vRGB=vec4(mix(g.w>.8?seed:teal,mint,g.z*.6)*exp(-burst*(2.6+3.*g.x)),0.);
    }
}
#endif
