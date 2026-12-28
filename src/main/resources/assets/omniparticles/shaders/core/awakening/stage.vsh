#version 150
// Recorded body / set / lights from stage.vertex, one 48-word header for each authored frame.
// The sky and surrounding particle streams share the footage's lens, no camera event needed.
in vec3 Position;
in vec2 UV0;
uniform sampler2D Sampler0;
uniform vec4 Scene;
uniform float Layer;
out vec4 vmMeta,vmClip,vmData;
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
vec3 fetch3(float k){return texelFetch(Sampler0,ivec2(int(k)%2048,int(k)/2048),0).rgb;}
float index3(float k){return dot(floor(fetch3(k)*255.+.5),vec3(1.,256.,65536.));}
vec3 vector3(float k,float stride,float span){return ((256.*fetch3(k)+fetch3(k+stride))/257.-.5)*span;}
vec3 unpack3(float k,float span){return vector3(k,1.,span);}
vec3 energy3(float k){vec3 a=fetch3(k);return a*a*16.;}
vec4 rotation3(float k){vec3 a=fetch3(k)*2.-1.;return normalize(vec4(a,sqrt(max(0.,1.-dot(a,a)))));}
vec4 boxRotation(vec3 small,float major){
    vec4 q=vec4(sqrt(max(0.,1.-dot(small,small))),small);
    return major==0.?q:major==1.?q.wxyz:major==2.?q.zwxy:q.yzwx;
}
vec4 project3(vec3 wp){
    vec3 p=wp-origin;
    float z=dot(p,axisZ);
    return vec4(dot(p,axisX)*inverseRatio*focal,dot(p,axisY)*focal,z*1.0002-.06,z);
}
vec3 qrot(vec4 q,vec3 v){return v+2.*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
float stageSeconds(float route,float row){return row/30.;}
float eclipseRadius(){
    return .168+.026*smoothstep(20.,38.,vmFrame)-.077*smoothstep(52.,74.,vmFrame)+.066*smoothstep(78.,96.,vmFrame);
}
#moj_import <omniparticles:awakening/stage_organ.glsl>
#moj_import <omniparticles:awakening/stage_relic.glsl>

void ribbon(float j,float stride,vec2 dg){
    vec3 pos=vector3(j,stride,128.),d=fetch3(j+2.*stride)*2.-1.;
    d=sign(d)*d*d*32.;
    float width=exp2((fetch3(j+4.*stride).x*255.-182.)/13.);
    vec4 a=project3(pos-d),b=project3(pos+d);
    if(max(a.w,b.w)<.03)return;
    if(a.w<.03)a=mix(a,b,(.03-a.w)/(b.w-a.w));
    if(b.w<.03)b=mix(b,a,(.03-b.w)/(a.w-b.w));
    vec2 aspect=vec2(inverseRatio,1.);
    vec2 xy=(b.xy/b.w-a.xy/a.w)/aspect;
    vec2 t=length(xy)>.00001?normalize(xy):vec2(1.,0.);
    vec4 pt=dg.x>0.?b:a;
    float halfSpan=max(0.,width*focal*.5-length(xy)*.25*(a.w+b.w));
    float edge=max(width*focal*.56,pt.w*.0013);
    pt.xy+=aspect*(t*dg.x*halfSpan+vec2(-t.y,t.x)*dg.y*edge);
    gl_Position=pt;
    vQuad=dg;vRGB=energy3(j+3.*stride);
}
#moj_import <omniparticles:awakening/stage_boxes.glsl>
void main(){
    gl_Position=vec4(3.,3.,2.,1.);
    float id,face;vec3 corner;
    decodeParticleVertex(UV0,id,face,corner);
    corner+=Position;
    float slot=id*6.+face;
    if(Layer==0.&&slot!=0.)return;
    vec2 dg=face<2.?corner.xz:face<4.?corner.xy:corner.zy;
    vmPath=Scene.z;vmFrame=Scene.x;inverseRatio=Scene.y;
    base=48.*vmFrame;
    origin=unpack3(base+8.,64.);
    axisZ=normalize(unpack3(base+10.,64.)-origin);
    axisX=normalize(cross(axisZ,unpack3(base+12.,64.)));
    axisY=cross(axisX,axisZ);
    vec3 lens=fetch3(base+22.)*255.;
    focal=1./tan(lens.x*.00436332313);
    uCam=origin;
    vmMeta=vec4(vmPath,vmFrame,lens.y*.01,vmPath==1.?vmFrame/60.:fetch3(base+27.).x*5.3125);
    vmData=vec4(unpack3(base+32.,1.)+.5,Scene.w);
    vmData.x=(vmData.x-.5)*inverseRatio*(16./9.)+.5;
    if(Layer==0.){
        vmRay=axisZ*focal+axisX*dg.x/inverseRatio+axisY*dg.y;
        gl_Position=vec4(dg,.99997,1.);
        vmData=vec4(unpack3(base+20.,64.),Scene.w);
        vmMeta.w=eclipseRadius();
    }else{
        float set=Layer==1.?0.:Layer==2.?1.:Layer==3.?3.:2.;
        float word=index3(base+4.+set),pitch=floor(word/16384.)*2048.;
        bool beam=Layer==4.&&vmPath!=1.;
        if(Layer==5.)id+=1728.;
        float index=beam?slot:id;
        if(index>=mod(word,16384.))return;
        float j=index3(base+set)+index;
        vec3 normal=face<2.?vec3(0.,corner.y,0.):face<4.?vec3(0.,0.,corner.z):vec3(corner.x,0.,0.);
        if(beam)ribbon(j,pitch,dg);
        else if(Layer==3.)wingGrains(.5*corner,normal,j,pitch);
        else cubes(j,pitch,id,corner,normal);
    }
    vmClip=vec4(gl_Position.xyw,1./max(.001,inverseRatio));
}
