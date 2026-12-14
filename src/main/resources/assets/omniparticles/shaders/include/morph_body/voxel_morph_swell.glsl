// The surplus storm of one micro body, shared by the morph proxy and the grain body.
// The same 1,728 grains change roles by stage; effect grains are borrowed from the unseen
// interior first, so a swollen body keeps a closed surface.
// code: stage (0-4) + 8 * high-pressure + 16 * free core; two 12-bit block colours.
// Field order mirrors client/swell.py. Needs voxel_morph_grain.h.
// Imported before this header by morph_body.vsh.
struct Swell {
    float stage, compressed, core;
    vec3 inkA, inkB;
};
Swell gSwell=Swell(0.,0.,0.,vec3(0.),vec3(0.));

vec3 swellColour(float word) {
    return mod(floor(word/vec3(256.,16.,1.)),16.)/15.;
}
void setSwell(float code, float colours) {
    gSwell.stage=mod(code,8.);
    gSwell.compressed=mod(floor(code/8.),2.);
    gSwell.core=floor(code/16.);
    gSwell.inkA=swellColour(mod(colours,4096.));
    gSwell.inkB=swellColour(floor(colours/4096.));
}
// Only the intrinsic bodies swell: human, compact forms, swarm and the flat pool.
bool swellForm(float form, float tile) {
    return gSwell.stage>.5 && (form<3.5 || (form==6. && tile<0.));
}
// x: height of the core, y: top of the body, z: its front face; model pixels.
vec3 swellFrame(float form, float tile) {
    if (form<1.5) return vec3(19.,32.,-2.);
    if (form==6.) return vec3(1.5,4.,-6.);
    if (form>2.5) return vec3(10.,20.,-7.);
    if (tile<.5 || tile==18.) return vec3(8.,16.,-8.);
    if (tile==3. || tile==7. || tile==8. || tile==11.) return vec3(15.,26.,-1.);
    if (tile==1. || tile==15.) return vec3(6.2,12.,-6.5);
    if (tile==5. || tile==10. || (tile>=12. && tile<=14.) || tile==19. || tile==20.) return vec3(12.,20.,-2.);
    return vec3(3.,7.,-6.);
}
// Rest cells with a neighbour on every side.
bool swellInterior(Grain g) {
    vec3 r=g.rest;
    if (g.part<.5) return max(max(abs(r.x),abs(r.y-28.)),abs(r.z))<3.;
    if (g.part<1.5) return abs(r.z)<1. && abs(r.x)<3.;
    float side=g.part<3.5 ? 6. : 2.;
    return abs(abs(r.x)-side)<1. && abs(r.z)<1.;
}
// 1 rising star, 2 accretion core, 3 spiral stream, 4 pressure spark,
// 5 footprint, 6 storm eye, 7 breathing chest core; 0 plain body.
float swellRole(Grain g) {
    float s=gSwell.stage;
    if (s<.5) return 0.;
    if (swellInterior(g)) {
        if (g.part<.5) {
            // Three interior cells light the brow without stripping the face.
            if (s>3.5 && g.rest.z==-2.5 && ((g.rest.y==28.5 && abs(g.rest.x)==1.5) ||
                (g.rest.y==30.5 && g.rest.x==.5))) return 6.;
            // Keep the same stars across stages. Unused grains rejoin the body.
            float slot=mod(g.id,29.);
            if (slot<2.) return 1.;
            if (gSwell.compressed>.5 && slot==2.) return 4.;
            if (s>3.5 && slot==3.) return 5.;
        } else if (g.part<1.5) {
            if (s>1.5 && mod(g.id,9.)<1.) return 2.;
        } else if (s>2.5 && mod(g.id,13.)<1.) {
            return 3.;
        }
        return 0.;
    }
    if (s<1.5 && g.part==1. && length((g.rest-vec3(0.,19.,-1.5))*vec3(1.,.8,1.4))<2.5) return 7.;
    return 0.;
}
// Applied to the unscaled pose; the caller scales the body afterwards.
void swellPose(inout Pose p, Grain g, Motion m, float form, float tile, vec3 origin) {
    float s=gSwell.stage;
    if (s<.5) return;
    vec3 frame=swellFrame(form,tile);
    float t=m.clock, role=swellRole(g);
    bool followsBody=role<.5 || role>6.5;
    if (followsBody) {
        p.center-=origin;
        p.halfSize*=1.12;
        if (s>2.5) {
            // An inverted cone: pinched at the feet, flared at the shoulders, wound by the vortex.
            float h=clamp(p.center.y/frame.y,0.,1.2);
            float twist=(h-.55)*.5+.2*sin(h*7.-t*3.2);
            p.center.xz*=s>3.5 ? mix(.56,1.46,h) : mix(.64,1.34,h);
            p.center.xz=turn(twist)*p.center.xz;
            p.halfSize*=mix(.92,1.14,h);
            p.angles.y+=twist;
        }
    } else if (role<1.5) {
        // Two open wakes beside the silhouette. No loop through the face or
        // the centre of a school of fish. Shrink to zero before drifting back.
        float q=fract(g.seed.z+t*(.19+.08*g.seed.y));
        float side=g.seed.x<.5 ? -1. : 1.;
        float reach=form==3. ? 12. : (frame.y<8. ? 6. : 9.);
        float drift=sin(q*3.14159);
        p.center=vec3(side*(reach+3.8*g.seed.y+1.6*drift),
                      frame.y*(.22+.72*q)+1.6*q,
                      2.+(fract(g.seed.x*2.)-.5)*14.+3.*drift);
        p.center.xz+=m.trail*(3.+6.*q);
        p.halfSize=vec3((.48+.52*g.seed.y)*drift);
    } else if (role<2.5) {
        float radius=.45+2.55*fract(g.seed.x*5.37+g.seed.z*2.11);
        float angle=g.seed.z*TAU+t*(1.75-.32*radius);
        p.center=vec3(cos(angle)*radius,frame.x+sin(angle)*radius,frame.z-.7-.4*sin(angle*2.+radius));
        p.halfSize=vec3(.64-.07*radius);
    } else if (role<3.5) {
        float lift=fract(g.seed.y+t*(.2+.08*g.seed.x));
        float angle=g.seed.z*TAU+t*1.1+lift*3.6;
        float radius=mix(6.,13.,lift);
        p.center=vec3(cos(angle)*radius,lift*frame.y*1.05,sin(angle)*radius);
        p.halfSize=vec3(.74*sin(lift*3.14159));
    } else if (role<4.5) {
        float q=fract(t*.65+g.seed.y*7.);
        vec3 ray=normalize(vec3(g.seed.z-.5,g.seed.y-.5,fract(g.seed.x*13.)-.5)+.001);
        p.center=vec3(0.,frame.x,0.)+ray*(5.+10.*q);
        p.halfSize=vec3(.66*sin(q*3.14159));
    } else if (role<5.5) {
        // A few sparks behind the feet, extinguished between steps.
        float step_=fract(m.stride/3.14159265);
        float walk=smoothstep(.04,.2,m.speed);
        p.center=vec3((g.seed.z-.5)*12.,.5+.7*g.seed.y,2.+8.*step_);
        p.halfSize=vec3(.68*sin(step_*3.14159)*walk);
    } else {
        bool brow=g.rest.y>29.;
        float level=form<1.5 ? 28.5 : frame.y+.6;
        p.center=vec3(brow ? 0. : sign(g.rest.x)*2.25,level+(brow ? 2.35 : 0.),
                      form<1.5 ? -6.4 : frame.z-1.);
        p.halfSize=vec3(brow ? 1.42 : 1.02);
    }
    if (gSwell.compressed>.5) {
        // Held tight: a gentler squeeze on the core and a slow breath of tension. The grains
        // may be seen going in and out of doorways all day, so they must not shake.
        if (role<.5 || role>5.5) {
            p.center.xz*=.92;
            p.center.y*=.97;
            p.halfSize*=1.03;
        } else p.halfSize*=.78;
        p.center+=sin((g.seed.zxy*9.+t*vec3(3.7,4.3,4.1))*TAU)*.06;
    }
    if (followsBody) p.center+=origin;
}
// Return true only for stars. Body surfaces and the chest pulse stay solid.
vec3 swellTone(float coat, float seed) {
    return stormTone(coat==7. ? gSwell.core : coat,seed,coat==7.);
}
bool swellInk(inout vec3 color, inout float keep, inout float glow, Grain g, float clock, float coat) {
    float s=gSwell.stage;
    if (s<.5) return false;
    float role=swellRole(g);
    vec3 ink=swellTone(coat,g.seed.y);
    vec3 pale=mix(ink,vec3(1.),.63);
    if (role>.5 && role<6.5) {
        keep=0.;
        color=role>5.5 ? mix(ink,pale,.6) : ink;
        glow=1.;
        return true;
    }
    if (s>1.5 && fract(g.seed.y*7.13+g.seed.z*3.7)<.15) {
        // Swallowed blocks remain visible through the coat as flecks.
        vec3 debris=mix(gSwell.inkA,gSwell.inkB,step(.5,fract(g.seed.x*9.)));
        float weight=coat>.5 ? .32 : 1.;
        color=mix(color,debris*(.77+.44*g.seed.y),weight);
        keep*=1.-weight;
    }
    if (s>3.5) {
        color=mix(color,ink*.24,coat>.5 ? .44 : .74);
        keep*=.2;
        float vein=step(.84,fract(sin(dot(floor(g.rest/2.),vec3(12.9898,78.233,37.719)))*43758.5453));
        if (vein>.5) {
            float beat=.5+.5*sin(clock*3.+g.rest.y*.4);
            color=mix(ink,pale,beat*.45);
            keep=0.;
            glow=.55+.45*beat;
        }
    } else if (s>2.5) {
        color=mix(color,ink*.68,.24);
        keep*=.76;
    }
    if (role>6.5) {
        float breathe=.5+.5*sin(clock*2.4);
        float heart=1.-smoothstep(.5,2.5,length(g.rest.xy-vec2(0.,19.)));
        color=mix(color,mix(ink,pale,heart),.32+.32*breathe);
        keep=0.;
        glow=.35+.55*breathe*(.4+.6*heart);
    }
    if (gSwell.compressed>.5 && fract(g.seed.x*11.7+g.seed.y*5.3)>.92) {
        float pulse=.5+.5*sin(clock*4.5+g.rest.y*.6+g.seed.x*6.);
        color=mix(color,mix(ink,pale,.65),.45+.35*pulse);
        keep*=.45;
        glow=max(glow,.45+.4*pulse);
    }
    return false;
}
