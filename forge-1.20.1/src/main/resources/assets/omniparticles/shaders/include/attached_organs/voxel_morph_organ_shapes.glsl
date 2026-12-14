// Shapes shared by the organ bodies (grains) and their detached effects (mode 32), so a
// wing or a prism looks the same on the back and in flight.
// Elements follow base_phase.COAT_CODES: 0 none, 1 steam, 2 storm, 3 pulse, 4 lantern,
// 5 water, 6 amber. Needs voxel_morph_recipe.h.

// The moving claw and its detached streak follow one outbound arc in 30 Hz ticks.
float clawPass(float tick) {
    return smoothstep(1.15,5.05,tick);
}

// Angles whose orientation() columns are the three axes.
vec3 eulerOf(vec3 x, vec3 y, vec3 z) {
    float sy=clamp(-x.z,-1.,1.);
    if (abs(sy)>.9995) return vec3(atan(y.x*sy,y.y),asin(sy),0.);
    return vec3(atan(y.z,z.z),asin(sy),atan(x.y,x.x));
}
// A thin plate: `along` is its length axis, `across` leans its width axis.
void slab(vec3 along, vec3 across, out vec3 angles) {
    vec3 x=normalize(along+vec3(.00001,0.,0.));
    vec3 z=cross(x,across);
    if (dot(z,z)<.00001) z=cross(x,abs(x.y)<.9?vec3(0.,1.,0.):vec3(1.,0.,0.));
    z=normalize(z);
    angles=eulerOf(x,cross(z,x),z);
}
float wavy(float x) {
    return abs(fract(x)-.5)*4.-1.;
}
float beatPulse(float time) {
    float x=fract(time*.9);
    return exp(-(x-.10)*(x-.10)/.003)+.6*exp(-(x-.28)*(x-.28)/.0042);
}
float flick(float x) {
    return fract(sin(x*91.37+3.1)*437.58);
}
vec3 organTone(float el, float tone) {
    return recipeTone(el<.5?7.:el,tone);
}

// -- particles ---------------------------------------------------------------------------------
// Every face of an organ grain can be a particle of its own: a small square or a short
// streak that turns to the viewer.
struct Spark {
    vec2 q;           // place in the wing's plane (or a quill's own plane)
    float depth;
    vec2 axis;        // direction of a streak in that plane; none for a point
    float len, wide;
    vec3 color;
    float alpha, glow;
};
float sq(float x) { return x*x; }
// The data texture's spare blocks hold the designs of the wings, halos and claws, one particle
// to three texels. The body and the detached effects both read them.
uniform sampler2D TEXTURE_2;
vec3 tableBytes(vec2 texel) {
    vec2 coord=texel/2048.;
#if __VERSION__ >= 300
    return floor(textureLod(TEXTURE_2,coord,0.).rgb*255.+.5);
#else
    return floor(textureLod(TEXTURE_2,coord,0.).rgb*255.+.5);
#endif
}
// Whole-number division and remainder. A GPU may divide by multiplying with the reciprocal,
// so mod(26.,26.) can come out 26 and floor(26./26.) 0; the half step keeps them exact.
float idiv(float x, float n) { return floor((x+.5)/n); }
float imod(float x, float n) { return x-n*idiv(x,n); }
// Three evenly spread numbers for particle k.
vec3 spread(float k, float seed) {
    return fract(vec3(.6180339,.7548777,.5698403)*k+vec3(.371,.149,.713)*seed+.5);
}
vec3 ramp3(vec3 a, vec3 b, vec3 c, float x) {
    return x<.5?mix(a,b,clamp(x*2.,0.,1.)):mix(b,c,clamp(x*2.-1.,0.,1.));
}
// The two coordinates of a face, so that any face of a grain can be used as one flat quad.
vec2 faceUV(float face, vec3 c) {
    if (face<.5) return c.xz;
    if (face<1.5) return vec2(c.x,-c.z);
    if (face<2.5) return vec2(c.x,-c.y);
    if (face<3.5) return vec2(-c.x,-c.y);
    if (face<4.5) return vec2(-c.z,-c.y);
    return vec2(c.z,-c.y);
}
// The screen's right and up, in model coordinates.
vec3 eyeRight() {
    return normalize(vec3(-WORLDVIEWPROJ[0].x,-WORLDVIEWPROJ[1].x,WORLDVIEWPROJ[2].x));
}
vec3 eyeUp() {
    return normalize(vec3(-WORLDVIEWPROJ[0].y,-WORLDVIEWPROJ[1].y,WORLDVIEWPROJ[2].y));
}
// One corner of a particle lying along `along` in model space, turned to the viewer; with no
// direction it stands as a diamond.
vec3 sparkCorner(vec3 along, float len, float wide, vec2 uv) {
    vec3 right=eyeRight(), up=eyeUp();
    vec3 a=dot(along,along)>.00001?normalize(along):normalize(right+up);
    vec3 b=normalize(cross(cross(right,up),a)+up*.0001);
    return (a*uv.x*len+b*uv.y*wide)*.5;
}
// The colours of each wing: k 0 light, 1 body, 2 accent.
vec3 wingTone(float el, float k) {
    if (el<.5) return k<.5?vec3(1.):(k<1.5?vec3(.82,.85,.92):vec3(.56,.59,.70));
    if (el<1.5) return k<.5?vec3(.92,1.,1.):(k<1.5?vec3(.40,.80,1.):vec3(1.,.50,.08));
    if (el<2.5) return k<.5?vec3(.95,.90,1.):(k<1.5?vec3(.66,.44,1.):vec3(.34,.20,.66));
    if (el<3.5) return k<.5?vec3(.78,1.,.70):(k<1.5?vec3(.12,.88,.56):vec3(1.,.20,.28));
    if (el<4.5) return k<.5?vec3(1.,.95,.76):(k<1.5?vec3(.97,.84,.48):vec3(.46,.68,.46));
    if (el<5.5) return k<.5?vec3(.90,1.,1.):(k<1.5?vec3(.12,.74,.98):vec3(.06,.34,.88));
    return k<.5?vec3(1.,.88,.42):(k<1.5?vec3(.72,.44,1.):vec3(1.,.62,.06));
}
