// Uniform decoding and the per-grain look shared by the skill stages.
// Field order mirrors client/grains/body.py; ES 1.00 has no bit operations.
struct Frame {
    float time, size, form, skill, palette;
    bool eyes, proxy;
    float damage, state;
    vec4 data;
    vec3 corner;
    float face;
};
// What a grain should look like this frame. Stages only edit this.
struct Look {
    vec3 center, halfSize, angles;
    vec3 stretch;        // pulls the far side of the cube along a velocity
    vec3 color, normal;  // normal is the surface the grain belongs to, not the cube face
    vec4 surface;        // uv, tile code, weight
    vec3 tint;
    float skin, glow, alpha, flatLight;
    float sheen, rim;    // view-dependent finishes: liquid mirror, camouflage edge
    bool gone;           // not on the body
    bool owned;          // claimed by the skill, so wounds leave it alone
};
float field(float value, float shift, float count) {
    return mod(floor(value/shift),count);
}
vec3 unpackDirection(float code) {
    return vec3(field(code,1.,128.),field(code,128.,128.),field(code,16384.,128.))/127.*2.-1.;
}
vec3 unpackColor(float rgb) {
    return mod(floor(rgb/vec3(65536.,256.,1.)),256.)/255.;
}
float square(float x) { return x*x; }
float pulseAt(float x, float center, float width) {
    return exp(-square((x-center)/width));
}
// Boomerang catch levels: cyan, gold, purple-white.
vec3 levelColor(float level) {
    if (level<.5) return vec3(.34,.95,1.);
    if (level<1.5) return vec3(1.,.8,.24);
    return vec3(.86,.7,1.);
}
vec3 spectrum(float h) {
    return clamp(abs(fract(h+vec3(0.,.667,.333))*6.-3.)-1.,0.,1.);
}
// Rotation that carries the unit vector `from` onto `to`.
vec3 swivel(vec3 v, vec3 from, vec3 to) {
    vec3 axis=cross(from,to);
    float s=length(axis), c=dot(from,to);
    if (s<.001) return c>0. ? v : vec3(v.x,-v.y,-v.z);
    axis/=s;
    return v*c+cross(axis,v)*s+axis*dot(axis,v)*(1.-c);
}
void pitchAbout(inout Look look, vec3 pivot, float angle) {
    look.center.yz=turn(angle)*(look.center.yz-pivot.yz)+pivot.yz;
    look.angles.x+=angle;
}
vec3 bezier(vec3 a, vec3 b, vec3 c, vec3 d, vec3 e, float t) {
    vec3 ab=mix(a,b,t), bc=mix(b,c,t), cd=mix(c,d,t), de=mix(d,e,t);
    vec3 left=mix(mix(ab,bc,t),mix(bc,cd,t),t);
    vec3 right=mix(mix(bc,cd,t),mix(cd,de,t),t);
    return mix(left,right,t);
}
