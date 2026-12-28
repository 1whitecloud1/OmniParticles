// Tools of the first three awakenings in the main world. Their grain is the one of the recorded
// stage, voxel_morph_stage_grain.h, laid out live around the player. Colours are linear radiance;
// whatever exceeds one feeds the bloom of the caster.
float back2(float u){return u*u*(2.70158*u-1.70158);}
float outExpo(float u){return u>=1.?1.:1.-exp2(-10.*max(0.,u));}
float inExpo(float u){return u<=0.?0.:exp2(10.*min(1.,u)-10.);}
float inOutSine(float u){return .5-.5*cos(PI*u);}
float inOutCubic(float u){return u<.5?4.*u*u*u:1.-4.*inCubic(1.-u);}
vec4 qlerp(vec4 a,vec4 b,float u){return normalize(a+(b*(dot(a,b)<0.?-1.:1.)-a)*u);}
vec4 rx(float a){return qaxis(vec3(1.,0.,0.),a);}
vec4 ry(float a){return qaxis(vec3(0.,1.,0.),a);}
vec4 rz(float a){return qaxis(vec3(0.,0.,1.),a);}
// Point k of n spread evenly over the unit sphere.
vec3 fib(float k,float n){
    float y=1.-(k+.5)/n*2.,a=2.39996323*k,r=sqrt(max(0.,1.-y*y));
    return vec3(cos(a)*r,y,sin(a)*r);
}
// The effects of an action only live while its pose does; idle time never reaches them.
float primaryAge(){return actionId()==1.?tOne:-1.;}
float secondaryAge(){return actionId()==2.?tTwo:-1.;}
float finaleAge(){return actionId()==3.?hold:-1.;}
// Nothing may stand like a plate before the lens.
float nearBy(vec3 p,float a,float b){return .3+.7*smoothstep(a,b,length(p-eye));}
// How the shape folds back into the waist when the awakening is over.
float folded(){return 1.-ramp(.02,.62,tOut);}
#ifdef VM_FLAKE
#moj_import <omniparticles:awakening/stage_organ.glsl>
#moj_import <omniparticles:awakening/stage_grain.glsl>
// Families of grains. A wing lets two of six stream along its axis, a claw all of them; dust
// spreads its six along the axis and becomes a line; there `stretch` is the length of each flake.
#define WING 0.
#define HALO 1.
#define CLAW 2.
#define DUST 3.
// Six flakes belong to one place. idx counts flakes and stays with its place for good. `phase` is
// the place along its organ, `ticks` the time since an impulse, below zero none.
void mote(float idx,float phase,float ticks,vec3 at,vec3 axis,float size,float family,float scatter,float stretch,vec3 paint,float power,float fade,vec2 dg){
    if(size<.0006||fade<.001||power<.001)return;
    float place=floor(idx/6.),face=idx-6.*place,len,wide;
    vec3 dir=axis,radiance;
    relicGrain(vec4(place,size,family,fade),vec3(phase,scatter,stretch),face,paint,power,ticks,vmT,eye,0.,at,dir,len,wide,radiance);
    float z=dot(at-eye,axisZ);
    if(z<.13||wide<=0.)return;
    if(family>2.5&&stretch>0.){dir=axis;len=max(len,stretch);}
    // Half a diagonal against the size of a pixel. Far away the grains thin out, they do not shimmer.
    float half2=.707*wide,least=.85*z*.00185/focal;
    if(half2<least){
        if(flakeSeed*least>half2)return;
        len*=least/half2;
        wide*=least/half2;
    }
    gl_Position=clipOf(at+sparkCorner(dir,len,wide,dg));
    vQuad=vec4(dg,0.,0.);
    vRGB=vec4(radiance,0.);
}
void mote(float idx,vec3 at,vec3 axis,float size,float family,float scatter,float stretch,vec3 paint,float power,float fade,vec2 dg){
    mote(idx,fract(floor(idx/6.)*.0317),-1.,at,axis,size,family,scatter,stretch,paint,power,fade,dg);
}
// A lit wire between two points; w is its full width.
void wire(vec3 a,vec3 b,float w,vec3 light,vec2 dg){
    if(w<=.0004||dot(light,light)<.0000001)return;
    spriteLine(a,b,w*.55*smoothstep(.2,1.1,dot((dg.x<0.?a:b)-eye,axisZ)),dg);
    vQuad=vec4(dg,1.,0.);
    vRGB=vec4(light,0.);
}
// A short streak, centred, with the length L along d.
void streak(vec3 p,vec3 d,float L,float w,vec3 light,vec2 dg){
    float l=length(d);
    if(l<.00001)return;
    d*=.5*L/l;
    wire(p-d,p+d,w,light,dg);
}
// The cross a lens draws over a point: lines 0..5 across, each longer and thinner, 6..8 upright.
// A line too weak to outshine the sky would stand dark before it; it shrinks away instead.
void spark(float i,vec3 p,float r,vec3 light,vec2 dg){
    float k=i<5.5?i+1.:i-5.;
    light*=1.16*pow(k,-1.5);
    r*=smoothstep(.12,.55,max(light.r,max(light.g,light.b)));
    if(i<5.5)streak(p,axisX,r*k*.60,r*.044/k,light,dg);
    else streak(p,axisY,r*k*.21,r*.013,light*.8,dg);
}
// One of the three visible faces of a small box: a matt body, a glow, bright edges.
void block(vec3 c,vec4 q,vec3 h,float k,vec3 body,vec3 glow,float rim,vec2 dg){
    float z=dot(c-eye,axisZ);
    if(z<.25||h.x<=.0004)return;
    h*=min(1.,z*.022/max(h.x,max(h.y,h.z)))*smoothstep(.25,1.4,z);
    vec3 p,n,l;
    boxFace(c,q,h,k,dg,p,n,l);
    gl_Position=clipOf(p);
    float lit=mix(.12,.50,dayLight)*(.72+.28*n.y)+mix(.12,1.05,dayLight)*max(0.,dot(n,ARENA_SUN));
    vQuad=vec4(dg,2.,rim);
    vRGB=vec4(body*lit+glow*(.72+.20*n.y+.08*n.x),0.);
}
// Splinters thrown from one place: ballistic streaks that die within a second.
void debris(float i,vec3 p,float t,float force,float grav,vec3 light,vec2 dg){
    vec4 h=h14(i*1.93+181.);
    float u=t-.07*h.x;
    if(u<0.||t>.99)return;
    float a=h.y*TAU,v=force*(.16+.93*h.z);
    vec3 d=vec3(cos(a)*v,(.03+.76*h.w)*v-grav*u,sin(a)*v);
    p+=d*u;
    if(length(p-eye)<.48)return;
    streak(p,d,(.045+.3*u)*v*.17,.008+.014*h.x,light*(1.-smoothstep(.11,.77,u))*(.45+2.*h.x),dg);
}
// Threads that wind from one place to another, 32 pieces each. The first is the bright one.
void strand(float s,vec3 a,vec3 b,float width,vec3 c,vec3 hot,float power,vec2 dg){
    if(power<.01)return;
    float j=floor(s/32.),u=(s-32.*j)/32.,w=u+.03125,p=j*2.4-4.*vmT;
    vec3 v=b-a,d=v/max(.01,length(v)),r=normalize(vec3(-d.z,.0001,d.x)),t=cross(d,r);
    width*=.24+.76*h11(j+31.);
    vec2 e=vec2(sin(p+5.3*u),cos(p+5.3*u))*sin(PI*u)*width,f=vec2(sin(p+5.3*w),cos(p+5.3*w))*sin(PI*w)*width;
    wire(a+v*u+r*e.x+t*e.y,a+v*w+r*f.x+t*f.y,j<.5?.028:.012,(mod(j,4.)<.5?hot:c)*power*(j<.5?1.02:.39),dg);
}
// Edge i of the twelve edges of a turned cube with the half size r.
void cubeEdge(float i,vec3 c,float r,vec4 q,float w,vec3 light,vec2 dg){
    vec3 a,b;
    edgeOf(i,a,b);
    wire(c+qrot(q,a*r),c+qrot(q,b*r),w,light,dg);
}
#endif
#ifdef VM_LIGHT
// The long horizontal flare of a lens over a small heart of light.
void flare(vec3 p,float wide,float tall,vec3 color,float power,vec2 dg){
    tube(p-axisX*wide,p+axisX*wide,tall,color,power,0.,dg);
}
#endif
