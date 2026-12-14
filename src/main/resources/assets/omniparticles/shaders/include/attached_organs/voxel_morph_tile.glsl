// Block, functional-block and foliage sampling shared by both particle fragments.
// The including shader declares TEXTURE_0 (morph atlas) and TEXTURE_2 (functions).
vec4 tileColor(vec4 surface, vec3 tint) {
    if (surface.z<= -2048.) return vec4(surface.xy,(-surface.z-2048.)/510.,1.);
    if (surface.z< -2.5) {
        float code=floor(-surface.z-2.5);
        float row=floor(code/6.);
        vec2 origin=vec2(96.*mod(row,10.)+16.*mod(code,6.),16.*floor(row/10.));
        vec2 pixel=origin+floor(surface.xy*16.)+.5;
        return texture(TEXTURE_2,vec2(1792.+mod(pixel.x,256.),pixel.y+512.*floor(pixel.x/256.))/2048.);
    }
    if (surface.z<0.) {
        vec4 texel=texture(TEXTURE_0,surface.xy);
        texel.rgb*=tint;
        return texel;
    }
    float tile=floor(surface.z+.5);
    float material=floor(tile/6.);
    float rows=floor(ATLAS_PIXELS/20.);
    vec2 origin=20.*vec2(7.*floor(material/rows)+mod(tile,6.),mod(material,rows))+2.;
    vec2 pixel=floor(fract(surface.xy)*16.)+.5;
    vec3 color=texture(TEXTURE_0,(origin+pixel)/ATLAS_PIXELS).rgb;
    if (tile==1.) return vec4(color*tint,1.);
    if (tile>=2. && tile<=5.) {
        // The seventh cell of the grass row contains the vanilla side tint mask.
        float fringe=texture(TEXTURE_0,(vec2(122.,2.)+pixel)/ATLAS_PIXELS).r;
        color*=mix(vec3(1.),tint,fringe);
    }
    return vec4(color,1.);
}
