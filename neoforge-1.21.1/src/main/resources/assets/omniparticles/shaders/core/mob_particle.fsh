#version 150
// Mob body never samples skin or ground tiles in voxel_morph_grains.fragment.
uniform vec4 MobFog;
in vec4 grainColor,sceneLight;
out vec4 fragColor;
void main(){
    if(grainColor.a < .02) discard;
    fragColor=vec4(mix(grainColor.rgb*sceneLight.rgb,MobFog.rgb,sceneLight.a),grainColor.a);
}
