#version 150
// First-person actors have their own 32-word packet and a 4096-wide atlas.
in vec3 Position;
in vec2 UV0;
uniform sampler2D Sampler0;
#define VM_ARENA
uniform vec4 Scene,Aim;
uniform mat4 View,Projection;
out vec4 vmField;
uniform float Layer;
out vec4 vmMeta,vmData;
out vec3 uCam,vLocal,vWorld,vSize,vNor,vCol,vGlow,uIon,uEmber,uEdgeCol;
out vec2 vMisc,vQuad;
#define vmRay vWorld
#define vRGB vCol
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:awakening/stage_skin.glsl>
float base,vmPath,vmFrame,inverseRatio,focal;
vec3 origin,axisX,axisY,axisZ;
vec3 eyeRight(){return axisX;}
vec3 eyeUp(){return axisY;}
vec3 fetch3(float k){return texelFetch(Sampler0,ivec2(int(k)%4096,int(k)/4096),0).rgb;}
float index3(float k){return dot(floor(fetch3(k)*255.+.5),vec3(1.,256.,65536.));}
vec3 vector3(float k,float stride,float span){return ((256.*fetch3(k)+fetch3(k+stride))/257.-.5)*span;}
vec3 unpack3(float k,float span){return vector3(k,1.,span);}
vec3 energy3(float k){vec3 a=fetch3(k);return a*a*16.;}
vec4 rotation3(float k){vec3 a=fetch3(k)*2.-1.;return normalize(vec4(a,sqrt(max(0.,1.-dot(a,a)))));}
vec4 boxRotation(vec3 small,float major){
    vec4 q=vec4(sqrt(max(0.,1.-dot(small,small))),small);
    return major==0.?q:major==1.?q.wxyz:major==2.?q.zwxy:q.yzwx;
}
#moj_import <omniparticles:awakening/stage_time.glsl>
#moj_import <omniparticles:awakening/arena_view.glsl>
vec3 qrot(vec4 q,vec3 v){return v+2.*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
#moj_import <omniparticles:awakening/stage_organ.glsl>
#moj_import <omniparticles:awakening/stage_relic.glsl>
#moj_import <omniparticles:awakening/stage_boxes.glsl>

void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;
    vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    corner+=Position;
    vmPath=Scene.z;vmFrame=Scene.x;inverseRatio=Scene.y;
    base=32.*vmFrame;
    float layer=Layer==1.?0.:Layer==2.?1.:Layer==3.?3.:2.;
    float word=index3(base+4.+layer);
    if(Layer==0.?id!=0.||face!=2.:id>=mod(word,16384.))return;
    origin=unpack3(base+8.,96.);
    axisZ=normalize(unpack3(base+10.,96.)-origin);
    axisX=normalize(cross(axisZ,unpack3(base+12.,96.)));
    axisY=cross(axisX,axisZ);
    arenaBasis();
    focal=1./tan(index3(base+23.)*(.00872664626/65536.));
    uCam=origin;
    vmMeta=vec4(vmPath,vmFrame,-fetch3(base+14.).y*2.55,index3(base+16.)/65536.);
    if(Layer==0.){
        vmRay=axisZ*focal+axisX*corner.x/inverseRatio+axisY*corner.y;
        float carry=index3(base+24.)/65535.;
        if(carry>0.)vmFrame=vmFrame-490.+(vmPath==1.?74.:vmPath==2.?60.:84.);
        vmMeta.y=vmFrame;
        vmMeta.w=.168+.026*smoothstep(20.,38.,vmFrame)-.077*smoothstep(52.,74.,vmFrame)+.066*smoothstep(78.,96.,vmFrame);
        vmData=vec4(min(1.,fetch3(base+22.).x*(255./143.)),carry,0.,0.);
        gl_Position=vec4(corner.xy,.99968,1.);
        return;
    }
    float stride=floor(word/16384.)*4096.;
    float j=index3(base+layer)+id;
    vec3 normal=face<2.?vec3(0.,corner.y,0.):face<4.?vec3(0.,0.,corner.z):vec3(corner.x,0.,0.);
    if(Layer==3.)wingGrains(.5*corner,normal,j,stride);
    else cubes(j,stride,id,corner,normal);
}
