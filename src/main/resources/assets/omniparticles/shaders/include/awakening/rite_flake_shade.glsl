// Face of one grain of light. Small grains stay a single even tone; large ones show how they are cut.
vec3 flakeLight(){
    vec2 r=vQuad.xy,a=abs(r);
    float m=a.x+a.y,px=vRGB.w,soft=1.2/max(px,1.),detail=smoothstep(2.5,7.,px);
    vec3 c=vRGB.rgb;
#ifdef VM_CRAFT
    // A stone in a gold setting: four facets around a small table, a thin bright rim.
    float right=smoothstep(-soft,soft,r.y),upper=smoothstep(-soft,soft,r.x);
    float facet=mix(mix(.66,.90,right),mix(.98,1.26,right),upper);
    float table=1.-smoothstep(.40-soft,.40+soft,m),rim=smoothstep(.86-soft,.90,m);
    c*=mix(1.,mix(facet,1.12,table)+.30*rim*upper,detail*.85);
#elif defined(VM_BIO)
    // A cell: the tips rounded off, a bright membrane, dimmer jelly, a coral nucleus in some.
    float far2=max(a.x,a.y),q=length(r*vec2(1.,1.))*1.12;
    if(px>5.&&far2>.86)discard;
    float skin=smoothstep(.50,.82,mix(q,m,.35)),jelly=.60+.25*smoothstep(-.6,.6,r.x-r.y*.4);
    vec3 d=c*mix(jelly,1.34,skin);
    d+=c*.8*(1.-smoothstep(.05,.13,length(r-vec2(.22,-.18))));
    float seed=1.-smoothstep(.24-soft,.26+soft,length(r+vec2(.05,.04)));
    d=mix(d,vec3(1.05,.44,.20)*(.45+.75*min(1.6,luma(c)*1.8)),seed*vQuad.z*.92);
    c=mix(c,d,detail);
#else
    // A splinter of mirror: a ridge along its middle, one side in the light, and a film whose
    // colour runs along the length.
    float ridge=smoothstep(-soft,soft,r.y);
    c*=mix(1.,mix(.70,1.18,ridge)*(.92+.20*r.x),detail);
    c*=1.+.26*cos(TAU*(vec3(0.,.33,.67)+vQuad.z+r.x*.22))*smoothstep(1.4,4.,px*vQuad.w);
#endif
    return c;
}
