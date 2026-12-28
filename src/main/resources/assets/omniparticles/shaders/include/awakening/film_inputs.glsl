// The virtual-camera score sheets use the same body and layer interface for all three rites.
#define VM_BODY
#define VM_SOLID
#define VM_SKY
#define VM_LIGHT
#define UV_ANIM Scene
in vec3 Position;
in vec2 UV0;
uniform vec4 Scene; // score row, inverse aspect, route, water
uniform float Layer;
out vec4 vmMeta,vmClip,vPos,vView,vLocal,vNor,vHalf,vTint;
out vec3 vTan,vLit;
// Mutually exclusive layers share output slots (GL 3.2 guarantees only 64 components).
#define vRay vTan
#define vEye vView
#define vCue vTint
#define vMark vHalf
#define vRGB vPos
#define vQuad vLocal
#ifdef VM_ECHO
out float vmFlip,vmDrop;
#endif
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:awakening/rite_math.glsl>
#moj_import <omniparticles:awakening/rite_score.glsl>
vec3 eye,axisX,axisY,axisZ;
float focal,inverseRatio,vmRow,vmT,focusAt,flipY;
vec3 fromEye(vec3 p){vec3 v=p-eye;v.y*=flipY;return v;}
vec4 clipOf(vec3 p){
    vec3 d=fromEye(p);
    float z=dot(d,axisZ);
    return vec4(dot(d,axisX)*inverseRatio*focal,dot(d,axisY)*focal,z*1.0002-.06,z);
}
#moj_import <omniparticles:awakening/geometry.glsl>
