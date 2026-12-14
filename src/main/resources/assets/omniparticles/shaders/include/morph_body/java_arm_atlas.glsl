// Java skin metadata for the owner being drawn. x=arm width (3/4); y/z=left/right sleeve.
// With no Java profile the unmodified source atlas is used by offline Bedrock comparisons.
uniform vec3 BodyArms;

vec2 javaSleeveUV(vec2 baseUV) {
    if(BodyArms.y>.5 && baseUV.x>=.5 && baseUV.x<.75 && baseUV.y>=.75)
        return baseUV+vec2(.25,0.); // left arm: origin (32,48) -> (48,48)
    if(BodyArms.z>.5 && baseUV.x>=.625 && baseUV.y>=.25 && baseUV.y<.5)
        return baseUV+vec2(0.,.25); // right arm: origin (40,16) -> (40,32)
    return vec2(-1.);
}

// Composite the enabled sleeve into each swatch, never add duplicate particles or a second arm.
vec4 javaGrainSkin(sampler2D sheet, vec2 uv) {
    vec4 base=texture(sheet,uv);
    vec2 second=javaSleeveUV(uv);
    if(second.x<0.)return base;
    vec4 top=texture(sheet,second);
    float a=top.a+base.a*(1.-top.a);
    return vec4((top.rgb*top.a+base.rgb*base.a*(1.-top.a))/max(a,.00001),a);
}
