// Keep a clear aiming window. Grains collect at the hands and along the brow.
bool gEdgeStar=false;   // Only ordinary border grains, never held items or warnings.
bool gShowBorder=true;
vec4 edgeStarInk(float coat, float face, vec3 seed, float time) {
    vec3 ink=swellTone(coat,seed.y);
    float pulse=starPulse(time,seed);
    if (face<.5) ink=mix(ink,vec3(1.),.32+.42*pulse);
    return vec4(ink,.4+.4*pulse);
}
// Both body shaders use the sign of uniform 3.z for the local border preference.
float readBorderWord(float word) {
    gShowBorder=word>=0.;
    return gShowBorder ? word : -1.-word;
}
float edgePresence(float form) {
    if (form==3.) return 1.;
    if (form==2. || form==4.) return .72;
    if (form==7.) return .48;
    if (form==1.) return .20;
    return 0.;
}
vec4 eyeGrain(Grain g, float face, vec3 corner, Motion m, float a, float b, float t) {
    if (!gShowBorder) return vec4(3.,3.,1.,1.);
    // A change of body, size or posture sweeps the rim grains round the view.
    float wave = 4.*t*(1.-t);
    float strength = clamp(mix(edgePresence(a),edgePresence(b),t)+wave*.68,0.,1.);
    float swarm = mix(a==3.?1.:0.,b==3.?1.:0.,t);
    float visible = (g.part==2. || g.part==3.) ? .56 : mix(.07,.31,swarm);
    visible = mix(visible,.62,wave);
    if (gSwell.stage>.5) {
        // Optional storm border: a few stars at the sides and lower edge only.
        if (mod(g.id,67.)>.5 || strength<.01) return vec4(3.,3.,1.,1.);
        gEdgeStar=true;
        float side=g.seed.y<.5 ? -1. : 1.;
        float drift=.018*sin(m.clock*1.35+g.seed.x*TAU);
        vec2 edge=g.seed.x>.35
            ? vec2(side*(.88+.095*g.seed.z),mix(-.86,.55,g.seed.x)+drift)
            : vec2((g.seed.y*2.-1.)*.93,-.92-.05*g.seed.z+drift);
        vec2 ray=starRay(face,corner)*vec2(abs(PROJ[0][0]/PROJ[1][1]),1.);
        return vec4(edge+ray*(.012+.019*starPulse(m.clock,g.seed)),-.88,1.);
    }
    if (g.seed.z>visible || strength<.01) return vec4(3.,3.,1.,1.);
    float top = step(.50,g.seed.x);
    float side = g.seed.y<.5 ? -1. : 1.;
    float along = fract(g.seed.y*2.);
    float drift = sin(m.clock*2.2+g.seed.x*TAU);
    vec2 rim = vec2(side*mix(.19,1.14,along), (top*2.-1.)*(.84+.26*g.seed.z/visible));
    if (top<.5) rim.x += side*.18;
    rim.y += (top*2.-1.)*((1.-strength)*.62+.05*drift);
    rim += m.trail*vec2(.035,.017);
    vec3 stamp=orientation(vec3(g.seed.z*TAU,drift+g.seed.y*TAU,g.seed.x*4.))*corner;
    // The grains stay out at the rim while they wheel, so the aim stays clear.
    rim = turn(wave*(.45+.5*g.seed.x))*rim*(1.+.16*wave);
    vec2 streak = normalize(vec2(-rim.y,rim.x));
    rim += streak*stamp.x*.075*wave*g.seed.y;
    rim += stamp.xy*(.021+.035*g.seed.y)*vec2(abs(PROJ[0][0]/PROJ[1][1]),1.);
    return vec4(rim,-.88+.006*stamp.z+.035*g.seed.x,1.);
}

