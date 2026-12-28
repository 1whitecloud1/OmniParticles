#moj_import <omniparticles:awakening/stage_hdr.glsl>
#moj_import <omniparticles:awakening/stage_tap.glsl>
#moj_import <omniparticles:awakening/stage_field.glsl>
void main(){
    openField();
    // Resolve once before any offset lookup. Otherwise filtered alpha codes
    // erase subpixel streaks. The ten shutter samples now read one texture.
    fragColor=vec4(packLight(litScene(uv)*.25),1.);
}
