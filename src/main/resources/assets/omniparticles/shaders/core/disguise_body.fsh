#version 150
// Intrinsic body branch of voxel_morph.fragment: no block/entity surface channel.
uniform sampler2D Sampler0;
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
uniform vec4 BodyFog;
in vec4 grainColor;
in vec4 skinSample;
in vec4 sceneLight;
out vec4 fragColor;

void main() {
    if(grainColor.a<.02)discard;
    vec3 base=grainColor.rgb;
    if (skinSample.z>.001) {
        vec4 skin=javaGrainSkin(Sampler0,skinSample.xy);
        base=mix(base,skin.rgb*skinSample.w,skin.a*skinSample.z);
    } else if (skinSample.z<-.001) {
        vec4 skin=javaGrainSkin(Sampler0,skinSample.xy);
        base*=mix(1.,.55+.9*dot(skin.rgb,vec3(.30,.59,.11)),skin.a*-skinSample.z);
    }
    fragColor=vec4(mix(base*sceneLight.rgb,BodyFog.rgb,sceneLight.a),grainColor.a);
}
