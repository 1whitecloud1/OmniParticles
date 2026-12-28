uniform vec4 Page;
in vec4 vmMeta,vmSpot,vmClip;
in vec3 vRGB;
in vec2 vQuad,vTerms,vmTrail;
out vec4 fragColor;
vec3 stageTone(vec3 c){
    vec3 x=max(vec3(0.),c*.97);
    return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.);
}
#moj_import <omniparticles:awakening/stage_hdr.glsl>
#moj_import <omniparticles:awakening/stage_point.glsl>
void main(){
    if(Page.y>.5){
        vec3 c=vRGB*shutter();
        if(max(c.r,max(c.g,c.b))<.0001)discard;
        fragColor=vec4(emitLight(c),0.);
    }else{
        if(abs(vmClip.y)>.8804*vmClip.z)discard;
        fragColor=vec4(pointLight()*vmMeta.w,0.);
    }
}
