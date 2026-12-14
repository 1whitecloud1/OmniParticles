// Wing joints in the artist's plane (+x outboard, +y up, +z behind the player).
struct Wing {
    float side, lift, fold, sweep, shield, scale;
    vec3 root;
};
struct WingJoint {
    vec2 pivot;
    float bend, sweep, twist;
    bool moving;
};

float wingAngle(float word, float stride, float range_) {
    float value=field(word,stride,range_);
    return (value-step(range_*.5,value)*range_)*.01745329252;
}

bool wingBeating(vec4 data) {
    return data.w!=0. || data.z>=1024. || data.y>=65536.;
}

// The last nine bits of the skill word blend the whole rig, not just the wings.
float wingSpread(Frame f) { return field(f.state,32768.,32.)/31.; }
float wingBank(Frame f) { return (field(f.data.y,32.,32.)-15.)/15.; }
float wingPitch(Frame f) { return field(f.data.z,4.,256.)/255.*2.-1.; }

// The flagged five-bit field carries dash ticks 0..20, or cruise intensity 21..31.
float wingDriveCode(Frame f) {
    return field(f.data.z,2.,2.)>.5 ? field(f.state,4.,32.) : -1.;
}
float wingLean(Frame f, float air) {
    return -air*clamp(.18+.86*field(f.state,1048576.,16.)/15.+.46*wingPitch(f),.06,1.37);
}

void flyingBody(inout Look look, Grain g, Frame f, bool onWing, float air) {
    float drive=field(f.state,1048576.,16.)/15.;
    float lean=wingLean(f,air);
    float bank=wingBank(f)*.51*air;
    if (onWing) {
        // The shoulder follows the spine, but the outer fan still presents its face to the air.
        float counter=-.44*lean*smoothstep(5.,19.,abs(look.center.x));
        look.center.yz=turn(counter)*(look.center.yz-vec2(21.4,2.8))+vec2(21.4,2.8);
    } else {
        if (g.part<.5) {
            // Keep the head up around the neck as the torso tips into the slipstream.
            look.center.yz=turn(-.78*lean)*(look.center.yz-vec2(24.,0.))+vec2(24.,0.);
            look.angles.x-=.78*lean;
        } else if (g.part>1.5) {
            float side=g.rest.x>0.?1.:-1.;
            bool arm=g.part<3.5;
            vec3 pivot=arm?vec3(side*6.,23.,0.):vec3(side*2.,12.,0.);
            float open=side*air*(arm?.77-.41*drive:.09);
            float trail=air*(arm?-.45:-.15+side*.12+.07*sin(f.time*4.+side));
            vec3 limb=look.center-pivot;
            limb.xy=turn(open)*limb.xy;
            limb.yz=turn(trail)*limb.yz;
            look.center=pivot+limb;
            look.angles.x+=trail;
            look.angles.z+=open;
        }
    }
    // Rotate the two shoulder sockets, back ornament and pilot about the same centre.
    look.center.y-=16.;
    look.center.yz=turn(lean)*look.center.yz;
    look.center.xy=turn(bank)*look.center.xy;
    look.center.y+=16.;
    look.angles.x+=lean;
    look.angles.z+=bank;
}

// Small resting movements follow the mass of each silhouette.
float wingBreath(float el, float side, float time) {
    if (el<.5) return .05*sin(time*1.7);
    if (el<1.5) return side>0. ? .038*sin(time*1.4) : .073*sin(time*2.1);
    if (el<2.5) return .045*sin(time*2.6);
    if (el<3.5) return .025*smoothstep(.55,.95,sin(time*2.3));
    if (el<4.5) return .075*sin(time*3.9)+.022*sin(time*7.8);
    if (el<5.5) return .09*sin(time*1.4);
    return .032*sin(time*1.15);
}

