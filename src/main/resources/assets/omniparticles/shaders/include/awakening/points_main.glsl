in vec3 Position;
in vec2 UV0;
uniform sampler2D Sampler0;
uniform vec4 Scene;
uniform vec4 Page;
out vec4 vmMeta,vmSpot,vmClip;
out vec3 vRGB;
out vec2 vTerms,vQuad,vmTrail;
#moj_import <omniparticles:morph_body/voxel_morph_layout.glsl>
#moj_import <omniparticles:morph_body/voxel_morph_decode.glsl>
float base,vmPath,vmFrame,inverseRatio,focal;
vec3 origin,axisX,axisY,axisZ;
vec3 eyeRight(){return axisX;}
vec3 eyeUp(){return axisY;}
vec3 fetch3(float k){return texelFetch(Sampler0,ivec2(int(k)%2048,int(k)/2048),0).rgb;}
float index3(float k){return dot(floor(fetch3(k)*255.+.5),vec3(1.,256.,65536.));}
vec3 vector3(float k,float stride,float span){return ((256.*fetch3(k)+fetch3(k+stride))/257.-.5)*span;}
vec3 unpack3(float k,float span){return vector3(k,1.,span);}
vec4 project3(vec3 wp){
    vec3 p=wp-origin;
    float z=dot(p,axisZ);
    return vec4(dot(p,axisX)*inverseRatio*focal,dot(p,axisY)*focal,z*1.0002-.06,z);
}
float eclipseRadius(){
    return .168+.026*smoothstep(20.,38.,vmFrame)-.077*smoothstep(52.,74.,vmFrame)+.066*smoothstep(78.,96.,vmFrame);
}
#ifdef VM_STARS
#moj_import <omniparticles:awakening/stage_organ.glsl>
#endif
#moj_import <omniparticles:awakening/stage_swarm.glsl>
void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;
    vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    corner+=Position;
    vec2 dg=face<2.?corner.xz:face<4.?corner.xy:corner.zy;
    float slot=id*6.+face+10368.*Page.x;
    vmPath=Scene.z;inverseRatio=Scene.y;uHeight=Scene.w;
    bool carry=Page.y>.5,thin=Page.z>.5;
    vmFrame=Scene.x+(carry?(vmPath==1.?74.:vmPath==2.?60.:84.):0.);
    uReturn=carry?vec2(Scene.x/60.,vmPath==2.?10.3:0.):vec2(-1.,0.);
    base=32.*(Scene.x+(carry?132.:0.)+160.*(vmPath-1.));
#ifdef VM_STARS
    float list=base,count=vmPath==1.?98400.:194400.;
    starScale=vec2(1.);
    if(thin){
        if(vmPath==2.){
            starScale=mix(vec2(1.24,2.14),vec2(1.15,1.71),Page.w);
            if(Page.w>.01){
                if(mod(slot,4.)>2.5)starScale=vec2(1.15,1.71*Page.w);
                slot*=2.;
            }else slot=2.*(slot+floor(slot/3.));
        }else{
            starScale=vec2(1.34,1.12);
            slot*=2.;
        }
    }
#else
    float list=base+1.,count=vmPath==3.?11840.:71680.;
    if(thin)slot*=2.;
#endif
    if(inverseRatio>=1./2.60){
        if(slot>=index3(list+2.))return;
        float page=index3(list)+floor(slot/64.);
        slot=index3(index3(page)+mod(slot,64.));
    }
    if(slot>=count)return;
    origin=unpack3(base+8.,64.);
    axisZ=normalize(unpack3(base+10.,64.)-origin);
    axisX=normalize(cross(axisZ,unpack3(base+12.,64.)));
    axisY=cross(axisX,axisZ);
    focal=1./tan(index3(base+20.)*(.00872664626/65536.));
    vmMeta=vec4(vmPath,vmFrame,thin?-1.:1.,1.);
    uLookFrom=origin;
    if(carry)uLookFrom.xz=-origin.xz-vec2(0.,uReturn.y);
    fadeStars=carry?index3(base+25.)/65535.:1.;
    streak=carry?0.:index3(base+21.)/65535.;
    vRGB=vec3(0.);vTerms=vec2(0.);
#ifdef VM_STARS
    stars(slot,dg);
#else
    nearMotes(slot,dg);
#endif
    vmClip=vec4(gl_Position.xyw,1./max(.001,inverseRatio));
    if(!carry){
        float h=vmFrame-(vmPath==1.?74.:vmPath==2.?60.:84.);
        float gain=vmPath!=1.&&h>=0.&&h<4.?.05+.95*smoothstep(1.1,3.8,h):1.;
        vec2 screen=gl_Position.xy/max(.0001,gl_Position.w);
        float vig=1.-.44*smoothstep(.5,1.7,length(screen*vec2(1.,.82)));
        vmMeta.w=pow(vig*gain,1./2.2);
    }
}
