#version 150
uniform sampler2D Sampler0,Sampler1;
uniform vec4 Scene;
in vec2 texCoord;
out vec4 fragColor;
float h11(float p){p=fract(p*.1031);p*=p+33.33;p*=p+p;return fract(p);}
#moj_import <omniparticles:awakening/stage_ink.glsl>
#moj_import <omniparticles:awakening/stage_burst.glsl>
vec3 fetch3(int i){return texelFetch(Sampler1,ivec2(i%2048,i/2048),0).rgb;}
void main(){
    if(min(texCoord.y,1.-texCoord.y)<.0598)discard;
    float row=Scene.x,aspect=1./Scene.y;
    float vig=1.-.44*smoothstep(.5,1.7,length(2.*(texCoord-.5)*vec2(1.,.82)));
    if(Scene.z<.5){
        vec2 xy=.5+(texCoord-.5)*vec2(aspect/2.6,1.);
        vec2 tile=vec2(mod(row,8.),floor(row/8.));
        vec2 guard=.5/vec2(208.,80.);
        vec3 glow=texture(Sampler0,(tile+clamp(xy,guard,1.-guard))/vec2(8.,15.)).rgb;
        fragColor=vec4(1.-pow(max(vec3(0.),1.-glow),vec3(pow(vig,1./2.2))),0.);
        return;
    }
    int base=48*int(row)+32;
    vec3 burst=(256.*fetch3(base)+fetch3(base+1))/257.;
    burst.x=(burst.x-.5)*Scene.y*(16./9.)+.5;
    float h=row-74.,fade=.95*(1.-smoothstep(1.1,3.8,h));
    vec2 st=texCoord;
    burstLight(st,vec4(burst,.74),vec3(0.),aspect);
    vec3 ink=contactInk(st,burst.xy,h,vec3(0.),1.,aspect,0.,1.);
    vec3 low=max(vec3(0.),ink*(fade*vig));
    vec3 shade=pow(low,vec3(1./2.2));
    vec3 lift=pow(low+1.-fade,vec3(1./2.2))-shade;
    float opacity=1.-dot(lift,vec3(.2126,.7152,.0722));
    fragColor=vec4(shade/max(.001,opacity),opacity);
}
