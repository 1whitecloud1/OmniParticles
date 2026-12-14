// One deterministic trajectory per grain. Late observers reconstruct the same pile.
void mobDebris(inout Pose p, inout vec3 ink, Grain g, float collapse, vec4 drift, vec4 target, vec3 via) {
    float f=clamp((collapse-.13*g.seed.y)/.87,0.,1.);
    float pop=smoothstep(.0,.12,f);
    float land=.51+.20*g.seed.x;
    float flight=min(1.,f/land);
    float bounce=max(0.,(f-land)/(1.-land));
    vec3 radial=vec3(cos(TAU*g.seed.x),0.,sin(TAU*g.seed.x));
    float spread=sqrt(g.seed.y);
    vec3 pile=radial*(1.5+16.*spread)+drift.xyz*(.4+g.seed.z*.65);
    pile.y=drift.w+.75+(1.-spread)*4.*g.seed.z;
    vec3 start=p.center*(1.-.48*sin(3.14159*min(1.,f/.18)));
    p.center=mix(start,pile,1.-(1.-f)*(1.-f));
    p.center.y=mix(start.y,pile.y,flight*flight)+sin(flight*3.14159)*(3.+8.*g.seed.y);
    p.center.y+=abs(sin(bounce*TAU))*(1.-bounce)*(2.+4.*g.seed.z);
    p.halfSize=mix(p.halfSize,vec3(.46+.32*g.seed.z),pop);
    p.angles+=(g.seed-.5)*(13.*f);
    ink*=1.+.42*sin(3.14159*min(1.,f/.23));
    if (target.w>0.) {
        float t=clamp((target.w-.22*g.seed.z)/.78,0.,1.);
        float funnel=smoothstep(0.,.60,t);
        float back=smoothstep(.58,1.,t);
        float spin=g.seed.x*TAU+t*10.;
        vec3 spiral=vec3(cos(spin),.4+g.seed.y,sin(spin));
        p.center=mix(mix(pile,via,funnel)+spiral*7.*sin(funnel*3.14159),target.xyz,back);
        p.center.y+=6.*sin(back*3.14159);
        p.halfSize*=1.-smoothstep(.72,1.,t);
        p.angles+=vec3(4.,6.,2.)*t;
        ink+=vec3(.13,.32,.25)*t;
    }
}
