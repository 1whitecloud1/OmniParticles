vec2 skinUV(float part, float face, vec3 rest) {
    // Custom geometries have independent UV charts. Each grain keeps one
    // swatch of the worn skin through motion, detachment and reassembly.
    if (UV_ANIM.x > .125)
        return fract(vec2(dot(rest,vec3(.173,.317,.419)), dot(rest,vec3(.379,.137,.271))));
    // The six body parts of a standard 64x64 Bedrock skin.
    vec2 origin; vec3 extent, low;
    if(part==0.) {origin=vec2(0.); extent=vec3(8.); low=vec3(-4.,24.,-4.);}
    else if(part==1.) {origin=vec2(16.); extent=vec3(8.,12.,4.); low=vec3(-4.,12.,-2.);}
    else if(part<4.) {origin=part==2.?vec2(32.,48.):vec2(40.,16.);extent=vec3(4.,12.,4.);low=vec3(part==2.?4.:-8.,12.,-2.);}
    else {origin=part==4.?vec2(16.,48.):vec2(0.,16.);extent=vec3(4.,12.,4.);low=vec3(part==4.?0.:-4.,0.,-2.);}
    vec3 u=clamp((rest-low)/extent,vec3(.001),vec3(.999));
    vec2 off, dim, local;
    if(face<2.) {off=vec2(extent.z+(face==0.?extent.x:0.),0.);dim=extent.xz;local=u.xz;}
    else if(face<4.) {off=vec2(extent.z+(face==3.?extent.x+extent.z:0.),extent.z);dim=extent.xy;local=vec2(face==2.?1.-u.x:u.x,1.-u.y);}
    else {off=vec2(face==4.?extent.z+extent.x:0.,extent.z);dim=extent.zy;local=vec2(face==4.?u.z:1.-u.z,1.-u.y);}
    return (origin+off+floor(local*dim)+.5)/64.;
}
vec4 armorSlots(float packedGear) {
    return mod(floor(packedGear/vec4(1.,8.,64.,512.)),8.);
}
float armorCode(Grain g, vec4 gear) {
    if (g.part==0.) return gear.x;
    if (g.part==1.) return gear.y;
    if (g.part<4.) return g.rest.y>18. ? gear.y : 0.;
    return g.rest.y<4.1 ? gear.w : gear.z;
}
vec3 metal(float code, vec3 plain) {
    if (code < .5) return plain;
    if (code < 1.5) return vec3(.54,.29,.15);
    if (code < 2.5) return vec3(.39,.43,.49);
    if (code < 3.5) return vec3(.82,.85,.88);
    if (code < 4.5) return vec3(1.0,.72,.16);
    if (code < 5.5) return vec3(.16,.83,.84);
    if (code < 6.5) return vec3(.25,.20,.25);
    return vec3(.25,.54,.36);
}
vec3 fallbackColor(Grain g) {
    if (g.part==0.) return (g.rest.y>29.5 || g.rest.z>1.8) ? vec3(.32,.20,.13) : vec3(.74,.47,.31);
    if (g.part>=4.) return g.rest.y<4.1 ? vec3(.25,.22,.20) : vec3(.14,.31,.44);
    return g.part==1. || g.rest.y>18. ? vec3(.12,.59,.60) : vec3(.74,.47,.31);
}
