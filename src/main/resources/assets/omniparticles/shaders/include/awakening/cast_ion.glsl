#define RITE_HEAD (awake.route<2.5?.77:.10)
#moj_import <omniparticles:awakening/rite_spread.glsl>
vec4 castSeeds(float p){
    vec4 q=fract(vec4(p)*vec4(.1031,.1030,.0973,.1099));
    q+=dot(q,q.wzxy+33.33);
    return fract((q.xxyz+q.yzzw)*q.zywx);
}
float castBeat(float t){
    t=fract(t/.84)*.84;
    float a=(t-.10)*15.,b=(t-.33)*13.;
    return exp(-a*a)+.55*exp(-b*b);
}
// Grows the crystals. `person` is one for a human body; the other micro forms change in patches.
// `share` keeps grains that an organ or a weapon has borrowed as they are.
void castGrow(Grain g,float t,vec3 faceNormal,vec3 corner,float size,float person,float share,vec3 center,inout vec3 vertex,vec3 n,vec4 turned){
    vec3 rest=vec3(-g.rest.x,g.rest.y,-g.rest.z);
    vec4 h=castSeeds(g.id+11.);
    float part=g.part;
    vec3 mid=vec3(part<1.5?0.:(part==2.?-6.:part==3.?6.:part==4.?-2.:2.),part<.5?28.:part<3.5?18.:6.,0.);
    vec3 box=vec3(part<1.5?4.:2.,part<.5?4.:6.,part<.5?4.:2.);
    vec3 inset=box-abs(rest-mid);
    float shell=1.-step(1.,min(inset.x,min(inset.y,inset.z)));
    vec2 state=castScore(22.,4.).xy;
    float ion=0.,k=0.,heat=0.;
    if(person>0.&&!(part<.5&&rest.z>3.))ion=spread(part,rest,shell,h,state,t);
    if(person<1.){
        // No limbs to follow: veins of crystal wander over the heap from below.
        float vein=sin(center.y/size*.55-t*1.3+3.*h.y)*.5+.5;
        ion=mix(smoothstep(.62,1.,h.x*.72+vein*.42)*state.y,ion,person);
    }
    ion*=awake.amount*share;
    k=smoothstep(.12,.62,ion)*shell;
    vec3 out3=normalize(vec3(rest.x-mid.x,part<.5?max(0.,rest.y-29.):0.,rest.z)+vec3(.0001)),push=vec3(0.);
    float fill=1.;
    if(awake.route<2.5){
        // Loose crystal: a third of the grains stand off the limb and grow smaller.
        float loose=h.y<.36?1.:.18;
        push=out3*smoothstep(.19,.94,ion)*shell*loose*(part<.5?.34:1.)*(.22+.65*h.z);
        push+=vec3(cos(t*4.4+h.y*6.28),sin(t*5.7+h.y*6.28),sin(t*3.3+h.x*6.28))*.05*k;
        fill=1.-ion*(h.y<.36?.22:.07);
    }else if(awake.route<3.5){
        // Printed courses: every third row stands proud and the bands climb row by row.
        vec3 a=abs(out3),dir=a.x>a.y&&a.x>a.z?vec3(sign(out3.x),0.,0.):a.y>a.z?vec3(0.,1.,0.):vec3(0.,0.,sign(out3.z));
        float tick=t*4.,row=floor(rest.y)-floor(tick),u=1.-fract(tick);
        float band=step(mod(row,3.),.5),next=step(mod(row-1.,3.),.5);
        push=dir*k*(.12+.34*mix(band,next,1.-u*u*u*u*u));
        heat=k*mix(.15,1.,band);
        fill=mix(1.,1.04,k);
    }else if(awake.route<4.5){
        // Living tissue: the grains swell with the heartbeat and lean with the current.
        float wave=castBeat(t-abs(rest.y-18.)*.012-h.x*.04),sway=sin(t*3.4-rest.y*.42+h.y*1.3);
        push=out3*k*(.14+.41*wave+.14*sway)+vec3(sway,0.,cos(t*2.7+rest.y*.5))*.07*k;
        fill=mix(1.,1.06+.13*wave,k);
        heat=k*wave;
    }else{
        push=out3*k*.17*(1.+sin(t*2.+h.x*6.28));
        fill=mix(1.,1.05,k);
    }
    // Back to the body's own axes, then along with the limb.
    push=castRot(turned,vec3(-push.x,push.y,-push.z))*size;
    vertex=center+(vertex-center)*mix(1.,fill,step(.02,ion))+push;
    vec3 at=vec3(-vertex.x,vertex.y,-vertex.z)/16.,eye=Eye.xyz,f=vec3(-faceNormal.x,faceNormal.y,-faceNormal.z);
    float skin=step(dot(box,abs(f))-.6,dot(rest-mid,f));
    castAt=vec4(at,ion);
    castEye=vec4(vec3(-eye.x,eye.y,-eye.z)-at,heat);
    castNor=vec4(-n.x,n.y,-n.z,h.z);
    castCut=vec4(corner,person>.5?skin:1.);
    castMode=vec4(awake.route+8.*awake.hdr,awake.amount,awake.day,t);
}
// In the player's own view the arms of the same body stand where the eye finds them. The moves are
// composed for a slightly smaller body, and the hands follow most of the gaze.
bool castArm(float part){return part==2.||part==3.;}
void castOwnView(inout vec3 center,inout vec3 vertex,inout vec3 n){
    mat2 nod=turn(-awake.look.x*.72);
    // Bring resting wrists inside the narrower in-world FOV without moving the actual camera.
    vec3 eye=vec3(0.,25.92,0.),rise=eye+vec3(0.,1.45,-2.)-vec3(0.,15.*(1.-smoothstep(0.,1.,awake.amount)),0.);
    center=center*.9375-eye;
    vertex=vertex*.9375-eye;
    center.yz=nod*center.yz;
    vertex.yz=nod*vertex.yz;
    n.yz=nod*n.yz;
    center+=rise;
    vertex+=rise;
}
