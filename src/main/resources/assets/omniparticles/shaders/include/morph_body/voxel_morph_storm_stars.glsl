// Shared by both body meshes and the detached storm. Keep two-tone recipes
// split between individual stars, so ice and fire never average out to grey.
vec3 stormTone(float coat, float seed, bool free) {
    if (coat<.5) return mix(vec3(.59,.38,.96),vec3(.87,.81,1.),seed);
    vec3 ink=mix(recipeTone(coat,1.),recipeTone(coat,2.),.38+.58*seed);
    if (seed>.72) ink=mix(ink,recipeTone(coat,3.),coat==5. ? .48 : 1.);
    if (free) ink=mix(ink,vec3(dot(ink,vec3(.3,.59,.11))),.34);
    return ink;
}

// Three of the original six faces form a pearl and two tapered rays. The
// remaining triangles collapse to the centre. No texture, glow pass or halo.
vec2 starRay(float face, vec3 corner) {
    if (face>2.5) return vec2(0.);
    vec2 q=face<.5 ? corner.xz : (face<1.5 ? vec2(corner.x,-corner.z) : vec2(corner.x,-corner.y));
    vec2 diamond=vec2(q.x-q.y,q.x+q.y)*.5;
    return diamond*(face<.5 ? vec2(.27,.32) : (face<1.5 ? vec2(.81,.17) : vec2(.16,1.)));
}

float starPulse(float time, vec3 seed) {
    float wave=.5+.5*sin(time*(1.75+seed.y*1.15)+seed.z*TAU);
    return wave*wave;
}

// Project just the centre in world space. Rays face the viewer even looking
// straight down. Cap their angular size as they pass close to any camera.
vec4 stormStar(vec3 center, float radius, float face, vec3 corner, float pulse,
               inout vec3 ink, inout float opacity) {
    vec4 clip=WORLDVIEWPROJ*vec4(-center.x,24.-center.y,center.z,1.);
    vec2 units=vec2(length(vec3(WORLDVIEWPROJ[0].x,WORLDVIEWPROJ[1].x,WORLDVIEWPROJ[2].x)),
                    length(vec3(WORLDVIEWPROJ[0].y,WORLDVIEWPROJ[1].y,WORLDVIEWPROJ[2].y)));
    if (abs(PROJ[3].w)<.5) {
        float depth=clip.w/max(units.y,.00001);
        radius=min(radius,.019*max(0.,depth));
        opacity*=smoothstep(3.,19.,depth);
    }
    clip.xy+=starRay(face,corner)*units*radius*(.62+.48*pulse);
    if (face<.5) ink=mix(ink,vec3(1.),.36+.44*pulse);
    opacity*=.47+.50*pulse;
    return clip;
}
