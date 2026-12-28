#version 150
uniform sampler2D Sampler0;
uniform vec4 Fog, Tint;
uniform float Encode;
in vec4 castAt,castEye,castNor,castCut,castMode;
in vec4 swatch,ink;
out vec4 fragColor;
#moj_import <omniparticles:morph_body/java_arm_atlas.glsl>
#moj_import <omniparticles:awakening/rite_math.glsl>
#moj_import <omniparticles:awakening/rite_arena_shade.glsl>
#moj_import <omniparticles:awakening/rite_hdr.glsl>
#moj_import <omniparticles:awakening/cast_ink.glsl>
void main(){
    vec3 pigment=ink.rgb;
    if(abs(swatch.z)>.001){
        vec4 skin=javaGrainSkin(Sampler0,swatch.xy);
        if(swatch.z>0.)pigment=mix(pigment,skin.rgb*swatch.w,skin.a);
        else pigment*=mix(1.,.55+.9*dot(skin.rgb,vec3(.3,.59,.11)),skin.a*-swatch.z);
    }
    vec4 light=castPicture(pigment);
    if(Encode>.5){fragColor=light;return;}
    vec3 shade=light.rgb;
    shade=mix(shade,Tint.rgb,Tint.a);
    fragColor=vec4(mix(shade,Fog.rgb,ink.a),1.);
}
