#version 150
uniform float Layer;
in vec4 vmMeta,vmClip,vmData;
in vec3 uCam,vLocal,vWorld,vSize,vNor,vCol,vGlow,uIon,uEmber,uEdgeCol;
in vec2 vMisc,vQuad;
#define vmRay vWorld
#define vRGB vCol
#define vmWidth(a) fwidth(a)
out vec4 fragColor;
float bodyCoverage=0.;
vec3 bodyBase=vec3(0.);
float stageSeconds(float path,float row){return row/30.;}
vec3 stageTone(vec3 c){
    vec3 x=max(vec3(0.),c*abs(vmMeta.z));
    return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);
}
#moj_import <omniparticles:awakening/stage_sky.glsl>
#undef uTime
#moj_import <omniparticles:awakening/stage_lighting.glsl>
float h11(float p){p=fract(p*.1031);p*=p+33.33;p*=p+p;return fract(p);}
#moj_import <omniparticles:awakening/stage_ink.glsl>
#moj_import <omniparticles:awakening/stage_burst.glsl>
void main(){
    vec2 st=vmClip.xy/vmClip.z*.5+.5;
    if(min(st.y,1.-st.y)<.0598){fragColor=vec4(0.,0.,0.,1.);return;}
    float route=floor(vmMeta.x+.5),f=floor(vmMeta.y+.5);
    float h=f-(route==1.?74.:route==2.?60.:84.);
    vec3 c;
    if(Layer==0.)c=stageTone(skyOf(normalize(vmRay)));
    else if(Layer==1.||Layer==2.)c=shadeGrain();
    else if(Layer==3.)c=stageTone(vRGB*(.89+1.89*(1.-smoothstep(0.,1.,dot(vQuad,vQuad)))));
    else if(route==1.){
        vec3 lit=stageTone(vGlow*2.*(.1+.9*exp(-.013*length(uCam-vWorld))));
        c=pow(1.-sqrt(max(vec3(0.),1.-pow(lit,vec3(1./2.2)))),vec3(2.2));
    }else c=stageTone(vRGB*(1.-smoothstep(.45,1.,abs(vQuad.y)))*1.38);
    if(Layer<4.){
        if(route==1.&&h>=0.&&h<33.&&Layer!=0.)c+=burstLight(st,vec4(vmData.xyz,.74),vec3(1.,.25528,.11767),vmClip.w);
        if(route==1.&&h>2.&&h<13.&&Layer!=0.){
            c+=vec3(1.,.673049,.368591)*(.036*sin((h-2.)*.285599332));
            c+=vec3(.009,.007,.0042)*exp(-(h-3.)*.29);
        }
        c=mix(vec3(dot(c,vec3(.2126,.7152,.0722))),c,1.04);
    }
    if(h>=0.&&h<4.&&(route!=1.||Layer==1.)){
        float fade=.95*(1.-smoothstep(1.1,3.8,h));
        if(Layer>=4.)c*=1.-fade;
        else{
            float edge=clamp(fwidth(dot(c,vec3(.2126,.7152,.0722)))*3.,0.,1.);
            vec2 centre=route==1.?vec2(.572087,.483943):route==2.?vec2(.52867,.446715):vec2(.631215,.304806);
            if(route==1.&&Layer!=0.)centre=vmData.xy;
            if(route==2.&&h>2.)centre=vec2(.54616,.46215);
            c=mix(c,contactInk(st,centre,h,c,route,vmClip.w,edge,Layer==0.?1.:0.),fade);
        }
    }
    float vignette=smoothstep(.25,.85,length((st-.5)*vec2(1.,.82)));
    c=mix(c*(1.-.44*vignette),bodyBase,bodyCoverage);
    fragColor=vec4(pow(max(c,vec3(0.)),vec3(1./2.2)),1.);
}
