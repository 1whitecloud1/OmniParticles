// The face of one piece of light of the first three awakenings.
// 0: a grain, bright in its middle; 1: a wire, round across its width; 2: a small box whose edges
// carry the light.
vec3 flakeLight(){
    vec2 p=vQuad.xy;
    vec3 c=vRGB.rgb;
    if(vQuad.z<.5)return c*grainFace(p);
    if(vQuad.z<1.5)return c*(.72+.62*(1.-p.y*p.y));
    float m=max(abs(p.x),abs(p.y)),w=.13+.8*vmWidth(m);
    return c*(1.+vQuad.w*smoothstep(1.-w,1.,m));
}
