#version 150
// Resident rank-five structures only. No camera-facing body or solid plate over a wound.
in vec3 Position;
in vec2 UV0;
uniform mat4 View,Projection;
uniform vec4 Sign;    // path, age since hit/change, state, seconds
uniform vec4 Sockets; // shoulder, back, side, top, in body pixels
uniform vec4 Gait;    // scale, speed, walk phase, human
out vec4 pigment;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_grain.glsl>
const float PI=3.14159265;
struct Bit {vec3 center,halfSize,angles,stretch,color;float glow,alpha;bool gone;};
struct Fx {float id,age,state,time;};
struct StBody {float shoulder,back,side,top,speed,stride;bool human;};
vec3 arc(vec3 a,vec3 b,vec3 c,float t){return mix(mix(a,b,t),mix(b,c,t),t);}
vec3 flatRing(float a,float r){return vec3(cos(a)*r,0.,sin(a)*r);}
void stroke(inout Bit bit,vec3 a,vec3 b,float width){
    bit.center=(a+b)*.5;bit.stretch=b-a;bit.halfSize=vec3(width*.5);bit.angles=vec3(0.);
}
void mote(inout Bit bit,vec3 center,float width){stroke(bit,center,center,width);bit.angles=vec3(.785,.785,0.);}
vec2 square(float k){float a=mod(k,4.);return vec2(a<.5||a>2.5?-1.:1.,a<1.5?-1.:1.);}
void frame(inout Bit bit,vec3 at,vec3 u,vec3 v,float k,float w){
    vec2 a=square(k),b=square(k+1.);stroke(bit,at+u*a.x+v*a.y,at+u*b.x+v*b.y,w);
}
#moj_import <omniparticles:awakening/signs.glsl>
void main(){
    float id,face;vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    StBody b=StBody(Sockets.x,Sockets.y,Sockets.z,Sockets.w,Gait.y,Gait.z,Gait.w>.5);
    Bit bit;bit.gone=false;
    Fx f=Fx(id,Sign.y,Sign.z,Sign.w);
    if(Sign.x<.5)stArmsResident(bit,f,b);
    else if(Sign.x<1.5)stMotionResident(bit,f,b);
    else if(Sign.x<2.5)stLawResident(bit,f,b);
    else if(Sign.x<3.5)stCraftResident(bit,f,b);
    else if(Sign.x<4.5)stBioResident(bit,f,b);
    else stEchoResident(bit,f,b);
    if(bit.gone){gl_Position=vec4(3.,3.,2.,1.);return;}
    vec3 offset=orientation(bit.angles)*((corner+Position)*bit.halfSize);
    vec3 p=bit.center+offset+bit.stretch*(dot(offset,bit.stretch)>=0.?.5:-.5);
    gl_Position=Projection*View*vec4(p*vec3(1.,1.,-1.)*(Gait.x/16.),1.);
    pigment=vec4(bit.color*(.72+.38*bit.glow+.07*corner.y),bit.alpha);
}
