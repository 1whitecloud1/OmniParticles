#moj_import <omniparticles:awakening/stage_hdr.glsl>
#ifdef VM_RITE
#moj_import <omniparticles:awakening/rite_hdr.glsl>
#endif
#moj_import <omniparticles:awakening/stage_tap.glsl>
vec2 pitchUV;
vec4 look(vec2 d){return lookAt(Sampler0,uv+pitchUV*d);}
vec3 readAt(vec2 d){
    vec4 v=look(d);
#ifndef VM_FIRST
    return readLight(v.rgb);
#elif defined(VM_RITE)
    // The last three routes have an encoding of their own. An edge pixel mixes it with the
    // game's; it may not flash.
    float code=v.a*255.;
    return code<36.?riteLoad(v.rgb):pow(v.rgb,vec3(2.2))*(code>250.?1.:.3);
#else
    return stageGlow(v);
#endif
}
#ifdef VM_FIRST
// Decode tagged pixels BEFORE averaging. The central four-by-four lobe has
// weights 8:6:5, normalized to 100. Each of the four possible half-resolution
// phases therefore contributes exactly 25/100 for a single bright texel.
vec3 corner4(vec2 d) {
    return readAt(d)+readAt(-d)+readAt(vec2(-d.x,d.y))+readAt(vec2(d.x,-d.y));
}
vec3 firstLight(){
    // Keep the original soft footprint where the whole area is vanilla.
    const float e=1.75;
    vec4 centre=look(vec2(0.));
    // The centre accounts for 4/16 of the weighted alpha. If its tag
    // rules out a pure-vanilla footprint there is no need for eight probes.
    if(centre.a>.991){
        vec4 m=(4.*centre+2.*(look(vec2(e,0.))+look(vec2(-e,0.))+look(vec2(0.,e))+look(vec2(0.,-e)))
               +look(vec2(e))+look(vec2(-e))+look(vec2(e,-e))+look(vec2(-e,e)))/16.;
        if(m.a>.998)return pow(m.rgb,vec3(2.2));
    }
    vec3 inner=8.*corner4(vec2(.5))+6.*(corner4(vec2(.5,1.5))+corner4(vec2(1.5,.5)));
    inner+=5.*corner4(vec2(1.5));
    return inner*.01;
}
#endif
void main(){
    // NetEase passes the previous target's actual dimensions, including
    // the truncation of odd sizes in each down and up pass.
    pitchUV=1./max(vec2(1.),SourceSize.xy);
    // A quiet frame skips intermediate levels and widens the footprint accordingly.
    pitchUV*=SourceSize.z;
#ifdef VM_UP
    // bloom_up.frag. The matching downsample arrives through slot 3.
    // Combine the four quarters of the tent in filtered pairs. Slot 3 is
    // still the full matching downsample, including all narrow highlights.
    vec3 r=readAt(vec2(-.5,-.5))+readAt(vec2(.5,-.5))
          +readAt(vec2(-.5,.5))+readAt(vec2(.5,.5));
    r=readLight(texture(Sampler3,uv).rgb)+r*(.85/4.);
#else
#ifndef VM_FIRST
    vec3 a=readAt(vec2(-2,2)),b=readAt(vec2(0,2)),c=readAt(vec2(2,2));
    vec3 d=readAt(vec2(-2,0)),e=readAt(vec2(0)),f=readAt(vec2(2,0));
    vec3 g=readAt(vec2(-2,-2)),h=readAt(vec2(0,-2)),i=readAt(vec2(2,-2));
    vec3 j=readAt(vec2(-1,1)),k=readAt(vec2(1,1)),l=readAt(vec2(-1,-1)),m=readAt(vec2(1,-1));
    vec3 r=e*.125+(a+c+g+i)*.03125+(b+d+f+h)*.0625+(j+k+l+m)*.125;
#else
    vec3 r=min(firstLight()*1.28,vec3(60.));
    float br=max(r.r,max(r.g,r.b));
    float soft=clamp(br-1.+.6,0.,1.2);
    r*=max(soft*soft/2.4001,br-1.)/max(br,.0001);
#endif
#endif
    fragColor=vec4(packLight(r),1.);
}
