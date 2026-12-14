// Shape coordinates are model pixels, measured up from the feet.
const float TAU = 6.283185307;
struct Grain {
    float id, part, localId;
    vec3 rest, halfSize, seed;
};
struct Pose {
    vec3 center, halfSize, angles;
};
struct Motion {
    float clock, speed, stride, vertical, impact;
    vec2 trail, landingSlide;
};

vec3 grainSeed(float id) {
    vec3 q = fract((id+1.0)*vec3(.1031,.1030,.0973));
    q += dot(q, q.yxz+33.33);
    return fract((q.xxy+q.yzz)*q.zyx);
}
mat2 turn(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat2(c,s,-s,c);
}
mat3 orientation(vec3 r) {
    vec3 c = cos(r), s = sin(r);
    return mat3(c.y*c.z, c.y*s.z, -s.y,
                s.x*s.y*c.z-c.x*s.z, s.x*s.y*s.z+c.x*c.z, s.x*c.y,
                c.x*s.y*c.z+s.x*s.z, c.x*s.y*s.z-s.x*c.z, c.x*c.y);
}
vec3 boxVertex(Pose p, vec3 corner) {
    return p.center + orientation(p.angles)*(corner*p.halfSize);
}
vec3 outward(vec2 p, float angle) {
    vec2 d = p + .7*vec2(cos(angle),sin(angle));
    return vec3(d.x,0.,d.y)/max(.01,length(d));
}
vec3 gridCenter(float id) {
    float layer = BLOCK_GRID*BLOCK_GRID;
    // Permute only within a layer. Boots, torso and head retain their vertical order.
    float slot = mod(mod(id,layer)*37.,layer);
    vec3 index = vec3(mod(slot,BLOCK_GRID),floor(id/layer),floor(slot/BLOCK_GRID));
    return (index+.5)*(16./BLOCK_GRID)-vec3(8.,0.,8.);
}
