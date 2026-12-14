// Trait 12: a still hologram while the eye swarm is away, and the 0.65 s collapse.
// state: claimed(1) | phase(3) 0 ready 1 scouting 2 transfer | transfer progress(8)
// data.xyz: offset from the body to the swarm
void scoutBody(inout Look look, Grain g, Frame f, bool borrowed) {
    bool claimed=field(f.state,1.,2.)>.5;
    float phase=field(f.state,2.,8.);
    float q=field(f.state,16.,256.)/255.;
    float time=f.time;
    if (claimed && borrowed) {
        look.owned=true;
        look.gone=true;
        return;
    }
    if (phase<.5) return;
    vec3 goal=f.data.xyz;
    // The body keeps its present shape; only the human lattice is perfectly still.
    vec3 home=f.form<.5?g.rest:look.center;
    vec3 size=f.form<.5?g.halfSize:look.halfSize;
    if (phase<1.5) {
        // No breathing: the body hangs 1.5 px up behind an ice-blue scan.
        look.center=home+vec3(0.,1.5+.14*sin(time*1.4),0.);
        look.halfSize=size*.93;
        look.angles=vec3(0.);
        float scan=pulseAt(fract(g.rest.y/34.-time*.55),.5,.035);
        look.color=mix(look.color,vec3(.5,.86,1.),.5+.5*scan);
        look.skin*=.55*(1.-scan);
        look.glow=max(look.glow,.28+.72*scan);
        look.alpha=.78+.22*scan;
        if (g.part==0. && g.rest.z<-3. && abs(g.rest.y-28.)<1.2 && abs(g.rest.x)<3.) {
            look.color*=.24;   // the eyes dim
            look.skin=0.;
            look.glow=0.;
        }
        return;
    }
    if (q<.385) {
        // Feet to head, behind a white-gold cut line.
        float front=q/.385*37.;
        float taken=clamp((front-g.rest.y)/7.,0.,1.);
        float cut=pulseAt(g.rest.y,front,1.1);
        look.center=mix(look.center,goal+(g.seed-.5)*4.,taken*taken);
        look.halfSize*=1.-.38*taken;
        look.color=mix(look.color,vec3(1.,.94,.68),max(cut,taken*.7));
        look.skin*=1.-max(cut,taken);
        look.glow=max(look.glow,max(cut,taken*.6));
    } else if (q<.692) {
        float w=(q-.385)/.307;
        float along=fract(g.seed.x+w*.9);
        float coil=along*TAU*2.5+time*12.+g.seed.y*.8;
        float radius=1.1+3.4*along*(1.-w);
        look.center=goal+vec3(cos(coil)*radius,(along-.5)*15.*(1.-w*.8),sin(coil)*radius);
        look.stretch=vec3(-sin(coil),.35,cos(coil))*.9;
        look.halfSize=vec3(.4);
        look.color=mix(vec3(.42,.92,1.),vec3(1.,.88,.45),along);
        look.skin=0.;
        look.glow=1.;
    } else {
        float w=(q-.692)/.308;
        float snap=smoothstep(.55,.98,w);
        float coil=((1.-snap)*3.6+g.seed.x*.7)*(1.-snap);
        vec3 local=home-vec3(0.,16.,0.);
        vec3 wide=local*mix(1.3,1.,snap);
        wide.xz=turn(coil)*wide.xz;
        look.center=mix(goal,vec3(0.,16.,0.)+wide,smoothstep(0.,.5,w));
        look.halfSize=size*mix(.6,.93,snap);
        look.color=mix(look.color,vec3(.5,.94,1.),1.-snap);
        look.skin*=snap;
        look.glow=max(look.glow,1.-snap);
        if (g.seed.z>.9 && w>.35 && w<.97) {
            // A ground ring marks the arrival.
            float radius=3.+14.*smoothstep(.35,.97,w), around=g.seed.y*TAU;
            look.center=vec3(cos(around)*radius,.35,sin(around)*radius);
            look.halfSize=vec3(.55,.14,.55);
            look.color=vec3(.4,.95,1.);
            look.skin=0.;
            look.glow=1.;
        }
    }
}

