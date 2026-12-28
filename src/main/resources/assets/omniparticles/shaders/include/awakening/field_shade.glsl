#define VM_ARENA
#define VM_LIGHT
#define VM_SHADE
#define vmWidth(x) fwidth(x)
uniform float Encode;
in vec4 vQuad,vRGB,vmMeta;
out vec4 fragColor;
#moj_import <omniparticles:awakening/rite_math.glsl>
#moj_import <omniparticles:awakening/rite_sprite.glsl>
vec3 film(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
#ifdef VM_ECHO
#moj_import <omniparticles:awakening/rite_nacre.glsl>
#moj_import <omniparticles:awakening/echo_water.glsl>
#endif
#ifdef VM_RELIC
#moj_import <omniparticles:awakening/stage_hdr.glsl>
#moj_import <omniparticles:awakening/rite_relic_shade.glsl>
#else
#moj_import <omniparticles:awakening/rite_hdr.glsl>
#moj_import <omniparticles:awakening/rite_flake_shade.glsl>
#endif
void main(){
    if(vmMeta.z>1.5){
#ifdef VM_ECHO
        fragColor=mirrorCast();
        fragColor.a*=.64*vmMeta.w;
#else
        vec3 shade=shadeCast();
        fragColor=vec4(shade,(1.-shade.g)*.64*vmMeta.w);
#endif
    }else if(vmMeta.z>.5){
        fragColor=vec4(spriteLight()*(.62*vmMeta.w),0.);
    }else{
        vec3 c=max(vec3(0.),flakeLight());
        if(Encode>.5){
            float noise=(fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5)/255.;
#ifdef VM_RELIC
            fragColor=vec4(emitLight(c)+noise,32./255.);
#else
            fragColor=vec4(riteStore(c)+noise,32./255.);
#endif
        }else fragColor=vec4(pow(film(c),vec3(1./2.2)),vmMeta.w);
    }
}
