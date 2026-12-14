// The same atlas coordinate belongs to a claw particle in both camera views.
// Use the design's unposed coordinates, before clawStir, curl, sweep or recoil.
vec4 clawSample=vec4(0.);

vec2 clawArmUV(vec3 p, float bone) {
    if (UV_ANIM.x>.125) {
        // Custom geometries have no fixed arm island. Use the same stable swatch
        // mapping and transparent-atlas recovery as the player's body.
        p.x+=bone*11.;
        return fract(vec2(dot(p,vec3(.173,.317,.419)),dot(p,vec3(.379,.137,.271))));
    }
    // Wrap the four side faces of the classic right arm around each bone.
    // Its 12 rows follow shoulder, forearm, palm and extended fingers.
    vec2 side=p.yz/max(.001,max(abs(p.y),abs(p.z)));
    float u=abs(side.x)>=abs(side.y)
            ? (side.x>0. ? 6.+2.*side.y : 14.-2.*side.y)
            : (side.y>0. ? 10.-2.*side.x : 2.+2.*side.x);
    float v=bone<.5 ? clamp(p.x*.4,0.,3.99)
           : bone<1.5 ? 4.+clamp(p.x*(4./11.),0.,3.99)
           : 8.+clamp(p.x*.25,0.,3.99);
    return (vec2(40.5,20.5)+floor(vec2(min(u,15.99),v)))/64.;
}

vec4 clawSwatch(Mite d, float element, bool surge, float hitAge) {
    // Both camera passes use the original painted grains for every elemental form.
    if (element>.5) return vec4(0.);
    float bone=imod(d.kind,4.);
    vec2 coord=clawArmUV(d.p,bone);
    // Keep relief from the model's light and dark facets without tinting a
    // bare claw ivory. Keep the charge plume and impact flash legible.
    float tone=dot(d.color,vec3(.30,.59,.11));
    float shade=.64+.62*tone;
    float accent=d.motion>.5 ? .84 : 0.;
    if (surge) accent=max(accent,.70);
    float flash=clamp(1.-hitAge/6.,0.,1.);
    // A negative shade flags the optional outer sleeve in the shared fragment.
    return vec4(coord,(1.-accent)*(1.-flash*.72),-shade);
}
