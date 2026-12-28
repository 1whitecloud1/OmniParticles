// World-space adapter for the six authored rite_arena scores. Positions are in blocks,
// +Z ahead and +X to the caster's left. View already includes the local basis and origin.
#define VM_ARENA
#define VM_FLAKE
#define VM_LIGHT
#define VM_SHADE
in vec3 Position;
in vec2 UV0;
uniform mat4 View, Projection;
uniform vec4 Frame;  // action, score row, elapsed, public load
uniform vec4 Blend;  // last row, turnover, daylight, first person
uniform vec4 Field;  // water, opacity, world heading, motion split
uniform vec4 Info;   // gaze, relative turn, number of anchors, local player
uniform vec4 Draw;   // batch, layer, emitted quads, authored quads
uniform vec4 Mark, Goal;
uniform float Points[72];
out vec4 vQuad, vRGB, vmMeta;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:awakening/rite_math.glsl>
#moj_import <omniparticles:awakening/rite_score.glsl>
vec3 eye,axisX,axisY,axisZ,goal,mark3,leap;
float vmRow,vmT,vmBatch,focal,inverseRatio,focusAt,markIndex,dayLight;
float tLive,tOne,tTwo,tEnd,tOut,hold,after;
float actionId(){ return Frame.x; }
float charge(){ return Frame.w; }
bool forTarget(){ return vmBatch>=8.; }
bool ownEyes(){ return Blend.w>.5; }
bool dryView(){ return Field.x<.5; }
bool skipMirror(){ return dryView(); }
vec3 eyeRight(){ return axisX; }
vec3 eyeUp(){ return axisY; }
vec3 fromEye(vec3 p){ return p-eye; }
vec4 clipOf(vec3 p){ return Projection*View*vec4(p,1.); }
vec3 anchor(float index){
    int k=3*clamp(int(index),0,23);
    return vec3(Points[k],Points[k+1],Points[k+2]);
}
// Each packed point is now an index into actual sub-block precision Forge coordinates.
float pointWord(float k){return k+markIndex<Info.z?k+markIndex+1.:0.;}
vec3 unpackPoint(float word){return anchor(word-1.);}
#moj_import <omniparticles:awakening/geometry.glsl>
#moj_import <omniparticles:awakening/travel.glsl>
#moj_import <omniparticles:awakening/rite_flake.glsl>
#moj_import <omniparticles:awakening/rite_lights.glsl>
#ifdef VM_RELIC
#moj_import <omniparticles:awakening/rite_relic.glsl>
#endif
