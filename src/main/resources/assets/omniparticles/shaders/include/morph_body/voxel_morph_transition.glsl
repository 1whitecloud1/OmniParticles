// A change of body: the old one crouches, bursts into a streaking vortex, snaps into the new
// one with a bounce and throws a ring along the ground. Every term vanishes at both ends.

// Local progress lets adjacent grains leave and arrive at different moments.
float grainProgress(float a, float b, float phase, Grain g) {
    if (phase<=0. || phase>=1.) return phase;
    float layer = (floor(g.id/(BLOCK_GRID*BLOCK_GRID))+.5)/BLOCK_GRID;
    float bodyHeight = clamp(g.rest.y/32.,0.,1.);
    float delay, spread;
    if (a==6. || b==6.) {
        spread=.56;
        delay=.45*(b==6.?layer:1.-layer)+.11*g.seed.z;
    } else if (a==5. || b==5.) {
        spread=.42;
        delay=.26*(b==5.?bodyHeight:1.-bodyHeight)+.16*g.seed.x;
    } else if (a==3. || b==3.) {
        spread=.50;
        delay=.28*g.seed.x+.22*(b==3.?1.-bodyHeight:bodyHeight);
    } else {
        spread=.46;
        delay=.30*(b==2. || b==4.?bodyHeight:1.-bodyHeight)+.16*g.seed.z;
    }
    return smoothstep(delay,delay+1.-spread,phase);
}

// How hard the change erupts: a new posture ripples, a new size swells, a new body explodes.
float travelForce(float a, float b, float tileA, float tileB, float style) {
    if (style>.5) return .22;
    return a==b && tileA==tileB ? .55 : 1.;
}

// Pull back, rush across, overshoot and settle.
float backEase(float s) {
    float u=2.*s;
    if (u<1.) return .5*u*u*(3.1*u-2.1);
    u-=2.;
    return .5*(u*u*(3.1*u+2.1)+2.);
}

// t is this grain's progress and phase the whole change's. stretch lengthens the grain along
// its flight; glow is how far it burns with the particle light.
Pose travel(float a, float b, Pose source, Pose dest, Grain g, Motion m, float t, float phase,
            float force, out vec3 stretch, out float glow) {
    float ease=mix(t,backEase(t),min(1.,force*1.4));
    Pose p = Pose(mix(source.center,dest.center,ease),mix(source.halfSize,dest.halfSize,t),
                  mix(source.angles,dest.angles,t));
    float wave=sin(3.14159265*t);
    float bulge=wave*force;
    vec3 radial = outward(g.rest.xz,g.seed.x*TAU);
    float reach, rise, turns, pinch=0.;
    if (a==6. || b==6.) {
        // Leap first, then rain into place layer by layer.
        reach=4.+5.*g.seed.y; rise=13.+9.*g.seed.x; turns=1.;
    } else if (a==5. || b==5.) {
        // A low splash round the hull.
        radial = outward((b==5.?dest.center:source.center).xz,g.seed.x*TAU);
        reach=8.+9.*g.seed.z; rise=2.+5.*g.seed.x; turns=0.;
    } else if (a==3. || b==3.) {
        reach=10.+11.*g.seed.y; rise=(g.seed.z-.3)*15.; turns=1.;
    } else if (a==7. || b==7.) {
        // A double helix winds the creature on.
        reach=6.+5.*g.seed.y; rise=2.+4.*g.seed.x; turns=2.;
    } else if (a==0. || b==0.) {
        // The particle skin bursts off the surface and closes again.
        reach=5.+8.*g.seed.y; rise=1.+4.*g.seed.x; turns=0.;
    } else if (b==1.) {
        // Back to the humanoid: gather into a column and fountain upward.
        reach=2.+4.*g.seed.y; rise=6.+10.*g.seed.x; turns=2.; pinch=.55;
    } else {
        reach=8.+8.*g.seed.y; rise=3.+7.*g.seed.x; turns=1.;
    }
    // A whole number of turns, so every grain lands exactly where it belongs.
    if (force<.3) turns=0.;
    else if (force<.9) turns=min(turns,1.);
    p.center.xz*=1.-pinch*bulge;
    p.center+=radial*reach*bulge;
    p.center.y+=rise*force*((a==6. || b==6.) ? sin(3.14159265*pow(t,.6)) : wave);
    if (a==3. || b==3.) p.center.xz+=wave*m.trail*7.;
    float angle=TAU*turns*smoothstep(0.,1.,t);
    p.center.xz=turn(angle)*p.center.xz;
    p.angles+=bulge*(g.seed-.5)*5.;
    p.angles.y-=angle;
    float pop=sin(3.14159265*clamp((t-.84)/.16,0.,1.))*force;
    p.halfSize*=(1.-.24*bulge)*(1.+.42*pop);
    vec3 along=turns>0. ? vec3(-p.center.z,rise*.25,p.center.x) : radial;
    stretch=normalize(along+vec3(.001,0.,0.))*(.6+3.*g.seed.z*g.seed.z)*bulge*wave;
    glow=clamp(bulge*(.2+.65*g.seed.y)+.55*pop,0.,1.);

    // The whole figure crouches before it bursts and bounces as it lands.
    float crouch=phase<.2 ? sin(3.14159265*phase/.2) : 0.;
    float settle=clamp((phase-.76)/.24,0.,1.);
    float bounce=sin(TAU*settle)*(1.-settle);
    vec2 squash=vec2(1.+force*(.13*crouch-.11*bounce), 1.+force*(.22*bounce-.17*crouch));
    p.center.xz*=squash.x; p.halfSize.xz*=squash.x;
    p.center.y*=squash.y; p.halfSize.y*=squash.y;

    // A change of body ends with a ring racing out along the ground.
    float run=clamp((phase-.66)/.34,0.,1.);
    float ring=force>.9 && g.seed.z>.92 ? min(1.,1.7*sin(3.14159265*run)) : 0.;
    if (ring>0.) {
        float bearing=g.seed.x*TAU, radius=7.+24.*(1.-(1.-run)*(1.-run));
        p.center=mix(p.center,vec3(cos(bearing)*radius,.7+1.3*g.seed.y,sin(bearing)*radius),ring);
        p.halfSize=mix(p.halfSize,vec3(.6*(1.-run)+.2),ring);
        stretch=vec3(-sin(bearing),0.,cos(bearing))*3.5*ring*(1.-run);
        glow=max(glow,ring);
    }
    return p;
}

// The particle light a travelling grain burns with.
vec3 travelInk(Grain g) {
    return mix(vec3(.3,.82,1.),vec3(.9,.98,1.),g.seed.x*g.seed.x);
}
