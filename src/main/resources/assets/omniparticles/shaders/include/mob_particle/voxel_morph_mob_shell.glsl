// Loose impact chips and add-on overlays share the combat mesh. The underlying
// model keeps its own material, skeleton and animation throughout the effect.
Pose mobShell(vec4 body, vec4 focus, Grain g, Motion m, out vec3 ink) {
    vec2 size=vec2(floor(body.y/4096.),mod(body.y,4096.))*.25;
    vec3 tint=mod(floor((-1.-body.x)/vec3(65536.,256.,1.)),256.)/255.;
    ink=mix(tint,vec3(.85,1.,1.),.4*g.seed.y*g.seed.y);
    float pitch=clamp(sqrt(size.x*size.y)*.069,.55,3.8);
    float halfEdge=pitch*(.26+.18*g.seed.z);
    vec3 spin=(g.seed-.5)*(.8+.5*m.speed);
    if (body.w==2.5) {
        float t=mod(focus.w,2.);
        float strength=mod(floor(focus.w/2.),16.)/15.;
        vec3 scatter=(g.seed-.5)*vec3(2.,1.8,2.);
        vec3 away=normalize(vec3(focus.x,.6,focus.z));
        vec3 point=focus.xyz+pitch*(scatter*(1.5+6.*t)+away*(1.+t*7.*strength));
        point.y+=pitch*t*(7.-10.*t);
        ink=mix(ink,vec3(.96,1.,1.),1.-t);
        return Pose(point,vec3(halfEdge*(1.-smoothstep(.36,1.,t))),spin*(1.+10.*t));
    }
    // Interleave height bands so a reduced visible count still spans the whole body.
    float h=(mod(g.id,24.)+.1+.8*g.seed.x)/24.;
    float phase=g.id*.618034+.03*g.seed.z;
    float wave=sin(m.clock*3.+TAU*(phase+h));
    float radius=size.x*(.46+.13*g.seed.y-.09*abs(h*2.-1.))+.32*pitch;
    vec3 point=mobRadial(phase+.018*wave)*radius;
    point.y=h*size.y+.23*pitch*wave;
    return Pose(point,vec3(halfEdge),spin);
}
