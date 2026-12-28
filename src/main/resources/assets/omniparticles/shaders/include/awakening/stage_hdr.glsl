// Reversible range compression for RGBA8 scene and bloom render targets.
// A reserved alpha code accompanies the high-range radiance. Only the
// first-person caster writes it and only while the native chain is active.
vec3 packLight(vec3 c){
    c=clamp(c,0.,60.);
    return sqrt(c/(1.+c));
}
vec3 readLight(vec3 v){
    vec3 t=v*v;
    return min(t/max(1.-t,vec3(.0001)),vec3(60.));
}
// Codes 1..25: skin on the recorded stage; 26: on the living body, there in display colours.
float skinWeight(float a){
    float code=a*255.;
    return code>.5&&code<27.5?clamp(.5+(code-1.)/48.,.5,1.):0.;
}
// A relic grain is brightest in its middle.
float grainFace(vec2 p){return .89+1.89*(1.-smoothstep(0.,1.,dot(p,p)));}
// Screen blending accumulates *linear* energy under the exponential map.
// 1-(1-E(a))*(1-E(b)) == E(a+b). All covered samples share one curve.
vec3 emitLight(vec3 c){
    return 1.-exp2(-max(c,vec3(0.))*0.35);
}
vec3 readEmission(vec3 c){
    return -log2(max(1.-c,vec3(1./8192.)))/0.35;
}
vec3 stageLinear(vec4 sampleColor){
    float code=sampleColor.a*255.;
    if(code>159.5&&code<191.5){
        vec3 scale=vec3(4.,4.,2.);
        vec3 tail=mod(floor((floor(code+.5)-160.)/vec3(1.,4.,16.)),scale);
        vec3 sky=(sampleColor.rgb+tail/(255.*scale))/.134;
        return min(vec3(.5),sky*sky);
    }
    // 28: grains of the living body that have changed, stored three times finer.
    if((code>.5&&code<25.5)||(code>27.5&&code<=159.5))return readEmission(sampleColor.rgb)/(code>27.&&code<30.?3.:1.);
    return pow(sampleColor.rgb,vec3(2.2));
}
// The same for the bloom, which reads too many pixels to ask the neighbours of an edge: a sky of
// medium brightness is taken off instead, and the light counts by its share.
vec3 stageGlow(vec4 v){
    float code=v.a*255.,own=(255.-code)/223.;
    if(code<35.||code>252.||(code>159.5&&code<191.5))return stageLinear(v);
    return own*readEmission(clamp((v.rgb-.6*(1.-own))/own,0.,.985));
}
