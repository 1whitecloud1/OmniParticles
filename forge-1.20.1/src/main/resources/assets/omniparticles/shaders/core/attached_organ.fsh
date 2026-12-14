#version 150
// voxel_morph_grains.fragment: only engine sampler bindings, fragment output and actor skin ABI differ.
uniform vec4 OrganFog;
const vec2 UV_ANIM=vec2(0.);
out vec4 fragColor;
#define TEXTURE_0 Sampler0
#define TEXTURE_1 Sampler1
#define TEXTURE_2 Sampler2
#moj_import <omniparticles:attached_organs/voxel_morph_atlas.glsl>
uniform sampler2D TEXTURE_0;
uniform sampler2D TEXTURE_1;
#moj_import <omniparticles:attached_organs/voxel_morph_skin.glsl>
uniform sampler2D TEXTURE_2;
in vec4 grainColor;
in vec4 skinSample;
in vec4 surfaceSample;
in vec3 surfaceTint;
in vec4 sceneLight;
#moj_import <omniparticles:attached_organs/voxel_morph_tile.glsl>
vec4 rightArmSkin(vec2 coord) {
    // Slim arms have 4/3/4/3 side columns and leave the last two blank.
    // Check the base layer, never the optional sleeve, to select the layout.
    if (coord.x>=44./64. && texture(TEXTURE_1,vec2(55.5,20.5)/64.).a<.01) {
        float x=coord.x*64.;
        float side=x<48. ? 44.+(x-44.)*.75 : (x<52. ? x-1. : 51.+(x-52.)*.75);
        coord.x=(floor(side)+.5)/64.;
    }
    vec4 arm=texture(TEXTURE_1,coord);
    vec4 sleeve=texture(TEXTURE_1,coord+vec2(0.,.25));
    return vec4(mix(arm.rgb,sleeve.rgb,sleeve.a),max(arm.a,sleeve.a));
}

void main() {
    float opacity=grainColor.a;
    if (opacity<.02) discard;
    vec3 base=grainColor.rgb;
    if (skinSample.z>.001) {
        vec4 skin=skinSample.w<0. && UV_ANIM.x<.125 ? rightArmSkin(skinSample.xy) : grainSkin(skinSample.xy);
        base=mix(base,skin.rgb*abs(skinSample.w),skin.a*skinSample.z);
    } else if (skinSample.z<-.001) {
        vec4 skin=grainSkin(skinSample.xy);
        base*=mix(1.,.55+.9*dot(skin.rgb,vec3(.30,.59,.11)),skin.a*-skinSample.z);
    }
    if (surfaceSample.w>0.) {
        vec4 texel=tileColor(surfaceSample,surfaceTint);
        base=mix(base,texel.rgb,surfaceSample.w*step(.5,texel.a));
    }
    fragColor=vec4(mix(base*sceneLight.rgb,OrganFog.rgb,sceneLight.a),opacity);
}
