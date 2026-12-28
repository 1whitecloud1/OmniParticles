// Radiance in the RGBA8 scene target while the caster's post chain runs. Alpha says how to read
// a pixel: 1..25 player skin in display light, 28 the player's changed grains, 32 effect surface, 255 the game's own picture.
// Codes in between only exist on multisampled edges. The map is the shipped exponential one,
// three times finer in the dark, because lacquer, hair and night water live there. Screen
// blending still adds light exactly: store(a+b) == 1-(1-store(a))*(1-store(b)).
vec3 riteStore(vec3 c){return 1.-exp2(-max(c,vec3(0.))*1.05);}
vec3 riteLoad(vec3 c){return -log2(max(1.-c,vec3(1./4096.)))/1.05;}
// Range compression of the bloom levels, as in the shipped chain.
vec3 packGlow(vec3 c){
    c=clamp(c,0.,60.);
    return sqrt(c/(1.+c));
}
vec3 readGlow(vec3 v){
    vec3 t=v*v;
    return min(t/max(1.-t,vec3(.0001)),vec3(60.));
}
