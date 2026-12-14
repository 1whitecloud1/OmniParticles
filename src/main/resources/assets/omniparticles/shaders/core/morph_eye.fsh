#version 150
// The visible eye slice of voxel_morph_grains.fragment: no world fog or surface atlas.
uniform sampler2D Sampler0;
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
in vec4 grainColor;
in vec4 skinSample;
in vec3 sceneLight;
out vec4 fragColor;

void main() {
    float opacity=grainColor.a;
    if (opacity<.02) discard;
    vec3 base=grainColor.rgb;
    if (skinSample.z>.001) {
        vec4 skin=javaGrainSkin(Sampler0,skinSample.xy);
        base=mix(base,skin.rgb*abs(skinSample.w),skin.a*skinSample.z);
    }
    fragColor=vec4(base*sceneLight,opacity);
}
