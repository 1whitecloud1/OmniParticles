#define VM_BODY
#define VM_SOLID
#define VM_SKY
#define VM_LIGHT
uniform float Layer;
in vec4 vmMeta,vmClip,vPos,vView,vLocal,vNor,vHalf,vTint;
in vec3 vTan,vLit;
#define vRay vTan
#define vEye vView
#define vCue vTint
#define vMark vHalf
#define vRGB vPos
#define vQuad vLocal
#ifdef VM_ECHO
in float vmFlip,vmDrop;
#endif
out vec4 fragColor;
#moj_import <omniparticles:awakening/rite_math.glsl>
vec3 film(vec3 x){return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);}
vec2 screenAt(){return vmClip.xy/vmClip.z;}
float frameMask(vec2 s){return step(abs(s.y),1.-.1196*vmMeta.z);}
float vignette(vec2 s){return 1.-.42*smoothstep(.5,1.7,length(s*vec2(1.,.82)));}
#moj_import <omniparticles:awakening/rite_sprite.glsl>
