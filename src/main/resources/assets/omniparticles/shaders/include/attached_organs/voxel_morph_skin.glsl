vec4 grainSkin(vec2 uv) {
    if (UV_ANIM.x > .375) return vec4(.72,.74,.76,1.);
    vec4 swatch = texture(TEXTURE_1, uv);
    if (UV_ANIM.x < .125) return swatch;
    // Some custom atlases put small islands in a mostly transparent image.
    // Prefer an opaque swatch, but keep the colour of translucent artwork.
    for (int i = 1; i < 10; ++i) {
        if (swatch.a >= .5) break;
        uv = fract(uv + vec2(.754878,.569840));
        vec4 candidate = texture(TEXTURE_1, uv);
        if (candidate.a > swatch.a) swatch = candidate;
    }
    if (swatch.a > 0.) return vec4(swatch.rgb,1.);
    return vec4(.72,.74,.76,1.);
}