void wingJoints(inout Wing w, out WingJoint joint, vec2 q, float el, vec4 data, float glide, float time) {
    // The client samples the pose once per body. No per-grain keyframe or texture lookup.
    bool glideFlex=glide>0.;
    joint.moving=(wingBeating(data) || glideFlex) && w.shield<.999;
    joint.pivot=vec2(13.,7.);
    joint.bend=0.; joint.sweep=0.; joint.twist=0.;
    if (!joint.moving) return;
    float k=1.-w.shield;
    float lift=wingAngle(data.w,1.,256.)*k;
    float sweep=wingAngle(data.w,256.,256.)*k;
    float wrist=wingAngle(data.w,65536.,256.)*k;
    float tip=wingAngle(data.z,1024.,128.)*k;
    float fan=wingAngle(data.z,131072.,128.)*k;
    float twist=wingAngle(data.y,65536.,256.)*k;
    float radius=length(q), span=smoothstep(4.,36.,radius);
    float outer=smoothstep(8.,26.,radius);
    float upper=smoothstep(-4.,5.,q.y-.10*q.x);
    float wind=glide*k;
    // The tips trail a rolling pressure wave even between power strokes.
    float wave=time*4.3-span*2.8;
    wrist+=wind*.12*sin(wave);
    tip+=wind*.085*cos(wave);
    twist+=wind*.095*sin(wave-.9);
    if (el<.5) {
        // White quills open as a fan, then their ends whip down past the wrist.
        wrist+=fan*(upper-.45);
        tip+=wind*.11*sin(time*3.-span*2.);
    } else if (el<1.5) {
        joint.pivot=vec2(12.,7.);
        if (w.side>0.) {
            // Ice breaks into a fan of small facets behind the leading edge.
            wrist=.74*wrist+fan*(upper-.5)*.42;
            twist*=.62;
            tip+=fan*.24*span;
        } else {
            // The flame rises later and curls back over its own leading edge.
            lift=mix(lift,wrist,.34);
            wrist+=fan*.62+.105*span*sin(time*7.-span*4.);
            twist+=wind*.16*sin(time*4.-span*3.);
        }
    } else if (el<2.5) {
        // Two obsidian blades work in opposition about the shoulder.
        joint.pivot=vec2(10.,mix(-3.,5.,upper));
        lift=mix(-.45*lift+.74*fan,lift,upper);
        sweep*=mix(-.38,1.,upper);
        wrist*=mix(-.55,1.,upper);
        tip+=wind*.09*(2.*upper-1.)*sin(time*3.6);
    } else if (el<3.5) {
        // Two rigid links pivot at the red hub; keep their plates flat.
        joint.pivot=vec2(12.,5.);
        outer=smoothstep(10.,16.,q.x);
        wrist+=fan*.18;
        twist=0.;
    } else if (el<4.5) {
        // Tall butterfly forewings clap behind the body. Hindwings open a beat later.
        joint.pivot=vec2(8.,mix(-5.,11.,upper));
        lift=mix(.74*wrist,lift,upper);
        sweep=sweep*mix(.64,1.,upper)+wind*.13*sin(time*5.2);
        wrist=.36*wrist+fan*(upper-.5);
    } else if (el<5.5) {
        // The blue fins hang down. Their crest rolls out across a twisting membrane.
        joint.pivot=vec2(10.,-8.);
        lift=mix(lift,wrist,.43*span*span);
        wrist+=wind*.23*sin(time*3.5-span*3.2);
        twist+=fan*(1.-span)+wind*.13*cos(time*3.5-span*3.2);
    } else {
        // The amber rings move as linked plates, with the outer lock catching last.
        float last=smoothstep(23.,29.,q.x);
        joint.pivot=mix(vec2(9.,5.),vec2(22.,12.),last);
        outer=smoothstep(6.,14.,q.x);
        wrist+=last*fan;
        tip*=mix(.45,1.,last);
        twist*=last;
    }
    w.lift+=lift;
    w.sweep+=sweep;
    joint.bend=wrist*outer;
    joint.sweep=tip*outer;
    joint.twist=twist*span;
}

vec3 wingPoint(Wing w, WingJoint joint, vec2 q, float depth) {
    if (joint.moving) {
        vec3 local=vec3(q-joint.pivot,depth);
        local.yz=turn(joint.twist)*local.yz;
        local.xy=turn(joint.bend)*local.xy;
        local.xz=turn(joint.sweep)*local.xz;
        q=local.xy+joint.pivot;
        depth=local.z;
    }
    q*=w.scale;
    q.x*=w.fold;
    q=turn(w.lift)*q;
    float x=q.x*cos(w.sweep)*w.side, z=q.x*sin(w.sweep)+depth;
    float a=w.side*w.shield*2.05;
    return w.root+vec3(x*cos(a)+z*sin(a), q.y-w.shield*abs(q.x)*.16, -x*sin(a)+z*cos(a));
}

// A small sample from the surviving outer vanes peels off into the slipstream.
// Counter the body's lean so the wake travels aft instead of shooting upwards.
void wingSlip(inout Spark d, inout vec3 at, inout vec3 along, Frame f, float el,
              float side, float i, float rush) {
    float span=length(d.q);
    if (span<15.) return;
    vec3 seed=spread(i,7.3);
    float shimmer=.5+.5*sin(span*.47-f.time*14.);
    float ink=el==1. && side<0.?2.:1.;
    d.color=mix(d.color,wingTone(el,ink),.25*rush*shimmer);
    if (seed.x>.096) return;
    float t=fract(f.time*(1.85+.6*seed.y)+seed.z);
    float lean=wingLean(f,wingSpread(f))*(1.-.44*smoothstep(5.,19.,abs(at.x)));
    float wave=sin(t*6.+seed.z*TAU);
    vec3 line=vec3(side*(.065+.08*wave),sin(lean),cos(lean));
    if (el==5.) line.x+=.12*side*wave;
    if (el==3.) line.x=side*.035;
    at+=line*(rush*t*(24.+20.*seed.y));
    along=mix(along,line,rush);
    float fade=sin(TAU*.5*t);
    float len=(el==4.?1.8:el==3.?9.:5.8)*(.6+.6*seed.z);
    d.len=mix(d.len,len*fade,rush);
    d.wide=mix(d.wide,(el==4.?1.25:.62)*fade,rush);
    d.color=mix(d.color,wingTone(el,seed.z<.32?0.:ink),.88*rush);
    d.glow=1.;
}
