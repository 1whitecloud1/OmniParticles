// Living mob deformations run after the atlas and joint transforms, in model pixels.
vec3 mobRadial(float cycle) {
    return vec3(cos(cycle*TAU),0.,sin(cycle*TAU));
}

void mobImpact(inout Pose p, inout vec3 ink, Grain g, vec4 contact) {
    float age=mod(contact.w,2.);
    float power=mod(floor(contact.w/2.),16.)/15.;
    float entry=floor(contact.w/32.)/15.;
    if (entry>=1. && (age>=1. || power<=0.)) return;
    vec3 delta=p.center-contact.xyz;
    float radius=length(delta);
    float ring=1.-smoothstep(.1,4.8,abs(radius-44.*entry));
    float flash=ring*(1.-smoothstep(.75,1.,entry));
    vec3 outward=normalize(delta+g.seed-.5);
    p.center+=outward*flash*1.1;
    ink=mix(ink,vec3(.52,1.,.98),flash*.76);
    float hit=sin(3.14159*age)*(1.-age)*power;
    float local=1.-smoothstep(2.,14.,radius);
    vec3 recoil=normalize(vec3(-contact.x,.7,-contact.z));
    p.center+=recoil*hit*(1.+local*4.);
    if (g.seed.z<.25 && local>0.) {
        p.center+=hit*local*(outward*18.+vec3(0.,8.,0.));
        p.angles+=hit*local*(g.seed-.5)*12.;
        p.halfSize=mix(p.halfSize,vec3(.44),hit*local);
    }
    ink+=vec3(1.,.45,.24)*hit*local;
}

void mobPeel(inout Pose p, inout vec3 ink, Grain g, vec4 pull, vec3 focus, float clock) {
    // A stable ordering leaves recognizable patches and a bright, broken rim.
    float threshold=.96*g.seed.x+.04*g.seed.y;
    float gap=pull.w-threshold;
    float rim=1.-smoothstep(0.,.035,abs(gap));
    ink=mix(ink,vec3(.48,1.,.95),.64*rim);
    if (gap<0.) return;
    if (dot(pull.xyz,pull.xyz)>.01 && g.seed.z<.32) {
        float f=fract(clock*1.72+g.seed.y);
        float arc=sin(3.14159*f);
        vec3 start=mix(p.center,focus,.52);
        vec3 axis=normalize(pull.xyz-start+vec3(.001));
        vec3 curl=cross(axis,mobRadial(g.seed.z+1.65*f));
        p.center=mix(start,pull.xyz,f)+arc*(curl*(1.+6.*g.seed.y)+vec3(0.,4.,0.));
        p.halfSize=vec3((.34+.42*g.seed.z)*smoothstep(0.,.12,f)*(1.-smoothstep(.8,1.,f)));
        p.angles+=vec3(5.,8.,3.)*f;
        ink=ink*1.25+vec3(.06,.14,.13);
    } else if (g.seed.z>.92 && pull.w>.30) {
        float beat=.5+.5*sin(10.*clock);
        p.center=mix(vec3(0.,max(3.,focus.y),0.),p.center,.13+.06*beat);
        p.halfSize=vec3(.36+.16*beat);
        ink=mix(ink,vec3(.34,1.,.92),.74);
    } else {
        p.halfSize*=1.-smoothstep(0.,.05,gap);
    }
}

void mobGiant(inout Pose p, inout vec3 ink, Grain g, vec4 source, float age, float size) {
    float rise=smoothstep(0.,.8,age);
    if (age<1. && g.seed.y<.32 && dot(source.xyz,source.xyz)>.01) {
        float t=smoothstep(.42*g.seed.x,.56+.42*g.seed.x,age);
        p.center=mix(source.xyz,p.center,t)+mobRadial(t+g.seed.z)*9.*sin(3.14159*t);
        p.halfSize=mix(vec3(.52),p.halfSize,t);
        ink+=vec3(.16,.63,.68)*(1.-t);
    }
    float pulse=clamp(source.w/.5,0.,1.);
    float slam=sin(3.14159*pulse)*(1.-pulse);
    p.center.y*=1.-slam*.27;
    p.center.xz*=1.+slam*.14;
    float halo=rise*smoothstep(1.,2.,size);
    if (g.seed.x<.065) {
        vec3 path=mobRadial(g.seed.y+age*.42);
        vec3 orbit=path*(16.+6.*g.seed.z)+vec3(0.,16.+5.*path.x,0.);
        if (source.w>=0. && source.w<.5 && g.seed.x<.047) {
            orbit=mix(orbit,path*(9.+40.*pulse)+vec3(0.,1.4+g.seed.z,0.),smoothstep(0.,.16,pulse));
            orbit=mix(orbit,path*18.+vec3(0.,16.+5.*path.x,0.),smoothstep(.77,1.,pulse));
        }
        p.center=mix(p.center,orbit,halo);
        p.halfSize=mix(p.halfSize,vec3(.54+.54*g.seed.z),halo);
        p.angles+=vec3(3.,5.,2.)*age*halo;
        ink=mix(ink,vec3(1.,.67,.18)+vec3(.4)*g.seed.z,halo*.85);
    }
}
