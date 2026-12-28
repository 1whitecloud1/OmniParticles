// Stable frames use the half-size HDR layer for narrow highlights. The
// broad layer combines the eighth-size and thirty-second-size blurs.
vec3 idleGlow(vec2 at){
    vec3 tight=lookAt(Sampler3,at).rgb,broad=lookAt(Sampler0,at).rgb;
    vec3 a=tight*tight,b=broad*broad;
    a=min(a/max(1.-a,vec3(.0001)),vec3(60.));
    b=min(b/max(1.-b,vec3(.0001)),vec3(60.));
    // Constant field gain matches sum(.85^i, i=0..5), even after folding.
    return a*1.22+b*1.5850468;
}
