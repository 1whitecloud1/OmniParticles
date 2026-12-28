#version 150
#define VM_ARENA
uniform float Layer;
in vec4 vmMeta,vmData,vmField;
in vec3 uCam,vLocal,vWorld,vSize,vNor,vCol,vGlow,uIon,uEmber,uEdgeCol;
in vec2 vMisc,vQuad;
#define vmWidth(a) fwidth(a)
out vec4 fragColor;
float bodyCoverage=0.;
vec3 bodyBase=vec3(0.);
vec3 stageTone(vec3 c){return c;}
#moj_import <omniparticles:awakening/stage_time.glsl>
#moj_import <omniparticles:awakening/stage_hdr.glsl>
#moj_import <omniparticles:awakening/stage_sky.glsl>
#undef uTime
#moj_import <omniparticles:awakening/stage_lighting.glsl>
void main(){
    vec3 light;
    if(Layer==0.){
        light=arenaSky(normalize(vWorld));
        if(vmData.y<=0.){
            vec3 scale=vec3(4.,4.,2.);
            vec3 scaled=floor(sqrt(max(light,vec3(0.)))*.134*255.*scale+.5);
            float tail=dot(mod(scaled,scale),vec3(1.,4.,16.));
            fragColor=vec4(floor(scaled/scale),160.+tail)/255.;
            return;
        }
    }else if(Layer==3.)light=vCol*grainFace(vQuad);
    else light=shadeGrain();
    float tag=bodyCoverage>0.?1.+48.*(bodyCoverage-.5):32.;
    fragColor=vec4(emitLight(light),tag/255.);
}
