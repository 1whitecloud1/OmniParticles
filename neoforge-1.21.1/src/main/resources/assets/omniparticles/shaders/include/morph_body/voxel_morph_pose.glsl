// Particle body poses shared by the morph and grain-skill shaders.
// A falling humanoid keeps its upper silhouette while the feet lead the descent.
void falling(inout Pose p, Grain g, Motion m, float size) {
    float h = clamp(g.rest.y/32.,0.,1.);
    float fall = m.vertical;
    if (m.impact >= 0.) fall *= 1.-smoothstep(0.,.16,m.impact);
    float stream = fall*(.16+.84*h)*(.18+.82*g.seed.y);
    p.center.y += stream*(4.+14.*h);
    p.center.xz += stream*((g.seed.xz-.5)*6.0 + m.trail*5.);
    float limb = g.part>=2. ? fall : 0.;
    p.center.xz += limb*(g.seed.xz-.5)*3.;
    p.center.z += fall*(h-.45)*4.;
    p.halfSize *= 1.-stream*.25;
    p.angles += stream*3.6*(g.seed-.5);
    if (m.impact < 0.) return;

    float delay = .055*g.seed.z+.025*h;
    float rise = smoothstep(delay,.15+.075*g.seed.y,m.impact);
    float returnTime = .45+.19*(1.-h)+.12*g.seed.z;
    float free = 1.-smoothstep(returnTime,min(1.,returnTime+.25),m.impact);
    float mass = size<.6 ? .16 : (size>=1.8 ? 1.32 : 1.);
    float pulse = min(1.,m.vertical*rise*free*mass);
    float loose = (1.-smoothstep(.18,.83,h))*(.66+.34*g.seed.y)
                + .32*smoothstep(.81,.99,g.seed.y)*smoothstep(.42,.85,h);
    float roll = smoothstep(delay,.52+.12*g.seed.z,m.impact);
    float angle = g.seed.x*TAU + g.seed.z*.6 + (g.seed.z-.5)*.45*roll;
    float radius = (8.+22.*sqrt(g.seed.y))*(.64+.36*roll);
    radius *= mass;
    radius *= .92+.15*sin(2.*angle+.78)+.14*cos(3.*angle-.6);
    vec3 floorPoint = vec3(cos(angle)*radius,.8+2.6*g.seed.z,sin(angle)*radius);
    float hop = clamp((m.impact-delay)/(.43+.13*g.seed.y),0.,1.);
    floorPoint.y += sin(3.14159*hop)*(2.+6.*g.seed.z+4.*g.seed.z*g.seed.z);
    float squash = m.vertical*rise*(1.-smoothstep(.30+.05*g.seed.x,.72,m.impact));
    p.center.y = max(p.halfSize.y,p.center.y-squash*(3.+13.*h));
    p.center = mix(p.center,floorPoint,pulse*loose);
    // Slide in world units while released, then rejoin the moving body in waves.
    float release = min(1.,m.vertical*smoothstep(delay,delay+.07,m.impact)*free*mass);
    p.center.xz += m.landingSlide/size * (release*loose*(.80+.40*g.seed.x));
    p.halfSize *= 1.-.46*pulse*loose;
    p.angles += pulse*loose*5.*(g.seed-.5);
}

Pose humanPose(Grain g, Motion m, bool native, float size) {
    Pose p = Pose(g.rest,g.halfSize,vec3(0.));
    if (g.part>=2.) {
        float pivot = g.part>=4. ? 12. : 23.;
        float side = (g.part==2. || g.part==5.) ? 1. : -1.;
        float swing = sin(m.stride)*side*.69*m.speed;
        p.center.yz = turn(swing)*(p.center.yz-vec2(pivot,0.))+vec2(pivot,0.);
        p.angles.x = swing;
    }
    if (native) {
        p.halfSize /= .91;
        return p;
    }
    float breath = sin(m.clock*2.6)*smoothstep(10.,25.,g.rest.y);
    float ripple = sin(m.clock*4.5+g.seed.x*TAU+g.rest.y*.17);
    p.halfSize *= .91+.06*g.seed.y;
    p.center += vec3(ripple*.17,breath*.29+.17*ripple,.21*sin(g.seed.z*TAU+m.clock*3.));
    p.center.xz += m.trail*(g.seed.y*g.seed.y)*1.45;
    p.angles += (g.seed-.5)*(.16+.17*m.speed);
    if (m.vertical>.001 || m.impact>=0.) falling(p,g,m,size);
    return p;
}

Pose swarmPose(Grain g, Motion m) {
    float lane = floor(g.seed.x*3.);
    float angle = TAU*g.seed.z + m.clock*(.85+.24*lane);
    float radius = (4.+7.*sqrt(g.seed.y))*(1.+.16*sin(angle*2.+lane));
    float height = 10.+(g.seed.y-.5)*16.+4.4*sin(angle+lane*1.8);
    vec3 center = vec3(cos(angle)*radius,height,sin(angle)*radius);
    center.xz += m.trail*(4.+16.*g.seed.z*g.seed.z);
    return Pose(center,vec3(.26+.26*g.seed.x),vec3(angle*.8,angle+lane,angle*.57));
}

Pose cubePose(Grain g, Motion m, bool locked) {
    Pose p=Pose(gridCenter(g.id),vec3(8./BLOCK_GRID),vec3(0.));
    if (!locked) {
        float looseness = (.20+.30*m.speed);
        p.center += (g.seed-.5)*looseness + vec3(0.,.12*sin(m.clock*3.+g.seed.z*TAU),0.);
        p.halfSize *= .89;
        p.angles = (g.seed-.5)*(.10+.12*m.speed);
    }
    return p;
}
