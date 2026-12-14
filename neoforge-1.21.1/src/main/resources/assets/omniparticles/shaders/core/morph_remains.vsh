#version 150
// Desktop bindings for voxel_morph_remains.vertex. Shader computes every grain's own trajectory;
// the Java render pass supplies only the four authored actor vectors and engine transforms.
in vec3 Position;
in vec2 UV0;
uniform mat4 WORLDVIEWPROJ;
uniform mat4 WORLDVIEW;
uniform vec4 EXTRA_ACTOR_UNIFORM1, EXTRA_ACTOR_UNIFORM2, EXTRA_ACTOR_UNIFORM3, EXTRA_ACTOR_UNIFORM4;
uniform vec4 RemainsDyes, RemainsLight;
uniform vec2 RemainsLightUv;
uniform sampler2D Sampler2;
out vec4 grainColor,skinSample,sceneLight;
const vec2 UV_ANIM=vec2(0.);
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_color.glsl>
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
#moj_import <omniparticles:morph_body/java_arm_skin.glsl>
void main() {
    Grain g;
    float face;
    vec3 corner;
    decodeParticleVertex(UV0,g.id,face,corner);
    corner+=Position;
    bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
    javaArmShape(g);
    g.seed=grainSeed(g.id);
    float phase=EXTRA_ACTOR_UNIFORM1.x, size=EXTRA_ACTOR_UNIFORM1.y;
    float t=clamp((phase-.13*g.seed.z-.07*g.rest.y/32.)/.8,0.,1.);
    vec3 drift=EXTRA_ACTOR_UNIFORM2.xyz;
    float angle=g.seed.x*TAU, radius=(3.+19.*sqrt(g.seed.y))*size;
    vec3 rest=g.rest*EXTRA_ACTOR_UNIFORM2.w+EXTRA_ACTOR_UNIFORM3.xyz;
    vec3 pile=EXTRA_ACTOR_UNIFORM4.xyz+vec3(cos(angle)*radius,
              (.65+3.1*(1.-g.seed.y)*g.seed.z)*size,sin(angle)*radius);
    pile.xz+=drift.xz*(.4+.7*g.seed.z);
    float roll=1.-pow(1.-t,2.2);
    vec3 center=mix(rest,pile,roll);
    float land=(.41+.19*g.seed.y)/(1.+.018*max(0.,-drift.y));
    float drop=min(1.,t/land);
    center.y=mix(rest.y,pile.y,drop*drop);
    center.y+=sin(drop*3.14159)*max(0.,drift.y+4.*g.seed.z)*size;
    float bounce=clamp((t-land)/(1.-land),0.,1.);
    center.y+=abs(sin(bounce*3.14159*2.))*pow(1.-bounce,2.)*(3.+7.*g.seed.y)*size;
    vec3 offset=orientation((g.seed-.5)*roll*12.)*(corner*g.halfSize);
    vec3 vertex=center+offset*mix(EXTRA_ACTOR_UNIFORM2.w,size*.68,t);
    vec4 raw=vec4(-vertex.x,24.-vertex.y,vertex.z,1.);
    gl_Position=WORLDVIEWPROJ*raw;
    float slot=armorCode(g,armorSlots(EXTRA_ACTOR_UNIFORM1.z)), fleck=.77+.44*g.seed.y;
    grainColor=vec4(metal(slot,fallbackColor(g))*fleck,1.);
    skinSample=vec4(javaSkinUV(g,face),1.-step(.5,slot),fleck);
    // Only Java-specific pigment is an explicitly dyed leather or custom armor piece.
    // The selector uses armorCode with IDs 1..4 to find the source garment region.
    float region=armorCode(g,vec4(1.,2.,3.,4.));
    float dye=region>.5 ? RemainsDyes[int(region)-1] : -1.;
    if(dye>=0. && slot>.5) grainColor.rgb=mod(floor(dye/vec3(65536.,256.,1.)),256.)/255.*fleck;
    vec3 light=RemainsLight.x>=0.?vec3(RemainsLight.x):texelFetch(Sampler2,ivec2(RemainsLightUv),0).rgb;
    float fog=smoothstep(RemainsLight.z,max(RemainsLight.z+.001,RemainsLight.w),length((WORLDVIEW*raw).xyz));
    sceneLight=vec4(clamp(light,vec3(.28),vec3(1.2)),fog);
    if (EXTRA_ACTOR_UNIFORM1.w<1.5) gl_Position=vec4(3.,3.,1.,1.);
}
